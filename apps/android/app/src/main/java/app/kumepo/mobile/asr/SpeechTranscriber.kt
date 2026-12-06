package app.kumepo.mobile.asr

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.speech.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/**
 * Pluggable On-Device-First ASR Subsystem (CAP-02, Section 6)
 *
 * State Machine: RECORDING -> SAVED -> TRANSCRIBING -> TRANSCRIBED | FAILED | CANCELED
 * Privacy Contract:
 * - Local Whisper model runs 100% offline in airplane mode once downloaded & SHA-256 verified.
 * - OS SpeechRecognizer is ONLY marked offline when `isOnDeviceRecognitionAvailable` returns true.
 * - Cloud API ASR requires explicit user consent and never runs silently.
 */

enum class AsrStatus {
    RECORDING,
    SAVED,
    TRANSCRIBING,
    TRANSCRIBED,
    FAILED,
    CANCELED,
}

enum class AsrMode(val privacyNoticeZh: String) {
    LOCAL_WHISPER("音频完全留在手机本地，飞行模式可用"),
    OS_ON_DEVICE("使用系统确认支持离线模式的本地语音引擎"),
    CLOUD_API("音频将发送至你自行配置的外部 API 供应商"),
    RUNNER_ASR("音频仅上传至你本人授权且在线的电脑 Runner"),
}

data class WhisperModelDescriptor(
    val id: String,
    val displayName: String,
    val languages: String,
    val approxSizeMb: Int,
    val downloadUrl: String,
    val expectedSha256: String,
    val license: String = "MIT (OpenAI Whisper / ggml-org/whisper.cpp)",
)

data class TranscriptionResult(
    val text: String,
    val modeUsed: AsrMode,
    val elapsedMs: Long,
    val isOfflineVerified: Boolean,
)

interface SpeechTranscriber {
    val mode: AsrMode
    fun isReady(context: Context): Boolean
    suspend fun transcribeWav(context: Context, wavFile: File, languageHint: String = "auto"): TranscriptionResult
}

/**
 * Manages downloadable Whisper ggml models with strict SHA-256 integrity verification.
 * Refuses to load corrupted or unverified weights (Section 6.1).
 */
object WhisperModelManager {
    val catalog: List<WhisperModelDescriptor> = listOf(
        WhisperModelDescriptor(
            id = "ggml-tiny-q5_1",
            displayName = "Whisper Tiny (Q5_1 Quantized, Multilingual)",
            languages = "zh / en / 99 languages",
            approxSizeMb = 31,
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q5_1.bin",
            expectedSha256 = "818710568da3ca15689e31a743197b520007872ff9576237bda97bd1b469c3d7",
        ),
        WhisperModelDescriptor(
            id = "ggml-base-q5_1",
            displayName = "Whisper Base (Q5_1 Quantized, Better zh/en)",
            languages = "zh / en / 99 languages",
            approxSizeMb = 57,
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base-q5_1.bin",
            expectedSha256 = "422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898",
        ),
    )

    fun modelFile(context: Context, modelId: String): File {
        val dir = File(context.filesDir, "asr_models").apply { mkdirs() }
        return File(dir, "$modelId.bin")
    }

    fun computeSha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = fis.read(buf)
                if (read <= 0) break
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyIntegrity(file: File, expectedSha256: String): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        return computeSha256Hex(file).equals(expectedSha256, ignoreCase = true)
    }

    fun deleteModel(context: Context, modelId: String): Boolean =
        modelFile(context, modelId).delete()
}

/**
 * Native whisper.cpp JNI bridge interface.
 * Loads libkumepo_whisper.so when compiled with NDK + ggml-org/whisper.cpp; cleanly reports
 * unavailable if native library is not yet bundled in the APK (never fakes transcription!).
 */
object WhisperNativeBridge {
    val isNativeLoaded: Boolean = runCatching {
        System.loadLibrary("kumepo_whisper")
        true
    }.getOrDefault(false)

    external fun nativeTranscribePcm16k(modelPath: String, pcmFloatSamples: FloatArray, language: String): String
}

