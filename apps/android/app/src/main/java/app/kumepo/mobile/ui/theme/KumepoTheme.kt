package app.kumepo.mobile.ui.theme

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
 * Kumepo Unified Design System Tokens for Android Jetpack Compose (Section 16.1)
 * Mirrored from packages/design-system/src/index.ts.
 */
@Immutable
data class KumepoColors(
    val bgBase: Color,
    val bgSubtle: Color,
    val surfaceCard: Color,
    val brandPrimary: Color,
    val brandPrimaryDepth: Color,
    val brandStrong: Color,
    val brandStrongDepth: Color,
    val brandOnStrong: Color,
    val accentBlue: Color,
    val accentBlueText: Color,
    val accentGreen: Color,
    val accentGreenText: Color,
    val accentPeach: Color,
    val accentPeachText: Color,
    val accentYellow: Color,
    val accentYellowText: Color,
    val dangerSurface: Color,
    val dangerStrong: Color,
    val dangerDepth: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderDefault: Color,
    val borderStrong: Color,
    val surfaceCode: Color,
)

val KumepoLightColors = KumepoColors(
    bgBase = Color(0xFFFFF9F1),
    bgSubtle = Color(0xFFF6EFE4),
    surfaceCard = Color(0xFFFFFFFF),
    brandPrimary = Color(0xFFB7A5ED),
    brandPrimaryDepth = Color(0xFF927CD8),
    brandStrong = Color(0xFF6B50B0),
    brandStrongDepth = Color(0xFF4D358C),
    brandOnStrong = Color(0xFFFFFFFF),
    accentBlue = Color(0xFFA8D5EF),
    accentBlueText = Color(0xFF1C4F6E),
    accentGreen = Color(0xFFBDE5C9),
    accentGreenText = Color(0xFF1C5A34),
    accentPeach = Color(0xFFF5C7B3),
    accentPeachText = Color(0xFF79351D),
    accentYellow = Color(0xFFF7E5A5),
    accentYellowText = Color(0xFF664E09),
    dangerSurface = Color(0xFFFAD6D8),
    dangerStrong = Color(0xFFC63643),
    dangerDepth = Color(0xFF97232E),
    textPrimary = Color(0xFF2E2B39),
    textSecondary = Color(0xFF625E70),
    borderDefault = Color(0xFFE9E2EE),
    borderStrong = Color(0xFFD6CAE0),
    surfaceCode = Color(0xFF1F1D2B),
)

val KumepoDarkColors = KumepoColors(
    bgBase = Color(0xFF242330),
    bgSubtle = Color(0xFF1C1B26),
    surfaceCard = Color(0xFF2E2C3D),
    brandPrimary = Color(0xFFB7A5ED),
    brandPrimaryDepth = Color(0xFF8771CE),
    brandStrong = Color(0xFF9B82E8),
    brandStrongDepth = Color(0xFF6F55BF),
    brandOnStrong = Color(0xFF1B1726),
    accentBlue = Color(0xFF2A4354),
    accentBlueText = Color(0xFFB4DEF7),
    accentGreen = Color(0xFF264735),
    accentGreenText = Color(0xFFC5EDD2),
    accentPeach = Color(0xFF4E342D),
    accentPeachText = Color(0xFFFAD1BE),
    accentYellow = Color(0xFF4B4022),
    accentYellowText = Color(0xFFFAEAAD),
    dangerSurface = Color(0xFF4D282E),
    dangerStrong = Color(0xFFF0717C),
    dangerDepth = Color(0xFFBA4853),
    textPrimary = Color(0xFFF7F4FA),
    textSecondary = Color(0xFFC4BED3),
    borderDefault = Color(0xFF423F56),
    borderStrong = Color(0xFF565270),
    surfaceCode = Color(0xFF171620),
)

val LocalKumepoColors = staticCompositionLocalOf { KumepoLightColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

val KumepoCardShape = RoundedCornerShape(24.dp)
val KumepoButtonShape = RoundedCornerShape(20.dp)
val KumepoSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

@Composable
fun KumepoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val kmColors = if (darkTheme) KumepoDarkColors else KumepoLightColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = kmColors.brandStrong,
            onPrimary = kmColors.brandOnStrong,
            background = kmColors.bgBase,
            surface = kmColors.surfaceCard,
            onBackground = kmColors.textPrimary,
            onSurface = kmColors.textPrimary,
            outline = kmColors.borderDefault,
        )
    } else {
        lightColorScheme(
            primary = kmColors.brandStrong,
            onPrimary = kmColors.brandOnStrong,
            background = kmColors.bgBase,
            surface = kmColors.surfaceCard,
            onBackground = kmColors.textPrimary,
            onSurface = kmColors.textPrimary,
            outline = kmColors.borderDefault,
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
 * Duolingo-inspired tactile pressable button with chunky bottom lip and snappy spring feedback.
 * Enforces Android 48dp minimum touch target (Section 16.1) and respects LocalReduceMotion.
 */
@Composable
fun KumepoTactileButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = LocalKumepoColors.current.brandStrong,
    depthColor: Color = LocalKumepoColors.current.brandStrongDepth,
    contentColor: Color = LocalKumepoColors.current.brandOnStrong,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val lipHeight: Dp = 4.dp
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 3.dp else 0.dp,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.65f),
        label = "kumepo_button_press",
    )

    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(KumepoButtonShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        // Bottom 3D lip
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = lipHeight)
                .clip(KumepoButtonShape)
                .background(if (enabled) depthColor else depthColor.copy(alpha = 0.4f)),
        )
        // Top tactile face
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .offset(y = pressOffset)
                .padding(bottom = lipHeight)
                .defaultMinSize(minHeight = 44.dp)
                .clip(KumepoButtonShape)
                .background(if (enabled) containerColor else containerColor.copy(alpha = 0.45f))
                .border(BorderStroke(2.dp, depthColor.copy(alpha = 0.35f)), KumepoButtonShape)
                .padding(contentPadding),
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}
