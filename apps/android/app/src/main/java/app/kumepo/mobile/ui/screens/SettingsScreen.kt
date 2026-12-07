package app.kumepo.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.BuildConfig
import app.kumepo.mobile.asr.WhisperInstallState
import app.kumepo.mobile.asr.WhisperModelManager
import app.kumepo.mobile.asr.WhisperNativeBridge
import app.kumepo.mobile.data.AiTaskWorkload
import app.kumepo.mobile.data.ApiModelRouter
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.DeviceAiClient
import app.kumepo.mobile.data.DeviceApiProfile
import app.kumepo.mobile.data.RelayClient
import app.kumepo.mobile.data.SyncScheduler
import app.kumepo.mobile.ui.Dates
import app.kumepo.mobile.ui.KumepoStore
import app.kumepo.mobile.ui.components.FieldLabel
import app.kumepo.mobile.ui.mascot.PepoMascot
import app.kumepo.mobile.ui.mascot.PepoState
import app.kumepo.mobile.ui.theme.ButtonVariant
import app.kumepo.mobile.ui.theme.CodeBlock
import app.kumepo.mobile.ui.theme.ContentPadding
import app.kumepo.mobile.ui.theme.GroupDivider
import app.kumepo.mobile.ui.theme.KumepoButton
import app.kumepo.mobile.ui.theme.KumepoChip
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.ListGroup
import app.kumepo.mobile.ui.theme.ListRow
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.PageHeader
import app.kumepo.mobile.ui.theme.SectionHeader
import app.kumepo.mobile.ui.theme.SegmentedControl
import app.kumepo.mobile.ui.theme.StatusBadge
import app.kumepo.mobile.ui.theme.Tone
import kotlinx.coroutines.launch

/**
 * Tab 3: 「我的」
 *  - Top-right Gear icon opens dedicated 「设置」 screen.
 *  - Houses Pepo personal status summary, Self-Hosted Relay Connection, and PC Runner Pairing / Devices.
 */
@Composable
fun MeScreen(
    settings: AppSettings,
    store: KumepoStore,
    agent: AgentState,
    onOpenSettings: () -> Unit,
    onConnectionChanged: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var syncTick by remember { mutableIntStateOf(0) }
    val openCount = store.tasks.count { it.status != "done" }
    val doneCount = store.tasks.count { it.status == "done" }
    val inboxCount = store.items.size
    val pepoState = if (doneCount > 0 && openCount == 0) PepoState.CELEBRATING else PepoState.IDLE
    val pairUrl = settings.backendUrl ?: "<RELAY_URL>"
    val pairCommand = "kumepo pair --url $pairUrl --code <CODE>\nkumepo start"

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize().background(c.canvas),
    ) {
    Column(
        Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .verticalScroll(rememberScrollState())
            .padding(ContentPadding),
    ) {
        PageHeader(
            title = "我的",
            eyebrow = if (settings.isConnected) (settings.workspaceName ?: "自托管工作区") else "本地优先模式",
            horizontalInset = 4.dp,
            actions = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(c.surface)
                        .border(1.5.dp, c.hairline, CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenSettings),
                ) {
                    Icon(
                        Icons.Outlined.Settings,
                        contentDescription = "设置",
                        tint = c.inkPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
        )

        // Personal Pepo profile & real progress summary card
        ListGroup(Modifier.padding(bottom = 14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                PepoMascot(pepoState, size = 62.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = settings.userName?.takeIf { it.isNotBlank() } ?: "Kumepo 伙伴",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.inkPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusBadge(if (settings.isConnected) "云同步" else "本机", if (settings.isConnected) Tone.Success else Tone.Neutral)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "待办 $openCount 项 · 已完成 $doneCount 项 · 灵感 $inboxCount 条",
                        fontSize = 13.5.sp,
                        color = c.inkSecondary,
                    )
                }
            }
        }

        SectionHeader("连接自托管实例")
        if (settings.isConnected) {
            val pending = remember(syncTick, store.tasks.size) { store.pendingSyncCount() }
            ListGroup {
                ListRow(
                    title = settings.workspaceName ?: settings.workspaceId.orEmpty(),
                    subtitle = listOfNotNull(settings.userName, settings.backendUrl).joinToString("\n"),
                    leadingIcon = Icons.Outlined.Cloud,
                    leadingTint = c.success,
                ) { StatusBadge("已连接", Tone.Success) }
                GroupDivider(50.dp)
                ListRow(
                    title = if (pending == 0) "已全部同步" else "$pending 项改动待同步",
                    subtitle = "离线修改会在联网后自动推送",
                    leadingIcon = Icons.Outlined.Sync,
                ) {
                    KumepoButton("立即同步", variant = ButtonVariant.Secondary, compact = true, onClick = {
                        SyncScheduler.requestSync(context)
                        onMessage("已加入同步队列")
                        syncTick++
                    })
                }
            }
            Spacer(Modifier.height(10.dp))
            KumepoButton(
                "断开连接",
                variant = ButtonVariant.Danger,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    SyncScheduler.cancelAll(context)
                    settings.disconnect()
                    onConnectionChanged()
                    onMessage("已断开，回到本地模式")
                },
            )
        } else {
            ConnectForm(settings, store, onConnected = {
                SyncScheduler.ensurePeriodic(context)
                SyncScheduler.requestSync(context)
                onConnectionChanged()
            }, onMessage = onMessage)
        }

        // PC Pairing & Connected Computers (Runner Devices) — lives directly in 「我的」
        SectionHeader(
            title = "配对与连接电脑",
            count = if (settings.isConnected) agent.runners.size else null,
            modifier = Modifier.padding(top = 18.dp),
        )
        ListGroup {
            if (settings.isConnected && agent.runners.isNotEmpty()) {
                agent.runners.forEachIndexed { i, r ->
                    if (i > 0) GroupDivider(52.dp)
                    RunnerRow(r)
                }
                GroupDivider(0.dp)
            }
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = if (settings.isConnected && agent.runners.isNotEmpty()) "配对更多电脑" else "在电脑上配对 Kumepo Runner",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.inkPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "所有 Coding Agent 和代码改动都在你自己的电脑上执行。先按 README 用 Cloudflare 免费套餐部署 Relay 并于上方连接，再在 Web 端生成配对码并在电脑运行：",
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = c.inkSecondary,
                )
                Spacer(Modifier.height(12.dp))
                CodeBlock {
                    CodeLine("kumepo pair --url $pairUrl --code <CODE>", c.codeText)
                    CodeLine("kumepo start", c.codeText)
                }
                Spacer(Modifier.height(10.dp))
                KumepoButton(
                    text = "复制配对命令",
                    icon = Icons.Outlined.ContentCopy,
                    variant = ButtonVariant.Secondary,
                    compact = true,
                    onClick = {
                        clipboard.setText(AnnotatedString(pairCommand))
                        onMessage("已复制配对命令")
                    },
                )
            }
        }
    }
    }
}

