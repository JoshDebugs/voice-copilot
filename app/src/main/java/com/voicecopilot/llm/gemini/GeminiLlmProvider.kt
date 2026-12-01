package com.voicecopilot.llm.gemini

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
 * Gemini Flash via the Generative Language REST API. JSON mode uses
 * `responseMimeType=application/json` so structured calls come back as strict JSON.
 */
class GeminiLlmProvider @Inject constructor(
    private val client: OkHttpClient,
    private val settings: SettingsRepository,
) : LlmProvider {

    override val name = "Gemini"

    override suspend fun complete(
        systemPrompt: String,
        userPrompt: String,
        jsonMode: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val key = settings.geminiApiKey.first()
        if (key.isBlank()) throw IllegalStateException("No Gemini API key configured")

        val request = GeminiRequest(
            systemInstruction = systemPrompt
                .takeIf { it.isNotBlank() }
                ?.let { GeminiContent(parts = listOf(GeminiPart(it))) },
            contents = listOf(GeminiContent(role = "user", parts = listOf(GeminiPart(userPrompt)))),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.3,
                responseMimeType = if (jsonMode) "application/json" else null,
                // Speed: cap output (cue is tiny, memory summary fits) and turn OFF the
                // 2.5 models' "thinking" pass — the single biggest latency win (~2-3x).
                maxOutputTokens = 512,
                thinkingConfig = GeminiThinkingConfig(thinkingBudget = 0),
            ),
        )
        val payload = GeminiResponseParser.json.encodeToString(GeminiRequest.serializer(), request)
        val httpRequest = Request.Builder()
            .url("$BASE/$MODEL:generateContent?key=$key")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()

        client.newCall(httpRequest).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = GeminiResponseParser.errorMessage(body) ?: "HTTP ${response.code}"
                // Surface the real cause (bad key, quota/429, model gone) — both the
                // reasoning and memory paths otherwise swallow this and show nothing.
                Log.w(TAG, "Gemini $MODEL HTTP ${response.code}: $message")
                throw IOException("Gemini error: $message")
            }
            GeminiResponseParser.extractText(body)
        }
    }

    private companion object {
        const val TAG = "GeminiLlm"
        const val BASE = "https://generativelanguage.googleapis.com/v1beta/models"
        // gemini-2.5-flash with thinking OFF → reliable ~1.3s cues. (flash-lite was faster
        // on paper but returns persistent 503 "high demand" on the free tier; 2.0 models
        // had their free quota zeroed → 429.) The thinkingBudget=0 below is the real speed win.
        const val MODEL = "gemini-2.5-flash"
        val JSON_MEDIA = "application/json".toMediaType()
    }
}
