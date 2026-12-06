package app.kumepo.mobile.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.R

/**
 * Kumepo Design System v7 "Warm Apricot-Coral & Honey Macaron" for Jetpack Compose.
 *
 * Strictly ZERO purple, ZERO blue, and ZERO green anywhere.
 * Combines tactile 3D-lip geometry with a warm bakery macaron palette
 * (Apricot Coral, Almond Milk Cream, Meringue White, Honey Butter, Strawberry Rose, Caramel Biscuit)
 * and a floating pill dock with a detached circular semi-arc capture trigger.
 */
@Immutable
data class KumepoColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val surfaceElevated: Color,
    val surfaceCode: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val cardLip: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val accent: Color,
    val accentPressed: Color,
    val accentSoft: Color,
    val accentSoftLip: Color,
    val onAccent: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerLip: Color,
    val dangerSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val honey: Color,
    val honeySoft: Color,
) {
    val codeText: Color get() = Color(0xFFEDE6DF)
    val codeMuted: Color get() = Color(0xFF9C8E85)
    val diffAddBg: Color get() = Color(0xFF332814)
    val diffAddFg: Color get() = Color(0xFFFFD666)
    val diffDelBg: Color get() = Color(0xFF3A1A22)
    val diffDelFg: Color get() = Color(0xFFFFA6B8)
    val diffHunk: Color get() = Color(0xFFFF9470)
}

val KumepoLightColors = KumepoColors(
    isDark = false,
    canvas = Color(0xFFFFFBF6),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF6EFE6),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceCode = Color(0xFF1D1714),
    hairline = Color(0xFFEAE0D5),
    hairlineStrong = Color(0xFFD9CBBF),
    cardLip = Color(0xFFDFD2C5),
    inkPrimary = Color(0xFF2B221E),
    inkSecondary = Color(0xFF665952),
    inkTertiary = Color(0xFF9C8E85),
    accent = Color(0xFFC24A2B),
    accentPressed = Color(0xFF99361C),
    accentSoft = Color(0xFFFFF0E7),
    accentSoftLip = Color(0xFFF5CBB5),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF8F5F00),
    successSoft = Color(0xFFFFF4D9),
    warning = Color(0xFFB54526),
    warningSoft = Color(0xFFFFEDE3),
    danger = Color(0xFFC93852),
    dangerLip = Color(0xFF9E263C),
    dangerSoft = Color(0xFFFFEAF0),
    info = Color(0xFF7C5432),
    infoSoft = Color(0xFFF6ECE2),
    honey = Color(0xFF8A5E00),
    honeySoft = Color(0xFFFFF6D4),
)

val KumepoDarkColors = KumepoColors(
    isDark = true,
    canvas = Color(0xFF171412),
    surface = Color(0xFF26211D),
    surfaceMuted = Color(0xFF302A25),
    surfaceElevated = Color(0xFF362F29),
    surfaceCode = Color(0xFF120F0D),
    hairline = Color(0xFF3A332D),
    hairlineStrong = Color(0xFF4F453D),
    cardLip = Color(0xFF0E0C0A),
    inkPrimary = Color(0xFFF8F2EC),
    inkSecondary = Color(0xFFBCAFA6),
    inkTertiary = Color(0xFF8A7D74),
    accent = Color(0xFFFF9470),
    accentPressed = Color(0xFFD96F4C),
    accentSoft = Color(0xFF3B231A),
    accentSoftLip = Color(0xFF573427),
    onAccent = Color(0xFF21110B),
    success = Color(0xFFFFD466),
    successSoft = Color(0xFF332914),
    warning = Color(0xFFFFA88A),
    warningSoft = Color(0xFF3A231A),
    danger = Color(0xFFFF7D96),
    dangerLip = Color(0xFFCC526A),
    dangerSoft = Color(0xFF3B1B24),
    info = Color(0xFFE6C09A),
    infoSoft = Color(0xFF30261D),
    honey = Color(0xFFFFE082),
    honeySoft = Color(0xFF362C15),
)

