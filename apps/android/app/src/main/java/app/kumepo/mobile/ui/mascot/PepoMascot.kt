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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.LocalReduceMotion

/**
 * Pepo v6 — Original Duolingo-Grade Flat-Vector Bear Mascot for Kumepo
 *
 * Mirrors packages/mascot/src/index.ts exactly: warm honey-caramel mochi fur, soft peach cheeks,
 * meringue cream snout, expressive double-catchlight espresso eyes, warm apricot-coral scarf,
 * and 8 expressive runtime states with custom flat-vector props (zero purple/blue/green).
 */
enum class PepoState(val labelZh: String, val labelEn: String) {
    IDLE("待机", "Ready"),
    RECORDING("录音中", "Recording"),
    ORGANIZING("整理中", "Organizing"),
    CODING("Agent 运行中", "Running"),
    VERIFYING("验证中", "Verifying"),
    APPROVAL("等待审批", "Awaiting approval"),
    CELEBRATING("已全部完成", "All done"),
    OFFLINE("离线", "Offline"),
}

@Composable
fun PepoMascot(
    state: PepoState,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    @Suppress("UNUSED_PARAMETER") tint: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") badgeBg: Color = Color.Unspecified,
) {
    val c = LocalKumepoColors.current
    val reduceMotion = LocalReduceMotion.current
    val bob = if (!reduceMotion && (state == PepoState.IDLE || state == PepoState.CELEBRATING)) {
        val tr = rememberInfiniteTransition(label = "pepo_bob")
        val v by tr.animateFloat(
            initialValue = 0f,
            targetValue = -2.4f,
            animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Reverse),
            label = "bob_y",
        )
        v
    } else 0f

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Pepo · ${state.labelZh}" },
    ) {
        val u = this.size.minDimension / 120f
        val y = bob * u

        val fur = Color(0xFFF2C799)
        val furLight = Color(0xFFF9DDBB)
        val furDark = Color(0xFFDFA873)
        val earInner = Color(0xFFFFA494)
        val snout = Color(0xFFFFF8EF)
        val cheek = Color(0xFFFF9282)
        val ink = Color(0xFF2B1E17)
        val scarf = Color(0xFFE86A4A)
        val scarfDark = Color(0xFFC24A2B)
        val halo = if (c.isDark) Color(0xFF2C2520) else Color(0xFFFFF0E6)

        // Soft circular halo & ground shadow
        drawCircle(halo, radius = 52f * u, center = Offset(60f * u, 62f * u), alpha = 0.72f)
        drawOval(
            color = ink.copy(alpha = if (c.isDark) 0.35f else 0.10f),
            topLeft = Offset(32f * u, 106.5f * u),
            size = Size(56f * u, 9f * u),
        )

        // Rounded Teddy Ears
        drawCircle(furDark, 13.5f * u, Offset(32f * u, 30f * u + y))
        drawCircle(earInner, 7.2f * u, Offset(32.5f * u, 30.5f * u + y))
        drawCircle(furDark, 13.5f * u, Offset(88f * u, 30f * u + y))
        drawCircle(earInner, 7.2f * u, Offset(87.5f * u, 30.5f * u + y))

        // Cozy Dumpling Body + Cream Belly
        val body = Path().apply {
            moveTo(35f * u, 76f * u + y)
            cubicTo(31f * u, 95f * u + y, 39f * u, 109f * u + y, 60f * u, 109f * u + y)
            cubicTo(81f * u, 109f * u + y, 89f * u, 95f * u + y, 85f * u, 76f * u + y)
            close()
        }
        drawPath(body, fur)
        drawOval(snout.copy(alpha = 0.88f), Offset(45f * u, 85.5f * u + y), Size(30f * u, 21f * u))

        // Apricot-Coral Scarf (Tail + Collar)
        val tail = Path().apply {
            moveTo(71f * u, 80f * u + y)
            lineTo(81f * u, 96f * u + y)
            cubicTo(82f * u, 98f * u + y, 79.5f * u, 100.5f * u + y, 76.5f * u, 99.5f * u + y)
            lineTo(70f * u, 96f * u + y)
            lineTo(66f * u, 82f * u + y)
            close()
        }
        drawPath(tail, scarfDark)
        val collar = Path().apply {
            moveTo(35f * u, 74f * u + y)
            quadraticTo(60f * u, 85f * u + y, 85f * u, 74f * u + y)
            lineTo(83f * u, 84f * u + y)
            quadraticTo(60f * u, 94f * u + y, 37f * u, 84f * u + y)
            close()
        }
        drawPath(collar, scarf)

        // Crown Tuft & Chubby Organic Head (Pure flat vector — no ugly wireframe outline!)
        val tuft = Path().apply {
            moveTo(55f * u, 22f * u + y)
            quadraticTo(59f * u, 15f * u + y, 64f * u, 21f * u + y)
            quadraticTo(67f * u, 17f * u + y, 69f * u, 22f * u + y)
            close()
        }
        drawPath(tuft, fur)

        val head = Path().apply {
            moveTo(60f * u, 22f * u + y)
            cubicTo(87f * u, 22f * u + y, 99f * u, 36f * u + y, 98f * u, 55f * u + y)
            cubicTo(97f * u, 73f * u + y, 83f * u, 82f * u + y, 60f * u, 82f * u + y)
            cubicTo(37f * u, 82f * u + y, 23f * u, 73f * u + y, 22f * u, 55f * u + y)
            cubicTo(21f * u, 36f * u + y, 33f * u, 22f * u + y, 60f * u, 22f * u + y)
            close()
        }
        drawPath(head, fur)
        drawOval(furLight.copy(alpha = 0.65f), Offset(34f * u, 25.5f * u + y), Size(42f * u, 15f * u))

        // Soft Peach Cheeks
        drawOval(cheek.copy(alpha = 0.58f), Offset(25.9f * u, 56.2f * u + y), Size(15.2f * u, 9.6f * u))
        drawOval(cheek.copy(alpha = 0.58f), Offset(78.9f * u, 56.2f * u + y), Size(15.2f * u, 9.6f * u))

        // Cream Snout + Rounded Button Nose
        drawOval(snout, Offset(45f * u, 52f * u + y), Size(30f * u, 23f * u))
        val nose = Path().apply {
            moveTo(55.2f * u, 57.6f * u + y)
            cubicTo(55.2f * u, 55.6f * u + y, 64.8f * u, 55.6f * u + y, 64.8f * u, 57.6f * u + y)
            cubicTo(64.8f * u, 60.4f * u + y, 62f * u, 62.5f * u + y, 60f * u, 62.5f * u + y)
            cubicTo(58f * u, 62.5f * u + y, 55.2f * u, 60.4f * u + y, 55.2f * u, 57.6f * u + y)
            close()
        }
        drawPath(nose, ink)
        drawOval(Color.White.copy(alpha = 0.45f), Offset(56.7f * u, 56.5f * u + y), Size(3.4f * u, 1.9f * u))

        // Expressive Eyes & Mouth per real runtime state
        when (state) {
            PepoState.OFFLINE -> {
                for (x0 in listOf(38f, 71f)) {
                    val p = Path().apply {
                        moveTo(x0 * u, 52f * u + y)
                        quadraticTo((x0 + 5.5f) * u, 56.5f * u + y, (x0 + 11f) * u, 52f * u + y)
                    }
                    drawPath(p, ink, style = Stroke(3.2f * u, cap = StrokeCap.Round))
                }
                val sm = Path().apply {
                    moveTo(56f * u, 66.8f * u + y)
                    quadraticTo(60f * u, 69.2f * u + y, 64f * u, 66.8f * u + y)
                }
                drawPath(sm, ink, style = Stroke(2.2f * u, cap = StrokeCap.Round))
            }
            PepoState.CELEBRATING -> {
                for (x0 in listOf(38f, 71f)) {
                    val p = Path().apply {
                        moveTo(x0 * u, 53f * u + y)
                        quadraticTo((x0 + 5.5f) * u, 46.5f * u + y, (x0 + 11f) * u, 53f * u + y)
                    }
                    drawPath(p, ink, style = Stroke(3.4f * u, cap = StrokeCap.Round))
                }
                val grin = Path().apply {
                    moveTo(53.5f * u, 65f * u + y)
                    quadraticTo(60f * u, 73.5f * u + y, 66.5f * u, 65f * u + y)
                    close()
                }
                drawPath(grin, Color(0xFFE86272))
                drawPath(grin, ink, style = Stroke(2.1f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            PepoState.RECORDING -> {
                for (cx in listOf(43.5f, 76.5f)) {
                    drawOval(ink, Offset((cx - 5.5f) * u, 44.8f * u + y), Size(11f * u, 12.4f * u))
                    drawCircle(Color.White, 2.2f * u, Offset((cx - 1.8f) * u, 48.8f * u + y))
                    drawCircle(Color.White.copy(alpha = 0.85f), 1.0f * u, Offset((cx + 1.8f) * u, 53.1f * u + y))
                }
                drawOval(Color(0xFFE86272), Offset(55.8f * u, 64.2f * u + y), Size(8.4f * u, 7.6f * u))
                drawOval(ink, Offset(55.8f * u, 64.2f * u + y), Size(8.4f * u, 7.6f * u), style = Stroke(2f * u))
            }
            else -> {
                for (cx in listOf(43.5f, 76.5f)) {
                    drawOval(ink, Offset((cx - 5.2f) * u, 45.7f * u + y), Size(10.4f * u, 11.6f * u))
                    drawCircle(Color.White, 2.0f * u, Offset((cx - 1.7f) * u, 49.4f * u + y))
                    drawCircle(Color.White.copy(alpha = 0.85f), 0.95f * u, Offset((cx + 1.7f) * u, 53.4f * u + y))
                }
                val wSmile = Path().apply {
                    moveTo(53.5f * u, 65.8f * u + y)
                    quadraticTo(56.8f * u, 69.5f * u + y, 60f * u, 66f * u + y)
                    quadraticTo(63.2f * u, 69.5f * u + y, 66.5f * u, 65.8f * u + y)
                }
                drawPath(wSmile, ink, style = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        // Paws
        if (state == PepoState.CELEBRATING) {
            rotate(-38f, Offset(28f * u, 78f * u + y)) {
                drawOval(furDark, Offset(19f * u, 71f * u + y), Size(18f * u, 14f * u))
            }
            rotate(38f, Offset(92f * u, 78f * u + y)) {
                drawOval(furDark, Offset(83f * u, 71f * u + y), Size(18f * u, 14f * u))
            }
        } else if (state != PepoState.CODING) {
            rotate(-18f, Offset(36f * u, 92f * u + y)) {
                drawOval(furDark, Offset(27.5f * u, 85.5f * u + y), Size(17f * u, 13f * u))
            }
            rotate(18f, Offset(84f * u, 92f * u + y)) {
                drawOval(furDark, Offset(75.5f * u, 85.5f * u + y), Size(17f * u, 13f * u))
            }
        }

        // Expressive Flat-Vector State Props (zero purple/blue/green!)
        when (state) {
            PepoState.RECORDING -> {
                drawRoundRect(Color(0xFFFF6F59), Offset(82f * u, 75f * u + y), Size(12f * u, 19f * u), CornerRadius(6f * u, 6f * u))
                val cradle = Path().apply {
                    moveTo(80f * u, 87f * u + y)
                    cubicTo(80f * u, 95f * u + y, 96f * u, 95f * u + y, 96f * u, 87f * u + y)
                }
                drawPath(cradle, ink, style = Stroke(2.4f * u, cap = StrokeCap.Round))
                drawLine(ink, Offset(88f * u, 95f * u + y), Offset(88f * u, 103f * u + y), 2.6f * u, StrokeCap.Round)
                drawLine(ink, Offset(83f * u, 103f * u + y), Offset(93f * u, 103f * u + y), 2.6f * u, StrokeCap.Round)
                val arc = Path().apply {
                    moveTo(100f * u, 77f * u + y)
                    quadraticTo(106f * u, 83f * u + y, 100f * u, 89f * u + y)
                }
                drawPath(arc, Color(0xFFFF6F59), style = Stroke(2.6f * u, cap = StrokeCap.Round))
            }
            PepoState.ORGANIZING -> {
                drawCircle(Color(0xFFFFD447), 10.5f * u, Offset(99f * u, 24f * u + y))
                drawCircle(Color(0xFFFFF7CC), 3f * u, Offset(96.5f * u, 21f * u + y))
                drawRoundRect(Color(0xFFC9986E), Offset(95.2f * u, 33.5f * u + y), Size(7.6f * u, 4.2f * u), CornerRadius(1.6f * u, 1.6f * u))
            }
            PepoState.CODING -> {
                drawCircle(ink, 9.2f * u, Offset(43.5f * u, 51.5f * u + y), style = Stroke(2.4f * u))
                drawCircle(ink, 9.2f * u, Offset(76.5f * u, 51.5f * u + y), style = Stroke(2.4f * u))
                drawLine(ink, Offset(52.7f * u, 51.5f * u + y), Offset(67.3f * u, 51.5f * u + y), 2.4f * u)
                drawRoundRect(Color(0xFF2B231E), Offset(33f * u, 86f * u + y), Size(54f * u, 24f * u), CornerRadius(6f * u, 6f * u))
                drawRoundRect(Color(0xFF1C1714), Offset(36.5f * u, 89.5f * u + y), Size(47f * u, 17f * u), CornerRadius(3.5f * u, 3.5f * u))
                val prompt = Path().apply {
                    moveTo(43f * u, 95f * u + y); lineTo(47.5f * u, 98f * u + y); lineTo(43f * u, 101f * u + y)
                }
                drawPath(prompt, Color(0xFFFFD466), style = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(Color(0xFFFF9470), Offset(51f * u, 101f * u + y), Offset(59f * u, 101f * u + y), 2.4f * u, StrokeCap.Round)
            }
            PepoState.VERIFYING -> {
                drawCircle(Color(0xFFFFF5D6).copy(alpha = 0.6f), 13.5f * u, Offset(84f * u, 56f * u + y))
                drawCircle(Color(0xFFE8A938), 13.5f * u, Offset(84f * u, 56f * u + y), style = Stroke(3.8f * u))
                drawLine(Color(0xFFC98A22), Offset(93.5f * u, 66f * u + y), Offset(104f * u, 77f * u + y), 5.2f * u, StrokeCap.Round)
            }
            PepoState.APPROVAL -> {
                drawRoundRect(Color(0xFFFFF7EE), Offset(74f * u, 68f * u + y), Size(31f * u, 38f * u), CornerRadius(7f * u, 7f * u))
                drawRoundRect(Color(0xFFE0A56B), Offset(74f * u, 68f * u + y), Size(31f * u, 38f * u), CornerRadius(7f * u, 7f * u), style = Stroke(2.4f * u))
                drawRoundRect(Color(0xFFE0864F), Offset(83f * u, 64f * u + y), Size(13f * u, 6.5f * u), CornerRadius(3f * u, 3f * u))
                drawCircle(Color(0xFFF5A623), 7.5f * u, Offset(102f * u, 70f * u + y))
                drawLine(Color.White, Offset(102f * u, 66.2f * u + y), Offset(102f * u, 70.8f * u + y), 2.2f * u, StrokeCap.Round)
                drawCircle(Color.White, 1.2f * u, Offset(102f * u, 73.8f * u + y))
            }
            PepoState.CELEBRATING -> {
                drawCircle(Color(0xFFFFD039), 4.6f * u, Offset(18f * u, 28f * u + y))
                drawCircle(Color(0xFFFF758F), 4.6f * u, Offset(101f * u, 24f * u + y))
                drawCircle(Color(0xFFFF9470), 3.8f * u, Offset(105f * u, 46f * u + y))
                drawCircle(Color(0xFFF5B841), 3.4f * u, Offset(14f * u, 48f * u + y))
            }
            PepoState.OFFLINE -> {
                val z1 = Path().apply {
                    moveTo(90f * u, 34f * u); lineTo(99f * u, 34f * u); lineTo(90f * u, 42f * u); lineTo(99f * u, 42f * u)
                }
                val z2 = Path().apply {
                    moveTo(101f * u, 20f * u); lineTo(112f * u, 20f * u); lineTo(101f * u, 30f * u); lineTo(112f * u, 30f * u)
                }
                drawPath(z1, Color(0xFFC9986E), style = Stroke(2.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(z2, Color(0xFFC9986E), style = Stroke(3f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            else -> Unit
        }
    }
}
