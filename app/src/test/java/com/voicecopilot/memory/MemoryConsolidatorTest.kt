package com.voicecopilot.memory

import com.voicecopilot.domain.llm.LlmProvider
import com.voicecopilot.domain.memory.FactType
import com.voicecopilot.domain.memory.MemoryTurn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryConsolidatorTest {

    private class FakeLlm(
        private val response: String? = null,
        private val fail: Boolean = false,
    ) : LlmProvider {
        override val name = "fake"
        var lastUser: String? = null
        override suspend fun complete(systemPrompt: String, userPrompt: String, jsonMode: Boolean): String {
            lastUser = userPrompt
            if (fail) throw RuntimeException("boom")
            return response!!
        }
    }

    @Test
    fun `consolidates new turns into summary and facts and includes context in the prompt`() = runTest {
        val fake = FakeLlm("""{"summary":"S","facts":[{"type":"goal","content":"close the deal"}]}""")
        val result = MemoryConsolidator(fake).consolidate(
            currentSummary = "prior summary",
            newTurns = listOf(MemoryTurn("Me", "hi", 0), MemoryTurn("Them", "hello", 1)),
        )!!

        assertEquals("S", result.summary)
        assertEquals(FactType.GOAL, result.facts[0].type)
        assertTrue(fake.lastUser!!.contains("prior summary"))
        assertTrue(fake.lastUser!!.contains("Me: hi"))
    }

    @Test
    fun `empty turns short-circuit without calling the model`() = runTest {
        val fake = FakeLlm("unused")
        assertNull(MemoryConsolidator(fake).consolidate("s", emptyList()))
        assertNull(fake.lastUser)
    }

    @Test
    fun `an LLM failure yields null rather than throwing`() = runTest {
        val fake = FakeLlm(fail = true)
        assertNull(MemoryConsolidator(fake).consolidate("s", listOf(MemoryTurn("Me", "hi", 0))))
    }

    @Test
    fun `known facts are listed in the prompt so the model can avoid repeating them`() = runTest {
        val fake = FakeLlm("""{"summary":"S","facts":[]}""")
        MemoryConsolidator(fake).consolidate(
            currentSummary = "sum",
            newTurns = listOf(MemoryTurn("Me", "hi", 0)),
            knownFacts = listOf("Sarah", "deadline is Friday"),
        )
        assertTrue(fake.lastUser!!.contains("KNOWN FACTS"))
        assertTrue(fake.lastUser!!.contains("Sarah"))
    }
}
