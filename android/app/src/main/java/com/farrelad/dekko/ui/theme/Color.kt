package com.farrelad.dekko.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================================
// Dekko UI Color Specification
// ============================================================================
// 1. Canvas & Neutrals: warm cream canvas, white cards, soft neutral wells.
// 2. Brand Primary (Clinical Blue): primary actions, navigation, XAI & lab UI.
// 3. Semantic Status Only:
//    - Green  -> Benign / Positive / Active switch
//    - Coral  -> Malignant / Alert / Error
//    - Amber  -> Research disclaimer / Unverified caution
// ============================================================================

// Canvas & Neutrals (Airy consumer-health palette)
val DermaBackground = Color(0xFFFFF9F0)
val DermaSurface = Color(0xFFFFFFFF)
val DermaSurfaceSoft = Color(0xFFF1F0E9)
val DermaBorder = Color(0xFFE3E5DC)

// Brand Primary (Clinical Blue)
val DermaBlue = Color(0xFF28628F)
val DermaBlueLight = Color(0xFF407DAB)
val DermaBlueSoft = Color(0xFFDCECF2)
val DermaBlueDeep = Color(0xFF174767)

// Semantic Status: Benign / Positive
val DermaGreen = Color(0xFF059669)
val DermaGreenSoft = Color(0xFFDCFCE7)
val DermaGreenDark = Color(0xFF065F46)

// Semantic Status: Malignant / Error
val DermaCoral = Color(0xFFE11D48)
val DermaCoralSoft = Color(0xFFFFE4E6)
val DermaCoralDark = Color(0xFF9F1239)

// Semantic Status: Notice / Unverified Caution
val DermaAmber = Color(0xFFD97706)
val DermaAmberSoft = Color(0xFFFEF3C7)
val DermaAmberDark = Color(0xFF92400E)

// High-Contrast Text Tokens (>= 4.5:1 on light surfaces)
val DermaTextPrimary = Color(0xFF0F172A)
val DermaTextSecondary = Color(0xFF475569)
val DermaTextMuted = Color(0xFF64748B)
