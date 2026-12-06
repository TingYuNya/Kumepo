package app.kumepo.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.ui.Dates
import app.kumepo.mobile.ui.KumepoStore
import app.kumepo.mobile.ui.components.EmptyState
import app.kumepo.mobile.ui.components.QuickAddRow
import app.kumepo.mobile.ui.components.TaskRow
import app.kumepo.mobile.ui.mascot.PepoMascot
import app.kumepo.mobile.ui.mascot.PepoState
import app.kumepo.mobile.ui.theme.ContentPadding
import app.kumepo.mobile.ui.theme.GroupDivider
import app.kumepo.mobile.ui.theme.KumepoChip
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.KumepoUnitBanner
import app.kumepo.mobile.ui.theme.ListGroup
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.PageHeader
import app.kumepo.mobile.ui.theme.SectionHeader
import app.kumepo.mobile.ui.theme.StatusBadge
import app.kumepo.mobile.ui.theme.Tone
import java.time.LocalDate

private fun LazyListScope.taskGroup(
    key: String,
    title: String,
    tasks: List<LocalTask>,
    compact: Boolean,
    showDate: Boolean,
    onToggle: (LocalTask) -> Unit,
    onOpen: (LocalTask) -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    if (tasks.isEmpty()) return
    item(key = "h_$key") {
        if (title.isNotEmpty()) {
            SectionHeader(title, count = tasks.size, modifier = Modifier.padding(top = 10.dp)) { trailing?.invoke() }
        } else {
            Spacer(Modifier.height(10.dp))
        }
    }
    item(key = "g_$key") {
        ListGroup {
            tasks.forEachIndexed { i, t ->
                if (i > 0) GroupDivider(48.dp)
                TaskRow(t, compact = compact, showDate = showDate, onToggle = { onToggle(t) }, onOpen = { onOpen(t) })
            }
        }
    }
}

private fun sortTasks(list: List<LocalTask>): List<LocalTask> {
    val rank = mapOf("urgent" to 0, "high" to 0, "medium" to 1, "low" to 2, "none" to 3)
    return list.sortedWith(compareBy<LocalTask>({ it.status == "done" }, { rank[it.priority] ?: 3 }, { it.allDayDate ?: "9999" }).thenByDescending { it.updatedAt })
}

