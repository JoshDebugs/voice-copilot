package com.voicecopilot.domain.stt

/**
 * A unit of recognised speech. Interim segments ([isFinal] == false) are
 * provisional and get replaced as the recogniser refines them; final segments
 * are stable and append to the transcript.
 */
data class TranscriptSegment(
    val text: String,
    val isFinal: Boolean,
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    /** Diarisation label when the engine provides one (used in Phase 3). */
    val speaker: Int? = null,
    val confidence: Float = 0f,
)

/** Events emitted by an [SttProvider] over the life of a streaming session. */
sealed interface SttEvent {
    data object Connecting : SttEvent
    data class Open(val engine: String) : SttEvent
    data class Segment(val segment: TranscriptSegment) : SttEvent
    data class Failed(val message: String) : SttEvent
}
