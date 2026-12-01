package com.voicecopilot.llm.gemini

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GeminiPart(val text: String = "")

@Serializable
data class GeminiContent(val role: String? = null, val parts: List<GeminiPart> = emptyList())

@Serializable
data class GeminiGenerationConfig(
    val temperature: Double = 0.3,
    @SerialName("responseMimeType") val responseMimeType: String? = null,
    @SerialName("maxOutputTokens") val maxOutputTokens: Int? = null,
    @SerialName("thinkingConfig") val thinkingConfig: GeminiThinkingConfig? = null,
)

/** Disables/limits the 2.5 models' "thinking" pass — thinkingBudget=0 = fastest. */
@Serializable
data class GeminiThinkingConfig(
    @SerialName("thinkingBudget") val thinkingBudget: Int = 0,
)

@Serializable
data class GeminiRequest(
    @SerialName("systemInstruction") val systemInstruction: GeminiContent? = null,
    val contents: List<GeminiContent>,
    @SerialName("generationConfig") val generationConfig: GeminiGenerationConfig? = null,
)

@Serializable
data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val error: GeminiError? = null,
)

@Serializable
data class GeminiCandidate(val content: GeminiContent? = null)

@Serializable
data class GeminiError(val message: String = "")

/** Pure (network-free) extraction of text / error from a generateContent response. */
object GeminiResponseParser {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    /** First candidate's text, or "" if none. */
    fun extractText(body: String): String {
        val response = runCatching { json.decodeFromString<GeminiResponse>(body) }.getOrNull()
            ?: return ""
        return response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
    }

    /** Error message if the body carries one, else null. */
    fun errorMessage(body: String): String? {
        val response = runCatching { json.decodeFromString<GeminiResponse>(body) }.getOrNull()
        return response?.error?.message?.takeIf { it.isNotBlank() }
    }
}
