package app.kumepo.mobile.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.ui.theme.KumepoFluidEase
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

enum class KumepoToastKind { Done, Delete, Info }

data class KumepoToastData(
    val id: Long,
    val message: String,
    val kind: KumepoToastKind = KumepoToastKind.Info,
    val actionLabel: String? = null,
    val durationMs: Long = 2800L,
    val onAction: (() -> Unit)? = null,
)

@Stable
class KumepoToastState {
    private var nextId = 1L
    var current by mutableStateOf<KumepoToastData?>(null)
        private set

    fun show(
        message: String,
        kind: KumepoToastKind = KumepoToastKind.Info,
        actionLabel: String? = null,
        durationMs: Long = if (actionLabel != null) 4200L else 2600L,
        onAction: (() -> Unit)? = null,
    ) {
        current = KumepoToastData(
            id = nextId++,
            message = message,
            kind = kind,
            actionLabel = actionLabel,
            durationMs = durationMs,
            onAction = onAction,
        )
    }

    fun dismiss(id: Long? = null) {
        if (id == null || current?.id == id) {
            current = null
        }
    }

    fun performAction(data: KumepoToastData) {
        if (current?.id == data.id) {
            current = null
        }
        data.onAction?.invoke()
    }
}

@Composable
fun rememberKumepoToastState(): KumepoToastState = remember { KumepoToastState() }

/**
 * Kumepo Top Floating Cream Pill Toast (Option 1 + subtle circular countdown ring).
 *
 * - Strictly zero drop shadow; uses clean 1.5dp warm border + high-contrast cream/mocha surface.
 * - Adapts automatically between Light (`#FFFFFF` / `#EBD3C3`) and Dark (`#2F2722` / `#5A4538`).
 * - Shows a fine 2dp circular SVG-like countdown ring around the left icon when an Undo action is present.
 * - Supports upward swipe-to-dismiss and auto-shrinks horizontally for brief messages.
 */
@Composable
fun KumepoTopToastHost(
    state: KumepoToastState,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val reduceMotion = LocalReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val active = state.current
    var rendered by remember { mutableStateOf<KumepoToastData?>(null) }
    if (active != null) {
        rendered = active
    }

    val remaining = remember(active?.id) { Animatable(1f) }
    var dragOffsetY by remember(active?.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(active?.id) {
        val item = active ?: return@LaunchedEffect
        dragOffsetY = 0f
        if (item.actionLabel != null && !reduceMotion) {
            remaining.snapTo(1f)
            remaining.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = item.durationMs.toInt(), easing = LinearEasing),
            )
            state.dismiss(item.id)
        } else {
            remaining.snapTo(1f)
            delay(item.durationMs)
            state.dismiss(item.id)
        }
    }

    val dismissThresholdPx = with(density) { 24.dp.toPx() }
    val enterDur = if (reduceMotion) 0 else 280
    val exitDur = if (reduceMotion) 0 else 190

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp, start = 16.dp, end = 16.dp),
    ) {
        AnimatedVisibility(
            visible = active != null,
            enter = slideInVertically(tween(enterDur, easing = KumepoFluidEase)) { -it } +
                fadeIn(tween(if (reduceMotion) 0 else 210, easing = KumepoFluidEase)),
            exit = slideOutVertically(tween(exitDur, easing = KumepoFluidEase)) { -it } +
                fadeOut(tween(exitDur, easing = KumepoFluidEase)),
        ) {
            val toast = rendered ?: return@AnimatedVisibility
            val hasAction = !toast.actionLabel.isNullOrBlank() && toast.onAction != null

            val pillBg = if (c.isDark) Color(0xFF2F2722) else Color(0xFFFFFFFF)
            val pillBorder = if (c.isDark) Color(0xFF5A4538) else Color(0xFFEBD3C3)

            val badgeBg = when (toast.kind) {
                KumepoToastKind.Done -> if (c.isDark) Color(0xFF3E241B) else c.accentSoft
                KumepoToastKind.Delete -> c.dangerSoft
                KumepoToastKind.Info -> c.honeySoft
            }
            val badgeFg = when (toast.kind) {
                KumepoToastKind.Done -> c.accent
                KumepoToastKind.Delete -> c.danger
                KumepoToastKind.Info -> c.honey
            }
            val ringColor = when (toast.kind) {
                KumepoToastKind.Done -> if (c.isDark) c.accent else Color(0xFFDD6A48)
                KumepoToastKind.Delete -> c.danger
                KumepoToastKind.Info -> c.honey
            }
            val actionBg = when (toast.kind) {
                KumepoToastKind.Delete -> c.dangerSoft
                else -> if (c.isDark) Color(0xFF3E241B) else c.accentSoft
            }
            val actionFg = when (toast.kind) {
                KumepoToastKind.Delete -> c.danger
                else -> c.accent
            }

            val iconPop by animateFloatAsState(
                targetValue = if (active?.id == toast.id) 1f else 0.85f,
                animationSpec = tween(if (reduceMotion) 0 else 300, easing = KumepoFluidEase),
                label = "toastIconPop",
            )

            val pillShape = RoundedCornerShape(999.dp)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .graphicsLayer {
                        translationY = dragOffsetY.coerceAtMost(0f)
                    }
                    .clip(pillShape)
                    .background(pillBg)
                    .border(1.5.dp, pillBorder, pillShape)
                    .pointerInput(toast.id) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffsetY <= -dismissThresholdPx) {
                                    state.dismiss(toast.id)
                                } else {
                                    dragOffsetY = 0f
                                }
                            },
                            onDragCancel = { dragOffsetY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                dragOffsetY = (dragOffsetY + dragAmount).coerceIn(-dismissThresholdPx * 2.2f, 0f)
                            },
                        )
                    }
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .padding(
                        start = 7.dp,
                        end = if (hasAction) 7.dp else 14.dp,
                        top = 6.dp,
                        bottom = 6.dp,
                    ),
            ) {
                // Left status badge + fine 2dp circular countdown ring (when Undo action is available)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            scaleX = iconPop
                            scaleY = iconPop
                        },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(if (hasAction) 22.dp else 26.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                    ) {
                        val iconVec = when (toast.kind) {
                            KumepoToastKind.Done -> Icons.Rounded.Check
                            KumepoToastKind.Delete -> Icons.Rounded.PriorityHigh
                            KumepoToastKind.Info -> Icons.Rounded.AutoAwesome
                        }
                        Icon(
                            imageVector = iconVec,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(14.dp),
                        )
                    }

                    if (hasAction) {
                        val progress = remaining.value.coerceIn(0f, 1f)
                        Canvas(modifier = Modifier.size(28.dp)) {
                            val strokePx = 2.dp.toPx()
                            val inset = strokePx / 2f
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            val topLeft = Offset(inset, inset)
                            drawArc(
                                color = ringColor.copy(alpha = 0.22f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round),
                            )
                            if (progress > 0.005f) {
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                )
                            }
                        }
                    }
                }

                // Single-line rounded text (auto-shrinks for brief messages, smooth ellipsis for long titles)
                Text(
                    text = toast.message,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )

                // Zero-shadow soft capsule Undo action button
                if (hasAction) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(pillShape)
                            .background(actionBg)
                            .clickable(role = Role.Button) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                state.performAction(toast)
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = toast.actionLabel!!,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = actionFg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
