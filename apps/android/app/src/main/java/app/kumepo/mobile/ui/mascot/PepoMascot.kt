package app.kumepo.mobile.ui.mascot

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kumepo.mobile.ui.theme.LocalReduceMotion

/**
 * Pepo v2 — Refined Original 2D Abstract Bear Mascot for Kumepo
 *
 * Soft organic silhouette (no boxy stacked rectangles!), warm espresso-ink outline,
 * glossy bean eyes with specular sparkle, lavender collar accent, and clean minimalist state cues.
 */
enum class PepoState(val labelZh: String, val labelEn: String) {
    IDLE("待机中", "Ready"),
    RECORDING("录音中", "Recording"),
    ORGANIZING("整理灵感", "Organizing"),
    CODING("Agent 运行中", "Coding"),
    VERIFYING("复现验证中", "Verifying"),
    APPROVAL("等待审批", "Awaiting Approval"),
    CELEBRATING("全部搞定", "Completed"),
    OFFLINE("离线休眠", "Offline"),
}

@Composable
fun PepoMascot(
    state: PepoState,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    badgeBg: Color = Color(0xFFEFEAFF),
) {
    val reduceMotion = LocalReduceMotion.current
    val bobOffset = if (!reduceMotion && (state == PepoState.IDLE || state == PepoState.CELEBRATING)) {
        val transition = rememberInfiniteTransition(label = "pepo_bob")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = -3f,
            animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
            label = "pepo_y",
        )
        anim
    } else {
        0f
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Pepo: ${state.labelZh}" },
    ) {
        val u = this.size.minDimension / 120f
        val y = bobOffset * u
        val stroke = Stroke(width = 2.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val fur = Color(0xFFF6E9DA)
        val furShade = Color(0xFFEBD7C2)
        val innerEar = Color(0xFFF2BDA7)
        val blush = Color(0xFFF6B9A6)
        val ink = Color(0xFF2B2638)
        val violet = Color(0xFF7C5CFA)

        // Soft circular backdrop halo so Pepo anchors cleanly in both Light & Dark cards
        drawCircle(color = badgeBg, radius = 56f * u, center = Offset(60f * u, 60f * u))

        // Rounded teddy ears (tucked cleanly into head contour)
        for (cx in listOf(35f, 85f)) {
            drawCircle(fur, radius = 12.5f * u, center = Offset(cx * u, 33f * u + y))
            drawCircle(ink, radius = 12.5f * u, center = Offset(cx * u, 33f * u + y), style = stroke)
            drawCircle(innerEar, radius = 6.2f * u, center = Offset(cx * u, 33.5f * u + y))
        }

        // Soft organic dumpling body (tapered shoulders, cozy round base)
        val bodyPath = Path().apply {
            moveTo(36f * u, 80f * u + y)
            cubicTo(32f * u, 97f * u + y, 40f * u, 108f * u + y, 60f * u, 108f * u + y)
            cubicTo(80f * u, 108f * u + y, 88f * u, 97f * u + y, 84f * u, 80f * u + y)
            close()
        }
        drawPath(bodyPath, fur)
        drawPath(bodyPath, ink, style = stroke)

        // Subtle lavender scarf band separating head & body
        val scarf = Path().apply {
            moveTo(41f * u, 80f * u + y)
            quadraticTo(60f * u, 87f * u + y, 79f * u, 80f * u + y)
            lineTo(77f * u, 87f * u + y)
            quadraticTo(60f * u, 93f * u + y, 43f * u, 87f * u + y)
            close()
        }
        drawPath(scarf, violet)
        drawPath(scarf, ink, style = Stroke(width = 2.1f * u, join = StrokeJoin.Round))

        // Organic chubby bear head (wider lower cheeks, soft crown)
        val headPath = Path().apply {
            moveTo(60f * u, 28f * u + y)
            cubicTo(84f * u, 28f * u + y, 95f * u, 42f * u + y, 94f * u, 59f * u + y)
            cubicTo(93f * u, 76f * u + y, 80f * u, 83f * u + y, 60f * u, 83f * u + y)
            cubicTo(40f * u, 83f * u + y, 27f * u, 76f * u + y, 26f * u, 59f * u + y)
            cubicTo(25f * u, 42f * u + y, 36f * u, 28f * u + y, 60f * u, 28f * u + y)
            close()
        }
        drawPath(headPath, fur)
        // Tiny chin shade for subtle depth
        drawOval(
            color = furShade.copy(alpha = 0.55f),
            topLeft = Offset(34f * u, 68f * u + y),
            size = Size(52f * u, 13f * u),
        )
        drawPath(headPath, ink, style = stroke)

        // Soft cream snout pad
        drawOval(
            color = Color(0xFFFFFDF9),
            topLeft = Offset(47.5f * u, 55.5f * u + y),
            size = Size(25f * u, 18.5f * u),
        )
        // Little rounded nose + gentle smile
        drawOval(
            color = ink,
            topLeft = Offset(55.8f * u, 58.2f * u + y),
            size = Size(8.4f * u, 5.4f * u),
        )
        val smile = Path().apply {
            moveTo(55.5f * u, 66.5f * u + y)
            quadraticTo(60f * u, 70.2f * u + y, 64.5f * u, 66.5f * u + y)
        }
        drawPath(smile, ink, style = Stroke(width = 2.2f * u, cap = StrokeCap.Round))

        // Rosy oval cheeks
        drawOval(blush.copy(alpha = 0.7f), Offset(33f * u, 61.5f * u + y), Size(10.5f * u, 5.8f * u))
        drawOval(blush.copy(alpha = 0.7f), Offset(76.5f * u, 61.5f * u + y), Size(10.5f * u, 5.8f * u))

        // Expressive Eyes with tiny white specular highlight!
        when (state) {
            PepoState.OFFLINE -> {
                for (x0 in listOf(42.5f, 69.5f)) {
                    val closed = Path().apply {
                        moveTo(x0 * u, 56f * u + y)
                        quadraticTo((x0 + 4f) * u, 59.5f * u + y, (x0 + 8f) * u, 56f * u + y)
                    }
                    drawPath(closed, ink, style = Stroke(2.6f * u, cap = StrokeCap.Round))
                }
            }
            PepoState.CELEBRATING -> {
                for (x0 in listOf(42.5f, 69.5f)) {
                    val happy = Path().apply {
                        moveTo(x0 * u, 57.5f * u + y)
                        quadraticTo((x0 + 4f) * u, 51.5f * u + y, (x0 + 8f) * u, 57.5f * u + y)
                    }
                    drawPath(happy, ink, style = Stroke(2.6f * u, cap = StrokeCap.Round))
                }
            }
            else -> {
                for (cx in listOf(46.5f, 73.5f)) {
                    drawCircle(ink, radius = 3.9f * u, center = Offset(cx * u, 55.5f * u + y))
                    drawCircle(Color.White, radius = 1.3f * u, center = Offset((cx - 1.2f) * u, 54.2f * u + y))
                }
            }
        }

        // Cute stubby front paws tucked gently on belly
        drawOval(fur, Offset(35f * u, 85f * u + y), Size(13f * u, 10f * u))
        drawOval(ink, Offset(35f * u, 85f * u + y), Size(13f * u, 10f * u), style = Stroke(2.4f * u))
        drawOval(fur, Offset(72f * u, 85f * u + y), Size(13f * u, 10f * u))
        drawOval(ink, Offset(72f * u, 85f * u + y), Size(13f * u, 10f * u), style = Stroke(2.4f * u))

        // Clean Corner Status Dot / Minimalist Prop (Never awkward rectangles stuck to face!)
        when (state) {
            PepoState.RECORDING -> {
                drawCircle(Color(0xFFFF6B57), radius = 10f * u, center = Offset(98f * u, 26f * u))
                drawCircle(Color.White, radius = 4f * u, center = Offset(98f * u, 26f * u))
            }
            PepoState.CELEBRATING -> {
                drawCircle(Color(0xFFF5C869), radius = 10f * u, center = Offset(98f * u, 24f * u))
                drawCircle(ink, radius = 10f * u, center = Offset(98f * u, 24f * u), style = Stroke(2f * u))
            }
            PepoState.APPROVAL -> {
                drawRoundRect(
                    color = Color(0xFFFF866E),
                    topLeft = Offset(88f * u, 16f * u),
                    size = Size(20f * u, 20f * u),
                    cornerRadius = CornerRadius(10f * u, 10f * u),
                )
                drawLine(Color.White, Offset(98f * u, 21f * u), Offset(98f * u, 27.5f * u), 2.5f * u, StrokeCap.Round)
                drawCircle(Color.White, 1.5f * u, Offset(98f * u, 31.2f * u))
            }
            PepoState.CODING -> {
                drawCircle(Color(0xFF45C882), radius = 8.5f * u, center = Offset(98f * u, 26f * u))
            }
            else -> Unit
        }
    }
}
