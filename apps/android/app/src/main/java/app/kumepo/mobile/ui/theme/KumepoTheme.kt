package app.kumepo.mobile.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Kumepo Design System v4 "Warm Macaron Stationery" for Jetpack Compose.
 * Mirrors packages/design-system/src/index.ts. Strictly ZERO purple and ZERO blue.
 * Warm almond cream / espresso cocoa neutrals, pistachio matcha primary accent, and
 * peach / lemon / strawberry / caramel semantic macaron tints.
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
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val accent: Color,
    val accentPressed: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val info: Color,
    val infoSoft: Color,
) {
    // Code surface is warm dark roast ink in both themes; zero blue/purple.
    val codeText: Color get() = Color(0xFFEDE6DF)
    val codeMuted: Color get() = Color(0xFF9A8E86)
    val diffAddBg: Color get() = Color(0xFF182D20)
    val diffAddFg: Color get() = Color(0xFF80D4A0)
    val diffDelBg: Color get() = Color(0xFF341B1F)
    val diffDelFg: Color get() = Color(0xFFF8A4AE)
    val diffHunk: Color get() = Color(0xFFF2CE74)
}

val KumepoLightColors = KumepoColors(
    isDark = false,
    canvas = Color(0xFFFBF7F2),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF3ECE3),
    surfaceElevated = Color(0xFFFFFDFB),
    surfaceCode = Color(0xFF1C1714),
    hairline = Color(0xFFE9E0D6),
    hairlineStrong = Color(0xFFD8CBBF),
    inkPrimary = Color(0xFF2C2420),
    inkSecondary = Color(0xFF665B54),
    inkTertiary = Color(0xFF9A8E86),
    accent = Color(0xFF367452),
    accentPressed = Color(0xFF295C40),
    accentSoft = Color(0xFFE5F2E8),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF276B45),
    successSoft = Color(0xFFE4F3E7),
    warning = Color(0xFFB45032),
    warningSoft = Color(0xFFFCECE4),
    danger = Color(0xFFC44556),
    dangerSoft = Color(0xFFFCE9EC),
    info = Color(0xFF7C5836),
    infoSoft = Color(0xFFF3EAE0),
)

val KumepoDarkColors = KumepoColors(
    isDark = true,
    canvas = Color(0xFF171412),
    surface = Color(0xFF231F1C),
    surfaceMuted = Color(0xFF2C2723),
    surfaceElevated = Color(0xFF302A25),
    surfaceCode = Color(0xFF12100E),
    hairline = Color(0xFF342E29),
    hairlineStrong = Color(0xFF473F38),
    inkPrimary = Color(0xFFF5EFEA),
    inkSecondary = Color(0xFFB6AAA0),
    inkTertiary = Color(0xFF84786F),
    accent = Color(0xFF7CC498),
    accentPressed = Color(0xFF5EA87B),
    accentSoft = Color(0xFF1E3125),
    onAccent = Color(0xFF121C16),
    success = Color(0xFF7FD09E),
    successSoft = Color(0xFF1A3022),
    warning = Color(0xFFF4A488),
    warningSoft = Color(0xFF33211B),
    danger = Color(0xFFEE7A89),
    dangerSoft = Color(0xFF361C20),
    info = Color(0xFFDEB996),
    infoSoft = Color(0xFF2E251D),
)

val LocalKumepoColors = staticCompositionLocalOf { KumepoLightColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

object KumepoShapes {
    val card = RoundedCornerShape(16.dp)
    val control = RoundedCornerShape(12.dp)
    val chip = RoundedCornerShape(10.dp)
    val badge = RoundedCornerShape(8.dp)
    val sheet = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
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
            inverseSurface = Color(0xFF2C2420),
            inverseOnSurface = Color(0xFFFBF7F2),
            inversePrimary = Color(0xFF8ED1A8),
        )
    }
    CompositionLocalProvider(
        LocalKumepoColors provides km,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

// ---------------------------------------------------------------------------
// Press feedback: quick 0.97 scale (disabled under reduce motion). Tactile, not cartoonish.
// ---------------------------------------------------------------------------
@Composable
private fun Modifier.pressScale(source: MutableInteractionSource, enabled: Boolean): Modifier {
    val reduce = LocalReduceMotion.current
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduce) 0.97f else 1f,
        animationSpec = tween(90),
        label = "press",
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}

