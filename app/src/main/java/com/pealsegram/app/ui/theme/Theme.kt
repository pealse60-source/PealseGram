package com.pealsegram.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = PealTealDeep,
    onPrimary = Color_White,
    primaryContainer = PealTealContainer,
    onPrimaryContainer = PealInk,
    secondary = PealTeal,
    onSecondary = Color_White,
    secondaryContainer = PealTealContainer,
    onSecondaryContainer = PealInk,
    tertiary = PealCoral,
    onTertiary = Color_White,
    tertiaryContainer = PealCoralContainer,
    onTertiaryContainer = PealInk,
    background = PealSurface,
    onBackground = PealInk,
    surface = PealSurface,
    onSurface = PealInk,
    surfaceVariant = Color_White,
    onSurfaceVariant = PealOutline,
    outline = PealOutline,
    error = Color_Error,
    onError = Color_White
)

private val DarkColors = darkColorScheme(
    primary = PealTeal,
    onPrimary = PealInk,
    primaryContainer = PealTealDeep,
    onPrimaryContainer = Color_White,
    secondary = PealTeal,
    onSecondary = PealInk,
    secondaryContainer = PealTealDeep,
    onSecondaryContainer = Color_White,
    tertiary = PealCoral,
    onTertiary = PealInk,
    tertiaryContainer = Color(0xFF8C2C23),
    onTertiaryContainer = Color_White,
    background = PealSurfaceDark,
    onBackground = Color_White,
    surface = PealSurfaceDark,
    onSurface = Color_White,
    surfaceVariant = PealInkSoft,
    onSurfaceVariant = Color(0xFFB9C5C1),
    outline = Color(0xFF8A9692),
    error = Color(0xFFFFB4AB),
    onError = PealInk
)

@Composable
fun PealseGramTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        amoled -> DarkColors.copy(
            background = PealAmoled,
            surface = PealAmoledSurface,
            surfaceVariant = Color(0xFF121212)
        )
        darkTheme -> DarkColors
        else -> LightColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme && !amoled
                isAppearanceLightNavigationBars = !darkTheme && !amoled
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PealseTypography,
        content = content
    )
}
