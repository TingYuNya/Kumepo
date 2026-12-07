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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.data.LocalProject
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.data.RelayClient
import app.kumepo.mobile.ui.Dates
import app.kumepo.mobile.ui.KumepoStore
import app.kumepo.mobile.ui.components.EmptyState
import app.kumepo.mobile.ui.components.FlippableInspirationCard
import app.kumepo.mobile.ui.components.FlippableTaskCard
import app.kumepo.mobile.ui.mascot.PepoMascot
import app.kumepo.mobile.ui.mascot.PepoState
import app.kumepo.mobile.ui.theme.ButtonVariant
import app.kumepo.mobile.ui.theme.ContentPadding
import app.kumepo.mobile.ui.theme.KumepoButton
import app.kumepo.mobile.ui.theme.KumepoChip
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.KumepoUnitBanner
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.SegmentedControl
import app.kumepo.mobile.ui.theme.SmoothLoadingBar
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private const val UNASSIGNED_PROJECT_ID = "__unassigned__"

data class UnifiedProject(
    val id: String,
    val name: String,
    val description: String,
    val deadlineDate: String?,
    val isRemote: Boolean,
    val localProject: LocalProject?,
)

private fun sortTasks(list: List<LocalTask>): List<LocalTask> {
    val statusRank = mapOf("ai_suggested" to 0, "in_progress" to 1, "open" to 2, "done" to 3)
    val prioRank = mapOf("urgent" to 0, "high" to 0, "medium" to 1, "low" to 2, "none" to 3)
    return list.sortedWith(
        compareBy<LocalTask>(
            { statusRank[it.status] ?: 2 },
            { if (Dates.isOverdue(it)) 0 else 1 },
            { prioRank[it.priority] ?: 3 },
            { it.allDayDate ?: "9999" },
        ).thenByDescending { it.updatedAt },
    )
}

private fun mergeProjects(
    localProjects: List<LocalProject>,
    remoteProjects: List<RelayClient.Project>,
): List<UnifiedProject> {
    val localById = localProjects.associateBy { it.id }
    val out = mutableListOf<UnifiedProject>()
    val seen = mutableSetOf<String>()

    remoteProjects.forEach { rp ->
        val localMeta = localById[rp.id]
        out.add(
            UnifiedProject(
                id = rp.id,
                name = rp.name,
                description = rp.description.ifBlank { localMeta?.description.orEmpty() },
                deadlineDate = localMeta?.deadlineDate,
                isRemote = true,
                localProject = localMeta,
            ),
        )
        seen.add(rp.id)
    }
    localProjects.forEach { lp ->
        if (lp.id !in seen) {
            out.add(
                UnifiedProject(
                    id = lp.id,
                    name = lp.name,
                    description = lp.description,
                    deadlineDate = lp.deadlineDate,
                    isRemote = false,
                    localProject = lp,
                ),
            )
            seen.add(lp.id)
        }
    }
    return out
}

