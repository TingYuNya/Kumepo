package app.kumepo.mobile.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class DockDestination(
    val route: String,
    val label: String,
    val icon: KumepoNavIconKind,
)

private data class ArcActionItem(
    val contentDesc: String,
    val icon: KumepoNavIconKind,
    val onSelect: () -> Unit,
)

/** Fluid quintic ease-out (silky smooth, zero jitter or overshoot). */
private val FluidEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Builds ONE unified compact circular-arc capsule (`圆弧`) centered at (cx, cy):
 *  - Exact concentric outer circular arc (`outerR`) and inner concave circular arc (`innerR`).
 *  - Smooth semicircular rounded caps at `startDeg` and `endDeg`.
 *  - No internal separate button boxes: the 3 options share this continuous arc seamlessly.
 */
private fun buildUnifiedCircularArcPath(
    cx: Float,
    cy: Float,
    innerR: Float,
    outerR: Float,
    startDeg: Float,
    endDeg: Float,
): Path {
    val midR = (innerR + outerR) / 2f
    val capR = (outerR - innerR) / 2f

    fun pt(r: Float, deg: Float): Offset {
        val rad = deg * PI / 180.0
        return Offset(cx + (r * cos(rad)).toFloat(), cy + (r * sin(rad)).toFloat())
    }

    val outerRect = Rect(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
    val innerRect = Rect(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
    val startCapCenter = pt(midR, startDeg)
    val endCapCenter = pt(midR, endDeg)
    val startCapRect = Rect(startCapCenter.x - capR, startCapCenter.y - capR, startCapCenter.x + capR, startCapCenter.y + capR)
    val endCapRect = Rect(endCapCenter.x - capR, endCapCenter.y - capR, endCapCenter.x + capR, endCapCenter.y + capR)

    return Path().apply {
        val pStartInner = pt(innerR, startDeg)
        moveTo(pStartInner.x, pStartInner.y)
        // Semicircular start cap sweeping innerR -> outerR
        arcTo(startCapRect, startDeg + 180f, 180f, forceMoveTo = false)
        // Exact concentric convex outer circular arc
        arcTo(outerRect, startDeg, endDeg - startDeg, forceMoveTo = false)
        // Semicircular end cap sweeping outerR -> innerR
        arcTo(endCapRect, endDeg, 180f, forceMoveTo = false)
        // Exact concentric concave inner circular arc
        arcTo(innerRect, endDeg, -(endDeg - startDeg), forceMoveTo = false)
        close()
    }
}

/** Builds a clean radial sector wedge (clipped inside the unified circular arc). */
private fun buildSectorWedgePath(
    cx: Float,
    cy: Float,
    radius: Float,
    startDeg: Float,
    endDeg: Float,
): Path {
    val rect = Rect(cx - radius, cy - radius, cx + radius, cy + radius)
    return Path().apply {
        moveTo(cx, cy)
        arcTo(rect, startDeg, endDeg - startDeg, forceMoveTo = false)
        close()
    }
}

/**
 * Kumepo Shadow-Free Floating Pill Dock + Detached Circular `+` Button
 * with WeChat-style Press-Drag-Release Compact Unified Circular Arc:
 *
 *  - Navigation pill and `+` button are crisp & flat (ZERO drop shadows, ZERO dark bottom lips).
 *  - Pressing or tapping `+` hides the bottom navigation pill and opens a compact single continuous
 *    circular arc (`innerR = 68dp`, `outerR = 114dp`, pure `180°..270°` quarter-circle).
 *  - Inside the unified arc, the 3 icon-only options (新建文本 / 快捷录音 / 截图) live together with
 *    NO separate inner button borders.
 *  - Dragging from `+` (or sliding across the open arc) smoothly expands the hovered option's
 *    angular share (`33% → ~50%`) with warm Apricot-Coral highlight + gentle haptic tick;
 *    releasing the finger immediately selects that option (or cancels if released back on `+`/outside).
 */
@Composable
fun KumepoFloatingDockOverlay(
    destinations: List<DockDestination>,
    currentRoute: String,
    inboxBadgeCount: Int,
    approvalBadgeCount: Int,
    menuOpen: Boolean,
    onOpenMenu: () -> Unit,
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
    val haptic = LocalHapticFeedback.current

    BackHandler(enabled = menuOpen) { onCloseMenu() }

    val actions = remember(onNewText, onQuickVoice, onPickScreenshot, onCloseMenu) {
        listOf(
            ArcActionItem("新建文本", KumepoNavIconKind.ARC_TEXT) { onCloseMenu(); onNewText() },
            ArcActionItem("快捷录音", KumepoNavIconKind.ARC_VOICE) { onCloseMenu(); onQuickVoice() },
            ArcActionItem("截图", KumepoNavIconKind.ARC_SCREENSHOT) { onCloseMenu(); onPickScreenshot() },
        )
    }

    // Active hovered option during press-drag-release (-1 = neutral/none, 0 = text, 1 = voice, 2 = screenshot)
    var activeIndex by remember { mutableIntStateOf(-1) }
    var lastHighlightIndex by remember { mutableIntStateOf(1) }
    var isDraggingFromPlus by remember { mutableStateOf(false) }

    LaunchedEffect(menuOpen) {
        if (!menuOpen) {
            activeIndex = -1
            isDraggingFromPlus = false
        }
    }

    fun updateActiveIndex(next: Int) {
        if (next != activeIndex) {
            if (next >= 0) {
                lastHighlightIndex = next
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            activeIndex = next
        }
    }

    val openDur = if (reduceMotion) 0 else 250
    val closeDur = if (reduceMotion) 0 else 190
    val shareDur = if (reduceMotion) 0 else 210

    val arcProgress by animateFloatAsState(
        targetValue = if (menuOpen) 1f else 0f,
        animationSpec = tween(if (menuOpen) openDur else closeDur, easing = FluidEaseOut),
        label = "arcProgress",
    )
    val dockVisible by animateFloatAsState(
        targetValue = if (menuOpen) 0f else 1f,
        animationSpec = tween(if (reduceMotion) 0 else 200, easing = FluidEaseOut),
        label = "dockVisibility",
    )
    val plusRotation by animateFloatAsState(
        targetValue = if (menuOpen) 45f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 240, easing = FluidEaseOut),
        label = "plusRotation",
    )

    // Dynamic proportion weights: equal (1, 1, 1) at rest; hovered option smoothly expands to ~50% share!
    val w0 by animateFloatAsState(
        targetValue = when (activeIndex) {
            0 -> 1.80f
            1, 2 -> 0.88f
            else -> 1f
        },
        animationSpec = tween(shareDur, easing = FluidEaseOut),
        label = "arcShare0",
    )
    val w1 by animateFloatAsState(
        targetValue = when (activeIndex) {
            1 -> 1.80f
            0, 2 -> 0.88f
            else -> 1f
        },
        animationSpec = tween(shareDur, easing = FluidEaseOut),
        label = "arcShare1",
    )
    val w2 by animateFloatAsState(
        targetValue = when (activeIndex) {
            2 -> 1.80f
            0, 1 -> 0.88f
            else -> 1f
        },
        animationSpec = tween(shareDur, easing = FluidEaseOut),
        label = "arcShare2",
    )
    val highlightAlpha by animateFloatAsState(
        targetValue = if (activeIndex >= 0) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 160, easing = FluidEaseOut),
        label = "arcHighlightAlpha",
    )

    // Compact concentric quarter-circle geometry around the 64dp `+` button
    val plusSizeDp: Dp = 64.dp
    val innerRDp: Dp = 68.dp
    val outerRDp: Dp = 114.dp
    val midRDp: Dp = 91.dp
    val coreStartDeg = 180f
    val coreEndDeg = 270f
    // Visual span including both semicircular end caps (atan2(23dp, 91dp) ≈ 14.18°)
    val capAngleDeg = Math.toDegrees(atan2(23.0, 91.0)).toFloat()
    val visualStartDeg = coreStartDeg - capAngleDeg
    val visualEndDeg = coreEndDeg + capAngleDeg
    val totalVisualSpan = visualEndDeg - visualStartDeg

    val totalWeight = w0 + w1 + w2
    val split1Deg = visualStartDeg + totalVisualSpan * (w0 / totalWeight)
    val split2Deg = split1Deg + totalVisualSpan * (w1 / totalWeight)

    val midRPx = with(density) { midRDp.toPx() }
    val dragActivateDistPx = with(density) { 42.dp.toPx() }
    val dragMaxDistPx = with(density) { 215.dp.toPx() }
    val tapInnerPx = with(density) { (innerRDp - 12.dp).toPx() }
    val tapOuterPx = with(density) { (outerRDp + 14.dp).toPx() }
    val touchSlopPx = with(density) { 10.dp.toPx() }
    val plusEdgeEndPx = with(density) { (16.dp + plusSizeDp / 2).toPx() }
    val plusEdgeBottomPx = with(density) { (12.dp + plusSizeDp / 2).toPx() }

    var overlaySize by remember { mutableStateOf(IntSize.Zero) }

    // Stable references for long-lived pointerInput coroutines (never cancel an active drag on state change!)
    val currentMenuOpen by rememberUpdatedState(menuOpen)
    val currentActiveIndex by rememberUpdatedState(activeIndex)
    val currentOnOpenMenu by rememberUpdatedState(onOpenMenu)
    val currentOnCloseMenu by rememberUpdatedState(onCloseMenu)
    val currentActions by rememberUpdatedState(actions)

    fun mapVectorToOption(dx: Float, dy: Float, forDrag: Boolean): Int {
        val dist = hypot(dx, dy)
        if (forDrag) {
            if (dist < dragActivateDistPx || dist > dragMaxDistPx) return -1
        } else {
            if (dist < tapInnerPx || dist > tapOuterPx) return -1
        }
        val deg = ((atan2(dy, dx) * 180.0 / PI) + 360.0) % 360.0
        val minAngle = if (forDrag) 138.0 else 160.0
        val maxAngle = if (forDrag) 312.0 else 290.0
        if (deg < minAngle || deg > maxAngle) return -1

        // Gentle ±4° hysteresis around neutral splits (205.3° / 244.7°) so sliding across feels buttery
        val b1 = when (currentActiveIndex) {
            0 -> 209.5
            1 -> 201.5
            else -> 205.5
        }
        val b2 = when (currentActiveIndex) {
            1 -> 248.5
            2 -> 240.5
            else -> 244.5
        }
        return when {
            deg < b1 -> 0
            deg < b2 -> 1
            else -> 2
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Seamless full-bleed bottom canvas fade down to the physical screen edge (zero cut-off line, zero text leak under gesture bar)
        if (dockVisible > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = dockVisible }
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.36f to c.canvas.copy(alpha = 0.88f),
                            0.58f to c.canvas,
                            1f to c.canvas,
                        ),
                    )
                    .navigationBarsPadding()
                    .height(96.dp),
            )
        }

        // Compact Unified Circular Arc Overlay (when open by drag or tap)
        if (arcProgress > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .onSizeChanged { overlaySize = it }
                    .graphicsLayer { alpha = arcProgress.coerceIn(0f, 1f) }
                    .background(if (c.isDark) Color(0x9C0F0C0A) else Color(0x52231812))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            if (!currentMenuOpen) return@awaitEachGesture
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()

                            val cx = overlaySize.width - plusEdgeEndPx
                            val cy = overlaySize.height - plusEdgeBottomPx
                            val initialHit = mapVectorToOption(down.position.x - cx, down.position.y - cy, forDrag = false)

                            if (initialHit < 0) {
                                // Pressed outside the arc: close menu on release
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    change.consume()
                                    if (!change.pressed) break
                                }
                                currentOnCloseMenu()
                            } else {
                                // Pressed inside the arc: allow sliding across options + release-to-select!
                                updateActiveIndex(initialHit)
                                var latestHit = initialHit
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    change.consume()
                                    latestHit = mapVectorToOption(change.position.x - cx, change.position.y - cy, forDrag = true)
                                    updateActiveIndex(latestHit)
                                    if (!change.pressed) break
                                }
                                if (latestHit >= 0) {
                                    currentActions[latestHit].onSelect()
                                } else {
                                    updateActiveIndex(-1)
                                }
                            }
                        }
                    },
            ) {
                // Anchor centered exactly on the `+` button so the circular arc is 100% concentric
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp)
                        .size(plusSizeDp)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            val s = 0.78f + 0.22f * arcProgress
                            scaleX = s
                            scaleY = s
                            alpha = arcProgress.coerceIn(0f, 1f)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val rIn = innerRDp.toPx()
                        val rOut = outerRDp.toPx()
                        val capR = (rOut - rIn) / 2f

                        val trackFill = if (c.isDark) Color(0xFF2B241F) else Color(0xFFFFFDF9)
                        val trackBorder = if (c.isDark) Color(0xFF4F3E34) else Color(0xFFE8D5C6)
                        val activeWash = if (c.isDark) Color(0xFF633323) else Color(0xFFFFDAC6)
                        val dividerColor = if (c.isDark) Color(0x55755F52) else Color(0x66D9C2B0)

                        val unifiedPath = buildUnifiedCircularArcPath(
                            cx = cx,
                            cy = cy,
                            innerR = rIn,
                            outerR = rOut,
                            startDeg = coreStartDeg,
                            endDeg = coreEndDeg,
                        )

                        // 1. Unified single continuous circular arc fill (ZERO drop shadow, ZERO separate sub-buttons)
                        drawPath(unifiedPath, color = trackFill)

                        // 2. Clipped dynamic active sector highlight + subtle moving split hairlines
                        clipPath(unifiedPath) {
                            if (highlightAlpha > 0.01f) {
                                val hiIdx = if (activeIndex >= 0) activeIndex else lastHighlightIndex
                                val wedgeStart = when (hiIdx) {
                                    0 -> 150f
                                    1 -> split1Deg
                                    else -> split2Deg
                                }
                                val wedgeEnd = when (hiIdx) {
                                    0 -> split1Deg
                                    1 -> split2Deg
                                    else -> 300f
                                }
                                val wedgePath = buildSectorWedgePath(
                                    cx = cx,
                                    cy = cy,
                                    radius = rOut + capR + 12f,
                                    startDeg = wedgeStart,
                                    endDeg = wedgeEnd,
                                )
                                drawPath(wedgePath, color = activeWash.copy(alpha = highlightAlpha))
                            }

                            // Whisper-light radial hairlines showing the dynamic proportion split
                            val tickInset = 11.dp.toPx()
                            listOf(split1Deg, split2Deg).forEach { deg ->
                                val rad = deg * PI / 180.0
                                val cosA = cos(rad).toFloat()
                                val sinA = sin(rad).toFloat()
                                drawLine(
                                    color = dividerColor,
                                    start = Offset(cx + (rIn + tickInset) * cosA, cy + (rIn + tickInset) * sinA),
                                    end = Offset(cx + (rOut - tickInset) * cosA, cy + (rOut - tickInset) * sinA),
                                    strokeWidth = 1.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }
                        }

                        // 3. Crisp flat outer hairline contour (ZERO drop shadow)
                        drawPath(
                            unifiedPath,
                            color = trackBorder,
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }

                    // 3 icon-only symbols positioned optically inside their dynamic expanding/contracting sectors
                    val iconAngles = listOf(
                        visualStartDeg + 7.5f + (split1Deg - (visualStartDeg + 7.5f)) * 0.52f,
                        (split1Deg + split2Deg) * 0.5f,
                        split2Deg + ((visualEndDeg - 7.5f) - split2Deg) * 0.48f,
                    )

                    actions.forEachIndexed { idx, item ->
                        val isHovered = activeIndex == idx
                        val anyHovered = activeIndex >= 0
                        val iconScale by animateFloatAsState(
                            targetValue = when {
                                isHovered -> 1.24f
                                anyHovered -> 0.86f
                                else -> 1f
                            },
                            animationSpec = tween(if (reduceMotion) 0 else 190, easing = FluidEaseOut),
                            label = "arcIconScale_$idx",
                        )
                        val iconAlpha by animateFloatAsState(
                            targetValue = when {
                                isHovered -> 1f
                                anyHovered -> 0.52f
                                else -> 0.96f
                            },
                            animationSpec = tween(if (reduceMotion) 0 else 170, easing = FluidEaseOut),
                            label = "arcIconAlpha_$idx",
                        )

                        val rad = iconAngles[idx] * PI / 180.0
                        val tx = (cos(rad) * midRPx).toFloat()
                        val ty = (sin(rad) * midRPx).toFloat()

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .graphicsLayer {
                                    translationX = tx
                                    translationY = ty
                                    scaleX = iconScale
                                    scaleY = iconScale
                                    alpha = iconAlpha
                                }
                                .semantics {
                                    contentDescription = item.contentDesc
                                    onClick(label = item.contentDesc) {
                                        item.onSelect()
                                        true
                                    }
                                },
                        ) {
                            KumepoNavIcon(kind = item.icon, active = true, size = 25.dp)
                        }
                    }
                }
            }
        }

        // Bottom row: [ Shadow-Free Floating Pill (hides when arc opens) ]   ( Shadow-Free + / × )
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
            val hideSlidePx = with(density) { 24.dp.toPx() }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(plusSizeDp),
            ) {
                if (dockVisible > 0.01f) {
                    // Clean flat navigation pill — ZERO drop shadow
                    Surface(
                        shape = pillShape,
                        color = c.surface,
                        border = BorderStroke(1.5.dp, c.hairline),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = dockVisible.coerceIn(0f, 1f)
                                translationY = (1f - dockVisible) * hideSlidePx
                                val s = 0.95f + 0.05f * dockVisible
                                scaleX = s
                                scaleY = s
                            },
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
                                        .clickable(enabled = !menuOpen, role = Role.Tab) {
                                            onSelectRoute(dest.route)
                                        }
                                        .padding(vertical = 3.dp),
                                ) {
                                    val iconContent: @Composable () -> Unit = {
                                        KumepoNavIcon(
                                            kind = dest.icon,
                                            active = selected,
                                            size = 26.dp,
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
                                    Spacer(Modifier.height(1.dp))
                                    Text(
                                        text = dest.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = animTextColor,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Shadow-free detached `+` trigger with WeChat-style press-drag-release + tap fallback
            DetachedPlusButton(
                size = plusSizeDp,
                expanded = menuOpen,
                draggingOntoOption = isDraggingFromPlus && activeIndex >= 0,
                rotation = plusRotation,
                modifier = Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()

                        val wasOpenAtDown = currentMenuOpen
                        if (!wasOpenAtDown) {
                            currentOnOpenMenu()
                        }
                        isDraggingFromPlus = true

                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        val downPos = down.position
                        var hasDragged = false
                        var latestHovered = -1

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()

                            val moveDist = hypot(change.position.x - downPos.x, change.position.y - downPos.y)
                            if (moveDist > touchSlopPx) {
                                hasDragged = true
                            }

                            val dx = change.position.x - centerX
                            val dy = change.position.y - centerY
                            latestHovered = mapVectorToOption(dx, dy, forDrag = true)
                            updateActiveIndex(latestHovered)

                            if (!change.pressed) break
                        }

                        isDraggingFromPlus = false
                        when {
                            latestHovered >= 0 -> {
                                // WeChat-style release on hovered option -> immediately trigger!
                                currentActions[latestHovered].onSelect()
                            }
                            hasDragged -> {
                                // Dragged and released outside options (back on `+`/cancel zone) -> close
                                updateActiveIndex(-1)
                                currentOnCloseMenu()
                            }
                            wasOpenAtDown -> {
                                // Quick tap on `×` while open -> close
                                updateActiveIndex(-1)
                                currentOnCloseMenu()
                            }
                            else -> {
                                // Quick tap on `+` while closed -> keep arc open for tap-to-select fallback
                                updateActiveIndex(-1)
                            }
                        }
                    }
                },
                onA11yClick = {
                    if (currentMenuOpen) currentOnCloseMenu() else currentOnOpenMenu()
                },
            )
        }
    }
}

