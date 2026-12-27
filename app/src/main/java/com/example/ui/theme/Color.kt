package com.example.ui.theme

import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// =============================================================================
// Minesaf AI Core Semantic Color Tokens (Backward-Compatible Constants)
// =============================================================================
val LightBackground = Color(0xFFEDF6F2)
val LightCardSurface = Color(0xFFF8FCFA)
val SoftCanvasTint = Color(0xFFE7F2ED)
val LightSurfaceVariant = Color(0xFFE5F1EC)
val LightHighlightTint = Color(0xFFE0F2EA)
val LightBorder = Color(0xFFDCECE5)

val MinesafPrimaryRed = Color(0xFFE11D48)
val MinesafPrimaryRedDeep = Color(0xFFBE123C)
val MinesafOnHighlight = Color(0xFF9F1239)

val DeepInk = Color(0xFF10231C)
val MutedSlate = Color(0xFF4A635A)
val SoftGray = Color(0xFF5D766D)

// Preserved semantic tokens
val BrandCobalt = Color(0xFF1D4ED8)
val BrandViolet = Color(0xFF4F46E5)
val BrandAqua = Color(0xFFD97706)
val BrandMint = Color(0xFF059669)

val ElectricViolet = MinesafPrimaryRed
val ElectricIndigo = MinesafPrimaryRedDeep
val ElectricVioletContainer = LightHighlightTint
val OnElectricVioletContainer = MinesafOnHighlight
val CrispMint = BrandMint
val CrispMintContainer = Color(0xFFECFDF5)
val OnCrispMintContainer = Color(0xFF065F46)
val CrispCyan = BrandAqua
val CrispCyanContainer = Color(0xFFFEF3C7)

val DangerRed = Color(0xFFDC2626)
val DangerContainer = Color(0xFFFEF2F2)
val WarningAmber = Color(0xFFD97706)
val WarningContainer = Color(0xFFFEF3C7)

// Dark reference tokens
val ObsidianVoid = Color(0xFF0F0F12)
val ObsidianDeep = Color(0xFF141419)
val ObsidianGlassSurface = Color(0xFF18181F)
val ObsidianGlassVariant = Color(0xFF22222B)
val ObsidianGlassHigh = Color(0xFF2B2B36)
val ObsidianGlassBorder = Color(0xFF2D2D38)
val ObsidianGlassBorderSoft = Color(0xFF24242E)

val ObsidianCyan = Color(0xFFFF3B5C)
val ObsidianIndigo = Color(0xFFE11D48)
val ObsidianEmerald = Color(0xFF34D399)
val ObsidianAmber = Color(0xFFFBBF24)

val ObsidianSnow = Color(0xFFF8FAFC)
val ObsidianMist = Color(0xFF94A3B8)
val ObsidianMuted = Color(0xFF64748B)

val DarkBackground = ObsidianVoid
val DarkCardSurface = ObsidianGlassSurface
val DarkSurfaceVariant = ObsidianGlassVariant
val DarkBorder = ObsidianGlassBorder
val DarkViolet = ObsidianCyan
val DarkVioletContainer = Color(0xFF2E121A)
val OnDarkVioletContainer = Color(0xFFFFD6DF)
val DarkMint = ObsidianEmerald
val DarkMintContainer = Color(0xFF0D2B22)
val OnDarkMintContainer = Color(0xFFA7F3D0)
val DarkCyan = ObsidianAmber
val DarkInk = ObsidianSnow
val DarkSlate = ObsidianMist
val DarkDanger = Color(0xFFF87171)
val DarkDangerContainer = Color(0xFF3B1316)

