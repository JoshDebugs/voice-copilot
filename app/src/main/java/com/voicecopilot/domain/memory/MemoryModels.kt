package com.voicecopilot.domain.memory

/** Kinds of durable fact the memory engine extracts from a conversation. */
enum class FactType {
    NAME, GOAL, PROMISE, FACT, EMOTION, OBJECTION, REFERENCE, OTHER;

    companion object {
        fun from(raw: String?): FactType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OTHER
    }
}

data class Fact(val type: FactType, val content: String)

/** One finalised line fed into memory. */
data class MemoryTurn(val speaker: String, val text: String, val atMs: Long)

/** Observable, UI-facing memory state for the current conversation. */
data class MemoryState(
    val sessionId: Long? = null,
    val summary: String = "",
    val facts: List<Fact> = emptyList(),
    val recentTurns: List<MemoryTurn> = emptyList(),
)

/**
 * The bounded context handed to the reasoning engine (Phase 5): a cumulative
 * summary (cheap, fixed-size), the recent verbatim window, and structured facts —
 * so a 1-hour conversation never blows the token budget.
 */
data class MemoryContext(
    val summary: String,
    val recentTranscript: String,
    val facts: List<Fact>,
)