@Composable
private fun DetachedPlusButton(
    size: Dp,
    expanded: Boolean,
    draggingOntoOption: Boolean,
    rotation: Float,
    modifier: Modifier = Modifier,
    onA11yClick: () -> Unit,
) {
    val c = LocalKumepoColors.current
    val reduceMotion = LocalReduceMotion.current

    val targetFace = when {
        draggingOntoOption -> if (c.isDark) Color(0xFF47352C) else Color(0xFFF3DDD1)
        else -> if (c.isDark) c.accent else Color(0xFFE46442)
    }
    val animFace by animateColorAsState(
        targetValue = targetFace,
        animationSpec = tween(if (reduceMotion) 0 else 180, easing = FluidEaseOut),
        label = "plusFace",
    )
    val animScale by animateFloatAsState(
        targetValue = if (draggingOntoOption) 0.90f else 1f,
        animationSpec = tween(if (reduceMotion) 0 else 180, easing = FluidEaseOut),
        label = "plusScale",
    )

    // Flat crisp circular trigger — ZERO drop shadow, ZERO dark bottom lip
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = animScale
                scaleY = animScale
            }
            .clip(CircleShape)
            .background(animFace)
            .semantics {
                contentDescription = if (expanded) "关闭新建菜单" else "新建"
                onClick(label = if (expanded) "关闭新建菜单" else "新建") {
                    onA11yClick()
                    true
                }
            },
    ) {
        KumepoNavIcon(
            kind = KumepoNavIconKind.PLUS,
            active = true,
            size = 28.dp,
            modifier = Modifier.graphicsLayer {
                rotationZ = rotation
                alpha = if (draggingOntoOption) 0.65f else 1f
            },
        )
    }
}
