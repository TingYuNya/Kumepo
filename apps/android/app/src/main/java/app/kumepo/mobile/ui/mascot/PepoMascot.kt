package app.kumepo.mobile.ui.mascot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kumepo.mobile.ui.theme.LocalKumepoColors

/**
 * Pepo v3 — original, abstract geometric bear mark for Kumepo.
 *
 * Reduced to a single-colour line mark (round head, two ears, bean eyes, nose) so it reads as a
 * brand glyph rather than a cartoon illustration. Used sparingly: empty states, onboarding,
 * the Today header. A small corner dot reflects REAL system state only (never simulated).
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
    size: Dp = 40.dp,
    tint: Color = LocalKumepoColors.current.accent,
    @Suppress("UNUSED_PARAMETER") badgeBg: Color = Color.Unspecified,
) {
    val c = LocalKumepoColors.current
    val fill = tint.copy(alpha = if (c.isDark) 0.18f else 0.10f).compositeOver(c.surface)
    val stateDot: Color? = when (state) {
        PepoState.RECORDING -> c.danger
        PepoState.CODING -> c.success
        PepoState.APPROVAL -> c.warning
        PepoState.VERIFYING -> c.info
        PepoState.ORGANIZING -> c.accent
        PepoState.OFFLINE -> c.inkTertiary
        else -> null
    }
    val stroke = if (state == PepoState.OFFLINE) c.inkTertiary else tint

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Pepo · ${state.labelZh}" },
    ) {
        val u = this.size.minDimension / 48f
        val w = 2.2f * u
        val line = Stroke(width = w, cap = StrokeCap.Round)

        // Ears
        for (cx in listOf(13.5f, 34.5f)) {
            drawCircle(fill, radius = 5.5f * u, center = Offset(cx * u, 13.5f * u))
            drawCircle(stroke, radius = 5.5f * u, center = Offset(cx * u, 13.5f * u), style = line)
        }
        // Head (opaque fill hides inner ear strokes)
        drawCircle(fill, radius = 15f * u, center = Offset(24f * u, 26f * u))
        drawCircle(stroke, radius = 15f * u, center = Offset(24f * u, 26f * u), style = line)

        // Eyes
        when (state) {
            PepoState.OFFLINE -> for (x0 in listOf(17f, 27.5f)) {
                drawLine(stroke, Offset(x0 * u, 25f * u), Offset((x0 + 3.5f) * u, 25f * u), w, StrokeCap.Round)
            }
            PepoState.CELEBRATING -> for (x0 in listOf(17f, 27.5f)) {
                val p = Path().apply {
                    moveTo(x0 * u, 26f * u)
                    quadraticTo((x0 + 1.75f) * u, 22.5f * u, (x0 + 3.5f) * u, 26f * u)
                }
                drawPath(p, stroke, style = line)
            }
            else -> for (cx in listOf(18.75f, 29.25f)) {
                drawCircle(stroke, radius = 1.9f * u, center = Offset(cx * u, 25f * u))
            }
        }
        // Nose + mouth
        drawOval(stroke, topLeft = Offset(22f * u, 29.2f * u), size = Size(4f * u, 2.8f * u))
        val mouth = Path().apply {
            moveTo(21.6f * u, 33.6f * u)
            quadraticTo(24f * u, 35.4f * u, 26.4f * u, 33.6f * u)
        }
        drawPath(mouth, stroke, style = Stroke(width = 1.6f * u, cap = StrokeCap.Round))

        // Real-state indicator dot
        if (stateDot != null) {
            drawCircle(c.surface, radius = 6f * u, center = Offset(38.5f * u, 38.5f * u))
            drawCircle(stateDot, radius = 4.2f * u, center = Offset(38.5f * u, 38.5f * u))
        }
    }
}
