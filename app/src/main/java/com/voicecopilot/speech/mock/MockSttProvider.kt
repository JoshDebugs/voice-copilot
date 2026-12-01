package com.voicecopilot.speech.mock

import com.voicecopilot.domain.stt.SttEvent
import com.voicecopilot.domain.stt.SttProvider
import com.voicecopilot.domain.stt.TranscriptSegment
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Offline stand-in used when no Deepgram key is configured. It emits scripted
 * utterances with realistic interim→final timing so the live transcript UI can be
 * exercised without any network or key.
 *
 * Crucially it honours the [SttProvider] contract: the scripted loop runs as a
 * child job, and when the [audio] flow completes (recording stopped) we cancel it
 * and finish — otherwise the loop would keep producing "transcript" the user never
 * spoke until the controller's watchdog eventually killed it.
 */
class MockSttProvider @Inject constructor() : SttProvider {

    override val name = "Mock"

    override fun transcribe(audio: Flow<ByteArray>): Flow<SttEvent> = channelFlow {
        val out = this
        out.trySend(SttEvent.Connecting)
        delay(400)
        out.trySend(SttEvent.Open(name))

        val script = launch {
            var elapsedMs = 1_000L
            var i = 0
            while (isActive) {
                val sentence = SCRIPT[i % SCRIPT.size]
                i++
                val words = sentence.split(" ")
                val builder = StringBuilder()
                val start = elapsedMs
                for (word in words) {
                    if (builder.isNotEmpty()) builder.append(' ')
                    builder.append(word)
                    elapsedMs += 220
                    out.trySend(segment(builder.toString(), isFinal = false, start, elapsedMs, i, 0.5f))
                    delay(220)
                }
                out.trySend(segment(sentence, isFinal = true, start, elapsedMs, i, 0.95f))
                delay(900)
            }
        }

        // Drain audio until the recording stops (the channel completes), then end.
        audio.collect { /* discard */ }
        script.cancelAndJoin()
    }

    private fun segment(text: String, isFinal: Boolean, start: Long, end: Long, turn: Int, conf: Float) =
        SttEvent.Segment(
            TranscriptSegment(
                text = text,
                isFinal = isFinal,
                startMs = start,
                endMs = end,
                speaker = turn % 2,
                confidence = conf,
            ),
        )

    private companion object {
        val SCRIPT = listOf(
            "Hey, thanks for making the time today.",
            "So I wanted to walk through the proposal with you.",
            "What's your honest take on the timeline?",
            "I hear you, but the budget is the real constraint here.",
            "Let me think about that for a second.",
            "Okay, I think we can make that work.",
        )
    }
}
