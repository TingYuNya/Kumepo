package app.kumepo.mobile

import app.kumepo.mobile.data.DeviceAiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DeviceAiClientTest {
    @Test
    fun rejectsUnsafeAndSsrfUrls() {
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("http://api.openai.com/v1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("https://user:pass@api.openai.com/v1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("https://localhost/v1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("https://127.0.0.1/v1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("https://169.254.169.254/latest")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("https://192.168.1.5/v1")
        }
    }

    @Test
    fun acceptsValidHttpsApiEndpoint() {
        val cleaned = DeviceAiClient.validateBaseUrl("  https://api.openai.com/v1/  ")
        assertEquals("https://api.openai.com/v1", cleaned)
    }
}
