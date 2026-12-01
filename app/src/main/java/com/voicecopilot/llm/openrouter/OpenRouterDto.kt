package com.voicecopilot.llm.openrouter

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class OrMessage(val role: String, val content: String)

@Serializable
data class OrRequest(
    val model: String,
    val messages: List<OrMessage>,
    val temperature: Double = 0.3,
    @SerialName("max_tokens") val maxTokens: Int = 512,
)

@Serializable
data class OrChoiceMessage(val content: String = "")

@Serializable
data class OrChoice(val message: OrChoiceMessage? = null)

@Serializable
data class OrError(val message: String = "")

@Serializable
data class OrResponse(
    val choices: List<OrChoice> = emptyList(),
    val error: OrError? = null,
)

/** Pure (network-free) extraction of text / error from an OpenRouter chat completion. */
object OpenRouterParser {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun extractText(body: String): String {
        val response = runCatching { json.decodeFromString<OrResponse>(body) }.getOrNull() ?: return ""
        return response.choices.firstOrNull()?.message?.content ?: ""
    }

    fun errorMessage(body: String): String? {
        val response = runCatching { json.decodeFromString<OrResponse>(body) }.getOrNull()
        return response?.error?.message?.takeIf { it.isNotBlank() }
    }
}
