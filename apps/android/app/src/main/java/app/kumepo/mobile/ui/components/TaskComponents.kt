package app.kumepo.mobile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.SmartToy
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.ui.Dates
import app.kumepo.mobile.ui.mascot.PepoMascot
import app.kumepo.mobile.ui.mascot.PepoState
import app.kumepo.mobile.ui.theme.ButtonVariant
import app.kumepo.mobile.ui.theme.KumepoButton
import app.kumepo.mobile.ui.theme.KumepoChip
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.SegmentedControl
import app.kumepo.mobile.ui.theme.StatusBadge
import app.kumepo.mobile.ui.theme.Tone
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun priorityColor(priority: String): Color {
    val c = LocalKumepoColors.current
    return when (priority) {
        "urgent", "high" -> c.danger
        "medium" -> c.warning
        "low" -> c.info
        else -> c.hairlineStrong
    }
}

fun priorityLabel(priority: String): String? = when (priority) {
    "urgent", "high" -> "高"
    "medium" -> "中"
    "low" -> "低"
    else -> null
}

@Composable
fun TaskCheckbox(done: Boolean, priority: String, onToggle: () -> Unit) {
    val c = LocalKumepoColors.current
    val ring = priorityColor(priority)
    val fill by animateColorAsState(if (done) c.accent else Color.Transparent, label = "chk")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .semantics {
                contentDescription = "完成"
                stateDescription = if (done) "已完成" else "未完成"
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (!done && priority != "none") ring.copy(alpha = 0.08f) else fill)
                .border(if (done) 0.dp else 1.8.dp, if (done) Color.Transparent else ring, CircleShape),
        ) {
            if (done) Icon(Icons.Filled.Check, null, tint = c.onAccent, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun TaskRow(
    task: LocalTask,
    compact: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    showDate: Boolean = true,
) {
    val c = LocalKumepoColors.current
    val done = task.status == "done"
    val date = Dates.parse(task.allDayDate)
    val overdue = Dates.isOverdue(task)
    Row(
        verticalAlignment = if (compact) Alignment.CenterVertically else Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 4.dp, end = 14.dp, top = if (compact) 0.dp else 2.dp, bottom = if (compact) 0.dp else 8.dp),
    ) {
        TaskCheckbox(done = done, priority = task.priority, onToggle = onToggle)
        Column(
            Modifier
                .weight(1f)
                .padding(top = if (compact) 0.dp else 11.dp, bottom = if (compact) 0.dp else 4.dp),
        ) {
            Text(
                text = task.title,
                fontSize = 17.sp,
                lineHeight = 24.sp,
                color = if (done) c.inkTertiary else c.inkPrimary,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                maxLines = if (compact) 1 else 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact && task.description.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = task.description,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    color = c.inkTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val showMeta = !compact && ((showDate && date != null) || priorityLabel(task.priority) != null || task.status == "in_progress")
            if (showMeta && !done) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (showDate && date != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.CalendarToday, null,
                                tint = if (overdue) c.danger else c.inkTertiary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (overdue) "${Dates.relativeLabel(date)} · 已逾期" else Dates.relativeLabel(date),
                                fontSize = 13.5.sp,
                                color = if (overdue) c.danger else c.inkTertiary,
                            )
                        }
                    }
                    priorityLabel(task.priority)?.let { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Flag, null, tint = priorityColor(task.priority), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${p}优先级", fontSize = 13.5.sp, color = c.inkTertiary)
                        }
                    }
                    if (task.status == "in_progress") StatusBadge("进行中", Tone.Info)
                }
            }
        }
    }
}

