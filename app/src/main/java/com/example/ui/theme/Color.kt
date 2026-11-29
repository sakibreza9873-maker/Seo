package com.example.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Obsidian Glassmorphism Dark Palette (Default)
val ObsidianVoid = Color(0xFF07090F)           // Deepest obsidian canvas
val ObsidianDeep = Color(0xFF0B101D)           // Secondary deep obsidian base
val ObsidianGlassSurface = Color(0x9E111A2E)   // Airy translucent frosted obsidian glass
val ObsidianGlassVariant = Color(0x7318243B)   // Soft nested glass tint (no boxy fill)
val ObsidianGlassHigh = Color(0xBA1E293B)      // Elevated translucent glass surface
val ObsidianGlassBorder = Color(0x1EFFFFFF)    // Delicate luminous glass hairline
val ObsidianGlassBorderSoft = Color(0x12FFFFFF)

val ObsidianCyan = Color(0xFF38BDF8)           // Luminous electric ice-cyan
val ObsidianIndigo = Color(0xFF818CF8)         // Luminous indigo-violet accent
val ObsidianEmerald = Color(0xFF34D399)        // Crisp neon emerald for Ad-Free & Verified
val ObsidianAmber = Color(0xFFFBBF24)          // Refined warm gold accent

val ObsidianSnow = Color(0xFFF8FAFC)           // High-contrast crisp white text
val ObsidianMist = Color(0xFF94A3B8)           // Readable muted slate secondary text
val ObsidianMuted = Color(0xFF64748B)

// Classic Ivory Light Glass Palette (Optional toggle in Profile)
val LightBackground = Color(0xFFF6F4EE)
val SoftCanvasTint = Color(0xFFEDEAE2)
val LightSurfaceVariant = Color(0x99EEEAE0)
val LightCardSurface = Color(0xD9FFFDF9)
val LightBorder = Color(0x99D6D0C4)

// Brand Accents (Preserved token names for full compatibility)
val BrandCobalt = Color(0xFF0284C7)            // Crisp Electric Cyan-Blue
val BrandViolet = Color(0xFF4F46E5)            // Luminous Deep Indigo
val BrandAqua = Color(0xFFD97706)              // Refined Amber Accent
val BrandMint = Color(0xFF059669)              // Crisp Emerald

// Semantic aliases preserved across screens
val ElectricViolet = BrandViolet
val ElectricIndigo = BrandCobalt
val ElectricVioletContainer = Color(0xFFDBEAFE)
val OnElectricVioletContainer = Color(0xFF0C4A6E)
val CrispMint = BrandMint
val CrispMintContainer = Color(0xFFD1FAE5)
val OnCrispMintContainer = Color(0xFF065F46)
val CrispCyan = BrandAqua
val CrispCyanContainer = Color(0xFFFEF3C7)

val DeepInk = Color(0xFF0F172A)
val MutedSlate = Color(0xFF475569)
val SoftGray = Color(0xFF94A3B8)
val DangerRed = Color(0xFFDC2626)
val DangerContainer = Color(0xFFFEE2E2)
val WarningAmber = Color(0xFFD97706)
val WarningContainer = Color(0xFFFEF3C7)

// Dark Semantic Aliases
val DarkBackground = ObsidianVoid
val DarkCardSurface = ObsidianGlassSurface
val DarkSurfaceVariant = ObsidianGlassVariant
val DarkBorder = ObsidianGlassBorder
val DarkViolet = ObsidianCyan
val DarkVioletContainer = Color(0x3338BDF8)
val OnDarkVioletContainer = Color(0xFFE0F2FE)
val DarkMint = ObsidianEmerald
val DarkMintContainer = Color(0x2E34D399)
val OnDarkMintContainer = Color(0xFFD1FAE5)
val DarkCyan = ObsidianAmber
val DarkInk = ObsidianSnow
val DarkSlate = ObsidianMist
val DarkDanger = Color(0xFFF87171)
val DarkDangerContainer = Color(0x3D991B1B)

/**
 * Luminous Electric Cyan -> Indigo primary action gradient.
 */
