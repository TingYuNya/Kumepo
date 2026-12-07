package app.kumepo.mobile.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.RelayClient
import app.kumepo.mobile.ui.Dates
import app.kumepo.mobile.ui.components.EmptyState
import app.kumepo.mobile.ui.components.FieldLabel
import app.kumepo.mobile.ui.mascot.PepoMascot
import app.kumepo.mobile.ui.mascot.PepoState
import app.kumepo.mobile.ui.theme.ButtonVariant
import app.kumepo.mobile.ui.theme.CodeBlock
import app.kumepo.mobile.ui.theme.ContentPadding
import app.kumepo.mobile.ui.theme.GroupDivider
import app.kumepo.mobile.ui.theme.KumepoButton
import app.kumepo.mobile.ui.theme.KumepoChip
import app.kumepo.mobile.ui.theme.KumepoFluidEase
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.ListGroup
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.LocalReduceMotion
import app.kumepo.mobile.ui.theme.PageHeader
import app.kumepo.mobile.ui.theme.SectionHeader
import app.kumepo.mobile.ui.theme.SegmentedControl
import app.kumepo.mobile.ui.theme.SmoothLoadingBar
import app.kumepo.mobile.ui.theme.StatusBadge
import app.kumepo.mobile.ui.theme.Tone
import kotlinx.coroutines.launch

/** Live Agent state fetched from the user's own relay. Nothing here is simulated. */
class AgentState(private val settings: AppSettings) {
    val client = RelayClient(settings)
    val workspaces = mutableStateListOf<RelayClient.Workspace>()
    val projects = mutableStateListOf<RelayClient.Project>()
    val providers = mutableStateListOf<RelayClient.Provider>()
    val runners = mutableStateListOf<RelayClient.Runner>()
    val runs = mutableStateListOf<RelayClient.Run>()
    val approvals = mutableStateListOf<RelayClient.Approval>()
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var lastUpdated by mutableStateOf<Long?>(null)

    /** Resolves a human-readable Agent display name for an adapterId across known Runners. */
    fun friendlyAgentName(adapterId: String?): String? {
        if (adapterId.isNullOrBlank()) return null
        val match = runners.asSequence()
            .flatMap { it.agents.asSequence() }
            .firstOrNull { it.adapterId == adapterId && it.name.isNotBlank() }
        return match?.name ?: adapterId
    }

    /** Preferred active Agent display name for quick-dispatch buttons (e.g. "Claude Code", "Codex"). */
    val preferredAgentDisplayName: String?
        get() {
            val usable = runners.filter { !it.revoked }
            val onlineFirst = usable.sortedByDescending { it.status == "online" }
            val savedId = settings.lastAdapterId
            if (savedId.isNotBlank()) {
                onlineFirst.asSequence()
                    .flatMap { it.agents.asSequence() }
                    .firstOrNull { it.adapterId == savedId && it.name.isNotBlank() }
                    ?.let { return it.name }
            }
            return onlineFirst.asSequence()
                .flatMap { it.agents.asSequence() }
                .firstOrNull { !it.isTest && it.name.isNotBlank() }
                ?.name
                ?: onlineFirst.asSequence()
                    .flatMap { it.agents.asSequence() }
                    .firstOrNull { it.name.isNotBlank() }
                    ?.name
        }

