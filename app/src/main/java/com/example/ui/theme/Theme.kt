package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private const val THEME_ANIM_MS = 260

@Immutable
data class AugurSemanticColors(
    val safe: Color,
    val safeContainer: Color,
    val riskLow: Color,
    val riskLowContainer: Color,
    val riskModerate: Color,
    val riskModerateContainer: Color,
    val riskHigh: Color,
    val riskHighContainer: Color,
    val riskProfessional: Color,
    val riskProfessionalContainer: Color,
    val headerStart: Color,
    val headerEnd: Color,
    val heroOnSurface: Color,
    val heroOnSurfaceSecondary: Color,
    val heroTileSurface: Color,
    val heroActionSurface: Color,
    val heroAccentIcon: Color,
    val cardBorder: Color
)

private val LightSemanticColors = AugurSemanticColors(
    safe = LightAccentTealText,
    safeContainer = LightTealContainer,
    riskLow = RiskLowLight,
    riskLowContainer = RiskLowContainerLight,
    riskModerate = RiskModerateLight,
    riskModerateContainer = RiskModerateContainerLight,
    riskHigh = RiskHighLight,
    riskHighContainer = RiskHighContainerLight,
    riskProfessional = RiskProfessionalLight,
    riskProfessionalContainer = RiskProfessionalContainerLight,
    headerStart = LightHeroStart,
    headerEnd = LightHeroEnd,
    heroOnSurface = LightTextPrimary,
    heroOnSurfaceSecondary = LightTextSecondary,
    heroTileSurface = LightHeroTileSurface,
    heroActionSurface = LightHeroActionSurface,
    heroAccentIcon = LightPrimaryIndigo,
    cardBorder = LightBorder
)

private val DarkSemanticColors = AugurSemanticColors(
    safe = DarkAccentTeal,
    safeContainer = DarkTealContainer,
    riskLow = RiskLowDark,
    riskLowContainer = RiskLowContainerDark,
    riskModerate = RiskModerateDark,
    riskModerateContainer = RiskModerateContainerDark,
    riskHigh = RiskHighDark,
    riskHighContainer = RiskHighContainerDark,
    riskProfessional = RiskProfessionalDark,
    riskProfessionalContainer = RiskProfessionalContainerDark,
    headerStart = DarkHeroStart,
    headerEnd = DarkHeroEnd,
    heroOnSurface = DarkTextPrimary,
    heroOnSurfaceSecondary = DarkTextSecondary,
    heroTileSurface = DarkHeroTileSurface,
    heroActionSurface = DarkHeroActionSurface,
    heroAccentIcon = DarkAccentTeal,
    cardBorder = DarkBorder
)

val LocalAugurColors = staticCompositionLocalOf { LightSemanticColors }

private val AugurLightColorScheme = lightColorScheme(
    primary = LightPrimaryIndigo,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightAccentTeal,
    onSecondary = Color.White,
    secondaryContainer = LightTealContainer,
    onSecondaryContainer = LightOnTealContainer,
    tertiary = LightTertiaryIndigo,
    onTertiary = Color.White,
    tertiaryContainer = LightPrimaryContainer,
    onTertiaryContainer = LightOnPrimaryContainer,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurface,
    surfaceContainerHighest = LightSurfaceVariant,
    outline = LightBorder,
    outlineVariant = LightBorderSubtle,
    error = RiskProfessionalLight,
    onError = Color.White,
    errorContainer = RiskProfessionalContainerLight,
    onErrorContainer = RiskProfessionalLight
)

private val AugurDarkColorScheme = darkColorScheme(
    primary = DarkPrimaryIndigo,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkAccentTeal,
    onSecondary = DarkOnTeal,
    secondaryContainer = DarkTealContainer,
    onSecondaryContainer = DarkOnTealContainer,
    tertiary = DarkTertiaryIndigo,
    onTertiary = DarkOnPrimary,
    tertiaryContainer = DarkPrimaryContainer,
    onTertiaryContainer = DarkOnPrimaryContainer,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurface,
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = DarkBorder,
    outlineVariant = DarkBorderSubtle,
    error = RiskProfessionalDark,
    onError = Color(0xFF3F0B0E),
    errorContainer = RiskProfessionalContainerDark,
    onErrorContainer = RiskProfessionalDark
)

val AugurShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
private fun Color.animated(): Color = animateColorAsState(
    targetValue = this,
    animationSpec = tween(durationMillis = THEME_ANIM_MS, easing = FastOutSlowInEasing),
    label = "augurThemeColor"
).value

@Composable
private fun ColorScheme.animated(): ColorScheme = copy(
    primary = primary.animated(),
    onPrimary = onPrimary.animated(),
    primaryContainer = primaryContainer.animated(),
    onPrimaryContainer = onPrimaryContainer.animated(),
    secondary = secondary.animated(),
    onSecondary = onSecondary.animated(),
    secondaryContainer = secondaryContainer.animated(),
    onSecondaryContainer = onSecondaryContainer.animated(),
    tertiary = tertiary.animated(),
    onTertiary = onTertiary.animated(),
    tertiaryContainer = tertiaryContainer.animated(),
    onTertiaryContainer = onTertiaryContainer.animated(),
    background = background.animated(),
    onBackground = onBackground.animated(),
    surface = surface.animated(),
    onSurface = onSurface.animated(),
    surfaceVariant = surfaceVariant.animated(),
    onSurfaceVariant = onSurfaceVariant.animated(),
    surfaceContainerLowest = surfaceContainerLowest.animated(),
    surfaceContainerLow = surfaceContainerLow.animated(),
    surfaceContainer = surfaceContainer.animated(),
    surfaceContainerHigh = surfaceContainerHigh.animated(),
    surfaceContainerHighest = surfaceContainerHighest.animated(),
    outline = outline.animated(),
    outlineVariant = outlineVariant.animated(),
    error = error.animated(),
    onError = onError.animated(),
    errorContainer = errorContainer.animated(),
    onErrorContainer = onErrorContainer.animated()
)

@Composable
private fun AugurSemanticColors.animated(): AugurSemanticColors = AugurSemanticColors(
    safe = safe.animated(),
    safeContainer = safeContainer.animated(),
    riskLow = riskLow.animated(),
    riskLowContainer = riskLowContainer.animated(),
    riskModerate = riskModerate.animated(),
    riskModerateContainer = riskModerateContainer.animated(),
    riskHigh = riskHigh.animated(),
    riskHighContainer = riskHighContainer.animated(),
    riskProfessional = riskProfessional.animated(),
    riskProfessionalContainer = riskProfessionalContainer.animated(),
    headerStart = headerStart.animated(),
    headerEnd = headerEnd.animated(),
    heroOnSurface = heroOnSurface.animated(),
    heroOnSurfaceSecondary = heroOnSurfaceSecondary.animated(),
    heroTileSurface = heroTileSurface.animated(),
    heroActionSurface = heroActionSurface.animated(),
    heroAccentIcon = heroAccentIcon.animated(),
    cardBorder = cardBorder.animated()
)

@Composable
fun AugurTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val targetScheme = if (darkTheme) AugurDarkColorScheme else AugurLightColorScheme
    val targetSemantics = if (darkTheme) DarkSemanticColors else LightSemanticColors

    val animatedScheme = targetScheme.animated()
    val animatedSemantics = targetSemantics.animated()

    CompositionLocalProvider(LocalAugurColors provides animatedSemantics) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = AugurTypography,
            shapes = AugurShapes,
            content = content
        )
    }
}