// =============================================================================
// Obsidian Soft Glassmorphism Signature Palette (Default SKRIPZO Theme)
// =============================================================================
val SkripzoGlassBgPrimary = Color(0xFF0B0F17)
val SkripzoGlassBgSecondary = Color(0xFF111827)
val SkripzoGlassSurfaceFill = Color(0x0FFFFFFF)       // rgba(255,255,255,0.06)
val SkripzoGlassSurfaceHover = Color(0x17FFFFFF)      // rgba(255,255,255,0.09)
val SkripzoGlassBorderHairline = Color(0x1FFFFFFF)    // rgba(255,255,255,0.12)
val SkripzoGlassBorderSpecular = Color(0x33FFFFFF)    // rgba(255,255,255,0.20)
val SkripzoTealPrimary = Color(0xFF14B8A6)
val SkripzoTealBright = Color(0xFF2DD4BF)
val SkripzoTealDeep = Color(0xFF0D9488)
val SkripzoBlueSecondary = Color(0xFF3B82F6)
val SkripzoBlueBright = Color(0xFF60A5FA)
val SkripzoTextPrimary = Color(0xFFF8FAFC)
val SkripzoTextSecondary = Color(0xFF94A3B8)

/**
 * Checks whether the device has reduced/disabled animations in System Accessibility settings.
 */
@Composable
fun rememberSkripzoReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Theme-aware semantic pill colors (container to content) so badges stay crisp in dark & light glass.
 */
fun skripzoSuccessColors(isDark: Boolean): Pair<Color, Color> =
    if (isDark) Color(0x2414B8A6) to Color(0xFF5EEAD4)
    else Color(0xFFECFDF5) to Color(0xFF047857)

fun skripzoSuccessBorder(isDark: Boolean): Color =
    if (isDark) Color(0x552DD4BF) else Color(0xFFA7F3D0)

fun skripzoWarningColors(isDark: Boolean): Pair<Color, Color> =
    if (isDark) Color(0x24F59E0B) to Color(0xFFFCD34D)
    else Color(0xFFFFFBEB) to Color(0xFFB45309)

fun skripzoWarningBorder(isDark: Boolean): Color =
    if (isDark) Color(0x55FBBF24) else Color(0xFFFCD34D)

fun skripzoDangerColors(isDark: Boolean): Pair<Color, Color> =
    if (isDark) Color(0x24EF4444) to Color(0xFFFCA5A5)
    else Color(0xFFFEF2F2) to Color(0xFFDC2626)

fun skripzoDangerBorder(isDark: Boolean): Color =
    if (isDark) Color(0x55F87171) else Color(0xFFFCA5A5)

fun skripzoInfoColors(isDark: Boolean): Pair<Color, Color> =
    if (isDark) Color(0x243B82F6) to Color(0xFF93C5FD)
    else Color(0xFFEFF6FF) to Color(0xFF1D4ED8)

fun skripzoInfoBorder(isDark: Boolean): Color =
    if (isDark) Color(0x5560A5FA) else Color(0xFFBFDBFE)

/**
 * Soft-Glass frosted surface color:
 * - On dark Obsidian Glass themes, cards use crisp translucent white glass (6% white over #0B0F17)
 *   and floating bars/sheets use deep frosted slate (#111827 at high opacity) for razor-sharp legibility.
 * - On light themes, cards use airy translucent white glass.
 */
@Composable
fun minesafGlassSurfaceColor(
    isDark: Boolean,
    elevated: Boolean = false
): Color {
    val surface = MaterialTheme.colorScheme.surface
    return when {
        isDark && elevated -> surface.copy(alpha = 0.90f)
        isDark -> surface.copy(alpha = 0.72f)
        elevated -> surface.copy(alpha = 0.95f)
        else -> surface.copy(alpha = 0.90f)
    }
}

/**
 * Frosted sheet / dialog container color that maintains clear depth and crisp text contrast.
 */
@Composable
fun minesafGlassSheetColor(isDark: Boolean): Color =
    MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.97f else 0.98f)

/**
 * Dynamic primary action gradient adapted to the active Minesaf AI Theme.
 */
