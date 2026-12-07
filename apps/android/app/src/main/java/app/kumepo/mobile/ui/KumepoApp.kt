package app.kumepo.mobile.ui

import android.app.Activity
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.kumepo.mobile.asr.AudioPlaybackController
import app.kumepo.mobile.asr.KumepoAsrDispatcher
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.DeviceAiClient
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.data.RelayClient
import app.kumepo.mobile.data.SyncScheduler
import app.kumepo.mobile.data.TodoExporter
import app.kumepo.mobile.system.ParsedKumepoIntent
import app.kumepo.mobile.ui.components.DockDestination
import app.kumepo.mobile.ui.components.KumepoFloatingDockOverlay
import app.kumepo.mobile.ui.components.KumepoNavIcon
import app.kumepo.mobile.ui.components.KumepoNavIconKind
import app.kumepo.mobile.ui.components.KumepoToastKind
import app.kumepo.mobile.ui.components.KumepoTopToastHost
import app.kumepo.mobile.ui.components.PlanOnboardingOverlay
import app.kumepo.mobile.ui.components.QuickAddRow
import app.kumepo.mobile.ui.components.TaskDetailPane
import app.kumepo.mobile.ui.components.TaskEditorSheet
import app.kumepo.mobile.ui.components.rememberKumepoToastState
import app.kumepo.mobile.ui.screens.AgentScreen
import app.kumepo.mobile.ui.screens.AgentState
import app.kumepo.mobile.ui.screens.ApiConfigScreen
import app.kumepo.mobile.ui.screens.AppSettingsScreen
import app.kumepo.mobile.ui.screens.CaptureScreen
import app.kumepo.mobile.ui.screens.MeScreen
import app.kumepo.mobile.ui.screens.PlanScreen
import app.kumepo.mobile.ui.screens.UNASSIGNED_PROJECT_ID
import app.kumepo.mobile.ui.screens.UnifiedProject
import app.kumepo.mobile.ui.screens.mergeUnifiedProjects
import app.kumepo.mobile.ui.screens.sortPlanTasks
import app.kumepo.mobile.ui.theme.ButtonVariant
import app.kumepo.mobile.ui.theme.KumepoButton
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.KumepoTheme
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private val DOCK_TABS = listOf(
    DockDestination("plan", "计划", KumepoNavIconKind.PLAN),
    DockDestination("agent", "Agent", KumepoNavIconKind.AGENT),
    DockDestination("me", "我的", KumepoNavIconKind.ME),
)

