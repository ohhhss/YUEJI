package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

private val RicePaperLightColorScheme = lightColorScheme(
    primary = VermilionSeal,
    onPrimary = OnVermilionSeal,
    primaryContainer = VermilionContainer,
    onPrimaryContainer = OnVermilionContainer,
    secondary = CeladonMoss,
    onSecondary = OnCeladonMoss,
    secondaryContainer = CeladonContainer,
    onSecondaryContainer = OnCeladonContainer,
    tertiary = OchreAmber,
    onTertiary = OnOchreAmber,
    tertiaryContainer = OchreContainer,
    onTertiaryContainer = OnOchreContainer,
    background = RicePaperBackground,
    onBackground = DeepInk,
    surface = RicePaperSurface,
    onSurface = DeepInk,
    surfaceVariant = RicePaperSurfaceContainer,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = RicePaperBackground,
    surfaceContainerLow = RicePaperSurfaceLow,
    surfaceContainer = RicePaperSurfaceContainer,
    surfaceContainerHigh = RicePaperSurfaceHigh,
    surfaceContainerHighest = RicePaperSurfaceHighest,
    outline = MutedInk.copy(alpha = 0.45f),
    outlineVariant = HairlineBorderLight,
    error = ErrorClay,
    onError = OnErrorClay,
    errorContainer = ErrorClayContainer,
    onErrorContainer = OnErrorClayContainer
)

private val NightInkDarkColorScheme = darkColorScheme(
    primary = SoftVermilion,
    onPrimary = OnSoftVermilion,
    primaryContainer = SoftVermilionContainer,
    onPrimaryContainer = OnSoftVermilionContainer,
    secondary = SoftCeladon,
    onSecondary = OnSoftCeladon,
    secondaryContainer = SoftCeladonContainer,
    onSecondaryContainer = OnSoftCeladonContainer,
    tertiary = SoftOchre,
    onTertiary = OnSoftOchre,
    tertiaryContainer = SoftOchreContainer,
    onTertiaryContainer = OnSoftOchreContainer,
    background = NightInkBackground,
    onBackground = MoonWhite,
    surface = NightInkSurface,
    onSurface = MoonWhite,
    surfaceVariant = NightInkSurfaceContainer,
    onSurfaceVariant = MutedMoon,
    surfaceContainerLowest = NightInkBackground,
    surfaceContainerLow = NightInkSurfaceLow,
    surfaceContainer = NightInkSurfaceContainer,
    surfaceContainerHigh = NightInkSurfaceHigh,
    surfaceContainerHighest = NightInkSurfaceHighest,
    outline = MutedMoon.copy(alpha = 0.45f),
    outlineVariant = HairlineBorderDark,
    error = SoftErrorClay,
    onError = OnSoftErrorClay,
    errorContainer = SoftErrorContainer,
    onErrorContainer = OnSoftErrorContainer
)

private val YueJiShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun YueJiTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    val colorScheme = if (useDark) NightInkDarkColorScheme else RicePaperLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = YueJiTypography,
        shapes = YueJiShapes,
        content = content
    )
}
