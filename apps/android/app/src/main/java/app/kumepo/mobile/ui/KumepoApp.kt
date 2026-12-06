package app.kumepo.mobile.ui

import android.app.Activity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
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
import app.kumepo.mobile.ui.theme.KumepoCard
import app.kumepo.mobile.ui.theme.KumepoPillShape
import app.kumepo.mobile.ui.theme.KumepoPrimaryButton
import app.kumepo.mobile.ui.theme.KumepoQuietButton
import app.kumepo.mobile.ui.theme.KumepoTheme
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import kotlinx.coroutines.CancellationException

/**
 * Kumepo Android UI v2 — Calm Editorial Hierarchy × Tactile Delight × Crisp Developer Craft
 *
 * Structural redesign:
 * - Eliminates duplicate inputs, boxy double-borders, and clashing 5-color noise
 * - Things 3-grade breathing room & single-column clarity (adaptive 2-pane on unfolded foldables)
 * - Duolingo-style tactile 3D press reserved intentionally for hero primary CTAs
 * - Lody/Paseo-grade monospace Diff & Approval workflow in Kumepo Hub
 * - True Android Predictive Back (NavHost + PredictiveBackHandler) & dynamic status bar contrast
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
    var todayFilter by rememberSaveable { mutableStateOf("all") }
    var draftCaptureText by rememberSaveable { mutableStateOf("") }
    var captureKind by rememberSaveable { mutableStateOf("todo") }
    var isRecording by rememberSaveable { mutableStateOf(false) }
    var screenshotBadge by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTaskIdForPane by rememberSaveable { mutableStateOf<String?>(null) }
    var demoApprovalStatus by rememberSaveable { mutableStateOf("pending") }
    var highDensityLogs by rememberSaveable { mutableStateOf(false) }
    var backendUrlDraft by rememberSaveable { mutableStateOf("https://kumepo-relay.<subdomain>.workers.dev") }

    val tasks = remember { mutableStateListOf<LocalTask>().apply { addAll(db.listActiveTasks()) } }
    val items = remember { mutableStateListOf<LocalCaptureItem>().apply { addAll(db.listItems()) } }

    fun loadLabeledDemoData() {
        if (tasks.isNotEmpty()) return
        val demoTasks = listOf(
            LocalTask(
                title = "适配折叠屏展开态双栏与输入法 Insets",
                description = "验证展开/合拢与键盘弹出时底部输入区无遮挡 [Demo]",
                status = "open",
                priority = "high",
                allDayDate = "今天",
            ),
            LocalTask(
                title = "端侧 Whisper 离线语音模型 SHA-256 校验",
                description = "确认 ggml-tiny-q5_1 (~31MB) 飞行模式离线转写链路 [Demo]",
                status = "in_progress",
                priority = "medium",
                allDayDate = "今天",
            ),
            LocalTask(
                title = "买牛奶与蓝莓，晚上整理下周计划",
                description = "个人生活待办，完全不依赖云端与 AI [Demo]",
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
            originalText = "通勤时想到一个点子：Agent Hub 的代码 Diff 卡片支持单手展开和一键审批。[Demo 语音转写]",
            asrStatus = "transcribed",
        )
        db.saveCaptureItem(demoItem)
        items.add(demoItem)
    }

    val navController = rememberNavController()
    val isExpanded = widthSizeClass != WindowWidthSizeClass.Compact

    LaunchedEffect(incomingIntent) {
        if (incomingIntent != null) {
            if (!incomingIntent.text.isNullOrBlank()) draftCaptureText = incomingIntent.text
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
            containerColor = colors.canvas,
            bottomBar = {
                if (showBottomNav) {
                    KumepoBottomBar(
                        currentRoute = currentRoute,
                        inboxBadge = items.size,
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
                        else -> PepoState.IDLE
                    }

                    val todayContent: @Composable () -> Unit = {
                        TodayScreen(
                            tasks = tasks,
                            activeFilter = todayFilter,
                            pepoState = pepoState,
                            darkMode = darkMode,
                            compactMode = compactMode,
                            onSelectFilter = { todayFilter = it },
                            onToggleDark = { darkMode = !darkMode },
                            onLoadDemo = { loadLabeledDemoData() },
                            onQuickCapture = { kind ->
                                captureKind = kind
                                navController.navigate("capture")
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
                            onOpenDetail = {
                                if (isExpanded) selectedTaskIdForPane = it.id
                                else navController.navigate("task/${it.id}")
                            },
                        )
                    }

                    if (isExpanded) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            Box(Modifier.weight(1f).fillMaxHeight()) { todayContent() }
                            Spacer(Modifier.width(16.dp))
                            Box(Modifier.weight(1f).fillMaxHeight().padding(top = 12.dp)) {
                                val detailTask = tasks.firstOrNull { it.id == selectedTaskIdForPane } ?: tasks.firstOrNull()
                                if (detailTask != null) {
                                    TaskDetailScreen(
                                        task = detailTask,
                                        onBack = null,
                                        onDispatchAgent = { navController.navigate("agents") },
                                    )
                                } else {
                                    EmptyDetailPane()
                                }
                            }
                        }
                    } else {
                        todayContent()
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

                // Quick Capture Sheet (Focused Paper Composer + Live PredictiveBackHandler)
                composable("capture") {
                    var backProgress by remember { mutableFloatStateOf(0f) }

                    val photoPicker = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.PickVisualMedia(),
                    ) { uri ->
                        if (uri != null) {
                            val sanitized = ImageSanitizer.compressAndStripExif(context, uri)
                            screenshotBadge = if (sanitized != null) {
                                "${sanitized.width}×${sanitized.height} · ${sanitized.bytes.size / 1024} KiB · EXIF 已清除"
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

                    val scale = 1f - (backProgress * 0.06f)
                    val translateX = backProgress * 44f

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
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        // Top bar
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = colors.inkPrimary)
                            }
                            Text(
                                text = "快速记录",
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = colors.inkPrimary,
                            )
                            Spacer(Modifier.weight(1f))
                            StatusTag(text = "离线安全保存", bg = colors.surfaceMuted, fg = colors.inkSecondary)
                        }

                        Spacer(Modifier.height(14.dp))

                        // Segmented Kind Track (Clean Single Pill Track, No Clashing Colors)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceMuted,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    "todo" to "待办",
                                    "idea" to "灵感",
                                    "bug" to "Bug 截图",
                                ).forEach { (k, label) ->
                                    val selected = captureKind == k
                                    Surface(
                                        shape = RoundedCornerShape(11.dp),
                                        color = if (selected) colors.surfaceElevated else Color.Transparent,
                                        border = if (selected) BorderStroke(1.dp, colors.hairlineStrong) else null,
                                        shadowElevation = if (selected) 1.dp else 0.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { captureKind = k },
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(vertical = 9.dp),
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) colors.inkPrimary else colors.inkSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Clean Spacious Paper Composer Card
                        KumepoCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            Column(Modifier.fillMaxSize().padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PepoMascot(
                                        state = if (isRecording) PepoState.RECORDING else PepoState.IDLE,
                                        size = 44.dp,
                                        badgeBg = colors.accentSoft,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = when {
                                            isRecording -> "正在离线录音，停止后保留原始 WAV"
                                            captureKind == "bug" -> "粘贴截图并描述现象，AI 将拆解验证优先 Todo"
                                            captureKind == "todo" -> "保存后将直接添加到「今天」列表"
                                            else -> "随手写下任何念头，稍后可一键整理"
                                        },
                                        fontSize = 13.sp,
                                        color = colors.inkSecondary,
                                    )
                                }

                                Spacer(Modifier.height(16.dp))

                                Box(Modifier.fillMaxWidth().weight(1f)) {
                                    if (draftCaptureText.isEmpty()) {
                                        Text(
                                            text = if (captureKind == "bug") "例如：折叠屏展开以后，底部按钮挡住了输入框…"
                                            else "写下你想做的事、灵感或粘贴链接…",
                                            fontSize = 16.sp,
                                            lineHeight = 24.sp,
                                            color = colors.inkTertiary,
                                        )
                                    }
                                    BasicTextField(
                                        value = draftCaptureText,
                                        onValueChange = { draftCaptureText = it },
                                        textStyle = TextStyle(
                                            fontSize = 16.sp,
                                            lineHeight = 24.sp,
                                            color = colors.inkPrimary,
                                        ),
                                        cursorBrush = SolidColor(colors.accent),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                AnimatedVisibility(visible = isRecording) {
                                    RecordingWaveStrip()
                                }

                                if (screenshotBadge != null) {
                                    Spacer(Modifier.height(8.dp))
                                    StatusTag(text = "📎 $screenshotBadge", bg = colors.successSoft, fg = colors.success)
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Clean Bottom Action Row: Quiet Tool Pills + Single Primary 3D Save CTA
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            KumepoQuietButton(
                                onClick = { isRecording = !isRecording },
                                containerColor = if (isRecording) colors.coralSoft else colors.surface,
                                contentColor = if (isRecording) colors.coral else colors.inkPrimary,
                                borderColor = if (isRecording) colors.coral else colors.hairline,
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = "离线录音", modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (isRecording) "停止" else "语音", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            }

                            KumepoQuietButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                containerColor = colors.surface,
                                contentColor = colors.inkPrimary,
                                borderColor = colors.hairline,
                            ) {
                                Icon(Icons.Default.Image, contentDescription = "添加截图", modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("截图", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            }

                            KumepoPrimaryButton(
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
                                            val task = LocalTask(
                                                title = textToSave.take(80),
                                                priority = "medium",
                                                allDayDate = "今天",
                                            )
                                            db.upsertTaskAndEnqueueOutbox(task, "create")
                                            tasks.add(0, task)
                                        }
                                        draftCaptureText = ""
                                        screenshotBadge = null
                                        isRecording = false
                                        navController.popBackStack()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (captureKind == "todo") "保存待办" else "保存",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                )
                            }
                        }
                    }
                }

                // INBOX SCREEN
                composable("inbox") {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                        contentPadding = PaddingValues(top = 18.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Column {
                                Text("收件箱", fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, color = colors.inkPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text("原始文字、语音转写与截图安全暂存于此", fontSize = 13.5.sp, color = colors.inkSecondary)
                            }
                        }

                        if (items.isEmpty()) {
                            item {
                                KumepoCard(Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        PepoMascot(state = PepoState.IDLE, size = 76.dp, badgeBg = colors.accentSoft)
                                        Spacer(Modifier.height(12.dp))
                                        Text("收件箱很清爽", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.inkPrimary)
                                        Spacer(Modifier.height(4.dp))
                                        Text("点击底部中央 + 按钮随手记录灵感或 Bug 截图", fontSize = 13.sp, color = colors.inkSecondary)
                                    }
                                }
                            }
                        } else {
                            items(items, key = { it.id }) { item ->
                                KumepoCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            StatusTag(
                                                text = if (item.sourceType == "voice") "语音转写" else if (item.sourceType == "image") "截图" else "记录",
                                                bg = colors.accentSoft,
                                                fg = colors.accent,
                                            )
                                            Spacer(Modifier.weight(1f))
                                            Text("转成待办 →", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.accent, modifier = Modifier.clickable {
                                                val t = LocalTask(
                                                    title = item.originalText.take(72),
                                                    description = item.originalText,
                                                    priority = "medium",
                                                    allDayDate = "今天",
                                                )
                                                db.upsertTaskAndEnqueueOutbox(t, "create")
                                                tasks.add(0, t)
                                                navController.navigate("today")
                                            })
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = item.editedTranscript ?: item.machineTranscript ?: item.originalText,
                                            color = colors.inkPrimary,
                                            fontSize = 15.sp,
                                            lineHeight = 22.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // AGENT HUB SCREEN (Crisp Lody/Paseo Pro Layout)
                composable("agents") {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                        contentPadding = PaddingValues(top = 18.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("Agent", fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, color = colors.inkPrimary)
                                    Text("在授权电脑的 Git Worktree 安全执行", fontSize = 13.sp, color = colors.inkSecondary)
                                }
                                KumepoQuietButton(
                                    onClick = { highDensityLogs = !highDensityLogs },
                                    containerColor = colors.surface,
                                    borderColor = colors.hairline,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.accent)
                                    Spacer(Modifier.width(5.dp))
                                    Text(if (highDensityLogs) "标准" else "高密度", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        // Compact Runner Status Card
                        item {
                            KumepoCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PepoMascot(
                                        state = if (demoApprovalStatus == "pending") PepoState.APPROVAL else PepoState.CODING,
                                        size = 56.dp,
                                        badgeBg = colors.accentSoft,
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("Kumepo Runner", fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = colors.inkPrimary)
                                            StatusTag(text = "未配对 · 样式预览", bg = colors.amberSoft, fg = colors.amber)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "支持 ACP · Codex · Claude Code · OpenCode",
                                            fontSize = 12.5.sp,
                                            color = colors.inkSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        // Clean Monospace Code Diff & Approval Card (No garish red outer box!)
                        item {
                            KumepoCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Box(
                                            Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when (demoApprovalStatus) {
                                                        "approved" -> colors.success
                                                        "denied" -> colors.danger
                                                        else -> colors.coral
                                                    },
                                                ),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "工具审批 · KumepoInputBar.kt",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.5.sp,
                                            color = colors.inkPrimary,
                                        )
                                        Spacer(Modifier.weight(1f))
                                        StatusTag(
                                            text = when (demoApprovalStatus) {
                                                "approved" -> "已批准"
                                                "denied" -> "已拒绝"
                                                else -> "样例待审批"
                                            },
                                            bg = when (demoApprovalStatus) {
                                                "approved" -> colors.successSoft
                                                "denied" -> colors.dangerSoft
                                                else -> colors.coralSoft
                                            },
                                            fg = when (demoApprovalStatus) {
                                                "approved" -> colors.success
                                                "denied" -> colors.danger
                                                else -> colors.coral
                                            },
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "fs/write_text_file · worktree kumepo/run_demo · +3 -1",
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = colors.inkTertiary,
                                    )
                                    Spacer(Modifier.height(12.dp))

                                    // Clean Deep Code Surface with Subtle Line Highlights
                                    Surface(
                                        color = colors.surfaceCode,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        val codeSp = if (highDensityLogs) 11.sp else 12.5.sp
                                        Column(Modifier.padding(vertical = 10.dp)) {
                                            Text(
                                                "@@ -18,4 +18,6 @@ KumepoInputBar.kt",
                                                color = Color(0xFF7CBDF8),
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = codeSp,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                                            )
                                            DiffLine("-  Modifier.fillMaxWidth()", colors.diffDelBg, colors.diffDelFg, codeSp)
                                            DiffLine("+  Modifier.fillMaxWidth()", colors.diffAddBg, colors.diffAddFg, codeSp)
                                            DiffLine("+      .imePadding()", colors.diffAddBg, colors.diffAddFg, codeSp)
                                            DiffLine("+      .navigationBarsPadding()", colors.diffAddBg, colors.diffAddFg, codeSp)
                                        }
                                    }

                                    Spacer(Modifier.height(14.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        KumepoQuietButton(
                                            onClick = { demoApprovalStatus = "denied" },
                                            containerColor = colors.surfaceMuted,
                                            contentColor = colors.danger,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("拒绝", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        }
                                        KumepoPrimaryButton(
                                            onClick = { demoApprovalStatus = "approved" },
                                            modifier = Modifier.weight(1.6f),
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("批准本次变更", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Pairing Hint Card
                        item {
                            KumepoCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("连接你的电脑 Runner", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.inkPrimary)
                                    Spacer(Modifier.height(8.dp))
                                    Surface(
                                        color = colors.surfaceCode,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "kumepo pair --url <URL> --code <CODE>\nkumepo start",
                                            color = Color(0xFFDAD6EB),
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            lineHeight = 18.sp,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // SETTINGS SCREEN (Clean Grouped Sections)
                composable("settings") {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                        contentPadding = PaddingValues(top = 18.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item {
                            Text("设置", fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, color = colors.inkPrimary)
                        }

                        item {
                            SectionLabel("外观与体验")
                            Spacer(Modifier.height(6.dp))
                            KumepoCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(horizontal = 16.dp)) {
                                    SettingSwitchRow("深色模式", "护眼暗紫曜石主题", darkMode) { darkMode = it }
                                    HorizontalDivider(color = colors.hairline)
                                    SettingSwitchRow("紧凑列表", "隐藏副标题以展示更多待办", compactMode) { compactMode = it }
                                    HorizontalDivider(color = colors.hairline)
                                    SettingSwitchRow("减少动态效果", "关闭弹性按压与 Pepo 呼吸动效", reduceMotion) { reduceMotion = it }
                                }
                            }
                        }

                        item {
                            SectionLabel("自托管 Cloudflare Relay")
                            Spacer(Modifier.height(6.dp))
                            KumepoCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("后端实例地址", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.inkPrimary)
                                    Spacer(Modifier.height(4.dp))
                                    Text("每个实例 URL 使用独立本地数据库与 Keystore 隔离。", fontSize = 12.sp, color = colors.inkSecondary)
                                    Spacer(Modifier.height(10.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.surfaceMuted,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        BasicTextField(
                                            value = backendUrlDraft,
                                            onValueChange = { backendUrlDraft = it },
                                            singleLine = true,
                                            textStyle = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = colors.inkPrimary),
                                            cursorBrush = SolidColor(colors.accent),
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            SectionLabel("端侧离线语音模型 (whisper.cpp)")
                            Spacer(Modifier.height(6.dp))
                            KumepoCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    WhisperModelManager.catalog.forEachIndexed { idx, m ->
                                        if (idx > 0) HorizontalDivider(color = colors.hairline)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(m.displayName, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.inkPrimary)
                                                Text("~${m.approxSizeMb} MB · ${m.languages} · SHA-256 校验", fontSize = 12.sp, color = colors.inkSecondary)
                                            }
                                            StatusTag(text = "MIT", bg = colors.surfaceMuted, fg = colors.inkSecondary)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            SectionLabel("厂商智能助手能力状态")
                            Spacer(Modifier.height(6.dp))
                            KumepoCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    OemAssistantRegistry.adapters.forEachIndexed { idx, a ->
                                        if (idx > 0) HorizontalDivider(color = colors.hairline)
                                        Column(Modifier.padding(vertical = 10.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("${a.vendorName} ${a.assistantName}", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.inkPrimary)
                                                Spacer(Modifier.weight(1f))
                                                StatusTag(text = "待厂商审核", bg = colors.surfaceMuted, fg = colors.inkSecondary)
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(a.fallbackNote, fontSize = 11.5.sp, color = colors.inkSecondary)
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
}

@Composable
private fun TodayScreen(
    tasks: List<LocalTask>,
    activeFilter: String,
    pepoState: PepoState,
    darkMode: Boolean,
    compactMode: Boolean,
    onSelectFilter: (String) -> Unit,
    onToggleDark: () -> Unit,
    onLoadDemo: () -> Unit,
    onQuickCapture: (String) -> Unit,
    onToggleTask: (LocalTask) -> Unit,
    onOpenDetail: (LocalTask) -> Unit,
) {
    val colors = LocalKumepoColors.current
    val activeCount = tasks.count { it.status != "done" }
    val doneCount = tasks.count { it.status == "done" }
    val visibleTasks = when (activeFilter) {
        "open" -> tasks.filter { it.status != "done" }
        "done" -> tasks.filter { it.status == "done" }
        else -> tasks.sortedBy { it.status == "done" }
    }
    val todayLabel = remember {
        val cal = java.util.Calendar.getInstance()
        val month = cal.get(java.util.Calendar.MONTH) + 1
        val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val weekdays = arrayOf("日", "一", "二", "三", "四", "五", "六")
        val weekday = weekdays[(cal.get(java.util.Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
        "${month}月${day}日 · 周$weekday"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Clean Editorial Header (Date + Brand + Quiet Theme Toggle)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = todayLabel,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkTertiary,
                    )
                    Text(
                        text = buildAnnotatedString {
                            append("kumepo")
                            withStyle(SpanStyle(color = colors.accent)) { append(".") }
                        },
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        color = colors.inkPrimary,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.hairline),
                    modifier = Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onToggleDark),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (darkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "切换深浅模式",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // 2. Compact, Cozy Pepo Companion Strip (Calm, Focused — Zero Redundant Clutter!)
        item {
            KumepoCard(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PepoMascot(state = pepoState, size = 56.dp, badgeBg = colors.accentSoft)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = when {
                                tasks.isEmpty() -> "今天很轻松，随时记下灵感"
                                activeCount == 0 -> "今天的事全部完成啦 ✨"
                                else -> "还有 $activeCount 项待办，一步步来"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = colors.inkPrimary,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (tasks.isEmpty()) "支持离线语音、截图报 Bug 与远程 Agent"
                            else "已完成 $doneCount / ${tasks.size} · 本地离线优先",
                            fontSize = 12.5.sp,
                            color = colors.inkSecondary,
                        )
                    }
                    // Quick Voice Shortcut Circle inside greeting strip (clean & quiet)
                    Surface(
                        shape = CircleShape,
                        color = colors.accentSoft,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .clickable { onQuickCapture("idea") },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Mic, contentDescription = "语音速记", tint = colors.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // 3. Minimalist Segmented Filter Pills + Bug Quick Action
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    "all" to "全部 (${tasks.size})",
                    "open" to "待办 ($activeCount)",
                    "done" to "已完成 ($doneCount)",
                ).forEach { (key, label) ->
                    val selected = activeFilter == key
                    Surface(
                        shape = KumepoPillShape,
                        color = if (selected) colors.inkPrimary else colors.surface,
                        border = if (selected) null else BorderStroke(1.dp, colors.hairline),
                        modifier = Modifier.clip(KumepoPillShape).clickable { onSelectFilter(key) },
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) colors.canvas else colors.inkSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
                Surface(
                    shape = KumepoPillShape,
                    color = colors.coralSoft,
                    modifier = Modifier.clip(KumepoPillShape).clickable { onQuickCapture("bug") },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Default.BugReport, contentDescription = null, tint = colors.coral, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("报 Bug", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.coral)
                    }
                }
            }
        }

        // 4. Clean Task Cards (Things 3 Rhythm — No Full-Card Green Flood!)
        if (visibleTasks.isEmpty()) {
            item {
                KumepoCard(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (tasks.isEmpty()) "还没有待办卡片" else "该筛选下暂无任务",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = colors.inkPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "点底部中央 + 按钮记录第一条，或先载入标注示例体验完整交互。",
                            fontSize = 13.sp,
                            color = colors.inkSecondary,
                        )
                        if (tasks.isEmpty()) {
                            Spacer(Modifier.height(16.dp))
                            KumepoPrimaryButton(onClick = onLoadDemo) {
                                Text("加载示例卡片 [Demo]", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            items(visibleTasks, key = { it.id }) { task ->
                val done = task.status == "done"
                val checkBg by animateColorAsState(
                    targetValue = if (done) colors.accent else Color.Transparent,
                    label = "chk_bg",
                )
                val checkBorder by animateColorAsState(
                    targetValue = if (done) colors.accent else colors.hairlineStrong,
                    label = "chk_bd",
                )

                KumepoCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (done) colors.surfaceMuted else colors.surface,
                    onClick = { onOpenDetail(task) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = if (compactMode) 12.dp else 15.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        // Clean Circular Checkbox
                        Box(
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(checkBg)
                                .border(2.dp, checkBorder, CircleShape)
                                .clickable { onToggleTask(task) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (done) {
                                Icon(Icons.Default.Check, contentDescription = "已完成", tint = colors.onAccent, modifier = Modifier.size(14.dp))
                            }
                        }

                        Spacer(Modifier.width(13.dp))

                        Column(Modifier.weight(1f).alpha(if (done) 0.55f else 1f)) {
                            Text(
                                text = task.title,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.5.sp,
                                lineHeight = 22.sp,
                                color = colors.inkPrimary,
                                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                            )
                            if (!compactMode && task.description.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = task.description,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = colors.inkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (!task.allDayDate.isNullOrBlank()) {
                                    Text(task.allDayDate, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colors.inkTertiary)
                                }
                                if (task.priority != "none") {
                                    val (dotColor, label) = when (task.priority) {
                                        "high", "urgent" -> colors.coral to "高优先级"
                                        "medium" -> colors.accent to "中优先级"
                                        else -> colors.sky to "低优先级"
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
                                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colors.inkSecondary)
                                    }
                                }
                            }
                        }

                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = colors.inkTertiary,
                            modifier = Modifier.size(18.dp).padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KumepoBottomBar(
    currentRoute: String,
    inboxBadge: Int,
    onNavigate: (String) -> Unit,
    onQuickCapture: () -> Unit,
) {
    val colors = LocalKumepoColors.current
    Surface(
        color = colors.surface,
        border = BorderStroke(1.dp, colors.hairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomTabItem("今天", Icons.Default.Today, currentRoute == "today") { onNavigate("today") }
            BottomTabItem(
                label = if (inboxBadge > 0) "收件箱" else "收件箱",
                icon = Icons.Default.Inbox,
                selected = currentRoute == "inbox",
                showDot = inboxBadge > 0,
            ) { onNavigate("inbox") }

            // Signature Hero Tactile 3D Button (The ONLY 3D button in the chrome — focused & iconic!)
            KumepoPrimaryButton(
                onClick = onQuickCapture,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = "快速记录", modifier = Modifier.size(22.dp))
            }

            BottomTabItem("Agent", Icons.Default.Memory, currentRoute == "agents") { onNavigate("agents") }
            BottomTabItem("设置", Icons.Default.Settings, currentRoute == "settings") { onNavigate("settings") }
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    showDot: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalKumepoColors.current
    val tint = if (selected) colors.accent else colors.inkTertiary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Box {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            if (showDot && !selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(colors.coral),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = tint)
    }
}

@Composable
private fun StatusTag(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun DiffLine(text: String, bg: Color, fg: Color, size: androidx.compose.ui.unit.TextUnit) {
    Text(
        text = text,
        color = fg,
        fontFamily = FontFamily.Monospace,
        fontSize = size,
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 2.dp),
    )
}

@Composable
private fun SectionLabel(text: String) {
    val colors = LocalKumepoColors.current
    Text(
        text = text,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        color = colors.inkTertiary,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalKumepoColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = colors.inkPrimary)
            Text(subtitle, fontSize = 12.sp, color = colors.inkSecondary)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RecordingWaveStrip() {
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
        shape = RoundedCornerShape(12.dp),
        color = colors.coralSoft,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(colors.coral))
            Text("离线录音中 · 16 kHz PCM", color = colors.coral, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
            Spacer(Modifier.weight(1f))
            listOf(0.6f, 1.0f, 0.75f, 0.9f, 0.5f).forEachIndexed { idx, base ->
                val h = (8f + 14f * base * if (idx % 2 == 0) pulse else (1.35f - pulse)).dp
                Box(Modifier.width(3.dp).height(h).clip(RoundedCornerShape(2.dp)).background(colors.coral))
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
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp)) {
        if (onBack != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = colors.inkPrimary)
                }
                Text("任务详情", fontWeight = FontWeight.Bold, fontSize = 19.sp, color = colors.inkPrimary)
            }
            Spacer(Modifier.height(12.dp))
        }
        KumepoCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text(task.title, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp, color = colors.inkPrimary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusTag(text = task.status, bg = colors.accentSoft, fg = colors.accent)
                    StatusTag(text = "优先级: ${task.priority}", bg = colors.surfaceMuted, fg = colors.inkSecondary)
                    StatusTag(text = "v${task.version}", bg = colors.surfaceMuted, fg = colors.inkTertiary)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = task.description.ifBlank { "暂无详细描述。" },
                    color = colors.inkSecondary,
                    fontSize = 14.5.sp,
                    lineHeight = 22.sp,
                )
                Spacer(Modifier.height(20.dp))
                KumepoPrimaryButton(onClick = onDispatchAgent, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("在 Agent Hub 中派发执行", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun EmptyDetailPane() {
    val colors = LocalKumepoColors.current
    KumepoCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PepoMascot(state = PepoState.IDLE, size = 72.dp, badgeBg = colors.accentSoft)
            Spacer(Modifier.height(12.dp))
            Text("展开态双栏视图", fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            Spacer(Modifier.height(4.dp))
            Text("点击左侧任意任务卡片即可在右侧查看详情或派发 Agent。", color = colors.inkSecondary, fontSize = 13.sp)
        }
    }
}
