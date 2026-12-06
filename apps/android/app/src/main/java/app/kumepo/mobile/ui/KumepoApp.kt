package app.kumepo.mobile.ui

import android.app.Activity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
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
import app.kumepo.mobile.media.ImageSanitizer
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
 * Kumepo Native Android Compose UI (Section 16 — Cozy Macaron + Tactile Press + Pro Agent View)
 *
 * Highlights:
 * - Floating capsule bottom bar with center chunky 3D quick-capture button
 * - Original 2D Pepo bear mascot driven strictly by real state
 * - True Android Predictive Back (NavHost built-in + custom PredictiveBackHandler on Capture)
 * - Foldable adaptive list-detail two-pane layout via WindowWidthSizeClass
 * - Monospace high-density Agent log / unified diff / tool approval cards (explicitly labeled when in demo mode)
 */

@Composable
fun KumepoAndroidApp(
    widthSizeClass: WindowWidthSizeClass,
    incomingIntent: ParsedKumepoIntent?,
) {
    val context = LocalContext.current
    val db = remember { KumepoLocalDb(context) }
    var darkMode by rememberSaveable { mutableStateOf(false) }
    var compactMode by rememberSaveable { mutableStateOf(false) }
    var reduceMotion by rememberSaveable { mutableStateOf(false) }
    var draftCaptureText by rememberSaveable { mutableStateOf("") }
    var captureKind by rememberSaveable { mutableStateOf("auto") }
    var isRecording by rememberSaveable { mutableStateOf(false) }
    var screenshotBadge by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTaskIdForPane by rememberSaveable { mutableStateOf<String?>(null) }
    var demoApprovalStatus by rememberSaveable { mutableStateOf("pending") }
    var highDensityLogs by rememberSaveable { mutableStateOf(false) }
    var backendUrlDraft by rememberSaveable { mutableStateOf("https://kumepo-relay.<your-subdomain>.workers.dev") }

    val tasks = remember { mutableStateListOf<LocalTask>().apply { addAll(db.listActiveTasks()) } }
    val items = remember { mutableStateListOf<LocalCaptureItem>().apply { addAll(db.listItems()) } }

    // Seed clearly labeled [Demo] items ONLY on fresh empty local preview if user taps Load Demo or on initial showcase
    fun seedLabeledDemoData() {
        if (tasks.isNotEmpty()) return
        val demoTasks = listOf(
            LocalTask(
                title = "适配折叠屏展开态双栏与输入法 Insets",
                description = "验证折叠屏展开/合拢与键盘弹出时底部按钮无遮挡 [Demo 体验卡片]",
                status = "open",
                priority = "high",
                allDayDate = "今天",
            ),
            LocalTask(
                title = "端侧 Whisper 离线语音模型下载与校验",
                description = "确认 ggml-tiny-q5_1 (~31MB) 的 SHA-256 校验与飞行模式转写 [Demo 体验卡片]",
                status = "in_progress",
                priority = "medium",
                allDayDate = "今天",
            ),
            LocalTask(
                title = "买牛奶与蓝莓，晚上整理周计划",
                description = "日常个人待办，完全不依赖云端或 AI [Demo 体验卡片]",
                status = "done",
                priority = "low",
                allDayDate = "今天",
            ),
        )
        demoTasks.forEach { t ->
            db.upsertTaskAndEnqueueOutbox(t, "create")
            tasks.add(t)
        }
        val demoItem = LocalCaptureItem(
            sourceType = "voice",
            intentKind = "idea",
            originalText = "通勤时想到一个点子：在 Agent Hub 里支持单手折叠 Diff 区块并一键通过审批。[Demo 语音转写]",
            asrStatus = "transcribed",
        )
        db.saveCaptureItem(demoItem)
        items.add(demoItem)
    }

    val navController = rememberNavController()
    val isExpanded = widthSizeClass != WindowWidthSizeClass.Compact

    LaunchedEffect(incomingIntent) {
        if (incomingIntent != null) {
            if (!incomingIntent.text.isNullOrBlank()) {
                draftCaptureText = incomingIntent.text
            }
            if (incomingIntent.action == "report_bug") captureKind = "bug"
            if (incomingIntent.action in setOf("capture_idea", "capture_voice", "create_todo", "report_bug")) {
                navController.navigate("capture") { launchSingleTop = true }
            } else if (incomingIntent.action == "query_agent") {
                navController.navigate("agents") { launchSingleTop = true }
            }
        }
    }

    KumepoTheme(darkTheme = darkMode, reduceMotion = reduceMotion) {
        val view = LocalView.current
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkMode
                controller.isAppearanceLightNavigationBars = !darkMode
            }
        }
        val colors = LocalKumepoColors.current
        val navBackStack by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStack?.destination?.route ?: "today"
        val showBottomNav = currentRoute in setOf("today", "inbox", "agents", "settings")

        Scaffold(
            containerColor = colors.bgBase,
            bottomBar = {
                if (showBottomNav) {
                    KumepoFloatingBottomBar(
                        currentRoute = currentRoute,
                        onNavigate = { route ->
                            navController.navigate(route) {
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onQuickCapture = {
                            navController.navigate("capture") { launchSingleTop = true }
                        },
                    )
                }
            },
        ) { innerPadding ->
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
                        tasks.any { it.status == "in_progress" } -> PepoState.ORGANIZING
                        else -> PepoState.IDLE
                    }

                    if (isExpanded) {
                        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                TodayScreenContent(
                                    tasks = tasks,
                                    inboxCount = items.size,
                                    pepoState = pepoState,
                                    darkMode = darkMode,
                                    compactMode = compactMode,
                                    onToggleDark = { darkMode = !darkMode },
                                    onToggleCompact = { compactMode = !compactMode },
                                    onQuickVoice = {
                                        captureKind = "auto"
                                        navController.navigate("capture")
                                    },
                                    onQuickBug = {
                                        captureKind = "bug"
                                        navController.navigate("capture")
                                    },
                                    onLoadDemo = { seedLabeledDemoData() },
                                    onAddTask = { title, priority ->
                                        val task = LocalTask(title = title, priority = priority, allDayDate = "今天")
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
                                    TaskDetailScreen(
                                        task = detailTask,
                                        onBack = null,
                                        onDispatchAgent = { navController.navigate("agents") },
                                    )
                                } else {
                                    EmptyDetailPlaceholder()
                                }
                            }
                        }
                    } else {
                        TodayScreenContent(
                            tasks = tasks,
                            inboxCount = items.size,
                            pepoState = pepoState,
                            darkMode = darkMode,
                            compactMode = compactMode,
                            onToggleDark = { darkMode = !darkMode },
                            onToggleCompact = { compactMode = !compactMode },
                            onQuickVoice = {
                                captureKind = "auto"
                                navController.navigate("capture")
                            },
                            onQuickBug = {
                                captureKind = "bug"
                                navController.navigate("capture")
                            },
                            onLoadDemo = { seedLabeledDemoData() },
                            onAddTask = { title, priority ->
                                val task = LocalTask(title = title, priority = priority, allDayDate = "今天")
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
                        TaskDetailScreen(
                            task = task,
                            onBack = { navController.popBackStack() },
                            onDispatchAgent = { navController.navigate("agents") },
                        )
                    }
                }

                // Quick Capture / Voice / Screenshot Bug Sheet with REAL PredictiveBackHandler!
                composable("capture") {
                    var backProgress by remember { mutableFloatStateOf(0f) }

                    val photoPicker = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.PickVisualMedia(),
                    ) { uri ->
                        if (uri != null) {
                            val sanitized = ImageSanitizer.compressAndStripExif(context, uri)
                            screenshotBadge = if (sanitized != null) {
                                "已压缩截图 ${sanitized.width}×${sanitized.height} (${sanitized.bytes.size / 1024} KiB · EXIF 已清除)"
                            } else {
                                "截图体积超限，请裁剪后重试"
                            }
                        }
                    }

                    PredictiveBackHandler(enabled = true) { backEvents ->
                        try {
                            backEvents.collect { event -> backProgress = event.progress }
                            if (draftCaptureText.isNotBlank() && !isRecording) {
                                val item = LocalCaptureItem(
                                    sourceType = if (screenshotBadge != null) "image" else "text",
                                    intentKind = captureKind,
                                    originalText = draftCaptureText.trim(),
                                )
                                db.saveCaptureItem(item)
                                items.add(0, item)
                                draftCaptureText = ""
                                screenshotBadge = null
                            }
                            navController.popBackStack()
                        } catch (_: CancellationException) {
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
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                            }
                            Text("快速记录", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = colors.textPrimary)
                            Spacer(Modifier.weight(1f))
                            MacaronPill(
                                text = "预测式返回保护草稿",
                                bg = colors.accentBlue,
                                fg = colors.accentBlueText,
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Card(
                            shape = KumepoCardShape,
                            colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                            border = BorderStroke(2.dp, colors.borderDefault),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                PepoMascot(
                                    state = if (isRecording) PepoState.RECORDING else if (captureKind == "bug") PepoState.VERIFYING else PepoState.ORGANIZING,
                                    size = 66.dp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (isRecording) "Pepo 正在本地录音…" else "随时记下灵感、待办或截图 Bug",
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = "离线先持久化，支持飞行模式端侧转写与自动剥离 EXIF。",
                                        fontSize = 12.sp,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "auto" to "✨ 自动分类",
                                "todo" to "☑️ 待办 Todo",
                                "idea" to "💡 灵感 Idea",
                                "bug" to "🪲 报告 Bug",
                            ).forEach { (k, label) ->
                                val selected = captureKind == k
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) colors.brandPrimary else colors.surfaceCard,
                                    border = BorderStroke(2.dp, if (selected) colors.brandStrong else colors.borderDefault),
                                    modifier = Modifier.clickable { captureKind = k },
                                ) {
                                    Text(
                                        text = label,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (selected) Color(0xFF251C3A) else colors.textPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = draftCaptureText,
                            onValueChange = { draftCaptureText = it },
                            modifier = Modifier.fillMaxWidth().height(155.dp),
                            placeholder = {
                                Text(
                                    if (captureKind == "bug") "描述遇到的现象（例如：折叠屏展开后底部按钮挡住输入框）…"
                                    else "说出或写下任何灵感、任务或链接…",
                                )
                            },
                            shape = RoundedCornerShape(20.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.surfaceCard,
                                unfocusedContainerColor = colors.surfaceCard,
                                focusedBorderColor = colors.brandStrong,
                                unfocusedBorderColor = colors.borderDefault,
                            ),
                        )

                        AnimatedVisibility(visible = isRecording) {
                            RecordingWaveformBanner()
                        }

                        if (screenshotBadge != null) {
                            Spacer(Modifier.height(8.dp))
                            MacaronPill(text = screenshotBadge!!, bg = colors.accentGreen, fg = colors.accentGreenText)
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KumepoTactileButton(
                                onClick = { isRecording = !isRecording },
                                containerColor = if (isRecording) colors.dangerStrong else colors.accentPeach,
                                depthColor = if (isRecording) colors.dangerDepth else Color(0xFFDC9B7F),
                                contentColor = if (isRecording) Color.White else colors.accentPeachText,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isRecording) "停止录音" else "离线录音", fontWeight = FontWeight.Bold)
                            }
                            KumepoTactileButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                containerColor = colors.accentBlue,
                                depthColor = Color(0xFF76B4D8),
                                contentColor = colors.accentBlueText,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("添加截图", fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        KumepoTactileButton(
                            onClick = {
                                if (draftCaptureText.isNotBlank() || screenshotBadge != null) {
                                    val textToSave = draftCaptureText.trim().ifBlank { screenshotBadge ?: "语音/截图记录" }
                                    val item = LocalCaptureItem(
                                        sourceType = if (screenshotBadge != null) "image" else if (isRecording) "voice" else "text",
                                        intentKind = captureKind,
                                        originalText = textToSave,
                                        asrStatus = if (isRecording) "saved" else null,
                                    )
                                    db.saveCaptureItem(item)
                                    items.add(0, item)
                                    if (captureKind == "todo") {
                                        val task = LocalTask(title = textToSave.take(80), allDayDate = "今天", priority = "medium")
                                        db.upsertTaskAndEnqueueOutbox(task, "create")
                                        tasks.add(0, task)
                                    }
                                    draftCaptureText = ""
                                    screenshotBadge = null
                                    isRecording = false
                                    navController.popBackStack()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (captureKind == "bug") "保存 Bug 卡片（保留原图）"
                                else if (captureKind == "todo") "保存并直接生成待办"
                                else "保存到收件箱 Inbox",
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }

                // INBOX SCREEN
                composable("inbox") {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column {
                                    Text("收件箱 Inbox", fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = colors.textPrimary)
                                    Text("所有原始灵感、语音转写与截图均独立保存", fontSize = 13.sp, color = colors.textSecondary)
                                }
                                MacaronPill(text = "${items.size} 条", bg = colors.accentYellow, fg = colors.accentYellowText)
                            }
                        }

                        if (items.isEmpty()) {
                            item {
                                Card(
                                    shape = KumepoCardShape,
                                    colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                                    border = BorderStroke(2.dp, colors.borderDefault),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        PepoMascot(state = PepoState.ORGANIZING, size = 88.dp)
                                        Spacer(Modifier.height(10.dp))
                                        Text("收件箱还是空的", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                        Text("点击底部中央紫色 + 按钮随手记录文字、语音或 Bug 截图。", color = colors.textSecondary, fontSize = 13.sp)
                                    }
                                }
                            }
                        } else {
                            items(items, key = { it.id }) { item ->
                                Card(
                                    shape = KumepoCardShape,
                                    colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                                    border = BorderStroke(2.dp, colors.borderDefault),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.padding(16.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            MacaronPill(text = item.sourceType.uppercase(), bg = colors.accentYellow, fg = colors.accentYellowText)
                                            MacaronPill(text = item.intentKind, bg = colors.accentBlue, fg = colors.accentBlueText)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = item.editedTranscript ?: item.machineTranscript ?: item.originalText,
                                            color = colors.textPrimary,
                                            fontSize = 15.sp,
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            KumepoTactileButton(
                                                onClick = {
                                                    val t = LocalTask(
                                                        title = item.originalText.take(72),
                                                        description = item.originalText,
                                                        priority = "medium",
                                                        allDayDate = "今天",
                                                    )
                                                    db.upsertTaskAndEnqueueOutbox(t, "create")
                                                    tasks.add(0, t)
                                                    navController.navigate("today")
                                                },
                                                containerColor = colors.accentGreen,
                                                depthColor = Color(0xFF85C49A),
                                                contentColor = colors.accentGreenText,
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("转为 Todo", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // AGENT HUB SCREEN (Lody / Paseo-inspired Pro Agent Stream, Diff & Approval)
                composable("agents") {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("Kumepo Hub", fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = colors.textPrimary)
                                    Text("远程控制你电脑上的 Coding Agent", fontSize = 13.sp, color = colors.textSecondary)
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surfaceCard,
                                    border = BorderStroke(1.5.dp, colors.borderDefault),
                                    modifier = Modifier.clickable { highDensityLogs = !highDensityLogs },
                                ) {
                                    Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(15.dp), tint = colors.brandStrong)
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (highDensityLogs) "标准密度" else "高密度 Diff", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Runner Status Card
                        item {
                            Card(
                                shape = KumepoCardShape,
                                colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                                border = BorderStroke(2.dp, colors.borderDefault),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PepoMascot(
                                        state = if (demoApprovalStatus == "pending") PepoState.APPROVAL else PepoState.CODING,
                                        size = 72.dp,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("本地 Runner 连接", fontWeight = FontWeight.ExtraBold)
                                            MacaronPill(text = "未配对 · UI 预览", bg = colors.accentYellow, fg = colors.accentYellowText)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Cloudflare 仅做免费中继；全部代码写入与测试均在授权电脑的 Git Worktree 执行。",
                                            fontSize = 12.sp,
                                            color = colors.textSecondary,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MacaronPill(text = "ACP", bg = colors.accentBlue, fg = colors.accentBlueText)
                                            MacaronPill(text = "Codex", bg = colors.accentGreen, fg = colors.accentGreenText)
                                            MacaronPill(text = "Claude Code", bg = colors.brandPrimary, fg = Color(0xFF251C3A))
                                        }
                                    }
                                }
                            }
                        }

                        // Clearly Labeled Approval Card Preview (Section 12.6 & Rule 4)
                        item {
                            Card(
                                shape = KumepoCardShape,
                                colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                                border = BorderStroke(2.dp, if (demoApprovalStatus == "pending") colors.dangerStrong else colors.borderDefault),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.Shield, contentDescription = null, tint = colors.dangerStrong, modifier = Modifier.size(18.dp))
                                        Text("工具审批预览 [UI 样式样例]", fontWeight = FontWeight.ExtraBold)
                                        Spacer(Modifier.weight(1f))
                                        MacaronPill(
                                            text = when (demoApprovalStatus) {
                                                "approved" -> "已批准"
                                                "denied" -> "已拒绝"
                                                else -> "待审批"
                                            },
                                            bg = if (demoApprovalStatus == "approved") colors.accentGreen else colors.accentPeach,
                                            fg = if (demoApprovalStatus == "approved") colors.accentGreenText else colors.accentPeachText,
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text("Tool: fs/write_text_file · Risk: medium · Worktree: kumepo/run_demo", fontSize = 12.sp, color = colors.textSecondary)
                                    Spacer(Modifier.height(8.dp))
                                    // Crisp Monospace Diff Preview (Zero cartoon obstruction!)
                                    Surface(
                                        color = colors.surfaceCode,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(Modifier.padding(12.dp)) {
                                            val fontSize = if (highDensityLogs) 11.sp else 12.5.sp
                                            Text("@@ -18,4 +18,6 @@ KumepoInputBar.kt", color = Color(0xFFA8D5EF), fontFamily = FontFamily.Monospace, fontSize = fontSize)
                                            Text("-  Modifier.fillMaxWidth()", color = Color(0xFFFFB0B8), fontFamily = FontFamily.Monospace, fontSize = fontSize)
                                            Text("+  Modifier.fillMaxWidth()", color = Color(0xFFA9E8BF), fontFamily = FontFamily.Monospace, fontSize = fontSize)
                                            Text("+      .imePadding()", color = Color(0xFFA9E8BF), fontFamily = FontFamily.Monospace, fontSize = fontSize)
                                            Text("+      .navigationBarsPadding()", color = Color(0xFFA9E8BF), fontFamily = FontFamily.Monospace, fontSize = fontSize)
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        KumepoTactileButton(
                                            onClick = { demoApprovalStatus = "approved" },
                                            containerColor = colors.accentGreen,
                                            depthColor = Color(0xFF85C49A),
                                            contentColor = colors.accentGreenText,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("仅本次批准", fontWeight = FontWeight.Bold)
                                        }
                                        KumepoTactileButton(
                                            onClick = { demoApprovalStatus = "denied" },
                                            containerColor = colors.dangerStrong,
                                            depthColor = colors.dangerDepth,
                                            contentColor = Color.White,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("拒绝执行", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        // Real Pairing Command Card
                        item {
                            Surface(
                                color = colors.surfaceCode,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(14.dp)) {
                                    Text("电脑端配对真实 Runner：", color = Color(0xFFD8CEFA), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "$ kumepo pair --url https://<your-worker>.workers.dev --code <CODE>\n$ kumepo projects add --project-id <ID> --path /path/to/repo\n$ kumepo start",
                                        color = Color(0xFFECE9F6),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.5.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                // SETTINGS SCREEN
                composable("settings") {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text("设置 Settings", fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = colors.textPrimary)
                        }
                        item {
                            Card(shape = KumepoCardShape, colors = CardDefaults.cardColors(containerColor = colors.surfaceCard), border = BorderStroke(2.dp, colors.borderDefault)) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("外观与无障碍", fontWeight = FontWeight.ExtraBold)
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text("深色模式 Dark Mode", modifier = Modifier.weight(1f))
                                        Switch(checked = darkMode, onCheckedChange = { darkMode = it })
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text("减少动态效果 Reduce Motion", modifier = Modifier.weight(1f))
                                        Switch(checked = reduceMotion, onCheckedChange = { reduceMotion = it })
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text("紧凑卡片模式", modifier = Modifier.weight(1f))
                                        Switch(checked = compactMode, onCheckedChange = { compactMode = it })
                                    }
                                }
                            }
                        }
                        item {
                            Card(shape = KumepoCardShape, colors = CardDefaults.cardColors(containerColor = colors.surfaceCard), border = BorderStroke(2.dp, colors.borderDefault)) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("自托管 Cloudflare Relay 地址", fontWeight = FontWeight.ExtraBold)
                                    Text("不同实例 URL 拥有独立数据库与 Android Keystore 令牌隔离。", fontSize = 12.sp, color = colors.textSecondary)
                                    OutlinedTextField(
                                        value = backendUrlDraft,
                                        onValueChange = { backendUrlDraft = it },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                }
                            }
                        }
                        item {
                            Card(shape = KumepoCardShape, colors = CardDefaults.cardColors(containerColor = colors.surfaceCard), border = BorderStroke(2.dp, colors.borderDefault)) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("端侧离线语音模型 (whisper.cpp · SHA-256 校验)", fontWeight = FontWeight.ExtraBold)
                                    WhisperModelManager.catalog.forEach { m ->
                                        Text("• ${m.displayName} (~${m.approxSizeMb} MB)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("  ${m.languages} · ${m.license}", fontSize = 11.5.sp, color = colors.textSecondary)
                                    }
                                }
                            }
                        }
                        item {
                            Card(shape = KumepoCardShape, colors = CardDefaults.cardColors(containerColor = colors.surfaceCard), border = BorderStroke(2.dp, colors.borderDefault)) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("厂商智能助手能力协商（诚实状态）", fontWeight = FontWeight.ExtraBold)
                                    OemAssistantRegistry.adapters.forEach { a ->
                                        Text("• ${a.vendorName} ${a.assistantName} — ${a.status.name}", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text("  ${a.fallbackNote}", fontSize = 11.5.sp, color = colors.textSecondary)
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
private fun KumepoFloatingBottomBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onQuickCapture: () -> Unit,
) {
    val colors = LocalKumepoColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surfaceCard,
            border = BorderStroke(2.dp, colors.borderDefault),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomNavTab("今天", Icons.Default.Today, currentRoute == "today") { onNavigate("today") }
                BottomNavTab("收件箱", Icons.Default.Inbox, currentRoute == "inbox") { onNavigate("inbox") }

                // Center Chunky Duolingo-Style Tactile Quick-Capture Button
                KumepoTactileButton(
                    onClick = onQuickCapture,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "快速记录", modifier = Modifier.size(22.dp))
                }

                BottomNavTab("Agent", Icons.Default.Memory, currentRoute == "agents") { onNavigate("agents") }
                BottomNavTab("设置", Icons.Default.Settings, currentRoute == "settings") { onNavigate("settings") }
            }
        }
    }
}

@Composable
private fun BottomNavTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalKumepoColors.current
    val tint = if (selected) colors.brandStrong else colors.textSecondary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .defaultMinSize(minWidth = 54.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.brandPrimary.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, color = tint)
    }
}

@Composable
private fun MacaronPill(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(12.dp), color = bg) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun RecordingWaveformBanner() {
    val colors = LocalKumepoColors.current
    val transition = rememberInfiniteTransition(label = "wave")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "bar",
    )
    Spacer(Modifier.height(10.dp))
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.accentPeach,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(colors.dangerStrong))
            Text("录音中 · 16 kHz PCM 本地安全保存", color = colors.accentPeachText, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            Spacer(Modifier.weight(1f))
            listOf(0.6f, 1.0f, 0.75f, 0.9f, 0.5f).forEachIndexed { idx, base ->
                val h = (10f + 16f * base * if (idx % 2 == 0) pulse else (1.35f - pulse)).dp
                Box(Modifier.width(4.dp).height(h).clip(RoundedCornerShape(3.dp)).background(colors.accentPeachText))
            }
        }
    }
}

@Composable
private fun TodayScreenContent(
    tasks: List<LocalTask>,
    inboxCount: Int,
    pepoState: PepoState,
    darkMode: Boolean,
    compactMode: Boolean,
    onToggleDark: () -> Unit,
    onToggleCompact: () -> Unit,
    onQuickVoice: () -> Unit,
    onQuickBug: () -> Unit,
    onLoadDemo: () -> Unit,
    onAddTask: (String, String) -> Unit,
    onToggleTask: (LocalTask) -> Unit,
    onOpenDetail: (LocalTask) -> Unit,
) {
    val colors = LocalKumepoColors.current
    var quickTitle by rememberSaveable { mutableStateOf("") }
    val pendingCount = tasks.count { it.status != "done" }
    val doneCount = tasks.count { it.status == "done" }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Brand Lockup Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = buildAnnotatedString {
                            append("kumepo")
                            withStyle(SpanStyle(color = colors.brandStrong)) { append(".") }
                        },
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 27.sp,
                        color = colors.textPrimary,
                    )
                    MacaronPill(text = "本地优先", bg = colors.accentGreen, fg = colors.accentGreenText)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleCompact) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "切换视图密度", tint = colors.brandStrong)
                    }
                    IconButton(onClick = onToggleDark) {
                        Icon(
                            if (darkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "切换深浅模式",
                            tint = colors.textPrimary,
                        )
                    }
                }
            }
        }

        // Cozy Pepo Hero Card
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                border = BorderStroke(2.dp, colors.borderDefault),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PepoMascot(state = pepoState, size = 78.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Pepo · ${pepoState.labelZh}", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = colors.textPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "让每一个小小的灵感，都有发生的可能。",
                                fontSize = 12.5.sp,
                                color = colors.textSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MacaronPill(text = "待办 $pendingCount", bg = colors.accentBlue, fg = colors.accentBlueText)
                                MacaronPill(text = "完成 $doneCount", bg = colors.accentGreen, fg = colors.accentGreenText)
                                MacaronPill(text = "收件箱 $inboxCount", bg = colors.accentYellow, fg = colors.accentYellowText)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        KumepoTactileButton(
                            onClick = onQuickVoice,
                            containerColor = colors.brandPrimary,
                            depthColor = colors.brandPrimaryDepth,
                            contentColor = Color(0xFF251C3A),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("语音速记", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
                        }
                        KumepoTactileButton(
                            onClick = onQuickBug,
                            containerColor = colors.accentPeach,
                            depthColor = Color(0xFFDC9B7F),
                            contentColor = colors.accentPeachText,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.BugReport, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("截图报 Bug", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
                        }
                    }
                }
            }
        }

        // Quick Inline Todo Composer
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = quickTitle,
                    onValueChange = { quickTitle = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("快速添加一条今天的待办…") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceCard,
                        unfocusedContainerColor = colors.surfaceCard,
                        focusedBorderColor = colors.brandStrong,
                        unfocusedBorderColor = colors.borderDefault,
                    ),
                )
                KumepoTactileButton(
                    onClick = {
                        if (quickTitle.isNotBlank()) {
                            onAddTask(quickTitle.trim(), "medium")
                            quickTitle = ""
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "添加")
                }
            }
        }

        if (tasks.isEmpty()) {
            item {
                Card(
                    shape = KumepoCardShape,
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                    border = BorderStroke(2.dp, colors.borderDefault),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("今天还没有待办卡片", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("在上方直接输入添加，或点击下方按钮加载带标注的示例体验卡片。", fontSize = 12.5.sp, color = colors.textSecondary)
                        Spacer(Modifier.height(14.dp))
                        KumepoTactileButton(
                            onClick = onLoadDemo,
                            containerColor = colors.accentYellow,
                            depthColor = Color(0xFFD9BF66),
                            contentColor = colors.accentYellowText,
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("加载示例体验卡片 [Demo]", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                val done = task.status == "done"
                val cardBg by animateColorAsState(
                    targetValue = if (done) colors.accentGreen else colors.surfaceCard,
                    label = "task_bg",
                )
                Card(
                    shape = RoundedCornerShape(if (compactMode) 18.dp else 22.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(2.dp, if (done) Color(0xFF85C49A) else colors.borderDefault),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenDetail(task) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = if (compactMode) 10.dp else 14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        // Squishy Custom Tactile Checkbox
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(26.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (done) colors.brandStrong else colors.bgBase)
                                .border(2.5.dp, colors.brandStrong, RoundedCornerShape(9.dp))
                                .clickable { onToggleTask(task) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (done) {
                                Icon(Icons.Default.Check, contentDescription = "已完成", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = colors.textPrimary,
                                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                            )
                            if (!compactMode && task.description.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = task.description,
                                    fontSize = 12.5.sp,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!task.allDayDate.isNullOrBlank()) {
                                    MacaronPill(text = task.allDayDate, bg = colors.accentBlue, fg = colors.accentBlueText)
                                }
                                if (task.priority != "none") {
                                    val (pBg, pFg, pLabel) = when (task.priority) {
                                        "high", "urgent" -> Triple(colors.accentPeach, colors.accentPeachText, "高优先")
                                        "medium" -> Triple(colors.brandPrimary.copy(alpha = 0.55f), Color(0xFF251C3A), "中优先")
                                        else -> Triple(colors.accentYellow, colors.accentYellowText, "低优先")
                                    }
                                    MacaronPill(text = pLabel, bg = pBg, fg = pFg)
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
private fun TaskDetailScreen(
    task: LocalTask,
    onBack: (() -> Unit)?,
    onDispatchAgent: () -> Unit,
) {
    val colors = LocalKumepoColors.current
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        if (onBack != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text("卡片详情", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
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
                Text(task.title, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = colors.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MacaronPill(text = "状态: ${task.status}", bg = colors.accentBlue, fg = colors.accentBlueText)
                    MacaronPill(text = "优先级: ${task.priority}", bg = colors.accentPeach, fg = colors.accentPeachText)
                    MacaronPill(text = "v${task.version}", bg = colors.accentYellow, fg = colors.accentYellowText)
                }
                Spacer(Modifier.height(12.dp))
                Text(task.description.ifBlank { "暂无详细描述。" }, color = colors.textSecondary, fontSize = 14.5.sp)
                Spacer(Modifier.height(16.dp))
                KumepoTactileButton(onClick = onDispatchAgent, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("在 Kumepo Hub 中派发给电脑 Agent", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun EmptyDetailPlaceholder() {
    val colors = LocalKumepoColors.current
    Card(
        shape = KumepoCardShape,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
        border = BorderStroke(2.dp, colors.borderDefault),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PepoMascot(state = PepoState.IDLE, size = 88.dp)
            Spacer(Modifier.height(10.dp))
            Text("展开态双栏视图已就绪", fontWeight = FontWeight.ExtraBold)
            Text("点击左侧任意任务卡片即可在右侧查看详情或派发 Agent。", color = colors.textSecondary, fontSize = 13.sp)
        }
    }
}
