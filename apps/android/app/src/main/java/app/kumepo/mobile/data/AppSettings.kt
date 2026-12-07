package app.kumepo.mobile.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Persistent app preferences + connection state (backed by SharedPreferences "kumepo_instance",
 * the same store KumepoSyncWorker reads). Tokens are stored only as Android Keystore ciphertext.
 * Exposed as Compose state so screens react immediately.
 */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var themeMode by mutableStateOf(prefs.getString(K_THEME, "system") ?: "system")
        private set
    var compactList by mutableStateOf(prefs.getBoolean(K_COMPACT, false))
        private set
    var reduceMotion by mutableStateOf(prefs.getBoolean(K_REDUCE_MOTION, false))
        private set
    var hideCompleted by mutableStateOf(prefs.getBoolean(K_HIDE_DONE, false))
        private set
    var planViewMode by mutableStateOf(prefs.getString(K_PLAN_MODE, "project") ?: "project")
        private set
    var planOnboardingDone by mutableStateOf(prefs.getBoolean(K_ONBOARDING_DONE, false))
        private set
    var selectedPlanProjectId by mutableStateOf(prefs.getString(K_SELECTED_PLAN_PROJECT, "") ?: "")
        private set
    var aiAutoReviewOnOpen by mutableStateOf(prefs.getBoolean(K_AI_AUTO_REVIEW, true))
        private set

    var backendUrl by mutableStateOf(prefs.getString(K_BACKEND, null))
        private set
    var workspaceId by mutableStateOf(prefs.getString(K_WORKSPACE, null))
        private set
    var workspaceName by mutableStateOf(prefs.getString(K_WORKSPACE_NAME, null))
        private set
    var userName by mutableStateOf(prefs.getString(K_USER_NAME, null))
        private set
    var lastProjectId by mutableStateOf(prefs.getString(K_LAST_PROJECT, "") ?: "")
        private set
    var lastAdapterId by mutableStateOf(prefs.getString(K_LAST_ADAPTER, "") ?: "")
        private set
    var lastModelId by mutableStateOf(prefs.getString(K_LAST_MODEL, "") ?: "")
        private set

    val isConnected: Boolean
        get() = !backendUrl.isNullOrBlank() && !workspaceId.isNullOrBlank() &&
            prefs.getString(K_ACCESS, null) != null

    /** Local DB namespace: one isolated database per backend instance (spec §2.1). */
    val dbNamespace: String
        get() = if (isConnected) backendUrl!! else "default"

    fun updateTheme(mode: String) { themeMode = mode; prefs.edit().putString(K_THEME, mode).apply() }
    fun updateCompact(v: Boolean) { compactList = v; prefs.edit().putBoolean(K_COMPACT, v).apply() }
    fun updateReduceMotion(v: Boolean) { reduceMotion = v; prefs.edit().putBoolean(K_REDUCE_MOTION, v).apply() }
    fun updateHideCompleted(v: Boolean) { hideCompleted = v; prefs.edit().putBoolean(K_HIDE_DONE, v).apply() }
    fun updatePlanViewMode(mode: String) { planViewMode = mode; prefs.edit().putString(K_PLAN_MODE, mode).apply() }
    fun updatePlanOnboardingDone(done: Boolean) { planOnboardingDone = done; prefs.edit().putBoolean(K_ONBOARDING_DONE, done).apply() }
    fun updateSelectedPlanProject(id: String) { selectedPlanProjectId = id; prefs.edit().putString(K_SELECTED_PLAN_PROJECT, id).apply() }
    fun updateAiAutoReviewOnOpen(v: Boolean) { aiAutoReviewOnOpen = v; prefs.edit().putBoolean(K_AI_AUTO_REVIEW, v).apply() }
    fun updateLastProject(id: String) { lastProjectId = id; prefs.edit().putString(K_LAST_PROJECT, id).apply() }
    fun updateLastAdapter(id: String) { lastAdapterId = id; prefs.edit().putString(K_LAST_ADAPTER, id).apply() }
    fun updateLastModel(id: String) { lastModelId = id; prefs.edit().putString(K_LAST_MODEL, id).apply() }

    fun accessToken(): String? = prefs.getString(K_ACCESS, null)?.let { KeystoreVault.decrypt(it) }
    fun refreshToken(): String? = prefs.getString(K_REFRESH, null)?.let { KeystoreVault.decrypt(it) }

    fun storeTokens(access: String, refresh: String?) {
        prefs.edit().apply {
            putString(K_ACCESS, KeystoreVault.encrypt(access))
            if (!refresh.isNullOrBlank()) putString(K_REFRESH, KeystoreVault.encrypt(refresh))
        }.apply()
    }

    fun saveConnection(url: String, wsId: String, wsName: String?, user: String?) {
        backendUrl = url
        workspaceId = wsId
        workspaceName = wsName
        userName = user
        prefs.edit()
            .putString(K_BACKEND, url)
            .putString(K_WORKSPACE, wsId)
            .putString(K_WORKSPACE_NAME, wsName)
            .putString(K_USER_NAME, user)
            .apply()
    }

    fun disconnect() {
        backendUrl = null
        workspaceId = null
        workspaceName = null
        userName = null
        prefs.edit()
            .remove(K_BACKEND).remove(K_WORKSPACE).remove(K_WORKSPACE_NAME).remove(K_USER_NAME)
            .remove(K_ACCESS).remove(K_REFRESH)
            .apply()
    }

    companion object {
        const val PREFS = "kumepo_instance"
        private const val K_THEME = "theme_mode"
        private const val K_COMPACT = "compact_list"
        private const val K_REDUCE_MOTION = "reduce_motion"
        private const val K_HIDE_DONE = "hide_completed"
        private const val K_PLAN_MODE = "plan_view_mode"
        private const val K_ONBOARDING_DONE = "plan_onboarding_done"
        private const val K_SELECTED_PLAN_PROJECT = "selected_plan_project_id"
        private const val K_AI_AUTO_REVIEW = "ai_auto_review_on_open"
        const val K_BACKEND = "backend_url"
        const val K_WORKSPACE = "workspace_id"
        private const val K_WORKSPACE_NAME = "workspace_name"
        private const val K_USER_NAME = "user_name"
        const val K_ACCESS = "encrypted_access_token"
        const val K_REFRESH = "encrypted_refresh_token"
        private const val K_LAST_PROJECT = "last_project_id"
        private const val K_LAST_ADAPTER = "last_adapter_id"
        private const val K_LAST_MODEL = "last_model_id"
    }
}

/** Schedules outbox push via WorkManager (network-constrained, exponential backoff). */
object SyncScheduler {
    private const val ONE_SHOT = "kumepo_sync_now"
    private const val PERIODIC = "kumepo_sync_periodic"

    private val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun requestSync(context: Context) {
        val req = OneTimeWorkRequestBuilder<KumepoSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(ONE_SHOT, ExistingWorkPolicy.REPLACE, req)
    }

    fun ensurePeriodic(context: Context) {
        val req = PeriodicWorkRequestBuilder<KumepoSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(ONE_SHOT)
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
    }
}