@Composable
fun KumepoAndroidApp(
    widthSizeClass: WindowWidthSizeClass,
    incomingIntent: ParsedKumepoIntent?,
) {
    val context = LocalContext.current
    val settings = remember { AppSettings(context) }
    val store = remember { KumepoStore(context, settings) }
    val agent = remember { AgentState(settings) }
    val appScope = rememberCoroutineScope()
    val dark = when (settings.themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    DisposableEffect(Unit) {
        onDispose { AudioPlaybackController.stop() }
    }

    KumepoTheme(darkTheme = dark, reduceMotion = settings.reduceMotion) {
        val c = LocalKumepoColors.current
        val view = LocalView.current
        SideEffect {
            (view.context as? Activity)?.window?.let { w ->
                WindowCompat.getInsetsController(w, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }

        val nav = rememberNavController()
        val toast = rememberKumepoToastState()
        var editing by remember { mutableStateOf<LocalTask?>(null) }
        var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
        var dispatchPrompt by remember { mutableStateOf<String?>(null) }
        var dispatchProjectId by remember { mutableStateOf<String?>(null) }
        var captureText by remember { mutableStateOf<String?>(null) }
        var captureKind by remember { mutableStateOf<String?>(null) }
        var captureRecord by remember { mutableStateOf(false) }
        var capturePickImage by remember { mutableStateOf(false) }
        var arcMenuOpen by remember { mutableStateOf(false) }
        var railAddMenuOpen by remember { mutableStateOf(false) }
        var aiReviewBusy by remember { mutableStateOf(false) }
        val relay = remember(settings) { RelayClient(settings) }
        val expanded = widthSizeClass != WindowWidthSizeClass.Compact

        fun message(text: String) {
            val kind = when {
                text.contains("失败") || text.contains("错误") || text.contains("无法") -> KumepoToastKind.Delete
                text.startsWith("已完成") || text.startsWith("已采纳") || text.startsWith("已保存") || text.contains("已转为") || text.startsWith("测速完成") -> KumepoToastKind.Done
                else -> KumepoToastKind.Info
            }
            toast.show(text, kind = kind)
        }

        fun toggle(task: LocalTask) {
            val prevStatus = task.status
            store.toggleDone(task)
            if (prevStatus != "done") {
                toast.show(
                    message = "已完成「${task.title}」",
                    kind = KumepoToastKind.Done,
                    actionLabel = "撤销",
                    durationMs = 4200L,
                ) {
                    store.tasks.firstOrNull { it.id == task.id }?.let { store.updateTask(it.copy(status = prevStatus, completedAt = null)) }
                }
            }
        }

        fun delete(task: LocalTask) {
            val removed = store.deleteTask(task)
            editing = null
            if (selectedId == task.id) selectedId = null
            toast.show(
                message = "已删除「${task.title}」",
                kind = KumepoToastKind.Delete,
                actionLabel = "撤销",
                durationMs = 4800L,
            ) {
                store.restoreTask(removed)
            }
        }

        fun clearCompleted(list: List<LocalTask>) {
            val removed = store.clearCompletedTasks(list)
            if (removed.isEmpty()) return
            if (removed.any { it.id == selectedId }) selectedId = null
            toast.show(
                message = "已清空 ${removed.size} 条已完成任务",
                kind = KumepoToastKind.Delete,
                actionLabel = "撤销",
                durationMs = 5000L,
            ) {
                store.restoreTasks(removed)
            }
        }

        fun deleteProject(proj: UnifiedProject) {
            if (proj.isRemote) {
                val wsId = settings.workspaceId
                if (wsId.isNullOrBlank()) {
                    message("未连接到工作区，无法删除云端项目")
                    return
                }
                appScope.launch {
                    try {
                        relay.deleteProject(wsId, proj.id)
                        store.deleteProjectById(proj.id)
                        agent.refresh()
                        message("已删除云端项目「${proj.name}」（原任务保留在未归类）")
                    } catch (e: Exception) {
                        message("删除云端项目失败：${e.message ?: "请检查权限"}")
                    }
                }
            } else {
                store.deleteProjectById(proj.id)
                message("已删除项目「${proj.name}」（原任务保留在未归类）")
            }
        }

        fun convertCaptureItem(item: LocalCaptureItem, targetProjectId: String? = null) {
            val body = (item.editedTranscript ?: item.machineTranscript ?: item.originalText).trim()
            val fallback = when (item.sourceType) {
                "voice" -> "处理语音灵感"
                "image" -> "处理截图灵感"
                else -> "处理灵感"
            }
            val title = body.lineSequence().firstOrNull()?.take(120)?.ifBlank { null } ?: fallback
            val projectId = targetProjectId ?: item.projectId ?: settings.selectedPlanProjectId.takeIf { it.isNotBlank() && it != UNASSIGNED_PROJECT_ID }
            val cat = if (item.intentKind in setOf("requirement", "bug")) item.intentKind else "todo"
            store.addTask(
                title = title,
                date = null,
                priority = if (cat == "bug") "high" else "none",
                description = body.removePrefix(title).trim(),
                projectId = projectId,
                category = cat,
            )
            store.deleteItem(item)
            message("灵感已转为实心待办")
        }

        fun retranscribeCaptureItem(item: LocalCaptureItem) {
            val wav = item.audioFilePath
            if (wav.isNullOrBlank() || !File(wav).exists()) {
                message("未找到原始录音文件")
                return
            }
            if (!KumepoAsrDispatcher.hasFileTranscriber(context, settings)) {
                message("请先在「设置 → 配置 API」中指定语音识别模型")
                return
            }
            store.saveItem(item.copy(asrStatus = "transcribing"))
            appScope.launch {
                val updated = runCatching { KumepoAsrDispatcher.transcribeWav(context, settings, File(wav)) }
                    .fold(
                        onSuccess = { r ->
                            message("语音转写完成（${r.elapsedMs} ms）")
                            item.copy(machineTranscript = r.text, asrStatus = "transcribed")
                        },
                        onFailure = { err ->
                            val reason = (err.message ?: "请检查网络或 API Key").take(60)
                            message("语音转写失败：$reason")
                            item.copy(asrStatus = "failed:$reason")
                        },
                    )
                store.saveItem(updated)
            }
        }

        fun dispatchCaptureItem(item: LocalCaptureItem, targetProjectId: String? = null) {
            if (!settings.isConnected) {
                message("请先在「我的」中连接实例并配对电脑")
                nav.navigateTab("me")
                return
            }
            val body = (item.editedTranscript ?: item.machineTranscript ?: item.originalText).trim()
            dispatchProjectId = targetProjectId ?: settings.lastProjectId.takeIf { it.isNotBlank() }
            dispatchPrompt = body.ifBlank { "调研并落地这条灵感记录" }
            nav.navigateTab("agent")
        }

        fun deleteCaptureItem(item: LocalCaptureItem) {
            store.deleteItem(item)
            toast.show(
                message = "已删除灵感卡片",
                kind = KumepoToastKind.Delete,
                actionLabel = "撤销",
                durationMs = 4500L,
            ) {
                store.saveItem(item)
            }
        }

        fun aiReviewProject(
            proj: UnifiedProject,
            projTasks: List<LocalTask>,
            projItems: List<LocalCaptureItem>,
        ) {
            val wsId = settings.workspaceId
            val cloudProvider = if (settings.isConnected && !wsId.isNullOrBlank()) {
                agent.providers.firstOrNull { it.credentialLocation == "cloud_gateway" }
                    ?: agent.providers.firstOrNull()
            } else {
                null
            }
            val useLocalAi = cloudProvider == null && settings.isLocalAiConfigured
            if (cloudProvider == null && !useLocalAi) {
                message("请先在「设置 → 本地消息处理 API 模型」配置模型，或连接自托管实例")
                return
            }
            if (aiReviewBusy) return
            aiReviewBusy = true
            appScope.launch {
                try {
                    val (res, modelUsed) = if (cloudProvider != null && !wsId.isNullOrBlank()) {
                        relay.reviewProject(
                            ws = wsId,
                            providerId = cloudProvider.id,
                            projectName = proj.name,
                            projectDescription = proj.description,
                            deadlineDate = proj.deadlineDate,
                            tasks = projTasks,
                            inspirations = projItems,
                        ) to cloudProvider.defaultModel
                    } else {
                        DeviceAiClient.reviewProjectRouted(
                            settings = settings,
                            projectName = proj.name,
                            projectDescription = proj.description,
                            deadlineDate = proj.deadlineDate,
                            tasks = projTasks,
                            inspirations = projItems,
                        )
                    }

                    // 1. Apply AI priority & category classifications to existing open tasks
                    var classifiedCount = 0
                    res.taskClassifications.forEach { cls ->
                        val target = store.tasks.firstOrNull { it.id == cls.id && it.status != "done" } ?: return@forEach
                        if (target.category != cls.category || target.priority != cls.priority) {
                            store.updateTask(target.copy(category = cls.category, priority = cls.priority))
                            classifiedCount++
                        }
                    }

                    // 2. Add non-duplicate AI-suggested dashed cards
                    val existingTitles = projTasks.map { it.title.trim().lowercase() }.toSet()
                    var addedCount = 0
                    res.suggestedTasks.forEach { sug ->
                        if (sug.title.trim().lowercase() !in existingTitles) {
                            store.addTask(
                                title = sug.title,
                                date = null,
                                priority = sug.priority,
                                description = sug.rationale,
                                projectId = proj.id,
                                status = "ai_suggested",
                                category = sug.category,
                            )
                            addedCount++
                        }
                    }

                    // 3. Auto-prune obsolete inspirations (with Undo)
                    val prunedItems = projItems.filter { it.id in res.obsoleteItemIds }
                    prunedItems.forEach { store.deleteItem(it) }

                    val summaryParts = buildList {
                        if (classifiedCount > 0) add("分级归类 $classifiedCount 项")
                        if (addedCount > 0) add("新增 $addedCount 条建议")
                        if (prunedItems.isNotEmpty()) add("清理 ${prunedItems.size} 条已落地灵感")
                    }
                    when {
                        prunedItems.isNotEmpty() -> {
                            toast.show(
                                message = "AI 巡检（$modelUsed）：${summaryParts.joinToString("，")}",
                                kind = KumepoToastKind.Done,
                                actionLabel = "撤销清理",
                                durationMs = 4800L,
                            ) {
                                prunedItems.forEach { store.saveItem(it) }
                            }
                        }
                        summaryParts.isNotEmpty() -> message("AI 巡检（$modelUsed）：${summaryParts.joinToString("，")}")
                        else -> message("AI 巡检完成（$modelUsed）：当前项目清单已很清晰")
                    }
                } catch (e: Exception) {
                    message("AI 巡检失败：${e.message ?: "请检查模型配置"}")
                } finally {
                    aiReviewBusy = false
                }
            }
        }

        fun openTask(task: LocalTask) {
            if (expanded) selectedId = task.id else editing = task
        }

        fun dispatch(task: LocalTask, targetProjectId: String? = null) {
            editing = null
            if (!settings.isConnected) {
                message("请先在「我的」中连接实例并配对电脑")
                nav.navigateTab("me")
                return
            }
            dispatchProjectId = targetProjectId ?: settings.lastProjectId.takeIf { it.isNotBlank() }
            if (!targetProjectId.isNullOrBlank()) {
                settings.updateLastProject(targetProjectId)
            }
            dispatchPrompt = buildString {
                append(task.title)
                if (task.description.isNotBlank()) append("\n\n").append(task.description)
            }
            nav.navigateTab("agent")
        }

        fun openCapture(
            text: String? = null,
            kind: String? = null,
            record: Boolean = false,
            pickImage: Boolean = false,
        ) {
            arcMenuOpen = false
            railAddMenuOpen = false
            captureText = text
            captureKind = kind
            captureRecord = record
            capturePickImage = pickImage
            nav.navigate("capture") { launchSingleTop = true }
        }

        LaunchedEffect(incomingIntent) {
            val i = incomingIntent ?: return@LaunchedEffect
            when (i.action) {
                "capture_idea", "create_todo" -> openCapture(i.text, if (i.action == "create_todo") "todo" else "idea")
                "capture_voice" -> openCapture(i.text, "idea", record = i.autoStartRecording)
                "report_bug" -> openCapture(i.text, "bug")
                "query_agent", "approve_task", "dispatch_agent" -> nav.navigateTab("agent")
                "query_todos" -> nav.navigateTab("plan")
            }
        }

        LaunchedEffect(settings.isConnected, settings.workspaceId) {
            if (!settings.isConnected) {
                agent.clear()
                return@LaunchedEffect
            }
            SyncScheduler.ensurePeriodic(context)
            while (true) {
                agent.refresh()
                delay(15_000)
            }
        }

        val backStack by nav.currentBackStackEntryAsState()
        val route = backStack?.destination?.route ?: "plan"
        val isRoot = DOCK_TABS.any { it.route == route }

        val fluidEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
        val navDur = if (settings.reduceMotion) 0 else 240
        val content: @Composable (Modifier) -> Unit = { mod ->
            NavHost(
                navController = nav,
                startDestination = "plan",
                modifier = mod,
                enterTransition = { fadeIn(tween(navDur, easing = fluidEase)) },
                exitTransition = { fadeOut(tween((navDur * 0.75f).toInt(), easing = fluidEase)) },
                popEnterTransition = { fadeIn(tween(navDur, easing = fluidEase)) },
                popExitTransition = { fadeOut(tween((navDur * 0.75f).toInt(), easing = fluidEase)) },
            ) {
                composable("plan") {
                    FoldablePlanWorkspace(
                        expanded = expanded,
                        store = store,
                        settings = settings,
                        agent = agent,
                        selectedId = selectedId,
                        aiReviewBusy = aiReviewBusy,
                        onClearSelected = { selectedId = null },
                        onDeleteTask = ::delete,
                        onDispatchTask = { t -> dispatch(t) },
                        onConvertItem = { item, pid -> convertCaptureItem(item, pid) },
                        onDeleteItem = ::deleteCaptureItem,
                        onAiReview = ::aiReviewProject,
                        onMessage = ::message,
                    ) {
                        PlanScreen(
                            store = store,
                            settings = settings,
                            agent = agent,
                            aiReviewBusy = aiReviewBusy,
                            activeAgentDisplayName = agent.preferredAgentDisplayName,
                            onOpenTask = ::openTask,
                            onToggle = ::toggle,
                            onDeleteTask = ::delete,
                            onClearCompleted = ::clearCompleted,
                            onAcceptSuggestion = { t ->
                                store.acceptAiSuggestion(t)
                                message("已采纳为实心待办")
                            },
                            onDismissSuggestion = { t -> delete(t) },
                            onDispatchTask = ::dispatch,
                            onConvertItem = ::convertCaptureItem,
                            onDispatchItem = ::dispatchCaptureItem,
                            onRetranscribeItem = ::retranscribeCaptureItem,
                            onDeleteItem = ::deleteCaptureItem,
                            onDeleteProject = ::deleteProject,
                            onAiReviewProject = ::aiReviewProject,
                            onMessage = ::message,
                        )
                    }
                }
                composable("agent") {
                    AgentScreen(
                        settings = settings,
                        state = agent,
                        expanded = expanded,
                        dispatchPrompt = dispatchPrompt,
                        dispatchTargetProjectId = dispatchProjectId,
                        onDispatchConsumed = { dispatchPrompt = null; dispatchProjectId = null },
                        onSwitchWorkspace = { ws ->
                            val url = settings.backendUrl ?: return@AgentScreen
                            settings.saveConnection(url, ws.id, ws.name, settings.userName)
                            store.reload()
                            selectedId = null
                            appScope.launch { agent.refresh() }
                            message("已切换到 ${ws.name}")
                        },
                        onOpenPairing = { nav.navigateTab("me") },
                        onMessage = ::message,
                    )
                }
                composable("me") {
                    MeScreen(
                        settings = settings,
                        store = store,
                        agent = agent,
                        onOpenSettings = { nav.navigate("settings") { launchSingleTop = true } },
                        onConnectionChanged = { store.reload(); selectedId = null },
                        onMessage = ::message,
                    )
                }
                composable(
                    "settings",
                    enterTransition = { slideInVertically(tween(if (settings.reduceMotion) 0 else 260, easing = fluidEase)) { it / 10 } + fadeIn(tween(navDur, easing = fluidEase)) },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { slideOutVertically(tween(if (settings.reduceMotion) 0 else 200, easing = fluidEase)) { it / 10 } + fadeOut(tween((navDur * 0.8f).toInt(), easing = fluidEase)) },
                ) {
                    AppSettingsScreen(
                        settings = settings,
                        store = store,
                        onBack = { nav.popBackStack() },
                        onReopenOnboarding = {
                            settings.updatePlanOnboardingDone(false)
                            nav.popBackStack()
                        },
                        onOpenApiConfig = { target ->
                            nav.navigate("api_config/$target") { launchSingleTop = true }
                        },
                        onMessage = ::message,
                    )
                }
                composable(
                    "api_config/{target}",
                    enterTransition = { slideInVertically(tween(if (settings.reduceMotion) 0 else 240, easing = fluidEase)) { it / 10 } + fadeIn(tween(navDur, easing = fluidEase)) },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { slideOutVertically(tween(if (settings.reduceMotion) 0 else 190, easing = fluidEase)) { it / 10 } + fadeOut(tween((navDur * 0.8f).toInt(), easing = fluidEase)) },
                ) { entry ->
                    val target = entry.arguments?.getString("target") ?: "local_ai"
                    ApiConfigScreen(
                        target = target,
                        settings = settings,
                        onBack = { nav.popBackStack() },
                        onMessage = ::message,
                    )
                }
                composable(
                    "capture",
                    enterTransition = { slideInVertically(tween(if (settings.reduceMotion) 0 else 280, easing = fluidEase)) { it / 8 } + fadeIn(tween(navDur, easing = fluidEase)) },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { slideOutVertically(tween(if (settings.reduceMotion) 0 else 220, easing = fluidEase)) { it / 8 } + fadeOut(tween((navDur * 0.8f).toInt(), easing = fluidEase)) },
                ) {
                    CaptureScreen(
                        store = store,
                        settings = settings,
                        appScope = appScope,
                        initialText = captureText,
                        initialKind = captureKind,
                        defaultProjectId = settings.selectedPlanProjectId.takeIf { it.isNotBlank() && it != UNASSIGNED_PROJECT_ID },
                        autoRecord = captureRecord,
                        autoPickImage = capturePickImage,
                        onClose = { nav.popBackStack() },
                        onSaved = { msg -> nav.popBackStack(); message(msg) },
                    )
                }
            }
        }

        if (!settings.planOnboardingDone) {
            PlanOnboardingOverlay(
                initialMode = settings.planViewMode,
                onConfirm = { mode ->
                    settings.updatePlanViewMode(mode)
                    settings.updatePlanOnboardingDone(true)
                },
            )
            return@KumepoTheme
        }

        Box(Modifier.fillMaxSize().background(c.canvas)) {
            if (expanded) {
                // Foldable / Tablet Expanded Mode: Content on Left, Right-Hand Thumb-Friendly Navigation Rail on RIGHT!
                Scaffold(
                    containerColor = c.canvas,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { pad ->
                    Row(Modifier.fillMaxSize().padding(pad)) {
                        content(Modifier.weight(1f).fillMaxHeight().statusBarsPadding())
                        if (isRoot) {
                            VerticalDivider(color = c.hairline, thickness = 1.dp)
                            RightFoldableNavigationRail(
                                destinations = DOCK_TABS,
                                currentRoute = route,
                                inboxBadgeCount = store.items.size,
                                approvalBadgeCount = agent.approvals.size,
                                addMenuOpen = railAddMenuOpen,
                                onToggleAddMenu = { railAddMenuOpen = !railAddMenuOpen },
                                onDismissAddMenu = { railAddMenuOpen = false },
                                onSelectRoute = { nav.navigateTab(it) },
                                onNewText = { openCapture(kind = "todo") },
                                onQuickVoice = { openCapture(kind = "idea", record = true) },
                                onPickScreenshot = { openCapture(kind = "bug", pickImage = true) },
                            )
                        }
                    }
                }
            } else {
                Scaffold(
                    containerColor = c.canvas,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { pad ->
                    content(Modifier.fillMaxSize().padding(pad).statusBarsPadding())
                }

                if (isRoot) {
                    KumepoFloatingDockOverlay(
                        destinations = DOCK_TABS,
                        currentRoute = route,
                        inboxBadgeCount = store.items.size,
                        approvalBadgeCount = agent.approvals.size,
                        menuOpen = arcMenuOpen,
                        onOpenMenu = { arcMenuOpen = true },
                        onCloseMenu = { arcMenuOpen = false },
                        onSelectRoute = { nav.navigateTab(it) },
                        onNewText = { openCapture(kind = "todo") },
                        onQuickVoice = { openCapture(kind = "idea", record = true) },
                        onPickScreenshot = { openCapture(kind = "bug", pickImage = true) },
                    )
                }
            }

            KumepoTopToastHost(
                state = toast,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        editing?.let { task ->
            TaskEditorSheet(
                task = task,
                canDispatch = settings.isConnected,
                onDismiss = { updated ->
                    updated?.let(store::updateTask)
                    editing = null
                },
                onDelete = ::delete,
                onDispatch = { t ->
                    if (t != task) store.updateTask(t)
                    dispatch(t)
                },
            )
        }
    }
}

/**
 * Shadow-free Right-Side Navigation Rail for unfolded Foldables & Tablets:
 *  - Placed ergonomically on the RIGHT edge for effortless right-thumb navigation.
 *  - Bottom-right flat coral `+` button keeps folded-mode muscle memory and exposes all 3 capture actions.
 */
@Composable
private fun RightFoldableNavigationRail(
    destinations: List<DockDestination>,
    currentRoute: String,
    inboxBadgeCount: Int,
    approvalBadgeCount: Int,
    addMenuOpen: Boolean,
    onToggleAddMenu: () -> Unit,
    onDismissAddMenu: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onNewText: () -> Unit,
    onQuickVoice: () -> Unit,
    onPickScreenshot: () -> Unit,
) {
    val c = LocalKumepoColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(80.dp)
            .fillMaxHeight()
            .background(c.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 14.dp, horizontal = 8.dp),
    ) {
        Text(
            text = "kumepo.",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = c.accent,
            maxLines = 1,
        )

        Spacer(Modifier.weight(1f))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            destinations.forEach { dest ->
                val selected = currentRoute == dest.route
                val badge = when (dest.route) {
                    "plan" -> inboxBadgeCount
                    "agent" -> approvalBadgeCount
                    else -> 0
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) c.accentSoft else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelectRoute(dest.route) }
                        .padding(vertical = 10.dp),
                ) {
                    val iconBlock: @Composable () -> Unit = {
                        KumepoNavIcon(dest.icon, active = selected, size = 25.dp)
                    }
                    if (badge > 0) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = if (dest.route == "agent") c.warning else c.accent,
                                    contentColor = c.onAccent,
                                ) {
                                    Text(if (badge > 99) "99+" else "$badge", fontSize = 10.sp)
                                }
                            },
                        ) { iconBlock() }
                    } else {
                        iconBlock()
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = dest.label,
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) c.accent else c.inkTertiary,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Bottom-right flat `+` capture trigger with 3-option popover (Text / Voice / Screenshot)
        Box {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(if (c.isDark) c.accent else Color(0xFFE46442))
                    .clickable(role = Role.Button, onClick = onToggleAddMenu),
            ) {
                KumepoNavIcon(KumepoNavIconKind.PLUS, active = true, size = 26.dp)
            }
            DropdownMenu(
                expanded = addMenuOpen,
                onDismissRequest = onDismissAddMenu,
                containerColor = c.surface,
            ) {
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = c.accent, modifier = Modifier.size(18.dp)) },
                    text = { Text("新建待办 / 需求 / 灵感", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary) },
                    onClick = onNewText,
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.Mic, null, tint = c.accent, modifier = Modifier.size(18.dp)) },
                    text = { Text("快捷录音与转写", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary) },
                    onClick = onQuickVoice,
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.Image, null, tint = c.accent, modifier = Modifier.size(18.dp)) },
                    text = { Text("截图新建 Bug", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary) },
                    onClick = onPickScreenshot,
                )
            }
        }
    }
}

