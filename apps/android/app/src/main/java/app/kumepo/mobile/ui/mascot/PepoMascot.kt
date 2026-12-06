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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kumepo.mobile.ui.theme.LocalReduceMotion

/**
 * Pepo — Original 2D Abstract Bear Mascot for Kumepo (Section 16.2)
 * Driven strictly by real runtime operational state; respects Reduce Motion.
 */
enum class PepoState(val labelZh: String, val labelEn: String) {
    IDLE("待机中", "Ready"),
    RECORDING("录音中", "Recording"),
    ORGANIZING("整理灵感", "Organizing"),
    CODING("Agent 开发中", "Coding"),
    VERIFYING("复现验证中", "Verifying"),
    APPROVAL("等待审批", "Awaiting Approval"),
    CELEBRATING("已完成", "Completed"),
    OFFLINE("离线休眠", "Offline"),
}

@Composable
fun PepoMascot(
    state: PepoState,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    furColor: Color = Color(0xFFF5E6D3),
    innerEarColor: Color = Color(0xFFF5C7B3),
) {
    val reduceMotion = LocalReduceMotion.current
    val bobOffset = if (!reduceMotion && (state == PepoState.IDLE || state == PepoState.CELEBRATING)) {
        val transition = rememberInfiniteTransition(label = "pepo_bob")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = -4f,
            animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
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
        val stroke = Stroke(width = 3f * u, cap = StrokeCap.Round)
        val ink = Color(0xFF2E2B39)
        val snoutFill = Color(0xFFFFFDF9)
        val blushFill = Color(0xFFF5C7B3)
        val yShift = bobOffset * u

        // Ears
        drawCircle(furColor, radius = 12f * u, center = Offset(34f * u, 33f * u + yShift))
        drawCircle(ink, radius = 12f * u, center = Offset(34f * u, 33f * u + yShift), style = stroke)
        drawCircle(innerEarColor, radius = 6f * u, center = Offset(34f * u, 33f * u + yShift))

        drawCircle(furColor, radius = 12f * u, center = Offset(86f * u, 33f * u + yShift))
        drawCircle(ink, radius = 12f * u, center = Offset(86f * u, 33f * u + yShift), style = stroke)
        drawCircle(innerEarColor, radius = 6f * u, center = Offset(86f * u, 33f * u + yShift))

        // Plump mochi body
        drawRoundRect(
            color = furColor,
            topLeft = Offset(34f * u, 72f * u + yShift),
            size = Size(52f * u, 34f * u),
            cornerRadius = CornerRadius(18f * u, 18f * u),
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(34f * u, 72f * u + yShift),
            size = Size(52f * u, 34f * u),
            cornerRadius = CornerRadius(18f * u, 18f * u),
            style = stroke,
        )

        // Big squishy rounded head
        drawRoundRect(
            color = furColor,
            topLeft = Offset(26f * u, 29f * u + yShift),
            size = Size(68f * u, 54f * u),
            cornerRadius = CornerRadius(27f * u, 27f * u),
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(26f * u, 29f * u + yShift),
            size = Size(68f * u, 54f * u),
            cornerRadius = CornerRadius(27f * u, 27f * u),
            style = stroke,
        )

        // Snout, nose & gentle smile
        drawOval(
            color = snoutFill,
            topLeft = Offset(47f * u, 54.5f * u + yShift),
            size = Size(26f * u, 19f * u),
        )
        drawOval(
            color = ink,
            topLeft = Offset(47f * u, 54.5f * u + yShift),
            size = Size(26f * u, 19f * u),
            style = Stroke(width = 2.2f * u),
        )
        drawOval(
            color = ink,
            topLeft = Offset(55.8f * u, 57.7f * u + yShift),
            size = Size(8.4f * u, 5.6f * u),
        )
        val smilePath = Path().apply {
            moveTo(56.5f * u, 66.5f * u + yShift)
            quadraticTo(60f * u, 69.8f * u + yShift, 63.5f * u, 66.5f * u + yShift)
        }
        drawPath(smilePath, ink, style = Stroke(width = 2.1f * u, cap = StrokeCap.Round))

        // Blush cheeks
        drawOval(
            color = blushFill.copy(alpha = 0.8f),
            topLeft = Offset(32.5f * u, 59.8f * u + yShift),
            size = Size(11f * u, 6.4f * u),
        )
        drawOval(
            color = blushFill.copy(alpha = 0.8f),
            topLeft = Offset(76.5f * u, 59.8f * u + yShift),
            size = Size(11f * u, 6.4f * u),
        )

        // Eyes driven by real state
        when (state) {
            PepoState.OFFLINE -> {
                drawLine(ink, Offset(43f * u, 56f * u + yShift), Offset(51f * u, 56f * u + yShift), 2.8f * u, StrokeCap.Round)
                drawLine(ink, Offset(69f * u, 56f * u + yShift), Offset(77f * u, 56f * u + yShift), 2.8f * u, StrokeCap.Round)
            }
            PepoState.CELEBRATING -> {
                val leftArc = Path().apply {
                    moveTo(43f * u, 57f * u + yShift)
                    quadraticTo(47f * u, 51f * u + yShift, 51f * u, 57f * u + yShift)
                }
                val rightArc = Path().apply {
                    moveTo(69f * u, 57f * u + yShift)
                    quadraticTo(73f * u, 51f * u + yShift, 77f * u, 57f * u + yShift)
                }
                drawPath(leftArc, ink, style = Stroke(2.6f * u, cap = StrokeCap.Round))
                drawPath(rightArc, ink, style = Stroke(2.6f * u, cap = StrokeCap.Round))
            }
            else -> {
                drawCircle(ink, radius = 3.5f * u, center = Offset(47f * u, 56f * u + yShift))
                drawCircle(ink, radius = 3.5f * u, center = Offset(73f * u, 56f * u + yShift))
            }
        }

        // State props
        when (state) {
            PepoState.RECORDING -> {
                drawCircle(Color(0xFFF5C7B3).copy(alpha = 0.5f), 14f * u, Offset(96f * u, 76f * u))
                drawRoundRect(
                    Color(0xFF6B50B0),
                    Offset(90f * u, 66f * u),
                    Size(12f * u, 18f * u),
                    CornerRadius(6f * u, 6f * u),
                )
            }
            PepoState.ORGANIZING -> {
                drawRoundRect(
                    Color(0xFFF7E5A5),
                    Offset(82f * u, 70f * u),
                    Size(24f * u, 22f * u),
                    CornerRadius(5f * u, 5f * u),
                )
            }
            PepoState.CODING -> {
                drawRoundRect(
                    Color(0xFFA8D5EF),
                    Offset(34f * u, 92f * u),
                    Size(52f * u, 16f * u),
                    CornerRadius(6f * u, 6f * u),
                )
            }
            PepoState.VERIFYING -> {
                drawCircle(Color(0xFFA8D5EF).copy(alpha = 0.7f), 11f * u, Offset(93f * u, 76f * u))
                drawCircle(ink, 11f * u, Offset(93f * u, 76f * u), style = Stroke(2.5f * u))
                drawLine(ink, Offset(101f * u, 84f * u), Offset(109f * u, 93f * u), 3.5f * u, StrokeCap.Round)
            }
            PepoState.APPROVAL -> {
                drawRoundRect(Color.White, Offset(83f * u, 67f * u), Size(23f * u, 27f * u), CornerRadius(5f * u, 5f * u))
                drawRoundRect(ink, Offset(83f * u, 67f * u), Size(23f * u, 27f * u), CornerRadius(5f * u, 5f * u), style = Stroke(2.4f * u))
            }
            PepoState.CELEBRATING -> {
                drawCircle(Color(0xFFF7E5A5), 10f * u, Offset(95f * u, 68f * u + yShift))
            }
            else -> Unit
        }
    }
}
