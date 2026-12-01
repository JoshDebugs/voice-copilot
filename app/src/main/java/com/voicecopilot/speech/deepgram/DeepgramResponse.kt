package com.voicecopilot.speech.deepgram

import com.voicecopilot.domain.stt.TranscriptSegment
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Minimal view of Deepgram's streaming "Results" message. Unknown fields are
 * ignored (see [DeepgramParser.json]) so the engine can evolve without breaking us.
 */
@Serializable
data class DeepgramResponse(
    val type: String? = null,
    @SerialName("is_final") val isFinal: Boolean = false,
    @SerialName("speech_final") val speechFinal: Boolean = false,
    val start: Double = 0.0,
    val duration: Double = 0.0,
    val channel: DeepgramChannel? = null,
)

@Serializable
data class DeepgramChannel(val alternatives: List<DeepgramAlternative> = emptyList())

@Serializable
data class DeepgramAlternative(
    val transcript: String = "",
    val confidence: Float = 0f,
    val words: List<DeepgramWord> = emptyList(),
)

@Serializable
data class DeepgramWord(
    val word: String = "",
    @SerialName("punctuated_word") val punctuatedWord: String? = null,
    val start: Double = 0.0,
    val end: Double = 0.0,
    val speaker: Int? = null,
) {
    val display: String get() = punctuatedWord ?: word
}

/** Pure (network-free) translation of a Deepgram message into [TranscriptSegment]s. */
object DeepgramParser {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * @return zero or more segments. Non-transcript messages (Metadata, etc.) and
     *   empty interims yield none. A **final** result is split into runs of
     *   consecutive same-speaker words so each diarised speaker is attributed (and
     *   labelled) correctly even when one Deepgram chunk crosses a speaker turn.
     */
    fun parse(text: String): List<TranscriptSegment> {
        val response = runCatching { json.decodeFromString<DeepgramResponse>(text) }.getOrNull()
            ?: return emptyList()
        if (response.type != null && response.type != "Results") return emptyList()
        val alt = response.channel?.alternatives?.firstOrNull() ?: return emptyList()
        if (alt.transcript.isBlank()) return emptyList()

        // Interim (or no word-level detail): a single provisional segment.
        if (!response.isFinal || alt.words.isEmpty()) {
            return listOf(
                TranscriptSegment(
                    text = alt.transcript,
                    isFinal = response.isFinal,
                    startMs = (response.start * 1000).toLong(),
                    endMs = ((response.start + response.duration) * 1000).toLong(),
                    speaker = alt.words.firstOrNull()?.speaker,
                    confidence = alt.confidence,
                ),
            )
        }

        return splitBySpeaker(alt.words, alt.confidence)
    }

    private fun splitBySpeaker(words: List<DeepgramWord>, confidence: Float): List<TranscriptSegment> {
        val segments = mutableListOf<TranscriptSegment>()
        var run = mutableListOf<DeepgramWord>()

        fun flush() {
            if (run.isEmpty()) return
            segments += TranscriptSegment(
                text = run.joinToString(" ") { it.display },
                isFinal = true,
                startMs = (run.first().start * 1000).toLong(),
                endMs = (run.last().end * 1000).toLong(),
                speaker = run.first().speaker,
                confidence = confidence,
            )
        }

        for (word in words) {
            if (run.isNotEmpty() && word.speaker != run.first().speaker) {
                flush()
                run = mutableListOf()
            }
            run.add(word)
        }
        flush()
        return segments
    }
}
