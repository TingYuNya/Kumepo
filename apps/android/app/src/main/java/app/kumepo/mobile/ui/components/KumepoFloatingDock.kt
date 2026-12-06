package app.kumepo.mobile.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class DockDestination(
    val route: String,
    val label: String,
    val icon: KumepoNavIconKind,
)

private data class ArcAction(
    val label: String,
    val icon: KumepoNavIconKind,
    val angleDeg: Double,
    val radiusDp: Float,
    val onClick: () -> Unit,
)

/**
 * Kumepo v7 Floating Pill Dock + Detached Rightmost Circular `+` Button
 * with Semi-Arc Radial Capture Selector (新建文本 / 快捷录音 / 截图).
 *
 * Layout:
 *   [ ( 计划 | Agent | 我的 ) ]   ( + )
 * Tapping ( + ) smoothly rotates to ( × ) and opens a curved semi-arc fan
 * above the right corner without any overlapping bottom-right FAB.
 */
@Composable
fun KumepoFloatingDockOverlay(
    destinations: List<DockDestination>,
    currentRoute: String,
    inboxBadgeCount: Int,
    approvalBadgeCount: Int,
    menuOpen: Boolean,
    onToggleMenu: () -> Unit,
    onCloseMenu: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onNewText: () -> Unit,
    onQuickVoice: () -> Unit,
    onPickScreenshot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val reduceMotion = LocalReduceMotion.current

    BackHandler(enabled = menuOpen) { onCloseMenu() }

    val progress by animateFloatAsState(
        targetValue = if (menuOpen) 1f else 0f,
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "arcProgress",
    )
    val plusRotation by animateFloatAsState(
        targetValue = if (menuOpen) 45f else 0f,
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "plusRotation",
    )

    val arcActions = listOf(
        ArcAction("截图", KumepoNavIconKind.ARC_SCREENSHOT, angleDeg = 93.0, radiusDp = 176f, onClick = {
            onCloseMenu(); onPickScreenshot()
        }),
        ArcAction("快捷录音", KumepoNavIconKind.ARC_VOICE, angleDeg = 123.0, radiusDp = 180f, onClick = {
            onCloseMenu(); onQuickVoice()
        }),
        ArcAction("新建文本", KumepoNavIconKind.ARC_TEXT, angleDeg = 152.0, radiusDp = 180f, onClick = {
            onCloseMenu(); onNewText()
        }),
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Soft canvas fade behind the bottom floating dock so scrolled text doesn't peek harshly underneath
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(92.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to c.canvas.copy(alpha = 0.72f),
                        1f to c.canvas,
                    ),
                ),
        )

        // Soft warm scrim behind the semi-arc radial selector
        AnimatedVisibility(
            visible = menuOpen,
            enter = fadeIn(tween(if (reduceMotion) 0 else 160)),
            exit = fadeOut(tween(if (reduceMotion) 0 else 140)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (c.isDark) Color(0xA60F0C0A) else Color(0x6B231812))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCloseMenu,
                    ),
            )
        }

        // Semi-arc radial selector anchored to the bottom-right circular `+` center
        if (progress > 0.01f) {
            val clampedAlpha = progress.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Curved semi-arc translucent tray connecting the 3 actions cleanly
                Canvas(
                    modifier = Modifier
                        .size(68.dp)
                        .alpha(clampedAlpha),
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val r = 172.dp.toPx() * progress
                    val topLeft = Offset(center.x - r, center.y - r)
                    val arcSize = Size(r * 2f, r * 2f)
                    val bandBg = if (c.isDark) Color(0xF226211D) else Color(0xF7FFFBF6)
                    val bandBorder = if (c.isDark) Color(0xFF533F34) else Color(0xFFEBD6C4)

                    // Outer border halo of the curved semi-arc band
                    drawArc(
                        color = bandBorder,
                        startAngle = 205f,
                        sweepAngle = 65f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 100.dp.toPx(), cap = StrokeCap.Round),
                    )
                    // Inner creamy semi-arc ribbon
                    drawArc(
                        color = bandBg,
                        startAngle = 205f,
                        sweepAngle = 65f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 95.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // 3 radial action items arranged smoothly along the semi-arc
                arcActions.forEach { item ->
                    val rad = item.angleDeg * PI / 180.0
                    val dxDp = (cos(rad) * item.radiusDp * progress).toFloat()
                    val dyDp = (-sin(rad) * item.radiusDp * progress).toFloat()

                    ArcActionBubble(
                        label = item.label,
                        icon = item.icon,
                        onClick = item.onClick,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = dxDp.dp.roundToPx(),
                                    y = dyDp.dp.roundToPx(),
                                )
                            }
                            .scale(0.65f + 0.35f * clampedAlpha)
                            .alpha(clampedAlpha),
                    )
                }
            }
        }

        // Bottom floating row: [ Floating Pill (计划 | Agent | 我的) ]   ( + )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Left floating pill bar
            val pillShape = RoundedCornerShape(999.dp)
            Surface(
                shape = pillShape,
                color = c.surface,
                border = BorderStroke(1.5.dp, c.hairline),
                shadowElevation = if (c.isDark) 10.dp else 8.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(68.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    destinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        val badge = when (dest.route) {
                            "plan" -> inboxBadgeCount
                            "agent" -> approvalBadgeCount
                            else -> 0
                        }
                        val activeBg = if (c.isDark) Color(0xFF3E241B) else Color(0xFFFFEAE0)
                        val activeInk = c.accent
                        val inactiveInk = c.inkTertiary

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(pillShape)
                                .background(if (selected) activeBg else Color.Transparent)
                                .clickable(role = Role.Tab) {
                                    if (menuOpen) onCloseMenu()
                                    onSelectRoute(dest.route)
                                }
                                .padding(vertical = 4.dp),
                        ) {
                            val iconContent: @Composable () -> Unit = {
                                KumepoNavIcon(
                                    kind = dest.icon,
                                    active = selected,
                                    size = 27.dp,
                                )
                            }
                            if (badge > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = if (dest.route == "agent") c.warning else c.accent,
                                            contentColor = c.onAccent,
                                        ) {
                                            Text(if (badge > 99) "99+" else "$badge", fontSize = 10.sp)
                                        }
                                    },
                                ) { iconContent() }
                            } else {
                                iconContent()
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = dest.label,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (selected) activeInk else inactiveInk,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Rightmost detached circular `+` / `×` action button (replaces floating FAB)
            DetachedPlusButton(
                expanded = menuOpen,
                rotation = plusRotation,
                onClick = onToggleMenu,
            )
        }
    }
}

