package app.kumepo.mobile.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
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
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.data.RelayClient
import app.kumepo.mobile.ui.Dates
import app.kumepo.mobile.ui.theme.ButtonVariant
import app.kumepo.mobile.ui.theme.KumepoButton
import app.kumepo.mobile.ui.theme.KumepoChip
import app.kumepo.mobile.ui.theme.KumepoFluidEase
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.LocalReduceMotion

/**
 * Draws a crisp shadow-free rounded border, either solid or dashed (`虚实` state cue).
 */
fun Modifier.statusCardBorder(
    color: Color,
    strokeWidth: Dp = 1.6.dp,
    cornerRadius: Dp = 18.dp,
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
 * Tactile 3D Flippable Todo Card communicating state directly via Color + Solid/Dashed/Translucent (`颜色 + 虚实`):
 *  - Normal open task: crisp solid ivory card + solid warm hairline border.
 *  - High priority / overdue: solid rose-coral wash + coral-rose border.
 *  - In progress: warm peach wash + solid coral accent border.
 *  - AI-suggested (`status == "ai_suggested"`): warm apricot glow + DASHED coral border (promotes to solid on accept).
 *  - Done (`status == "done"`): translucent faded mist (`0.54f` alpha) + subtle thin border.
 *  - Zero drop shadows, zero dark bottom lips.
 */
@Composable
fun FlippableTaskCard(
    task: LocalTask,
    projects: List<RelayClient.Project>,
    defaultProjectId: String,
    isConnected: Boolean,
    showDate: Boolean = false,
    onConfirmComplete: () -> Unit,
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

    var flipped by rememberSaveable(task.id) { mutableStateOf(false) }
    var editingPlan by remember(task.id) { mutableStateOf(false) }
    var draftPlan by remember(task.id, task.description) { mutableStateOf(task.description) }
    var chosenProjectId by rememberSaveable(task.id, defaultProjectId) {
        mutableStateOf(
            (task.projectId?.takeIf { id -> projects.any { it.id == id } })
                ?: defaultProjectId.takeIf { id -> id.isNotBlank() && projects.any { it.id == id } }
                ?: projects.firstOrNull()?.id
                ?: defaultProjectId,
        )
    }

    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 400, easing = KumepoFluidEase),
        label = "todoCardFlip_${task.id}",
    )

    val showingBack = rotation > 90f
    val done = task.status == "done"
    val isAiSuggested = task.status == "ai_suggested"
    val isInProgress = task.status == "in_progress"
    val overdue = Dates.isOverdue(task)
    val isUrgent = !done && !isAiSuggested && (overdue || task.priority == "high" || task.priority == "urgent")

    val cardAlpha by animateFloatAsState(
        targetValue = if (done && !flipped) 0.56f else 1f,
        animationSpec = tween(if (reduceMotion) 0 else 220, easing = KumepoFluidEase),
        label = "todoCardAlpha_${task.id}",
    )

    // Color + Solid/Dashed visual language (strictly Warm Apricot-Coral / Honey / Rose / Cocoa)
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
            dotColor = if (overdue) c.danger else Color(0xFFD94A38)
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

    val cardShape = KumepoShapes.card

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
            // ==================== FRONT FACE ====================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(frontBg)
                    .statusCardBorder(
                        color = frontBorder,
                        strokeWidth = if (done) 1.dp else if (isUrgent || isAiSuggested || isInProgress) 1.8.dp else 1.5.dp,
                        cornerRadius = 18.dp,
                        dashed = frontDashed,
                    )
                    .clickable(role = Role.Button) { flipped = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isAiSuggested) {
                        Icon(Icons.Outlined.AutoAwesome, null, tint = c.accent, modifier = Modifier.size(14.dp))
                        Text("AI 巡检建议", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.accent)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(dotColor),
                        )
                        if (overdue) {
                            Text("已逾期", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.danger)
                        } else if (isInProgress) {
                            Text("进行中", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.accent)
                        } else if (done) {
                            Text("已完成", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.inkTertiary)
                        }
                        val date = Dates.parse(task.allDayDate)
                        if (showDate && date != null && !done) {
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

                    Spacer(Modifier.weight(1f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isAiSuggested) c.accentSoft else c.surfaceMuted.copy(alpha = 0.8f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Autorenew,
                            null,
                            tint = if (isAiSuggested) c.accent else c.inkTertiary,
                            modifier = Modifier.size(12.5.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            "翻面",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isAiSuggested) c.accent else c.inkTertiary,
                        )
                    }
                }

                Spacer(Modifier.height(9.dp))

                Text(
                    text = task.title,
                    fontSize = 17.sp,
                    lineHeight = 23.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (done) c.inkTertiary else c.inkPrimary,
                    textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (task.description.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = task.description.replace('\n', ' '),
                        fontSize = 13.5.sp,
                        lineHeight = 19.5.sp,
                        color = if (done) c.inkTertiary else c.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            // ==================== BACK FACE ====================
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
                        cornerRadius = 18.dp,
                        dashed = isAiSuggested,
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) {
                            editingPlan = false
                            flipped = false
                        },
                ) {
                    Text(
                        text = task.title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.accentSoft)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Outlined.Autorenew, null, tint = c.accent, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("正面", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = c.accent)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (isAiSuggested) "AI 建议依据与执行思路" else "执行思路",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.inkSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (editingPlan) "保存思路" else "编辑思路",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (editingPlan) {
                                    onUpdateDescription(draftPlan.trim())
                                    editingPlan = false
                                } else {
                                    draftPlan = task.description
                                    editingPlan = true
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))

                if (editingPlan) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clip(KumepoShapes.chip)
                            .background(c.surface)
                            .border(1.5.dp, c.accent, KumepoShapes.chip)
                            .padding(10.dp),
                    ) {
                        if (draftPlan.isEmpty()) {
                            Text("写下大概怎么执行，每行一步…", fontSize = 13.5.sp, color = c.inkTertiary)
                        }
                        BasicTextField(
                            value = draftPlan,
                            onValueChange = { draftPlan = it },
                            textStyle = TextStyle(fontSize = 13.5.sp, lineHeight = 20.sp, color = c.inkPrimary),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    val steps = task.description
                        .lines()
                        .map { it.trim().trimStart('-', '*', '•', ' ') }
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
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        if (steps.isEmpty()) {
                            Text(
                                text = "• 写下 1–2 步执行要点，点击此处即可补充",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = c.inkTertiary,
                            )
                        } else {
                            steps.take(4).forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.5.sp,
                                    color = c.inkPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (isConnected && projects.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Folder, null, tint = c.inkTertiary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("派给 Agent 执行项目", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = c.inkSecondary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        projects.forEach { p ->
                            KumepoChip(
                                label = p.name,
                                selected = chosenProjectId == p.id,
                                onClick = { chosenProjectId = p.id },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (isAiSuggested) {
                    // AI suggestion actions: Dismiss or Adopt (turns dashed -> solid Todo!)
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
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(KumepoShapes.chip)
                                .background(c.surface)
                                .border(1.5.dp, c.hairline, KumepoShapes.chip)
                                .clickable(role = Role.Button, onClick = onOpenEditor),
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "编辑详情", tint = c.inkSecondary, modifier = Modifier.size(18.dp))
                        }
                        KumepoButton(
                            text = "派给 Agent",
                            icon = Icons.Outlined.SmartToy,
                            variant = ButtonVariant.Tonal,
                            compact = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val target = chosenProjectId.takeIf { it.isNotBlank() }
                                onDispatchToProject(target)
                            },
                        )
                        KumepoButton(
                            text = if (done) "恢复待办" else "确认完成",
                            icon = Icons.Filled.Check,
                            variant = ButtonVariant.Primary,
                            compact = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                flipped = false
                                onConfirmComplete()
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Honey-Yellow Dashed Flippable Inspiration Card (`灵感卡片`), pinned above all Todo cards:
 *  - Distinct honey-butter cream wash + dashed caramel border (`颜色 + 虚实`).
 *  - Ultra-fast triage right on the front:
 *      1. Swipe RIGHT (`→`) to convert directly into a solid Todo; Swipe LEFT (`←`) to strike off / delete (with Undo).
 *      2. Compact one-tap `✕` (划掉) and `✓ 待办` (设为待办) pills on the top-right.
 *      3. Tap card body to 3D-flip for full text or 「派给 Agent」.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlippableInspirationCard(
    item: LocalCaptureItem,
    onConvertToTodo: () -> Unit,
    onDispatchIdea: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current

    var flipped by rememberSaveable(item.id) { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 400, easing = KumepoFluidEase),
        label = "inspCardFlip_${item.id}",
    )
    val showingBack = rotation > 90f

    val honeyBg = if (c.isDark) Color(0xFF332B16) else Color(0xFFFFF9E4)
    val honeyBorder = if (c.isDark) Color(0xFFC29238) else Color(0xFFD9A33A)
    val honeyInk = if (c.isDark) Color(0xFFFFDE85) else Color(0xFF8C5D00)
    val honeyChipBg = if (c.isDark) Color(0xFF473A1C) else Color(0xFFFFF0C2)

    val text = (item.editedTranscript ?: item.machineTranscript ?: item.originalText).trim()
    val displayTitle = text.ifBlank {
        when (item.sourceType) {
            "voice" -> "语音灵感记录"
            "image" -> "截图灵感记录"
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
    val cardShape = KumepoShapes.card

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
                        .clip(cardShape)
                        .background(honeyBg)
                        .statusCardBorder(color = honeyBorder, strokeWidth = 1.6.dp, cornerRadius = 18.dp, dashed = true)
                        .clickable(role = Role.Button) { flipped = true }
                        .padding(horizontal = 15.dp, vertical = 12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(sourceIcon, null, tint = honeyInk, modifier = Modifier.size(14.dp))
                        Text(sourceLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = honeyInk)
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
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = displayTitle,
                        fontSize = 15.sp,
                        lineHeight = 21.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { rotationY = 180f }
                        .clip(cardShape)
                        .background(honeyBg)
                        .statusCardBorder(color = honeyBorder, strokeWidth = 1.8.dp, cornerRadius = 18.dp, dashed = true)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { flipped = false },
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(honeyChipBg)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.Outlined.Autorenew, null, tint = honeyInk, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("正面", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = honeyInk)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = displayTitle,
                        fontSize = 14.5.sp,
                        lineHeight = 21.sp,
                        color = c.inkPrimary,
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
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
                        KumepoButton(
                            text = "派给 Agent",
                            icon = Icons.Outlined.SmartToy,
                            variant = ButtonVariant.Tonal,
                            compact = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                flipped = false
                                onDispatchIdea()
                            },
                        )
                        KumepoButton(
                            text = "设为待办",
                            icon = Icons.Filled.Check,
                            variant = ButtonVariant.Primary,
                            compact = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                flipped = false
                                onConvertToTodo()
                            },
                        )
                    }
                }
            }
        }
    }
}
