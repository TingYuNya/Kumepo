package app.kumepo.mobile

import app.kumepo.mobile.asr.PcmWavRecorder
import app.kumepo.mobile.asr.WhisperModelManager
import app.kumepo.mobile.asr.decodeWav16kToFloatArray
import app.kumepo.mobile.system.OemAssistantRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class KumepoAndroidUnitTest {
    @Test
    fun whisperCatalogDeclaresVerifiedSha256Checksums() {
        assertTrue(WhisperModelManager.catalog.isNotEmpty())
        for (model in WhisperModelManager.catalog) {
            assertEquals(64, model.expectedSha256.length)
            assertTrue(model.license.contains("MIT"))
        }
    }

    @Test
    fun pcmWavRoundTripDecodes16kSamples() {
        val tmp = File.createTempFile("kumepo_asr_test", ".wav")
        try {
            val pcm = ByteArray(320) // 160 samples of silence
            PcmWavRecorder.writeWavHeaderAndPcm(tmp, pcm, PcmWavRecorder.SAMPLE_RATE_HZ)
            val samples = decodeWav16kToFloatArray(tmp)
            assertEquals(160, samples.size)
            assertFalse(WhisperModelManager.verifyIntegrity(tmp, "0".repeat(64)))
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun oemAssistantAdaptersReportHonestFallbackStatus() {
        assertEquals(4, OemAssistantRegistry.adapters.size)
        assertTrue(OemAssistantRegistry.adapters.all { it.fallbackNote.isNotBlank() })
    }
}
