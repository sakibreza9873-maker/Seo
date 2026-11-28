package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Classic Light Mode — Warm Ivory Paper, Oxford Navy & Heritage Forest Emerald
val LightBackground = Color(0xFFF7F6F2)
val SoftCanvasTint = Color(0xFFEFECE4)
val LightSurfaceVariant = Color(0xFFEFECE4)
val LightCardSurface = Color(0xFFFFFFFF)
val LightBorder = Color(0xFFD8D4C8)

// Classic Heritage Brand Accents
val BrandCobalt = Color(0xFF13294B)    // Oxford Navy (Primary)
val BrandViolet = Color(0xFF1E3A68)    // Deep Heritage Navy
val BrandAqua = Color(0xFF9A6B2F)      // Antique Brass
val BrandMint = Color(0xFF1B6B50)      // Heritage Forest Emerald

// Semantic aliases preserved across screens
val ElectricViolet = BrandViolet
val ElectricIndigo = BrandCobalt
val ElectricVioletContainer = Color(0xFFE3EAF4)
val OnElectricVioletContainer = Color(0xFF13294B)
val CrispMint = BrandMint
val CrispMintContainer = Color(0xFFDCF3EA)
val OnCrispMintContainer = Color(0xFF0E4432)
val CrispCyan = BrandAqua
val CrispCyanContainer = Color(0xFFF6ECDD)

val DeepInk = Color(0xFF14181F)
val MutedSlate = Color(0xFF525B6B)
val SoftGray = Color(0xFF8C94A3)
val DangerRed = Color(0xFFB91C1C)
val DangerContainer = Color(0xFFFEE2E2)
val WarningAmber = Color(0xFFB45309)
val WarningContainer = Color(0xFFFEF3C7)

// Classic Dark Mode — Obsidian Slate, Soft Champagne & Mist Blue
val DarkBackground = Color(0xFF0F1218)
val DarkCardSurface = Color(0xFF171C24)
val DarkSurfaceVariant = Color(0xFF202734)
val DarkBorder = Color(0xFF2E3748)
val DarkViolet = Color(0xFF7CA4DE)
val DarkVioletContainer = Color(0xFF1B2D4A)
val OnDarkVioletContainer = Color(0xFFE3EAF4)
val DarkMint = Color(0xFF3CC896)
val DarkMintContainer = Color(0xFF0E3A2C)
val OnDarkMintContainer = Color(0xFFDCF3EA)
val DarkCyan = Color(0xFFD4A76A)
val DarkInk = Color(0xFFF3F2EE)
val DarkSlate = Color(0xFF9AA3B2)
val DarkDanger = Color(0xFFF87171)
val DarkDangerContainer = Color(0xFF450A0A)

/**
 * Refined Classic Oxford Navy gradient for primary CTAs and top bars.
 */
fun minesafBrandGradient(): Brush = Brush.horizontalGradient(
    colors = listOf(BrandCobalt, BrandViolet)
)

/**
 * Understated Classic architectural header gradient.
 */
fun minesafSubtleHeaderGradient(isDark: Boolean): Brush = Brush.linearGradient(
    colors = if (isDark) {
        listOf(Color(0xFF171C24), Color(0xFF131820))
    } else {
        listOf(Color(0xFFFFFFFF), Color(0xFFF4F2EC))
    }
)
