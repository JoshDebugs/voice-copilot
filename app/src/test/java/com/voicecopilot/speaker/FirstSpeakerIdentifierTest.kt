package com.voicecopilot.speaker

import com.voicecopilot.domain.speaker.SpeakerStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirstSpeakerIdentifierTest {

    private val identifier = FirstSpeakerIdentifier()

    /** Build an insertion-ordered map so "first seen" is well defined. */
    private fun stats(vararg entries: Pair<Int, Long>): Map<Int, SpeakerStats> =
        linkedMapOf(*entries.map { (i, ms) -> i to SpeakerStats(i, wordCount = 1, speakingMs = ms) }.toTypedArray())

    @Test
    fun `first speaker to cross the threshold becomes Me, the other becomes Them`() {
        val s = stats(1 to 2_000, 0 to 3_000) // index 1 seen first and is over threshold
        val labeling = identifier.label(s, manualMeIndex = null, currentMeIndex = null)
        assertEquals(1, labeling.meIndex)
        assertEquals("Me", labeling.names[1])
        assertEquals("Them", labeling.names[0])
    }

    @Test
    fun `the auto pick is sticky - it does not flip once chosen`() {
        val s = stats(0 to 2_000, 1 to 9_000) // index 1 now talks far more
        // index 0 was already resolved as Me in a prior call
        val labeling = identifier.label(s, manualMeIndex = null, currentMeIndex = 0)
        assertEquals(0, labeling.meIndex)
        assertEquals("Me", labeling.names[0])
    }

    @Test
    fun `manual override wins over the sticky auto pick`() {
        val s = stats(0 to 5_000, 1 to 2_000)
        val labeling = identifier.label(s, manualMeIndex = 1, currentMeIndex = 0)
        assertEquals(1, labeling.meIndex)
        assertEquals("Me", labeling.names[1])
        assertEquals("Them", labeling.names[0])
    }

    @Test
    fun `three speakers label the non-me ones Speaker 2 and Speaker 3`() {
        val s = stats(0 to 5_000, 1 to 2_000, 2 to 2_000)
        val labeling = identifier.label(s, manualMeIndex = null, currentMeIndex = null)
        assertEquals(0, labeling.meIndex)
        assertEquals("Me", labeling.names[0])
        assertEquals("Speaker 2", labeling.names[1])
        assertEquals("Speaker 3", labeling.names[2])
    }

    @Test
    fun `no Me until a speaker passes the minimum talk time`() {
        val s = stats(0 to 500) // below the 1500ms threshold
        val labeling = identifier.label(s, manualMeIndex = null, currentMeIndex = null)
        assertNull(labeling.meIndex)
        assertEquals("Speaker 1", labeling.names[0])
    }
}
