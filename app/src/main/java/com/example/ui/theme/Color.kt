package com.example.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =============================================================================
// Minesaf AI Modern Studio Palette — Google / YouTube Studio / Fluent 2 Inspired
// Crisp neutral canvas, pure elevated surfaces, authoritative crimson accent.
// =============================================================================
val LightBackground = Color(0xFFF7F8FA)        // Crisp neutral studio canvas
val LightCardSurface = Color(0xFFFFFFFF)       // Pure white elevated surface
val SoftCanvasTint = Color(0xFFF1F3F6)         // Subtle neutral tonal section
val LightSurfaceVariant = Color(0xFFF1F3F6)    // Input / chip / tab track surface
val LightHighlightTint = Color(0xFFFFF1F2)     // Soft rose tonal highlight
val LightBorder = Color(0xFFE5E7EB)            // Crisp neutral 1dp hairline border

val MinesafPrimaryRed = Color(0xFFE11D48)      // Signature YouTube/Minesaf crimson
val MinesafPrimaryRedDeep = Color(0xFFBE123C)  // Refined depth tone for actions
val MinesafOnHighlight = Color(0xFF9F1239)     // High-contrast crimson text on highlight

val DeepInk = Color(0xFF0F172A)                // Primary slate ink
val MutedSlate = Color(0xFF475569)             // Secondary readable ink
val SoftGray = Color(0xFF64748B)               // Muted metadata & placeholders

// Preserved brand semantic tokens mapped cleanly to the modern studio palette
val BrandCobalt = MinesafPrimaryRed
val BrandViolet = MinesafPrimaryRedDeep
val BrandAqua = Color(0xFFD97706)              // Warm amber tertiary accent
val BrandMint = Color(0xFF059669)              // Crisp emerald for Verified / Ad-Free states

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

// =============================================================================
// YouTube Studio / Fluent Dark Palette (Profile -> Appearance -> Dark)
// =============================================================================
val ObsidianVoid = Color(0xFF0F0F12)           // True YouTube Studio dark canvas
val ObsidianDeep = Color(0xFF141419)           // Secondary dark surface
val ObsidianGlassSurface = Color(0xFF18181F)   // Elevated dark card surface
val ObsidianGlassVariant = Color(0xFF22222B)   // Dark input / chip surface
val ObsidianGlassHigh = Color(0xFF2B2B36)      // High emphasis dark container
val ObsidianGlassBorder = Color(0xFF2D2D38)    // Crisp neutral dark hairline
val ObsidianGlassBorderSoft = Color(0xFF24242E)

val ObsidianCyan = Color(0xFFFF3B5C)           // Crisp crimson-red dark-mode primary
val ObsidianIndigo = Color(0xFFE11D48)         // Brand crimson accent
val ObsidianEmerald = Color(0xFF34D399)        // Crisp emerald for Ad-Free & Verified
val ObsidianAmber = Color(0xFFFBBF24)          // Warm gold accent

val ObsidianSnow = Color(0xFFF8FAFC)           // Crisp high-contrast primary text
val ObsidianMist = Color(0xFF94A3B8)           // Clean muted secondary text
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
 * Clean primary action fill for Minesaf primary buttons and active focal actions.
 */
fun minesafBrandGradient(): Brush = Brush.horizontalGradient(
    colors = listOf(MinesafPrimaryRed, MinesafPrimaryRedDeep)
)

/**
 * Clean active underline accent for navigation and tab indicators.
 */
fun minesafGlowUnderlineBrush(): Brush = Brush.horizontalGradient(
    colors = listOf(MinesafPrimaryRed, Color(0xFFFF3B5C))
)

/**
 * Subtle rim border for navigation bars.
 */
fun minesafNavPillRimBrush(isDark: Boolean): Brush = Brush.linearGradient(
    colors = if (isDark) {
        listOf(Color(0xFF2D2D38), Color(0xFF383846), Color(0xFF2D2D38))
    } else {
        listOf(Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFFE2E8F0))
    }
)

/**
 * Crisp Fluent/M3 1dp hairline border for cards and panels.
 */
fun minesafGlassBorderBrush(
    isDark: Boolean,
    highlighted: Boolean = false
): Brush = if (highlighted) {
    Brush.linearGradient(
        colors = if (isDark) {
            listOf(Color(0x88FF3B5C), Color(0x55E11D48))
        } else {
            listOf(Color(0x66E11D48), Color(0x44E11D48))
        }
    )
} else {
    Brush.linearGradient(
        colors = if (isDark) {
            listOf(Color(0xFF2A2A35), Color(0xFF24242E))
        } else {
            listOf(Color(0xFFE5E7EB), Color(0xFFE2E8F0))
        }
    )
}

/**
 * Ultra-crisp divider hairline for app bars and sticky action docks.
 */
fun minesafSpecularTopHighlight(isDark: Boolean): Brush = Brush.horizontalGradient(
    colors = if (isDark) {
        listOf(Color(0xFF252530), Color(0xFF2E2E3B), Color(0xFF252530))
    } else {
        listOf(Color(0xFFE5E7EB), Color(0xFFE5E7EB), Color(0xFFE5E7EB))
    }
)

/**
 * Crisp pure app bar surface (YouTube Studio / Google Workspace style — zero noisy gradient).
 */
fun minesafSubtleHeaderGradient(isDark: Boolean): Brush = Brush.verticalGradient(
    colors = if (isDark) {
        listOf(Color(0xFF141419), Color(0xFF141419))
    } else {
        listOf(Color(0xFFFFFFFF), Color(0xFFFFFFFF))
    }
)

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
 * Minimal ambient backdrop lift — keeps main canvas crisp like Google/YouTube Studio.
 */
fun minesafAmbientTopGlow(isDark: Boolean, radius: Float): Brush = Brush.radialGradient(
    colors = if (isDark) {
        listOf(Color(0x0AE11D48), Color.Transparent)
    } else {
        listOf(Color(0x00FFFFFF), Color.Transparent)
    },
    center = Offset(0f, 0f),
    radius = radius.coerceAtLeast(1f)
)

fun minesafAmbientBottomGlow(isDark: Boolean, width: Float, height: Float, radius: Float): Brush = Brush.radialGradient(
    colors = if (isDark) {
        listOf(Color(0x083B82F6), Color.Transparent)
    } else {
        listOf(Color(0x00FFFFFF), Color.Transparent)
    },
    center = Offset(width, height * 0.85f),
    radius = radius.coerceAtLeast(1f)
)