/**
 * Smart Two-Pane Plan Workspace for unfolded Foldables & Tablets:
 *  - Left Pane: full Plan card feed.
 *  - Right Pane: Live TaskDetailPane when editing a card, OR Project Smart Overview +
 *    Quick Add + One-Tap Export + Inspiration Fast-Triage (never an empty placeholder!).
 */
@Composable
private fun FoldablePlanWorkspace(
    expanded: Boolean,
    store: KumepoStore,
    settings: AppSettings,
    agent: AgentState,
    selectedId: String?,
    aiReviewBusy: Boolean,
    onClearSelected: () -> Unit,
    onDeleteTask: (LocalTask) -> Unit,
    onDispatchTask: (LocalTask) -> Unit,
    onConvertItem: (LocalCaptureItem, String?) -> Unit,
    onDeleteItem: (LocalCaptureItem) -> Unit,
    onAiReview: (UnifiedProject, List<LocalTask>, List<LocalCaptureItem>) -> Unit,
    onMessage: (String) -> Unit,
    list: @Composable () -> Unit,
) {
    if (!expanded) {
        list()
        return
    }
    val c = LocalKumepoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selectedTask = store.tasks.firstOrNull { it.id == selectedId }
    val unifiedProjects = remember(store.projects.toList(), agent.projects.toList()) {
        mergeUnifiedProjects(store.projects.toList(), agent.projects.toList())
    }
    val activeProject = unifiedProjects.firstOrNull { it.id == settings.selectedPlanProjectId }
        ?: unifiedProjects.firstOrNull()
    val scopedTasks = if (activeProject != null) {
        sortPlanTasks(store.tasks.filter { it.projectId == activeProject.id })
    } else {
        sortPlanTasks(store.tasks.toList())
    }
    val scopedItems = if (activeProject != null) {
        store.items.filter { it.projectId == activeProject.id }
    } else {
        store.items.toList()
    }

    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1.06f).fillMaxHeight()) { list() }
        Box(
            Modifier
                .weight(0.94f)
                .fillMaxHeight()
                .padding(top = 12.dp, end = 14.dp, bottom = 14.dp),
        ) {
            if (selectedTask != null) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    ) {
                        Text("卡片详情", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.inkSecondary, modifier = Modifier.weight(1f))
                        Text(
                            "返回项目概览",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.accentSoft)
                                .clickable(role = Role.Button, onClick = onClearSelected)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    TaskDetailPane(
                        task = selectedTask,
                        canDispatch = settings.isConnected,
                        onSave = { store.updateTask(it); onMessage("已保存任务") },
                        onDelete = onDeleteTask,
                        onDispatch = onDispatchTask,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                Surface(
                    shape = KumepoShapes.card,
                    color = c.surface,
                    border = BorderStroke(1.2.dp, c.hairline),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val activeCount = scopedTasks.count { it.status != "done" && it.status != "ai_suggested" }
                    val bugCount = scopedTasks.count { it.status != "done" && it.category == "bug" }
                    val reqCount = scopedTasks.count { it.status != "done" && it.category == "requirement" }
                    val doneCount = scopedTasks.count { it.status == "done" }
                    val projectTitle = activeProject?.name ?: "全部项目概览"
                    val ddlLabel = activeProject?.deadlineDate?.let { Dates.parse(it) }?.let { d ->
                        val days = Dates.daysUntil(d)
                        when {
                            days < 0 -> "已逾期 ${-days} 天"
                            days == 0L -> "今天截止"
                            else -> "DDL 剩 $days 天 (${d.monthValue}/${d.dayOfMonth})"
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                    ) {
                        Text("工作台概览", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = c.accent)
                        Spacer(Modifier.height(2.dp))
                        Text(projectTitle, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = c.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (ddlLabel != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(ddlLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.inkSecondary)
                        }

                        Spacer(Modifier.height(14.dp))
                        // Compact metric tiles
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            StatTile("待办", "$activeCount", c.accent, Modifier.weight(1f))
                            StatTile("需求", "$reqCount", c.honey, Modifier.weight(1f))
                            StatTile("Bug", "$bugCount", c.danger, Modifier.weight(1f))
                            StatTile("已完成", "$doneCount", c.inkTertiary, Modifier.weight(1f))
                        }

                        Spacer(Modifier.height(14.dp))
                        // Quick inline add right inside right pane
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(KumepoShapes.control)
                                .background(c.canvas)
                                .border(1.2.dp, c.hairline, KumepoShapes.control),
                        ) {
                            QuickAddRow(placeholder = "快速添加到「$projectTitle」…") { text ->
                                store.addTask(title = text.trim(), date = null, projectId = activeProject?.id)
                                onMessage("已添加到「$projectTitle」")
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        // One-tap Export & AI Review shortcuts
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            KumepoButton(
                                text = "导出长图",
                                icon = Icons.Outlined.Image,
                                variant = ButtonVariant.Secondary,
                                compact = true,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        TodoExporter.savePngToGallery(context, projectTitle, ddlLabel, scopedTasks, scopedItems)
                                            .onSuccess(onMessage)
                                            .onFailure { onMessage("导出长图失败：${it.message}") }
                                    }
                                },
                            )
                            KumepoButton(
                                text = "导出表格",
                                icon = Icons.Outlined.TableChart,
                                variant = ButtonVariant.Secondary,
                                compact = true,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        TodoExporter.saveCsvToDownloads(context, projectTitle, scopedTasks, scopedItems)
                                            .onSuccess(onMessage)
                                            .onFailure { onMessage("导出表格失败：${it.message}") }
                                    }
                                },
                            )
                        }

                        if (activeProject != null) {
                            Spacer(Modifier.height(8.dp))
                            KumepoButton(
                                text = if (aiReviewBusy) "AI 巡检中…" else "AI 智能巡检与分类",
                                icon = Icons.Outlined.AutoAwesome,
                                variant = ButtonVariant.Tonal,
                                compact = true,
                                enabled = !aiReviewBusy,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onAiReview(activeProject, scopedTasks, scopedItems) },
                            )
                        }

                        // Inspiration fast-triage queue in right pane
                        if (scopedItems.isNotEmpty()) {
                            Spacer(Modifier.height(18.dp))
                            Text("置顶灵感速理（${scopedItems.size}）", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = c.honey)
                            Spacer(Modifier.height(8.dp))
                            scopedItems.take(6).forEach { item ->
                                val body = (item.editedTranscript ?: item.machineTranscript ?: item.originalText).trim()
                                    .ifBlank { "语音/截图灵感" }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .clip(KumepoShapes.chip)
                                        .background(c.honeySoft)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = body,
                                        fontSize = 13.5.sp,
                                        color = c.inkPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(c.surface)
                                            .clickable { onDeleteItem(item) },
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = "划掉", tint = c.inkSecondary, modifier = Modifier.size(15.dp))
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(c.accent)
                                            .clickable { onConvertItem(item, activeProject?.id) },
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = "设为待办", tint = c.onAccent, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    val c = LocalKumepoColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(KumepoShapes.chip)
            .background(c.canvas)
            .border(1.dp, c.hairline, KumepoShapes.chip)
            .padding(vertical = 10.dp, horizontal = 6.dp),
    ) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = tint)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = c.inkTertiary)
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo("plan") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