val LocalKumepoColors = staticCompositionLocalOf { KumepoLightColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Bundled ChillRoundF (寒蝉全圆体, SIL OFL 1.1) — warm rounded Chinese & English typography. */
val KumepoFontFamily = FontFamily(
    Font(R.font.chill_round_regular, FontWeight.Normal),
    Font(R.font.chill_round_regular, FontWeight.Medium),
    Font(R.font.chill_round_bold, FontWeight.SemiBold),
    Font(R.font.chill_round_bold, FontWeight.Bold),
    Font(R.font.chill_round_bold, FontWeight.ExtraBold),
)

private val BaseTypography = Typography()
val KumepoTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = KumepoFontFamily),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = KumepoFontFamily),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = KumepoFontFamily),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = KumepoFontFamily),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = KumepoFontFamily),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = KumepoFontFamily),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = KumepoFontFamily),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = KumepoFontFamily),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = KumepoFontFamily),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = KumepoFontFamily),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = KumepoFontFamily),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = KumepoFontFamily),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = KumepoFontFamily),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = KumepoFontFamily),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = KumepoFontFamily),
)

val KumepoFluidEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

object KumepoShapes {
    val card = RoundedCornerShape(18.dp)
    val control = RoundedCornerShape(15.dp)
    val chip = RoundedCornerShape(12.dp)
    val badge = RoundedCornerShape(9.dp)
    val sheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val pill = RoundedCornerShape(999.dp)
}

@Composable
fun KumepoTheme(
    darkTheme: Boolean,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val km = if (darkTheme) KumepoDarkColors else KumepoLightColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = km.accent,
            onPrimary = km.onAccent,
            primaryContainer = km.accentSoft,
            onPrimaryContainer = km.accent,
            secondaryContainer = km.accentSoft,
            onSecondaryContainer = km.accent,
            background = km.canvas,
            onBackground = km.inkPrimary,
            surface = km.surface,
            onSurface = km.inkPrimary,
            surfaceVariant = km.surfaceMuted,
            onSurfaceVariant = km.inkSecondary,
            surfaceContainer = km.surface,
            surfaceContainerLow = km.surface,
            surfaceContainerHigh = km.surfaceElevated,
            surfaceContainerHighest = km.surfaceMuted,
            outline = km.hairlineStrong,
            outlineVariant = km.hairline,
            error = km.danger,
            inverseSurface = km.inkPrimary,
            inverseOnSurface = km.canvas,
            inversePrimary = km.accentPressed,
        )
    } else {
        lightColorScheme(
            primary = km.accent,
            onPrimary = km.onAccent,
            primaryContainer = km.accentSoft,
            onPrimaryContainer = km.accent,
            secondaryContainer = km.accentSoft,
            onSecondaryContainer = km.accent,
            background = km.canvas,
            onBackground = km.inkPrimary,
            surface = km.surface,
            onSurface = km.inkPrimary,
            surfaceVariant = km.surfaceMuted,
            onSurfaceVariant = km.inkSecondary,
            surfaceContainer = km.surface,
            surfaceContainerLow = km.surface,
            surfaceContainerHigh = km.surfaceElevated,
            surfaceContainerHighest = km.surfaceMuted,
            outline = km.hairlineStrong,
            outlineVariant = km.hairline,
            error = km.danger,
            inverseSurface = Color(0xFF2B221E),
            inverseOnSurface = Color(0xFFFFFBF6),
            inversePrimary = Color(0xFFFF9470),
        )
    }
    CompositionLocalProvider(
        LocalKumepoColors provides km,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialTheme(colorScheme = scheme, typography = KumepoTypography) {
            CompositionLocalProvider(
                LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = KumepoFontFamily),
                content = content,
            )
        }
    }
}

enum class ButtonVariant { Primary, Secondary, Ghost, Danger, Tonal }

/**
 * Duolingo-style tactile 3D button: crisp top face + solid 4dp bottom lip that physically
 * depresses 3dp on press (collapses smoothly under Reduce Motion).
 */
