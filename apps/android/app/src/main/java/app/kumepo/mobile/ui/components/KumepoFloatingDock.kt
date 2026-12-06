package app.kumepo.mobile.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class DockDestination(
    val route: String,
    val label: String,
    val icon: KumepoNavIconKind,
)

private data class ArcAction(
    val contentDesc: String,
    val icon: KumepoNavIconKind,
    val angleDeg: Double,
    val staggerMs: Int,
    val onClick: () -> Unit,
)

/** Fluid quintic ease-out (zero jitter, zero harsh bounce). */
private val FluidEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Kumepo Floating Pill Dock + Detached Rightmost Circular `+` Button
 * with Icon-Only Semi-Arc Radial Capture Selector (Text / Voice / Screenshot).
 *
 * Uses GPU-composited graphicsLayer transforms + staggered quintic easing for
 * buttery-smooth 60fps open/close transitions with zero layout thrashing.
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
    val density = LocalDensity.current

    BackHandler(enabled = menuOpen) { onCloseMenu() }

    val openDur = if (reduceMotion) 0 else 280
    val closeDur = if (reduceMotion) 0 else 200

    val arcProgress by animateFloatAsState(
        targetValue = if (menuOpen) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (menuOpen) openDur else closeDur,
            easing = FluidEaseOut,
        ),
        label = "arcRibbonProgress",
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = if (menuOpen) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (menuOpen) (if (reduceMotion) 0 else 240) else closeDur,
            easing = FluidEaseOut,
        ),
        label = "arcScrimAlpha",
    )
    val plusRotation by animateFloatAsState(
        targetValue = if (menuOpen) 45f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else 260,
            easing = FluidEaseOut,
        ),
        label = "plusRotation",
    )

    val arcRadiusDp = 152f
    val arcRadiusPx = with(density) { arcRadiusDp.dp.toPx() }

    val arcActions = listOf(
        ArcAction("截图", KumepoNavIconKind.ARC_SCREENSHOT, angleDeg = 92.0, staggerMs = 0) {
            onCloseMenu(); onPickScreenshot()
        },
        ArcAction("快捷录音", KumepoNavIconKind.ARC_VOICE, angleDeg = 121.0, staggerMs = 35) {
            onCloseMenu(); onQuickVoice()
        },
        ArcAction("新建文本", KumepoNavIconKind.ARC_TEXT, angleDeg = 150.0, staggerMs = 70) {
            onCloseMenu(); onNewText()
        },
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Gentle bottom canvas fade so scrolled cards glide smoothly beneath the floating pill
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(92.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.48f to c.canvas.copy(alpha = 0.76f),
                        1f to c.canvas,
                    ),
                ),
        )

        // Smooth translucent scrim behind the icon-only semi-arc selector
        if (scrimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = scrimAlpha }
                    .background(if (c.isDark) Color(0x9E0F0C0A) else Color(0x61231812))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = menuOpen,
                        onClick = onCloseMenu,
                    ),
            )
        }

        // Sleek icon-only concentric semi-arc radial selector anchored to the `+` center
        if (arcProgress > 0.005f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Slim concentric curved semi-arc ribbon smoothly blooming from radius 0.72 -> 1.0
                Canvas(
                    modifier = Modifier
                        .size(68.dp)
                        .graphicsLayer {
                            alpha = arcProgress.coerceIn(0f, 1f)
                        },
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val animatedR = arcRadiusPx * (0.72f + 0.28f * arcProgress)
                    val topLeft = Offset(center.x - animatedR, center.y - animatedR)
                    val arcSize = Size(animatedR * 2f, animatedR * 2f)
                    val bandBg = if (c.isDark) Color(0xF526211D) else Color(0xFAFFFBF6)
                    val bandBorder = if (c.isDark) Color(0xFF533F34) else Color(0xFFEBD6C4)

                    drawArc(
                        color = bandBorder,
                        startAngle = 210f,
                        sweepAngle = 58f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 78.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = bandBg,
                        startAngle = 210f,
                        sweepAngle = 58f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 74.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // 3 pure icon-only circular orbs smoothly staggered on the exact arc centerline
                arcActions.forEach { item ->
                    val orbProgress by animateFloatAsState(
                        targetValue = if (menuOpen) 1f else 0f,
                        animationSpec = tween(
                            durationMillis = if (menuOpen) (if (reduceMotion) 0 else 280) else closeDur,
                            delayMillis = if (menuOpen && !reduceMotion) item.staggerMs else 0,
                            easing = FluidEaseOut,
                        ),
                        label = "orb_${item.contentDesc}",
                    )
                    val rad = item.angleDeg * PI / 180.0
                    val rNow = arcRadiusPx * (0.66f + 0.34f * orbProgress)
                    val tx = (cos(rad) * rNow).toFloat()
                    val ty = (-sin(rad) * rNow).toFloat()

                    ArcIconOrb(
                        contentDesc = item.contentDesc,
                        icon = item.icon,
                        enabled = menuOpen,
                        onClick = item.onClick,
                        modifier = Modifier.graphicsLayer {
                            translationX = tx
                            translationY = ty
                            val s = 0.72f + 0.28f * orbProgress
                            scaleX = s
                            scaleY = s
                            alpha = orbProgress.coerceIn(0f, 1f)
                        },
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
                        val targetBg = if (selected) {
                            if (c.isDark) Color(0xFF3E241B) else Color(0xFFFFEAE0)
                        } else {
                            Color.Transparent
                        }
                        val animBg by animateColorAsState(
                            targetValue = targetBg,
                            animationSpec = tween(if (reduceMotion) 0 else 220, easing = FluidEaseOut),
                            label = "tabBg_${dest.route}",
                        )
                        val animTextColor by animateColorAsState(
                            targetValue = if (selected) c.accent else c.inkTertiary,
                            animationSpec = tween(if (reduceMotion) 0 else 220, easing = FluidEaseOut),
                            label = "tabInk_${dest.route}",
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(pillShape)
                                .background(animBg)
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
                                color = animTextColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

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
                modifier = Modifier.graphicsLayer { rotationZ = rotation },
            )
        }
    }
}

@Composable
private fun ArcIconOrb(
    contentDesc: String,
    icon: KumepoNavIconKind,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val orbFill = if (c.isDark) Color(0xFF332924) else Color(0xFFFFFFFF)
    val orbBorder = if (c.isDark) Color(0xFF5A4338) else Color(0xFFF0D8C8)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(58.dp)
            .shadow(4.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(orbFill)
            .border(1.8.dp, orbBorder, CircleShape)
            .semantics { contentDescription = contentDesc }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        KumepoNavIcon(kind = icon, active = true, size = 32.dp)
    }
}
