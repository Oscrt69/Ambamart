package com.example.ambamart.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = AlfaRed,
    onPrimary = CleanWhite,
    primaryContainer = AlfaRedLight,
    onPrimaryContainer = AlfaRedDark,
    secondary = AlfaYellowDark,
    onSecondary = CleanWhite,
    secondaryContainer = AlfaYellowLight,
    onSecondaryContainer = AlfaYellowDark,
    tertiary = AlfaBlue,
    onTertiary = CleanWhite,
    tertiaryContainer = AlfaBlueLight,
    onTertiaryContainer = AlfaBlueDark,
    background = SurfaceGray,
    onBackground = TextPrimary,
    surface = CleanWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceGray,
    onSurfaceVariant = TextSecondary,
    outline = BorderGray
)

private val DarkColorScheme = darkColorScheme(
    primary = AlfaRed,
    onPrimary = CleanWhite,
    primaryContainer = AlfaRedDark,
    onPrimaryContainer = AlfaRedLight,
    secondary = AlfaYellow,
    onSecondary = TextPrimary,
    background = Color(0xFF121417),
    surface = Color(0xFF1E232A),
    onBackground = CleanWhite,
    onSurface = CleanWhite
)

@Composable
fun AmbamartTheme(
    darkTheme: Boolean = false, // Default to Alfamart crisp white signature theme
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = AlfaRed.toArgb()
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}