@Composable
fun KumepoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val c = LocalKumepoColors.current
    val reduce = LocalReduceMotion.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    val lipHeight = when {
        variant == ButtonVariant.Ghost -> 0.dp
        compact -> 3.dp
        else -> 4.dp
    }
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled && !reduce && lipHeight > 0.dp) (lipHeight - 1.dp) else 0.dp,
        animationSpec = tween(durationMillis = if (reduce) 0 else 110, easing = KumepoFluidEase),
        label = "duo_btn",
    )

    val faceBg: Color
    val lipBg: Color
    val fg: Color
    val borderColor: Color?
    when (variant) {
        ButtonVariant.Primary -> {
            faceBg = c.accent; lipBg = c.accentPressed; fg = c.onAccent; borderColor = null
        }
        ButtonVariant.Danger -> {
            faceBg = c.dangerSoft; lipBg = c.danger.copy(alpha = 0.35f); fg = c.danger; borderColor = c.danger.copy(alpha = 0.3f)
        }
        ButtonVariant.Tonal -> {
            faceBg = c.accentSoft; lipBg = c.accentSoftLip; fg = c.accent; borderColor = c.accentSoftLip
        }
        ButtonVariant.Secondary -> {
            faceBg = c.surface; lipBg = c.cardLip; fg = c.inkPrimary; borderColor = c.hairline
        }
        ButtonVariant.Ghost -> {
            faceBg = if (pressed) c.surfaceMuted else Color.Transparent; lipBg = Color.Transparent; fg = c.inkSecondary; borderColor = null
        }
    }

    val minFaceH = if (compact) 40.dp else 48.dp
    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .defaultMinSize(minHeight = minFaceH + lipHeight)
            .clip(KumepoShapes.control)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        if (lipHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = lipHeight)
                    .clip(KumepoShapes.control)
                    .background(if (enabled) lipBg else lipBg.copy(alpha = 0.4f)),
            )
        }
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .offset(y = pressOffset)
                .padding(bottom = lipHeight)
                .defaultMinSize(minHeight = minFaceH)
                .clip(KumepoShapes.control)
                .background(if (enabled) faceBg else faceBg.copy(alpha = 0.45f))
                .then(if (borderColor != null) Modifier.border(2.dp, borderColor, KumepoShapes.control) else Modifier)
                .padding(horizontal = if (compact) 14.dp else 20.dp),
        ) {
            val tint = if (enabled) fg else fg.copy(alpha = 0.55f)
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(if (compact) 19.dp else 21.dp))
                if (text.isNotEmpty()) Spacer(Modifier.width(7.dp))
            }
            if (text.isNotEmpty()) {
                Text(
                    text = text,
                    color = tint,
                    fontSize = if (compact) 15.sp else 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Duolingo-style crisp tactile card group: 2dp border + solid 3dp bottom lip.
 */
@Composable
fun ListGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalKumepoColors.current
    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 3.dp)
                .clip(KumepoShapes.card)
                .background(c.cardLip),
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 3.dp),
            shape = KumepoShapes.card,
            color = c.surface,
            border = BorderStroke(2.dp, c.hairline),
        ) {
            Column(content = content)
        }
    }
}

/**
 * Duolingo Unit-Header Banner: vibrant Macaron Leaf Green card with 4dp solid lip and
 * a subtle right-side quick action button separated by a translucent divider.
 */
@Composable
fun KumepoUnitBanner(
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    trailingContentDesc: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val c = LocalKumepoColors.current
    val bannerBg = if (c.isDark) Color(0xFFA84C31) else Color(0xFFDD7554)
    val bannerLip = if (c.isDark) Color(0xFF78311D) else Color(0xFFB85537)
    val textOnBanner = Color.White

    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .clip(KumepoShapes.card)
                .background(bannerLip),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
                .clip(KumepoShapes.card)
                .background(bannerBg)
                .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = eyebrow,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textOnBanner.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textOnBanner,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = textOnBanner.copy(alpha = 0.92f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailingContent != null) {
                Spacer(Modifier.width(10.dp))
                trailingContent()
            } else if (trailingIcon != null && onTrailingClick != null) {
                Box(
                    Modifier
                        .padding(horizontal = 8.dp)
                        .width(1.5.dp)
                        .height(36.dp)
                        .background(textOnBanner.copy(alpha = 0.25f)),
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(textOnBanner.copy(alpha = 0.16f))
                        .clickable(role = Role.Button, onClick = onTrailingClick),
                ) {
                    Icon(trailingIcon, contentDescription = trailingContentDesc, tint = textOnBanner, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

/** Silky-smooth rounded pill indeterminate loading bar with gentle fade-in/out. */
@Composable
fun SmoothLoadingBar(visible: Boolean, modifier: Modifier = Modifier) {
    val c = LocalKumepoColors.current
    val reduce = LocalReduceMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (reduce) 0 else 220, easing = KumepoFluidEase)) + expandVertically(tween(if (reduce) 0 else 220, easing = KumepoFluidEase)),
        exit = fadeOut(tween(if (reduce) 0 else 260, easing = KumepoFluidEase)) + shrinkVertically(tween(if (reduce) 0 else 260, easing = KumepoFluidEase)),
        modifier = modifier,
    ) {
        val phase = if (reduce) {
            0.5f
        } else {
            val transition = rememberInfiniteTransition(label = "smoothLoader")
            val v by transition.animateFloat(
                initialValue = -0.35f,
                targetValue = 1.35f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1450, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "loaderPhase",
            )
            v
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .height(4.dp),
        ) {
            val r = size.height / 2f
            drawRoundRect(
                color = c.accentSoft,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(r, r),
            )
            val segW = size.width * 0.36f
            val startX = phase * size.width - segW * 0.5f
            val clampedStart = startX.coerceIn(0f, size.width)
            val clampedEnd = (startX + segW).coerceIn(0f, size.width)
            if (clampedEnd > clampedStart) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        0f to c.accent.copy(alpha = 0.2f),
                        0.5f to c.accent,
                        1f to c.accent.copy(alpha = 0.2f),
                        startX = clampedStart,
                        endX = clampedEnd,
                    ),
                    topLeft = Offset(clampedStart, 0f),
                    size = Size(clampedEnd - clampedStart, size.height),
                    cornerRadius = CornerRadius(r, r),
                )
            }
        }
    }
}