@Composable
fun minesafBrandGradient(): Brush {
    val spec = LocalMinesafThemeSpec.current
    return Brush.horizontalGradient(
        colors = listOf(spec.brandGradientStart, spec.brandGradientEnd)
    )
}

/**
 * Dynamic active underline accent for navigation and tab indicators.
 */
@Composable
fun minesafGlowUnderlineBrush(): Brush {
    val spec = LocalMinesafThemeSpec.current
    return Brush.horizontalGradient(
        colors = listOf(spec.glowStart, spec.glowEnd)
    )
}

/**
 * Subtle rim border for navigation bars adapted to the active theme.
 */
@Composable
fun minesafNavPillRimBrush(isDark: Boolean): Brush {
    val outline = MaterialTheme.colorScheme.outlineVariant
    val highlight = if (isDark) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    }
    return Brush.linearGradient(
        colors = listOf(highlight, outline, outline)
    )
}

/**
 * Soft-Glass hairline border with subtle top specular highlight adapted to active theme.
 */
@Composable
fun minesafGlassBorderBrush(
    isDark: Boolean,
    highlighted: Boolean = false
): Brush {
    val scheme = MaterialTheme.colorScheme
    return if (highlighted) {
        Brush.linearGradient(
            colors = listOf(
                scheme.primary.copy(alpha = if (isDark) 0.65f else 0.48f),
                scheme.secondary.copy(alpha = if (isDark) 0.42f else 0.28f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                if (isDark) scheme.onSurface.copy(alpha = 0.14f) else scheme.surface.copy(alpha = 0.85f),
                if (isDark) scheme.outlineVariant.copy(alpha = 0.70f) else scheme.outlineVariant,
                if (isDark) scheme.outlineVariant.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.85f)
            )
        )
    }
}

/**
 * Specular edge divider hairline for app bars and sticky action docks.
 */
@Composable
fun minesafSpecularTopHighlight(isDark: Boolean): Brush {
    val scheme = MaterialTheme.colorScheme
    val outline = scheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.92f)
    val specular = if (isDark) scheme.onSurface.copy(alpha = 0.14f) else scheme.surface.copy(alpha = 0.85f)
    return Brush.horizontalGradient(
        colors = listOf(outline, specular, outline)
    )
}

/**
 * Frosted glass app bar surface gradient matching the active theme.
 */
@Composable
fun minesafSubtleHeaderGradient(isDark: Boolean): Brush {
    val top = if (isDark) {
        MaterialTheme.colorScheme.background.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    }
    val bottom = if (isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.80f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
    }
    return Brush.verticalGradient(
        colors = listOf(top, bottom)
    )
}

/**
 * Whisper-clean Soft Glass vertical top sheen for cards.
 */
fun minesafGlassSheenBrush(isDark: Boolean): Brush = Brush.verticalGradient(
    colors = if (isDark) {
        listOf(Color.White.copy(alpha = 0.065f), Color.White.copy(alpha = 0.015f), Color.Transparent)
    } else {
        listOf(Color.White.copy(alpha = 0.36f), Color.Transparent)
    }
)

/**
 * Soft ambient backdrop radial glow — adds atmospheric teal/blue depth behind frosted glass surfaces.
 */
fun minesafAmbientTopGlow(
    @Suppress("UNUSED_PARAMETER") isDark: Boolean,
    radius: Float,
    tint: Color = Color(0x2214B8A6)
): Brush = Brush.radialGradient(
    colors = listOf(tint, Color.Transparent),
    center = Offset(0f, 0f),
    radius = radius.coerceAtLeast(1f)
)

fun minesafAmbientBottomGlow(
    @Suppress("UNUSED_PARAMETER") isDark: Boolean,
    width: Float,
    height: Float,
    radius: Float,
    tint: Color = Color(0x1E3B82F6)
): Brush = Brush.radialGradient(
    colors = listOf(tint, Color.Transparent),
    center = Offset(width, height * 0.88f),
    radius = radius.coerceAtLeast(1f)
)

