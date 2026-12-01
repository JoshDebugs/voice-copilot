package com.voicecopilot.llm.mock

import com.voicecopilot.domain.llm.LlmProvider
import javax.inject.Inject

/**
 * Offline stand-in used when no Gemini key is configured. It serves two distinct
 * structured calls — memory consolidation (Phase 4) and the live next-move copilot
 * (Phase 5) — so it returns valid JSON matching whichever schema the caller asked
 * for, recognised by a stable marker in the system prompt. Both responses are honest
 * placeholders that tell the user to add a key for the real thing.
 */
class MockLlmProvider @Inject constructor() : LlmProvider {

    override val name = "Mock"

    override suspend fun complete(systemPrompt: String, userPrompt: String, jsonMode: Boolean): String =
        if (systemPrompt.contains(COPILOT_MARKER, ignoreCase = true)) CUE_JSON else CONSOLIDATION_JSON

    private companion object {
        // Present in ConversationAnalyzer's system prompt; absent from the memory one.
        const val COPILOT_MARKER = "conversation copilot"

        const val CONSOLIDATION_JSON =
            """{"summary":"(Mock memory) Add a Gemini API key in Settings for real summaries and fact extraction.","facts":[]}"""

        const val CUE_JSON =
            """{"label":"Set up","text":"Add a Gemini key in Settings to get live cues.","why":"Then I can coach you for real."}"""
    }
}
