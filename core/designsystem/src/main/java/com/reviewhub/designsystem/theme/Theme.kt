package com.reviewhub.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Indigo40,
    onPrimary = Neutral99,
    primaryContainer = Indigo90,
    onPrimaryContainer = Indigo10,
    inversePrimary = Indigo80,
    secondary = Amber40,
    onSecondary = Neutral99,
    secondaryContainer = Amber90,
    onSecondaryContainer = Indigo10,
    tertiary = Mint40,
    onTertiary = Neutral99,
    tertiaryContainer = Mint90,
    onTertiaryContainer = Indigo10,
    error = Coral40,
    onError = Neutral99,
    errorContainer = Coral90,
    onErrorContainer = Indigo10,
    background = Neutral99,
    onBackground = Neutral10,
    surface = Neutral99,
    onSurface = Neutral10,
    surfaceVariant = Neutral90,
    onSurfaceVariant = Neutral30,
    surfaceContainer = Neutral95,
    surfaceContainerLow = Neutral99,
    surfaceContainerHigh = Neutral90,
    outline = Neutral50,
    outlineVariant = Neutral70,
    inverseSurface = Neutral20,
    inverseOnSurface = Neutral95,
    scrim = Indigo10,
)

private val DarkColors = darkColorScheme(
    primary = Indigo80,
    onPrimary = Indigo10,
    primaryContainer = Indigo30,
    onPrimaryContainer = Indigo90,
    inversePrimary = Indigo40,
    secondary = Amber80,
    onSecondary = Indigo10,
    secondaryContainer = Amber40,
    onSecondaryContainer = Amber90,
    tertiary = Mint80,
    onTertiary = Indigo10,
    tertiaryContainer = Mint40,
    onTertiaryContainer = Mint90,
    error = Coral80,
    onError = Indigo10,
    errorContainer = Coral40,
    onErrorContainer = Coral90,
    background = Neutral10,
    onBackground = Neutral90,
    surface = Neutral10,
    onSurface = Neutral90,
    surfaceVariant = NeutralDark20,
    onSurfaceVariant = NeutralDark80,
    surfaceContainer = NeutralDark20,
    surfaceContainerLow = Neutral10,
    surfaceContainerHigh = NeutralDark30,
    outline = Neutral70,
    outlineVariant = Neutral50,
    inverseSurface = Neutral90,
    inverseOnSurface = Neutral20,
    scrim = Indigo10,
)

private val ReviewHubShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun ReviewHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    // Dynamic color is intentionally ignored: ReviewHub's semantic accents are part of the
    // product language and need stable, accessible contrast in both themes.
    val colorScheme = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(LocalReviewHubDesignTokens provides ReviewHubDesignTokens()) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ReviewHubTypography,
            shapes = ReviewHubShapes,
            content = content,
        )
    }
}
