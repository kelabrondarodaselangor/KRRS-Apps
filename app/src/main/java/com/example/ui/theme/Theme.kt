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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val KrrsLightColorScheme = lightColorScheme(
    primary = KrrsNavy,
    onPrimary = KrrsWhite,
    primaryContainer = KrrsNavyLight,
    onPrimaryContainer = KrrsWhite,
    secondary = KrrsTurquoise,
    onSecondary = KrrsNavyDark,
    secondaryContainer = KrrsTurquoiseSoft,
    onSecondaryContainer = KrrsNavy,
    tertiary = KrrsInfo,
    onTertiary = KrrsWhite,
    background = KrrsBackground,
    onBackground = KrrsDarkText,
    surface = KrrsWhite,
    onSurface = KrrsDarkText,
    surfaceVariant = Color(0xFFEBF0F7),
    onSurfaceVariant = KrrsSecondaryText,
    outline = KrrsBorder,
    outlineVariant = Color(0xFFD5DCE6),
    error = KrrsError,
    onError = KrrsWhite
)

private val KrrsDarkColorScheme = darkColorScheme(
    primary = KrrsTurquoise,
    onPrimary = KrrsNavyDark,
    primaryContainer = KrrsNavyLight,
    onPrimaryContainer = KrrsWhite,
    secondary = KrrsTurquoise,
    onSecondary = KrrsNavyDark,
    secondaryContainer = KrrsDarkSurfaceVariant,
    onSecondaryContainer = KrrsTurquoise,
    background = KrrsDarkBackground,
    onBackground = KrrsDarkOnSurface,
    surface = KrrsDarkSurface,
    onSurface = KrrsDarkOnSurface,
    surfaceVariant = KrrsDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF283C5F),
    error = KrrsError,
    onError = KrrsWhite
)

val KrrsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KrrsTheme(
    darkTheme: Boolean = false, // Brand defaults to light corporate MySyarikat-inspired theme
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KrrsDarkColorScheme else KrrsLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KrrsTypography,
        shapes = KrrsShapes,
        content = content
    )
}
