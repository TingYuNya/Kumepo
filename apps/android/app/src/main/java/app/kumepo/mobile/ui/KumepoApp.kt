package app.kumepo.mobile.ui

import android.app.Activity
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.data.SyncScheduler
import app.kumepo.mobile.system.ParsedKumepoIntent
import app.kumepo.mobile.ui.components.TaskDetailPane
import app.kumepo.mobile.ui.components.TaskEditorSheet
import app.kumepo.mobile.ui.screens.AgentScreen
import app.kumepo.mobile.ui.screens.AgentState
import app.kumepo.mobile.ui.screens.CaptureScreen
import app.kumepo.mobile.ui.screens.InboxScreen
import app.kumepo.mobile.ui.screens.SettingsScreen
import app.kumepo.mobile.ui.screens.TasksScreen
import app.kumepo.mobile.ui.screens.TodayScreen
import app.kumepo.mobile.ui.theme.KumepoTheme
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Kumepo Android — v3 "Calm Utility".
 *
 * Audience-driven structure (docs/product-spec.md §1.1, §4):
 *  - 今天 / 任务 / 收件箱 serve everyday Todo users with zero jargon; tasks are editable inline.
 *  - Agent is a real client of the user's own relay (runners, runs, approvals, dispatch).
 *  - 记录 FAB opens one capture surface for text, real voice recording, screenshots and clipboard.
 * Navigation Compose provides system Predictive Back; Material3 sheets handle back natively.
 * Expanded widths (foldables / tablets) switch to a NavigationRail with a list + detail pane.
 */
