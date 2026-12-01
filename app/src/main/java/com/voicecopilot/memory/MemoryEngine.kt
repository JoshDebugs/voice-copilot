package com.voicecopilot.memory

import com.voicecopilot.domain.memory.Fact
import com.voicecopilot.domain.memory.MemoryContext
import com.voicecopilot.domain.memory.MemoryRepository
import com.voicecopilot.domain.memory.MemoryState
import com.voicecopilot.domain.memory.MemoryTurn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hierarchical conversation memory: a recent verbatim window (in memory), a
 * periodically-refreshed running summary, and a structured fact store — all
 * persisted to Room. Keeps a 1-hour conversation within a bounded token budget
 * because the reasoning engine only ever sees summary + recent window + facts.
 */
@Singleton
class MemoryEngine @Inject constructor(
    private val repository: MemoryRepository,
    private val consolidator: MemoryConsolidator,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(MemoryState())
    val state: StateFlow<MemoryState> = _state.asStateFlow()

    private val lock = Any()
    private var sessionId: Long? = null
    private val recentWindow = ArrayDeque<MemoryTurn>()
    private val pending = mutableListOf<MemoryTurn>()
    private val knownFacts = linkedMapOf<String, Fact>() // dedup key -> fact, insertion-ordered
    private var loopJob: Job? = null

    fun startSession() {
        endSession()
        synchronized(lock) {
            recentWindow.clear()
            pending.clear()
            knownFacts.clear()
        }
        _state.value = MemoryState()
        loopJob = scope.launch {
            val id = repository.createSession(now())
            synchronized(lock) { sessionId = id }
            _state.update { it.copy(sessionId = id) }
            while (isActive) {
                delay(CONSOLIDATE_INTERVAL_MS)
                runPeriodicConsolidation(id)
            }
        }
    }

    fun onFinal(turn: MemoryTurn) {
        synchronized(lock) {
            recentWindow.addLast(turn)
            while (recentWindow.size > WINDOW) recentWindow.removeFirst()
            pending.add(turn)
        }
        _state.update { it.copy(recentTurns = snapshotWindow()) }
        val id = synchronized(lock) { sessionId }
        if (id != null) scope.launch { repository.addUtterance(id, turn, now()) }
    }

    fun endSession() {
        // Atomically capture EVERYTHING the final flush needs, so it can't be
        // corrupted by a concurrent startSession() resetting shared state.
        val snapshot = synchronized(lock) {
            val id = sessionId ?: return@synchronized null
            sessionId = null
            val tail = pending.toList()
            pending.clear()
            FlushSnapshot(id, _state.value.summary, knownFacts.values.map { it.content }, tail)
        }
        loopJob?.cancel(); loopJob = null
        if (snapshot != null) {
            scope.launch {
                if (snapshot.tail.isNotEmpty()) {
                    consolidateTurns(snapshot.id, snapshot.summary, snapshot.knownFactContents, snapshot.tail, updateState = false)
                }
                repository.endSession(snapshot.id, now())
            }
        }
    }

    /** The bounded context the reasoning engine consumes (Phase 5). */
    fun buildContext(): MemoryContext {
        val current = _state.value
        val recent = snapshotWindow().joinToString("\n") { "${it.speaker}: ${it.text}" }
        return MemoryContext(summary = current.summary, recentTranscript = recent, facts = current.facts)
    }

    private suspend fun runPeriodicConsolidation(id: Long) {
        val turns = synchronized(lock) { val copy = pending.toList(); pending.clear(); copy }
        if (turns.isEmpty()) return
        consolidateTurns(id, _state.value.summary, knownFactContents(), turns, updateState = true)
    }

    private suspend fun consolidateTurns(
        id: Long,
        baseSummary: String,
        knownFactContents: List<String>,
        turns: List<MemoryTurn>,
        updateState: Boolean,
    ) {
        val result = consolidator.consolidate(baseSummary, turns, knownFactContents)
        if (result == null) {
            // LLM failed — keep the lines for the next cycle so nothing is dropped.
            if (updateState) synchronized(lock) { pending.addAll(0, turns) }
            return
        }
        if (result.summary.isNotBlank()) repository.updateSummary(id, result.summary)

        val freshFacts = recordNewFacts(result.facts)
        freshFacts.forEach { repository.addFact(id, it, now()) }

        if (updateState) {
            _state.update {
                it.copy(
                    summary = if (result.summary.isNotBlank()) result.summary else it.summary,
                    facts = it.facts + freshFacts,
                )
            }
        }
    }

    /** Filters out facts already seen this session and records the new ones. */
    private fun recordNewFacts(facts: List<Fact>): List<Fact> = synchronized(lock) {
        val fresh = mutableListOf<Fact>()
        for (fact in facts) {
            val key = "${fact.type.name}|${fact.content.trim().lowercase()}"
            if (key !in knownFacts) {
                knownFacts[key] = fact
                fresh.add(fact)
            }
        }
        fresh
    }

    private fun knownFactContents(): List<String> = synchronized(lock) { knownFacts.values.map { it.content } }

    private fun snapshotWindow(): List<MemoryTurn> = synchronized(lock) { recentWindow.toList() }

    private fun now() = System.currentTimeMillis()

    private data class FlushSnapshot(
        val id: Long,
        val summary: String,
        val knownFactContents: List<String>,
        val tail: List<MemoryTurn>,
    )

    private companion object {
        const val CONSOLIDATE_INTERVAL_MS = 30_000L
        const val WINDOW = 60
    }
}
