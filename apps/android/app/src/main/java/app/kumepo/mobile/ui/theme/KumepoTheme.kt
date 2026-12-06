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
 * Kumepo Design System v3 "Calm Utility" for Jetpack Compose.
 * Mirrors packages/design-system/src/index.ts. Neutral greys carry the interface, one
 * indigo-violet accent marks primary actions / selection, semantic colours only express state.
 * Hairline-separated grouped lists, 8–12dp radii, no 3D lips, gradients or heavy shadows.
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
    // The code surface is always dark in both themes, so diff colours are fixed.
    val codeText: Color get() = Color(0xFFE4E4E7)
    val codeMuted: Color get() = Color(0xFF8B8B94)
    val diffAddBg: Color get() = Color(0xFF0F2A1B)
    val diffAddFg: Color get() = Color(0xFF6EDC9A)
    val diffDelBg: Color get() = Color(0xFF2E1416)
    val diffDelFg: Color get() = Color(0xFFFF9EA6)
    val diffHunk: Color get() = Color(0xFF7DB4F5)
}

val KumepoLightColors = KumepoColors(
    isDark = false,
    canvas = Color(0xFFF6F6F7),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFEFEFF1),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceCode = Color(0xFF111114),
    hairline = Color(0xFFE4E4E7),
    hairlineStrong = Color(0xFFD4D4D8),
    inkPrimary = Color(0xFF18181B),
    inkSecondary = Color(0xFF52525B),
    inkTertiary = Color(0xFF8B8B94),
    accent = Color(0xFF5546D6),
    accentPressed = Color(0xFF4436B8),
    accentSoft = Color(0xFFEEEDFC),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF1C7C45),
    successSoft = Color(0xFFE7F5EC),
    warning = Color(0xFFB0501A),
    warningSoft = Color(0xFFFDF0E7),
    danger = Color(0xFFC8303D),
    dangerSoft = Color(0xFFFCEBEC),
    info = Color(0xFF1F5FAE),
    infoSoft = Color(0xFFEAF2FD),
)

val KumepoDarkColors = KumepoColors(
    isDark = true,
    canvas = Color(0xFF0E0E10),
    surface = Color(0xFF18181B),
    surfaceMuted = Color(0xFF222226),
    surfaceElevated = Color(0xFF202024),
    surfaceCode = Color(0xFF0A0A0C),
    hairline = Color(0xFF27272A),
    hairlineStrong = Color(0xFF3A3A3F),
    inkPrimary = Color(0xFFEDEDEF),
    inkSecondary = Color(0xFFA1A1AA),
    inkTertiary = Color(0xFF71717A),
    accent = Color(0xFF8F85FF),
    accentPressed = Color(0xFF6E62F0),
    accentSoft = Color(0xFF24223F),
    onAccent = Color(0xFF0E0E10),
    success = Color(0xFF5FD38D),
    successSoft = Color(0xFF102A1B),
    warning = Color(0xFFF2A36B),
    warningSoft = Color(0xFF2E1D12),
    danger = Color(0xFFF16570),
    dangerSoft = Color(0xFF2F1517),
    info = Color(0xFF7DB4F5),
    infoSoft = Color(0xFF13233A),
)

val LocalKumepoColors = staticCompositionLocalOf { KumepoLightColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

object KumepoShapes {
    val card = RoundedCornerShape(12.dp)
    val control = RoundedCornerShape(10.dp)
    val chip = RoundedCornerShape(8.dp)
    val badge = RoundedCornerShape(6.dp)
    val sheet = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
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
            inverseSurface = Color(0xFF27272A),
            inverseOnSurface = Color(0xFFF4F4F5),
            inversePrimary = Color(0xFFB4ADFF),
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

/** Filter / choice chip. Selected = ink-filled for strong, neutral contrast. */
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
    val bg = if (selected) c.inkPrimary else c.surface
    val fg = if (selected) c.canvas else c.inkSecondary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .defaultMinSize(minHeight = 34.dp)
            .clip(KumepoShapes.chip)
            .background(bg)
            .then(if (!selected) Modifier.border(1.dp, c.hairline, KumepoShapes.chip) else Modifier)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        if (count != null && count > 0) {
            Spacer(Modifier.width(5.dp))
            Text("$count", color = if (selected) c.canvas.copy(alpha = 0.7f) else c.inkTertiary, fontSize = 12.sp)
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