fun minesafBrandGradient(): Brush = Brush.horizontalGradient(
    colors = listOf(Color(0xFF0EA5E9), Color(0xFF6366F1))
)

/**
 * Subtle glowing active underline gradient for the floating glass bottom navigation bar.
 */
fun minesafGlowUnderlineBrush(): Brush = Brush.horizontalGradient(
    colors = listOf(Color(0xFF38BDF8), Color(0xFF818CF8))
)

/**
 * Luminous / Neon Glass Rim Border for the floating pill bottom navigation bar.
 */
fun minesafNavPillRimBrush(isDark: Boolean): Brush = Brush.linearGradient(
    colors = if (isDark) {
        listOf(
            Color(0x9938BDF8),
            Color(0x45FFFFFF),
            Color(0x88818CF8),
            Color(0x5538BDF8)
        )
    } else {
        listOf(
            Color(0xD9FFFFFF),
            Color(0x660284C7),
            Color(0x554F46E5),
            Color(0xCCFFFFFF)
        )
    }
)

/**
 * Ultra-thin luminous glass rim gradient (delicate specular edge — zero heavy boxy borders).
 */
fun minesafGlassBorderBrush(
    isDark: Boolean,
    highlighted: Boolean = false
): Brush = if (highlighted) {
    Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color(0x7338BDF8),
                Color(0x38818CF8),
                Color(0x2E38BDF8)
            )
        } else {
            listOf(
                Color(0x660284C7),
                Color(0x404F46E5),
                Color(0x330284C7)
            )
        }
    )
} else {
    Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color(0x28FFFFFF),
                Color(0x0EFFFFFF),
                Color(0x1E38BDF8)
            )
        } else {
            listOf(
                Color(0xCCFFFFFF),
                Color(0x48B8C4D8),
                Color(0x330284C7)
            )
        }
    )
}

/**
 * Hairline top specular glass reflection highlight for cards, headers, and floating pill surfaces.
 */
fun minesafSpecularTopHighlight(isDark: Boolean): Brush = Brush.horizontalGradient(
    colors = if (isDark) {
        listOf(Color.Transparent, Color(0x4DFFFFFF), Color(0x4238BDF8), Color.Transparent)
    } else {
        listOf(Color.Transparent, Color(0xD9FFFFFF), Color(0x380284C7), Color.Transparent)
    }
)

/**
 * Lightweight translucent glass header wash.
 */
fun minesafSubtleHeaderGradient(isDark: Boolean): Brush = Brush.verticalGradient(
    colors = if (isDark) {
        listOf(Color(0xDC0E1629), Color(0x9E0A0F1C))
    } else {
        listOf(Color(0xF5FFFDF9), Color(0xE0F1EEE6))
    }
)

/**
 * Subtle vertical sheen brush applied inside frosted glass cards.
 */
fun minesafGlassSheenBrush(isDark: Boolean): Brush = Brush.verticalGradient(
    colors = if (isDark) {
        listOf(Color(0x16FFFFFF), Color(0x05FFFFFF), Color.Transparent)
    } else {
        listOf(Color(0x7AFFFFFF), Color(0x18FFFFFF), Color.Transparent)
    }
)

/**
 * Lightweight ambient Obsidian backdrop glow (single-pass Canvas radial washes — GPU-friendly).
 */
fun minesafAmbientTopGlow(isDark: Boolean, radius: Float): Brush = Brush.radialGradient(
    colors = if (isDark) {
        listOf(Color(0x2638BDF8), Color(0x126366F1), Color.Transparent)
    } else {
        listOf(Color(0x2238BDF8), Color(0x106366F1), Color.Transparent)
    },
    center = Offset(0f, 0f),
    radius = radius.coerceAtLeast(1f)
)

fun minesafAmbientBottomGlow(isDark: Boolean, width: Float, height: Float, radius: Float): Brush = Brush.radialGradient(
    colors = if (isDark) {
        listOf(Color(0x1C6366F1), Color(0x0C34D399), Color.Transparent)
    } else {
        listOf(Color(0x186366F1), Color(0x0A10B981), Color.Transparent)
    },
    center = Offset(width, height * 0.72f),
    radius = radius.coerceAtLeast(1f)
)
