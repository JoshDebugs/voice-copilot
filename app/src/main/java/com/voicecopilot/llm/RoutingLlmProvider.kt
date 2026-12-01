package com.voicecopilot.llm

import com.voicecopilot.core.datastore.SettingsRepository
import com.voicecopilot.domain.llm.LlmProvider
import com.voicecopilot.llm.gemini.GeminiLlmProvider
import com.voicecopilot.llm.mock.MockLlmProvider
import com.voicecopilot.llm.openrouter.OpenRouterLlmProvider
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Routes each call to the best available backend, decided per call:
 * OpenRouter (if its key is set — higher rate limits) → Gemini (if its key is set) → mock.
 */
@Singleton
class RoutingLlmProvider @Inject constructor(
    private val openRouter: OpenRouterLlmProvider,
    private val gemini: GeminiLlmProvider,
    private val mock: MockLlmProvider,
    private val settings: SettingsRepository,
) : LlmProvider {

    override val name = "Routing"

    override suspend fun complete(systemPrompt: String, userPrompt: String, jsonMode: Boolean): String {
        val provider: LlmProvider = when {
            settings.openRouterApiKey.first().isNotBlank() -> openRouter
            settings.geminiApiKey.first().isNotBlank() -> gemini
            else -> mock
        }
        return provider.complete(systemPrompt, userPrompt, jsonMode)
    }
}
