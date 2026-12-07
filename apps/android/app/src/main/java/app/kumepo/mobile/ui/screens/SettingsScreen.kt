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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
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
import app.kumepo.mobile.data.AppSettings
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

    Column(
        Modifier
            .fillMaxSize()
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

/**
 * Dedicated Settings screen opened via the top-right Gear icon in 「我的」.
 */
@Composable
fun AppSettingsScreen(
    settings: AppSettings,
    store: KumepoStore,
    onBack: () -> Unit,
    onReopenOnboarding: () -> Unit,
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

        Column(
            Modifier
                .fillMaxSize()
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
                ListRow(
                    "AI 自动巡检项目与灵感",
                    subtitle = "连接 AI 模型后自动巡检当前项目：生成虚线待办建议，并清理已落地灵感（可撤销）",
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

            SectionHeader("端侧语音转写", modifier = Modifier.padding(top = 16.dp))
            ListGroup {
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
                                val mb = String.format("%.1f", installState.downloadedBytes / (1024f * 1024f))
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
