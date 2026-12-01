package com.voicecopilot.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat

private val Accent = Color(0xFFE0353B)      // Nothing-ish red accent
private val DarkBg = Color(0xFF0E0E0E)
private val DarkSurface = Color(0xFF1A1A1A)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    background = DarkBg,
    surface = DarkSurface,
    onBackground = Color(0xFFEDEDED),
    onSurface = Color(0xFFEDEDED),
)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
)

@Composable
fun VoiceCopilotTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        val window = (LocalContext.current as Activity).window
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
