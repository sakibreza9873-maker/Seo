package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

val LocalMinesafDarkTheme = staticCompositionLocalOf { false }

private val MinesafLightColorScheme = lightColorScheme(
    primary = BrandCobalt,
    onPrimary = Color.White,
    primaryContainer = ElectricVioletContainer,
    onPrimaryContainer = OnElectricVioletContainer,
    secondary = CrispMint,
    onSecondary = Color.White,
    secondaryContainer = CrispMintContainer,
    onSecondaryContainer = OnCrispMintContainer,
    tertiary = BrandAqua,
    onTertiary = Color.White,
    tertiaryContainer = CrispCyanContainer,
    onTertiaryContainer = Color(0xFF5A3B12),
    background = LightBackground,
    onBackground = DeepInk,
    surface = LightCardSurface,
    onSurface = DeepInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = LightCardSurface,
    surfaceContainerLow = SoftCanvasTint,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE6E2D8),
    outline = LightBorder,
    outlineVariant = SoftGray,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

private val MinesafDarkColorScheme = darkColorScheme(
    primary = DarkViolet,
    onPrimary = Color(0xFF0A162B),
    primaryContainer = DarkVioletContainer,
    onPrimaryContainer = OnDarkVioletContainer,
    secondary = DarkMint,
    onSecondary = Color(0xFF06261B),
    secondaryContainer = DarkMintContainer,
    onSecondaryContainer = OnDarkMintContainer,
    tertiary = DarkCyan,
    onTertiary = Color(0xFF2B1C06),
    tertiaryContainer = Color(0xFF3A2912),
    onTertiaryContainer = Color(0xFFF6E7D1),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkCardSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkSlate,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkCardSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = Color(0xFF283142),
    outline = DarkBorder,
    outlineVariant = Color(0xFF3E4A60),
    error = DarkDanger,
    onError = Color(0xFF4C0519),
    errorContainer = DarkDangerContainer,
    onErrorContainer = DarkDanger
)

// Crisp Classic architectural radii
val MinesafShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(14.dp)
)

@Composable
fun MinesafTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) MinesafDarkColorScheme else MinesafLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalMinesafDarkTheme provides isDark) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MinesafTypography,
            shapes = MinesafShapes,
            content = content
        )
    }
}
