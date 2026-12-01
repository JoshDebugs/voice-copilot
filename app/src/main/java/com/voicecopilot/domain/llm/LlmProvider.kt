package com.voicecopilot.domain.llm

/**
 * A large-language-model backend. The pluggable seam for reasoning: Gemini Flash
 * implements it now, a mock covers the no-key case, and other providers (Claude,
 * on-device) can drop in behind the same contract.
 */
interface LlmProvider {
    val name: String

    /**
     * One-shot completion.
     * @param jsonMode ask the model to return strict JSON (used for structured
     *   memory consolidation and, later, structured reasoning output).
     * @return the model's text output. Throws on transport/API failure.
     */
    suspend fun complete(systemPrompt: String, userPrompt: String, jsonMode: Boolean = false): String
}
