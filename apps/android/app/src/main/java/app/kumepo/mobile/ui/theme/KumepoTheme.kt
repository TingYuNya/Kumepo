package app.kumepo.mobile.ui.theme

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Kumepo Design System v2 for Android Jetpack Compose
 *
 * Disciplined 60-30-10 color palette:
 * - Light: Warm Alabaster Paper (#FAF7F2) + Crisp White Cards (#FFFFFF) + Periwinkle Violet (#6D4CE8)
 * - Dark: Deep Obsidian Indigo (#14131B) + Clean Lifted Surfaces (#1E1D29) + Luminous Violet (#9B82FF)
 * - Subtle 1dp hairlines & quiet elevation — zero heavy cartoon borders or muddy colors.
 * - Duolingo tactile 3D press reserved intentionally for hero/primary actions.
 */
@Immutable
data class KumepoColors(
    val canvas: Color,
    val surfaceMuted: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceCode: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val accent: Color,
    val accentDepth: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val success: Color,
    val successSoft: Color,
    val coral: Color,
    val coralSoft: Color,
    val sky: Color,
    val skySoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val danger: Color,
    val dangerDepth: Color,
    val dangerSoft: Color,
    val diffAddBg: Color,
    val diffAddFg: Color,
    val diffDelBg: Color,
    val diffDelFg: Color,
)

val KumepoLightColors = KumepoColors(
    canvas = Color(0xFFFAF7F2),
    surfaceMuted = Color(0xFFF3EFE8),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceCode = Color(0xFF14131B),
    hairline = Color(0xFFECE8DF),
    hairlineStrong = Color(0xFFDDD7CB),
    inkPrimary = Color(0xFF1E1B2E),
    inkSecondary = Color(0xFF646076),
    inkTertiary = Color(0xFF9893A8),
    accent = Color(0xFF6D4CE8),
    accentDepth = Color(0xFF5032C2),
    accentSoft = Color(0xFFEFEAFF),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF219653),
    successSoft = Color(0xFFE9F7EF),
    coral = Color(0xFFD95338),
    coralSoft = Color(0xFFFFEFEA),
    sky = Color(0xFF2874B5),
    skySoft = Color(0xFFEAF4FC),
    amber = Color(0xFFB37B12),
    amberSoft = Color(0xFFFDF5DF),
    danger = Color(0xFFD6404D),
    dangerDepth = Color(0xFFA62833),
    dangerSoft = Color(0xFFFDECEC),
    diffAddBg = Color(0xFF173024),
    diffAddFg = Color(0xFF7CE6AB),
    diffDelBg = Color(0xFF331B20),
    diffDelFg = Color(0xFFFF9CA6),
)

val KumepoDarkColors = KumepoColors(
    canvas = Color(0xFF14131B),
    surfaceMuted = Color(0xFF1B1A26),
    surface = Color(0xFF1E1D29),
    surfaceElevated = Color(0xFF272536),
    surfaceCode = Color(0xFF0F0E15),
    hairline = Color(0xFF2B293B),
    hairlineStrong = Color(0xFF3C3952),
    inkPrimary = Color(0xFFF4F2FA),
    inkSecondary = Color(0xFFA5A0B8),
    inkTertiary = Color(0xFF726D85),
    accent = Color(0xFF9B82FF),
    accentDepth = Color(0xFF6E51E0),
    accentSoft = Color(0xFF2A2444),
    onAccent = Color(0xFF141024),
    success = Color(0xFF56D893),
    successSoft = Color(0xFF182E23),
    coral = Color(0xFFFF866E),
    coralSoft = Color(0xFF331F23),
    sky = Color(0xFF7CBDF8),
    skySoft = Color(0xFF1B293B),
    amber = Color(0xFFF5C869),
    amberSoft = Color(0xFF2E2718),
    danger = Color(0xFFF26D7A),
    dangerDepth = Color(0xFFC0414E),
    dangerSoft = Color(0xFF361D22),
    diffAddBg = Color(0xFF142B20),
    diffAddFg = Color(0xFF7CE6AB),
    diffDelBg = Color(0xFF331B20),
    diffDelFg = Color(0xFFFF9CA6),
)

val LocalKumepoColors = staticCompositionLocalOf { KumepoLightColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

val KumepoCardShape = RoundedCornerShape(20.dp)
val KumepoButtonShape = RoundedCornerShape(16.dp)
val KumepoPillShape = RoundedCornerShape(999.dp)

@Composable
fun KumepoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val kmColors = if (darkTheme) KumepoDarkColors else KumepoLightColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = kmColors.accent,
            onPrimary = kmColors.onAccent,
            background = kmColors.canvas,
            surface = kmColors.surface,
            onBackground = kmColors.inkPrimary,
            onSurface = kmColors.inkPrimary,
            outline = kmColors.hairline,
        )
    } else {
        lightColorScheme(
            primary = kmColors.accent,
            onPrimary = kmColors.onAccent,
            background = kmColors.canvas,
            surface = kmColors.surface,
            onBackground = kmColors.inkPrimary,
            onSurface = kmColors.inkPrimary,
            outline = kmColors.hairline,
        )
    }

    CompositionLocalProvider(
        LocalKumepoColors provides kmColors,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content,
        )
    }
}

/**
 * Clean, calm editorial card: 1dp whisper hairline, subtle elevation, zero heavy cartoon boxes.
 */
@Composable
fun KumepoCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalKumepoColors.current.surface,
    borderColor: Color = LocalKumepoColors.current.hairline,
    shape: RoundedCornerShape = KumepoCardShape,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = if (onClick != null) modifier.clip(shape).clickable(onClick = onClick) else modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.5.dp,
        content = content,
    )
}

/**
 * Tactile Duolingo-style 3D pressable button reserved intentionally for primary / hero CTAs.
 * Clean single-layer top face + crisp solid depth lip (no double muddy outline!).
 */
@Composable
fun KumepoPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = LocalKumepoColors.current.accent,
    depthColor: Color = LocalKumepoColors.current.accentDepth,
    contentColor: Color = LocalKumepoColors.current.onAccent,
    shape: RoundedCornerShape = KumepoButtonShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val lipHeight: Dp = 4.dp
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 3.dp else 0.dp,
        animationSpec = spring(stiffness = 750f, dampingRatio = 0.65f),
        label = "kumepo_press",
    )

    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = lipHeight)
                .clip(shape)
                .background(if (enabled) depthColor else depthColor.copy(alpha = 0.35f)),
        )
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .offset(y = pressOffset)
                .padding(bottom = lipHeight)
                .defaultMinSize(minHeight = 44.dp)
                .clip(shape)
                .background(if (enabled) containerColor else containerColor.copy(alpha = 0.45f))
                .padding(contentPadding),
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}

/**
 * Quiet, refined secondary / ghost pill button (no chunky 3D lip competing with primary CTA).
 */
@Composable
fun KumepoQuietButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = LocalKumepoColors.current.surfaceMuted,
    contentColor: Color = LocalKumepoColors.current.inkPrimary,
    borderColor: Color = Color.Transparent,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        shape = KumepoButtonShape,
        color = containerColor,
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(KumepoButtonShape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(contentPadding),
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}
