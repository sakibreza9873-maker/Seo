package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =============================================================================
// Minesaf AI Core Semantic Color Tokens (Backward-Compatible Constants)
// =============================================================================
val LightBackground = Color(0xFFF7F8FA)
val LightCardSurface = Color(0xFFFFFFFF)
val SoftCanvasTint = Color(0xFFF1F3F6)
val LightSurfaceVariant = Color(0xFFF1F3F6)
val LightHighlightTint = Color(0xFFFFF1F2)
val LightBorder = Color(0xFFE5E7EB)

val MinesafPrimaryRed = Color(0xFFE11D48)
val MinesafPrimaryRedDeep = Color(0xFFBE123C)
val MinesafOnHighlight = Color(0xFF9F1239)

val DeepInk = Color(0xFF0F172A)
val MutedSlate = Color(0xFF475569)
val SoftGray = Color(0xFF64748B)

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
    val outline = MaterialTheme.colorScheme.outline
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    return Brush.linearGradient(
        colors = listOf(outline, outlineVariant, outline)
    )
}

/**
 * Crisp Fluent/M3 1dp hairline border for cards and panels adapted to the active theme.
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
                scheme.primary.copy(alpha = if (isDark) 0.55f else 0.42f),
                scheme.primary.copy(alpha = if (isDark) 0.30f else 0.24f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(scheme.outline, scheme.outlineVariant)
        )
    }
}

/**
 * Ultra-crisp divider hairline for app bars and sticky action docks.
 */
@Composable
fun minesafSpecularTopHighlight(isDark: Boolean): Brush {
    val outline = MaterialTheme.colorScheme.outline
    return Brush.horizontalGradient(
        colors = listOf(outline, outline, outline)
    )
}

/**
 * Crisp app bar surface matching the active theme.
 */
@Composable
fun minesafSubtleHeaderGradient(isDark: Boolean): Brush {
    val surface = MaterialTheme.colorScheme.surface
    return Brush.verticalGradient(
        colors = listOf(surface, surface)
    )
}

/**
 * Whisper-clean flat surface sheen for Fluent/M3 cards.
 */
fun minesafGlassSheenBrush(isDark: Boolean): Brush = Brush.verticalGradient(
    colors = if (isDark) {
        listOf(Color(0x05FFFFFF), Color.Transparent)
    } else {
        listOf(Color.Transparent, Color.Transparent)
    }
)

/**
 * Minimal ambient backdrop glow — keeps dark themes atmospheric without hurting readability.
 */
fun minesafAmbientTopGlow(
    isDark: Boolean,
    radius: Float,
    tint: Color = Color(0x0AE11D48)
): Brush = Brush.radialGradient(
    colors = if (isDark) {
        listOf(tint, Color.Transparent)
    } else {
        listOf(Color.Transparent, Color.Transparent)
    },
    center = Offset(0f, 0f),
    radius = radius.coerceAtLeast(1f)
)

fun minesafAmbientBottomGlow(
    isDark: Boolean,
    width: Float,
    height: Float,
    radius: Float,
    tint: Color = Color(0x083B82F6)
): Brush = Brush.radialGradient(
    colors = if (isDark) {
        listOf(tint, Color.Transparent)
    } else {
        listOf(Color.Transparent, Color.Transparent)
    },
    center = Offset(width, height * 0.85f),
    radius = radius.coerceAtLeast(1f)
)
