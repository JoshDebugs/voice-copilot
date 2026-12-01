package com.voicecopilot.speech.deepgram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the network-free translation of Deepgram streaming messages into
 * transcript segments — including splitting a finalised chunk that crosses a
 * speaker turn into one segment per speaker.
 */
class DeepgramParserTest {

    @Test
    fun `final single-speaker result uses word timing and punctuation`() {
        val json = """
            {"type":"Results","duration":1.04,"start":0.5,"is_final":true,"speech_final":true,
             "channel":{"alternatives":[{"transcript":"hello world","confidence":0.987,
               "words":[
                 {"word":"hello","punctuated_word":"Hello","start":0.5,"end":0.8,"speaker":0},
                 {"word":"world","punctuated_word":"world","start":0.8,"end":1.1,"speaker":0}
               ]}]}}
        """.trimIndent()

        val segments = DeepgramParser.parse(json)
        assertEquals(1, segments.size)
        val s = segments[0]
        assertEquals("Hello world", s.text)
        assertTrue(s.isFinal)
        assertEquals(500L, s.startMs)
        assertEquals(1100L, s.endMs)
        assertEquals(0, s.speaker)
        assertEquals(0.987f, s.confidence, 0.0001f)
    }

    @Test
    fun `final chunk crossing a speaker turn splits into one segment per speaker`() {
        val json = """
            {"type":"Results","is_final":true,
             "channel":{"alternatives":[{"transcript":"hi there yes sure","confidence":0.9,
               "words":[
                 {"word":"hi","start":0.0,"end":0.5,"speaker":0},
                 {"word":"there","start":0.5,"end":1.0,"speaker":0},
                 {"word":"yes","start":1.2,"end":1.6,"speaker":1},
                 {"word":"sure","start":1.6,"end":2.0,"speaker":1}
               ]}]}}
        """.trimIndent()

        val segments = DeepgramParser.parse(json)
        assertEquals(2, segments.size)
        assertEquals("hi there", segments[0].text)
        assertEquals(0, segments[0].speaker)
        assertEquals(0L, segments[0].startMs)
        assertEquals(1000L, segments[0].endMs)
        assertEquals("yes sure", segments[1].text)
        assertEquals(1, segments[1].speaker)
        assertEquals(1200L, segments[1].startMs)
        assertEquals(2000L, segments[1].endMs)
    }

    @Test
    fun `interim result is a single provisional segment`() {
        val json = """
            {"type":"Results","is_final":false,"start":0.0,"duration":0.4,
             "channel":{"alternatives":[{"transcript":"hel","confidence":0.4,
               "words":[{"word":"hel","start":0.0,"end":0.4,"speaker":0}]}]}}
        """.trimIndent()

        val segments = DeepgramParser.parse(json)
        assertEquals(1, segments.size)
        assertEquals("hel", segments[0].text)
        assertFalse(segments[0].isFinal)
    }

    @Test
    fun `ignores non-Results, empty, and malformed messages`() {
        assertTrue(DeepgramParser.parse("""{"type":"Metadata","duration":2.0}""").isEmpty())
        assertTrue(
            DeepgramParser.parse(
                """{"type":"Results","is_final":false,"channel":{"alternatives":[{"transcript":""}]}}""",
            ).isEmpty(),
        )
        assertTrue(DeepgramParser.parse("not json at all").isEmpty())
    }
}
