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

val LocalMinesafDarkTheme = staticCompositionLocalOf { true }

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
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBackground,
    onBackground = DeepInk,
    surface = LightCardSurface,
    onSurface = DeepInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = SoftCanvasTint,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFDCE5F2),
    outline = LightBorder,
    outlineVariant = SoftGray,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

private val MinesafDarkColorScheme = darkColorScheme(
    primary = ObsidianCyan,
    onPrimary = Color(0xFF041322),
    primaryContainer = DarkVioletContainer,
    onPrimaryContainer = OnDarkVioletContainer,
    secondary = ObsidianEmerald,
    onSecondary = Color(0xFF042218),
    secondaryContainer = DarkMintContainer,
    onSecondaryContainer = OnDarkMintContainer,
    tertiary = ObsidianAmber,
    onTertiary = Color(0xFF281904),
    tertiaryContainer = Color(0x2EFBBF24),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = ObsidianVoid,
    onBackground = ObsidianSnow,
    surface = ObsidianGlassSurface,
    onSurface = ObsidianSnow,
    surfaceVariant = ObsidianGlassVariant,
    onSurfaceVariant = ObsidianMist,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianDeep,
    surfaceContainer = ObsidianGlassSurface,
    surfaceContainerHigh = ObsidianGlassHigh,
    outline = ObsidianGlassBorder,
    outlineVariant = ObsidianGlassBorderSoft,
    error = DarkDanger,
    onError = Color(0xFF450A0A),
    errorContainer = DarkDangerContainer,
    onErrorContainer = Color(0xFFFECACA)
)

// Sleek Obsidian Glassmorphism rounded geometry
val MinesafShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MinesafTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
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