/** Inline quick-add row (Enter to create). */
@Composable
fun QuickAddRow(placeholder: String, onAdd: (String) -> Unit) {
    val c = LocalKumepoColors.current
    var text by remember { mutableStateOf("") }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .padding(start = 16.dp, end = 10.dp),
    ) {
        Icon(Icons.Outlined.Add, null, tint = c.accent, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f).padding(vertical = 14.dp)) {
            if (text.isEmpty()) Text(placeholder, fontSize = 16.5.sp, color = c.inkTertiary)
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 16.5.sp, color = c.inkPrimary),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (text.isNotBlank()) { onAdd(text); text = "" }
                }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (text.isNotBlank()) {
            KumepoButton("添加", onClick = { onAdd(text); text = "" }, compact = true)
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    state: PepoState = PepoState.IDLE,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = LocalKumepoColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 36.dp),
    ) {
        PepoMascot(state = state, size = 54.dp)
        Spacer(Modifier.height(14.dp))
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
        Spacer(Modifier.height(6.dp))
        Text(message, fontSize = 14.5.sp, lineHeight = 21.sp, color = c.inkSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            KumepoButton(actionLabel, onClick = onAction, variant = ButtonVariant.Secondary, compact = true)
        }
    }
}

/** Date quick-pick chips + full date picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateChips(selected: LocalDate?, onSelect: (LocalDate?) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    val today = Dates.today()
    val presets = listOf(
        "今天" to today,
        "明天" to today.plusDays(1),
        "下周一" to Dates.nextMonday(),
    )
    val isCustom = selected != null && presets.none { it.second == selected }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
        presets.forEach { (label, d) ->
            KumepoChip(label, selected == d, onClick = { onSelect(d) })
        }
        KumepoChip("无日期", selected == null, onClick = { onSelect(null) })
        KumepoChip(
            if (isCustom) Dates.relativeLabel(selected!!) else "选择日期…",
            isCustom,
            onClick = { showPicker = true },
            icon = Icons.Outlined.CalendarToday,
        )
    }
    if (showPicker) {
        val initial = (selected ?: today).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        onSelect(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showPicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("取消") } },
        ) {
            DatePicker(state = state)
        }
    }
}

/** Editable copy of a task shared by the bottom sheet (phones) and inline pane (expanded widths). */
class TaskEditState(val original: LocalTask) {
    var title by mutableStateOf(original.title)
    var notes by mutableStateOf(original.description)
    var date by mutableStateOf(Dates.parse(original.allDayDate))
    var category by mutableStateOf(original.category)
    var priority by mutableStateOf(if (original.priority == "urgent") "high" else original.priority)
    var status by mutableStateOf(original.status)

    fun edited(): LocalTask? {
        val t = original.copy(
            title = title.trim().ifBlank { original.title },
            description = notes.trim(),
            allDayDate = date?.toString(),
            category = category,
            priority = priority,
            status = status,
        )
        return if (t == original) null else t
    }
}