@Composable
private fun DetachedPlusButton(
    expanded: Boolean,
    rotation: Float,
    onClick: () -> Unit,
) {
    val c = LocalKumepoColors.current
    val circleSize: Dp = 68.dp
    val faceColor = if (c.isDark) c.accent else Color(0xFFE46442)
    val lipColor = if (c.isDark) c.accentPressed else Color(0xFFB84426)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(circleSize)
            .shadow(elevation = if (c.isDark) 10.dp else 8.dp, shape = CircleShape, clip = false)
            .clip(CircleShape)
            .background(lipColor)
            .semantics { contentDescription = if (expanded) "关闭新建菜单" else "新建" }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 3.dp)
                .clip(CircleShape)
                .background(faceColor),
        ) {
            KumepoNavIcon(
                kind = KumepoNavIconKind.PLUS,
                active = true,
                size = 30.dp,
                modifier = Modifier.rotate(rotation),
            )
        }
    }
}

@Composable
private fun ArcActionBubble(
    label: String,
    icon: KumepoNavIconKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val orbFill = if (c.isDark) Color(0xFF332924) else Color(0xFFFFFFFF)
    val orbBorder = if (c.isDark) Color(0xFF5A4338) else Color(0xFFF0D8C8)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(54.dp)
                .shadow(4.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(orbFill)
                .border(1.8.dp, orbBorder, CircleShape),
        ) {
            KumepoNavIcon(kind = icon, active = true, size = 30.dp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = c.inkPrimary,
            maxLines = 1,
        )
    }
}
