package com.voicecopilot.reasoning

import com.voicecopilot.domain.llm.LlmProvider
import com.voicecopilot.domain.memory.MemoryContext
import com.voicecopilot.domain.memory.MemoryTurn
import com.voicecopilot.domain.reasoning.CoachMode
import com.voicecopilot.domain.reasoning.Cue
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * Decides the single best next CUE for the user given bounded memory context + the
 * latest exchange + a coaching lens, via the LLM. The model reasons internally but
 * outputs only the cue ({label, text, why}); the deeper read is deferred to the
 * post-conversation debrief.
 *
 * Isolated from the engine's timing/IO so it's a pure-ish unit testable with a fake
 * [LlmProvider]. Returns null on a model/transport failure so a single bad call never
 * crashes the live session; [CancellationException] is rethrown so cancelling the
 * session promptly tears down the in-flight call.
 */
class ConversationAnalyzer @Inject constructor(
    private val llm: LlmProvider,
) {
    suspend fun analyze(
        context: MemoryContext,
        newTurns: List<MemoryTurn>,
        mode: CoachMode,
    ): Cue? {
        if (newTurns.isEmpty()) return null

        val system = SYSTEM_PREFIX + mode.lens + SYSTEM_SCHEMA
        val user = buildString {
            append("MODE: ").append(mode.displayName).append('\n')
            append("\nSUMMARY SO FAR:\n").append(context.summary.ifBlank { "(nothing established yet)" }).append('\n')
            if (context.facts.isNotEmpty()) {
                append("\nKNOWN FACTS:\n")
                context.facts.forEach {
                    append("- [").append(it.type.name.lowercase()).append("] ").append(it.content).append('\n')
                }
            }
            if (context.recentTranscript.isNotBlank()) {
                append("\nRECENT TRANSCRIPT:\n").append(context.recentTranscript).append('\n')
            }
            append("\nMOST RECENT (decide Me's cue after THIS):\n")
            newTurns.forEach { append(it.speaker).append(": ").append(it.text).append('\n') }
        }

        val output = try {
            llm.complete(system, user, jsonMode = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }
        return CueParser.parse(output)
    }

    private companion object {
        // NOTE: the phrase "conversation copilot" is also the marker MockLlmProvider
        // keys on to tell a cue call apart from a memory-consolidation call.
        const val SYSTEM_PREFIX =
            """You are a real-time conversation copilot. The user ("Me") is in a live conversation with the other participant(s) ("Them"). Read the latest exchange and decide the single BEST next cue for Me — what to say or do next for the best outcome.
Coaching lens: """

        const val SYSTEM_SCHEMA = """
Return ONLY JSON: {"label": string, "text": string, "why": string}.
- label: a 1-3 word uppercase-style tag for this moment, e.g. "Open strong", "Make the ask", "Hold the silence".
- text: the ONE thing for Me to say or do next — the literal line to speak (in quotes) or a short action like "Say nothing. Let them respond first." Keep it tight and immediately usable.
- why: ONE short sentence (<=12 words) of rationale, e.g. "Lead with a number, not the ask."
Base it only on the transcript; if unclear, give a safe clarifying cue. Never invent facts."""
    }
}
