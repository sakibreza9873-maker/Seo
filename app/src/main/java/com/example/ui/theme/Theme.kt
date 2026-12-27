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

// 0. Obsidian Glass (Default) — Signature SKRIPZO dark Soft Glassmorphism (Teal & Blue)
private val ObsidianGlassScheme = darkColorScheme(
    primary = SkripzoTealPrimary,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0x2814B8A6),
    onPrimaryContainer = Color(0xFF5EEAD4),
    secondary = SkripzoBlueSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0x283B82F6),
    onSecondaryContainer = Color(0xFF93C5FD),
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color(0xFF231602),
    tertiaryContainer = Color(0x24F59E0B),
    onTertiaryContainer = Color(0xFFFCD34D),
    background = SkripzoGlassBgPrimary,
    onBackground = SkripzoTextPrimary,
    surface = SkripzoGlassBgSecondary,
    onSurface = SkripzoTextPrimary,
    surfaceVariant = Color(0x14FFFFFF),
    onSurfaceVariant = SkripzoTextSecondary,
    surfaceContainerLowest = SkripzoGlassBgPrimary,
    surfaceContainerLow = Color(0xFF0F1522),
    surfaceContainer = Color(0xFF131B2A),
    surfaceContainerHigh = Color(0xFF192234),
    outline = SkripzoGlassBorderHairline,
    outlineVariant = Color(0x14FFFFFF),
    error = DarkDanger,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0x29EF4444),
    onErrorContainer = Color(0xFFFCA5A5)
)

// 1. Clean Paper — Soft editorial paper & authoritative studio blue
private val CleanPaperScheme = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color(0xFFF8FAFC),
    primaryContainer = Color(0xFFEAF2FF),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF059669),
    onSecondary = Color(0xFFF8FAFC),
    secondaryContainer = Color(0xFFE7F6EF),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = Color(0xFFD97706),
    onTertiary = Color(0xFFF8FAFC),
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFEEF2F6),
    onBackground = Color(0xFF111A2C),
    surface = Color(0xFFF8FAFC),
    onSurface = Color(0xFF111A2C),
    surfaceVariant = Color(0xFFE6ECF3),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFF8FAFC),
    surfaceContainerLow = Color(0xFFF3F6FA),
    surfaceContainer = Color(0xFFE9EEF5),
    surfaceContainerHigh = Color(0xFFDFE6F0),
    outline = Color(0xFFD6E0EC),
    outlineVariant = Color(0xFFD6E0EC),
    error = DangerRed,
    onError = Color(0xFFF8FAFC),
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

// 2. Blush Studio — Soft warm pearl canvas with signature Minesaf rose-crimson accents
private val BlushStudioScheme = lightColorScheme(
    primary = Color(0xFFE11D48),
    onPrimary = Color(0xFFFFF8F9),
    primaryContainer = Color(0xFFFEEBEF),
    onPrimaryContainer = Color(0xFF9F1239),
    secondary = Color(0xFF0D9488),
    onSecondary = Color(0xFFF8FCFB),
    secondaryContainer = Color(0xFFE6F6F4),
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = Color(0xFFD97706),
    onTertiary = Color(0xFFFFFBF4),
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFF6EDF0),
    onBackground = Color(0xFF1F1219),
    surface = Color(0xFFFCF7F9),
    onSurface = Color(0xFF1F1219),
    surfaceVariant = Color(0xFFF5E6EB),
    onSurfaceVariant = Color(0xFF6B4C59),
    surfaceContainerLowest = Color(0xFFFCF7F9),
    surfaceContainerLow = Color(0xFFF9F1F4),
    surfaceContainer = Color(0xFFF2E4E9),
    surfaceContainerHigh = Color(0xFFEAD7DE),
    outline = Color(0xFFE6CFD8),
    outlineVariant = Color(0xFFE6CFD8),
    error = DangerRed,
    onError = Color(0xFFFFF8F9),
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

// 3. Mint Breeze — Eye-comfort muted botanical mint-grey & delicate off-white cards
private val MintBreezeScheme = lightColorScheme(
    primary = Color(0xFF0F9D6E),
    onPrimary = Color(0xFFF8FCFA),
    primaryContainer = Color(0xFFE0F2EA),
    onPrimaryContainer = Color(0xFF0A6E4D),
    secondary = Color(0xFF0284C7),
    onSecondary = Color(0xFFF8FCFA),
    secondaryContainer = Color(0xFFE5F3FB),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = Color(0xFFD97706),
    onTertiary = Color(0xFFF8FCFA),
    tertiaryContainer = Color(0xFFFAF0DC),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFEDF6F2),
    onBackground = Color(0xFF10231C),
    surface = Color(0xFFF8FCFA),
    onSurface = Color(0xFF10231C),
    surfaceVariant = Color(0xFFE5F1EC),
    onSurfaceVariant = Color(0xFF4A635A),
    surfaceContainerLowest = Color(0xFFF8FCFA),
    surfaceContainerLow = Color(0xFFF4FAF7),
    surfaceContainer = Color(0xFFE7F2ED),
    surfaceContainerHigh = Color(0xFFDAEBE4),
    outline = Color(0xFFDCECE5),
    outlineVariant = Color(0xFFDCECE5),
    error = DangerRed,
    onError = Color(0xFFF8FCFA),
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

