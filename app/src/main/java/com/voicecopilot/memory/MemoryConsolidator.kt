package com.voicecopilot.memory

import com.voicecopilot.domain.llm.LlmProvider
import com.voicecopilot.domain.memory.MemoryTurn
import javax.inject.Inject

/**
 * Turns "the running summary + a batch of new lines" into an updated summary and
 * any newly revealed facts, via the LLM. Isolated from the engine's timing/IO so
 * it's a pure-ish unit under test with a fake [LlmProvider].
 */
class MemoryConsolidator @Inject constructor(
    private val llm: LlmProvider,
) {
    suspend fun consolidate(
        currentSummary: String,
        newTurns: List<MemoryTurn>,
        knownFacts: List<String> = emptyList(),
    ): ConsolidationResult? {
        if (newTurns.isEmpty()) return null
        val user = buildString {
            append("EXISTING SUMMARY:\n")
            append(currentSummary.ifBlank { "(none yet)" })
            if (knownFacts.isNotEmpty()) {
                append("\n\nKNOWN FACTS (do NOT repeat these):\n")
                knownFacts.forEach { append("- ").append(it).append('\n') }
            }
            append("\n\nNEW TRANSCRIPT LINES:\n")
            newTurns.forEach { append(it.speaker).append(": ").append(it.text).append('\n') }
        }
        val output = runCatching { llm.complete(SYSTEM, user, jsonMode = true) }.getOrNull() ?: return null
        return MemoryConsolidationParser.parse(output)
    }

    private companion object {
        const val SYSTEM = """You maintain a running memory of a live conversation for a coaching assistant.
Return ONLY JSON: {"summary": string, "facts": [{"type": string, "content": string}]}.
- "summary": a concise (<=120 words), third-person, cumulative summary that integrates the new lines into the existing summary.
- "facts": only NEW durable facts revealed by the new lines (names, goals, promises/commitments, key facts, stated emotions, objections, references). No duplicates of what the existing summary already implies. Empty array if none.
- "type" is one of: name, goal, promise, fact, emotion, objection, reference."""
    }
}
