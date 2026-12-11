package com.example.ui.theme

import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF14202B)
val Steel = Color(0xFF2A3B4B)
val Teal = Color(0xFF0F766E)
val DarkTeal = Color(0xFF115E59)
val OrangeAccent = Color(0xFFE8590C)
val Paper = Color(0xFFF4F6F8)
val CardSurface = Color(0xFFFFFFFF)
val Line = Color(0xFFD5DCE2)
val Danger = Color(0xFFB91C1C)
val FooterBg = Color(0xFF0F1A24)
val MutedText = Color(0xFF526375)
val SuccessGreen = Color(0xFF15803D)
val WarningAmber = Color(0xFFD97706)
val SoftTealBg = Color(0xFFE6F4F1)
val SoftOrangeBg = Color(0xFFFFF1E8)
val SoftDangerBg = Color(0xFFFEE2E2)

fun parseHexColorOrDefault(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    val cleaned = hex.trim().removePrefix("#")
    return try {
        when (cleaned.length) {
            6 -> Color(("FF$cleaned").toLong(16))
            8 -> Color(cleaned.toLong(16))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