// 4. Sky Slate — Cool Nordic muted slate with sharp studio indigo
private val SkySlateScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color(0xFFF7F9FD),
    primaryContainer = Color(0xFFEAEFFE),
    onPrimaryContainer = Color(0xFF312E81),
    secondary = Color(0xFF0891B2),
    onSecondary = Color(0xFFF7F9FD),
    secondaryContainer = Color(0xFFE4F6FA),
    onSecondaryContainer = Color(0xFF155E75),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color(0xFFF7F9FD),
    tertiaryContainer = Color(0xFFF0ECFE),
    onTertiaryContainer = Color(0xFF4C1D95),
    background = Color(0xFFECF1F8),
    onBackground = Color(0xFF111A2C),
    surface = Color(0xFFF7F9FD),
    onSurface = Color(0xFF111A2C),
    surfaceVariant = Color(0xFFE4EAF4),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFF7F9FD),
    surfaceContainerLow = Color(0xFFF2F5FB),
    surfaceContainer = Color(0xFFE8EEF7),
    surfaceContainerHigh = Color(0xFFDDE5F2),
    outline = Color(0xFFD2DCEB),
    outlineVariant = Color(0xFFD2DCEB),
    error = DangerRed,
    onError = Color(0xFFF7F9FD),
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
    ThemeMode.OBSIDIAN_GLASS -> MinesafThemeVisualSpec(
        mode = mode,
        isDark = true,
        colorScheme = ObsidianGlassScheme,
        brandGradientStart = SkripzoTealPrimary,
        brandGradientEnd = SkripzoBlueSecondary,
        glowStart = SkripzoTealBright,
        glowEnd = SkripzoBlueBright,
        ambientTopGlow = Color(0x2614B8A6),
        ambientBottomGlow = Color(0x243B82F6),
        previewCanvas = SkripzoGlassBgPrimary,
        previewSurface = Color(0xFF1A2233),
        previewAccent = SkripzoTealPrimary,
        previewSecondary = SkripzoBlueSecondary
    )
    ThemeMode.CLEAN_PAPER -> MinesafThemeVisualSpec(
        mode = mode,
        isDark = false,
        colorScheme = CleanPaperScheme,
        brandGradientStart = Color(0xFF2563EB),
        brandGradientEnd = Color(0xFF1D4ED8),
        glowStart = Color(0xFF2563EB),
        glowEnd = Color(0xFF3B82F6),
        ambientTopGlow = Color(0x0B1D4ED8),
        ambientBottomGlow = Color(0x09059669),
        previewCanvas = Color(0xFFEEF2F6),
        previewSurface = Color(0xFFF8FAFC),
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
        ambientTopGlow = Color(0x0CE11D48),
        ambientBottomGlow = Color(0x090D9488),
        previewCanvas = Color(0xFFF6EDF0),
        previewSurface = Color(0xFFFCF7F9),
        previewAccent = Color(0xFFE11D48),
        previewSecondary = Color(0xFF0D9488)
    )
    ThemeMode.MINT_BREEZE -> MinesafThemeVisualSpec(
        mode = mode,
        isDark = false,
        colorScheme = MintBreezeScheme,
        brandGradientStart = Color(0xFF0F9D6E),
        brandGradientEnd = Color(0xFF0B7E58),
        glowStart = Color(0xFF0F9D6E),
        glowEnd = Color(0xFF10B981),
        ambientTopGlow = Color(0x100F9D6E),
        ambientBottomGlow = Color(0x0C0284C7),
        previewCanvas = Color(0xFFEDF6F2),
        previewSurface = Color(0xFFF8FCFA),
        previewAccent = Color(0xFF0F9D6E),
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
        ambientTopGlow = Color(0x0C4F46E5),
        ambientBottomGlow = Color(0x090891B2),
        previewCanvas = Color(0xFFECF1F8),
        previewSurface = Color(0xFFF7F9FD),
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

val LocalMinesafDarkTheme = staticCompositionLocalOf { true }
val LocalMinesafThemeSpec = staticCompositionLocalOf { themeVisualSpec(ThemeMode.DEFAULT) }

val MinesafShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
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
