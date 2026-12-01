package com.voicecopilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.voicecopilot.core.designsystem.VoiceCopilotTheme
import com.voicecopilot.feature.cue.CueApp
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single-activity host. The UI is "Cue" — a six-screen state machine (onboarding /
 * idle / live / recap / history / settings) rendered over a shared particle orb. The
 * recording + STT + reasoning + memory backend is unchanged underneath.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            VoiceCopilotTheme {
                CueApp()
            }
        }
    }
}
