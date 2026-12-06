package app.kumepo.mobile.system

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.kumepo.mobile.MainActivity

/**
 * Unified Kumepo Intent Gateway & OEM Assistant Adapter Layer (SYS-01, SYS-02, Section 17)
 *
 * Strictly enforces security boundary: external assistants only pass typed intent parameters.
 * Sensitive commands (dispatch_agent, approve_task, cancel_task) always require explicit user unlock/confirmation.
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
 * Honest OEM Assistant Adapter Capability Interface (Section 17.3).
 * Never fakes unauthorized OEM SDK integrations; falls back cleanly to standard Android shortcuts/share/tile.
 */
enum class OemIntegrationStatus { SUPPORTED_VIA_STANDARD_ANDROID, PENDING_VENDOR_SDK_APPROVAL, NOT_AVAILABLE }

interface OemAssistantAdapter {
    val vendorName: String
    val assistantName: String
    val status: OemIntegrationStatus
    val fallbackNote: String
}

object OemAssistantRegistry {
    val adapters: List<OemAssistantAdapter> = listOf(
        object : OemAssistantAdapter {
            override val vendorName = "Xiaomi"
            override val assistantName = "小爱同学 (XiaoAi)"
            override val status = OemIntegrationStatus.PENDING_VENDOR_SDK_APPROVAL
            override val fallbackNote = "Uses standard Android App Shortcuts, Quick Settings Tile & Share Sheet until vendor skill review."
        },
        object : OemAssistantAdapter {
            override val vendorName = "OPPO"
            override val assistantName = "小布助手 (Breeno)"
            override val status = OemIntegrationStatus.PENDING_VENDOR_SDK_APPROVAL
            override val fallbackNote = "Uses standard Android App Shortcuts, Glance Widgets & Share Sheet; foldable adaptive UI verified via WindowSizeClass."
        },
        object : OemAssistantAdapter {
            override val vendorName = "vivo"
            override val assistantName = "蓝心小 V (BlueLM)"
            override val status = OemIntegrationStatus.PENDING_VENDOR_SDK_APPROVAL
            override val fallbackNote = "Uses standard Android App Shortcuts, Quick Settings Tile & Share Sheet."
        },
        object : OemAssistantAdapter {
            override val vendorName = "Huawei"
            override val assistantName = "小艺 (Celia)"
            override val status = OemIntegrationStatus.PENDING_VENDOR_SDK_APPROVAL
            override val fallbackNote = "Android fallback via standard shortcuts; HarmonyOS NEXT requires separate native client evaluation."
        },
    )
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
