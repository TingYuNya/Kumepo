package app.kumepo.mobile.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.DeviceAiClient
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.data.LocalProject
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.data.RelayClient
import app.kumepo.mobile.data.TodoExporter
import app.kumepo.mobile.ui.Dates
import app.kumepo.mobile.ui.KumepoStore
import app.kumepo.mobile.ui.components.DispatchProjectOption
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
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

const val UNASSIGNED_PROJECT_ID = "__unassigned__"

data class UnifiedProject(
    val id: String,
    val name: String,
    val description: String,
    val deadlineDate: String?,
    val isRemote: Boolean,
    val localProject: LocalProject?,
)

fun sortPlanTasks(list: List<LocalTask>): List<LocalTask> {
    val statusRank = mapOf("ai_suggested" to 0, "in_progress" to 1, "open" to 2, "done" to 3)
    val prioRank = mapOf("urgent" to 0, "high" to 1, "medium" to 2, "low" to 3, "none" to 4)
    val catRank = mapOf("bug" to 0, "requirement" to 1, "todo" to 2)
    return list.sortedWith(
        compareBy<LocalTask>(
            { statusRank[it.status] ?: 2 },
            { if (Dates.isOverdue(it)) 0 else 1 },
            { prioRank[it.priority] ?: 4 },
            { catRank[it.category] ?: 2 },
            { it.allDayDate ?: "9999" },
        ).thenByDescending { it.updatedAt },
    )
}