@Composable
fun GroupDivider(startIndent: Dp = 16.dp) {
    HorizontalDivider(
        color = LocalKumepoColors.current.hairline,
        thickness = 1.5.dp,
        modifier = Modifier.padding(start = startIndent),
    )
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val c = LocalKumepoColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 8.dp),
    ) {
        Text(title, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = c.inkSecondary)
        if (count != null) {
            Spacer(Modifier.width(7.dp))
            Text("$count", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = c.inkTertiary)
        }
        Spacer(Modifier.weight(1f))
        if (trailing != null) trailing()
    }
}

enum class Tone { Neutral, Accent, Success, Warning, Danger, Info }

@Composable
fun toneColors(tone: Tone): Pair<Color, Color> {
    val c = LocalKumepoColors.current
    return when (tone) {
        Tone.Neutral -> c.surfaceMuted to c.inkSecondary
        Tone.Accent -> c.accentSoft to c.accent
        Tone.Success -> c.successSoft to c.success
        Tone.Warning -> c.warningSoft to c.warning
        Tone.Danger -> c.dangerSoft to c.danger
        Tone.Info -> c.infoSoft to c.info
    }
}

@Composable
fun StatusBadge(text: String, tone: Tone = Tone.Neutral, modifier: Modifier = Modifier) {
    val (bg, fg) = toneColors(tone)
    Text(
        text = text,
        color = fg,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(KumepoShapes.badge)
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

/** Tactile filter chip with crisp 2dp border + subtle lip. */
@Composable
fun KumepoChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    count: Int? = null,
) {
    val c = LocalKumepoColors.current
    val bg = if (selected) c.accentSoft else c.surface
    val fg = if (selected) c.accent else c.inkSecondary
    val bd = if (selected) c.accent else c.hairline
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .defaultMinSize(minHeight = 42.dp)
            .clip(KumepoShapes.chip)
            .background(bg)
            .border(2.dp, bd, KumepoShapes.chip)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = fg, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
        if (count != null && count > 0) {
            Spacer(Modifier.width(6.dp))
            Text("$count", color = if (selected) c.accent else c.inkTertiary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Tactile segmented control. */
@Composable
fun SegmentedControl(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalKumepoColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(KumepoShapes.control)
            .background(c.surfaceMuted)
            .border(1.5.dp, c.hairline, KumepoShapes.control)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (key, label) ->
            val isSel = key == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isSel) c.surfaceElevated else Color.Transparent)
                    .then(if (isSel) Modifier.border(2.dp, c.accent, RoundedCornerShape(11.dp)) else Modifier)
                    .clickable(role = Role.Tab) { onSelect(key) },
            ) {
                Text(
                    label,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSel) c.accent else c.inkSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val c = LocalKumepoColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 62.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = leadingTint ?: c.inkSecondary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(subtitle, fontSize = 14.sp, color = c.inkSecondary, lineHeight = 20.sp)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            CompositionLocalProvider(LocalContentColor provides c.inkTertiary) { trailing() }
        }
    }
}

@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    horizontalInset: Dp = 20.dp,
    actions: @Composable (RowScope.() -> Unit)? = null,
) {
    val c = LocalKumepoColors.current
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = horizontalInset, end = (horizontalInset - 8.dp).coerceAtLeast(0.dp), top = 14.dp, bottom = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            if (eyebrow != null) {
                Text(eyebrow, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = c.inkTertiary)
                Spacer(Modifier.height(3.dp))
            }
            Text(title, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = c.inkPrimary, letterSpacing = (-0.3).sp)
        }
        if (actions != null) Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun CodeBlock(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalKumepoColors.current
    Surface(
        color = c.surfaceCode,
        shape = KumepoShapes.control,
        border = BorderStroke(2.dp, c.hairline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 12.dp), content = content)
    }
}

val ContentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp)
