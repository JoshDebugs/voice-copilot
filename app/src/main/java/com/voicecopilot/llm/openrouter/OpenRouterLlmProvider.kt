package com.voicecopilot.llm.openrouter

import android.util.Log
import com.voicecopilot.core.datastore.SettingsRepository
import com.voicecopilot.domain.llm.LlmProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject

/**
 * OpenRouter (OpenAI-compatible chat completions). A drop-in [LlmProvider] with much
 * higher rate limits than the Gemini free tier. The model id is configurable in
 * Settings (default [DEFAULT_MODEL]); the prompt already demands strict JSON, so the
 * tolerant cue/memory parsers handle the output without a response_format constraint
 * (keeps it compatible across any OpenRouter model).
 */
class OpenRouterLlmProvider @Inject constructor(
    private val client: OkHttpClient,
    private val settings: SettingsRepository,
) : LlmProvider {

    override val name = "OpenRouter"

    override suspend fun complete(
        systemPrompt: String,
        userPrompt: String,
        jsonMode: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val key = settings.openRouterApiKey.first()
        if (key.isBlank()) throw IllegalStateException("No OpenRouter API key configured")
        val model = settings.openRouterModel.first().ifBlank { DEFAULT_MODEL }

        val request = OrRequest(
            model = model,
            messages = buildList {
                if (systemPrompt.isNotBlank()) add(OrMessage("system", systemPrompt))
                add(OrMessage("user", userPrompt))
            },
            temperature = 0.3,
            maxTokens = 512,
        )
        val payload = OpenRouterParser.json.encodeToString(OrRequest.serializer(), request)
        val httpRequest = Request.Builder()
            .url(URL)
            .addHeader("Authorization", "Bearer $key")
            .addHeader("X-Title", "Voice Copilot") // optional OpenRouter attribution
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()

        client.newCall(httpRequest).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = OpenRouterParser.errorMessage(body) ?: "HTTP ${response.code}"
                Log.w(TAG, "OpenRouter $model HTTP ${response.code}: $message")
                throw IOException("OpenRouter error: $message")
            }
            OpenRouterParser.extractText(body)
        }
    }

    private companion object {
        const val TAG = "OpenRouterLlm"
        const val URL = "https://openrouter.ai/api/v1/chat/completions"
        // Fast, cheap, reliable JSON. Change in Settings (e.g. google/gemini-2.5-flash,
        // anthropic/claude-3.5-haiku, or a *:free model).
        const val DEFAULT_MODEL = "openai/gpt-4o-mini"
        val JSON_MEDIA = "application/json".toMediaType()
    }
}