/**
 * Dedicated Settings screen opened via the top-right Gear icon in 「我的」.
 */
@Composable
fun AppSettingsScreen(
    settings: AppSettings,
    store: KumepoStore,
    onBack: () -> Unit,
    onReopenOnboarding: () -> Unit,
    onOpenApiConfig: (target: String) -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .background(c.canvas)
            .navigationBarsPadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回我的", tint = c.inkPrimary)
            }
            Text("设置", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary)
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize(),
        ) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            SectionHeader("计划视图")
            ListGroup {
                Column(Modifier.padding(16.dp)) {
                    FieldLabel("主视图模式")
                    SegmentedControl(
                        options = listOf("project" to "按项目推进", "time" to "按时间推进"),
                        selected = if (settings.planViewMode == "time") "time" else "project",
                        onSelect = settings::updatePlanViewMode,
                    )
                }
                GroupDivider()
                Column(Modifier.padding(16.dp)) {
                    FieldLabel("已完成任务自动清理")
                    SegmentedControl(
                        options = listOf("0" to "仅手动", "1" to "1 天", "7" to "7 天", "30" to "30 天"),
                        selected = settings.completedAutoDeleteDays.toString(),
                        onSelect = { raw ->
                            val days = raw.toIntOrNull() ?: 0
                            settings.updateCompletedAutoDeleteDays(days)
                            val purged = store.purgeExpiredCompletedTasks(days)
                            onMessage(
                                if (purged > 0) "已更新自动清理策略并清理 $purged 条过期已完成" else "已完成清理策略：${retentionLabel(days)}",
                            )
                        },
                    )
                }
                GroupDivider()
                ListRow(
                    "AI 自动巡检与推荐灵感",
                    subtitle = "连接 AI 模型后自动分类待办/需求/Bug、生成虚线建议，并清理已落地灵感（与计划页筛选角标联动）",
                ) {
                    Switch(checked = settings.aiAutoReviewOnOpen, onCheckedChange = settings::updateAiAutoReviewOnOpen)
                }
                GroupDivider()
                ListRow(
                    "重新查看模式选择引导",
                    subtitle = "再次打开首次进入时的项目 / 时间视图引导页",
                    onClick = onReopenOnboarding,
                ) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                }
            }

            SectionHeader("外观", modifier = Modifier.padding(top = 16.dp))
            ListGroup {
                Column(Modifier.padding(16.dp)) {
                    FieldLabel("主题")
                    SegmentedControl(
                        options = listOf("system" to "跟随系统", "light" to "浅色", "dark" to "深色"),
                        selected = settings.themeMode,
                        onSelect = settings::updateTheme,
                    )
                }
                GroupDivider()
                ListRow("紧凑列表", subtitle = "隐藏备注与次要信息，一屏显示更多任务") {
                    Switch(checked = settings.compactList, onCheckedChange = settings::updateCompact)
                }
                GroupDivider()
                ListRow("减少动态效果", subtitle = "关闭按压缩放与过渡动画") {
                    Switch(checked = settings.reduceMotion, onCheckedChange = settings::updateReduceMotion)
                }
            }

            val modelStates by WhisperModelManager.states.collectAsState()
            LaunchedEffect(Unit) {
                WhisperModelManager.refreshStates(context)
            }

            SectionHeader("语音转写", modifier = Modifier.padding(top = 16.dp))
            ListGroup {
                Column(Modifier.padding(16.dp)) {
                    FieldLabel("转写方式")
                    SegmentedControl(
                        options = listOf("local" to "端侧离线", "api" to "API 语音转写"),
                        selected = if (settings.asrMode == "api") "api" else "local",
                        onSelect = settings::updateAsrMode,
                    )
                }

                if (settings.asrMode == "api") {
                    GroupDivider()
                    val asrProf = settings.asrApiProfile
                    val resolvedAsr = settings.resolveApiRoute(AiTaskWorkload.VOICE_ASR)
                    ListRow(
                        title = asrProf.name.ifBlank { "API 语音转写接口" },
                        subtitle = when {
                            resolvedAsr != null -> "当前生效：${resolvedAsr.routeReason} · 密钥已加密保存在本机"
                            else -> "尚未配置，可单独填写接口，或在下方「本地消息处理 API」直接指定语音识别模型"
                        },
                        onClick = { onOpenApiConfig("asr") },
                    ) {
                        KumepoButton(
                            text = if (asrProf.isConfigured) "编辑 API" else "配置 API",
                            variant = ButtonVariant.Tonal,
                            compact = true,
                            onClick = { onOpenApiConfig("asr") },
                        )
                    }
                } else {
                    GroupDivider()
                    ListRow(
                        "whisper.cpp 原生库",
                        subtitle = if (WhisperNativeBridge.isNativeLoaded) "已加载，可离线转写" else "当前构建未包含原生库；录音会原样保存，可稍后转写或手动编辑",
                        leadingIcon = Icons.Outlined.GraphicEq,
                    ) {
                        StatusBadge(if (WhisperNativeBridge.isNativeLoaded) "可用" else "未包含", if (WhisperNativeBridge.isNativeLoaded) Tone.Success else Tone.Neutral)
                    }
                    WhisperModelManager.catalog.forEach { m ->
                        val installState = modelStates[m.id] ?: if (WhisperModelManager.modelFile(context, m.id).let { it.exists() && it.length() > 0L }) {
                            WhisperInstallState.Installed
                        } else {
                            WhisperInstallState.NotInstalled
                        }
                        GroupDivider(50.dp)
                        Column(modifier = Modifier.fillMaxWidth().padding(start = 34.dp)) {
                            val subtitle = when (installState) {
                                is WhisperInstallState.Downloading -> {
                                    val pct = (installState.progress * 100f).toInt().coerceIn(0, 99)
                                    val mb = String.format(java.util.Locale.US, "%.1f", installState.downloadedBytes / (1024f * 1024f))
                                    "正在下载 $pct% · $mb / ${m.approxSizeMb} MB"
                                }
                                is WhisperInstallState.Failed -> installState.message
                                is WhisperInstallState.Installed -> "约 ${m.approxSizeMb} MB · ${m.languages} · 可离线使用"
                                WhisperInstallState.NotInstalled -> "约 ${m.approxSizeMb} MB · ${m.languages}"
                            }
                            ListRow(
                                m.displayName,
                                subtitle = subtitle,
                            ) {
                                when (installState) {
                                    WhisperInstallState.NotInstalled -> {
                                        KumepoButton(
                                            text = "安装",
                                            variant = ButtonVariant.Tonal,
                                            compact = true,
                                            onClick = {
                                                WhisperModelManager.installModel(context, m.id) { result ->
                                                    result.onSuccess {
                                                        onMessage("已安装 ${m.displayName}")
                                                    }.onFailure { err ->
                                                        onMessage(err.message ?: "安装失败，请重试")
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    is WhisperInstallState.Failed -> {
                                        KumepoButton(
                                            text = "重试",
                                            variant = ButtonVariant.Tonal,
                                            compact = true,
                                            onClick = {
                                                WhisperModelManager.installModel(context, m.id) { result ->
                                                    result.onSuccess {
                                                        onMessage("已安装 ${m.displayName}")
                                                    }.onFailure { err ->
                                                        onMessage(err.message ?: "安装失败，请重试")
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    is WhisperInstallState.Downloading -> {
                                        KumepoButton(
                                            text = "取消",
                                            variant = ButtonVariant.Secondary,
                                            compact = true,
                                            onClick = { WhisperModelManager.cancelInstall(m.id) },
                                        )
                                    }
                                    WhisperInstallState.Installed -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            StatusBadge("已安装", Tone.Success)
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(c.surfaceMuted)
                                                    .clickable(role = Role.Button) {
                                                        WhisperModelManager.deleteModel(context, m.id)
                                                        onMessage("已卸载 ${m.displayName}")
                                                    },
                                            ) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = "卸载模型",
                                                    tint = c.inkSecondary,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (installState is WhisperInstallState.Downloading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(c.accentSoft),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(installState.progress.coerceIn(0.03f, 1f))
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(c.accent),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SectionHeader("本地消息处理 API 模型", modifier = Modifier.padding(top = 16.dp))
            ListGroup {
                val aiProf = settings.localAiProfile
                val routeSummary = buildList {
                    if (aiProf.defaultModel.isNotBlank()) add("主力：${aiProf.defaultModel}")
                    if (aiProf.asrModel.isNotBlank()) add("语音：${aiProf.asrModel}")
                    if (aiProf.summaryModel.isNotBlank()) add("总结：${aiProf.summaryModel}")
                }.joinToString(" · ")
                ListRow(
                    title = aiProf.name.ifBlank { "本机 AI 与智能分流接口" },
                    subtitle = if (aiProf.isConfigured) {
                        val routingTag = if (aiProf.smartRouting) "智能分流已开" else "固定默认模型"
                        "$routeSummary · $routingTag"
                    } else {
                        "一次配置 Key，支持给语音识别与日用总结分别指定模型并智能分流调度"
                    },
                    onClick = { onOpenApiConfig("local_ai") },
                ) {
                    KumepoButton(
                        text = if (aiProf.isConfigured) "编辑 API" else "配置 API",
                        variant = ButtonVariant.Tonal,
                        compact = true,
                        onClick = { onOpenApiConfig("local_ai") },
                    )
                }
            }

            SectionHeader("系统快捷入口", modifier = Modifier.padding(top = 16.dp))
            ListGroup {
                ListRow("桌面小组件 · 快捷磁贴 · 系统分享", subtitle = "通过标准 Android 入口提供：速记、今日待办、截图分享与 Agent 状态")
            }

            SectionHeader("体验", modifier = Modifier.padding(top = 16.dp))
            ListGroup {
                ListRow("载入示例项目与卡片", subtitle = "添加带 DDL 的示例项目、高优/常规待办及蜂蜜黄灵感卡片") {
                    KumepoButton("载入", variant = ButtonVariant.Secondary, compact = true, onClick = {
                        val n = store.seedSampleProjectsAndCards()
                        onMessage("已载入示例项目与 $n 张卡片")
                    })
                }
            }

            SectionHeader("关于", modifier = Modifier.padding(top = 16.dp))
            ListGroup {
                ListRow("Kumepo ${BuildConfig.VERSION_NAME}", subtitle = "PolyForm Noncommercial 1.0.0 · 源码开放，商业使用需授权", leadingIcon = Icons.Outlined.Info)
                GroupDivider(50.dp)
                ListRow("数据存储", subtitle = if (settings.isConnected) "本机 SQLite + 你的 Cloudflare D1" else "仅保存在本机 SQLite，不会上传", leadingIcon = Icons.Outlined.CloudOff)
            }
        }
        }
    }
}

@Composable
private fun ConnectForm(
    settings: AppSettings,
    store: KumepoStore,
    onConnected: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val scope = rememberCoroutineScope()
    var url by rememberSaveable { mutableStateOf(settings.backendUrl ?: "https://") }
    var access by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var me by remember { mutableStateOf<RelayClient.Me?>(null) }
    var selectedWs by remember { mutableStateOf<String?>(null) }
    var importPrompt by remember { mutableStateOf(0) }

    ListGroup {
        Column(Modifier.padding(16.dp)) {
            Text(
                "当前为本地模式，数据只在本机。连接你自己部署的 Kumepo Relay 后可多端同步、切换 Workspace 并配对电脑 Agent。",
                fontSize = 13.5.sp, lineHeight = 20.sp, color = c.inkSecondary,
            )
            Spacer(Modifier.height(14.dp))
            FieldLabel("实例地址")
            InputBox(url, { url = it; me = null }, "https://kumepo-relay.<subdomain>.workers.dev", monospace = true)
            Spacer(Modifier.height(12.dp))
            FieldLabel("访问令牌")
            SecretBox(access, { access = it; me = null }, "Web 端登录后获得的 access token")
            Spacer(Modifier.height(12.dp))
            FieldLabel("刷新令牌（可选，用于自动续期）")
            SecretBox(refresh, { refresh = it }, "kmref_…")

            me?.let { m ->
                Spacer(Modifier.height(14.dp))
                FieldLabel("选择 Workspace · 已登录为 ${m.displayName}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    m.workspaces.forEach { w -> KumepoChip("${w.name} · ${w.role}", selectedWs == w.id, onClick = { selectedWs = w.id }) }
                }
            }
            error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, fontSize = 13.sp, color = c.danger)
            }
            Spacer(Modifier.height(16.dp))
            if (me == null) {
                KumepoButton(
                    if (busy) "正在验证…" else "验证连接",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy && url.startsWith("https://") && url.length > 10 && access.isNotBlank(),
                    onClick = {
                        busy = true; error = null
                        scope.launch {
                            try {
                                val result = RelayClient(settings).probe(url.trim().trimEnd('/'), access.trim())
                                if (result.workspaces.isEmpty()) error = "该账号还没有 Workspace，请先在 Web 端创建。"
                                me = result
                                selectedWs = result.workspaces.firstOrNull()?.id
                            } catch (e: RelayClient.ApiException) {
                                error = if (e.code == 401) "令牌无效或已过期。" else e.message
                            } catch (e: Exception) {
                                error = "验证失败：${e.javaClass.simpleName}"
                            } finally {
                                busy = false
                            }
                        }
                    },
                )
            } else {
                KumepoButton(
                    "连接到此 Workspace",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selectedWs != null,
                    onClick = {
                        val m = me ?: return@KumepoButton
                        val ws = m.workspaces.first { it.id == selectedWs }
                        settings.storeTokens(access.trim(), refresh.trim().ifBlank { null })
                        settings.saveConnection(url.trim().trimEnd('/'), ws.id, ws.name, m.displayName)
                        store.reload()
                        onConnected()
                        val localCount = store.localModeTaskCount()
                        if (localCount > 0) importPrompt = localCount else onMessage("已连接 ${ws.name}")
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text("令牌经 Android Keystore 加密后保存在本机，不会写入日志。", fontSize = 12.sp, color = c.inkTertiary)
        }
    }

    if (importPrompt > 0) {
        AlertDialog(
            onDismissRequest = { importPrompt = 0 },
            title = { Text("导入本地任务？") },
            text = { Text("本地模式中有 $importPrompt 条任务。导入后会同步到当前 Workspace；本地副本保持不变。") },
            confirmButton = {
                TextButton(onClick = {
                    val n = store.importLocalTasksIntoCurrent()
                    importPrompt = 0
                    onMessage("已导入 $n 条任务")
                }) { Text("导入") }
            },
            dismissButton = { TextButton(onClick = { importPrompt = 0 }) { Text("暂不") } },
        )
    }
}

/**
 * Dedicated secondary screen for configuring either API Voice Transcription ("asr")
 * or Local Message-Processing AI Model ("local_ai"), keeping the main Settings page slim and clean.
 */
@Composable
fun ApiConfigScreen(
    target: String,
    settings: AppSettings,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val isAsr = target == "asr"

    Column(
        Modifier
            .fillMaxSize()
            .background(c.canvas)
            .navigationBarsPadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回设置", tint = c.inkPrimary)
            }
            Text(
                text = if (isAsr) "配置 API 语音转写" else "配置本地消息处理 API",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = c.inkPrimary,
            )
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize(),
        ) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 32.dp),
        ) {
            ListGroup {
                if (isAsr) {
                    ApiProviderConfigEditor(
                        profile = settings.asrApiProfile,
                        savedApiKeyProvider = settings::asrApiKey,
                        showSmartRoutingSlots = false,
                        namePlaceholder = "例如：OpenAI Whisper / 硅基流动",
                        endpointPlaceholder = "https://your-api-endpoint.com/v1",
                        defaultModelPlaceholder = "例如：whisper-1 / FunAudioLLM/SenseVoiceSmall",
                        helperNotice = "录音仅发送至你配置的 API 地址；密钥经 Android Keystore 加密保存在本机，不会写入日志。",
                        onSave = { name, baseUrl, newKey, models, defaultModel, _, _, _ ->
                            settings.saveAsrApiProfile(
                                name = name,
                                baseUrl = baseUrl,
                                newApiKey = newKey,
                                models = models,
                                defaultModel = defaultModel,
                                asrModel = defaultModel,
                            )
                            onMessage("已保存 API 语音转写配置")
                            onBack()
                        },
                        onClear = {
                            settings.clearAsrApiProfile()
                            onMessage("已清空 API 语音转写配置")
                        },
                        onMessage = onMessage,
                    )
                } else {
                    ApiProviderConfigEditor(
                        profile = settings.localAiProfile,
                        savedApiKeyProvider = settings::localAiApiKey,
                        showSmartRoutingSlots = true,
                        namePlaceholder = "例如：硅基流动 / OpenAI / Claude 聚合网关",
                        endpointPlaceholder = "https://your-api-endpoint.com/v1",
                        defaultModelPlaceholder = "例如：gpt-5.6-sol / claude-sonnet-4-5",
                        helperNotice = "一次填写网关与密钥，即可按任务自动分流给语音识别、日用总结与深度巡检；密钥经 Android Keystore 加密保存在本机。",
                        onSave = { name, baseUrl, newKey, models, defaultModel, asrModel, summaryModel, smartRouting ->
                            settings.saveLocalAiProfile(
                                name = name,
                                baseUrl = baseUrl,
                                newApiKey = newKey,
                                models = models,
                                defaultModel = defaultModel,
                                asrModel = asrModel,
                                summaryModel = summaryModel,
                                smartRouting = smartRouting,
                            )
                            onMessage("已保存 API 与智能分流配置")
                            onBack()
                        },
                        onClear = {
                            settings.clearLocalAiProfile()
                            onMessage("已清空本地 API 配置")
                        },
                        onMessage = onMessage,
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun ApiProviderConfigEditor(
    profile: DeviceApiProfile,
    savedApiKeyProvider: () -> String?,
    showSmartRoutingSlots: Boolean,
    namePlaceholder: String,
    endpointPlaceholder: String,
    defaultModelPlaceholder: String,
    helperNotice: String,
    onSave: (
        name: String,
        baseUrl: String,
        newApiKey: String?,
        models: List<String>,
        defaultModel: String,
        asrModel: String,
        summaryModel: String,
        smartRouting: Boolean,
    ) -> Unit,
    onClear: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val scope = rememberCoroutineScope()

    var name by rememberSaveable(profile.name) { mutableStateOf(profile.name) }
    var apiKeyInput by remember { mutableStateOf("") }
    var baseUrl by rememberSaveable(profile.baseUrl) { mutableStateOf(profile.baseUrl) }
    var models by remember(profile.models) { mutableStateOf(profile.models) }
    var defaultModel by rememberSaveable(profile.defaultModel) { mutableStateOf(profile.defaultModel) }
    var asrModel by rememberSaveable(profile.asrModel) { mutableStateOf(profile.asrModel) }
    var summaryModel by rememberSaveable(profile.summaryModel) { mutableStateOf(profile.summaryModel) }
    var smartRouting by rememberSaveable(profile.smartRouting) { mutableStateOf(profile.smartRouting) }

    // Active target slot when user taps a model chip from `模型列表`: "default" | "asr" | "summary"
    var activeSlot by remember { mutableStateOf("default") }

    var showManualAdd by remember { mutableStateOf(false) }
    var manualModelInput by remember { mutableStateOf("") }
    var testingSpeed by remember { mutableStateOf(false) }
    var probeStatusText by remember { mutableStateOf<String?>(null) }
    var probeOk by remember { mutableStateOf(true) }
    var fetchingModels by remember { mutableStateOf(false) }
    var inlineError by remember { mutableStateOf<String?>(null) }

    fun effectiveApiKey(): String = apiKeyInput.trim().ifEmpty { savedApiKeyProvider().orEmpty() }

    Column(Modifier.padding(16.dp)) {
        // 1. 名称 *
        RequiredFieldLabel("名称")
        InputBox(name, { name = it }, namePlaceholder)

        Spacer(Modifier.height(12.dp))

        // 2. API Key *
        RequiredFieldLabel("API Key")
        SecretBox(
            value = apiKeyInput,
            onChange = { apiKeyInput = it; inlineError = null },
            placeholder = if (profile.hasApiKey) "已加密保存（留空保持不变，输入新密钥可替换）" else "输入你的 API Key",
        )

        Spacer(Modifier.height(12.dp))

        // 3. API 请求地址 * + 测速 (Always responsive with spinner, inline result right below, and top toast!)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text("API 请求地址", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = c.inkSecondary)
                Text(" *", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = c.danger)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (testingSpeed) c.accentSoft else c.surfaceMuted)
                    .border(1.2.dp, if (testingSpeed) c.accent else c.hairline, RoundedCornerShape(999.dp))
                    .clickable(enabled = !testingSpeed, role = Role.Button) {
                        val trimmedUrl = baseUrl.trim()
                        if (trimmedUrl.isEmpty()) {
                            probeOk = false
                            probeStatusText = "请先填写 API 请求地址（例如 https://your-api-endpoint.com/v1）"
                            onMessage("请先填写 API 请求地址")
                            return@clickable
                        }
                        testingSpeed = true
                        probeOk = true
                        probeStatusText = "正在向接口发起测速请求…"
                        inlineError = null
                        scope.launch {
                            runCatching { DeviceAiClient.probeLatency(trimmedUrl, effectiveApiKey()) }
                                .onSuccess { res ->
                                    probeOk = true
                                    probeStatusText = res.statusSummary
                                    onMessage("测速完成：${res.statusSummary}")
                                }
                                .onFailure { err ->
                                    probeOk = false
                                    val detail = err.message?.takeIf { it.isNotBlank() } ?: "无法连接，请检查地址与网络"
                                    probeStatusText = detail
                                    onMessage("测速失败：$detail")
                                }
                            testingSpeed = false
                        }
                    }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            ) {
                if (testingSpeed) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = c.accent, modifier = Modifier.size(13.dp))
                } else {
                    Icon(Icons.Outlined.Speed, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                }
                Spacer(Modifier.width(5.dp))
                Text(if (testingSpeed) "测速中…" else "测速", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = c.accent)
            }
        }
        InputBox(baseUrl, { baseUrl = it; probeStatusText = null; inlineError = null }, endpointPlaceholder, monospace = true)

        // Immediate, always-visible latency / connection result directly beneath the URL field
        probeStatusText?.let { status ->
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KumepoShapes.chip)
                    .background(if (probeOk) c.successSoft else c.dangerSoft)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Text(
                    text = if (testingSpeed) status else if (probeOk) "✓ $status" else "✕ $status",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (probeOk) c.success else c.danger,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 4. 模型列表 + 获取模型列表 + 手动添加
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
            Text("模型列表", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = c.inkSecondary, modifier = Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surfaceMuted)
                    .border(1.dp, c.hairline, RoundedCornerShape(10.dp))
                    .clickable(enabled = !fetchingModels, role = Role.Button) {
                        val key = effectiveApiKey()
                        if (baseUrl.isBlank() || key.isBlank()) {
                            inlineError = "请先填写 API Key 和 API 请求地址"
                            onMessage("请先填写 API Key 和 API 请求地址")
                            return@clickable
                        }
                        fetchingModels = true
                        inlineError = null
                        scope.launch {
                            runCatching { DeviceAiClient.fetchModels(baseUrl, key) }
                                .onSuccess { fetched ->
                                    if (fetched.isEmpty()) {
                                        inlineError = "接口未返回可用模型，可点击「手动添加」"
                                    } else {
                                        val merged = (fetched + models).distinct()
                                        models = merged
                                        if (defaultModel.isBlank()) {
                                            defaultModel = fetched.firstOrNull { !ApiModelRouter.looksLikeAsrModel(it) } ?: fetched.first()
                                        }
                                        if (showSmartRoutingSlots && smartRouting) {
                                            if (asrModel.isBlank()) {
                                                ApiModelRouter.suggestAsrModel(merged)?.let { asrModel = it }
                                            }
                                            if (summaryModel.isBlank()) {
                                                ApiModelRouter.suggestSummaryModel(merged)?.let { summaryModel = it }
                                            }
                                        }
                                        onMessage("已获取 ${fetched.size} 个模型并完成智能匹配")
                                    }
                                }
                                .onFailure { err ->
                                    val msg = err.message ?: "获取模型列表失败"
                                    inlineError = msg
                                    onMessage(msg)
                                }
                            fetchingModels = false
                        }
                    }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
            ) {
                if (fetchingModels) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = c.accent, modifier = Modifier.size(13.dp))
                } else {
                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(13.5.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text(if (fetchingModels) "获取中…" else "获取模型列表", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surfaceMuted)
                    .border(1.dp, c.hairline, RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { showManualAdd = !showManualAdd }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(13.5.dp))
                Spacer(Modifier.width(3.dp))
                Text("手动添加", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
            }
        }

        if (showManualAdd) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    InputBox(manualModelInput, { manualModelInput = it }, "输入模型 ID（如 gpt-5.6-sol / whisper-1）", monospace = true)
                }
                KumepoButton(
                    text = "添加",
                    variant = ButtonVariant.Tonal,
                    compact = true,
                    enabled = manualModelInput.trim().isNotEmpty(),
                    onClick = {
                        val id = manualModelInput.trim()
                        if (id.isNotEmpty()) {
                            models = (listOf(id) + models).distinct()
                            when {
                                showSmartRoutingSlots && activeSlot == "asr" -> asrModel = id
                                showSmartRoutingSlots && activeSlot == "summary" -> summaryModel = id
                                defaultModel.isBlank() -> defaultModel = id
                            }
                            manualModelInput = ""
                            showManualAdd = false
                        }
                    },
                )
            }
        }

        if (models.isNotEmpty()) {
            if (showSmartRoutingSlots) {
                val targetName = when (activeSlot) {
                    "asr" -> "语音识别模型"
                    "summary" -> "日用总结模型"
                    else -> "默认主力模型"
                }
                Text(
                    "点击下方模型可快速填入当前选中的「$targetName」：",
                    fontSize = 11.5.sp,
                    color = c.inkTertiary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 10.dp),
            ) {
                models.take(40).forEach { mId ->
                    val isAssigned = mId == defaultModel || (showSmartRoutingSlots && (mId == asrModel || mId == summaryModel))
                    val prefix = when {
                        showSmartRoutingSlots && ApiModelRouter.looksLikeAsrModel(mId) -> "🎙 "
                        showSmartRoutingSlots && ApiModelRouter.looksLikeSummaryModel(mId) -> "✨ "
                        else -> ""
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isAssigned) c.accentSoft else c.surfaceMuted)
                            .border(1.2.dp, if (isAssigned) c.accent else c.hairline, RoundedCornerShape(999.dp))
                            .clickable(role = Role.Button) {
                                when {
                                    !showSmartRoutingSlots -> defaultModel = mId
                                    activeSlot == "asr" -> asrModel = mId
                                    activeSlot == "summary" -> summaryModel = mId
                                    else -> defaultModel = mId
                                }
                            }
                            .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    ) {
                        Text(
                            text = "$prefix$mId",
                            fontSize = 12.sp,
                            fontWeight = if (isAssigned) FontWeight.Bold else FontWeight.Medium,
                            color = if (isAssigned) c.accent else c.inkPrimary,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "移除模型",
                            tint = c.inkTertiary,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable {
                                    models = models.filterNot { it == mId }
                                    if (defaultModel == mId) defaultModel = models.firstOrNull().orEmpty()
                                    if (asrModel == mId) asrModel = ""
                                    if (summaryModel == mId) summaryModel = ""
                                },
                        )
                    }
                }
            }
        } else {
            Text("尚未添加模型，可点击右上角「获取模型列表」或「手动添加」。", fontSize = 12.sp, color = c.inkTertiary)
            Spacer(Modifier.height(10.dp))
        }

        // 5. 模型槽位 & 智能分流调度
        if (showSmartRoutingSlots) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KumepoShapes.control)
                    .background(c.surfaceMuted)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = c.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("智能分流调度", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary)
                    Text("按场景自动分配语音识别、日用总结与主力模型，失败时自动安全降级", fontSize = 11.5.sp, color = c.inkTertiary)
                }
                Switch(checked = smartRouting, onCheckedChange = { smartRouting = it })
            }

            Spacer(Modifier.height(12.dp))

            ModelSlotField(
                label = "默认主力模型（深度巡检 / 兜底）",
                icon = Icons.Outlined.AutoAwesome,
                selected = activeSlot == "default",
                value = defaultModel,
                placeholder = defaultModelPlaceholder,
                onFocusSlot = { activeSlot = "default" },
                onChange = { defaultModel = it },
            )

            Spacer(Modifier.height(10.dp))

            ModelSlotField(
                label = "语音识别模型（录音自动转写专用，可选）",
                icon = Icons.Outlined.Mic,
                selected = activeSlot == "asr",
                value = asrModel,
                placeholder = "例如：whisper-1 / FunAudioLLM/SenseVoiceSmall",
                onFocusSlot = { activeSlot = "asr" },
                onChange = { asrModel = it },
            )

            Spacer(Modifier.height(10.dp))

            ModelSlotField(
                label = "日用总结模型（任务分类 / 日报总结专用，可选）",
                icon = Icons.Outlined.Summarize,
                selected = activeSlot == "summary",
                value = summaryModel,
                placeholder = "例如：gpt-4o-mini / deepseek-chat / claude-haiku",
                onFocusSlot = { activeSlot = "summary" },
                onChange = { summaryModel = it },
            )

            // Live Smart Routing Preview Card
            Spacer(Modifier.height(12.dp))
            val previewAsr = asrModel.ifBlank { if (smartRouting) ApiModelRouter.suggestAsrModel(models) ?: "未指定（走独立语音或系统听写）" else "关闭分流" }
            val previewSummary = summaryModel.ifBlank {
                if (smartRouting) ApiModelRouter.suggestSummaryModel(models) ?: defaultModel.ifBlank { "未指定" } else defaultModel.ifBlank { "未指定" }
            }
            val previewDeep = defaultModel.ifBlank { summaryModel.ifBlank { "未指定" } }
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KumepoShapes.chip)
                    .background(c.accentSoft.copy(alpha = 0.5f))
                    .border(1.dp, c.accentSoftLip, KumepoShapes.chip)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    if (smartRouting) "当前智能分流策略预览" else "当前策略（固定默认模型）",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.accent,
                )
                Text("• 语音转写 → $previewAsr", fontSize = 12.sp, color = c.inkSecondary)
                Text("• 日用总结 / 自动分类 → $previewSummary", fontSize = 12.sp, color = c.inkSecondary)
                Text("• 复杂项目深度巡检 → $previewDeep", fontSize = 12.sp, color = c.inkSecondary)
            }
        } else {
            FieldLabel("默认转写模型")
            InputBox(defaultModel, { defaultModel = it }, defaultModelPlaceholder, monospace = true)
        }

        inlineError?.let { err ->
            Spacer(Modifier.height(8.dp))
            Text(err, fontSize = 12.5.sp, color = c.danger)
        }

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (profile.isConfigured || profile.baseUrl.isNotBlank()) {
                KumepoButton(
                    text = "清空",
                    variant = ButtonVariant.Secondary,
                    compact = true,
                    modifier = Modifier.weight(0.65f),
                    onClick = {
                        name = ""; apiKeyInput = ""; baseUrl = ""; models = emptyList()
                        defaultModel = ""; asrModel = ""; summaryModel = ""
                        probeStatusText = null; inlineError = null
                        onClear()
                    },
                )
            }
            KumepoButton(
                text = "保存配置",
                variant = ButtonVariant.Primary,
                compact = true,
                modifier = Modifier.weight(1.35f),
                onClick = {
                    val key = effectiveApiKey()
                    if (baseUrl.isBlank()) {
                        inlineError = "请填写 API 请求地址"
                        return@KumepoButton
                    }
                    val validUrl = runCatching { DeviceAiClient.validateBaseUrl(baseUrl) }.getOrElse {
                        inlineError = it.message
                        return@KumepoButton
                    }
                    if (key.isBlank()) {
                        inlineError = "请填写 API Key"
                        return@KumepoButton
                    }
                    val chosenDefault = defaultModel.trim().ifBlank { summaryModel.trim().ifBlank { models.firstOrNull().orEmpty() } }
                    if (chosenDefault.isBlank() && asrModel.trim().isBlank()) {
                        inlineError = "请至少填写或选择一个模型"
                        return@KumepoButton
                    }
                    val mergedModels = (models + listOf(chosenDefault, asrModel.trim(), summaryModel.trim()))
                        .filter { it.isNotBlank() }
                        .distinct()
                    models = mergedModels
                    defaultModel = chosenDefault
                    inlineError = null
                    onSave(
                        name.trim().ifBlank { "自定义 API" },
                        validUrl,
                        apiKeyInput.trim().takeIf { it.isNotEmpty() },
                        mergedModels,
                        chosenDefault,
                        asrModel.trim(),
                        summaryModel.trim(),
                        smartRouting,
                    )
                    apiKeyInput = ""
                },
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(helperNotice, fontSize = 11.5.sp, lineHeight = 16.sp, color = c.inkTertiary)
    }
}

@Composable
private fun ModelSlotField(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    value: String,
    placeholder: String,
    onFocusSlot: () -> Unit,
    onChange: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KumepoShapes.control)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) c.accent else c.hairline,
                shape = KumepoShapes.control,
            )
            .clickable { onFocusSlot() }
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
            Icon(icon, null, tint = if (selected) c.accent else c.inkTertiary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) c.accent else c.inkSecondary,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Text("点选上方模型填入", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = c.accent)
            }
        }
        InputBox(value, { onFocusSlot(); onChange(it) }, placeholder, monospace = true)
    }
}

@Composable
private fun RequiredFieldLabel(text: String) {
    val c = LocalKumepoColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
        Text(text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = c.inkSecondary)
        Text(" *", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = c.danger)
    }
}

@Composable
private fun SecretBox(value: String, onChange: (String) -> Unit, placeholder: String) {
    val c = LocalKumepoColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(KumepoShapes.control)
            .background(c.surfaceMuted)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) Text(placeholder, fontSize = 14.sp, color = c.inkTertiary)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            textStyle = TextStyle(fontSize = 14.sp, color = c.inkPrimary, fontFamily = FontFamily.Monospace),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
