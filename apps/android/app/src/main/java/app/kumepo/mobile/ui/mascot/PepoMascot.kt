package app.kumepo.mobile.ui.mascot

import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.LocalReduceMotion

enum class PepoState(val label: String) {
    IDLE("待机中"),
    RECORDING("正在录音"),
    ORGANIZING("整理灵感"),
    CODING("Agent 开发中"),
    VERIFYING("复现验证中"),
    APPROVAL("等待审批"),
    CELEBRATING("已完成"),
    OFFLINE("离线休眠"),
}

/**
 * Exact parsed Path cache from the user's official Kumepo Pepo V2.0 SVGs (0 0 1536 1536).
 * Preserves every Bezier curve verbatim without distortion.
 */
private object PepoV2Paths {
    private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

    val silhouette = parse(
        "M303 821 C323 721 365 639 433 573 C414 550 411 527 420 505 C431 474 457 450 489 450 C520 450 543 466 559 489 C621 460 692 443 768 443 C844 443 916 460 978 489 C996 463 1018 450 1045 450 C1086 450 1119 481 1120 522 C1120 542 1113 558 1102 572 C1188 658 1240 763 1238 895 C1268 907 1288 936 1289 969 C1289 1014 1254 1048 1209 1048 L1122 1048 C1107 1075 1085 1090 1053 1090 L657 1091 C541 1092 437 1088 381 1077 C297 1063 247 1008 247 936 C247 886 270 847 303 821 Z",
    )
    val nose = parse(
        "M582 873 C597 873 608 878 608 888 C608 897 595 906 583 906 C571 906 558 897 558 888 C558 878 569 873 582 873 Z",
    )
    val sleepEyes = parse("M417 872 L488 866 M703 866 L775 872")
    val happyEyes = parse("M418 879 Q453 839 487 879 M703 879 Q739 839 774 879")
    val focusEyes = parse("M420 862 L485 874 M705 874 L770 862")
    val waitingEyes = parse("M425 861 Q451 881 483 862 M708 862 Q739 881 769 861")

    // 03-idea sparkles
    val ideaSpark1 = parse("M1095 304 Q1103 373 1172 381 Q1103 389 1095 458 Q1087 389 1018 381 Q1087 373 1095 304 Z")
    val ideaSpark2 = parse("M1212 454 Q1220 477 1243 485 Q1220 493 1212 516 Q1204 493 1181 485 Q1204 477 1212 454 Z")
    val ideaSpark3 = parse("M988 287 Q996 301 1010 309 Q996 317 988 331 Q980 317 966 309 Q980 301 988 287 Z")

    // 04-listen sound waves
    val listenWaves = parse("M1176 645 Q1230 690 1230 747 M1228 592 Q1314 663 1314 747")

    // 05-focus laptop + paw
    val laptopOuter = parse("M909 846 Q911 827 931 827 L1221 827 Q1244 827 1239 850 L1201 1028 L872 1028 Z")
    val laptopScreen = parse("M931 847 L1216 847 L1182 1008 L895 1008 Z")
    val laptopSpark = parse("M1066 899 Q1074 919 1094 927 Q1074 935 1066 955 Q1058 935 1038 927 Q1058 919 1066 899 Z")
    val focusPaw = parse("M-71 18 C-71 -30 -39 -54 1 -54 C43 -54 72 -30 72 14 C72 54 43 78 2 78 C-39 78 -71 54 -71 18 Z")
    val focusPawMark = parse("M-13 40 Q0 50 13 40")

    // 06-done raised paw + check
    val donePaw = parse("M1162 875 C1190 828 1218 779 1239 738 C1257 703 1299 703 1317 735 C1345 784 1303 857 1260 909 C1233 943 1194 950 1163 927 Z")
    val doneCheck = parse("M1106 445 L1135 474 L1184 416")

