package com.voicecopilot.memory

import com.voicecopilot.domain.memory.Fact
import com.voicecopilot.domain.memory.FactType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class ConsolidationResult(val summary: String, val facts: List<Fact>)

/** Pure parser for the LLM's memory-consolidation JSON. Tolerant of fences/garbage. */
object MemoryConsolidationParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Serializable
    private data class Raw(val summary: String = "", val facts: List<RawFact> = emptyList())

    @Serializable
    private data class RawFact(val type: String = "fact", val content: String = "")

    fun parse(text: String): ConsolidationResult? {
        val cleaned = stripFences(text)
        if (cleaned.isEmpty()) return null
        val raw = runCatching { json.decodeFromString<Raw>(cleaned) }.getOrNull() ?: return null
        val facts = raw.facts
            .filter { it.content.isNotBlank() }
            .map { Fact(FactType.from(it.type), it.content.trim()) }
        return ConsolidationResult(summary = raw.summary.trim(), facts = facts)
    }

    private fun stripFences(s: String): String {
        val t = s.trim()
        if (!t.startsWith("```")) return t
        return t.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    }
}
