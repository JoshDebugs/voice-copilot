package com.voicecopilot.feature.cue

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/**
 * Cue "Aurora" design tokens, lifted verbatim from the design handoff
 * (design_handoff_cue_voice_coach/README.md → Design Tokens).
 *
 * NOTE on fonts: the handoff specifies Hanken Grotesk (UI) + JetBrains Mono (mono) and
 * explicitly allows swapping to the platform's equivalents ("any clean grotesque + a
 * mono"). We use the system grotesque (Roboto) and monospace here to avoid bundling
 * font assets / a Google-Fonts provider. TODO: wire downloadable Google Fonts for an
 * exact match if desired.
 */
object CueColors {
    val bg = Color(0xFF0A0C0B)              // near-black, slightly green-tinted
    val accent = Color(0xFF86EFAC)          // mint green — the single accent
    val ink = Color(0xFF06210F)             // text/icon on accent fills
    val text = Color(0xFFFFFFFF).copy(alpha = 0.94f)
    val muted = Color(0xFFFFFFFF).copy(alpha = 0.56f)
    val faint = Color(0xFFFFFFFF).copy(alpha = 0.34f)
    val surface = Color(0xFFFFFFFF).copy(alpha = 0.05f)
    val border = Color(0xFFFFFFFF).copy(alpha = 0.10f)
    val glow = Color(0xFF86EFAC).copy(alpha = 0.42f)
    val accentSoft = Color(0xFF86EFAC).copy(alpha = 0.12f)  // selected-chip fill
    val liveRed = Color(0xFFFF5A52)
    // Aurora particle field
    val particle = Color(0xFF86EFAC)
}

object CueFonts {
    val ui: FontFamily = FontFamily.SansSerif
    val mono: FontFamily = FontFamily.Monospace
}

object CueDims {
    val screenSide = 26.dp
    val primaryButtonHeight = 54.dp
    val cardRadius = 16.dp
}