@Composable
fun TodayScreen(
    store: KumepoStore,
    settings: AppSettings,
    agent: AgentState,
    onOpenTask: (LocalTask) -> Unit,
    onToggle: (LocalTask) -> Unit,
    onOpenAgent: () -> Unit,
    onOpenCapture: () -> Unit,
) {
    val c = LocalKumepoColors.current
    val today = Dates.today()
    val all = store.tasks
    val overdue = sortTasks(all.filter { Dates.isOverdue(it) })
    val todayOpen = sortTasks(all.filter { it.status != "done" && Dates.parse(it.allDayDate) == today })
    val doneToday = all.filter { it.status == "done" && (Dates.parse(it.allDayDate) == today || Dates.isSameLocalDay(it.updatedAt)) }
        .sortedByDescending { it.updatedAt }
    val totalToday = todayOpen.size + doneToday.size
    val pepo = when {
        agent.approvals.isNotEmpty() -> PepoState.APPROVAL
        agent.activeRuns > 0 -> PepoState.CODING
        totalToday > 0 && todayOpen.isEmpty() && overdue.isEmpty() -> PepoState.CELEBRATING
        else -> PepoState.IDLE
    }

    LazyColumn(contentPadding = ContentPadding, modifier = Modifier.fillMaxSize()) {
        item(key = "header") {
            KumepoUnitBanner(
                eyebrow = "${Dates.headerLabel(today)} · ${settings.workspaceName ?: "本地"}",
                title = "今天",
                subtitle = when {
                    totalToday == 0 && overdue.isEmpty() -> "今天还没有安排"
                    todayOpen.isEmpty() && overdue.isEmpty() -> "今天的 $totalToday 项已全部完成"
                    else -> "剩余 ${todayOpen.size + overdue.size} 项 · 已完成 ${doneToday.size} 项"
                },
                trailingIcon = Icons.Outlined.Mic,
                trailingContentDesc = "快速记录",
                onTrailingClick = onOpenCapture,
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            )
        }
        item(key = "pepo_bubble") {
            val bubbleText = when {
                agent.approvals.isNotEmpty() -> "有 ${agent.approvals.size} 项 Agent 操作等你审批"
                agent.activeRuns > 0 -> "电脑上有 ${agent.activeRuns} 个 Agent 正在工作"
                totalToday == 0 && overdue.isEmpty() -> "今天想先完成什么？点下方直接写下来吧。"
                todayOpen.isEmpty() && overdue.isEmpty() -> "太棒了！今天的任务已经全部搞定。"
                overdue.isNotEmpty() -> "有 ${overdue.size} 项逾期任务，可以先处理或移到今天。"
                else -> "还有 ${todayOpen.size} 项待办，一项一项来！"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            ) {
                PepoMascot(pepo, size = 54.dp)
                Spacer(Modifier.width(12.dp))
                Surface(
                    shape = KumepoShapes.control,
                    color = c.surface,
                    border = BorderStroke(2.dp, c.hairline),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = bubbleText,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.inkPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    )
                }
            }
        }
        if (settings.isConnected && (agent.activeRuns > 0 || agent.approvals.isNotEmpty())) {
            item(key = "agent") {
                ListGroup(Modifier.padding(bottom = 10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenAgent).padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Icon(Icons.Outlined.SmartToy, null, tint = c.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            listOfNotNull(
                                agent.activeRuns.takeIf { it > 0 }?.let { "$it 个运行中" },
                                agent.approvals.size.takeIf { it > 0 }?.let { "$it 个待审批" },
                            ).joinToString(" · "),
                            fontSize = 14.sp,
                            color = c.inkPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (agent.approvals.isNotEmpty()) StatusBadge("需要处理", Tone.Warning)
                        Icon(Icons.Outlined.ChevronRight, null, tint = c.inkTertiary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        item(key = "quickadd") {
            ListGroup { QuickAddRow("添加今天的任务") { store.addTask(it, today) } }
        }
        taskGroup(
            "overdue", "已逾期", overdue, settings.compactList, true, onToggle, onOpenTask,
            trailing = {
                TextButton(onClick = { overdue.forEach { store.updateTask(it.copy(allDayDate = today.toString())) } }) {
                    Text("全部移到今天", fontSize = 13.sp, color = c.accent)
                }
            },
        )
        taskGroup("today", "今天", todayOpen, settings.compactList, false, onToggle, onOpenTask)
        if (todayOpen.isEmpty() && overdue.isEmpty()) {
            item(key = "empty") {
                ListGroup(Modifier.padding(top = 12.dp)) {
                    EmptyState(
                        title = if (doneToday.isNotEmpty()) "今天的事都做完了" else "今天没有待办",
                        message = if (doneToday.isNotEmpty()) "可以休息一下，或者从「任务」里挑一件提前做。" else "在上方直接输入，或用右下角「记录」保存语音、截图和灵感。",
                        state = if (doneToday.isNotEmpty()) PepoState.CELEBRATING else PepoState.IDLE,
                        actionLabel = if (doneToday.isEmpty()) "打开记录" else null,
                        onAction = if (doneToday.isEmpty()) onOpenCapture else null,
                    )
                }
            }
        }
        if (doneToday.isNotEmpty()) {
            item(key = "h_done") {
                SectionHeader("已完成", count = doneToday.size, modifier = Modifier.padding(top = 10.dp)) {
                    TextButton(onClick = { settings.updateHideCompleted(!settings.hideCompleted) }) {
                        Text(if (settings.hideCompleted) "显示" else "隐藏", fontSize = 13.sp, color = c.inkSecondary)
                    }
                }
            }
            if (!settings.hideCompleted) {
                item(key = "g_done") {
                    ListGroup {
                        doneToday.forEachIndexed { i, t ->
                            if (i > 0) GroupDivider(48.dp)
                            TaskRow(t, compact = true, showDate = false, onToggle = { onToggle(t) }, onOpen = { onOpenTask(t) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TasksScreen(
    store: KumepoStore,
    settings: AppSettings,
    onOpenTask: (LocalTask) -> Unit,
    onToggle: (LocalTask) -> Unit,
) {
    val c = LocalKumepoColors.current
    var filter by rememberSaveable { mutableStateOf("all") }
    var query by rememberSaveable { mutableStateOf("") }
    val today = Dates.today()
    val open = store.tasks.filter { it.status != "done" }
    val matches: (LocalTask) -> Boolean = { t ->
        query.isBlank() || t.title.contains(query, true) || t.description.contains(query, true)
    }
    val upcomingEnd = today.plusDays(7)
    fun date(t: LocalTask): LocalDate? = Dates.parse(t.allDayDate)

    val counts = mapOf(
        "all" to open.size,
        "upcoming" to open.count { date(it)?.let { d -> !d.isBefore(today) && !d.isAfter(upcomingEnd) } == true },
        "nodate" to open.count { date(it) == null },
        "overdue" to open.count { Dates.isOverdue(it) },
        "done" to store.tasks.count { it.status == "done" },
    )

    LazyColumn(contentPadding = ContentPadding, modifier = Modifier.fillMaxSize()) {
        item(key = "header") { PageHeader("任务", eyebrow = "${open.size} 项未完成", horizontalInset = 4.dp) }
        item(key = "search") {
            ListGroup(Modifier.padding(bottom = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.defaultMinSize(minHeight = 52.dp).padding(horizontal = 16.dp),
                ) {
                    Icon(Icons.Outlined.Search, null, tint = c.inkTertiary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f).padding(vertical = 13.dp)) {
                        if (query.isEmpty()) Text("搜索任务", fontSize = 16.sp, color = c.inkTertiary)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 16.sp, color = c.inkPrimary),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "清除", tint = c.inkTertiary, modifier = Modifier.size(18.dp)) }
                    }
                }
            }
        }
        item(key = "filters") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 10.dp),
            ) {
                listOf(
                    "all" to "全部", "upcoming" to "7 天内", "nodate" to "无日期", "overdue" to "已逾期", "done" to "已完成",
                ).forEach { (k, label) -> KumepoChip(label, filter == k, onClick = { filter = k }, count = counts[k]) }
            }
        }
        if (filter != "done") {
            item(key = "quickadd") {
                ListGroup {
                    QuickAddRow(if (filter == "nodate" || filter == "all") "添加任务（无日期）" else "添加今天的任务") {
                        store.addTask(it, if (filter == "nodate" || filter == "all") null else today)
                    }
                }
            }
        }

        val compact = settings.compactList
        when (filter) {
            "all" -> {
                val list = open.filter(matches)
                val groups = linkedMapOf<String, MutableList<LocalTask>>()
                sortTasks(list).forEach { t ->
                    val d = date(t)
                    val g = when {
                        d == null -> "无日期"
                        d.isBefore(today) -> "已逾期"
                        d == today -> "今天"
                        d == today.plusDays(1) -> "明天"
                        !d.isAfter(upcomingEnd) -> "未来 7 天"
                        else -> "以后"
                    }
                    groups.getOrPut(g) { mutableListOf() }.add(t)
                }
                listOf("已逾期", "今天", "明天", "未来 7 天", "以后", "无日期").forEach { g ->
                    val items = groups[g].orEmpty().sortedBy { it.allDayDate ?: "9999" }
                    taskGroup(g, g, items, compact, g !in setOf("今天", "明天", "无日期"), onToggle, onOpenTask)
                }
                if (list.isEmpty()) item(key = "empty") { EmptyHint(query.isNotBlank()) }
            }
            else -> {
                val list = when (filter) {
                    "upcoming" -> open.filter { date(it)?.let { d -> !d.isBefore(today) && !d.isAfter(upcomingEnd) } == true }.sortedBy { it.allDayDate }
                    "nodate" -> sortTasks(open.filter { date(it) == null })
                    "overdue" -> open.filter { Dates.isOverdue(it) }.sortedBy { it.allDayDate }
                    else -> store.tasks.filter { it.status == "done" }.sortedByDescending { it.updatedAt }
                }.filter(matches)
                if (list.isEmpty()) item(key = "empty") { EmptyHint(query.isNotBlank()) }
                else taskGroup(filter, "", list, compact || filter == "done", filter != "nodate", onToggle, onOpenTask)
            }
        }
    }
}

@Composable
private fun EmptyHint(searching: Boolean) {
    ListGroup(Modifier.padding(top = 12.dp)) {
        EmptyState(
            title = if (searching) "没有匹配的任务" else "这里是空的",
            message = if (searching) "换个关键词试试。" else "新任务会按日期自动归类到这里。",
        )
    }
}

@Composable
fun InboxScreen(
    store: KumepoStore,
    onConvert: (LocalCaptureItem) -> Unit,
    onDelete: (LocalCaptureItem) -> Unit,
    onOpenCapture: () -> Unit,
) {
    val c = LocalKumepoColors.current
    var filter by rememberSaveable { mutableStateOf("all") }
    val list = store.items.filter {
        when (filter) {
            "text" -> it.sourceType == "text"
            "voice" -> it.sourceType == "voice"
            "image" -> it.sourceType == "image"
            else -> true
        }
    }
    LazyColumn(contentPadding = ContentPadding, modifier = Modifier.fillMaxSize()) {
        item { PageHeader("收件箱", eyebrow = "${store.items.size} 条未整理的记录", horizontalInset = 4.dp) }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 10.dp),
            ) {
                listOf("all" to "全部", "text" to "文字", "voice" to "语音", "image" to "截图").forEach { (k, l) ->
                    KumepoChip(l, filter == k, onClick = { filter = k })
                }
            }
        }
        if (list.isEmpty()) {
            item {
                ListGroup {
                    EmptyState(
                        title = if (store.items.isEmpty()) "收件箱是空的" else "此分类下没有记录",
                        message = "灵感、Bug 截图和语音会先保存在这里，整理后再变成任务。",
                        actionLabel = "新建记录",
                        onAction = onOpenCapture,
                    )
                }
            }
        } else {
            item {
                ListGroup {
                    list.forEachIndexed { i, item ->
                        if (i > 0) GroupDivider()
                        InboxRow(item, onConvert = { onConvert(item) }, onDelete = { onDelete(item) })
                    }
                }
            }
        }
    }
}

private fun kindLabel(kind: String): Pair<String, Tone> = when (kind) {
    "bug" -> "Bug" to Tone.Danger
    "idea" -> "灵感" to Tone.Accent
    "requirement" -> "需求" to Tone.Info
    "todo" -> "待办" to Tone.Success
    else -> "记录" to Tone.Neutral
}

@Composable
private fun InboxRow(item: LocalCaptureItem, onConvert: () -> Unit, onDelete: () -> Unit) {
    val c = LocalKumepoColors.current
    val icon = when (item.sourceType) {
        "voice" -> Icons.Outlined.Mic
        "image" -> Icons.Outlined.Image
        else -> Icons.AutoMirrored.Outlined.ShortText
    }
    val (kind, tone) = kindLabel(item.intentKind)
    val body = item.editedTranscript ?: item.machineTranscript ?: item.originalText
    val voiceSeconds = remember(item.audioFilePath) {
        item.audioFilePath?.let { java.io.File(it) }?.takeIf { it.exists() }?.let { ((it.length() - 44) / 32000).toInt() }
    }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = c.inkTertiary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            StatusBadge(kind, tone)
            if (item.sourceType == "voice") {
                Spacer(Modifier.width(6.dp))
                StatusBadge(
                    when (item.asrStatus) {
                        "transcribed" -> "已转写"
                        "failed" -> "转写失败"
                        "transcribing" -> "转写中"
                        else -> "录音已保存 · 未转写"
                    },
                    if (item.asrStatus == "failed") Tone.Danger else Tone.Neutral,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(Dates.relativeTime(item.createdAt), fontSize = 12.sp, color = c.inkTertiary, modifier = Modifier.padding(end = 8.dp))
        }
        if (item.sourceType == "voice" && voiceSeconds != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                "语音 ${voiceSeconds / 60}:${"%02d".format(voiceSeconds % 60)} · 原始音频保存在本机",
                fontSize = 13.sp,
                color = c.inkSecondary,
            )
        }
        if (body.isNotBlank() || item.attachmentPath != null) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Top) {
                if (body.isNotBlank()) {
                    Text(body, fontSize = 16.sp, lineHeight = 23.sp, color = c.inkPrimary, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                item.attachmentPath?.let { Box(Modifier.padding(end = 8.dp)) { Thumbnail(it, size = 56) } }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            TextButton(onClick = onConvert) { Text("转为待办", fontSize = 13.sp, color = c.accent, fontWeight = FontWeight.Medium) }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "删除", tint = c.inkTertiary, modifier = Modifier.size(18.dp)) }
        }
    }
}