    val activeRuns: Int get() = runs.count { it.status in ACTIVE }
    val onlineRunners: Int get() = runners.count { it.status == "online" && !it.revoked }
    val hasPairedRunner: Boolean get() = runners.any { !it.revoked }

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
            val wss = runCatching { client.me().workspaces }.getOrDefault(emptyList())
            if (wss.isNotEmpty()) {
                workspaces.clear(); workspaces.addAll(wss)
            }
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
        workspaces.clear(); projects.clear(); providers.clear()
        runners.clear(); runs.clear(); approvals.clear()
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

/**
 * Agent Workspace Screen:
 *  - Unpaired / disconnected -> centered Pepo card with one prominent button to go pair PC in 「我的」.
 *  - Connected & paired -> Workspace selector + expandable/collapsible Project cards containing real conversations (Runs).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentScreen(
    settings: AppSettings,
    state: AgentState,
    expanded: Boolean = false,
    dispatchPrompt: String?,
    dispatchTargetProjectId: String? = null,
    onDispatchConsumed: () -> Unit,
    onSwitchWorkspace: (RelayClient.Workspace) -> Unit,
    onOpenPairing: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val scope = rememberCoroutineScope()
    var openRun by remember { mutableStateOf<RelayClient.Run?>(null) }
    var showDispatch by remember { mutableStateOf(false) }
    var dispatchProjectId by remember { mutableStateOf<String?>(null) }
    var busyApproval by remember { mutableStateOf<String?>(null) }
    val expandedProjects = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(dispatchPrompt, dispatchTargetProjectId) {
        if (dispatchPrompt != null && settings.isConnected) {
            dispatchProjectId = dispatchTargetProjectId?.takeIf { it.isNotBlank() }
                ?: settings.lastProjectId.ifBlank { state.projects.firstOrNull()?.id }
            showDispatch = true
        }
    }

    // Unconnected or unpaired -> clean centered call-to-action to pair PC in 「我的」
    val awaitingPair = !settings.isConnected || (state.lastUpdated != null && !state.hasPairedRunner)
    if (awaitingPair) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PageHeader("Agent", eyebrow = "工作区 · 项目对话", horizontalInset = 0.dp)
            Spacer(Modifier.weight(1f))
            ListGroup(Modifier.fillMaxWidth()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 34.dp),
                ) {
                    PepoMascot(
                        state = if (!settings.isConnected) PepoState.OFFLINE else PepoState.APPROVAL,
                        size = 86.dp,
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = if (!settings.isConnected) "还没有配对电脑" else "等待配对电脑 Runner",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.inkPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (!settings.isConnected) {
                            "连接自托管实例并配对你的电脑后，即可在这里切换 Workspace、按项目展开 Agent 对话与审批。"
                        } else {
                            "已连接工作区「${settings.workspaceName ?: ""}」，前往「我的」配对电脑后即可发起项目对话。"
                        },
                        fontSize = 14.5.sp,
                        lineHeight = 22.sp,
                        color = c.inkSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(22.dp))
                    KumepoButton(
                        text = "去配对电脑",
                        onClick = onOpenPairing,
                        modifier = Modifier.fillMaxWidth(0.76f),
                    )
                }
            }
            Spacer(Modifier.weight(1.2f))
        }
        return
    }

    // Group real conversations (runs) under each real Project
    val projectIds = state.projects.map { it.id }.toSet()
    val runsByProject = state.runs.groupBy { it.projectId }
    val uncategorizedRuns = state.runs.filter { it.projectId.isBlank() || it.projectId !in projectIds }

    val listPane: @Composable (Modifier) -> Unit = { listMod ->
        LazyColumn(contentPadding = ContentPadding, modifier = listMod) {
            item(key = "header") {
                PageHeader(
                    title = "Agent",
                    eyebrow = "${state.onlineRunners}/${state.runners.size} 台电脑在线",
                    horizontalInset = 4.dp,
                    actions = {
                        IconButton(onClick = { scope.launch { state.refresh() } }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "刷新", tint = c.inkSecondary)
                        }
                        KumepoButton(
                            "新对话",
                            icon = Icons.Outlined.Add,
                            compact = true,
                            onClick = {
                                dispatchProjectId = settings.lastProjectId.ifBlank { state.projects.firstOrNull()?.id }
                                showDispatch = true
                            },
                        )
                    },
                )
            }
            item(key = "loader") {
                SmoothLoadingBar(visible = state.loading, modifier = Modifier.padding(bottom = 4.dp))
            }
            state.error?.let { err ->
                item(key = "err") {
                    ListGroup(Modifier.padding(bottom = 10.dp)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = c.danger, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(err, fontSize = 13.5.sp, color = c.inkPrimary, modifier = Modifier.weight(1f))
                            KumepoButton("重试", variant = ButtonVariant.Secondary, compact = true, onClick = { scope.launch { state.refresh() } })
                        }
                    }
                }
            }

            // Workspace switcher bar
            item(key = "workspace_switcher") {
                val wsList = if (state.workspaces.isNotEmpty()) {
                    state.workspaces
                } else {
                    listOfNotNull(
                        settings.workspaceId?.let {
                            RelayClient.Workspace(it, settings.workspaceName ?: it, "")
                        },
                    )
                }
                if (wsList.isNotEmpty()) {
                    SectionHeader("Workspace", count = wsList.size)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 12.dp),
                    ) {
                        wsList.forEach { ws ->
                            KumepoChip(
                                label = ws.name,
                                selected = ws.id == settings.workspaceId,
                                onClick = {
                                    if (ws.id != settings.workspaceId) {
                                        onSwitchWorkspace(ws)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // Pending approvals (shown in-stream on phones; on foldables shown prominently in right pane!)
            if (!expanded && state.approvals.isNotEmpty()) {
                item(key = "h_approvals") { SectionHeader("待审批", count = state.approvals.size) }
                items(state.approvals, key = { "ap_${it.id}" }) { a ->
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

            // Expandable / Collapsible Projects & nested Conversations
            item(key = "h_projects") {
                SectionHeader("项目与对话", count = state.projects.size)
            }

            if (state.projects.isEmpty() && uncategorizedRuns.isEmpty()) {
                item(key = "empty_projects") {
                    ListGroup {
                        EmptyState(
                            title = if (state.lastUpdated == null) "正在加载项目…" else "还没有项目对话",
                            message = "在 Web 端创建项目，或点击右上角「新对话」直接向电脑上的 Agent 发起任务。",
                            state = PepoState.IDLE,
                            actionLabel = "发起新对话",
                            onAction = {
                                dispatchProjectId = settings.lastProjectId
                                showDispatch = true
                            },
                        )
                    }
                }
            } else {
                items(state.projects, key = { "prj_${it.id}" }) { project ->
                    val projectRuns = runsByProject[project.id].orEmpty()
                    val isExpanded = expandedProjects.getOrPut(project.id) { true }
                    ProjectConversationCard(
                        name = project.name,
                        subtitle = project.repoRef?.takeIf { it.isNotBlank() } ?: project.description.takeIf { it.isNotBlank() },
                        runs = projectRuns,
                        runners = state.runners,
                        selectedRunId = if (expanded) openRun?.id else null,
                        expanded = isExpanded,
                        onToggleExpand = { expandedProjects[project.id] = !isExpanded },
                        onNewChat = {
                            dispatchProjectId = project.id
                            settings.updateLastProject(project.id)
                            showDispatch = true
                        },
                        onOpenRun = { openRun = it },
                    )
                    Spacer(Modifier.height(12.dp))
                }

                if (uncategorizedRuns.isNotEmpty()) {
                    item(key = "prj_other") {
                        val isExpanded = expandedProjects.getOrPut("__other__") { true }
                        ProjectConversationCard(
                            name = "其他对话",
                            subtitle = "未归属到项目的运行记录",
                            runs = uncategorizedRuns,
                            runners = state.runners,
                            selectedRunId = if (expanded) openRun?.id else null,
                            expanded = isExpanded,
                            onToggleExpand = { expandedProjects["__other__"] = !isExpanded },
                            onNewChat = {
                                dispatchProjectId = settings.lastProjectId
                                showDispatch = true
                            },
                            onOpenRun = { openRun = it },
                        )
                    }
                }
            }

            item(key = "footer") {
                state.lastUpdated?.let {
                    Text(
                        "更新于 ${Dates.relativeTime(java.time.Instant.ofEpochMilli(it).toString())} · 每 15 秒自动刷新",
                        fontSize = 12.sp,
                        color = c.inkTertiary,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                    )
                }
            }
        }
    }

    if (expanded) {
        // Foldable / Wide-screen Smart Two-Pane Agent Workspace: Left list + Right live Run logs & Approvals
        Row(Modifier.fillMaxSize()) {
            listPane(Modifier.weight(1f).fillMaxHeight())
            Surface(
                shape = KumepoShapes.card,
                color = c.surface,
                border = BorderStroke(1.2.dp, c.hairline),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(top = 12.dp, end = 14.dp, bottom = 14.dp),
            ) {
                val activeRun = openRun?.let { sel -> state.runs.firstOrNull { it.id == sel.id } ?: sel }
                if (activeRun != null) {
                    RunDetailContent(
                        run = activeRun,
                        state = state,
                        settings = settings,
                        onClose = { openRun = null },
                        onMessage = onMessage,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                    ) {
                        Text("实时审批与电脑状态", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = c.inkPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text("左侧点选任一对话即可在此实时查看事件日志与 Diff；也可直接处理待审批请求。", fontSize = 13.sp, color = c.inkSecondary)

                        if (state.approvals.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            SectionHeader("待审批", count = state.approvals.size)
                            state.approvals.forEach { a ->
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
                        } else {
                            Spacer(Modifier.height(16.dp))
                            EmptyState(
                                title = "暂无待审批项",
                                message = "在左侧点选对话查看实时运行日志，或点击下方按钮向电脑发起新任务。",
                                state = PepoState.IDLE,
                                actionLabel = "发起新对话",
                                onAction = {
                                    dispatchProjectId = settings.lastProjectId.ifBlank { state.projects.firstOrNull()?.id }
                                    showDispatch = true
                                },
                            )
                        }

                        if (state.runners.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            SectionHeader("已配对电脑", count = state.runners.size)
                            ListGroup {
                                state.runners.forEachIndexed { idx, r ->
                                    if (idx > 0) GroupDivider(50.dp)
                                    RunnerRow(r)
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        listPane(Modifier.fillMaxSize())
        openRun?.let { run ->
            RunDetailSheet(
                run = run,
                state = state,
                settings = settings,
                onDismiss = { openRun = null },
                onMessage = onMessage,
            )
        }
    }
    if (showDispatch) {
        DispatchSheet(
            state = state,
            settings = settings,
            initialProjectId = dispatchProjectId ?: settings.lastProjectId,
            initialPrompt = dispatchPrompt.orEmpty(),
            onDismiss = { showDispatch = false; onDispatchConsumed() },
            onCreated = {
                showDispatch = false
                onDispatchConsumed()
                onMessage("已创建对话，等待电脑 Runner 领取")
                scope.launch { state.refresh() }
            },
        )
    }
}

@Composable
private fun ProjectConversationCard(
    name: String,
    subtitle: String?,
    runs: List<RelayClient.Run>,
    runners: List<RelayClient.Runner>,
    selectedRunId: String? = null,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onNewChat: () -> Unit,
    onOpenRun: (RelayClient.Run) -> Unit,
) {
    val c = LocalKumepoColors.current
    val reduceMotion = LocalReduceMotion.current
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 220, easing = KumepoFluidEase),
        label = "prjChevron",
    )

    ListGroup {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(KumepoShapes.chip)
                    .background(c.accentSoft),
            ) {
                Icon(Icons.Outlined.Folder, contentDescription = null, tint = c.accent, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusBadge("${runs.size} 对话", if (runs.any { it.status in AgentState.ACTIVE }) Tone.Accent else Tone.Neutral)
                }
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.5.sp,
                        color = c.inkTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onNewChat) {
                Icon(Icons.Outlined.Add, contentDescription = "在此项目新建对话", tint = c.accent, modifier = Modifier.size(22.dp))
            }
            Icon(
                Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "折叠对话" else "展开对话",
                tint = c.inkTertiary,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(22.dp)
                    .graphicsLayer { rotationZ = chevronRot },
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(if (reduceMotion) 0 else 240, easing = KumepoFluidEase)) +
                fadeIn(tween(if (reduceMotion) 0 else 200, easing = KumepoFluidEase)),
            exit = shrinkVertically(tween(if (reduceMotion) 0 else 200, easing = KumepoFluidEase)) +
                fadeOut(tween(if (reduceMotion) 0 else 160, easing = KumepoFluidEase)),
        ) {
            Column {
                GroupDivider(0.dp)
                if (runs.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onNewChat)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text("该项目还没有对话，点击开始第一条任务", fontSize = 13.5.sp, color = c.inkTertiary, modifier = Modifier.weight(1f))
                        Text("+ 新对话", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.accent)
                    }
                } else {
                    runs.take(20).forEachIndexed { i, r ->
                        if (i > 0) GroupDivider(16.dp)
                        val runner = runners.firstOrNull { it.id == r.runnerId }
                        val agentName = runner?.agents?.firstOrNull { it.adapterId == r.adapterId }?.name
                            ?: runners.asSequence().flatMap { it.agents.asSequence() }.firstOrNull { it.adapterId == r.adapterId }?.name
                        RunRow(
                            run = r,
                            runnerName = runner?.name,
                            agentDisplayName = agentName,
                            selected = selectedRunId == r.id,
                        ) { onOpenRun(r) }
                    }
                }
            }
        }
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
                Text(approval.toolName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary, modifier = Modifier.weight(1f))
                StatusBadge(riskLabel, riskT)
            }
            Spacer(Modifier.height(4.dp))
            Text("${approval.agentName} · 运行 ${approval.runId.takeLast(6)}", fontSize = 12.5.sp, color = c.inkTertiary)
            Spacer(Modifier.height(10.dp))
            CodeBlock { CodeLine(approval.commandOrScope, c.codeText) }
            if (approval.reason.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(approval.reason, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.inkSecondary)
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
private fun RunRow(
    run: RelayClient.Run,
    runnerName: String?,
    agentDisplayName: String? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val c = LocalKumepoColors.current
    val (label, tone) = runStatusLabel(run.status)
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (selected) c.accentSoft.copy(alpha = 0.55f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(label, tone)
            Spacer(Modifier.width(8.dp))
            Text(
                listOfNotNull(agentDisplayName?.takeIf { it.isNotBlank() } ?: run.adapterId, run.modelId).joinToString(" · "),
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
        Text(run.prompt, fontSize = 15.5.sp, lineHeight = 22.sp, color = c.inkPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val extra = listOfNotNull(runnerName, run.diffSummary?.let { "Diff $it" }, run.testSummary?.let { "测试 $it" })
        if (extra.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(extra.joinToString(" · "), fontSize = 12.5.sp, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        run.errorMessage?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, fontSize = 12.5.sp, color = c.danger, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun RunnerRow(r: RelayClient.Runner) {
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
                Text(r.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.inkPrimary, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                StatusBadge(
                    when { r.revoked -> "已吊销"; online -> "在线"; else -> "离线" },
                    when { r.revoked -> Tone.Danger; online -> Tone.Success; else -> Tone.Neutral },
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                listOf(r.platform, r.lastSeenAt?.let { "最后在线 ${Dates.relativeTime(it)}" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "),
                fontSize = 12.5.sp,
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

@Composable
private fun RunDetailContent(
    run: RelayClient.Run,
    state: AgentState,
    settings: AppSettings,
    onClose: (() -> Unit)?,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val scope = rememberCoroutineScope()
    val events = remember { mutableStateListOf<RelayClient.RunEvent>() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(run.id) {
        loading = true
        error = null
        try {
            events.clear(); events.addAll(state.client.runEvents(settings.workspaceId!!, run.id))
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }
    val (label, tone) = runStatusLabel(run.status)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(label, tone)
            Spacer(Modifier.width(8.dp))
            Text(run.id, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = c.inkTertiary, modifier = Modifier.weight(1f))
            if (onClose != null) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭详情", tint = c.inkTertiary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(run.prompt, fontSize = 15.5.sp, lineHeight = 22.sp, color = c.inkPrimary)
        Spacer(Modifier.height(8.dp))
        Text(
            listOfNotNull(state.friendlyAgentName(run.adapterId), run.modelId, run.intensity, Dates.relativeTime(run.createdAt)).joinToString(" · "),
            fontSize = 12.5.sp,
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
        SmoothLoadingBar(visible = loading)
        when {
            loading -> Text("加载中…", fontSize = 13.sp, color = c.inkTertiary)
            error != null -> Text("日志加载失败：$error", fontSize = 13.sp, color = c.danger)
            events.isEmpty() -> Text("暂无事件。Runner 领取后会按批上报。", fontSize = 13.sp, color = c.inkTertiary)
            else -> CodeBlock(Modifier.heightIn(max = 380.dp)) {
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
                            onClose?.invoke()
                        } catch (e: Exception) {
                            onMessage("取消失败：${e.message}")
                        }
                    }
                },
            )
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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = KumepoShapes.sheet,
    ) {
        Box(Modifier.navigationBarsPadding()) {
            RunDetailContent(
                run = run,
                state = state,
                settings = settings,
                onClose = null,
                onMessage = onMessage,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DispatchSheet(
    state: AgentState,
    settings: AppSettings,
    initialProjectId: String,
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
    var projectId by remember { mutableStateOf(initialProjectId.ifBlank { state.projects.firstOrNull()?.id.orEmpty() }) }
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
            Text("发起 Agent 对话", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary)
            Spacer(Modifier.height(4.dp))
            Text("任务将在所选电脑的独立 Git Worktree 中执行，写文件和命令需你审批。", fontSize = 13.5.sp, color = c.inkSecondary)

            Spacer(Modifier.height(18.dp))
            FieldLabel("电脑设备")
            if (usable.isEmpty()) {
                Text("还没有可用的 Runner，请先在「我的」中配对电脑。", fontSize = 13.sp, color = c.danger)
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
            FieldLabel("对话内容 / 任务说明")
            InputBox(prompt, { prompt = it }, "描述要完成的工作、验收标准…", minHeight = 120)
            error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, fontSize = 13.sp, color = c.danger)
            }
            Spacer(Modifier.height(18.dp))
            KumepoButton(
                if (submitting) "提交中…" else "开始对话",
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
