package com.voicecopilot.core.audio

/** Lifecycle state of the audio capture engine. */
sealed interface RecorderState {
    data object Idle : RecorderState
    data object Recording : RecorderState
    data object Stopped : RecorderState
    data class Error(val message: String) : RecorderState

    val isRecording: Boolean get() = this is Recording
}
