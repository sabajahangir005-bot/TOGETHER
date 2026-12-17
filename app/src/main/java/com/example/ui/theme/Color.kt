package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Primary Brand Palette – Deep Midnight Navy + Electric Violet + Luminous Teal
val DeepNavyBg = Color(0xFF070A16)
val DeepNavySurface = Color(0xFF0D1226)
val DeepNavyCard = Color(0xFF131A36)
val DeepNavyElevated = Color(0xFF1A2347)

val VioletPrimary = Color(0xFF8B5CF6)
val VioletDeep = Color(0xFF6D28D9)
val VioletGlow = Color(0xFFA78BFA)

val TealAccent = Color(0xFF14B8A6)
val TealBright = Color(0xFF2DD4BF)
val TealDeep = Color(0xFF0F766E)

val LightBg = Color(0xFFF5F7FC)
val LightSurface = Color(0xFFFFFFFF)
val LightCard = Color(0xFFEBEEF8)

val TextPrimaryDark = Color(0xFFF8FAFC)
val TextSecondaryDark = Color(0xFF94A3B8)
val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF475569)

val SuccessGreen = Color(0xFF22C55E)
val WarningAmber = Color(0xFFF59E0B)
val ErrorRose = Color(0xFFF43F5E)

enum class AccentPreset(val label: String, val primary: Color, val secondary: Color) {
    AURORA_VIOLET("Aurora Violet & Teal", VioletPrimary, TealAccent),
    TEAL_NEXUS("Teal Nexus", TealAccent, VioletGlow),
    COSMIC_INDIGO("Cosmic Indigo", Color(0xFF6366F1), Color(0xFF06B6D4)),
    ROYAL_ORCHID("Royal Orchid", Color(0xFFC026D3), Color(0xFF2DD4BF)),
    EMERALD_PULSE("Emerald Pulse", Color(0xFF10B981), Color(0xFF8B5CF6))
}
