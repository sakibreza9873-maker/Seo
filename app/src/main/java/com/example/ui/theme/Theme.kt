package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

@Immutable
data class MinesafThemeVisualSpec(
    val mode: ThemeMode,
    val isDark: Boolean,
    val colorScheme: ColorScheme,
    val brandGradientStart: Color,
    val brandGradientEnd: Color,
    val glowStart: Color,
    val glowEnd: Color,
    val ambientTopGlow: Color,
    val ambientBottomGlow: Color,
    val previewCanvas: Color,
    val previewSurface: Color,
    val previewAccent: Color,
    val previewSecondary: Color
)

// 1. Clean Paper (Default) — Crisp editorial neutral white & authoritative studio blue
private val CleanPaperScheme = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEFF6FF),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECFDF5),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF1F6),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFAFC),
    surfaceContainer = Color(0xFFF1F3F7),
    surfaceContainerHigh = Color(0xFFE6EBF2),
    outline = Color(0xFFE2E8F0),
    outlineVariant = Color(0xFFD8E0EC),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

// 2. Blush Studio — Warm pearl canvas with signature Minesaf rose-crimson accents
private val BlushStudioScheme = lightColorScheme(
    primary = Color(0xFFE11D48),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFF1F2),
    onPrimaryContainer = Color(0xFF9F1239),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0FDFA),
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFFDF6F8),
    onBackground = Color(0xFF1F1219),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F1219),
    surfaceVariant = Color(0xFFFCEEF2),
    onSurfaceVariant = Color(0xFF6B4C59),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFAFB),
    surfaceContainer = Color(0xFFFBECEF),
    surfaceContainerHigh = Color(0xFFF7DFE6),
    outline = Color(0xFFF1D4DD),
    outlineVariant = Color(0xFFEAC5D0),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

// 3. Mint Breeze — Fresh airy botanical emerald & crisp paper white
private val MintBreezeScheme = lightColorScheme(
    primary = Color(0xFF047857),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECFDF5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0F9FF),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFF4FAF7),
    onBackground = Color(0xFF0B221A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0B221A),
    surfaceVariant = Color(0xFFE7F5EE),
    onSurfaceVariant = Color(0xFF3E6254),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FCFA),
    surfaceContainer = Color(0xFFECF7F1),
    surfaceContainerHigh = Color(0xFFDDEDE5),
    outline = Color(0xFFCDE7DA),
    outlineVariant = Color(0xFFBBDCCD),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

// 4. Sky Slate — Cool Nordic ice slate with sharp studio indigo
private val SkySlateScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEF2FF),
    onPrimaryContainer = Color(0xFF312E81),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECFEFF),
    onSecondaryContainer = Color(0xFF155E75),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF5F3FF),
    onTertiaryContainer = Color(0xFF4C1D95),
    background = Color(0xFFF3F6FB),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE9EEF8),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFE),
    surfaceContainer = Color(0xFFEDF1F9),
    surfaceContainerHigh = Color(0xFFE1E8F4),
    outline = Color(0xFFD6E0F0),
    outlineVariant = Color(0xFFC8D5EA),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

// 5. Obsidian Gold — Luxury matte obsidian canvas with luminous champagne gold
private val ObsidianGoldScheme = darkColorScheme(
    primary = Color(0xFFEAB308),
    onPrimary = Color(0xFF1A1200),
    primaryContainer = Color(0xFF2D220A),
    onPrimaryContainer = Color(0xFFFEF08A),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF042218),
    secondaryContainer = Color(0xFF0D2B22),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color(0xFF231602),
    tertiaryContainer = Color(0xFF332109),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = Color(0xFF0C0B0E),
    onBackground = Color(0xFFFAF7F0),
    surface = Color(0xFF16141A),
    onSurface = Color(0xFFFAF7F0),
    surfaceVariant = Color(0xFF211E25),
    onSurfaceVariant = Color(0xFFB3AA99),
    surfaceContainerLowest = Color(0xFF0C0B0E),
    surfaceContainerLow = Color(0xFF131117),
    surfaceContainer = Color(0xFF18161C),
    surfaceContainerHigh = Color(0xFF262229),
    outline = Color(0xFF362E22),
    outlineVariant = Color(0xFF2B251C),
    error = DarkDanger,
    onError = Color(0xFF450A0A),
    errorContainer = DarkDangerContainer,
    onErrorContainer = Color(0xFFFECACA)
)

