package com.voicecopilot.conversation

import com.voicecopilot.domain.speaker.SpeakerLabeling
import com.voicecopilot.domain.speaker.SpeakerSummary
import com.voicecopilot.domain.stt.TranscriptSegment

/** UI-facing state of the live transcript. */
data class TranscriptState(
    val finals: List<TranscriptSegment> = emptyList(),
    val interim: TranscriptSegment? = null,
    val status: SttStatus = SttStatus.Idle,
    /** Resolved speaker identities for this session (index → "Me"/"Them"/…). */
    val labeling: SpeakerLabeling = SpeakerLabeling(),
    /** Per-speaker talk-time summary, sorted by diarised index. */
    val speakers: List<SpeakerSummary> = emptyList(),
)

sealed interface SttStatus {
    data object Idle : SttStatus
    data object Connecting : SttStatus
    data class Live(val engine: String) : SttStatus
    data class Error(val message: String) : SttStatus
}
