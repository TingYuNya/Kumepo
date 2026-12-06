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
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import app.kumepo.mobile.ui.theme.StatusBadge
import app.kumepo.mobile.ui.theme.Tone

/**
 * Tactile 3D Flippable Todo Card:
 *  - Front face: brief details (title, priority/date badges, short summary) — tap card to flip.
 *  - Back face: execution plan (editable inline), Project picker to dispatch to Agent,
 *    and primary 「确认完成」 button.
 */
@Composable
fun FlippableTaskCard(
    task: LocalTask,
    projects: List<RelayClient.Project>,
    defaultProjectId: String,
    isConnected: Boolean,
    showDate: Boolean = true,
    onConfirmComplete: () -> Unit,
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
            defaultProjectId.takeIf { id -> id.isNotBlank() && projects.any { it.id == id } }
                ?: projects.firstOrNull()?.id
                ?: defaultProjectId,
        )
    }

    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 420, easing = KumepoFluidEase),
        label = "todoCardFlip_${task.id}",
    )

    val showingBack = rotation > 90f
    val accentBarColor = priorityColor(task.priority)
    val done = task.status == "done"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            },
    ) {
        if (!showingBack) {
            // ==================== FRONT FACE ====================
            val cardShape = KumepoShapes.card
            Box(modifier = Modifier.fillMaxWidth()) {
                // 3D bottom lip
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(top = 3.dp)
                        .clip(cardShape)
                        .background(c.cardLip),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 3.dp)
                        .clip(cardShape)
                        .background(c.surface)
                        .border(1.8.dp, c.hairline, cardShape)
                        .clickable(role = Role.Button) { flipped = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    // Top meta row: priority + date + flip hint
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 10.dp, height = 10.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (done) c.accent else accentBarColor),
                        )
                        val pLabel = priorityLabel(task.priority)
                        if (pLabel != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Flag, null, tint = accentBarColor, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${pLabel}优先级", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = accentBarColor)
                            }
                        }
                        val date = Dates.parse(task.allDayDate)
                        val overdue = Dates.isOverdue(task)
                        if (showDate && date != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.CalendarToday,
                                    null,
                                    tint = if (overdue) c.danger else c.inkTertiary,
                                    modifier = Modifier.size(12.5.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (overdue) "${Dates.relativeLabel(date)} · 已逾期" else Dates.relativeLabel(date),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (overdue) c.danger else c.inkSecondary,
                                )
                            }
                        }
                        if (task.status == "in_progress") {
                            StatusBadge("进行中", Tone.Info)
                        }
                        Spacer(Modifier.weight(1f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.surfaceMuted)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Icon(Icons.Outlined.Autorenew, null, tint = c.inkTertiary, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("翻面", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = c.inkTertiary)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Title
                    Text(
                        text = task.title,
                        fontSize = 17.5.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (done) c.inkTertiary else c.inkPrimary,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(Modifier.height(6.dp))

                    // Brief summary on the front
                    if (task.description.isNotBlank()) {
                        Text(
                            text = task.description.replace('\n', ' '),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = c.inkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = "轻触卡片翻面，查看执行思路、确认完成或派给 Agent",
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = c.inkTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            // ==================== BACK FACE (mirrored 180° back to readable) ====================
            val backShape = KumepoShapes.card
            val backBg = if (c.isDark) Color(0xFF2B221D) else Color(0xFFFFF8F2)
            val backBorder = if (c.isDark) Color(0xFF6B4232) else Color(0xFFF0C6B2)
            val backLip = if (c.isDark) Color(0xFF1A120E) else Color(0xFFE7B69E)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { rotationY = 180f },
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(top = 3.dp)
                        .clip(backShape)
                        .background(backLip),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 3.dp)
                        .clip(backShape)
                        .background(backBg)
                        .border(2.dp, backBorder, backShape)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    // Back header: compact title + flip-back chip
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

                    // Execution plan section
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("执行思路", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = c.inkSecondary, modifier = Modifier.weight(1f))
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
                                .heightIn(min = 66.dp)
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
                                    text = "• 先明确完成标准，再拆成 1–2 个最小动作\n• 点击此处可补充具体执行步骤",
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

                    Spacer(Modifier.height(10.dp))

                    // Optional Project picker for dispatching this task to Agent
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Folder, null, tint = c.inkTertiary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("派给 Agent 执行项目", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = c.inkSecondary)
                    }
                    Spacer(Modifier.height(6.dp))
                    if (isConnected && projects.isNotEmpty()) {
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
                    } else {
                        Text(
                            text = if (isConnected) "当前工作区尚未创建项目，可在派发时填写项目 ID" else "连接自托管实例并配对电脑后，可选择具体 Project 派给 Agent",
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = c.inkTertiary,
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // Bottom Action Bar: Edit · Dispatch to Agent · Confirm Complete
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
