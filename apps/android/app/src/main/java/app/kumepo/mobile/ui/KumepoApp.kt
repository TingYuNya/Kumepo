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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.DeviceAiClient
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.data.RelayClient
import app.kumepo.mobile.data.SyncScheduler
import app.kumepo.mobile.system.ParsedKumepoIntent
import app.kumepo.mobile.ui.components.DockDestination
import app.kumepo.mobile.ui.components.KumepoFloatingDockOverlay
import app.kumepo.mobile.ui.components.KumepoNavIcon
import app.kumepo.mobile.ui.components.KumepoNavIconKind
import app.kumepo.mobile.ui.components.KumepoToastKind
import app.kumepo.mobile.ui.components.KumepoTopToastHost
import app.kumepo.mobile.ui.components.PlanOnboardingOverlay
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
import app.kumepo.mobile.ui.screens.UnifiedProject
import app.kumepo.mobile.ui.theme.KumepoTheme
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Kumepo Android — v7 Warm Apricot-Coral & Honey Macaron with Floating Pill Navigation.
 *
 * Structure:
 *  - Floating Pill Dock (3 tabs): 计划 (今天 / 全部 / 灵感) · Agent (项目与模型选择 / Runner / 审批) · 我的 (Pepo 概览与设置)
 *  - Detached Rightmost Circular `+` Button: expands a curved semi-arc radial selector (新建文本 / 快捷录音 / 截图).
 *  - No floating bottom-right FAB covering task cards.
 *  - Expanded widths (foldables / tablets) switch to a NavigationRail with list + detail panes.
 */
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
        var aiReviewBusy by remember { mutableStateOf(false) }
        val relay = remember(settings) { RelayClient(settings) }
        val expanded = widthSizeClass != WindowWidthSizeClass.Compact

        fun message(text: String) {
            val kind = when {
                text.contains("失败") || text.contains("错误") || text.contains("无法") -> KumepoToastKind.Delete
                text.startsWith("已完成") || text.startsWith("已采纳") || text.startsWith("已保存") || text.contains("已转为") -> KumepoToastKind.Done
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
                    store.tasks.firstOrNull { it.id == task.id }?.let { store.updateTask(it.copy(status = prevStatus)) }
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

        fun convertCaptureItem(item: LocalCaptureItem, targetProjectId: String? = null) {
            val body = (item.editedTranscript ?: item.machineTranscript ?: item.originalText).trim()
            val fallback = when (item.sourceType) {
                "voice" -> "处理语音灵感"
                "image" -> "处理截图灵感"
                else -> "处理灵感"
            }
            val title = body.lineSequence().firstOrNull()?.take(120)?.ifBlank { null } ?: fallback
            val projectId = targetProjectId ?: item.projectId ?: settings.selectedPlanProjectId.takeIf { it.isNotBlank() && it != "__unassigned__" }
            store.addTask(title, Dates.today(), description = body.removePrefix(title).trim(), projectId = projectId)
            store.deleteItem(item)
            message("灵感已转为实心待办")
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
                    val res = if (cloudProvider != null && !wsId.isNullOrBlank()) {
                        relay.reviewProject(
                            ws = wsId,
                            providerId = cloudProvider.id,
                            projectName = proj.name,
                            projectDescription = proj.description,
                            deadlineDate = proj.deadlineDate,
                            tasks = projTasks,
                            inspirations = projItems,
                        )
                    } else {
                        val prof = settings.localAiProfile
                        DeviceAiClient.reviewProject(
                            baseUrl = prof.baseUrl,
                            apiKey = settings.localAiApiKey().orEmpty(),
                            model = prof.defaultModel,
                            projectName = proj.name,
                            projectDescription = proj.description,
                            deadlineDate = proj.deadlineDate,
                            tasks = projTasks,
                            inspirations = projItems,
                        )
                    }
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
                            )
                            addedCount++
                        }
                    }
                    val prunedItems = projItems.filter { it.id in res.obsoleteItemIds }
                    prunedItems.forEach { store.deleteItem(it) }

                    when {
                        prunedItems.isNotEmpty() -> {
                            val label = buildString {
                                append("AI 已自动清理 ${prunedItems.size} 条已落地灵感")
                                if (addedCount > 0) append("，新增 $addedCount 条建议卡")
                            }
                            toast.show(
                                message = label,
                                kind = KumepoToastKind.Done,
                                actionLabel = "撤销",
                                durationMs = 4800L,
                            ) {
                                prunedItems.forEach { store.saveItem(it) }
                            }
                        }
                        addedCount > 0 -> message("AI 巡检完成：新增 $addedCount 条虚线建议卡")
                        else -> message("AI 巡检完成：当前项目清单已很清晰")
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
            captureText = text
            captureKind = kind
            captureRecord = record
            capturePickImage = pickImage
            nav.navigate("capture") { launchSingleTop = true }
        }

        // System entry points: widgets, tiles, share sheet, deep links (spec §17).
        LaunchedEffect(incomingIntent) {
            val i = incomingIntent ?: return@LaunchedEffect
            when (i.action) {
                "capture_idea", "create_todo" -> openCapture(i.text, if (i.action == "create_todo") "todo" else "idea")
                "capture_voice" -> openCapture(i.text, "note", record = i.autoStartRecording)
                "report_bug" -> openCapture(i.text, "bug")
                "query_agent", "approve_task", "dispatch_agent" -> nav.navigateTab("agent")
                "query_todos" -> nav.navigateTab("plan")
            }
        }

        // Live agent status while connected (polling keeps relay usage inside Free-tier limits).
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
                    ListDetail(expanded, store, selectedId, settings, ::delete, { dispatch(it) }) {
                        PlanScreen(
                            store = store,
                            settings = settings,
                            agent = agent,
                            aiReviewBusy = aiReviewBusy,
                            onOpenTask = ::openTask,
                            onToggle = ::toggle,
                            onAcceptSuggestion = { t ->
                                store.acceptAiSuggestion(t)
                                message("已采纳为实心待办")
                            },
                            onDismissSuggestion = { t ->
                                delete(t)
                            },
                            onDispatchTask = ::dispatch,
                            onConvertItem = ::convertCaptureItem,
                            onDispatchItem = ::dispatchCaptureItem,
                            onDeleteItem = ::deleteCaptureItem,
                            onAiReviewProject = ::aiReviewProject,
                            onMessage = ::message,
                        )
                    }
                }
                composable("agent") {
                    AgentScreen(
                        settings = settings,
                        state = agent,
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
                        defaultProjectId = settings.selectedPlanProjectId.takeIf { it.isNotBlank() && it != "__unassigned__" },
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
                Scaffold(
                    containerColor = c.canvas,
                ) { pad ->
                    Row(Modifier.fillMaxSize().padding(pad)) {
                        if (isRoot) {
                            NavigationRail(containerColor = c.canvas, modifier = Modifier.statusBarsPadding()) {
                                Spacer(Modifier.height(10.dp))
                                Text("kumepo.", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary)
                                Spacer(Modifier.height(14.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (c.isDark) c.accent else Color(0xFFE46442))
                                        .clickable(role = Role.Button) { openCapture(kind = "todo") },
                                ) {
                                    KumepoNavIcon(KumepoNavIconKind.PLUS, active = true, size = 24.dp)
                                }
                                Spacer(Modifier.height(16.dp))
                                DOCK_TABS.forEach { t ->
                                    val selected = route == t.route
                                    val badge = when (t.route) {
                                        "plan" -> store.items.size
                                        "agent" -> agent.approvals.size
                                        else -> 0
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { nav.navigateTab(t.route) },
                                        icon = {
                                            if (badge > 0) {
                                                BadgedBox(badge = {
                                                    Badge(containerColor = c.accent, contentColor = c.onAccent) {
                                                        Text(if (badge > 99) "99+" else "$badge", fontSize = 10.sp)
                                                    }
                                                }) {
                                                    KumepoNavIcon(t.icon, active = selected, size = 26.dp)
                                                }
                                            } else {
                                                KumepoNavIcon(t.icon, active = selected, size = 26.dp)
                                            }
                                        },
                                        label = { Text(t.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = c.accent,
                                            selectedTextColor = c.accent,
                                            indicatorColor = c.accentSoft,
                                            unselectedIconColor = c.inkTertiary,
                                            unselectedTextColor = c.inkTertiary,
                                        ),
                                    )
                                }
                            }
                            VerticalDivider(color = c.hairline)
                        }
                        content(Modifier.fillMaxSize().statusBarsPadding())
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
                        onQuickVoice = { openCapture(kind = "note", record = true) },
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

@Composable
private fun ListDetail(
    expanded: Boolean,
    store: KumepoStore,
    selectedId: String?,
    settings: AppSettings,
    onDelete: (LocalTask) -> Unit,
    onDispatch: (LocalTask) -> Unit,
    list: @Composable () -> Unit,
) {
    if (!expanded) {
        list()
        return
    }
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).widthIn(max = 640.dp).fillMaxHeight()) { list() }
        Box(Modifier.weight(1f).fillMaxHeight().padding(top = 16.dp, end = 16.dp, bottom = 16.dp)) {
            TaskDetailPane(
                task = store.tasks.firstOrNull { it.id == selectedId },
                canDispatch = settings.isConnected,
                onSave = store::updateTask,
                onDelete = onDelete,
                onDispatch = onDispatch,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo("plan") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
