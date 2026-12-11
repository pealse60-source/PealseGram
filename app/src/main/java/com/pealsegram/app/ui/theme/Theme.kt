package com.pealsegram.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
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
    dynamicColor: Boolean = false,
    accentColor: Long = 0xFF12B8A6,
    fontFamily: FontFamily? = null,
    fontScale: Float = 1f,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val accent = Color(accentColor)
    val onAccent = if (accent.luminance() > 0.55f) PealInk else Color.White
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme || amoled) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        amoled -> DarkColors.copy(
            background = PealAmoled,
            surface = PealAmoledSurface,
            surfaceVariant = Color(0xFF121212),
            primary = accent,
            onPrimary = onAccent,
            secondary = accent,
            onSecondary = onAccent
        )
        darkTheme -> DarkColors.copy(
            primary = accent,
            onPrimary = onAccent,
            secondary = accent,
            onSecondary = onAccent
        )
        else -> LightColors.copy(
            primary = accent,
            onPrimary = onAccent,
            secondary = accent,
            onSecondary = onAccent
        )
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

    val typography = if (fontFamily != null) PealseTypography.withFontFamily(fontFamily)
    else PealseTypography
    val density = LocalDensity.current

    CompositionLocalProvider(
        LocalDensity provides Density(
            density = density.density,
            fontScale = density.fontScale * fontScale.coerceIn(0.8f, 1.3f)
        )
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}

private fun Typography.withFontFamily(family: FontFamily): Typography = copy(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family)
)
