package com.voicecopilot.domain.stt

import kotlinx.coroutines.flow.Flow

/**
 * A streaming speech-to-text engine. The whole reason this is an interface is the
 * "easy to replace AI providers" goal: the live pipeline depends only on this, so
 * Deepgram, an on-device Whisper, or the mock are interchangeable behind it.
 *
 * @param audio a cold stream of little-endian 16-bit PCM frames. When it
 *   completes (the recording stopped) the provider should flush and finish.
 * @return a stream of [SttEvent]s that completes when the session ends.
 */
interface SttProvider {
    val name: String

    fun transcribe(audio: Flow<ByteArray>): Flow<SttEvent>
}
