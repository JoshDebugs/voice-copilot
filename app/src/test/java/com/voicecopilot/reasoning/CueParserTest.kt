package com.voicecopilot.reasoning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CueParserTest {

    @Test
    fun `parses label text and why`() {
        val cue = CueParser.parse(
            """{"label":"Make the ask","text":"I'd like to move my salary to $145k.","why":"They just agreed you're valuable."}""",
        )!!
        assertEquals("Make the ask", cue.label)
        assertEquals("I'd like to move my salary to $145k.", cue.text)
        assertEquals("They just agreed you're valuable.", cue.why)
    }

    @Test
    fun `tolerates code fences and missing optional fields`() {
        val cue = CueParser.parse("```json\n{\"text\":\"Say nothing. Let them respond.\"}\n```")!!
        assertEquals("Say nothing. Let them respond.", cue.text)
        assertEquals("", cue.label)
        assertEquals("", cue.why)
    }

    @Test
    fun `returns null when there is no text, or on garbage`() {
        assertNull(CueParser.parse("""{"label":"Open","why":"because"}"""))
        assertNull(CueParser.parse("""{"text":"   "}"""))
        assertNull(CueParser.parse("not json"))
        assertNull(CueParser.parse(""))
    }
}
