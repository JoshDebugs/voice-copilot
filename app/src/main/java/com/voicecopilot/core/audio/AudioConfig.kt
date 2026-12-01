package com.voicecopilot.core.audio

import android.media.AudioFormat

/**
 * Central audio capture parameters.
 *
 * 16 kHz / mono / 16-bit PCM is the de-facto input format for speech-to-text
 * engines (Whisper, Deepgram, etc.), so capturing in this format now means the
 * Phase 2 STT stage can consume the same stream with no resampling.
 */
object AudioConfig {
    const val SAMPLE_RATE = 16_000
    const val CHANNELS = 1
    const val BITS_PER_SAMPLE = 16

    const val CHANNEL_MASK = AudioFormat.CHANNEL_IN_MONO
    const val ENCODING = AudioFormat.ENCODING_PCM_16BIT

    /** Target read window (~100 ms) — small enough for a responsive level meter. */
    const val READ_WINDOW_MS = 100
}