@Composable
fun TaskEditorBody(
    st: TaskEditState,
    canDispatch: Boolean,
    primaryLabel: String,
    onPrimary: () -> Unit,
    onDelete: () -> Unit,
    onDispatch: () -> Unit,
) {
    val c = LocalKumepoColors.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            TaskCheckbox(done = st.status == "done", priority = st.priority) {
                st.status = if (st.status == "done") "open" else "done"
            }
            Box(Modifier.weight(1f).padding(top = 10.dp)) {
                BasicTextField(
                    value = st.title,
                    onValueChange = { st.title = it },
                    textStyle = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(start = 12.dp, top = 8.dp)) {
            Icon(Icons.AutoMirrored.Outlined.Notes, null, tint = c.inkTertiary, modifier = Modifier.padding(top = 2.dp).size(20.dp))
            Spacer(Modifier.width(14.dp))
            Box(Modifier.weight(1f)) {
                if (st.notes.isEmpty()) Text("添加备注", fontSize = 15.5.sp, color = c.inkTertiary)
                BasicTextField(
                    value = st.notes,
                    onValueChange = { st.notes = it },
                    textStyle = TextStyle(fontSize = 15.5.sp, lineHeight = 22.sp, color = c.inkSecondary),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        FieldLabel("日期")
        DateChips(selected = st.date, onSelect = { st.date = it })

        Spacer(Modifier.height(16.dp))
        FieldLabel("类型")
        SegmentedControl(
            options = listOf("todo" to "待办", "requirement" to "需求", "bug" to "Bug"),
            selected = st.category,
            onSelect = { st.category = it },
        )

        Spacer(Modifier.height(16.dp))
        FieldLabel("优先级")
        SegmentedControl(
            options = listOf("none" to "无", "low" to "低", "medium" to "中", "high" to "高"),
            selected = st.priority,
            onSelect = { st.priority = it },
        )

        Spacer(Modifier.height(16.dp))
        FieldLabel("状态")
        SegmentedControl(
            options = listOf("open" to "待办", "in_progress" to "进行中", "done" to "已完成"),
            selected = st.status,
            onSelect = { st.status = it },
        )

        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KumepoButton(
                text = "",
                icon = Icons.Outlined.DeleteOutline,
                variant = ButtonVariant.Danger,
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = "删除任务" },
            )
            KumepoButton(
                text = "派发给 Agent",
                icon = Icons.Outlined.SmartToy,
                variant = ButtonVariant.Secondary,
                enabled = canDispatch,
                onClick = onDispatch,
            )
            Spacer(Modifier.weight(1f))
            KumepoButton(primaryLabel, onClick = onPrimary)
        }
        if (!canDispatch) {
            Spacer(Modifier.height(8.dp))
            Text(
                "连接自托管实例并配对电脑 Runner 后，可把任务交给 Agent 执行。",
                fontSize = 12.sp,
                color = c.inkTertiary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "创建于 ${Dates.relativeTime(st.original.updatedAt)} · 版本 ${st.original.version}",
            fontSize = 12.sp,
            color = c.inkTertiary,
        )
    }
}

/**
 * Task editor bottom sheet. Material3 ModalBottomSheet participates in predictive back natively.
 * Edits are saved when the sheet is dismissed (swipe / back / scrim), so nothing is lost.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    task: LocalTask,
    canDispatch: Boolean,
    onDismiss: (LocalTask?) -> Unit,
    onDelete: (LocalTask) -> Unit,
    onDispatch: (LocalTask) -> Unit,
) {
    val c = LocalKumepoColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val st = remember(task.id) { TaskEditState(task) }

    ModalBottomSheet(
        onDismissRequest = { onDismiss(st.edited()) },
        sheetState = sheetState,
        containerColor = c.surface,
        shape = KumepoShapes.sheet,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(c.hairlineStrong),
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            TaskEditorBody(
                st = st,
                canDispatch = canDispatch,
                primaryLabel = "保存",
                onPrimary = { onDismiss(st.edited()) },
                onDelete = { onDelete(task) },
                onDispatch = { onDispatch(st.edited() ?: task) },
            )
        }
    }
}

/** Inline detail pane for expanded widths (foldables unfolded, tablets). */
@Composable
fun TaskDetailPane(
    task: LocalTask?,
    canDispatch: Boolean,
    onSave: (LocalTask) -> Unit,
    onDelete: (LocalTask) -> Unit,
    onDispatch: (LocalTask) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = KumepoShapes.card,
        color = c.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, c.hairline),
    ) {
        if (task == null) {
            EmptyState(title = "选择一个任务", message = "在左侧点选任务即可在此查看和编辑详情。")
        } else {
            val st = remember(task.id, task.version) { TaskEditState(task) }
            Column(Modifier.padding(20.dp)) {
                TaskEditorBody(
                    st = st,
                    canDispatch = canDispatch,
                    primaryLabel = "保存",
                    onPrimary = { st.edited()?.let(onSave) },
                    onDelete = { onDelete(task) },
                    onDispatch = { onDispatch(st.edited() ?: task) },
                )
            }
        }
    }
}

@Composable
fun FieldLabel(text: String) {
    Text(
        text,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
        color = LocalKumepoColors.current.inkTertiary,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}
