package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = CleanSoftPurpleBg,
    onPrimary = CleanPrimaryPurple,
    primaryContainer = CleanPrimaryPurple,
    onPrimaryContainer = CleanSoftPurpleBg,
    secondary = CleanSecondaryViolet,
    onSecondary = CleanSecondaryTeal,
    secondaryContainer = CleanSecondaryTeal,
    onSecondaryContainer = CleanSecondaryViolet,
    tertiary = CleanAlertBg,
    onTertiary = CleanPrimaryRed,
    tertiaryContainer = CleanPrimaryRed,
    onTertiaryContainer = CleanAlertBg,
    background = Color(0xFF141218), // standard dark background
    onBackground = Color(0xFFE6E1E5),
    surface = Color(0xFF211F24),
    onSurface = Color(0xFFE6E1E5),
    outline = Color(0xFF8C8A91),
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCAC4D0)
)

private val LightColorScheme = lightColorScheme(
    primary = CleanPrimaryPurple,
    onPrimary = Color.White,
    primaryContainer = CleanSoftPurpleBg,
    onPrimaryContainer = CleanPrimaryPurple,
    secondary = CleanSecondaryTeal,
    onSecondary = Color.White,
    secondaryContainer = CleanSecondaryViolet,
    onSecondaryContainer = CleanOnBackground,
    tertiary = CleanPrimaryRed,
    onTertiary = Color.White,
    tertiaryContainer = CleanAlertBg,
    onTertiaryContainer = CleanDarkRedText,
    background = CleanBackground,
    onBackground = CleanOnBackground,
    surface = CleanSurface,
    onSurface = CleanOnBackground,
    outline = CleanBorder,
    surfaceVariant = CleanActiveBackground,
    onSurfaceVariant = CleanSubtleGray
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Set default to false to prioritize Clean Minimalism branding
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
