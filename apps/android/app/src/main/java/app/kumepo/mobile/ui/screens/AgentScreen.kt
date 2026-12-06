package app.kumepo.mobile.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.RelayClient
import app.kumepo.mobile.ui.Dates
import app.kumepo.mobile.ui.components.EmptyState
import app.kumepo.mobile.ui.components.FieldLabel
import app.kumepo.mobile.ui.mascot.PepoState
import app.kumepo.mobile.ui.theme.ButtonVariant
import app.kumepo.mobile.ui.theme.CodeBlock
import app.kumepo.mobile.ui.theme.ContentPadding
import app.kumepo.mobile.ui.theme.GroupDivider
import app.kumepo.mobile.ui.theme.KumepoButton
import app.kumepo.mobile.ui.theme.KumepoChip
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.ListGroup
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.PageHeader
import app.kumepo.mobile.ui.theme.SectionHeader
import app.kumepo.mobile.ui.theme.SegmentedControl
import app.kumepo.mobile.ui.theme.StatusBadge
import app.kumepo.mobile.ui.theme.Tone
import kotlinx.coroutines.launch

/** Live Agent state fetched from the user's own relay. Nothing here is simulated. */
class AgentState(private val settings: AppSettings) {
    val client = RelayClient(settings)
    val projects = mutableStateListOf<RelayClient.Project>()
    val providers = mutableStateListOf<RelayClient.Provider>()
    val runners = mutableStateListOf<RelayClient.Runner>()
    val runs = mutableStateListOf<RelayClient.Run>()
    val approvals = mutableStateListOf<RelayClient.Approval>()
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var lastUpdated by mutableStateOf<Long?>(null)

    val activeRuns: Int get() = runs.count { it.status in ACTIVE }
    val onlineRunners: Int get() = runners.count { it.status == "online" && !it.revoked }

    /** Real selectable models aggregated from paired Runner agents and Workspace Providers. */
    val availableModels: List<String>
        get() = buildList {
            runners.filter { !it.revoked }.forEach { r ->
                r.agents.forEach { a -> a.models.forEach { m -> if (m.isNotBlank() && m !in this) add(m) } }
            }
            providers.forEach { p ->
                if (p.defaultModel.isNotBlank() && p.defaultModel !in this) add(p.defaultModel)
            }
        }

    suspend fun refresh() {
        val ws = settings.workspaceId ?: return
        if (!settings.isConnected) return
        loading = true
        try {
            val r = client.runners(ws)
            val rs = client.runs(ws)
            val ap = client.approvals(ws, "pending")
            val prjs = runCatching { client.projects(ws) }.getOrDefault(emptyList())
            val prvs = runCatching { client.providers(ws) }.getOrDefault(emptyList())
            projects.clear(); projects.addAll(prjs)
            providers.clear(); providers.addAll(prvs)
            runners.clear(); runners.addAll(r)
            runs.clear(); runs.addAll(rs)
            approvals.clear(); approvals.addAll(ap)
            error = null
            lastUpdated = System.currentTimeMillis()
        } catch (e: RelayClient.ApiException) {
            error = when (e.code) {
                401 -> "登录已过期，请在「我的」中重新连接。"
                403 -> "当前账号没有查看 Agent 的权限。"
                else -> e.message ?: "加载失败"
            }
        } catch (e: Exception) {
            error = "加载失败：${e.javaClass.simpleName}"
        } finally {
            loading = false
        }
    }

    fun clear() {
        projects.clear(); providers.clear(); runners.clear(); runs.clear(); approvals.clear()
        error = null; lastUpdated = null
    }

    companion object {
        val ACTIVE = setOf("queued", "claimed", "running", "awaiting_approval", "waiting_approval", "starting")
    }
}

fun runStatusLabel(status: String): Pair<String, Tone> = when (status) {
    "queued" -> "排队中" to Tone.Neutral
    "claimed", "starting" -> "已领取" to Tone.Info
    "running" -> "运行中" to Tone.Info
    "awaiting_approval", "waiting_approval" -> "待审批" to Tone.Warning
    "succeeded", "completed", "done" -> "已完成" to Tone.Success
    "failed", "error" -> "失败" to Tone.Danger
    "canceled", "cancelled" -> "已取消" to Tone.Neutral
    "interrupted", "lost" -> "已中断" to Tone.Warning
    else -> status to Tone.Neutral
}

