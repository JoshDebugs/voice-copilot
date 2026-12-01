package com.voicecopilot.domain.speaker

/** Per-speaker accumulators for a single conversation, keyed by diarised index. */
data class SpeakerStats(
    val index: Int,
    val wordCount: Int = 0,
    val speakingMs: Long = 0,
)

/** Resolved display identity for each diarised speaker index in a session. */
data class SpeakerLabeling(
    val meIndex: Int? = null,
    val names: Map<Int, String> = emptyMap(),
) {
    fun nameFor(index: Int?): String =
        if (index == null) "" else names[index] ?: "Speaker ${index + 1}"
}

/** UI-facing per-speaker summary (label + talk-time share). */
data class SpeakerSummary(
    val index: Int,
    val name: String,
    val isMe: Boolean,
    val speakingMs: Long,
    val wordCount: Int,
    val fraction: Float,
)
