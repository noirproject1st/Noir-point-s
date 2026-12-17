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
import com.example.model.ThemeMode

private val NoirDarkColorScheme = darkColorScheme(
    primary = ElectricPurple,
    onPrimary = Color.White,
    primaryContainer = DeepVioletContainer,
    onPrimaryContainer = RadiantViolet,
    secondary = SubtleIceBlue,
    onSecondary = Color(0xFF041C2C),
    secondaryContainer = DeepBlueContainer,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = BooyahGold,
    onTertiary = Color(0xFF1E1200),
    background = NoirBgDark,
    onBackground = TextPrimaryDark,
    surface = NoirSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = NoirSurfaceElevatedDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = NoirSurfaceDark,
    surfaceContainer = NoirSurfaceElevatedDark,
    surfaceContainerHigh = NoirSurfaceVariantDark,
    outline = NoirBorderDark,
    outlineVariant = Color(0xFF232338),
    error = DangerCrimson,
    onError = Color.White
)

private val NoirLightColorScheme = lightColorScheme(
    primary = ElectricPurpleLight,
    onPrimary = Color.White,
    primaryContainer = LightVioletContainer,
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = SubtleBlueLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = NoirBgLight,
    onBackground = TextPrimaryLight,
    surface = NoirSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = NoirSurfaceElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = NoirSurfaceLight,
    surfaceContainer = NoirSurfaceElevatedLight,
    surfaceContainerHigh = Color(0xFFE4E5F1),
    outline = NoirBorderLight,
    outlineVariant = Color(0xFFE5E7EB),
    error = Color(0xFFDC2626),
    onError = Color.White
)

val NoirShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NoirPointsTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) NoirDarkColorScheme else NoirLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !useDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NoirTypography,
        shapes = NoirShapes,
        content = content
    )
}