    // 18-thinking paw & sparkle
    val thinkPawMark = parse("M-15 23.85 Q0 31.5 15 23.85")
    val thinkSpark = parse("M1196 377 Q1202.08 408.92 1234 415 Q1202.08 421.08 1196 453 Q1189.92 421.08 1158 415 Q1189.92 408.92 1196 377 Z")

    // 16-rain umbrella & rain lines
    val rainDrops = parse("M330 330 l-26 46 M260 480 l-26 46 M352 610 l-26 46 M1190 335 l-26 46 M1300 490 l-26 46 M1240 625 l-26 46")
    val umbrellaCanopy = parse("M437 554 C454 378 597 255 775 255 C953 255 1096 378 1113 554 Q1056 498 1000 554 Q944 498 888 554 Q832 498 776 554 Q720 498 664 554 Q608 498 552 554 Q494 498 437 554 Z")
    val umbrellaHandle = parse("M775 244 L775 214 M775 553 L775 710 Q775 756 817 756")
    val umbrellaRibs = parse("M775 267 Q665 352 664 546 M775 267 Q885 352 888 546")
}

/**
 * Official Kumepo Pepo V2.0 Mascot Composable.
 * Renders the user's hibernating cream bear inside a rounded Coral container (#DD7554 / #B85C3F dark)
 * so the #FEF6F0 silhouette stays crisp on both light and dark surfaces.
 */