class LocalWhisperTranscriber(
    private val selectedModelId: String = "ggml-tiny-q5_1",
) : SpeechTranscriber {
    override val mode = AsrMode.LOCAL_WHISPER

    override fun isReady(context: Context): Boolean {
        if (!WhisperNativeBridge.isNativeLoaded) return false
        val desc = WhisperModelManager.catalog.firstOrNull { it.id == selectedModelId } ?: return false
        val file = WhisperModelManager.modelFile(context, selectedModelId)
        return WhisperModelManager.verifyIntegrity(file, desc.expectedSha256)
    }

    override suspend fun transcribeWav(
        context: Context,
        wavFile: File,
        languageHint: String,
    ): TranscriptionResult = withContext(Dispatchers.Default) {
        val start = System.currentTimeMillis()
        val desc = WhisperModelManager.catalog.firstOrNull { it.id == selectedModelId }
            ?: error("Unknown Whisper model ID: $selectedModelId")
        val modelFile = WhisperModelManager.modelFile(context, selectedModelId)

        require(WhisperModelManager.verifyIntegrity(modelFile, desc.expectedSha256)) {
            "Local Whisper model '$selectedModelId' is missing or failed SHA-256 verification. Audio is safely preserved at ${wavFile.name}."
        }
        require(WhisperNativeBridge.isNativeLoaded) {
            "Native whisper.cpp JNI library (libkumepo_whisper.so) is not bundled in this debug build. Audio is safely preserved; switch to OS On-Device ASR or edit manually."
        }

        val samples = decodeWav16kToFloatArray(wavFile)
        val text = WhisperNativeBridge.nativeTranscribePcm16k(modelFile.absolutePath, samples, languageHint)
        TranscriptionResult(
            text = text.trim(),
            modeUsed = AsrMode.LOCAL_WHISPER,
            elapsedMs = System.currentTimeMillis() - start,
            isOfflineVerified = true,
        )
    }
}

class OsOnDeviceCapabilityChecker {
    fun isTrueOnDeviceAvailable(context: Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    }
}

/**
 * Off-UI-thread 16 kHz Mono PCM-16 WAV Recorder (Section 6.2).
 * Always persists the raw WAV file before transcription begins so killing the app never loses audio.
 */
object PcmWavRecorder {
    const val SAMPLE_RATE_HZ = 16_000

    suspend fun recordUntilStopped(
        outputFile: File,
        maxDurationMs: Long = 120_000L,
        onAmplitude: (Float) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        @Suppress("MissingPermission")
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2,
        )

        val pcmOut = ByteArrayOutputStream()
        val buf = ByteArray(minBuf)
        val startedAt = System.currentTimeMillis()
        recorder.startRecording()
        try {
            while (coroutineContext.isActive && System.currentTimeMillis() - startedAt < maxDurationMs) {
                val read = recorder.read(buf, 0, buf.size)
                if (read > 0) {
                    pcmOut.write(buf, 0, read)
                    var peak = 0
                    var i = 0
                    while (i + 1 < read) {
                        val sample = (buf[i].toInt() and 0xFF) or (buf[i + 1].toInt() shl 8)
                        val absVal = kotlin.math.abs(sample.toShort().toInt())
                        if (absVal > peak) peak = absVal
                        i += 2
                    }
                    onAmplitude((peak / 32768f).coerceIn(0f, 1f))
                }
            }
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
            writeWavHeaderAndPcm(outputFile, pcmOut.toByteArray(), SAMPLE_RATE_HZ)
        }
        outputFile
    }

    fun writeWavHeaderAndPcm(target: File, pcmBytes: ByteArray, sampleRate: Int) {
        val totalDataLen = pcmBytes.size + 36
        val byteRate = sampleRate * 2
        val header = ByteArray(44).apply {
            "RIFF".toByteArray().copyInto(this, 0)
            putIntLe(this, 4, totalDataLen)
            "WAVE".toByteArray().copyInto(this, 8)
            "fmt ".toByteArray().copyInto(this, 12)
            putIntLe(this, 16, 16)
            putShortLe(this, 20, 1) // PCM
            putShortLe(this, 22, 1) // Mono
            putIntLe(this, 24, sampleRate)
            putIntLe(this, 28, byteRate)
            putShortLe(this, 32, 2)
            putShortLe(this, 34, 16)
            "data".toByteArray().copyInto(this, 36)
            putIntLe(this, 40, pcmBytes.size)
        }
        FileOutputStream(target).use { fos ->
            fos.write(header)
            fos.write(pcmBytes)
        }
    }

    private fun putIntLe(b: ByteArray, offset: Int, v: Int) {
        b[offset] = (v and 0xFF).toByte()
        b[offset + 1] = ((v shr 8) and 0xFF).toByte()
        b[offset + 2] = ((v shr 16) and 0xFF).toByte()
        b[offset + 3] = ((v shr 24) and 0xFF).toByte()
    }

    private fun putShortLe(b: ByteArray, offset: Int, v: Int) {
        b[offset] = (v and 0xFF).toByte()
        b[offset + 1] = ((v shr 8) and 0xFF).toByte()
    }
}

fun decodeWav16kToFloatArray(wavFile: File): FloatArray {
    val bytes = wavFile.readBytes()
    if (bytes.size <= 44) return FloatArray(0)
    val pcmLen = (bytes.size - 44) / 2
    return FloatArray(pcmLen) { idx ->
        val pos = 44 + idx * 2
        val lo = bytes[pos].toInt() and 0xFF
        val hi = bytes[pos + 1].toInt() shl 8
        ((lo or hi).toShort().toInt()) / 32768.0f
    }
}
