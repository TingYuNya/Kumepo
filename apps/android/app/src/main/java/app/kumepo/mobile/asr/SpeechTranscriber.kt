package app.kumepo.mobile.asr

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import app.kumepo.mobile.data.AiTaskWorkload
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.DeviceAiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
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
    val expectedSizeBytes: Long,
    val downloadUrl: String,
    val fallbackUrl: String,
    val expectedSha256: String,
    val license: String = "MIT (OpenAI Whisper / ggml-org/whisper.cpp)",
)

sealed interface WhisperInstallState {
    data object NotInstalled : WhisperInstallState
    data class Downloading(val progress: Float, val downloadedBytes: Long, val totalBytes: Long) : WhisperInstallState
    data object Installed : WhisperInstallState
    data class Failed(val message: String) : WhisperInstallState
}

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
 * Manages downloadable Whisper ggml models with silent background SHA-256 integrity verification.
 * Refuses to commit or load corrupted weights (Section 6.1).
 */
object WhisperModelManager {
    val catalog: List<WhisperModelDescriptor> = listOf(
        WhisperModelDescriptor(
            id = "ggml-tiny-q5_1",
            displayName = "Whisper Tiny（轻量多语言）",
            languages = "中 / 英 / 99 种语言",
            approxSizeMb = 31,
            expectedSizeBytes = 32_152_673L,
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q5_1.bin",
            fallbackUrl = "https://hf-mirror.com/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q5_1.bin",
            expectedSha256 = "818710568da3ca15689e31a743197b520007872ff9576237bda97bd1b469c3d7",
        ),
        WhisperModelDescriptor(
            id = "ggml-base-q5_1",
            displayName = "Whisper Base（高精度中英）",
            languages = "中 / 英 / 99 种语言",
            approxSizeMb = 57,
            expectedSizeBytes = 59_707_625L,
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base-q5_1.bin",
            fallbackUrl = "https://hf-mirror.com/ggerganov/whisper.cpp/resolve/main/ggml-base-q5_1.bin",
            expectedSha256 = "422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898",
        ),
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val _states = MutableStateFlow<Map<String, WhisperInstallState>>(emptyMap())
    val states: StateFlow<Map<String, WhisperInstallState>> = _states.asStateFlow()

    fun modelFile(context: Context, modelId: String): File {
        val dir = File(context.filesDir, "asr_models").apply { mkdirs() }
        return File(dir, "$modelId.bin")
    }

    private fun partFile(context: Context, modelId: String): File {
        val dir = File(context.filesDir, "asr_models").apply { mkdirs() }
        return File(dir, "$modelId.bin.part")
    }

    fun refreshStates(context: Context) {
        val appCtx = context.applicationContext
        _states.update { current ->
            val next = current.toMutableMap()
            catalog.forEach { m ->
                val cur = next[m.id]
                if (cur !is WhisperInstallState.Downloading) {
                    val f = modelFile(appCtx, m.id)
                    next[m.id] = if (f.exists() && f.length() > 0L) {
                        WhisperInstallState.Installed
                    } else if (cur is WhisperInstallState.Failed) {
                        cur
                    } else {
                        WhisperInstallState.NotInstalled
                    }
                }
            }
            next
        }
    }

    fun installModel(
        context: Context,
        modelId: String,
        onComplete: ((Result<File>) -> Unit)? = null,
    ) {
        val desc = catalog.firstOrNull { it.id == modelId } ?: return
        val appCtx = context.applicationContext
        if (activeJobs[modelId]?.isActive == true) return

        val job = scope.launch {
            val target = modelFile(appCtx, modelId)
            val tmp = partFile(appCtx, modelId)
            updateState(modelId, WhisperInstallState.Downloading(0f, 0L, desc.expectedSizeBytes))

            try {
                // Try official HuggingFace first, then fallback mirror; both undergo silent background SHA-256 verification.
                val urls = listOf(desc.downloadUrl, desc.fallbackUrl)
                var lastErr: Exception? = null
                var succeeded = false

                for (url in urls) {
                    try {
                        downloadAndVerifySilently(url, tmp, desc) { doneBytes, totalBytes ->
                            val frac = if (totalBytes > 0L) (doneBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f) else 0f
                            updateState(modelId, WhisperInstallState.Downloading(frac, doneBytes, totalBytes))
                        }
                        succeeded = true
                        break
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        lastErr = e
                        runCatching { tmp.delete() }
                    }
                }

                if (!succeeded) {
                    throw lastErr ?: IllegalStateException("网络下载失败")
                }

                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                updateState(modelId, WhisperInstallState.Installed)
                withContext(Dispatchers.Main) { onComplete?.invoke(Result.success(target)) }
            } catch (ce: CancellationException) {
                runCatching { tmp.delete() }
                updateState(modelId, WhisperInstallState.NotInstalled)
                throw ce
            } catch (e: Exception) {
                runCatching { tmp.delete() }
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "安装失败，请稍后重试"
                updateState(modelId, WhisperInstallState.Failed(msg))
                withContext(Dispatchers.Main) { onComplete?.invoke(Result.failure(e)) }
            } finally {
                activeJobs.remove(modelId)
            }
        }
        activeJobs[modelId] = job
    }

    private suspend fun downloadAndVerifySilently(
        url: String,
        tmpFile: File,
        desc: WhisperModelDescriptor,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ) {
        val req = Request.Builder().url(url).get().build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("下载服务暂时不可用 (HTTP ${resp.code})")
            }
            val body = resp.body ?: throw IllegalStateException("响应内容为空")
            val total = body.contentLength().takeIf { it > 0L } ?: desc.expectedSizeBytes
            val md = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastEmitMs = 0L

            body.byteStream().use { input ->
                FileOutputStream(tmpFile).use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        if (!coroutineContext.isActive) throw CancellationException("Canceled")
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        md.update(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 120L || downloaded >= total) {
                            lastEmitMs = now
                            onProgress(downloaded, total)
                        }
                    }
                    out.flush()
                }
            }

            // Silent background SHA-256 integrity verification before committing weights
            val digestHex = md.digest().joinToString("") { "%02x".format(it) }
            if (!digestHex.equals(desc.expectedSha256, ignoreCase = true)) {
                throw IllegalStateException("安装包完整性检查未通过，请重试")
            }
        }
    }

    fun cancelInstall(modelId: String) {
        activeJobs.remove(modelId)?.cancel()
        updateState(modelId, WhisperInstallState.NotInstalled)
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

    fun deleteModel(context: Context, modelId: String): Boolean {
        cancelInstall(modelId)
        runCatching { partFile(context, modelId).delete() }
        val deleted = modelFile(context, modelId).delete()
        updateState(modelId, WhisperInstallState.NotInstalled)
        return deleted
    }

    private fun updateState(modelId: String, state: WhisperInstallState) {
        _states.update { it + (modelId to state) }
    }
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
    private val selectedModelId: String? = null,
) : SpeechTranscriber {
    override val mode = AsrMode.LOCAL_WHISPER

    private fun resolveInstalledDescriptor(context: Context): WhisperModelDescriptor? {
        if (selectedModelId != null) {
            return WhisperModelManager.catalog.firstOrNull { it.id == selectedModelId }?.takeIf { desc ->
                WhisperModelManager.verifyIntegrity(WhisperModelManager.modelFile(context, desc.id), desc.expectedSha256)
            }
        }
        // Prefer higher-accuracy Base if installed, otherwise Tiny
        return WhisperModelManager.catalog.asReversed().firstOrNull { desc ->
            WhisperModelManager.verifyIntegrity(WhisperModelManager.modelFile(context, desc.id), desc.expectedSha256)
        }
    }

    override fun isReady(context: Context): Boolean {
        if (!WhisperNativeBridge.isNativeLoaded) return false
        return resolveInstalledDescriptor(context) != null
    }

    override suspend fun transcribeWav(
        context: Context,
        wavFile: File,
        languageHint: String,
    ): TranscriptionResult = withContext(Dispatchers.Default) {
        val start = System.currentTimeMillis()
        require(WhisperNativeBridge.isNativeLoaded) {
            "当前安装包未内置 whisper.cpp 原生库；可配置 API 语音识别模型或使用系统语音听写"
        }
        val desc = resolveInstalledDescriptor(context)
            ?: error("尚未安装端侧 Whisper 模型，请在设置中下载安装或切换 API 语音识别")
        val modelFile = WhisperModelManager.modelFile(context, desc.id)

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

/**
 * User-configured API Speech Transcriber (`POST {baseUrl}/audio/transcriptions`).
 * Automatically routes via `ApiModelRouter`: dedicated ASR API profile takes priority,
 * or reuses the unified Local AI gateway + `asrModel` when Smart Routing is active.
 */
class ApiWhisperTranscriber(
    private val settings: AppSettings,
) : SpeechTranscriber {
    override val mode = AsrMode.CLOUD_API

    override fun isReady(context: Context): Boolean =
        settings.resolveApiRoute(AiTaskWorkload.VOICE_ASR) != null

    override suspend fun transcribeWav(
        context: Context,
        wavFile: File,
        languageHint: String,
    ): TranscriptionResult {
        val start = System.currentTimeMillis()
        val route = settings.resolveApiRoute(AiTaskWorkload.VOICE_ASR)
            ?: throw IllegalStateException("尚未配置语音识别 API 模型，请在设置 → 配置 API 中填写")
        val text = runCatching {
            DeviceAiClient.transcribeWav(
                baseUrl = route.baseUrl,
                apiKey = route.apiKey,
                model = route.model,
                wavFile = wavFile,
                languageHint = languageHint,
            )
        }.recoverCatching { firstErr ->
            val fb = route.fallbackModel
            if (!fb.isNullOrBlank()) {
                DeviceAiClient.transcribeWav(
                    baseUrl = route.baseUrl,
                    apiKey = route.apiKey,
                    model = fb,
                    wavFile = wavFile,
                    languageHint = languageHint,
                )
            } else {
                throw firstErr
            }
        }.getOrThrow()
        return TranscriptionResult(
            text = text.trim(),
            modeUsed = AsrMode.CLOUD_API,
            elapsedMs = System.currentTimeMillis() - start,
            isOfflineVerified = false,
        )
    }
}

/** Unified file-transcription dispatcher picking API route (including smart-routed ASR model) or local Whisper. */
object KumepoAsrDispatcher {
    fun resolveTranscriber(context: Context, settings: AppSettings): SpeechTranscriber? {
        val api = ApiWhisperTranscriber(settings)
        val local = LocalWhisperTranscriber()
        return when {
            settings.asrMode == "api" && api.isReady(context) -> api
            local.isReady(context) -> local
            // Even when `asrMode == "local"`, if the user configured a smart-routed ASR model on their unified API, honor it!
            settings.localAiProfile.smartRouting && api.isReady(context) -> api
            else -> null
        }
    }

    fun hasFileTranscriber(context: Context, settings: AppSettings): Boolean =
        resolveTranscriber(context, settings) != null

    fun activeRouteHint(context: Context, settings: AppSettings): String {
        val apiRoute = settings.resolveApiRoute(AiTaskWorkload.VOICE_ASR)
        val localReady = LocalWhisperTranscriber().isReady(context)
        return when {
            settings.asrMode == "api" && apiRoute != null -> "自动转写 · ${apiRoute.routeReason}"
            localReady -> "自动转写 · 端侧离线 Whisper"
            settings.localAiProfile.smartRouting && apiRoute != null -> "自动转写 · ${apiRoute.routeReason}"
            OsOnDeviceCapabilityChecker().isTrueOnDeviceAvailable(context) -> "可使用系统离线语音听写，或在设置中配置语音 API 模型"
            OsOnDeviceCapabilityChecker().isAnySystemRecognitionAvailable(context) -> "可使用系统语音听写，或在设置中配置语音 API 模型"
            else -> "录音会原样保存在本机；在「设置 → 配置 API」中指定语音识别模型即可自动转写"
        }
    }

    suspend fun transcribeWav(context: Context, settings: AppSettings, wavFile: File): TranscriptionResult {
        val t = resolveTranscriber(context, settings)
            ?: throw IllegalStateException("未检测到可用的语音转写引擎，请在设置中配置语音识别模型")
        return t.transcribeWav(context, wavFile)
    }
}

class OsOnDeviceCapabilityChecker {
    fun isTrueOnDeviceAvailable(context: Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
    }

    fun isAnySystemRecognitionAvailable(context: Context): Boolean {
        return isTrueOnDeviceAvailable(context) ||
            runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
    }
}

/**
 * Native Android SpeechRecognizer wrapper (must be created/used on Main thread).
 * Automatically prefers Android 12+ on-device offline recognizer when available.
 */
class SystemSpeechRecognizerController(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    var isOnDevice: Boolean = false
        private set

    fun start(
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onAmplitude: (Float) -> Unit,
        onError: (String) -> Unit,
        onEnded: () -> Unit,
    ): Boolean {
        stop()
        val checker = OsOnDeviceCapabilityChecker()
        val onDeviceOk = checker.isTrueOnDeviceAvailable(context)
        val rec = runCatching {
            if (onDeviceOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                isOnDevice = true
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else if (checker.isAnySystemRecognitionAvailable(context)) {
                isOnDevice = false
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                null
            }
        }.getOrNull() ?: run {
            onError("当前设备未提供系统语音识别服务，请在设置中配置 API 语音识别模型")
            return false
        }

        recognizer = rec
        rec.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) {
                    val norm = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                    onAmplitude(norm)
                }
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "麦克风音频采集异常"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "缺少麦克风权限"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "系统语音服务网络不可用"
                        SpeechRecognizer.ERROR_NO_MATCH -> "未识别到清晰语音，请再试一次"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "说话超时，未检测到语音"
                        else -> "系统语音识别失败 (代码 $error)"
                    }
                    onError(msg)
                    onEnded()
                }
                override fun onResults(results: Bundle?) {
                    val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                    if (best.isNotEmpty()) onFinal(best)
                    onEnded()
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                    if (partial.isNotEmpty()) onPartial(partial)
                }
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            },
        )
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            if (isOnDevice) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
        return runCatching {
            rec.startListening(intent)
            true
        }.getOrElse {
            onError("无法启动系统语音听写：${it.message ?: it.javaClass.simpleName}")
            stop()
            false
        }
    }

    fun stop() {
        runCatching { recognizer?.stopListening() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }
}

/** Lightweight local WAV audio player for playing back saved voice inspiration recordings. */
object AudioPlaybackController {
    private var player: MediaPlayer? = null
    private val _playingPath = MutableStateFlow<String?>(null)
    val playingPath: StateFlow<String?> = _playingPath.asStateFlow()

    fun toggle(path: String, onError: (String) -> Unit = {}) {
        if (_playingPath.value == path) {
            stop()
            return
        }
        stop()
        val f = File(path)
        if (!f.exists() || f.length() <= 44L) {
            onError("未找到本机录音文件")
            return
        }
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(f.absolutePath)
                setOnCompletionListener { stop() }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                prepare()
                start()
            }
            player = mp
            _playingPath.value = path
        }.onFailure {
            stop()
            onError("无法播放录音：${it.message ?: "格式不支持"}")
        }
    }

    fun stop() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        _playingPath.value = null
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