/**
 * Clean, card-first Plan Screen supporting two user-chosen workflows (selectable at onboarding & in Settings):
 *  1. Project-First Mode (default): Horizontal Project strip + single focused Project DDL countdown & progress card +
 *     visual-status flippable cards (solid white/rose Todos, dashed apricot AI suggestions, dashed honey Inspirations,
 *     translucent faded Completed cards). Zero cluttered search/filter bars or redundant add rows.
 *  2. Time-First Mode: Minimal Today / All-Schedule switcher with the same pure color + dashed/solid/faded card feed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(
    store: KumepoStore,
    settings: AppSettings,
    agent: AgentState,
    aiReviewBusy: Boolean,
    onOpenTask: (LocalTask) -> Unit,
    onToggle: (LocalTask) -> Unit,
    onAcceptSuggestion: (LocalTask) -> Unit,
    onDismissSuggestion: (LocalTask) -> Unit,
    onDispatchTask: (LocalTask, String?) -> Unit,
    onConvertItem: (LocalCaptureItem, String?) -> Unit,
    onDispatchItem: (LocalCaptureItem, String?) -> Unit,
    onDeleteItem: (LocalCaptureItem) -> Unit,
    onAiReviewProject: (UnifiedProject, List<LocalTask>, List<LocalCaptureItem>) -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val isProjectMode = settings.planViewMode != "time"

    val unifiedProjects = remember(store.projects.toList(), agent.projects) {
        mergeProjects(store.projects.toList(), agent.projects)
    }

    val validProjectIds = remember(unifiedProjects) { unifiedProjects.map { it.id }.toSet() }
    val unassignedTasks = store.tasks.filter { it.projectId.isNullOrBlank() || it.projectId !in validProjectIds }
    val unassignedItems = store.items.filter { it.projectId.isNullOrBlank() || it.projectId !in validProjectIds }
    val showUnassignedTab = unassignedTasks.isNotEmpty() || unassignedItems.isNotEmpty() || unifiedProjects.isEmpty()

    // Ensure selected project stays valid
    val activeProjectId = remember(settings.selectedPlanProjectId, unifiedProjects, showUnassignedTab) {
        val saved = settings.selectedPlanProjectId
        when {
            saved.isNotBlank() && unifiedProjects.any { it.id == saved } -> saved
            saved == UNASSIGNED_PROJECT_ID && showUnassignedTab -> UNASSIGNED_PROJECT_ID
            unifiedProjects.isNotEmpty() -> unifiedProjects.first().id
            else -> UNASSIGNED_PROJECT_ID
        }
    }
    LaunchedEffect(activeProjectId) {
        if (settings.selectedPlanProjectId != activeProjectId) {
            settings.updateSelectedPlanProject(activeProjectId)
        }
    }

    val activeProject = unifiedProjects.firstOrNull { it.id == activeProjectId }
    var timeSubTab by rememberSaveable { mutableStateOf("today") }
    var showDone by rememberSaveable { mutableStateOf(true) }

    // Project create / edit / DDL sheet state
    var showCreateProjectSheet by remember { mutableStateOf(false) }
    var editingDdlProject by remember { mutableStateOf<UnifiedProject?>(null) }

    // Optional automatic real AI project review when switching to a project while connected to an AI provider
    var autoReviewedIds by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(activeProject?.id, settings.isConnected, agent.providers.size, settings.aiAutoReviewOnOpen) {
        val proj = activeProject ?: return@LaunchedEffect
        if (!isProjectMode || !settings.aiAutoReviewOnOpen || !settings.isConnected) return@LaunchedEffect
        if (agent.providers.isEmpty() || aiReviewBusy || proj.id in autoReviewedIds) return@LaunchedEffect
        val projTasks = store.tasks.filter { it.projectId == proj.id }
        val projItems = store.items.filter { it.projectId == proj.id }
        if (projTasks.isEmpty() && projItems.isEmpty()) return@LaunchedEffect
        autoReviewedIds = autoReviewedIds + proj.id
        onAiReviewProject(proj, projTasks, projItems)
    }

    // Filter tasks & inspirations for the active mode
    val today = Dates.today()
    val scopedTasks: List<LocalTask>
    val scopedItems: List<LocalCaptureItem>
    if (isProjectMode) {
        if (activeProject != null) {
            scopedTasks = sortTasks(store.tasks.filter { it.projectId == activeProject.id })
            scopedItems = store.items.filter { it.projectId == activeProject.id }
        } else {
            scopedTasks = sortTasks(unassignedTasks)
            scopedItems = unassignedItems
        }
    } else {
        if (timeSubTab == "today") {
            scopedTasks = sortTasks(
                store.tasks.filter { t ->
                    val d = Dates.parse(t.allDayDate)
                    when {
                        t.status == "ai_suggested" -> true
                        t.status == "done" -> d == today || Dates.isSameLocalDay(t.updatedAt, today)
                        else -> d == null || !d.isAfter(today)
                    }
                },
            )
            scopedItems = store.items.toList()
        } else {
            scopedTasks = sortTasks(store.tasks.toList())
            scopedItems = store.items.toList()
        }
    }

    val aiSuggestions = scopedTasks.filter { it.status == "ai_suggested" }
    val activeTodos = scopedTasks.filter { it.status != "done" && it.status != "ai_suggested" }
    val doneTodos = scopedTasks.filter { it.status == "done" }

    val pepoMood = when {
        aiReviewBusy -> PepoState.ORGANIZING
        agent.activeRuns > 0 -> PepoState.CODING
        agent.approvals.isNotEmpty() -> PepoState.APPROVAL
        activeTodos.isEmpty() && doneTodos.isNotEmpty() -> PepoState.CELEBRATING
        else -> PepoState.IDLE
    }

    val bannerEyebrow = buildString {
        append(Dates.headerLabel())
        append(" · ")
        append(if (isProjectMode) "项目推进" else "时间日程")
    }
    val bannerTitle = when {
        isProjectMode -> activeProject?.name ?: "未归类"
        timeSubTab == "today" -> "今日计划"
        else -> "全部日程"
    }
    val bannerSubtitle = buildString {
        append("待办 ${activeTodos.size}")
        if (scopedItems.isNotEmpty()) append(" · 灵感 ${scopedItems.size}")
        if (aiSuggestions.isNotEmpty()) append(" · AI建议 ${aiSuggestions.size}")
        if (doneTodos.isNotEmpty()) append(" · 已完成 ${doneTodos.size}")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas),
        contentPadding = ContentPadding,
    ) {
        // 1. Top Coral Banner with frameless Pepo V2
        item(key = "plan_banner") {
            KumepoUnitBanner(
                eyebrow = bannerEyebrow,
                title = bannerTitle,
                subtitle = bannerSubtitle,
                trailingContent = {
                    PepoMascot(state = pepoMood, size = 68.dp, frameless = true)
                },
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
        }

        // Smooth slim progress shimmer when AI Project Review is running
        item(key = "ai_review_loader") {
            SmoothLoadingBar(visible = aiReviewBusy, modifier = Modifier.padding(bottom = 6.dp))
        }

        // 2. Mode-specific navigation header (clean Project strip OR clean 2-tab Time toggle — ZERO search/filter clutter!)
        if (isProjectMode) {
            item(key = "project_strip") {
                ProjectStrip(
                    projects = unifiedProjects,
                    selectedId = activeProjectId,
                    showUnassigned = showUnassignedTab,
                    unassignedCount = unassignedTasks.count { it.status != "done" } + unassignedItems.size,
                    tasksByProject = store.tasks.groupBy { it.projectId },
                    itemsByProject = store.items.groupBy { it.projectId },
                    onSelect = { settings.updateSelectedPlanProject(it) },
                    onCreateProject = { showCreateProjectSheet = true },
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }

            // 3. Single focused Project DDL Countdown + Progress Bar + AI Review Card
            if (activeProject != null) {
                item(key = "project_ddl_${activeProject.id}") {
                    ProjectDdlProgressCard(
                        project = activeProject,
                        totalTasks = activeTodos.size + doneTodos.size,
                        doneTasks = doneTodos.size,
                        aiConnected = settings.isConnected && agent.providers.isNotEmpty(),
                        aiReviewBusy = aiReviewBusy,
                        onEditDdl = { editingDdlProject = activeProject },
                        onTriggerAiReview = {
                            onAiReviewProject(activeProject, scopedTasks, scopedItems)
                        },
                        modifier = Modifier.padding(bottom = 14.dp),
                    )
                }
            }
        } else {
            item(key = "time_mode_switch") {
                SegmentedControl(
                    options = listOf("today" to "今天", "all" to "全部日程"),
                    selected = timeSubTab,
                    onSelect = { timeSubTab = it },
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }
        }

        // 4. Pure Card Stream (Color + Solid / Dashed / Translucent encode every state!)
        if (aiSuggestions.isEmpty() && activeTodos.isEmpty() && scopedItems.isEmpty() && doneTodos.isEmpty()) {
            item(key = "empty_plan") {
                EmptyState(
                    title = if (isProjectMode) "这个项目还没有卡片" else "今天暂时空空如也",
                    message = "按住或轻点右下角「+」，把待办、录音或灵感卡片装进这里",
                    state = PepoState.IDLE,
                    modifier = Modifier.padding(top = 18.dp),
                )
            }
        } else {
            // 4a. AI Suggested Cards (warm apricot + dashed coral border)
            cardSection(
                key = "ai_sug",
                tasks = aiSuggestions,
                remoteProjects = agent.projects,
                defaultProjectId = activeProject?.id ?: settings.lastProjectId,
                isConnected = settings.isConnected,
                showDate = !isProjectMode,
                onToggle = onToggle,
                onAcceptSuggestion = onAcceptSuggestion,
                onDismissSuggestion = onDismissSuggestion,
                onUpdateDescription = { t, desc -> store.updateTask(t.copy(description = desc)) },
                onOpen = onOpenTask,
                onDispatch = onDispatchTask,
            )

            // 4b. Active Solid Todo Cards (rose-coral urgent/overdue, pure white normal)
            cardSection(
                key = "active",
                tasks = activeTodos,
                remoteProjects = agent.projects,
                defaultProjectId = activeProject?.id ?: settings.lastProjectId,
                isConnected = settings.isConnected,
                showDate = !isProjectMode,
                onToggle = onToggle,
                onAcceptSuggestion = onAcceptSuggestion,
                onDismissSuggestion = onDismissSuggestion,
                onUpdateDescription = { t, desc -> store.updateTask(t.copy(description = desc)) },
                onOpen = onOpenTask,
                onDispatch = onDispatchTask,
            )

            // 4c. Dashed Honey-Yellow Inspiration Cards (directly inline in the project/time feed!)
            items(scopedItems.size, key = { idx -> "insp_${scopedItems[idx].id}" }) { idx ->
                val item = scopedItems[idx]
                FlippableInspirationCard(
                    item = item,
                    onConvertToTodo = { onConvertItem(item, activeProject?.id) },
                    onDispatchIdea = { onDispatchItem(item, activeProject?.id) },
                    onDelete = { onDeleteItem(item) },
                    modifier = Modifier.padding(bottom = 11.dp),
                )
            }

            // 4d. Translucent Faded Completed Cards (collapsible quietly below)
            if (doneTodos.isNotEmpty()) {
                item(key = "done_toggle") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(KumepoShapes.chip)
                            .clickable { showDone = !showDone }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                    ) {
                        Text(
                            "已完成 · ${doneTodos.size}",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.inkTertiary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            if (showDone) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (showDone) "收起已完成" else "展开已完成",
                            tint = c.inkTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (showDone) {
                    cardSection(
                        key = "done",
                        tasks = doneTodos,
                        remoteProjects = agent.projects,
                        defaultProjectId = activeProject?.id ?: settings.lastProjectId,
                        isConnected = settings.isConnected,
                        showDate = !isProjectMode,
                        onToggle = onToggle,
                        onAcceptSuggestion = onAcceptSuggestion,
                        onDismissSuggestion = onDismissSuggestion,
                        onUpdateDescription = { t, desc -> store.updateTask(t.copy(description = desc)) },
                        onOpen = onOpenTask,
                        onDispatch = onDispatchTask,
                    )
                }
            }
        }
    }

    // Create New Local Project Sheet
    if (showCreateProjectSheet) {
        ProjectEditorBottomSheet(
            existing = null,
            onDismiss = { showCreateProjectSheet = false },
            onSave = { name, ddl ->
                val created = store.addProject(name = name, deadlineDate = ddl)
                settings.updateSelectedPlanProject(created.id)
                showCreateProjectSheet = false
                onMessage("已创建项目「${created.name}」")
            },
            onDelete = null,
        )
    }

    // Edit Project Name / DDL Sheet
    editingDdlProject?.let { proj ->
        ProjectEditorBottomSheet(
            existing = proj,
            onDismiss = { editingDdlProject = null },
            onSave = { name, ddl ->
                if (proj.isRemote) {
                    store.setProjectDeadline(proj.id, proj.name, ddl)
                } else {
                    val base = proj.localProject ?: LocalProject(id = proj.id, name = proj.name)
                    store.updateProject(base.copy(name = name.ifBlank { proj.name }, deadlineDate = ddl?.toString()))
                }
                editingDdlProject = null
                onMessage(if (ddl != null) "已设置项目 DDL：${Dates.relativeLabel(ddl)}" else "已清除项目 DDL")
            },
            onDelete = if (!proj.isRemote && proj.localProject != null && store.projects.size > 1) {
                {
                    store.deleteProject(proj.localProject)
                    editingDdlProject = null
                    onMessage("已删除项目（原任务已保留在未归类）")
                }
            } else {
                null
            },
        )
    }
}

private fun LazyListScope.cardSection(
    key: String,
    tasks: List<LocalTask>,
    remoteProjects: List<RelayClient.Project>,
    defaultProjectId: String,
    isConnected: Boolean,
    showDate: Boolean,
    onToggle: (LocalTask) -> Unit,
    onAcceptSuggestion: (LocalTask) -> Unit,
    onDismissSuggestion: (LocalTask) -> Unit,
    onUpdateDescription: (LocalTask, String) -> Unit,
    onOpen: (LocalTask) -> Unit,
    onDispatch: (LocalTask, String?) -> Unit,
) {
    items(tasks.size, key = { idx -> "fc_${key}_${tasks[idx].id}" }) { idx ->
        val t = tasks[idx]
        FlippableTaskCard(
            task = t,
            projects = remoteProjects,
            defaultProjectId = defaultProjectId,
            isConnected = isConnected,
            showDate = showDate,
            onConfirmComplete = { onToggle(t) },
            onAcceptSuggestion = { onAcceptSuggestion(t) },
            onDismissSuggestion = { onDismissSuggestion(t) },
            onUpdateDescription = { desc -> onUpdateDescription(t, desc) },
            onOpenEditor = { onOpen(t) },
            onDispatchToProject = { projectId -> onDispatch(t, projectId) },
            modifier = Modifier.padding(bottom = 11.dp),
        )
    }
}

@Composable
private fun ProjectStrip(
    projects: List<UnifiedProject>,
    selectedId: String,
    showUnassigned: Boolean,
    unassignedCount: Int,
    tasksByProject: Map<String?, List<LocalTask>>,
    itemsByProject: Map<String?, List<LocalCaptureItem>>,
    onSelect: (String) -> Unit,
    onCreateProject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        projects.forEach { proj ->
            val selected = proj.id == selectedId
            val openCount = (tasksByProject[proj.id]?.count { it.status != "done" } ?: 0) +
                (itemsByProject[proj.id]?.size ?: 0)
            val ddlDays = Dates.parse(proj.deadlineDate)?.let(Dates::daysUntil)
            val dotColor = when {
                ddlDays == null -> null
                ddlDays < 0 -> c.danger
                ddlDays <= 3 -> Color(0xFFE46442)
                else -> Color(0xFFD9A33A)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) c.accentSoft else c.surface)
                    .border(if (selected) 1.8.dp else 1.2.dp, if (selected) c.accent else c.hairline, RoundedCornerShape(999.dp))
                    .clickable(role = Role.Tab) { onSelect(proj.id) }
                    .padding(horizontal = 13.dp, vertical = 9.dp),
            ) {
                if (dotColor != null) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = proj.name,
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) c.accent else c.inkPrimary,
                    maxLines = 1,
                )
                if (openCount > 0) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "$openCount",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) c.accent else c.inkTertiary,
                    )
                }
            }
        }

        if (showUnassigned) {
            val selected = selectedId == UNASSIGNED_PROJECT_ID
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) c.accentSoft else c.surface)
                    .border(if (selected) 1.8.dp else 1.2.dp, if (selected) c.accent else c.hairline, RoundedCornerShape(999.dp))
                    .clickable(role = Role.Tab) { onSelect(UNASSIGNED_PROJECT_ID) }
                    .padding(horizontal = 13.dp, vertical = 9.dp),
            ) {
                Text(
                    "未归类",
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) c.accent else c.inkSecondary,
                )
                if (unassignedCount > 0) {
                    Spacer(Modifier.width(5.dp))
                    Text("$unassignedCount", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selected) c.accent else c.inkTertiary)
                }
            }
        }

        // Crisp flat `+ 新项目` chip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(c.surfaceMuted)
                .border(1.2.dp, c.hairline, RoundedCornerShape(999.dp))
                .clickable(role = Role.Button, onClick = onCreateProject)
                .padding(horizontal = 11.dp, vertical = 9.dp),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "新建项目", tint = c.inkSecondary, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(3.dp))
            Text("新项目", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.inkSecondary)
        }
    }
}

/**
 * Single focused Project DDL Countdown + Progress Bar + AI Review Card:
 *  - Normal (>3 days): warm sand/honey palette.
 *  - Soon (0..3 days): warm Apricot-Coral accent (`#E46442`).
 *  - Overdue (<0 days): strawberry Rose danger (`#C93852`).
 *  - Flat, crisp, zero drop shadow.
 */
