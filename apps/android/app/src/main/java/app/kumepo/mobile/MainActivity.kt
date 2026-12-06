package app.kumepo.mobile

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.mutableStateOf
import app.kumepo.mobile.system.KumepoIntentGateway
import app.kumepo.mobile.system.ParsedKumepoIntent
import app.kumepo.mobile.ui.KumepoAndroidApp

class KumepoApplication : Application()

class MainActivity : ComponentActivity() {
    private val pendingIntentState = mutableStateOf<ParsedKumepoIntent?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge-to-edge layout coordinated with Predictive Back & WindowInsets (Section 16.3 - 16.4)
        enableEdgeToEdge()
        pendingIntentState.value = KumepoIntentGateway.parseAndroidIntent(intent)

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            KumepoAndroidApp(
                widthSizeClass = windowSizeClass.widthSizeClass,
                incomingIntent = pendingIntentState.value,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingIntentState.value = KumepoIntentGateway.parseAndroidIntent(intent)
    }
}
