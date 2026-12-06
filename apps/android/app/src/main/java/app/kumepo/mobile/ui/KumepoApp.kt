package app.kumepo.mobile.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.kumepo.mobile.asr.WhisperModelManager
import app.kumepo.mobile.data.KumepoLocalDb
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.system.OemAssistantRegistry
import app.kumepo.mobile.system.ParsedKumepoIntent
import app.kumepo.mobile.ui.mascot.PepoMascot
import app.kumepo.mobile.ui.mascot.PepoState
import app.kumepo.mobile.ui.theme.KumepoCardShape
import app.kumepo.mobile.ui.theme.KumepoTactileButton
import app.kumepo.mobile.ui.theme.KumepoTheme
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import kotlinx.coroutines.CancellationException

/**
 * Kumepo Native Android Compose Root (UI-01, Section 16.3 & 16.4)
 *
 * Key architectural highlights:
 * 1. TRUE Android Predictive Back:
 *    - Navigation Compose 2.8.9+ NavHost handles in-app predictive back transitions natively without any
 *      global BackHandler swallowing the stack.
 *    - Quick Capture / Voice Recording sheet uses PredictiveBackHandler with real-time `event.progress`
 *      scale + translation preview and preserves drafts on gesture cancel (`CancellationException`).
 * 2. Foldable / Tablet Adaptive Layout:
 *    - Uses WindowWidthSizeClass (NOT hardcoded device model names) to render single-pane on narrow
 *      screens and list-detail two-pane on unfolded foldables / tablets while preserving state via rememberSaveable.
 * 3. Edge-to-edge + IME padding so keyboard never occludes input fields.
 */