enum class ButtonVariant { Primary, Secondary, Ghost, Danger, Tonal }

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
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val (bg, fg, border) = when (variant) {
        ButtonVariant.Primary -> Triple(if (pressed) c.accentPressed else c.accent, c.onAccent, null)
        ButtonVariant.Danger -> Triple(c.dangerSoft, c.danger, null)
        ButtonVariant.Tonal -> Triple(c.accentSoft, c.accent, null)
        ButtonVariant.Secondary -> Triple(if (pressed) c.surfaceMuted else c.surface, c.inkPrimary, c.hairlineStrong)
        ButtonVariant.Ghost -> Triple(if (pressed) c.surfaceMuted else Color.Transparent, c.inkSecondary, null)
    }
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .pressScale(source, enabled)
            .defaultMinSize(minHeight = if (compact) 36.dp else 44.dp)
            .clip(KumepoShapes.control)
            .background(if (enabled) bg else bg.copy(alpha = bg.alpha * 0.5f))
            .then(if (border != null) Modifier.border(1.dp, border, KumepoShapes.control) else Modifier)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = if (compact) 12.dp else 16.dp),
    ) {
        val tint = if (enabled) fg else fg.copy(alpha = 0.5f)
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
            if (text.isNotEmpty()) Spacer(Modifier.width(6.dp))
        }
        if (text.isNotEmpty()) {
            Text(
                text = text,
                color = tint,
                fontSize = if (compact) 13.sp else 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

/** A grouped surface: rows separated by hairlines, like iOS inset lists / Linear panels. */
@Composable
fun ListGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalKumepoColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = KumepoShapes.card,
        color = c.surface,
        border = BorderStroke(1.dp, c.hairline),
    ) {
        Column(content = content)
    }
}

@Composable
fun GroupDivider(startIndent: Dp = 16.dp) {
    HorizontalDivider(
        color = LocalKumepoColors.current.hairline,
        thickness = 1.dp,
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
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.inkSecondary)
        if (count != null) {
            Spacer(Modifier.width(6.dp))
            Text("$count", fontSize = 13.sp, color = c.inkTertiary)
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
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(KumepoShapes.badge)
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** Filter / choice chip. Selected = warm pistachio macaron tint with crisp matcha ink. */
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
    val bd = if (selected) c.accent.copy(alpha = 0.35f) else c.hairline
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .defaultMinSize(minHeight = 34.dp)
            .clip(KumepoShapes.chip)
            .background(bg)
            .border(1.dp, bd, KumepoShapes.chip)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(label, color = fg, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        if (count != null && count > 0) {
            Spacer(Modifier.width(5.dp))
            Text("$count", color = if (selected) c.accent.copy(alpha = 0.78f) else c.inkTertiary, fontSize = 12.sp)
        }
    }
}

/** Compact segmented control (single choice). */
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
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (key, label) ->
            val isSel = key == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSel) c.surfaceElevated else Color.Transparent)
                    .then(if (isSel) Modifier.border(1.dp, c.hairline, RoundedCornerShape(8.dp)) else Modifier)
                    .clickable(role = Role.Tab) { onSelect(key) },
            ) {
                Text(
                    label,
                    fontSize = 13.sp,
                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSel) c.inkPrimary else c.inkSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Standard settings / navigation row inside a ListGroup. */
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
            .defaultMinSize(minHeight = 52.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = leadingTint ?: c.inkSecondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = c.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 13.sp, color = c.inkSecondary, lineHeight = 18.sp)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            CompositionLocalProvider(LocalContentColor provides c.inkTertiary) { trailing() }
        }
    }
}

/** Shared page header for root destinations. */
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
            .padding(start = horizontalInset, end = (horizontalInset - 8.dp).coerceAtLeast(0.dp), top = 12.dp, bottom = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            if (eyebrow != null) {
                Text(eyebrow, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.inkTertiary)
                Spacer(Modifier.height(2.dp))
            }
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary, letterSpacing = (-0.3).sp)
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
        border = if (c.isDark) BorderStroke(1.dp, c.hairline) else null,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 10.dp), content = content)
    }
}

val ContentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)