private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("today", "今天", Icons.Outlined.Today),
    Tab("tasks", "任务", Icons.AutoMirrored.Outlined.FactCheck),
    Tab("inbox", "收件箱", Icons.Outlined.Inbox),
    Tab("agent", "Agent", Icons.Outlined.SmartToy),
    Tab("settings", "设置", Icons.Outlined.Settings),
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
        val snackbar = remember { SnackbarHostState() }
        var editing by remember { mutableStateOf<LocalTask?>(null) }
        var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
        var dispatchPrompt by remember { mutableStateOf<String?>(null) }
        var captureText by remember { mutableStateOf<String?>(null) }
        var captureKind by remember { mutableStateOf<String?>(null) }
        var captureRecord by remember { mutableStateOf(false) }
        val expanded = widthSizeClass != WindowWidthSizeClass.Compact

        fun message(text: String) { appScope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(text) } }

        fun toggle(task: LocalTask) {
            store.toggleDone(task)
            if (task.status != "done") {
                appScope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val r = snackbar.showSnackbar("已完成「${task.title.take(16)}」", actionLabel = "撤销", duration = SnackbarDuration.Short)
                    if (r == SnackbarResult.ActionPerformed) {
                        store.tasks.firstOrNull { it.id == task.id }?.let { store.updateTask(it.copy(status = task.status)) }
                    }
                }
            }
        }

        fun delete(task: LocalTask) {
            val removed = store.deleteTask(task)
            editing = null
            if (selectedId == task.id) selectedId = null
            appScope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val r = snackbar.showSnackbar("已删除「${task.title.take(16)}」", actionLabel = "撤销", duration = SnackbarDuration.Long)
                if (r == SnackbarResult.ActionPerformed) store.restoreTask(removed)
            }
        }

        fun openTask(task: LocalTask) {
            if (expanded) selectedId = task.id else editing = task
        }

        fun dispatch(task: LocalTask) {
            editing = null
            dispatchPrompt = buildString {
                append(task.title)
                if (task.description.isNotBlank()) append("\n\n").append(task.description)
            }
            nav.navigateTab("agent")
        }

        fun openCapture(text: String? = null, kind: String? = null, record: Boolean = false) {
            captureText = text; captureKind = kind; captureRecord = record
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
                "query_todos" -> nav.navigateTab("today")
            }
        }

        // Live agent status while connected (polling keeps relay usage inside Free-tier limits).
        LaunchedEffect(settings.isConnected, settings.workspaceId) {
            if (!settings.isConnected) { agent.clear(); return@LaunchedEffect }
            SyncScheduler.ensurePeriodic(context)
            while (true) {
                agent.refresh()
                delay(15_000)
            }
        }

        val backStack by nav.currentBackStackEntryAsState()
        val route = backStack?.destination?.route ?: "today"
        val isRoot = TABS.any { it.route == route }
        val showFab = route in setOf("today", "tasks", "inbox")

        val content: @Composable (Modifier) -> Unit = { mod ->
            NavHost(
                navController = nav,
                startDestination = "today",
                modifier = mod,
                enterTransition = { fadeIn(tween(160)) },
                exitTransition = { fadeOut(tween(120)) },
                popEnterTransition = { fadeIn(tween(160)) },
                popExitTransition = { fadeOut(tween(120)) },
            ) {
                composable("today") {
                    ListDetail(expanded, store, selectedId, settings, ::delete, ::dispatch) {
                        TodayScreen(
                            store = store,
                            settings = settings,
                            agent = agent,
                            onOpenTask = ::openTask,
                            onToggle = ::toggle,
                            onOpenAgent = { nav.navigateTab("agent") },
                            onOpenCapture = { openCapture() },
                        )
                    }
                }
                composable("tasks") {
                    ListDetail(expanded, store, selectedId, settings, ::delete, ::dispatch) {
                        TasksScreen(store, settings, onOpenTask = ::openTask, onToggle = ::toggle)
                    }
                }
                composable("inbox") {
                    InboxScreen(
                        store = store,
                        onConvert = { item ->
                            val body = (item.editedTranscript ?: item.machineTranscript ?: item.originalText).trim()
                            val fallback = when (item.sourceType) { "voice" -> "处理语音记录"; "image" -> "处理截图记录"; else -> "处理记录" }
                            val title = body.lineSequence().firstOrNull()?.take(120)?.ifBlank { null } ?: fallback
                            store.addTask(title, Dates.today(), description = body.removePrefix(title).trim())
                            store.deleteItem(item)
                            message("已转为今天的待办")
                        },
                        onDelete = { item ->
                            store.deleteItem(item)
                            appScope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                val r = snackbar.showSnackbar("已删除记录", actionLabel = "撤销")
                                if (r == SnackbarResult.ActionPerformed) store.saveItem(item)
                            }
                        },
                        onOpenCapture = { openCapture() },
                    )
                }
                composable("agent") {
                    AgentScreen(
                        settings = settings,
                        state = agent,
                        dispatchPrompt = dispatchPrompt,
                        onDispatchConsumed = { dispatchPrompt = null },
                        onOpenSettings = { nav.navigateTab("settings") },
                        onMessage = ::message,
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        settings = settings,
                        store = store,
                        onConnectionChanged = { store.reload(); selectedId = null },
                        onMessage = ::message,
                    )
                }
                composable(
                    "capture",
                    enterTransition = { slideInVertically(tween(220)) { it / 6 } + fadeIn(tween(180)) },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { slideOutVertically(tween(200)) { it / 6 } + fadeOut(tween(160)) },
                ) {
                    CaptureScreen(
                        store = store,
                        appScope = appScope,
                        initialText = captureText,
                        initialKind = captureKind,
                        autoRecord = captureRecord,
                        onClose = { nav.popBackStack() },
                        onSaved = { msg -> nav.popBackStack(); message(msg) },
                    )
                }
            }
        }

        val fab: @Composable () -> Unit = {
            if (showFab) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 68.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { openCapture(kind = if (route == "inbox") "note" else null) },
                ) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(c.accentPressed),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(c.accent),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "新记录", tint = c.onAccent, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }

        if (expanded) {
            Scaffold(
                containerColor = c.canvas,
                snackbarHost = { SnackbarHost(snackbar) },
                floatingActionButton = fab,
            ) { pad ->
                Row(Modifier.fillMaxSize().padding(pad)) {
                    if (isRoot) {
                        NavigationRail(containerColor = c.canvas, modifier = Modifier.statusBarsPadding()) {
                            Spacer(Modifier.height(8.dp))
                            Text("kumepo.", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
                            Spacer(Modifier.height(16.dp))
                            TABS.forEach { t ->
                                NavigationRailItem(
                                    selected = route == t.route,
                                    onClick = { nav.navigateTab(t.route) },
                                    icon = { TabIcon(t, store, agent) },
                                    label = { Text(t.label, fontSize = 12.sp) },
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
                snackbarHost = { SnackbarHost(snackbar) },
                floatingActionButton = fab,
                bottomBar = {
                    if (isRoot) {
                        KumepoDockBar(
                            currentRoute = route,
                            store = store,
                            agent = agent,
                            onSelect = { nav.navigateTab(it) },
                        )
                    }
                },
            ) { pad ->
                content(Modifier.fillMaxSize().padding(pad).statusBarsPadding())
            }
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
private fun KumepoDockBar(
    currentRoute: String,
    store: KumepoStore,
    agent: AgentState,
    onSelect: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    Surface(color = c.surface, modifier = Modifier.fillMaxWidth()) {
        Column {
            HorizontalDivider(color = c.hairline, thickness = 2.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TABS.forEach { t ->
                    val selected = currentRoute == t.route
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 60.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) c.accentSoft else androidx.compose.ui.graphics.Color.Transparent)
                            .then(if (selected) Modifier.border(2.dp, c.accent, RoundedCornerShape(14.dp)) else Modifier)
                            .clickable(role = Role.Tab) { onSelect(t.route) }
                            .padding(vertical = 7.dp),
                    ) {
                        TabIcon(
                            t = t,
                            store = store,
                            agent = agent,
                            tint = if (selected) c.accent else c.inkTertiary,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = t.label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) c.accent else c.inkTertiary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(t: Tab, store: KumepoStore, agent: AgentState, tint: androidx.compose.ui.graphics.Color? = null) {
    val c = LocalKumepoColors.current
    val badge = when (t.route) {
        "inbox" -> store.items.size
        "agent" -> agent.approvals.size
        else -> 0
    }
    val icon: @Composable () -> Unit = {
        if (tint != null) {
            Icon(t.icon, contentDescription = t.label, tint = tint, modifier = Modifier.size(25.dp))
        } else {
            Icon(t.icon, contentDescription = t.label, modifier = Modifier.size(25.dp))
        }
    }
    if (badge > 0) {
        BadgedBox(badge = {
            Badge(
                containerColor = if (t.route == "agent") c.warning else c.accent,
                contentColor = c.onAccent,
            ) {
                Text(if (badge > 99) "99+" else "$badge", fontSize = 10.sp)
            }
        }) { icon() }
    } else {
        icon()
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
        popUpTo("today") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