// 6. Neon Night — Deep cyber midnight canvas with electric cyan & violet accents
private val NeonNightScheme = darkColorScheme(
    primary = Color(0xFF22D3EE),
    onPrimary = Color(0xFF031926),
    primaryContainer = Color(0xFF0C2A3E),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = Color(0xFFC084FC),
    onSecondary = Color(0xFF220A38),
    secondaryContainer = Color(0xFF261442),
    onSecondaryContainer = Color(0xFFE9D5FF),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF042218),
    tertiaryContainer = Color(0xFF0D2E25),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = Color(0xFF080C18),
    onBackground = Color(0xFFF1F5FF),
    surface = Color(0xFF10172B),
    onSurface = Color(0xFFF1F5FF),
    surfaceVariant = Color(0xFF1A2340),
    onSurfaceVariant = Color(0xFF94A5CC),
    surfaceContainerLowest = Color(0xFF080C18),
    surfaceContainerLow = Color(0xFF0E1426),
    surfaceContainer = Color(0xFF131B32),
    surfaceContainerHigh = Color(0xFF1F2B4D),
    outline = Color(0xFF26365E),
    outlineVariant = Color(0xFF1E2B4D),
    error = DarkDanger,
    onError = Color(0xFF450A0A),
    errorContainer = DarkDangerContainer,
    onErrorContainer = Color(0xFFFECACA)
)

