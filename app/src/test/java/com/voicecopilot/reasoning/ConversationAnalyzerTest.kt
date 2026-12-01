package com.voicecopilot.reasoning

import com.voicecopilot.domain.llm.LlmProvider
import com.voicecopilot.domain.memory.Fact
import com.voicecopilot.domain.memory.FactType
import com.voicecopilot.domain.memory.MemoryContext
import com.voicecopilot.domain.memory.MemoryTurn
import com.voicecopilot.domain.reasoning.CoachMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationAnalyzerTest {

    private class FakeLlm(
        private val response: String? = null,
        private val failWith: Throwable? = null,
    ) : LlmProvider {
        override val name = "fake"
        var lastSystem: String? = null
        var lastUser: String? = null
        var calls = 0
        override suspend fun complete(systemPrompt: String, userPrompt: String, jsonMode: Boolean): String {
            calls++
            lastSystem = systemPrompt
            lastUser = userPrompt
            failWith?.let { throw it }
            return response!!
        }
    }

    private val context = MemoryContext(
        summary = "Negotiation over a contract renewal.",
        recentTranscript = "Me: Can you do better on price?\nThem: That's already our floor.",
        facts = listOf(Fact(FactType.NAME, "Dana"), Fact(FactType.GOAL, "renew at a discount")),
    )
    private val latest = listOf(MemoryTurn("Them", "Honestly, take it or leave it.", 0))

    @Test
    fun `builds a lens-and-context prompt and returns the parsed cue`() = runTest {
        val fake = FakeLlm("""{"label":"Hold firm","text":"Don't commit — counter their anchor.","why":"First mover concedes."}""")
        val result = ConversationAnalyzer(fake).analyze(context, latest, CoachMode.NEGOTIATION)!!

        assertEquals("Hold firm", result.label)
        assertEquals("Don't commit — counter their anchor.", result.text)
        assertEquals("First mover concedes.", result.why)
        // The system prompt carries the negotiation lens; the user prompt carries context + the latest line.
        assertTrue(fake.lastSystem!!.contains(CoachMode.NEGOTIATION.lens))
        assertTrue(fake.lastUser!!.contains("Negotiation over a contract renewal."))
        assertTrue(fake.lastUser!!.contains("Dana"))
        assertTrue(fake.lastUser!!.contains("take it or leave it"))
    }

    @Test
    fun `empty latest exchange short-circuits without calling the model`() = runTest {
        val fake = FakeLlm("unused")
        assertNull(ConversationAnalyzer(fake).analyze(context, emptyList(), CoachMode.GENERAL))
        assertEquals(0, fake.calls)
    }

    @Test
    fun `a model failure yields null rather than throwing`() = runTest {
        val fake = FakeLlm(failWith = RuntimeException("503"))
        assertNull(ConversationAnalyzer(fake).analyze(context, latest, CoachMode.GENERAL))
    }

    @Test
    fun `cancellation propagates instead of being swallowed`() = runTest {
        val fake = FakeLlm(failWith = CancellationException("session ended"))
        var propagated = false
        try {
            ConversationAnalyzer(fake).analyze(context, latest, CoachMode.GENERAL)
        } catch (e: CancellationException) {
            propagated = true
        }
        assertTrue(propagated)
    }
}
