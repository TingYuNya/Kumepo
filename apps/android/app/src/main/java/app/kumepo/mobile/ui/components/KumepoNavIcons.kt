package app.kumepo.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kumepo.mobile.ui.theme.LocalKumepoColors

/**
 * Kumepo v7 — Independently hand-crafted flat-vector navigation & semi-arc icons.
 * 1:1 geometric mirror of packages/mascot/assets/icons/ SVG files on a 32x32 coordinate grid.
 * Strictly zero purple, zero blue, zero green.
 */
enum class KumepoNavIconKind {
    PLAN,
    AGENT,
    ME,
    PLUS,
    ARC_TEXT,
    ARC_VOICE,
    ARC_SCREENSHOT,
}

private val PEPO_ME_SILHOUETTE: Path by lazy {
    PathParser().parsePathString(
        "M303 821 C323 721 365 639 433 573 C414 550 411 527 420 505 C431 474 457 450 489 450 C520 450 543 466 559 489 C621 460 692 443 768 443 C844 443 916 460 978 489 C996 463 1018 450 1045 450 C1086 450 1119 481 1120 522 C1120 542 1113 558 1102 572 C1188 658 1240 763 1238 895 C1268 907 1288 936 1289 969 C1289 1014 1254 1048 1209 1048 L1122 1048 C1107 1075 1085 1090 1053 1090 L657 1091 C541 1092 437 1088 381 1077 C297 1063 247 1008 247 936 C247 886 270 847 303 821 Z",
    ).toPath()
}