// 7. Midnight Rose — Sleek YouTube Studio dark charcoal with crisp crimson accents
private val MidnightRoseScheme = darkColorScheme(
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

fun themeVisualSpec(mode: ThemeMode): MinesafThemeVisualSpec = when (mode) {
    ThemeMode.CLEAN_PAPER -> MinesafThemeVisualSpec(
        mode = mode,
        isDark = false,
        colorScheme = CleanPaperScheme,
        brandGradientStart = Color(0xFF2563EB),
        brandGradientEnd = Color(0xFF1D4ED8),
        glowStart = Color(0xFF2563EB),
        glowEnd = Color(0xFF3B82F6),
        ambientTopGlow = Color.Transparent,
        ambientBottomGlow = Color.Transparent,
        previewCanvas = Color(0xFFF7F8FA),
        previewSurface = Color(0xFFFFFFFF),
        previewAccent = Color(0xFF1D4ED8),
        previewSecondary = Color(0xFF059669)
    )
    ThemeMode.BLUSH_STUDIO -> MinesafThemeVisualSpec(
        mode = mode,
        isDark = false,
        colorScheme = BlushStudioScheme,
        brandGradientStart = Color(0xFFF43F5E),
        brandGradientEnd = Color(0xFFBE123C),
        glowStart = Color(0xFFE11D48),
        glowEnd = Color(0xFFFB7185),
        ambientTopGlow = Color.Transparent,
        ambientBottomGlow = Color.Transparent,
        previewCanvas = Color(0xFFFDF6F8),
        previewSurface = Color(0xFFFFFFFF),
        previewAccent = Color(0xFFE11D48),
        previewSecondary = Color(0xFF0D9488)
    )
    ThemeMode.MINT_BREEZE -> MinesafThemeVisualSpec(
        mode = mode,
        isDark = false,
        colorScheme = MintBreezeScheme,
        brandGradientStart = Color(0xFF059669),
        brandGradientEnd = Color(0xFF047857),
        glowStart = Color(0xFF059669),
        glowEnd = Color(0xFF10B981),
        ambientTopGlow = Color.Transparent,
        ambientBottomGlow = Color.Transparent,
        previewCanvas = Color(0xFFF4FAF7),
        previewSurface = Color(0xFFFFFFFF),
        previewAccent = Color(0xFF047857),
        previewSecondary = Color(0xFF0284C7)
    )
    ThemeMode.SKY_SLATE -> MinesafThemeVisualSpec(
        mode = mode,
        isDark = false,
        colorScheme = SkySlateScheme,
        brandGradientStart = Color(0xFF6366F1),
        brandGradientEnd = Color(0xFF4338CA),
        glowStart = Color(0xFF4F46E5),
        glowEnd = Color(0xFF818CF8),
        ambientTopGlow = Color.Transparent,
        ambientBottomGlow = Color.Transparent,
        previewCanvas = Color(0xFFF3F6FB),
        previewSurface = Color(0xFFFFFFFF),
        previewAccent = Color(0xFF4F46E5),
        previewSecondary = Color(0xFF0891B2)
    )
    ThemeMode.OBSIDIAN_GOLD -> MinesafThemeVisualSpec(
        mode = mode,
        isDark = true,
        colorScheme = ObsidianGoldScheme,
        brandGradientStart = Color(0xFFFACC15),
        brandGradientEnd = Color(0xFFD97706),
        glowStart = Color(0xFFFACC15),
        glowEnd = Color(0xFFF59E0B),
        ambientTopGlow = Color(0x12EAB308),
        ambientBottomGlow = Color(0x0AD97706),
        previewCanvas = Color(0xFF0C0B0E),
        previewSurface = Color(0xFF1D1A21),
        previewAccent = Color(0xFFEAB308),
        previewSecondary = Color(0xFF34D399)
    )
    ThemeMode.NEON_NIGHT -> MinesafThemeVisualSpec(
        mode = mode,
        isDark = true,
        colorScheme = NeonNightScheme,
        brandGradientStart = Color(0xFF22D3EE),
        brandGradientEnd = Color(0xFF38BDF8),
        glowStart = Color(0xFF22D3EE),
        glowEnd = Color(0xFFC084FC),
        ambientTopGlow = Color(0x1422D3EE),
        ambientBottomGlow = Color(0x12A855F7),
        previewCanvas = Color(0xFF080C18),
        previewSurface = Color(0xFF141D36),
        previewAccent = Color(0xFF22D3EE),
        previewSecondary = Color(0xFFC084FC)
    )
    ThemeMode.MIDNIGHT_ROSE -> MinesafThemeVisualSpec(
        mode = mode,
        isDark = true,
        colorScheme = MidnightRoseScheme,
        brandGradientStart = Color(0xFFFF3B5C),
        brandGradientEnd = Color(0xFFE11D48),
        glowStart = Color(0xFFFF3B5C),
        glowEnd = Color(0xFFE11D48),
        ambientTopGlow = Color(0x0EE11D48),
        ambientBottomGlow = Color(0x0A3B82F6),
        previewCanvas = Color(0xFF0F0F12),
        previewSurface = Color(0xFF1E1E27),
        previewAccent = Color(0xFFFF3B5C),
        previewSecondary = Color(0xFF34D399)
    )
}

val LocalMinesafDarkTheme = staticCompositionLocalOf { false }
val LocalMinesafThemeSpec = staticCompositionLocalOf { themeVisualSpec(ThemeMode.DEFAULT) }

val MinesafShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun MinesafTheme(
    themeMode: ThemeMode = ThemeMode.DEFAULT,
    content: @Composable () -> Unit
) {
    val spec = themeVisualSpec(themeMode)
    val isDark = spec.isDark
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

    CompositionLocalProvider(
        LocalMinesafDarkTheme provides isDark,
        LocalMinesafThemeSpec provides spec
    ) {
        MaterialTheme(
            colorScheme = spec.colorScheme,
            typography = MinesafTypography,
            shapes = MinesafShapes,
            content = content
        )
    }
}
