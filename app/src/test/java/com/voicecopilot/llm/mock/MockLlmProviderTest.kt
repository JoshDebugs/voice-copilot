package com.voicecopilot.llm.mock

import com.voicecopilot.memory.MemoryConsolidationParser
import com.voicecopilot.reasoning.CueParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNotNull
import org.junit.Test

class MockLlmProviderTest {

    @Test
    fun `returns cue-shaped JSON for a copilot prompt`() = runTest {
        // The marker "conversation copilot" is what the mock keys on.
        val out = MockLlmProvider().complete(
            systemPrompt = "You are a real-time conversation copilot …",
            userPrompt = "MOST RECENT:\nThem: hi",
            jsonMode = true,
        )
        assertNotNull(CueParser.parse(out))
    }

    @Test
    fun `returns consolidation-shaped JSON for a memory prompt`() = runTest {
        val out = MockLlmProvider().complete(
            systemPrompt = "You maintain a running memory of a live conversation …",
            userPrompt = "EXISTING SUMMARY:\n(none)",
            jsonMode = true,
        )
        assertNotNull(MemoryConsolidationParser.parse(out))
    }
}
