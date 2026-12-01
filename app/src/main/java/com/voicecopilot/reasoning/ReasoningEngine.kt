package com.voicecopilot.reasoning

import com.voicecopilot.core.datastore.SettingsRepository
import com.voicecopilot.domain.memory.MemoryTurn
import com.voicecopilot.domain.reasoning.CoachMode
import com.voicecopilot.domain.reasoning.ReasoningState
import com.voicecopilot.memory.MemoryEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The real-time reasoning loop. Each finalised turn feeds [onTurn]; the engine then
 * produces the single best [com.voicecopilot.domain.reasoning.Cue] for the user via
 * [ConversationAnalyzer], consuming [MemoryEngine.buildContext].
 *
 * Two properties make it cheap and safe for a live conversation:
 *  - **Debounced + capped:** it waits [DEBOUNCE_MS] of quiet before reading (so a fast
 *    back-and-forth is batched into one call), but reads at least every [MAX_WAIT_MS]
 *    so a never-ending exchange isn't starved.
 *  - **Single-flight:** a conflated wake channel drives one consumer, so reads never
 *    overlap and a burst of turns during an in-flight call collapses into one re-read.
 *
 * A monotonic [epoch] plus an [active] flag fence a slow trailing read from a just-ended
 * session against the freshly reset state of the next one.
 */
@Singleton
class ReasoningEngine @Inject constructor(
    private val analyzer: ConversationAnalyzer,
    private val memoryEngine: MemoryEngine,
    private val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ReasoningState())
    val state: StateFlow<ReasoningState> = _state.asStateFlow()

    private val lock = Any()
    private var active = false
    private var epoch = 0
    private val pending = mutableListOf<MemoryTurn>()
    private var loopJob: Job? = null
    private var wake: Channel<Unit>? = null

    // Free-tier rate management (the loop coroutine is the only writer).
    @Volatile private var lastRunMs = 0L
    private var consecutiveFailures = 0

    init {
        // The coaching lens is persisted; mirror it into UI state regardless of session
        // so the picker reflects (and survives) the saved choice.
        scope.launch {
            settings.coachMode.collect { raw ->
                _state.update { it.copy(mode = CoachMode.from(raw)) }
            }
        }
    }

    fun startSession() {
        endSession()
        val (sessionEpoch, channel) = synchronized(lock) {
            active = true
            epoch++
            pending.clear()
            lastRunMs = 0L
            consecutiveFailures = 0
            val ch = Channel<Unit>(Channel.CONFLATED)
            wake = ch
            epoch to ch
        }
        _state.update { ReasoningState(mode = it.mode) } // keep the lens, clear the read
        loopJob = scope.launch {
            while (isActive) {
                // Wait for the first new turn (or stop when the channel is closed).
                channel.receiveCatching().getOrNull() ?: break
                // Debounce: read once the talker pauses, but no later than the cap.
                val started = now()
                while (true) {
                    val more = withTimeoutOrNull(DEBOUNCE_MS) { channel.receiveCatching().getOrNull() }
                    if (more == null) break                      // pause (or closed) → read now
                    if (now() - started >= MAX_WAIT_MS) break     // cap → read the latest, don't starve
                }
                // Free-tier guard: keep ≥ MIN_INTERVAL_MS between model calls (limit is 20/min),
                // and back off further after failures (a 429 locks the quota for up to a minute).
                val backoff = (consecutiveFailures.coerceAtMost(MAX_BACKOFF_STEPS) * FAILURE_BACKOFF_MS)
                val gap = now() - lastRunMs
                val wait = MIN_INTERVAL_MS + backoff - gap
                if (wait > 0) delay(wait)
                lastRunMs = now()
                when (runAnalysis(sessionEpoch)) {
                    true -> consecutiveFailures = 0
                    false -> consecutiveFailures++
                    null -> Unit // nothing to analyse; not a failure
                }
            }
        }
    }

    fun onTurn(turn: MemoryTurn) {
        // Cues are about how to respond to OTHERS — don't spend a (rate-limited) request
        // reacting to the user's own lines. Memory still records every turn separately.
        if (turn.speaker.equals("Me", ignoreCase = true)) return
        val ch = synchronized(lock) {
            if (!active) return
            pending.add(turn)
            wake
        }
        ch?.trySend(Unit)
    }

    fun endSession() {
        synchronized(lock) {
            if (!active) return
            active = false
            epoch++ // fence any in-flight read so it can't publish onto the next session
            pending.clear()
            wake?.close(); wake = null
        }
        loopJob?.cancel(); loopJob = null
        _state.update { it.copy(isThinking = false) }
    }

    /** Persist the coaching lens; the [init] collector reflects it back into state. */
    fun setMode(mode: CoachMode) {
        scope.launch { settings.setCoachMode(mode.name) }
    }

    /** @return true = cue produced, false = model call failed, null = nothing to analyse. */
    private suspend fun runAnalysis(sessionEpoch: Int): Boolean? {
        val turns = synchronized(lock) {
            if (!active || epoch != sessionEpoch || pending.isEmpty()) return null
            val copy = pending.toList()
            pending.clear()
            copy
        }
        publishIfCurrent(sessionEpoch) { it.copy(isThinking = true, error = null) }

        val context = memoryEngine.buildContext()
        val mode = _state.value.mode
        val result = analyzer.analyze(context, turns, mode) // rethrows on cancellation

        publishIfCurrent(sessionEpoch) {
            it.copy(
                isThinking = false,
                cue = result ?: it.cue, // keep the last good cue if this one failed
                error = if (result == null) "Couldn’t suggest a cue — will retry on the next line." else null,
            )
        }
        return result != null
    }

    /** Apply a state change only if this session is still the live one. */
    private fun publishIfCurrent(sessionEpoch: Int, transform: (ReasoningState) -> ReasoningState) {
        synchronized(lock) {
            if (!active || epoch != sessionEpoch) return
            _state.update(transform)
        }
    }

    private fun now() = System.currentTimeMillis()

    private companion object {
        // Fire ~350ms after the other person pauses (snappy), coalescing fast chatter.
        // MIN_INTERVAL_MS is a light guard (~1.2s) tuned for OpenRouter's higher limits; the
        // failure-backoff below self-throttles automatically if a provider does rate-limit
        // (so a tight free tier degrades gracefully instead of hammering a 429).
        const val DEBOUNCE_MS = 350L
        const val MAX_WAIT_MS = 2_500L
        const val MIN_INTERVAL_MS = 1_200L
        const val FAILURE_BACKOFF_MS = 4_000L // added per consecutive failure (429 cooldown)
        const val MAX_BACKOFF_STEPS = 5        // … capped at +20s
    }
}
