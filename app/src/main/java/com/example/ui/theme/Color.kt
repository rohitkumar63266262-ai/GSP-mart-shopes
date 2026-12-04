package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Crisp Modern Quick-Commerce Palette: Royal Blue (#1769D2) + Sunshine Yellow (#FFC928)
val RoyalBlue = Color(0xFF1769D2)
val RoyalBlueDark = Color(0xFF0E4DA4)
val RoyalBlueDeep = Color(0xFF0A3678)
val RoyalBlueTint = Color(0xFFEBF3FF)
val RoyalBlueBorder = Color(0xFFC5DCFA)

val SunshineYellow = Color(0xFFFFC928)
val SunshineYellowDark = Color(0xFFE5AE0B)
val SunshineYellowTint = Color(0xFFFFF8DF)
val SunshineYellowBorder = Color(0xFFFDE082)

// Crisp Neutral Ink & Surfaces
val Ink950 = Color(0xFF0B1528)
val Ink900 = Color(0xFF132038)
val Ink700 = Color(0xFF334155)
val Ink500 = Color(0xFF5A6B82)
val Ink400 = Color(0xFF8A99AE)
val BorderLight = Color(0xFFE2E8F2)
val SurfaceMuted = Color(0xFFF1F5FB)
val CanvasWhite = Color(0xFFF4F7FC)

// Semantic Accents
val Emerald600 = Color(0xFF0E9F6E)
val Emerald700 = Color(0xFF047857)
val Emerald50 = Color(0xFFECFDF5)
val Emerald200 = Color(0xFFA7F3D0)

val Blue600 = RoyalBlue
val Blue50 = RoyalBlueTint
val Blue200 = RoyalBlueBorder

val Red600 = Color(0xFFE11D48)
val Red700 = Color(0xFFBE123C)
val Red50 = Color(0xFFFFF1F2)
val Red200 = Color(0xFFFECDD3)

// Legacy aliases preserved for clean compilation across modules
val AmberPrimary = SunshineYellow
val AmberLightContainer = SunshineYellowTint
val Slate950 = Ink950
val Slate900 = Ink900
val Slate800 = Color(0xFF1C2E4A)
val Slate700 = Ink700
val Slate500 = Ink500
val Slate400 = Ink400
val Slate200 = BorderLight
val Slate100 = SurfaceMuted
val Slate50 = CanvasWhite

fun parseHexColorOrDefault(hex: String, fallback: Color = RoyalBlue): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length == 6) {
            Color(android.graphics.Color.parseColor("#$cleaned"))
        } else {
            fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