@Composable
fun PepoMascot(
    state: PepoState = PepoState.IDLE,
    size: Dp = 56.dp,
    frameless: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    val reduceMotion = LocalReduceMotion.current

    val breatheY = if (reduceMotion || state == PepoState.OFFLINE) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "pepoV2Breathe")
        val v by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.98f,
            animationSpec = infiniteRepeatable(
                animation = tween(2800, easing = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "breatheScaleY",
        )
        v
    }

    val containerColor = if (c.isDark) Color(0xFFB85C3F) else Color(0xFFDD7554)
    val cream = Color(0xFFFEF6F0)
    val blush = Color(0xFFFAB090)
    val ink = Color(0xFF311A15)
    val noseColor = Color(0xFF2F1C14)

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0.85f)
                scaleX = 1f + (1f - breatheY) * 0.45f
                scaleY = breatheY
            }
            .semantics { contentDescription = "Pepo ${state.label}" },
    ) {
        val scale = this.size.minDimension / 1536f

        // Warm Coral rounded squircle container unless embedded directly on a Coral banner
        if (!frameless) {
            drawRoundRect(
                color = containerColor,
                topLeft = Offset.Zero,
                size = this.size,
                cornerRadius = CornerRadius(384f * scale, 384f * scale),
            )
        }

        val innerScale = if (frameless) 1.24f else 1.06f
        val innerOffsetX = if (frameless) -184f else -46f
        val innerOffsetY = if (frameless) -170f else -30f

        withTransform({
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            translate(left = innerOffsetX, top = innerOffsetY)
            scale(scaleX = innerScale, scaleY = innerScale, pivot = Offset.Zero)
        }) {
            if (state == PepoState.OFFLINE) {
                // 16-rain umbrella & droplets above translated sleeping bear
                drawPath(PepoV2Paths.rainDrops, Color(0xFF7495AF), style = Stroke(13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(PepoV2Paths.umbrellaCanopy, Color(0xFF7495AF))
                drawPath(PepoV2Paths.umbrellaHandle, Color(0xFF927A70), style = Stroke(19f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(PepoV2Paths.umbrellaRibs, Color(0xFFA7C0D0), style = Stroke(12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                withTransform({ translate(top = 110f) }) {
                    drawBaseBear(cream, blush, noseColor)
                    drawPath(PepoV2Paths.sleepEyes, ink, style = Stroke(23f, cap = StrokeCap.Round))
                }
            } else {
                if (state == PepoState.CELEBRATING) {
                    drawPath(PepoV2Paths.donePaw, cream)
                }
                drawBaseBear(cream, blush, noseColor)

                when (state) {
                    PepoState.IDLE -> {
                        drawPath(PepoV2Paths.sleepEyes, ink, style = Stroke(23f, cap = StrokeCap.Round))
                    }
                    PepoState.RECORDING -> {
                        drawCircle(ink, radius = 21f, center = Offset(451f, 861f))
                        drawCircle(ink, radius = 21f, center = Offset(739f, 861f))
                        drawPath(PepoV2Paths.listenWaves, cream, style = Stroke(21f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    PepoState.ORGANIZING -> {
                        drawPath(PepoV2Paths.happyEyes, ink, style = Stroke(23f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        drawPath(PepoV2Paths.ideaSpark1, cream)
                        drawPath(PepoV2Paths.ideaSpark2, cream)
                        drawPath(PepoV2Paths.ideaSpark3, cream)
                    }
                    PepoState.CODING -> {
                        drawPath(PepoV2Paths.focusEyes, ink, style = Stroke(23f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        drawPath(PepoV2Paths.laptopOuter, Color(0xFF927A70))
                        drawPath(PepoV2Paths.laptopScreen, Color(0xFFB5A095))
                        drawRoundRect(Color(0xFF765E53), Offset(839f, 1016f), Size(389f, 35f), CornerRadius(17f))
                        drawPath(PepoV2Paths.laptopSpark, cream)
                        withTransform({
                            translate(left = 902f, top = 1045f)
                            rotate(degrees = -20f, pivot = Offset.Zero)
                        }) {
                            drawPath(PepoV2Paths.focusPaw, cream)
                            drawPath(PepoV2Paths.focusPawMark, Color(0xFFE8D2C5), style = Stroke(10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                    PepoState.VERIFYING -> {
                        drawCircle(ink, radius = 20f, center = Offset(451f, 866f))
                        drawCircle(ink, radius = 20f, center = Offset(739f, 866f))
                        withTransform({
                            translate(left = 659f, top = 967f)
                            rotate(degrees = -20f, pivot = Offset.Zero)
                        }) {
                            drawOval(cream, Offset(-58f, -45f), Size(116f, 90f))
                            drawPath(PepoV2Paths.thinkPawMark, Color(0xFFE8D2C5), style = Stroke(8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                    PepoState.APPROVAL -> {
                        drawPath(PepoV2Paths.waitingEyes, ink, style = Stroke(22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    PepoState.CELEBRATING -> {
                        drawPath(PepoV2Paths.happyEyes, ink, style = Stroke(23f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        drawCircle(cream, radius = 83f, center = Offset(1145f, 443f))
                        drawPath(PepoV2Paths.doneCheck, Color(0xFF78947D), style = Stroke(21f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    PepoState.OFFLINE -> Unit
                }

                // Post-mascot floating indicators
                when (state) {
                    PepoState.APPROVAL -> {
                        val gold = Color(0xFFE9B75D)
                        drawCircle(gold, radius = 17f, center = Offset(1042f, 365f))
                        drawCircle(gold, radius = 17f, center = Offset(1103f, 365f))
                        drawCircle(gold, radius = 17f, center = Offset(1164f, 365f))
                    }
                    PepoState.VERIFYING -> {
                        val lav = Color(0xFFC7ADD9)
                        drawCircle(lav, radius = 21f, center = Offset(1063f, 570f))
                        drawCircle(lav, radius = 34f, center = Offset(1127f, 508f))
                        drawOval(lav, Offset(1196f - 83f, 415f - 64f), Size(166f, 128f))
                        drawPath(PepoV2Paths.thinkSpark, cream)
                    }
                    else -> Unit
                }
            }
        }
    }
}

private fun DrawScope.drawBaseBear(cream: Color, blush: Color, noseColor: Color) {
    drawPath(PepoV2Paths.silhouette, cream)
    drawOval(blush, Offset(375.5f - 58f, 927f - 31f), Size(116f, 62f))
    drawOval(blush, Offset(818f - 58.5f, 927f - 31f), Size(117f, 62f))
    drawPath(PepoV2Paths.nose, noseColor)
}