private fun riskTone(risk: String): Pair<String, Tone> = when (risk) {
    "critical" -> "极高风险" to Tone.Danger
    "high" -> "高风险" to Tone.Danger
    "medium" -> "中风险" to Tone.Warning
    else -> "低风险" to Tone.Neutral
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentScreen(
    settings: AppSettings,
    state: AgentState,
    dispatchPrompt: String?,
    onDispatchConsumed: () -> Unit,
    onOpenSettings: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val scope = rememberCoroutineScope()
    var openRun by remember { mutableStateOf<RelayClient.Run?>(null) }
    var showDispatch by remember { mutableStateOf(false) }
    var busyApproval by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dispatchPrompt) {
        if (dispatchPrompt != null && settings.isConnected) showDispatch = true
    }

    if (!settings.isConnected) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 120.dp),
        ) {
            PageHeader("Agent", eyebrow = "远程项目与模型协作")
            Column(Modifier.padding(horizontal = 16.dp)) {
                // Project & Model selector preview (honest offline state — zero fake models/projects)
                AgentContextSelectorCard(
                    connected = false,
                    projects = emptyList(),
                    models = emptyList(),
                    selectedProjectId = settings.lastProjectId,
                    selectedModelId = settings.lastModelId,
                    onSelectProject = settings::updateLastProject,
                    onSelectModel = settings::updateLastModel,
                    onOpenConnect = onOpenSettings,
                )
                Spacer(Modifier.height(14.dp))
                ListGroup {
                    EmptyState(
                        title = "尚未连接实例",
                        message = "Agent 在你自己的电脑或服务器上运行。连接自托管的 Kumepo Relay 后，即可在这里切换真实项目、模型、查看运行日志与审批。",
                        state = PepoState.OFFLINE,
                        actionLabel = "前往「我的」连接实例",
                        onAction = onOpenSettings,
                    )
                }
                SectionHeader("接入步骤", modifier = Modifier.padding(top = 12.dp))
                ListGroup {
                    SetupStep(1, "部署 Relay", "按 README 用 Cloudflare 免费套餐部署 Worker + D1。")
                    GroupDivider(52.dp)
                    SetupStep(2, "连接本机", "在底栏「我的 › 自托管实例」填写地址与访问令牌。")
                    GroupDivider(52.dp)
                    SetupStep(3, "配对电脑", "在电脑上运行下列命令，并授权项目目录。")
                    CodeBlock(Modifier.padding(start = 52.dp, end = 16.dp, bottom = 14.dp)) {
                        CodeLine("kumepo pair --url <RELAY_URL> --code <CODE>", c.codeText)
                        CodeLine("kumepo start", c.codeText)
                    }
                }
            }
        }
        return
    }

    LazyColumn(contentPadding = ContentPadding, modifier = Modifier.fillMaxSize()) {
        item {
            PageHeader(
                title = "Agent",
                eyebrow = settings.workspaceName ?: "Workspace",
                horizontalInset = 4.dp,
                actions = {
                    IconButton(onClick = { scope.launch { state.refresh() } }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新", tint = c.inkSecondary)
                    }
                    KumepoButton("新建", icon = Icons.Outlined.Add, compact = true, onClick = { showDispatch = true })
                },
            )
        }
        item {
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = c.accent, trackColor = Color.Transparent)
            else Spacer(Modifier.height(2.dp))
        }
        state.error?.let { err ->
            item {
                ListGroup(Modifier.padding(top = 8.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, null, tint = c.danger, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(err, fontSize = 13.sp, color = c.inkPrimary, modifier = Modifier.weight(1f))
                        KumepoButton("重试", variant = ButtonVariant.Secondary, compact = true, onClick = { scope.launch { state.refresh() } })
                    }
                }
            }
        }
        item {
            AgentContextSelectorCard(
                connected = true,
                projects = state.projects,
                models = state.availableModels,
                selectedProjectId = settings.lastProjectId,
                selectedModelId = settings.lastModelId,
                onSelectProject = settings::updateLastProject,
                onSelectModel = settings::updateLastModel,
                onOpenConnect = onOpenSettings,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item {
            ListGroup(Modifier.padding(top = 12.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                    Stat("在线 Runner", "${state.onlineRunners}/${state.runners.size}", Modifier.weight(1f))
                    Stat("运行中", "${state.activeRuns}", Modifier.weight(1f))
                    Stat("待审批", "${state.approvals.size}", Modifier.weight(1f), highlight = state.approvals.isNotEmpty())
                }
            }
        }

        if (state.approvals.isNotEmpty()) {
            item { SectionHeader("待审批", count = state.approvals.size, modifier = Modifier.padding(top = 12.dp)) }
            items(state.approvals, key = { it.id }) { a ->
                ApprovalCard(
                    approval = a,
                    busy = busyApproval == a.id,
                    onDecide = { decision ->
                        busyApproval = a.id
                        scope.launch {
                            try {
                                state.client.decide(settings.workspaceId!!, a.id, decision)
                                onMessage(if (decision == "deny") "已拒绝" else "已批准")
                                state.refresh()
                            } catch (e: Exception) {
                                onMessage("操作失败：${e.message}")
                            } finally {
                                busyApproval = null
                            }
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
            }
        }

        item { SectionHeader("运行记录", count = state.runs.size, modifier = Modifier.padding(top = 12.dp)) }
        item {
            ListGroup {
                if (state.runs.isEmpty()) {
                    EmptyState(
                        title = if (state.lastUpdated == null) "正在加载…" else "还没有运行记录",
                        message = "从任务详情或右上角「新建」把工作交给电脑上的 Agent。",
                        state = PepoState.IDLE,
                    )
                } else {
                    state.runs.take(30).forEachIndexed { i, r ->
                        if (i > 0) GroupDivider()
                        RunRow(r, runnerName = state.runners.firstOrNull { it.id == r.runnerId }?.name) { openRun = r }
                    }
                }
            }
        }

        item { SectionHeader("设备", count = state.runners.size, modifier = Modifier.padding(top = 12.dp)) }
        item {
            ListGroup {
                if (state.runners.isEmpty()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("尚未配对 Runner", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.inkPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text("在 Web 端「设备」页生成配对码，然后在电脑上运行：", fontSize = 13.sp, color = c.inkSecondary)
                        Spacer(Modifier.height(10.dp))
                        CodeBlock {
                            CodeLine("kumepo pair --url ${settings.backendUrl} --code <CODE>", c.codeText)
                        }
                    }
                } else {
                    state.runners.forEachIndexed { i, r ->
                        if (i > 0) GroupDivider(52.dp)
                        RunnerRow(r)
                    }
                }
            }
        }
        item {
            state.lastUpdated?.let {
                Text(
                    "更新于 ${Dates.relativeTime(java.time.Instant.ofEpochMilli(it).toString())} · 每 15 秒自动刷新",
                    fontSize = 12.sp,
                    color = c.inkTertiary,
                    modifier = Modifier.padding(top = 12.dp, start = 4.dp),
                )
            }
        }
    }

    openRun?.let { run ->
        RunDetailSheet(
            run = run,
            state = state,
            settings = settings,
            onDismiss = { openRun = null },
            onMessage = onMessage,
        )
    }
    if (showDispatch) {
        DispatchSheet(
            state = state,
            settings = settings,
            initialPrompt = dispatchPrompt.orEmpty(),
            onDismiss = { showDispatch = false; onDispatchConsumed() },
            onCreated = {
                showDispatch = false
                onDispatchConsumed()
                onMessage("已创建运行，等待 Runner 领取")
                scope.launch { state.refresh() }
            },
        )
    }
}

@Composable
private fun AgentContextSelectorCard(
    connected: Boolean,
    projects: List<RelayClient.Project>,
    models: List<String>,
    selectedProjectId: String,
    selectedModelId: String,
    onSelectProject: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onOpenConnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    ListGroup(modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("项目与模型", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary, modifier = Modifier.weight(1f))
                StatusBadge(if (connected) "已联动" else "未连接", if (connected) Tone.Success else Tone.Neutral)
            }
            Spacer(Modifier.height(12.dp))
            FieldLabel("当前项目")
            if (!connected) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(KumepoShapes.control)
                        .background(c.surfaceMuted)
                        .clickable(onClick = onOpenConnect)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text("连接自托管实例后可选择工作区项目", fontSize = 13.5.sp, color = c.inkSecondary, modifier = Modifier.weight(1f))
                    Text("去连接", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.accent)
                }
            } else if (projects.isEmpty()) {
                Text("当前工作区还没有项目，请先在 Web 端「项目」页创建。", fontSize = 13.5.sp, color = c.inkSecondary)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    projects.forEach { p ->
                        KumepoChip(
                            label = p.name,
                            selected = selectedProjectId == p.id || (selectedProjectId.isBlank() && p == projects.first()),
                            onClick = { onSelectProject(p.id) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            FieldLabel("默认模型")
            if (!connected) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(KumepoShapes.control)
                        .background(c.surfaceMuted)
                        .clickable(onClick = onOpenConnect)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text("配对电脑 Runner 或配置 Provider 后自动加载可用模型", fontSize = 13.5.sp, color = c.inkSecondary, modifier = Modifier.weight(1f))
                }
            } else if (models.isEmpty()) {
                Text("暂无已上报模型，配对电脑 Runner 或在 Web 端配置 Provider 后显示。", fontSize = 13.5.sp, color = c.inkSecondary)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    KumepoChip("跟随 Runner 默认", selectedModelId.isBlank(), onClick = { onSelectModel("") })
                    models.forEach { m ->
                        KumepoChip(m, selectedModelId == m, onClick = { onSelectModel(m) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupStep(n: Int, title: String, body: String) {
    val c = LocalKumepoColors.current
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(26.dp).clip(CircleShape).background(c.accentSoft),
        ) { Text("$n", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = c.accent) }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.inkPrimary)
            Spacer(Modifier.height(3.dp))
            Text(body, fontSize = 14.5.sp, lineHeight = 20.sp, color = c.inkSecondary)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier, highlight: Boolean = false) {
    val c = LocalKumepoColors.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = if (highlight) c.warning else c.inkPrimary)
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 13.5.sp, color = c.inkTertiary)
    }
}

@Composable
fun CodeLine(text: String, color: Color, bg: Color = Color.Transparent, size: Int = 13) {
    Text(
        text = text,
        color = color,
        fontFamily = FontFamily.Monospace,
        fontSize = size.sp,
        lineHeight = (size + 6).sp,
        modifier = Modifier.fillMaxWidth().background(bg).padding(horizontal = 12.dp, vertical = 1.dp),
    )
}

@Composable
private fun ApprovalCard(
    approval: RelayClient.Approval,
    busy: Boolean,
    onDecide: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val (riskLabel, riskT) = riskTone(approval.riskLevel)
    ListGroup {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(approval.toolName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary, modifier = Modifier.weight(1f))
                StatusBadge(riskLabel, riskT)
            }
            Spacer(Modifier.height(4.dp))
            Text("${approval.agentName} · 运行 ${approval.runId.takeLast(6)}", fontSize = 12.sp, color = c.inkTertiary)
            Spacer(Modifier.height(10.dp))
            CodeBlock { CodeLine(approval.commandOrScope, c.codeText) }
            if (approval.reason.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(approval.reason, fontSize = 13.sp, lineHeight = 18.sp, color = c.inkSecondary)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KumepoButton("拒绝", variant = ButtonVariant.Danger, enabled = !busy, compact = true, onClick = { onDecide("deny") })
                Spacer(Modifier.weight(1f))
                KumepoButton("本会话允许", variant = ButtonVariant.Secondary, enabled = !busy, compact = true, onClick = { onDecide("approve_session") })
                KumepoButton("允许一次", enabled = !busy, compact = true, onClick = { onDecide("approve_once") })
            }
        }
    }
}

@Composable
private fun RunRow(run: RelayClient.Run, runnerName: String?, onClick: () -> Unit) {
    val c = LocalKumepoColors.current
    val (label, tone) = runStatusLabel(run.status)
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(label, tone)
            Spacer(Modifier.width(8.dp))
            Text(
                listOfNotNull(run.adapterId, run.modelId).joinToString(" · "),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = c.inkTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(Dates.relativeTime(run.updatedAt), fontSize = 12.sp, color = c.inkTertiary)
        }
        Spacer(Modifier.height(6.dp))
        Text(run.prompt, fontSize = 16.sp, lineHeight = 22.sp, color = c.inkPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val extra = listOfNotNull(runnerName, run.diffSummary?.let { "Diff $it" }, run.testSummary?.let { "测试 $it" })
        if (extra.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(extra.joinToString(" · "), fontSize = 12.sp, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        run.errorMessage?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, fontSize = 12.sp, color = c.danger, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RunnerRow(r: RelayClient.Runner) {
    val c = LocalKumepoColors.current
    val online = r.status == "online" && !r.revoked
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top) {
        Box {
            Icon(Icons.Outlined.Computer, null, tint = c.inkSecondary, modifier = Modifier.size(22.dp))
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(c.surface)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(if (online) c.success else c.inkTertiary),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.inkPrimary, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                StatusBadge(
                    when { r.revoked -> "已吊销"; online -> "在线"; else -> "离线" },
                    when { r.revoked -> Tone.Danger; online -> Tone.Success; else -> Tone.Neutral },
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                listOf(r.platform, r.lastSeenAt?.let { "最后在线 ${Dates.relativeTime(it)}" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "),
                fontSize = 12.sp,
                color = c.inkTertiary,
            )
            if (r.agents.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    r.agents.forEach { a -> StatusBadge(if (a.isTest) "${a.name} · 测试" else a.name, if (a.isTest) Tone.Warning else Tone.Neutral) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RunDetailSheet(
    run: RelayClient.Run,
    state: AgentState,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val scope = rememberCoroutineScope()
    val events = remember { mutableStateListOf<RelayClient.RunEvent>() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(run.id) {
        try {
            events.clear(); events.addAll(state.client.runEvents(settings.workspaceId!!, run.id))
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }
    val (label, tone) = runStatusLabel(run.status)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = KumepoShapes.sheet,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(label, tone)
                Spacer(Modifier.width(8.dp))
                Text(run.id, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = c.inkTertiary)
            }
            Spacer(Modifier.height(10.dp))
            Text(run.prompt, fontSize = 15.sp, lineHeight = 22.sp, color = c.inkPrimary)
            Spacer(Modifier.height(8.dp))
            Text(
                listOfNotNull(run.adapterId, run.modelId, run.intensity, Dates.relativeTime(run.createdAt)).joinToString(" · "),
                fontSize = 12.sp,
                color = c.inkTertiary,
            )
            if (run.diffSummary != null || run.testSummary != null) {
                Spacer(Modifier.height(14.dp))
                FieldLabel("结果")
                CodeBlock {
                    run.diffSummary?.lines()?.forEach { line ->
                        when {
                            line.startsWith("+") && !line.startsWith("+++") -> CodeLine(line, c.diffAddFg, c.diffAddBg)
                            line.startsWith("-") && !line.startsWith("---") -> CodeLine(line, c.diffDelFg, c.diffDelBg)
                            line.startsWith("@@") -> CodeLine(line, c.diffHunk)
                            else -> CodeLine(line, c.codeText)
                        }
                    }
                    run.testSummary?.let { CodeLine("tests: $it", c.codeMuted) }
                }
            }
            Spacer(Modifier.height(14.dp))
            FieldLabel("事件日志")
            when {
                loading -> Text("加载中…", fontSize = 13.sp, color = c.inkTertiary)
                error != null -> Text("日志加载失败：$error", fontSize = 13.sp, color = c.danger)
                events.isEmpty() -> Text("暂无事件。Runner 领取后会按批上报。", fontSize = 13.sp, color = c.inkTertiary)
                else -> CodeBlock(Modifier.heightIn(max = 360.dp)) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        events.takeLast(200).forEach { e ->
                            CodeLine("${e.type.padEnd(14).take(14)} ${e.text}", c.codeText, size = 11)
                        }
                    }
                }
            }
            if (run.status in AgentState.ACTIVE) {
                Spacer(Modifier.height(18.dp))
                KumepoButton(
                    "取消运行",
                    variant = ButtonVariant.Danger,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            try {
                                state.client.cancelRun(settings.workspaceId!!, run.id)
                                onMessage("已请求取消")
                                state.refresh()
                                onDismiss()
                            } catch (e: Exception) {
                                onMessage("取消失败：${e.message}")
                            }
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DispatchSheet(
    state: AgentState,
    settings: AppSettings,
    initialPrompt: String,
    onDismiss: () -> Unit,
    onCreated: () -> Unit,
) {
    val c = LocalKumepoColors.current
    val scope = rememberCoroutineScope()
    val usable = state.runners.filter { !it.revoked }
    var runnerId by remember { mutableStateOf(usable.firstOrNull { it.status == "online" }?.id ?: usable.firstOrNull()?.id) }
    val runner = usable.firstOrNull { it.id == runnerId }
    var adapterId by remember(runnerId) {
        mutableStateOf(
            runner?.agents?.firstOrNull { it.adapterId == settings.lastAdapterId }?.adapterId
                ?: runner?.agents?.firstOrNull { !it.isTest }?.adapterId
                ?: runner?.agents?.firstOrNull()?.adapterId,
        )
    }
    var projectId by remember { mutableStateOf(settings.lastProjectId.ifBlank { state.projects.firstOrNull()?.id.orEmpty() }) }
    var modelId by remember(runnerId, adapterId) {
        val agentModels = runner?.agents?.firstOrNull { it.adapterId == adapterId }?.models.orEmpty()
        val combined = (agentModels + state.availableModels).distinct()
        mutableStateOf(settings.lastModelId.takeIf { it in combined } ?: combined.firstOrNull().orEmpty())
    }
    var prompt by remember { mutableStateOf(initialPrompt) }
    var intensity by remember { mutableStateOf("develop") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = KumepoShapes.sheet,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("交给 Agent", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
            Spacer(Modifier.height(4.dp))
            Text("任务将在所选电脑的独立 Git Worktree 中执行，写文件和命令需要你审批。", fontSize = 13.sp, color = c.inkSecondary)

            Spacer(Modifier.height(18.dp))
            FieldLabel("设备")
            if (usable.isEmpty()) {
                Text("还没有可用的 Runner，请先配对电脑。", fontSize = 13.sp, color = c.danger)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    usable.forEach { r ->
                        KumepoChip(
                            label = if (r.status == "online") r.name else "${r.name}（离线）",
                            selected = r.id == runnerId,
                            onClick = { runnerId = r.id },
                        )
                    }
                }
            }
            if (runner != null) {
                Spacer(Modifier.height(14.dp))
                FieldLabel("Agent")
                if (runner.agents.isEmpty()) {
                    Text("该设备未上报可用 Agent。", fontSize = 13.sp, color = c.inkTertiary)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        runner.agents.forEach { a ->
                            KumepoChip(if (a.isTest) "${a.name}（测试）" else a.name, a.adapterId == adapterId, onClick = { adapterId = a.adapterId })
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            FieldLabel("选择项目")
            if (state.projects.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    state.projects.forEach { p ->
                        KumepoChip(p.name, p.id == projectId, onClick = { projectId = p.id })
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            InputBox(projectId, { projectId = it }, "项目 ID（例如 prj_xxx）", monospace = true)
            val modelChoices = (runner?.agents?.firstOrNull { it.adapterId == adapterId }?.models.orEmpty() + state.availableModels).distinct()
            if (modelChoices.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                FieldLabel("选择模型")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    KumepoChip("默认", modelId.isBlank(), onClick = { modelId = "" })
                    modelChoices.forEach { m ->
                        KumepoChip(m, modelId == m, onClick = { modelId = m })
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            FieldLabel("执行强度")
            SegmentedControl(
                options = listOf("inspect" to "只读检查", "develop" to "开发", "verify_and_fix" to "复现修复", "review" to "审查"),
                selected = intensity,
                onSelect = { intensity = it },
            )
            Spacer(Modifier.height(14.dp))
            FieldLabel("任务说明")
            InputBox(prompt, { prompt = it }, "描述要完成的工作、验收标准…", minHeight = 120)
            error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, fontSize = 13.sp, color = c.danger)
            }
            Spacer(Modifier.height(18.dp))
            KumepoButton(
                if (submitting) "提交中…" else "开始运行",
                modifier = Modifier.fillMaxWidth(),
                enabled = !submitting && adapterId != null && projectId.isNotBlank() && prompt.isNotBlank(),
                onClick = {
                    submitting = true
                    error = null
                    scope.launch {
                        try {
                            state.client.createRun(
                                ws = settings.workspaceId!!,
                                projectId = projectId.trim(),
                                runnerId = runnerId,
                                adapterId = adapterId!!,
                                modelId = modelId.trim().ifBlank { null },
                                prompt = prompt.trim(),
                                intensity = intensity,
                            )
                            settings.updateLastProject(projectId.trim())
                            adapterId?.let(settings::updateLastAdapter)
                            settings.updateLastModel(modelId.trim())
                            onCreated()
                        } catch (e: RelayClient.ApiException) {
                            error = e.message
                        } catch (e: Exception) {
                            error = "创建失败：${e.javaClass.simpleName}"
                        } finally {
                            submitting = false
                        }
                    }
                },
            )
        }
    }
}

@Composable
fun InputBox(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    monospace: Boolean = false,
    minHeight: Int = 0,
    singleLine: Boolean = minHeight == 0,
) {
    val c = LocalKumepoColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = maxOf(44, minHeight).dp)
            .clip(KumepoShapes.control)
            .background(c.surfaceMuted)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) Text(placeholder, fontSize = 14.sp, color = c.inkTertiary)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = singleLine,
            textStyle = TextStyle(
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = c.inkPrimary,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            ),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
