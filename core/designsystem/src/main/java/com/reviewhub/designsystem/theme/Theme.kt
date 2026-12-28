package com.reviewhub.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Teal40,
    onPrimary = Teal90,
    primaryContainer = Teal20,
    onPrimaryContainer = Teal90,
    secondary = Gold40,
    secondaryContainer = Gold80,
    onSecondaryContainer = Neutral10,
    tertiary = Coral40,
    error = Coral40,
    background = Neutral99,
    surface = Neutral99,
    surfaceVariant = Neutral90,
)

private val DarkColors = darkColorScheme(
    primary = Teal80,
    onPrimary = Teal30,
    primaryContainer = Teal40,
    onPrimaryContainer = Teal80,
    secondary = Gold80,
    secondaryContainer = Gold40,
    onSecondaryContainer = Gold80,
    tertiary = Coral80,
    background = Neutral10,
    surface = Neutral10,
    surfaceVariant = Neutral20,
)

@Composable
fun ReviewHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MaterialTheme.typography,
        content = content,
    )
}