fun mergeUnifiedProjects(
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

fun retentionLabel(days: Int): String = when (days) {
    1 -> "1天后自动删"
    7 -> "7天后自动删"
    30 -> "30天后自动删"
    else -> "仅手动删除"
}

/**
 * Clean, card-first Plan Screen:
 *  - All project items aggregate together cleanly with a tiny Filter Badge Popover (`筛选与显示`).
 *  - Compact Export button for one-tap PNG long-image, Excel-compatible CSV table, or AI Daily Summary.
 *  - Roomy hint-free flippable cards, long-press Dispatch project sub-list, real Agent name,
 *    full local & remote project deletion, and manual/scheduled completed-task cleanup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(
    store: KumepoStore,
    settings: AppSettings,
    agent: AgentState,
    aiReviewBusy: Boolean,
    activeAgentDisplayName: String?,
    onOpenTask: (LocalTask) -> Unit,
    onToggle: (LocalTask) -> Unit,
    onDeleteTask: (LocalTask) -> Unit,
    onClearCompleted: (List<LocalTask>) -> Unit,
    onAcceptSuggestion: (LocalTask) -> Unit,
    onDismissSuggestion: (LocalTask) -> Unit,
    onDispatchTask: (LocalTask, String?) -> Unit,
    onConvertItem: (LocalCaptureItem, String?) -> Unit,
    onDispatchItem: (LocalCaptureItem, String?) -> Unit,
    onRetranscribeItem: (LocalCaptureItem) -> Unit,
    onDeleteItem: (LocalCaptureItem) -> Unit,
    onDeleteProject: (UnifiedProject) -> Unit,
    onAiReviewProject: (UnifiedProject, List<LocalTask>, List<LocalCaptureItem>) -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isProjectMode = settings.planViewMode != "time"

    val unifiedProjects = remember(store.projects.toList(), agent.projects.toList()) {
        mergeUnifiedProjects(store.projects.toList(), agent.projects.toList())
    }
    val dispatchOptions = remember(unifiedProjects) {
        unifiedProjects.map { DispatchProjectOption(it.id, it.name, it.isRemote) }
    }

    val validProjectIds = remember(unifiedProjects) { unifiedProjects.map { it.id }.toSet() }
    val unassignedTasks = store.tasks.filter { it.projectId.isNullOrBlank() || it.projectId !in validProjectIds }
    val unassignedItems = store.items.filter { it.projectId.isNullOrBlank() || it.projectId !in validProjectIds }
    val showUnassignedTab = unassignedTasks.isNotEmpty() || unassignedItems.isNotEmpty() || unifiedProjects.isEmpty()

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

    // Automatically purge expired completed tasks if scheduled cleanup is enabled
    LaunchedEffect(settings.completedAutoDeleteDays) {
        val purged = store.purgeExpiredCompletedTasks(settings.completedAutoDeleteDays)
        if (purged > 0) {
            onMessage("已按定时规则自动清理 $purged 条已完成任务")
        }
    }

    val activeProject = unifiedProjects.firstOrNull { it.id == activeProjectId }
    var timeSubTab by rememberSaveable { mutableStateOf("today") }
    var showDoneExpanded by rememberSaveable { mutableStateOf(true) }

    var showCreateProjectSheet by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<UnifiedProject?>(null) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showRetentionDialog by remember { mutableStateOf(false) }

    val hasAiCapability = (settings.isConnected && agent.providers.isNotEmpty()) || settings.isLocalAiConfigured
    var autoReviewedIds by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(activeProject?.id, hasAiCapability, settings.aiAutoReviewOnOpen, settings.filterShowAiSuggestions) {
        val proj = activeProject ?: return@LaunchedEffect
        if (!isProjectMode || !settings.aiAutoReviewOnOpen || !settings.filterShowAiSuggestions || !hasAiCapability) return@LaunchedEffect
        if (aiReviewBusy || proj.id in autoReviewedIds) return@LaunchedEffect
        val projTasks = store.tasks.filter { it.projectId == proj.id }
        val projItems = store.items.filter { it.projectId == proj.id }
        if (projTasks.isEmpty() && projItems.isEmpty()) return@LaunchedEffect
        autoReviewedIds = autoReviewedIds + proj.id
        onAiReviewProject(proj, projTasks, projItems)
    }

    // Raw tasks & inspirations for active scope
    val today = Dates.today()
    val rawScopedTasks: List<LocalTask>
    val rawScopedItems: List<LocalCaptureItem>
    if (isProjectMode) {
        if (activeProject != null) {
            rawScopedTasks = sortPlanTasks(store.tasks.filter { it.projectId == activeProject.id })
            rawScopedItems = store.items.filter { it.projectId == activeProject.id }
        } else {
            rawScopedTasks = sortPlanTasks(unassignedTasks)
            rawScopedItems = unassignedItems
        }
    } else {
        if (timeSubTab == "today") {
            rawScopedTasks = sortPlanTasks(
                store.tasks.filter { t ->
                    val d = Dates.parse(t.allDayDate)
                    when {
                        t.status == "ai_suggested" -> true
                        t.status == "done" -> d == today || Dates.isSameLocalDay(t.completedAt ?: t.updatedAt, today)
                        else -> d == null || !d.isAfter(today)
                    }
                },
            )
            rawScopedItems = store.items.toList()
        } else {
            rawScopedTasks = sortPlanTasks(store.tasks.toList())
            rawScopedItems = store.items.toList()
        }
    }

    // Apply compact filter popover toggles
    fun matchesCategoryFilter(t: LocalTask): Boolean = when (t.category) {
        "bug" -> settings.filterShowBug
        "requirement" -> settings.filterShowRequirement
        else -> settings.filterShowTodo
    }

    val visibleItems = if (settings.filterShowInspiration) rawScopedItems else emptyList()
    val aiSuggestions = if (settings.filterShowAiSuggestions) {
        rawScopedTasks.filter { it.status == "ai_suggested" && matchesCategoryFilter(it) }
    } else {
        emptyList()
    }
    val activeTodos = rawScopedTasks.filter { it.status != "done" && it.status != "ai_suggested" && matchesCategoryFilter(it) }
    val doneTodos = if (settings.filterShowDone) {
        rawScopedTasks.filter { it.status == "done" && matchesCategoryFilter(it) }
    } else {
        emptyList()
    }

    val totalActiveCount = rawScopedTasks.count { it.status != "done" && it.status != "ai_suggested" }
    val totalDoneCount = rawScopedTasks.count { it.status == "done" }

    val pepoMood = when {
        aiReviewBusy -> PepoState.ORGANIZING
        agent.activeRuns > 0 -> PepoState.CODING
        agent.approvals.isNotEmpty() -> PepoState.APPROVAL
        totalActiveCount == 0 && totalDoneCount > 0 -> PepoState.CELEBRATING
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
        append("待办 $totalActiveCount")
        if (rawScopedItems.isNotEmpty()) append(" · 灵感 ${rawScopedItems.size}")
        if (aiSuggestions.isNotEmpty()) append(" · AI建议 ${aiSuggestions.size}")
        if (totalDoneCount > 0) append(" · 已完成 $totalDoneCount")
    }

    val ddlLabelForExport = activeProject?.deadlineDate?.let { Dates.parse(it) }?.let { d ->
        val left = Dates.daysUntil(d)
        when {
            left < 0 -> "已逾期 ${-left} 天"
            left == 0L -> "今天截止"
            else -> "DDL 剩 $left 天 (${d.monthValue}/${d.dayOfMonth})"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas),
        contentPadding = ContentPadding,
    ) {
        // 1. Top Coral Banner with Pepo V2 + Compact DDL / Progress / AI bar (tapping title edits/deletes project!)
        item(key = "plan_banner") {
            KumepoUnitBanner(
                eyebrow = bannerEyebrow,
                title = bannerTitle,
                subtitle = bannerSubtitle,
                trailingContent = {
                    PepoMascot(state = pepoMood, size = 60.dp, frameless = true)
                },
                bottomContent = if (isProjectMode && activeProject != null) {
                    {
                        BannerCompactDdlStrip(
                            project = activeProject,
                            totalTasks = totalActiveCount + totalDoneCount,
                            doneTasks = totalDoneCount,
                            aiConnected = hasAiCapability,
                            aiReviewBusy = aiReviewBusy,
                            onEditProject = { editingProject = activeProject },
                            onTriggerAiReview = { onAiReviewProject(activeProject, rawScopedTasks, rawScopedItems) },
                        )
                    }
                } else {
                    null
                },
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 10.dp)
                    .then(
                        if (isProjectMode && activeProject != null) {
                            Modifier.clickable { editingProject = activeProject }
                        } else {
                            Modifier
                        },
                    ),
            )
        }

        item(key = "ai_review_loader") {
            SmoothLoadingBar(visible = aiReviewBusy, modifier = Modifier.padding(bottom = 6.dp))
        }

        // 2. Compact Project Strip / Time Switcher + Tiny Filter Badge Popover + One-Tap Export Icon
        item(key = "nav_and_tools") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (isProjectMode) {
                        ProjectStrip(
                            projects = unifiedProjects,
                            selectedId = activeProjectId,
                            showUnassigned = showUnassignedTab,
                            unassignedCount = unassignedTasks.count { it.status != "done" } + unassignedItems.size,
                            tasksByProject = store.tasks.groupBy { it.projectId },
                            itemsByProject = store.items.groupBy { it.projectId },
                            onSelect = { settings.updateSelectedPlanProject(it) },
                            onLongPressProject = { editingProject = it },
                            onCreateProject = { showCreateProjectSheet = true },
                        )
                    } else {
                        SegmentedControl(
                            options = listOf("today" to "今天", "all" to "全部日程"),
                            selected = timeSubTab,
                            onSelect = { timeSubTab = it },
                        )
                    }
                }

                // Compact Filter Badge Icon -> opens checkable Filter Popover
                Box {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (settings.hasActivePlanFilter) c.accentSoft else c.surface)
                            .border(
                                width = if (settings.hasActivePlanFilter) 1.6.dp else 1.2.dp,
                                color = if (settings.hasActivePlanFilter) c.accent else c.hairline,
                                shape = CircleShape,
                            )
                            .clickable(role = Role.Button) { showFilterMenu = true },
                    ) {
                        Icon(
                            Icons.Outlined.Tune,
                            contentDescription = "筛选显示卡片",
                            tint = if (settings.hasActivePlanFilter) c.accent else c.inkSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        if (settings.hasActivePlanFilter) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(c.accent),
                            )
                        }
                    }

                    FilterDisplayPopover(
                        expanded = showFilterMenu,
                        settings = settings,
                        onDismiss = { showFilterMenu = false },
                    )
                }

                // Compact One-Tap Export Icon (PNG Long Image / CSV Table / Daily Summary)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(c.surface)
                        .border(1.2.dp, c.hairline, CircleShape)
                        .clickable(role = Role.Button) { showExportSheet = true },
                ) {
                    Icon(
                        Icons.Outlined.IosShare,
                        contentDescription = "一键导出 Todo",
                        tint = c.inkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // 3. Pure Card Stream
        if (aiSuggestions.isEmpty() && activeTodos.isEmpty() && visibleItems.isEmpty() && doneTodos.isEmpty()) {
            item(key = "empty_plan") {
                EmptyState(
                    title = if (settings.hasActivePlanFilter) "当前筛选条件下没有卡片" else if (isProjectMode) "这个项目还没有卡片" else "今天暂时空空如也",
                    message = if (settings.hasActivePlanFilter) "点击上方筛选角标勾选更多卡片类型，或一键恢复全部显示" else "按住或轻点右下角「+」，把待办、需求、Bug 或语音灵感装进这里",
                    state = PepoState.IDLE,
                    actionLabel = if (settings.hasActivePlanFilter) "恢复全部显示" else null,
                    onAction = if (settings.hasActivePlanFilter) {
                        { settings.resetPlanFilters() }
                    } else {
                        null
                    },
                    modifier = Modifier.padding(top = 18.dp),
                )
            }
        } else {
            // 3a. Pinned Top: Honey-Yellow Dashed Inspiration Cards
            items(visibleItems.size, key = { idx -> "insp_${visibleItems[idx].id}" }) { idx ->
                val item = visibleItems[idx]
                FlippableInspirationCard(
                    item = item,
                    dispatchProjects = dispatchOptions,
                    defaultProjectId = activeProject?.id ?: settings.lastProjectId,
                    agentDisplayName = activeAgentDisplayName,
                    onConvertToTodo = { onConvertItem(item, activeProject?.id) },
                    onDispatchIdea = { projId -> onDispatchItem(item, projId ?: activeProject?.id) },
                    onRetranscribe = { onRetranscribeItem(item) },
                    onDelete = { onDeleteItem(item) },
                    onMessage = onMessage,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }

            // 3b. AI Suggested Cards
            cardSection(
                key = "ai_sug",
                tasks = aiSuggestions,
                dispatchProjects = dispatchOptions,
                defaultProjectId = activeProject?.id ?: settings.lastProjectId,
                agentDisplayName = activeAgentDisplayName,
                showDate = !isProjectMode,
                onToggle = onToggle,
                onDeleteTask = onDeleteTask,
                onAcceptSuggestion = onAcceptSuggestion,
                onDismissSuggestion = onDismissSuggestion,
                onUpdateDescription = { t, desc -> store.updateTask(t.copy(description = desc)) },
                onOpen = onOpenTask,
                onDispatch = onDispatchTask,
            )

            // 3c. Active Solid Project Cards (Todo + Requirement + Bug unified together!)
            cardSection(
                key = "active",
                tasks = activeTodos,
                dispatchProjects = dispatchOptions,
                defaultProjectId = activeProject?.id ?: settings.lastProjectId,
                agentDisplayName = activeAgentDisplayName,
                showDate = !isProjectMode,
                onToggle = onToggle,
                onDeleteTask = onDeleteTask,
                onAcceptSuggestion = onAcceptSuggestion,
                onDismissSuggestion = onDismissSuggestion,
                onUpdateDescription = { t, desc -> store.updateTask(t.copy(description = desc)) },
                onOpen = onOpenTask,
                onDispatch = onDispatchTask,
            )

            // 3d. Completed Cards Section with Manual Clear + Scheduled Auto-Delete Picker
            if (doneTodos.isNotEmpty()) {
                item(key = "done_toggle") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(KumepoShapes.chip)
                                .clickable { showDoneExpanded = !showDoneExpanded }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                        ) {
                            Text(
                                "已完成 · ${doneTodos.size}",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.inkTertiary,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                if (showDoneExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (showDoneExpanded) "收起已完成" else "展开已完成",
                                tint = c.inkTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        // Scheduled auto-delete policy badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.surfaceMuted)
                                .clickable(role = Role.Button) { showRetentionDialog = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.Outlined.Schedule, null, tint = c.inkTertiary, modifier = Modifier.size(12.5.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(
                                retentionLabel(settings.completedAutoDeleteDays),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.inkSecondary,
                            )
                        }

                        // Manual clear all completed in scope (with Undo toast!)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.dangerSoft)
                                .clickable(role = Role.Button) { onClearCompleted(doneTodos) }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, null, tint = c.danger, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("清空", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = c.danger)
                        }
                    }
                }
                if (showDoneExpanded) {
                    cardSection(
                        key = "done",
                        tasks = doneTodos,
                        dispatchProjects = dispatchOptions,
                        defaultProjectId = activeProject?.id ?: settings.lastProjectId,
                        agentDisplayName = activeAgentDisplayName,
                        showDate = !isProjectMode,
                        onToggle = onToggle,
                        onDeleteTask = onDeleteTask,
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

    // Edit / Delete ANY Local or Remote Project Sheet
    editingProject?.let { proj ->
        ProjectEditorBottomSheet(
            existing = proj,
            onDismiss = { editingProject = null },
            onSave = { name, ddl ->
                if (proj.isRemote) {
                    store.setProjectDeadline(proj.id, proj.name, ddl)
                } else {
                    val base = proj.localProject ?: LocalProject(id = proj.id, name = proj.name)
                    store.updateProject(base.copy(name = name.ifBlank { proj.name }, deadlineDate = ddl?.toString()))
                }
                editingProject = null
                onMessage(if (ddl != null) "已更新项目与 DDL：${Dates.relativeLabel(ddl)}" else "已更新项目信息")
            },
            onDelete = {
                editingProject = null
                onDeleteProject(proj)
            },
        )
    }

    // One-Tap Export Sheet (PNG Image / CSV Table / AI Daily Summary)
    if (showExportSheet) {
        val exportTasks = aiSuggestions + activeTodos + doneTodos
        ExportTodoBottomSheet(
            projectName = bannerTitle,
            ddlLabel = ddlLabelForExport,
            tasks = exportTasks,
            inspirations = visibleItems,
            settings = settings,
            onDismiss = { showExportSheet = false },
            onSavePng = {
                scope.launch {
                    TodoExporter.savePngToGallery(context, bannerTitle, ddlLabelForExport, exportTasks, visibleItems)
                        .onSuccess { msg -> showExportSheet = false; onMessage(msg) }
                        .onFailure { err -> onMessage("导出长图失败：${err.message ?: "未知错误"}") }
                }
            },
            onSharePng = {
                scope.launch {
                    TodoExporter.createPngShareUri(context, bannerTitle, ddlLabelForExport, exportTasks, visibleItems)
                        .onSuccess { uri ->
                            showExportSheet = false
                            TodoExporter.launchShareIntent(context, uri, "image/png", "分享「$bannerTitle」待办长图")
                        }
                        .onFailure { err -> onMessage("生成分享图失败：${err.message ?: "未知错误"}") }
                }
            },
            onSaveCsv = {
                scope.launch {
                    TodoExporter.saveCsvToDownloads(context, bannerTitle, exportTasks, visibleItems)
                        .onSuccess { msg -> showExportSheet = false; onMessage(msg) }
                        .onFailure { err -> onMessage("导出表格失败：${err.message ?: "未知错误"}") }
                }
            },
            onShareCsv = {
                scope.launch {
                    TodoExporter.createCsvShareUri(context, bannerTitle, exportTasks, visibleItems)
                        .onSuccess { uri ->
                            showExportSheet = false
                            TodoExporter.launchShareIntent(context, uri, "text/csv", "分享「$bannerTitle」CSV 表格")
                        }
                        .onFailure { err -> onMessage("生成分享表格失败：${err.message ?: "未知错误"}") }
                }
            },
            onMessage = onMessage,
        )
    }

    // Scheduled Auto-Delete Policy Dialog for Completed Tasks
    if (showRetentionDialog) {
        AlertDialog(
            onDismissRequest = { showRetentionDialog = false },
            containerColor = c.surface,
            title = { Text("已完成任务清理方式", fontWeight = FontWeight.Bold, color = c.inkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "选择已完成卡片的保留周期；也可随时点击「清空」或在已完成卡片背面手动删除。",
                        fontSize = 13.5.sp,
                        color = c.inkSecondary,
                    )
                    Spacer(Modifier.height(4.dp))
                    val opts = listOf(0 to "仅手动删除", 1 to "完成后 1 天自动删", 7 to "完成后 7 天自动删", 30 to "完成后 30 天自动删")
                    opts.forEach { (days, label) ->
                        val sel = settings.completedAutoDeleteDays == days
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(KumepoShapes.chip)
                                .background(if (sel) c.accentSoft else c.surfaceMuted)
                                .border(if (sel) 1.5.dp else 1.dp, if (sel) c.accent else c.hairline, KumepoShapes.chip)
                                .clickable {
                                    settings.updateCompletedAutoDeleteDays(days)
                                    val purged = store.purgeExpiredCompletedTasks(days)
                                    showRetentionDialog = false
                                    onMessage(
                                        if (purged > 0) "已设为「$label」，并清理了 $purged 条过期已完成" else "已设为「$label」",
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(
                                label,
                                fontSize = 14.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                color = if (sel) c.accent else c.inkPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            if (sel) Icon(Icons.Filled.Check, null, tint = c.accent, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRetentionDialog = false }) { Text("关闭", color = c.accent) }
            },
        )
    }
}

@Composable
private fun FilterDisplayPopover(
    expanded: Boolean,
    settings: AppSettings,
    onDismiss: () -> Unit,
) {
    val c = LocalKumepoColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = c.surface,
    ) {
        Column(modifier = Modifier.width(226.dp).padding(vertical = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text("筛选与显示", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary, modifier = Modifier.weight(1f))
                if (settings.hasActivePlanFilter) {
                    Text(
                        "全选",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.accent,
                        modifier = Modifier.clickable { settings.resetPlanFilters() },
                    )
                }
            }
            HorizontalDivider(color = c.hairline)
            FilterCheckRow("待办卡片", settings.filterShowTodo, settings::updateFilterShowTodo)
            FilterCheckRow("需求卡片", settings.filterShowRequirement, settings::updateFilterShowRequirement)
            FilterCheckRow("Bug 卡片", settings.filterShowBug, settings::updateFilterShowBug)
            FilterCheckRow("置顶灵感卡片", settings.filterShowInspiration, settings::updateFilterShowInspiration)
            FilterCheckRow("AI 推荐与巡检", settings.filterShowAiSuggestions, settings::updateFilterShowAiSuggestions)
            FilterCheckRow("已完成任务", settings.filterShowDone, settings::updateFilterShowDone)
        }
    }
}

@Composable
private fun FilterCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = LocalKumepoColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = c.accent,
                uncheckedColor = c.inkTertiary,
                checkmarkColor = c.onAccent,
            ),
        )
        Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = c.inkPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportTodoBottomSheet(
    projectName: String,
    ddlLabel: String?,
    tasks: List<LocalTask>,
    inspirations: List<LocalCaptureItem>,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSavePng: () -> Unit,
    onSharePng: () -> Unit,
    onSaveCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var summaryBusy by remember { mutableStateOf(false) }
    var summaryText by remember { mutableStateOf<String?>(null) }
    var summaryModel by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
            Text("一键导出 · $projectName", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = c.inkPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "当前共 ${tasks.size} 张项目卡片" + if (inspirations.isNotEmpty()) " · ${inspirations.size} 条灵感" else "",
                fontSize = 13.sp,
                color = c.inkSecondary,
            )

            Spacer(Modifier.height(16.dp))

            // Option 1: PNG Long Image
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KumepoShapes.card)
                    .background(c.canvas)
                    .border(1.5.dp, c.hairline, KumepoShapes.card)
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Image, null, tint = c.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("导出为清单长图（PNG）", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary)
                        Text("暖杏珊瑚卡片风格，适合直接发给团队或存相册", fontSize = 12.sp, color = c.inkTertiary)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    KumepoButton("保存到相册", variant = ButtonVariant.Secondary, compact = true, modifier = Modifier.weight(1f), onClick = onSavePng)
                    KumepoButton("一键分享", variant = ButtonVariant.Primary, compact = true, modifier = Modifier.weight(1f), onClick = onSharePng)
                }
            }

            Spacer(Modifier.height(12.dp))

            // Option 2: CSV Table
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KumepoShapes.card)
                    .background(c.canvas)
                    .border(1.5.dp, c.hairline, KumepoShapes.card)
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.TableChart, null, tint = c.honey, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("导出为表格（CSV）", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary)
                        Text("UTF-8 BOM 编码，Excel / WPS / Numbers 直接打开零乱码", fontSize = 12.sp, color = c.inkTertiary)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    KumepoButton("保存到下载", variant = ButtonVariant.Secondary, compact = true, modifier = Modifier.weight(1f), onClick = onSaveCsv)
                    KumepoButton("分享表格", variant = ButtonVariant.Tonal, compact = true, modifier = Modifier.weight(1f), onClick = onShareCsv)
                }
            }

            // Option 3: AI Daily Summary powered by dedicated Daily Summary model
            if (settings.isLocalAiConfigured) {
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(KumepoShapes.card)
                        .background(c.accentSoft.copy(alpha = 0.55f))
                        .border(1.5.dp, c.accentSoftLip, KumepoShapes.card)
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Summarize, null, tint = c.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("AI 日用总结", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary)
                            Text("自动分流至你配置的日用总结模型，提炼进度与优先项", fontSize = 12.sp, color = c.inkSecondary)
                        }
                        KumepoButton(
                            text = if (summaryBusy) "生成中…" else "生成",
                            variant = ButtonVariant.Primary,
                            compact = true,
                            enabled = !summaryBusy,
                            onClick = {
                                summaryBusy = true
                                scope.launch {
                                    runCatching {
                                        DeviceAiClient.summarizeProjectDaily(settings, projectName, ddlLabel, tasks, inspirations)
                                    }.onSuccess { res ->
                                        summaryText = res.summary
                                        summaryModel = res.modelUsed
                                    }.onFailure { err ->
                                        onMessage("日用总结失败：${err.message ?: "请检查 API 配置"}")
                                    }
                                    summaryBusy = false
                                }
                            },
                        )
                    }
                    summaryText?.let { sum ->
                        Spacer(Modifier.height(10.dp))
                        Text(sum, fontSize = 13.5.sp, lineHeight = 20.sp, color = c.inkPrimary)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("调度模型：${summaryModel.orEmpty()}", fontSize = 11.5.sp, color = c.inkTertiary, modifier = Modifier.weight(1f))
                            KumepoButton(
                                text = "复制总结",
                                icon = Icons.Outlined.ContentCopy,
                                variant = ButtonVariant.Secondary,
                                compact = true,
                                onClick = {
                                    clipboard.setText(AnnotatedString(sum))
                                    onMessage("已复制日用总结")
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.cardSection(
    key: String,
    tasks: List<LocalTask>,
    dispatchProjects: List<DispatchProjectOption>,
    defaultProjectId: String,
    agentDisplayName: String?,
    showDate: Boolean,
    onToggle: (LocalTask) -> Unit,
    onDeleteTask: (LocalTask) -> Unit,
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
            dispatchProjects = dispatchProjects,
            defaultProjectId = defaultProjectId,
            agentDisplayName = agentDisplayName,
            showDate = showDate,
            onConfirmComplete = { onToggle(t) },
            onDeleteTask = { onDeleteTask(t) },
            onAcceptSuggestion = { onAcceptSuggestion(t) },
            onDismissSuggestion = { onDismissSuggestion(t) },
            onUpdateDescription = { desc -> onUpdateDescription(t, desc) },
            onOpenEditor = { onOpen(t) },
            onDispatchToProject = { projectId -> onDispatch(t, projectId) },
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectStrip(
    projects: List<UnifiedProject>,
    selectedId: String,
    showUnassigned: Boolean,
    unassignedCount: Int,
    tasksByProject: Map<String?, List<LocalTask>>,
    itemsByProject: Map<String?, List<LocalCaptureItem>>,
    onSelect: (String) -> Unit,
    onLongPressProject: (UnifiedProject) -> Unit,
    onCreateProject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val haptic = LocalHapticFeedback.current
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
                    .combinedClickable(
                        role = Role.Tab,
                        onClick = { onSelect(proj.id) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressProject(proj)
                        },
                    )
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

@Composable
private fun BannerCompactDdlStrip(
    project: UnifiedProject,
    totalTasks: Int,
    doneTasks: Int,
    aiConnected: Boolean,
    aiReviewBusy: Boolean,
    onEditProject: () -> Unit,
    onTriggerAiReview: () -> Unit,
) {
    val ddl = Dates.parse(project.deadlineDate)
    val daysLeft = ddl?.let(Dates::daysUntil)

    val isOverdue = daysLeft != null && daysLeft < 0
    val isUrgentSoon = daysLeft != null && daysLeft in 0..3

    val ddlPillBg = when {
        isOverdue -> Color(0xFF8A1C32)
        isUrgentSoon -> Color.White
        ddl != null -> Color(0xFFFFF3D4)
        else -> Color.White.copy(alpha = 0.20f)
    }
    val ddlPillFg = when {
        isOverdue -> Color.White
        isUrgentSoon -> Color(0xFFC24A2B)
        ddl != null -> Color(0xFF7A4E00)
        else -> Color.White
    }

    val ddlLabel = when {
        ddl == null -> "设 DDL"
        daysLeft!! < 0 -> "逾期 ${-daysLeft} 天"
        daysLeft == 0L -> "今天截止"
        else -> "剩 $daysLeft 天 · ${ddl.monthValue}/${ddl.dayOfMonth}"
    }

    val progress = if (totalTasks > 0) (doneTasks.toFloat() / totalTasks.toFloat()).coerceIn(0f, 1f) else 0f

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
                .clickable(role = Role.Button, onClick = onEditProject)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Icon(Icons.Outlined.Event, contentDescription = null, tint = ddlPillFg, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
            Text(ddlLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = ddlPillFg, maxLines = 1)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.24f)),
        ) {
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White),
                )
            }
        }
        Text(
            text = "$doneTasks/$totalTasks",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = if (aiConnected) 0.26f else 0.16f))
                .clickable(enabled = !aiReviewBusy, role = Role.Button, onClick = onTriggerAiReview)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(3.dp))
            Text(
                if (aiReviewBusy) "巡检中" else "AI 巡检",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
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
    var confirmDelete by remember { mutableStateOf(false) }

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
                    existing.isRemote -> "管理云端项目 · ${existing.name}"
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
                            .clickable(role = Role.Button) { confirmDelete = true },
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

    if (confirmDelete && existing != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.surface,
            title = { Text("删除项目「${existing.name}」？", fontWeight = FontWeight.Bold, color = c.inkPrimary) },
            text = {
                Text(
                    if (existing.isRemote) {
                        "将删除工作区中的此云端项目，该项目下已有的任务会安全保留在「未归类」中，不会丢失。"
                    } else {
                        "将删除此本地项目，该项目下已有的待办与灵感会安全保留在「未归类」中，不会丢失。"
                    },
                    fontSize = 14.sp,
                    color = c.inkSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("确认删除", color = c.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消", color = c.inkSecondary) }
            },
        )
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
