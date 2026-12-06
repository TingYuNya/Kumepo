package app.kumepo.mobile.system

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.kumepo.mobile.MainActivity

/**
 * Unified Kumepo Intent Gateway & Standard Android System Entry Points (SYS-01, Section 17).
 *
 * Strictly enforces security boundary: external deep links and share sheets only pass typed intent parameters.
 * Sensitive commands (dispatch_agent, approve_task, cancel_task) always require explicit user unlock/confirmation.
 * Non-iOS OEM voice assistants are intentionally not integrated on Android (only standard Android widgets,
 * Quick Settings tile, app shortcuts, deep links, and Share Sheet are supported; iOS Siri AppIntents lives in apps/ios).
 */
data class ParsedKumepoIntent(
    val action: String,
    val source: String,
    val text: String? = null,
    val imageUris: List<Uri> = emptyList(),
    val autoStartRecording: Boolean = false,
    val requiresUnlockConfirmation: Boolean = false,
)

object KumepoIntentGateway {
    private val SENSITIVE_ACTIONS = setOf("dispatch_agent", "approve_task", "cancel_task")

    fun parseAndroidIntent(intent: Intent?): ParsedKumepoIntent? {
        if (intent == null) return null

        // 1. Deep-link kumepo://intent/<action>?...
        if (intent.action == Intent.ACTION_VIEW && intent.data?.scheme == "kumepo" && intent.data?.host == "intent") {
            val uri = intent.data ?: return null
            val action = uri.path?.trim('/') ?: "capture_idea"
            return ParsedKumepoIntent(
                action = action,
                source = uri.getQueryParameter("source") ?: "deep_link",
                text = uri.getQueryParameter("text"),
                autoStartRecording = uri.getQueryParameter("record") == "1",
                requiresUnlockConfirmation = SENSITIVE_ACTIONS.contains(action),
            )
        }

        // 2. System Share Sheet (Text / Link / Single Screenshot)
        if (intent.action == Intent.ACTION_SEND) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            return ParsedKumepoIntent(
                action = if (streamUri != null) "report_bug" else "capture_idea",
                source = "share_sheet",
                text = sharedText,
                imageUris = listOfNotNull(streamUri),
            )
        }

        // 3. System Share Sheet (Multiple Screenshots)
        if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) ?: emptyList()
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM) ?: emptyList()
            }
            return ParsedKumepoIntent(
                action = "report_bug",
                source = "share_sheet",
                imageUris = uris,
            )
        }

        return null
    }
}

/**
 * Android Quick Settings Tile (SYS-01) — Opens Kumepo Quick Capture in 1 tap.
 */
class KumepoQuickCaptureTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = "Kumepo 速记"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("kumepo://intent/capture_voice?source=tile&record=1"),
            this,
            MainActivity::class.java,
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
