package com.voicecopilot.memory

import com.voicecopilot.domain.memory.FactType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryConsolidationParserTest {

    @Test
    fun `parses summary and typed facts`() {
        val json = """
            {"summary":"They discussed the Q3 budget.","facts":[
              {"type":"name","content":"Sarah"},
              {"type":"promise","content":"send the proposal by Friday"}
            ]}
        """.trimIndent()

        val result = MemoryConsolidationParser.parse(json)!!
        assertEquals("They discussed the Q3 budget.", result.summary)
        assertEquals(2, result.facts.size)
        assertEquals(FactType.NAME, result.facts[0].type)
        assertEquals("Sarah", result.facts[0].content)
        assertEquals(FactType.PROMISE, result.facts[1].type)
    }

    @Test
    fun `tolerates markdown code fences`() {
        val fenced = "```json\n{\"summary\":\"hi\",\"facts\":[]}\n```"
        val result = MemoryConsolidationParser.parse(fenced)!!
        assertEquals("hi", result.summary)
        assertTrue(result.facts.isEmpty())
    }

    @Test
    fun `unknown fact type maps to OTHER and blank content is dropped`() {
        val json =
            """{"summary":"x","facts":[{"type":"vibe","content":"good"},{"type":"fact","content":"  "}]}"""
        val result = MemoryConsolidationParser.parse(json)!!
        assertEquals(1, result.facts.size)
        assertEquals(FactType.OTHER, result.facts[0].type)
    }

    @Test
    fun `returns null on malformed or empty input`() {
        assertNull(MemoryConsolidationParser.parse("not json at all"))
        assertNull(MemoryConsolidationParser.parse(""))
    }
}