@Composable
fun KumepoNavIcon(
    kind: KumepoNavIconKind,
    active: Boolean = true,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val dark = c.isDark

    val primary = if (active) {
        if (dark) Color(0xFFFF9470) else Color(0xFFE46442)
    } else {
        if (dark) Color(0xFF9C8E84) else Color(0xFF8B7D73)
    }
    val primaryStrong = if (active) {
        if (dark) Color(0xFFFFB296) else Color(0xFFC24A2B)
    } else {
        if (dark) Color(0xFF7A6E65) else Color(0xFF6D6057)
    }
    val softFill = if (active) {
        if (dark) Color(0xFF3F261D) else Color(0xFFFFF2EA)
    } else {
        if (dark) Color(0xFF332C27) else Color(0xFFEFE6DD)
    }
    val honey = if (active) {
        if (dark) Color(0xFFFFD66B) else Color(0xFFF5B832)
    } else {
        if (dark) Color(0xFF8A7D73) else Color(0xFFB9AAA0)
    }
    val honeySoft = if (active) {
        if (dark) Color(0xFF4A3A1A) else Color(0xFFFFF3CD)
    } else {
        if (dark) Color(0xFF3A332D) else Color(0xFFF3ECE4)
    }
    val ink = if (dark) Color(0xFF241914) else Color(0xFF2B1E17)
    val cream = if (dark) Color(0xFFFFF6EE) else Color(0xFFFFFFFF)
    val fur = if (active) {
        if (dark) Color(0xFFF4C99C) else Color(0xFFF0BE8A)
    } else {
        if (dark) Color(0xFF9C8E84) else Color(0xFF8B7D73)
    }
    val furShade = if (active) {
        if (dark) Color(0xFFDDA56F) else Color(0xFFDC9F66)
    } else {
        if (dark) Color(0xFF7F736A) else Color(0xFF75685F)
    }
    val cheek = if (active) Color(0xFFFF8B7B) else Color.Transparent
    val earInner = if (active) Color(0xFFFFA392) else softFill

    Canvas(modifier = modifier.size(size)) {
        val u = this.size.minDimension / 32f

        when (kind) {
            KumepoNavIconKind.PLAN -> {
                // Twin top binder rings
                drawRoundRect(primaryStrong, Offset(9.2f * u, 2.8f * u), Size(3.4f * u, 6.8f * u), CornerRadius(1.7f * u))
                drawRoundRect(primaryStrong, Offset(19.4f * u, 2.8f * u), Size(3.4f * u, 6.8f * u), CornerRadius(1.7f * u))
                // Rounded planner body
                drawRoundRect(primary, Offset(4f * u, 6.2f * u), Size(24f * u, 22.3f * u), CornerRadius(6.2f * u))
                // Inner cream page
                drawRoundRect(softFill, Offset(6.3f * u, 12.2f * u), Size(19.4f * u, 14f * u), CornerRadius(4f * u))
                // Bold rounded checkmark
                val check = Path().apply {
                    moveTo(9.6f * u, 19.2f * u)
                    lineTo(12.2f * u, 21.8f * u)
                    lineTo(16.8f * u, 16.4f * u)
                }
                drawPath(
                    check,
                    color = primaryStrong,
                    style = Stroke(width = 2.7f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                // Checklist bars
                drawRoundRect(primary.copy(alpha = 0.85f), Offset(18.6f * u, 16.5f * u), Size(4.8f * u, 2.4f * u), CornerRadius(1.2f * u))
                drawRoundRect(primary.copy(alpha = 0.55f), Offset(18.6f * u, 20.3f * u), Size(3.6f * u, 2.4f * u), CornerRadius(1.2f * u))
                // Honey inspiration sparkle
                val star = Path().apply {
                    moveTo(26.5f * u, 2.5f * u)
                    lineTo(27.3f * u, 4.7f * u)
                    lineTo(29.5f * u, 5.5f * u)
                    lineTo(27.3f * u, 6.3f * u)
                    lineTo(26.5f * u, 8.5f * u)
                    lineTo(25.7f * u, 6.3f * u)
                    lineTo(23.5f * u, 5.5f * u)
                    lineTo(25.7f * u, 4.7f * u)
                    close()
                }
                drawPath(star, color = honey)
            }

            KumepoNavIconKind.AGENT -> {
                // Top antenna & honey spark
                drawRoundRect(primaryStrong, Offset(14.7f * u, 5.6f * u), Size(2.6f * u, 3.6f * u), CornerRadius(1.3f * u))
                drawCircle(honey, radius = 2.6f * u, center = Offset(16f * u, 4.4f * u))
                // Side ear pods
                drawRoundRect(primaryStrong, Offset(2f * u, 14.2f * u), Size(3.2f * u, 7.4f * u), CornerRadius(1.6f * u))
                drawRoundRect(primaryStrong, Offset(26.8f * u, 14.2f * u), Size(3.2f * u, 7.4f * u), CornerRadius(1.6f * u))
                // Plump rounded head
                drawRoundRect(primary, Offset(4.5f * u, 8.6f * u), Size(23f * u, 19.2f * u), CornerRadius(8f * u))
                // Dark visor
                drawRoundRect(if (active) ink else softFill, Offset(7.6f * u, 12.8f * u), Size(16.8f * u, 10.4f * u), CornerRadius(4.6f * u))
                // Glowing >_ prompt eyes
                val chev = Path().apply {
                    moveTo(11.2f * u, 15.8f * u)
                    lineTo(14.1f * u, 18f * u)
                    lineTo(11.2f * u, 20.2f * u)
                }
                drawPath(
                    chev,
                    color = if (active) honey else primaryStrong,
                    style = Stroke(width = 2.3f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawRoundRect(if (active) cream else primaryStrong, Offset(16.4f * u, 18.8f * u), Size(4.6f * u, 2.2f * u), CornerRadius(1.1f * u))
            }

            KumepoNavIconKind.ME -> {
                // Faithful miniature of the user's official Pepo V2 hibernating bear
                val bodyColor = if (active) {
                    if (dark) Color(0xFFFEF6F0) else Color(0xFFDD7554)
                } else {
                    primary
                }
                val featureColor = if (active) {
                    if (dark) Color(0xFF311A15) else Color(0xFFFEF6F0)
                } else {
                    softFill
                }
                val cheekTint = if (dark) Color(0xFFFAB090) else Color(0xFFFFD5C2)
                withTransform({
                    translate(left = -3.4f * u, top = -1.4f * u)
                    scale(scaleX = 0.0252f * u, scaleY = 0.0252f * u, pivot = Offset.Zero)
                }) {
                    drawPath(PEPO_ME_SILHOUETTE, bodyColor)
                    if (active) {
                        drawOval(cheekTint, Offset(375.5f - 64f, 927f - 35f), Size(128f, 70f))
                        drawOval(cheekTint, Offset(818f - 64f, 927f - 35f), Size(128f, 70f))
                    }
                    drawLine(featureColor, Offset(405f, 872f), Offset(496f, 864f), strokeWidth = 58f, cap = StrokeCap.Round)
                    drawLine(featureColor, Offset(696f, 864f), Offset(786f, 872f), strokeWidth = 58f, cap = StrokeCap.Round)
                    drawOval(featureColor, Offset(583f - 34f, 889f - 24f), Size(68f, 48f))
                }
            }

            KumepoNavIconKind.PLUS -> {
                val strokeColor = if (dark) ink else Color.White
                drawLine(strokeColor, Offset(16f * u, 7.5f * u), Offset(16f * u, 24.5f * u), strokeWidth = 3.8f * u, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(7.5f * u, 16f * u), Offset(24.5f * u, 16f * u), strokeWidth = 3.8f * u, cap = StrokeCap.Round)
            }

            KumepoNavIconKind.ARC_TEXT -> {
                // Memo paper card
                drawRoundRect(softFill, Offset(4.5f * u, 4f * u), Size(18.5f * u, 23.5f * u), CornerRadius(5f * u))
                drawRoundRect(
                    primary,
                    Offset(4.5f * u, 4f * u),
                    Size(18.5f * u, 23.5f * u),
                    CornerRadius(5f * u),
                    style = Stroke(width = 2f * u),
                )
                // Honey folded corner
                val corner = Path().apply {
                    moveTo(17f * u, 4f * u)
                    lineTo(18.5f * u, 4f * u)
                    arcTo(Rect(14f * u, 4f * u, 23f * u, 13f * u), -90f, 90f, false)
                    lineTo(23f * u, 10f * u)
                    lineTo(19f * u, 10f * u)
                    arcTo(Rect(17f * u, 6f * u, 21f * u, 10f * u), 90f, 90f, false)
                    close()
                }
                drawPath(corner, color = honey)
                // Text lines
                drawRoundRect(primary, Offset(8.5f * u, 11f * u), Size(9.5f * u, 2.4f * u), CornerRadius(1.2f * u))
                drawRoundRect(primary.copy(alpha = 0.65f), Offset(8.5f * u, 15.8f * u), Size(7.5f * u, 2.4f * u), CornerRadius(1.2f * u))
                drawRoundRect(primary.copy(alpha = 0.45f), Offset(8.5f * u, 20.6f * u), Size(5.5f * u, 2.4f * u), CornerRadius(1.2f * u))
                // Tilted warm pen
                withTransform({
                    translate(left = 21.5f * u, top = 21.5f * u)
                    rotate(degrees = -42f, pivot = Offset.Zero)
                }) {
                    drawRoundRect(primaryStrong, Offset(-3f * u, -6.5f * u), Size(6f * u, 11.5f * u), CornerRadius(2.5f * u))
                    val tip = Path().apply {
                        moveTo(-2.2f * u, 5f * u)
                        lineTo(0f, 8.5f * u)
                        lineTo(2.2f * u, 5f * u)
                        close()
                    }
                    drawPath(tip, color = honey)
                }
            }

            KumepoNavIconKind.ARC_VOICE -> {
                // Studio mic capsule
                drawRoundRect(primary, Offset(9.8f * u, 4f * u), Size(9.8f * u, 14.6f * u), CornerRadius(4.9f * u))
                drawRoundRect(cream.copy(alpha = 0.45f), Offset(12.2f * u, 6.6f * u), Size(2.4f * u, 5.5f * u), CornerRadius(1.2f * u))
                // U-cradle
                val cradle = Path().apply {
                    moveTo(7.2f * u, 13.8f * u)
                    cubicTo(7.2f * u, 19.2f * u, 10.5f * u, 22.4f * u, 14.7f * u, 22.4f * u)
                    cubicTo(18.9f * u, 22.4f * u, 22.2f * u, 19.2f * u, 22.2f * u, 13.8f * u)
                }
                drawPath(cradle, color = primaryStrong, style = Stroke(width = 2.6f * u, cap = StrokeCap.Round))
                drawLine(primaryStrong, Offset(14.7f * u, 22.4f * u), Offset(14.7f * u, 27.2f * u), strokeWidth = 2.6f * u, cap = StrokeCap.Round)
                drawLine(primaryStrong, Offset(10.6f * u, 27.2f * u), Offset(18.8f * u, 27.2f * u), strokeWidth = 2.6f * u, cap = StrokeCap.Round)
                // Live sound wave arcs
                val wave1 = Path().apply {
                    moveTo(24.2f * u, 9.2f * u)
                    cubicTo(25.9f * u, 11f * u, 25.9f * u, 14.2f * u, 24.2f * u, 16f * u)
                }
                val wave2 = Path().apply {
                    moveTo(27.3f * u, 6.8f * u)
                    cubicTo(30f * u, 9.8f * u, 30f * u, 15.4f * u, 27.3f * u, 18.4f * u)
                }
                drawPath(wave1, color = honey, style = Stroke(width = 2.4f * u, cap = StrokeCap.Round))
                drawPath(wave2, color = honey.copy(alpha = 0.78f), style = Stroke(width = 2.4f * u, cap = StrokeCap.Round))
            }

            KumepoNavIconKind.ARC_SCREENSHOT -> {
                val cornerStroke = Stroke(width = 2.1f * u, cap = StrokeCap.Round)
                // 4 symmetrical viewfinder L-corners
                val tl = Path().apply {
                    moveTo(2.6f * u, 8.4f * u)
                    lineTo(2.6f * u, 5.6f * u)
                    arcTo(Rect(2.6f * u, 2.6f * u, 8.6f * u, 8.6f * u), 180f, 90f, false)
                    lineTo(8.4f * u, 2.6f * u)
                }
                val tr = Path().apply {
                    moveTo(23.6f * u, 2.6f * u)
                    lineTo(26.4f * u, 2.6f * u)
                    arcTo(Rect(23.4f * u, 2.6f * u, 29.4f * u, 8.6f * u), -90f, 90f, false)
                    lineTo(29.4f * u, 8.4f * u)
                }
                val bl = Path().apply {
                    moveTo(2.6f * u, 23.6f * u)
                    lineTo(2.6f * u, 26.4f * u)
                    arcTo(Rect(2.6f * u, 23.4f * u, 8.6f * u, 29.4f * u), 180f, -90f, false)
                    lineTo(8.4f * u, 29.4f * u)
                }
                val br = Path().apply {
                    moveTo(29.4f * u, 23.6f * u)
                    lineTo(29.4f * u, 26.4f * u)
                    arcTo(Rect(23.4f * u, 23.4f * u, 29.4f * u, 29.4f * u), 0f, 90f, false)
                    lineTo(23.6f * u, 29.4f * u)
                }
                drawPath(tl, primaryStrong, style = cornerStroke)
                drawPath(tr, primaryStrong, style = cornerStroke)
                drawPath(bl, primaryStrong, style = cornerStroke)
                drawPath(br, primaryStrong, style = cornerStroke)

                // Rounded photo frame
                drawRoundRect(honeySoft, Offset(6f * u, 7f * u), Size(20f * u, 18f * u), CornerRadius(4.2f * u))
                // Honey sun
                drawCircle(honey, radius = 2.3f * u, center = Offset(11.6f * u, 12.4f * u))
                // Layered warm mountains
                val hill1 = Path().apply {
                    moveTo(7.3f * u, 23.8f * u)
                    lineTo(12.9f * u, 17.2f * u)
                    quadraticTo(14.1f * u, 15.8f * u, 15.3f * u, 17.2f * u)
                    lineTo(19.6f * u, 22.2f * u)
                    lineTo(20.6f * u, 23.8f * u)
                    close()
                }
                val hill2 = Path().apply {
                    moveTo(14.2f * u, 23.8f * u)
                    lineTo(19.2f * u, 15.9f * u)
                    quadraticTo(20.4f * u, 14.3f * u, 21.7f * u, 15.9f * u)
                    lineTo(24.8f * u, 21.2f * u)
                    lineTo(24.8f * u, 23.8f * u)
                    close()
                }
                drawPath(hill1, furShade)
                drawPath(hill2, primary)
                drawRoundRect(
                    primary,
                    Offset(6f * u, 7f * u),
                    Size(20f * u, 18f * u),
                    CornerRadius(4.2f * u),
                    style = Stroke(width = 1.9f * u),
                )
            }
        }
    }
}
