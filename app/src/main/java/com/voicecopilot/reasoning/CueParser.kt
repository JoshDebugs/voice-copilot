package com.voicecopilot.reasoning

import com.voicecopilot.domain.reasoning.Cue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Pure parser for the copilot's cue JSON ({label, text, why}). Tolerant of code fences
 * and stray prose. The cue is dropped if it has no [Cue.text] — the hero line — since
 * there'd be nothing to show in the orb.
 */
object CueParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Serializable
    private data class Raw(val label: String = "", val text: String = "", val why: String = "")

    fun parse(raw: String): Cue? {
        val cleaned = stripFences(raw)
        if (cleaned.isEmpty()) return null
        val r = runCatching { json.decodeFromString<Raw>(cleaned) }.getOrNull() ?: return null
        if (r.text.isBlank()) return null
        return Cue(label = r.label.trim(), text = r.text.trim(), why = r.why.trim())
    }

    private fun stripFences(s: String): String {
        val t = s.trim()
        if (!t.startsWith("```")) return t
        return t.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    }
}
