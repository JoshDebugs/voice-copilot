package com.voicecopilot.conversation

import com.voicecopilot.core.audio.AudioRecorder
import com.voicecopilot.domain.memory.MemoryTurn
import com.voicecopilot.domain.speaker.SpeakerIdentifier
import com.voicecopilot.domain.speaker.SpeakerStats
import com.voicecopilot.domain.speaker.SpeakerSummary
import com.voicecopilot.domain.stt.SttEvent
import com.voicecopilot.domain.stt.SttProvider
import com.voicecopilot.domain.stt.TranscriptSegment
import com.voicecopilot.memory.MemoryEngine
import com.voicecopilot.reasoning.ReasoningEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bridges the recorder's PCM stream to the [SttProvider], reduces the resulting
 * events into a [TranscriptState], and tracks per-speaker talk-time so diarised
 * indices become "Me"/"Them" labels and a talk-time split.
 *
 * The recorder broadcasts PCM on an endless SharedFlow, but a streaming recogniser
 * needs to know when audio *ends* (to flush its final), so frames are pumped into a
 * per-session [Channel] that's closed on [stop] for a graceful close, with a
 * watchdog backstop. A monotonically increasing [epoch] fences a slow trailing
 * final from a just-ended session against the freshly reset state of the next one.
 */
@Singleton
class TranscriptionController @Inject constructor(
    private val audioRecorder: AudioRecorder,
    private val sttProvider: SttProvider,
    private val speakerIdentifier: SpeakerIdentifier,
    private val memoryEngine: MemoryEngine,
    private val reasoningEngine: ReasoningEngine,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(TranscriptState())
    val state: StateFlow<TranscriptState> = _state.asStateFlow()

    private val speakerStats = linkedMapOf<Int, SpeakerStats>()
    private var manualMeIndex: Int? = null
    private var resolvedMeIndex: Int? = null

    @Volatile
    private var epoch = 0

    private var audioChannel: Channel<ByteArray>? = null
    private var pumpJob: Job? = null
    private var sttJob: Job? = null
    private var watchdogJob: Job? = null

    fun start() {
        cancelSession()
        val sessionEpoch = synchronized(this) {
            epoch++
            speakerStats.clear()
            manualMeIndex = null
            resolvedMeIndex = null
            epoch
        }
        _state.value = TranscriptState(status = SttStatus.Connecting)
        memoryEngine.startSession()
        reasoningEngine.startSession()

        val channel = Channel<ByteArray>(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        audioChannel = channel

        pumpJob = scope.launch {
            audioRecorder.pcmStream.collect { frame -> channel.trySend(frame) }
        }
        sttJob = scope.launch {
            try {
                sttProvider.transcribe(channel.receiveAsFlow())
                    // Whenever the session ends (graceful, watchdog, or error), drop any
                    // dangling provisional line so it doesn't linger on screen.
                    .onCompletion { if (sessionEpoch == epoch) _state.update { it.copy(interim = null) } }
                    .collect { event -> reduce(event, sessionEpoch) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (sessionEpoch == epoch) {
                    _state.update { it.copy(status = SttStatus.Error(e.message ?: "transcription error")) }
                }
            }
        }
    }

    fun stop() {
        memoryEngine.endSession()
        reasoningEngine.endSession()
        pumpJob?.cancel(); pumpJob = null
        audioChannel?.close(); audioChannel = null

        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            delay(WATCHDOG_MS)
            sttJob?.cancel()
        }
    }

    /** Manually mark which diarised speaker is the user; overrides the heuristic. */
    @Synchronized
    fun setMeSpeaker(index: Int) {
        manualMeIndex = index
        publishSpeakers()
    }

    private fun cancelSession() {
        watchdogJob?.cancel(); watchdogJob = null
        sttJob?.cancel(); sttJob = null
        pumpJob?.cancel(); pumpJob = null
        audioChannel?.close(); audioChannel = null
    }

    private fun reduce(event: SttEvent, sessionEpoch: Int) {
        // Drop anything arriving from an already-superseded session.
        if (sessionEpoch != epoch) return
        when (event) {
            SttEvent.Connecting -> _state.update { it.copy(status = SttStatus.Connecting) }
            is SttEvent.Open -> _state.update { it.copy(status = SttStatus.Live(event.engine)) }
            is SttEvent.Failed -> _state.update { it.copy(status = SttStatus.Error(event.message)) }
            is SttEvent.Segment -> {
                val seg = event.segment
                when {
                    seg.text.isBlank() -> Unit
                    seg.isFinal -> {
                        seg.speaker?.let { updateSpeakerStats(it, seg) }
                        _state.update { it.copy(finals = it.finals + seg, interim = null) }
                        publishSpeakers()
                        val turn = MemoryTurn(
                            speaker = _state.value.labeling.nameFor(seg.speaker),
                            text = seg.text,
                            atMs = seg.startMs,
                        )
                        memoryEngine.onFinal(turn)
                        reasoningEngine.onTurn(turn)
                    }
                    else -> _state.update { it.copy(interim = seg) }
                }
            }
        }
    }

    @Synchronized
    private fun updateSpeakerStats(index: Int, seg: TranscriptSegment) {
        val durationMs = (seg.endMs - seg.startMs).coerceAtLeast(0)
        val words = seg.text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        val current = speakerStats[index] ?: SpeakerStats(index)
        speakerStats[index] = current.copy(
            wordCount = current.wordCount + words,
            speakingMs = current.speakingMs + durationMs,
        )
    }

    @Synchronized
    private fun publishSpeakers() {
        val labeling = speakerIdentifier.label(speakerStats, manualMeIndex, resolvedMeIndex)
        resolvedMeIndex = labeling.meIndex // remember so the auto pick stays stable
        val total = speakerStats.values.sumOf { it.speakingMs }
        val summaries = speakerStats.keys.sorted().map { idx ->
            val s = speakerStats.getValue(idx)
            SpeakerSummary(
                index = idx,
                name = labeling.names[idx] ?: "Speaker ${idx + 1}",
                isMe = labeling.meIndex == idx,
                speakingMs = s.speakingMs,
                wordCount = s.wordCount,
                fraction = if (total > 0) s.speakingMs.toFloat() / total else 0f,
            )
        }
        _state.update { it.copy(labeling = labeling, speakers = summaries) }
    }

    private companion object {
        // Hard backstop only — the normal path completes when the provider's socket
        // closes after its CloseStream flush. Kept generous so a slow-network Deepgram
        // flush isn't truncated; the mock finishes promptly on end-of-audio.
        const val WATCHDOG_MS = 10_000L
    }
}