@Composable
fun KumepoAndroidApp(
    widthSizeClass: WindowWidthSizeClass,
    incomingIntent: ParsedKumepoIntent?,
) {
    val context = LocalContext.current
    val db = remember { KumepoLocalDb(context) }
    var darkMode by rememberSaveable { mutableStateOf(false) }
    var draftCaptureText by rememberSaveable { mutableStateOf("") }
    var isRecording by rememberSaveable { mutableStateOf(false) }
    var selectedTaskIdForPane by rememberSaveable { mutableStateOf<String?>(null) }

    val tasks = remember { mutableStateListOf<LocalTask>().apply { addAll(db.listActiveTasks()) } }
    val items = remember { mutableStateListOf<LocalCaptureItem>().apply { addAll(db.listItems()) } }

    val navController = rememberNavController()
    val isExpanded = widthSizeClass != WindowWidthSizeClass.Compact

    // Route incoming System Share / Shortcut / Widget / Tile intent into Capture screen cleanly
    LaunchedEffect(incomingIntent) {
        if (incomingIntent != null) {
            if (!incomingIntent.text.isNullOrBlank()) {
                draftCaptureText = incomingIntent.text
            }
            if (incomingIntent.action in setOf("capture_idea", "capture_voice", "create_todo", "report_bug")) {
                navController.navigate("capture") { launchSingleTop = true }
            } else if (incomingIntent.action == "query_agent") {
                navController.navigate("agents") { launchSingleTop = true }
            }
        }
    }

    KumepoTheme(darkTheme = darkMode) {
        val colors = LocalKumepoColors.current
        val navBackStack by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStack?.destination?.route ?: "today"

        Scaffold(
            containerColor = colors.bgBase,
            bottomBar = {
                if (currentRoute in setOf("today", "inbox", "projects", "agents", "settings")) {
                    NavigationBar(containerColor = colors.surfaceCard) {
                        NavigationBarItem(
                            selected = currentRoute == "today",
                            onClick = { navController.navigate("today") { launchSingleTop = true } },
                            icon = { Icon(Icons.Default.Today, contentDescription = "今天") },
                            label = { Text("今天") },
                        )
                        NavigationBarItem(
                            selected = currentRoute == "inbox",
                            onClick = { navController.navigate("inbox") { launchSingleTop = true } },
                            icon = { Icon(Icons.Default.Inbox, contentDescription = "收件箱") },
                            label = { Text("收件箱") },
                        )
                        NavigationBarItem(
                            selected = false,
                            onClick = { navController.navigate("capture") { launchSingleTop = true } },
                            icon = { Icon(Icons.Default.Add, contentDescription = "快速记录") },
                            label = { Text("记录") },
                        )
                        NavigationBarItem(
                            selected = currentRoute == "agents",
                            onClick = { navController.navigate("agents") { launchSingleTop = true } },
                            icon = { Icon(Icons.Default.Memory, contentDescription = "Agent") },
                            label = { Text("Agent") },
                        )
                        NavigationBarItem(
                            selected = currentRoute == "settings",
                            onClick = { navController.navigate("settings") { launchSingleTop = true } },
                            icon = { Icon(Icons.Default.Settings, contentDescription = "设置") },
                            label = { Text("设置") },
                        )
                    }
                }
            },
        ) { innerPadding ->
            // Native Navigation Compose NavHost with built-in Android Predictive Back support
            NavHost(
                navController = navController,
                startDestination = "today",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding(),
            ) {
                composable("today") {
                    val pepoState = when {
                        isRecording -> PepoState.RECORDING
                        tasks.isNotEmpty() && tasks.all { it.status == "done" } -> PepoState.CELEBRATING
                        else -> PepoState.IDLE
                    }

                    if (isExpanded) {
                        // Foldable / Tablet Two-Pane Master-Detail Layout (Section 16.4)
                        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                TodayListContent(
                                    tasks = tasks,
                                    pepoState = pepoState,
                                    darkMode = darkMode,
                                    onToggleDark = { darkMode = !darkMode },
                                    onQuickCapture = { navController.navigate("capture") },
                                    onAddTask = { title ->
                                        val task = LocalTask(title = title)
                                        db.upsertTaskAndEnqueueOutbox(task, "create")
                                        tasks.add(0, task)
                                    },
                                    onToggleTask = { task ->
                                        val next = task.copy(
                                            status = if (task.status == "done") "open" else "done",
                                            version = task.version + 1,
                                        )
                                        db.upsertTaskAndEnqueueOutbox(next, "update")
                                        val idx = tasks.indexOfFirst { it.id == task.id }
                                        if (idx >= 0) tasks[idx] = next
                                    },
                                    onOpenDetail = { selectedTaskIdForPane = it.id },
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(top = 12.dp)) {
                                val detailTask = tasks.firstOrNull { it.id == selectedTaskIdForPane } ?: tasks.firstOrNull()
                                if (detailTask != null) {
                                    TaskDetailPane(task = detailTask, onBack = null)
                                } else {
                                    Card(shape = KumepoCardShape, colors = CardDefaults.cardColors(containerColor = colors.surfaceCard)) {
                                        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            PepoMascot(state = PepoState.IDLE, size = 84.dp)
                                            Spacer(Modifier.height(10.dp))
                                            Text("展开态双栏视图已就绪", fontWeight = FontWeight.Bold)
                                            Text("选择左侧任意待办卡片即可查看详情或派发 Agent。", color = colors.textSecondary, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        TodayListContent(
                            tasks = tasks,
                            pepoState = pepoState,
                            darkMode = darkMode,
                            onToggleDark = { darkMode = !darkMode },
                            onQuickCapture = { navController.navigate("capture") },
                            onAddTask = { title ->
                                val task = LocalTask(title = title)
                                db.upsertTaskAndEnqueueOutbox(task, "create")
                                tasks.add(0, task)
                            },
                            onToggleTask = { task ->
                                val next = task.copy(
                                    status = if (task.status == "done") "open" else "done",
                                    version = task.version + 1,
                                )
                                db.upsertTaskAndEnqueueOutbox(next, "update")
                                val idx = tasks.indexOfFirst { it.id == task.id }
                                if (idx >= 0) tasks[idx] = next
                            },
                            onOpenDetail = { navController.navigate("task/${it.id}") },
                        )
                    }
                }

                composable(
                    route = "task/{taskId}",
                    arguments = listOf(navArgument("taskId") { type = NavType.StringType }),
                ) { entry ->
                    val id = entry.arguments?.getString("taskId")
                    val task = tasks.firstOrNull { it.id == id }
                    if (task != null) {
                        TaskDetailPane(task = task, onBack = { navController.popBackStack() })
                    }
                }

                // Quick Capture / Voice / Bug Screen with REAL PredictiveBackHandler progress animation!
                composable("capture") {
                    var backProgress by remember { mutableFloatStateOf(0f) }

                    PredictiveBackHandler(enabled = true) { backEvents ->
                        try {
                            backEvents.collect { event ->
                                // Drive live visual preview strictly from system back gesture progress
                                backProgress = event.progress
                            }
                            // Gesture committed: auto-persist draft text cleanly & return
                            if (draftCaptureText.isNotBlank() && !isRecording) {
                                val item = LocalCaptureItem(originalText = draftCaptureText.trim())
                                db.saveCaptureItem(item)
                                items.add(0, item)
                                draftCaptureText = ""
                            }
                            navController.popBackStack()
                        } catch (_: CancellationException) {
                            // User cancelled edge swipe: restore UI seamlessly with zero draft/recording loss!
                            backProgress = 0f
                        }
                    }

                    val scale = 1f - (backProgress * 0.08f)
                    val translateX = backProgress * 48f

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = translateX
                            }
                            .imePadding()
                            .navigationBarsPadding()
                            .padding(16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                            }
                            Text("快速记录 · 文字 / 语音 / Bug", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PepoMascot(
                                state = if (isRecording) PepoState.RECORDING else PepoState.ORGANIZING,
                                size = 64.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "支持离线保存、飞行模式 Whisper 本地转写，以及预测式返回手势自动保护草稿。",
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = draftCaptureText,
                            onValueChange = { draftCaptureText = it },
                            modifier = Modifier.fillMaxWidth().height(150.dp),
                            placeholder = { Text("随手记下灵感、待办，或粘贴截图描述 Bug…") },
                            shape = RoundedCornerShape(18.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KumepoTactileButton(
                                onClick = { isRecording = !isRecording },
                                containerColor = if (isRecording) colors.dangerStrong else colors.accentPeach,
                                depthColor = if (isRecording) colors.dangerDepth else Color(0xFFDC9B7F),
                                contentColor = if (isRecording) Color.White else colors.accentPeachText,
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isRecording) "停止录音" else "离线录音", fontWeight = FontWeight.Bold)
                            }
                            KumepoTactileButton(
                                onClick = {
                                    if (draftCaptureText.isNotBlank()) {
                                        val item = LocalCaptureItem(originalText = draftCaptureText.trim())
                                        db.saveCaptureItem(item)
                                        items.add(0, item)
                                        draftCaptureText = ""
                                        navController.popBackStack()
                                    }
                                },
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("保存到收件箱", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                composable("inbox") {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Text("收件箱 Inbox (${items.size})", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        Spacer(Modifier.height(12.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(items, key = { it.id }) { item ->
                                Card(
                                    shape = KumepoCardShape,
                                    colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                                    border = BorderStroke(2.dp, colors.borderDefault),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("${item.sourceType} · ${item.intentKind}", color = colors.brandStrong, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Spacer(Modifier.height(4.dp))
                                        Text(item.editedTranscript ?: item.machineTranscript ?: item.originalText)
                                    }
                                }
                            }
                        }
                    }
                }

                composable("agents") {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Text("Kumepo Hub · 远程 Agent", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        Spacer(Modifier.height(10.dp))
                        Card(
                            shape = KumepoCardShape,
                            colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                            border = BorderStroke(2.dp, colors.borderDefault),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                PepoMascot(state = PepoState.CODING, size = 68.dp)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("连接你的 Kumepo Runner", fontWeight = FontWeight.Bold)
                                    Text(
                                        "所有 Coding Agent、代码修改、Diff 和测试都在你授权的电脑运行。Cloudflare 仅做免费中继。",
                                        color = colors.textSecondary,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = colors.surfaceCode,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "$ kumepo pair --url https://<your-worker>.workers.dev --code <PAIR_CODE>\n$ kumepo start",
                                color = Color(0xFFECE9F6),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                composable("settings") {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text("设置 · ASR 模型与系统能力", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        }
                        item {
                            Card(shape = KumepoCardShape, colors = CardDefaults.cardColors(containerColor = colors.surfaceCard), border = BorderStroke(2.dp, colors.borderDefault)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("端侧离线语音模型 (whisper.cpp, SHA-256 校验)", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    WhisperModelManager.catalog.forEach { m ->
                                        Text("• ${m.displayName} (~${m.approxSizeMb} MB, ${m.languages})", fontSize = 13.sp, color = colors.textSecondary)
                                    }
                                }
                            }
                        }
                        item {
                            Card(shape = KumepoCardShape, colors = CardDefaults.cardColors(containerColor = colors.surfaceCard), border = BorderStroke(2.dp, colors.borderDefault)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("厂商智能助手适配器状态（如实协商）", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    OemAssistantRegistry.adapters.forEach { a ->
                                        Text("• ${a.vendorName} ${a.assistantName}: ${a.status.name}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("  ${a.fallbackNote}", fontSize = 12.sp, color = colors.textSecondary)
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
private fun TodayListContent(
    tasks: List<LocalTask>,
    pepoState: PepoState,
    darkMode: Boolean,
    onToggleDark: () -> Unit,
    onQuickCapture: () -> Unit,
    onAddTask: (String) -> Unit,
    onToggleTask: (LocalTask) -> Unit,
    onOpenDetail: (LocalTask) -> Unit,
) {
    val colors = LocalKumepoColors.current
    var quickTitle by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().imePadding().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("kumepo.", fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = colors.brandStrong)
            IconButton(onClick = onToggleDark) {
                Icon(if (darkMode) Icons.Default.LightMode else Icons.Default.DarkMode, contentDescription = "切换深浅模式")
            }
        }

        Spacer(Modifier.height(10.dp))
        Card(
            shape = KumepoCardShape,
            colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
            border = BorderStroke(2.dp, colors.borderDefault),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                PepoMascot(state = pepoState, size = 68.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Pepo · ${pepoState.labelZh}", fontWeight = FontWeight.Bold)
                    Text("离线优先 Todo · 预测式返回已启用", fontSize = 12.sp, color = colors.textSecondary)
                }
                KumepoTactileButton(onClick = onQuickCapture) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("速记", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = quickTitle,
                onValueChange = { quickTitle = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("添加今天的待办…") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
            KumepoTactileButton(
                onClick = {
                    if (quickTitle.isNotBlank()) {
                        onAddTask(quickTitle.trim())
                        quickTitle = ""
                    }
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = "添加")
            }
        }

        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tasks, key = { it.id }) { task ->
                val done = task.status == "done"
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (done) colors.accentGreen else colors.surfaceCard,
                    ),
                    border = BorderStroke(2.dp, colors.borderDefault),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenDetail(task) },
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = done, onCheckedChange = { onToggleTask(task) })
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                            )
                            Text("状态: ${task.status} · v${task.version}", fontSize = 12.sp, color = colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskDetailPane(task: LocalTask, onBack: (() -> Unit)?) {
    val colors = LocalKumepoColors.current
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        if (onBack != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text("任务详情", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
        Card(
            shape = KumepoCardShape,
            colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
            border = BorderStroke(2.dp, colors.borderDefault),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(task.title, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                Spacer(Modifier.height(8.dp))
                Text(task.description.ifBlank { "暂无详细描述" }, color = colors.textSecondary)
                Spacer(Modifier.height(12.dp))
                Text("ID: ${task.id} · Version: ${task.version}", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }
    }
}
