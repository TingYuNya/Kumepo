package app.kumepo.mobile.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.asr.AudioPlaybackController
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.ui.Dates
import app.kumepo.mobile.ui.theme.ButtonVariant
import app.kumepo.mobile.ui.theme.KumepoButton
import app.kumepo.mobile.ui.theme.KumepoFluidEase
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.LocalReduceMotion

data class DispatchProjectOption(
    val id: String,
    val name: String,
    val isRemote: Boolean = false,
)

/**
 * Draws a crisp shadow-free rounded border, either solid or dashed (`虚实` state cue).
 */
fun Modifier.statusCardBorder(
    color: Color,
    strokeWidth: Dp = 1.6.dp,
    cornerRadius: Dp = 20.dp,
    dashed: Boolean = false,
): Modifier = this.drawBehind {
    val sw = strokeWidth.toPx()
    val half = sw / 2f
    val cr = cornerRadius.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(half, half),
        size = Size(size.width - sw, size.height - sw),
        cornerRadius = CornerRadius(cr, cr),
        style = Stroke(
            width = sw,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f) else null,
        ),
    )
}

/**
 * Spacious, hint-free 3D Flippable Task Card (`待办 / 需求 / Bug / AI 建议`):
 *  - Zero 「翻面」 / 「正面」 badge clutter: tap anywhere on front to flip, tap header/card on back to flip back.
 *  - Bigger visual room: generous minHeight + up to 4 title lines & 3 description lines.
 *  - Editing plan notes switches the bottom-right primary button to 「保存思路」 (never triggers 「确认完成」 by mistake).
 *  - Unclipped 「派给 <AgentName>」 button: short tap dispatches to current project; long press pops up a Project sub-list!
 *  - Completed cards include a dedicated one-tap delete action right on the back face.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FlippableTaskCard(
    task: LocalTask,
    dispatchProjects: List<DispatchProjectOption>,
    defaultProjectId: String,
    agentDisplayName: String?,
    showDate: Boolean = false,
    onConfirmComplete: () -> Unit,
    onDeleteTask: () -> Unit = {},
    onAcceptSuggestion: () -> Unit = {},
    onDismissSuggestion: () -> Unit = {},
    onUpdateDescription: (String) -> Unit,
    onOpenEditor: () -> Unit,
    onDispatchToProject: (projectId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current

    var flipped by rememberSaveable(task.id) { mutableStateOf(false) }
    var editingPlan by remember(task.id) { mutableStateOf(false) }
    var draftPlan by remember(task.id, task.description) { mutableStateOf(task.description) }
    var showProjectMenu by remember { mutableStateOf(false) }

    val activeDispatchProjectId = remember(task.projectId, defaultProjectId, dispatchProjects) {
        task.projectId?.takeIf { id -> dispatchProjects.any { it.id == id } }
            ?: defaultProjectId.takeIf { id -> id.isNotBlank() && dispatchProjects.any { it.id == id } }
            ?: dispatchProjects.firstOrNull()?.id
            ?: defaultProjectId.takeIf { it.isNotBlank() }
    }

    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 380, easing = KumepoFluidEase),
        label = "todoCardFlip_${task.id}",
    )

    val showingBack = rotation > 90f
    val done = task.status == "done"
    val isAiSuggested = task.status == "ai_suggested"
    val isInProgress = task.status == "in_progress"
    val isBug = task.category == "bug"
    val isRequirement = task.category == "requirement"
    val overdue = Dates.isOverdue(task)
    val isUrgent = !done && !isAiSuggested && (overdue || isBug || task.priority == "high" || task.priority == "urgent")

    val cardAlpha by animateFloatAsState(
        targetValue = if (done && !flipped) 0.58f else 1f,
        animationSpec = tween(if (reduceMotion) 0 else 220, easing = KumepoFluidEase),
        label = "todoCardAlpha_${task.id}",
    )

    // Strictly Warm Apricot-Coral / Honey / Rose / Cocoa visual language
    val frontBg: Color
    val frontBorder: Color
    val frontDashed: Boolean
    val dotColor: Color
    when {
        done -> {
            frontBg = c.surfaceMuted
            frontBorder = c.hairline
            frontDashed = false
            dotColor = c.inkTertiary
        }
        isAiSuggested -> {
            frontBg = if (c.isDark) Color(0xFF382319) else Color(0xFFFFF2E4)
            frontBorder = if (c.isDark) Color(0xFFFF9470) else Color(0xFFE06E48)
            frontDashed = true
            dotColor = c.accent
        }
        isUrgent -> {
            frontBg = if (c.isDark) Color(0xFF3A1E1D) else Color(0xFFFFF1EE)
            frontBorder = if (c.isDark) Color(0xFFFF8370) else Color(0xFFE0644E)
            frontDashed = false
            dotColor = if (overdue || isBug) c.danger else Color(0xFFD94A38)
        }
        isRequirement -> {
            frontBg = if (c.isDark) Color(0xFF2D251D) else Color(0xFFFFFAF2)
            frontBorder = if (c.isDark) Color(0xFFD9A35C) else Color(0xFFE6C596)
            frontDashed = false
            dotColor = Color(0xFFC8802A)
        }
        isInProgress -> {
            frontBg = if (c.isDark) Color(0xFF33241C) else Color(0xFFFFF6EE)
            frontBorder = c.accent
            frontDashed = false
            dotColor = c.accent
        }
        else -> {
            frontBg = c.surface
            frontBorder = c.hairline
            frontDashed = false
            dotColor = if (task.priority == "medium") Color(0xFFE08844) else c.hairlineStrong
        }
    }

    val cardShape = RoundedCornerShape(20.dp)
    val dispatchLabel = "派给 ${agentDisplayName?.takeIf { it.isNotBlank() } ?: "Agent"}"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = cardAlpha
                rotationY = rotation
                cameraDistance = 14f * density
            },
    ) {
        if (!showingBack) {
            // ==================== FRONT FACE (Zero flip hint, roomier card!) ====================
            val date = Dates.parse(task.allDayDate)
            val hasMetaRow = isAiSuggested || isBug || isRequirement || overdue || isInProgress || done || (showDate && date != null)

            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 96.dp)
                    .clip(cardShape)
                    .background(frontBg)
                    .statusCardBorder(
                        color = frontBorder,
                        strokeWidth = if (done) 1.dp else if (isUrgent || isAiSuggested || isInProgress || isRequirement) 1.8.dp else 1.5.dp,
                        cornerRadius = 20.dp,
                        dashed = frontDashed,
                    )
                    .clickable(role = Role.Button) { flipped = true }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                if (hasMetaRow) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isAiSuggested) {
                            Icon(Icons.Outlined.AutoAwesome, null, tint = c.accent, modifier = Modifier.size(14.dp))
                            Text("AI 建议", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.accent)
                        }
                        if (isBug) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(c.dangerSoft)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Icon(Icons.Outlined.BugReport, null, tint = c.danger, modifier = Modifier.size(12.5.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Bug", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = c.danger)
                            }
                        } else if (isRequirement) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(c.honeySoft)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Icon(Icons.Outlined.TrackChanges, null, tint = c.honey, modifier = Modifier.size(12.5.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("需求", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = c.honey)
                            }
                        }
                        if (!isAiSuggested && !isBug && !isRequirement) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(dotColor),
                            )
                        }
                        if (overdue) {
                            Text("已逾期", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.danger)
                        } else if (isInProgress) {
                            Text("进行中", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.accent)
                        } else if (done) {
                            Text("已完成", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.inkTertiary)
                        }
                        if (showDate && date != null && !done) {
                            Spacer(Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.CalendarToday,
                                    null,
                                    tint = if (overdue) c.danger else c.inkTertiary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = Dates.relativeLabel(date),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (overdue) c.danger else c.inkSecondary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                    if (!hasMetaRow) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp, end = 10.dp)
                                .size(9.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(dotColor),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = task.title,
                            fontSize = 17.5.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (done) c.inkTertiary else c.inkPrimary,
                            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (task.description.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = task.description.replace('\n', ' '),
                                fontSize = 14.sp,
                                lineHeight = 20.5.sp,
                                color = if (done) c.inkTertiary else c.inkSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        } else {
            // ==================== BACK FACE (Zero 「正面」 pill; tap header to flip back) ====================
            val backBg = when {
                isAiSuggested -> if (c.isDark) Color(0xFF382319) else Color(0xFFFFF4EA)
                else -> if (c.isDark) Color(0xFF2B221D) else Color(0xFFFFF9F4)
            }
            val backBorder = if (isAiSuggested) frontBorder else if (c.isDark) Color(0xFF6B4232) else Color(0xFFEEC5B0)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { rotationY = 180f }
                    .clip(cardShape)
                    .background(backBg)
                    .statusCardBorder(
                        color = backBorder,
                        strokeWidth = 1.8.dp,
                        cornerRadius = 20.dp,
                        dashed = isAiSuggested,
                    )
                    .clickable(enabled = !editingPlan) { flipped = false }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                // Header: full title, tapping flips cleanly back to front without any badge clutter
                Text(
                    text = task.title,
                    fontSize = 15.5.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.inkPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) {
                            if (editingPlan) {
                                onUpdateDescription(draftPlan.trim())
                                editingPlan = false
                            }
                            flipped = false
                        },
                )

                Spacer(Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (isAiSuggested) "AI 建议依据与执行思路" else "执行思路",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.inkSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    if (!editingPlan) {
                        Text(
                            text = "编辑思路",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    draftPlan = task.description
                                    editingPlan = true
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                if (editingPlan) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 76.dp)
                            .clip(KumepoShapes.chip)
                            .background(c.surface)
                            .border(1.5.dp, c.accent, KumepoShapes.chip)
                            .padding(12.dp),
                    ) {
                        if (draftPlan.isEmpty()) {
                            Text("写下大概怎么执行，每行一步…", fontSize = 14.sp, color = c.inkTertiary)
                        }
                        BasicTextField(
                            value = draftPlan,
                            onValueChange = { draftPlan = it },
                            textStyle = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, color = c.inkPrimary),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    val steps = task.description
                        .lines()
                        .map { it.trim().replaceFirst(Regex("^([-*•]|\\d+[.、)）])\\s*"), "") }
                        .filter { it.isNotBlank() }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(KumepoShapes.chip)
                            .background(c.surface)
                            .border(1.dp, c.hairline, KumepoShapes.chip)
                            .clickable {
                                draftPlan = task.description
                                editingPlan = true
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                    ) {
                        if (steps.isEmpty()) {
                            Text(
                                text = "• 写下 1–2 步执行要点，点击此处即可补充",
                                fontSize = 13.5.sp,
                                lineHeight = 19.5.sp,
                                color = c.inkTertiary,
                            )
                        } else {
                            steps.take(5).forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                    color = c.inkPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                when {
                    editingPlan -> {
                        // Editing mode: bottom-right primary button is 「保存思路」 instead of 「确认完成」!
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            KumepoButton(
                                text = "取消",
                                variant = ButtonVariant.Secondary,
                                compact = true,
                                modifier = Modifier.weight(0.75f),
                                onClick = {
                                    draftPlan = task.description
                                    editingPlan = false
                                },
                            )
                            KumepoButton(
                                text = "保存思路",
                                icon = Icons.Filled.Check,
                                variant = ButtonVariant.Primary,
                                compact = true,
                                modifier = Modifier.weight(1.25f),
                                onClick = {
                                    onUpdateDescription(draftPlan.trim())
                                    editingPlan = false
                                },
                            )
                        }
                    }

                    isAiSuggested -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            KumepoButton(
                                text = "忽略",
                                icon = Icons.Outlined.Close,
                                variant = ButtonVariant.Secondary,
                                compact = true,
                                modifier = Modifier.weight(0.8f),
                                onClick = {
                                    flipped = false
                                    onDismissSuggestion()
                                },
                            )
                            KumepoButton(
                                text = "采纳为待办",
                                icon = Icons.Filled.Check,
                                variant = ButtonVariant.Primary,
                                compact = true,
                                modifier = Modifier.weight(1.2f),
                                onClick = {
                                    flipped = false
                                    onAcceptSuggestion()
                                },
                            )
                        }
                    }

                    else -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            // Edit details icon button
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(KumepoShapes.chip)
                                    .background(c.surface)
                                    .border(1.5.dp, c.hairline, KumepoShapes.chip)
                                    .clickable(role = Role.Button, onClick = onOpenEditor),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "编辑详情", tint = c.inkSecondary, modifier = Modifier.size(18.dp))
                            }

                            // Completed task quick delete button (manual delete right on card)
                            if (done) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(KumepoShapes.chip)
                                        .background(c.dangerSoft)
                                        .border(1.5.dp, c.danger.copy(alpha = 0.35f), KumepoShapes.chip)
                                        .clickable(role = Role.Button) {
                                            flipped = false
                                            onDeleteTask()
                                        },
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除已完成", tint = c.danger, modifier = Modifier.size(18.dp))
                                }
                            }

                            // Unclipped 「派给 <Agent>」 with short-tap dispatch & long-press project sub-list!
                            Box(modifier = Modifier.weight(1.08f)) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .clip(KumepoShapes.control)
                                        .background(c.accentSoft)
                                        .border(1.5.dp, c.accentSoftLip, KumepoShapes.control)
                                        .combinedClickable(
                                            role = Role.Button,
                                            onClick = { onDispatchToProject(activeDispatchProjectId) },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                if (dispatchProjects.isNotEmpty()) {
                                                    showProjectMenu = true
                                                } else {
                                                    onDispatchToProject(activeDispatchProjectId)
                                                }
                                            },
                                        )
                                        .padding(horizontal = 8.dp),
                                ) {
                                    Icon(Icons.Outlined.SmartToy, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = dispatchLabel,
                                        color = c.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                DropdownMenu(
                                    expanded = showProjectMenu,
                                    onDismissRequest = { showProjectMenu = false },
                                    containerColor = c.surface,
                                ) {
                                    Text(
                                        text = "选择派发项目（$dispatchLabel）",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.inkTertiary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    )
                                    dispatchProjects.forEach { proj ->
                                        val isCur = proj.id == activeDispatchProjectId
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Outlined.Folder,
                                                    contentDescription = null,
                                                    tint = if (isCur) c.accent else c.inkSecondary,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            },
                                            text = {
                                                Text(
                                                    text = if (proj.isRemote) "${proj.name} · 云端" else proj.name,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCur) c.accent else c.inkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            trailingIcon = if (isCur) {
                                                { Icon(Icons.Filled.Check, null, tint = c.accent, modifier = Modifier.size(16.dp)) }
                                            } else {
                                                null
                                            },
                                            onClick = {
                                                showProjectMenu = false
                                                onDispatchToProject(proj.id)
                                            },
                                        )
                                    }
                                }
                            }

                            // Primary complete / restore button (compact typography so both buttons sit cleanly side-by-side)
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(0.92f)
                                    .height(40.dp)
                                    .clip(KumepoShapes.control)
                                    .background(c.accent)
                                    .clickable(role = Role.Button) {
                                        flipped = false
                                        onConfirmComplete()
                                    }
                                    .padding(horizontal = 8.dp),
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (done) "恢复待办" else "确认完成",
                                    color = c.onAccent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Honey-Yellow Dashed Flippable Inspiration Card (`灵感卡片`), pinned above all Todo cards:
 *  - Swipe RIGHT (`→`) -> Todo; Swipe LEFT (`←`) -> Strike off (with Undo).
 *  - Voice inspirations show live transcription status, one-tap audio playback, and retry transcription.
 *  - Zero 「正面」 flip hint clutter on back; unclipped 「派给 <Agent>」 + long-press project sub-list!
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FlippableInspirationCard(
    item: LocalCaptureItem,
    dispatchProjects: List<DispatchProjectOption> = emptyList(),
    defaultProjectId: String = "",
    agentDisplayName: String? = null,
    onConvertToTodo: () -> Unit,
    onDispatchIdea: (projectId: String?) -> Unit,
    onRetranscribe: (() -> Unit)? = null,
    onDelete: () -> Unit,
    onMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val playingPath by AudioPlaybackController.playingPath.collectAsState()

    var flipped by rememberSaveable(item.id) { mutableStateOf(false) }
    var showProjectMenu by remember { mutableStateOf(false) }

    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 380, easing = KumepoFluidEase),
        label = "inspCardFlip_${item.id}",
    )
    val showingBack = rotation > 90f

    val honeyBg = if (c.isDark) Color(0xFF332B16) else Color(0xFFFFF9E4)
    val honeyBorder = if (c.isDark) Color(0xFFC29238) else Color(0xFFD9A33A)
    val honeyInk = if (c.isDark) Color(0xFFFFDE85) else Color(0xFF8C5D00)
    val honeyChipBg = if (c.isDark) Color(0xFF473A1C) else Color(0xFFFFF0C2)

    val isTranscribing = item.asrStatus == "transcribing"
    val asrFailedReason = item.asrStatus?.takeIf { it.startsWith("failed") }?.removePrefix("failed")?.removePrefix(":")?.trim()
    val hasAudio = !item.audioFilePath.isNullOrBlank()
    val isPlayingThis = hasAudio && playingPath == item.audioFilePath

    val text = (item.editedTranscript ?: item.machineTranscript ?: item.originalText).trim()
    val displayTitle = text.ifBlank {
        when {
            isTranscribing -> "正在自动转写语音内容…"
            item.sourceType == "voice" -> "语音灵感（点击播放或转写）"
            item.sourceType == "image" -> "截图灵感记录"
            else -> "未命名灵感"
        }
    }
    val sourceLabel = when (item.sourceType) {
        "voice" -> "语音灵感"
        "image" -> "截图灵感"
        else -> "灵感"
    }
    val sourceIcon = when (item.sourceType) {
        "voice" -> Icons.Outlined.Mic
        "image" -> Icons.Outlined.Image
        else -> Icons.Outlined.Lightbulb
    }
    val cardShape = RoundedCornerShape(20.dp)
    val dispatchLabel = "派给 ${agentDisplayName?.takeIf { it.isNotBlank() } ?: "Agent"}"

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            when (target) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onConvertToTodo()
                    true
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete()
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.30f },
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = !flipped,
        enableDismissFromEndToStart = !flipped,
        modifier = modifier.fillMaxWidth(),
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val isPromote = dir == SwipeToDismissBoxValue.StartToEnd
            val isStrike = dir == SwipeToDismissBoxValue.EndToStart
            val bg = when {
                isPromote -> if (c.isDark) Color(0xFFB55132) else Color(0xFFE46442)
                isStrike -> c.danger
                else -> Color.Transparent
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isPromote) Arrangement.Start else Arrangement.End,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cardShape)
                    .background(bg)
                    .padding(horizontal = 20.dp),
            ) {
                if (isPromote) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("设为待办", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                } else if (isStrike) {
                    Text("划掉灵感", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 14f * density
                },
        ) {
            if (!showingBack) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 92.dp)
                        .clip(cardShape)
                        .background(honeyBg)
                        .statusCardBorder(color = honeyBorder, strokeWidth = 1.6.dp, cornerRadius = 20.dp, dashed = true)
                        .clickable(role = Role.Button) { flipped = true }
                        .padding(horizontal = 17.dp, vertical = 14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isTranscribing) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = honeyInk, modifier = Modifier.size(13.dp))
                        } else {
                            Icon(sourceIcon, null, tint = honeyInk, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            text = if (isTranscribing) "语音转写中…" else sourceLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = honeyInk,
                        )

                        if (hasAudio) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(honeyChipBg)
                                    .clickable(role = Role.Button) {
                                        AudioPlaybackController.toggle(item.audioFilePath!!, onMessage)
                                    }
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    if (isPlayingThis) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                    contentDescription = if (isPlayingThis) "停止播放" else "播放录音",
                                    tint = honeyInk,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(if (isPlayingThis) "停止" else "回听", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = honeyInk)
                            }
                        }

                        if (hasAudio && !isTranscribing && onRetranscribe != null && (text.isBlank() || asrFailedReason != null)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(honeyChipBg)
                                    .clickable(role = Role.Button, onClick = onRetranscribe)
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "重新转写", tint = honeyInk, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("转写", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = honeyInk)
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        // Fast one-tap strike-off (`划掉`)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (c.isDark) Color(0xFF47371B) else Color(0xFFFCEBC0))
                                .clickable(role = Role.Button) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDelete()
                                },
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "划掉灵感", tint = honeyInk, modifier = Modifier.size(15.dp))
                        }

                        // Fast one-tap promote to solid Todo (`设为待办`)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .height(28.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (c.isDark) c.accent else Color(0xFFE46442))
                                .clickable(role = Role.Button) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onConvertToTodo()
                                }
                                .padding(horizontal = 10.dp),
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(13.5.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("待办", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = c.onAccent)
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    Text(
                        text = displayTitle,
                        fontSize = 16.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.inkPrimary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!asrFailedReason.isNullOrBlank()) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = "转写提示：$asrFailedReason",
                            fontSize = 12.sp,
                            color = c.danger,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { rotationY = 180f }
                        .clip(cardShape)
                        .background(honeyBg)
                        .statusCardBorder(color = honeyBorder, strokeWidth = 1.8.dp, cornerRadius = 20.dp, dashed = true)
                        .clickable { flipped = false }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(sourceIcon, null, tint = honeyInk, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            sourceLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = honeyInk,
                            modifier = Modifier.weight(1f),
                        )
                        if (hasAudio && onRetranscribe != null && !isTranscribing) {
                            Text(
                                text = "重新转写",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = honeyInk,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(honeyChipBg)
                                    .clickable(role = Role.Button, onClick = onRetranscribe)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = displayTitle,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = c.inkPrimary,
                    )

                    Spacer(Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(KumepoShapes.chip)
                                .background(c.surface)
                                .border(1.5.dp, honeyBorder.copy(alpha = 0.6f), KumepoShapes.chip)
                                .clickable(role = Role.Button) {
                                    flipped = false
                                    onDelete()
                                },
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "划掉灵感", tint = c.danger, modifier = Modifier.size(18.dp))
                        }

                        Box(modifier = Modifier.weight(1.08f)) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .clip(KumepoShapes.control)
                                    .background(c.accentSoft)
                                    .border(1.5.dp, c.accentSoftLip, KumepoShapes.control)
                                    .combinedClickable(
                                        role = Role.Button,
                                        onClick = {
                                            flipped = false
                                            onDispatchIdea(defaultProjectId.takeIf { it.isNotBlank() })
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (dispatchProjects.isNotEmpty()) {
                                                showProjectMenu = true
                                            } else {
                                                flipped = false
                                                onDispatchIdea(defaultProjectId.takeIf { it.isNotBlank() })
                                            }
                                        },
                                    )
                                    .padding(horizontal = 8.dp),
                            ) {
                                Icon(Icons.Outlined.SmartToy, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = dispatchLabel,
                                    color = c.accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            DropdownMenu(
                                expanded = showProjectMenu,
                                onDismissRequest = { showProjectMenu = false },
                                containerColor = c.surface,
                            ) {
                                dispatchProjects.forEach { proj ->
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Outlined.Folder, null, tint = c.inkSecondary, modifier = Modifier.size(17.dp)) },
                                        text = { Text(proj.name, fontSize = 13.5.sp, color = c.inkPrimary) },
                                        onClick = {
                                            showProjectMenu = false
                                            flipped = false
                                            onDispatchIdea(proj.id)
                                        },
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(0.92f)
                                .height(40.dp)
                                .clip(KumepoShapes.control)
                                .background(c.accent)
                                .clickable(role = Role.Button) {
                                    flipped = false
                                    onConvertToTodo()
                                }
                                .padding(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "设为待办",
                                color = c.onAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