@Composable
private fun ProjectDdlProgressCard(
    project: UnifiedProject,
    totalTasks: Int,
    doneTasks: Int,
    aiConnected: Boolean,
    aiReviewBusy: Boolean,
    onEditDdl: () -> Unit,
    onTriggerAiReview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val ddl = Dates.parse(project.deadlineDate)
    val daysLeft = ddl?.let(Dates::daysUntil)

    val isOverdue = daysLeft != null && daysLeft < 0
    val isUrgentSoon = daysLeft != null && daysLeft in 0..3

    val cardBg = when {
        isOverdue -> if (c.isDark) Color(0xFF351B21) else Color(0xFFFFF0F3)
        isUrgentSoon -> if (c.isDark) Color(0xFF362219) else Color(0xFFFFF3EC)
        else -> c.surface
    }
    val cardBorder = when {
        isOverdue -> c.danger
        isUrgentSoon -> Color(0xFFE46442)
        else -> c.hairline
    }
    val ddlPillBg = when {
        isOverdue -> c.danger
        isUrgentSoon -> Color(0xFFE46442)
        ddl != null -> if (c.isDark) Color(0xFF423523) else Color(0xFFFFF3D6)
        else -> c.surfaceMuted
    }
    val ddlPillFg = when {
        isOverdue || isUrgentSoon -> Color.White
        ddl != null -> if (c.isDark) Color(0xFFFFDF8A) else Color(0xFF8A5D00)
        else -> c.inkSecondary
    }
    val barFillColor = when {
        isOverdue -> c.danger
        isUrgentSoon -> Color(0xFFE46442)
        else -> c.accent
    }

    val ddlLabel = when {
        ddl == null -> "设置项目 DDL"
        daysLeft!! < 0 -> "DDL · 已逾期 ${-daysLeft} 天"
        daysLeft == 0L -> "DDL · 今天截止"
        else -> "DDL · 剩 $daysLeft 天（${ddl.monthValue}月${ddl.dayOfMonth}日）"
    }

    val progress = if (totalTasks > 0) (doneTasks.toFloat() / totalTasks.toFloat()).coerceIn(0f, 1f) else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(KumepoShapes.card)
            .background(cardBg)
            .border(1.5.dp, cardBorder, KumepoShapes.card)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(ddlPillBg)
                    .clickable(role = Role.Button, onClick = onEditDdl)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Icon(Icons.Outlined.Event, contentDescription = null, tint = ddlPillFg, modifier = Modifier.size(13.5.dp))
                Spacer(Modifier.width(5.dp))
                Text(ddlLabel, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = ddlPillFg, maxLines = 1)
            }

            Spacer(Modifier.weight(1f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (aiConnected) c.accentSoft else c.surfaceMuted)
                    .border(
                        1.dp,
                        if (aiConnected) c.accent.copy(alpha = 0.45f) else c.hairline,
                        RoundedCornerShape(999.dp),
                    )
                    .clickable(enabled = !aiReviewBusy, role = Role.Button, onClick = onTriggerAiReview)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = if (aiConnected) c.accent else c.inkTertiary,
                    modifier = Modifier.size(13.5.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    if (aiReviewBusy) "巡检中…" else "AI 巡检",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (aiConnected) c.accent else c.inkSecondary,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (c.isDark) Color(0xFF3D332C) else Color(0xFFEFE5DA)),
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(barFillColor),
                    )
                }
            }
            Text(
                text = if (totalTasks == 0) "待开始" else "已完成 $doneTasks / $totalTasks",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = c.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectEditorBottomSheet(
    existing: UnifiedProject?,
    onDismiss: () -> Unit,
    onSave: (name: String, deadline: LocalDate?) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val c = LocalKumepoColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var ddl by rememberSaveable(existing?.id) { mutableStateOf(Dates.parse(existing?.deadlineDate)) }
    var showDatePicker by remember { mutableStateOf(false) }

    val today = Dates.today()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surface,
        shape = KumepoShapes.sheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = when {
                    existing == null -> "新建项目"
                    existing.isRemote -> "设置项目 DDL · ${existing.name}"
                    else -> "编辑项目与 DDL"
                },
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                color = c.inkPrimary,
            )

            if (existing == null || !existing.isRemote) {
                Spacer(Modifier.height(14.dp))
                Text("项目名称", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.inkSecondary)
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(KumepoShapes.control)
                        .background(c.canvas)
                        .border(1.5.dp, c.hairline, KumepoShapes.control)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (name.isEmpty()) {
                        Text("例如：Kumepo 移动端、毕业设计、个人博客…", fontSize = 14.5.sp, color = c.inkTertiary)
                    }
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("项目 DDL（截止日期）", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.inkSecondary, modifier = Modifier.weight(1f))
                if (ddl != null) {
                    Text(
                        "${ddl!!.year}年${ddl!!.monthValue}月${ddl!!.dayOfMonth}日",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.accent,
                    )
                } else {
                    Text("未设置", fontSize = 13.sp, color = c.inkTertiary)
                }
            }
            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                val quickOptions = listOf(
                    "3 天后" to today.plusDays(3),
                    "7 天后" to today.plusDays(7),
                    "14 天后" to today.plusDays(14),
                    "30 天后" to today.plusDays(30),
                )
                quickOptions.forEach { (label, d) ->
                    KumepoChip(
                        label = label,
                        selected = ddl == d,
                        onClick = { ddl = d },
                    )
                }
                KumepoChip(
                    label = "自选日期",
                    selected = false,
                    icon = Icons.Outlined.CalendarToday,
                    onClick = { showDatePicker = true },
                )
                if (ddl != null) {
                    KumepoChip(
                        label = "清除",
                        selected = false,
                        onClick = { ddl = null },
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (onDelete != null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(KumepoShapes.control)
                            .background(c.dangerSoft)
                            .border(1.5.dp, c.danger.copy(alpha = 0.35f), KumepoShapes.control)
                            .clickable(role = Role.Button, onClick = onDelete),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除项目", tint = c.danger, modifier = Modifier.size(20.dp))
                    }
                }
                KumepoButton(
                    text = "取消",
                    variant = ButtonVariant.Secondary,
                    modifier = Modifier.weight(0.8f),
                    onClick = onDismiss,
                )
                KumepoButton(
                    text = "保存",
                    variant = ButtonVariant.Primary,
                    enabled = existing?.isRemote == true || name.trim().isNotEmpty(),
                    modifier = Modifier.weight(1.2f),
                    onClick = { onSave(name.trim(), ddl) },
                )
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = (ddl ?: today.plusDays(7)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { ms ->
                            ddl = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        showDatePicker = false
                    },
                ) { Text("确定", color = c.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消", color = c.inkSecondary) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
