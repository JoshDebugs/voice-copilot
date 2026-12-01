package com.voicecopilot.llm.gemini

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GeminiResponseParserTest {

    @Test
    fun `extracts the first candidate's text`() {
        val body = """{"candidates":[{"content":{"parts":[{"text":"hello world"}],"role":"model"}}]}"""
        assertEquals("hello world", GeminiResponseParser.extractText(body))
    }

    @Test
    fun `returns empty when there are no candidates`() {
        assertEquals("", GeminiResponseParser.extractText("""{"candidates":[]}"""))
    }

    @Test
    fun `surfaces an API error message`() {
        val body = """{"error":{"message":"API key not valid","code":400}}"""
        assertEquals("API key not valid", GeminiResponseParser.errorMessage(body))
    }

    @Test
    fun `no error yields null`() {
        assertNull(GeminiResponseParser.errorMessage("""{"candidates":[]}"""))
    }
}
