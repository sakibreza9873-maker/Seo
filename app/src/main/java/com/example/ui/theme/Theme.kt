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
    primary = MinesafPrimaryRed,                  // Signature crimson accent
    onPrimary = Color.White,
    primaryContainer = LightHighlightTint,        // Clean soft rose highlight (#FFF1F2)
    onPrimaryContainer = MinesafOnHighlight,
    secondary = CrispMint,                        // Emerald verified / ad-free accent
    onSecondary = Color.White,
    secondaryContainer = CrispMintContainer,
    onSecondaryContainer = OnCrispMintContainer,
    tertiary = BrandAqua,
    onTertiary = Color.White,
    tertiaryContainer = CrispCyanContainer,
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBackground,                 // #F7F8FA crisp neutral canvas
    onBackground = DeepInk,                       // #0F172A crisp primary ink
    surface = LightCardSurface,                   // #FFFFFF pure elevated surface
    onSurface = DeepInk,
    surfaceVariant = LightSurfaceVariant,         // #F1F3F6 subtle tonal container
    onSurfaceVariant = MutedSlate,                // #475569 clean secondary ink
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFAFC),
    surfaceContainer = SoftCanvasTint,            // #F1F3F6
    surfaceContainerHigh = Color(0xFFE9ECEF),
    outline = LightBorder,                        // #E5E7EB crisp neutral border
    outlineVariant = Color(0xFFE2E8F0),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

private val MinesafDarkColorScheme = darkColorScheme(
    primary = ObsidianCyan,
    onPrimary = Color.White,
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

val MinesafShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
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
