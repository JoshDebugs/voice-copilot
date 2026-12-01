package com.voicecopilot.reasoning

import com.voicecopilot.domain.reasoning.CoachMode
import org.junit.Assert.assertEquals
import org.junit.Test

class CoachModeTest {

    @Test
    fun `from maps known names case-insensitively`() {
        assertEquals(CoachMode.NEGOTIATION, CoachMode.from("NEGOTIATION"))
        assertEquals(CoachMode.SALES, CoachMode.from("sales"))
        assertEquals(CoachMode.SUPPORT, CoachMode.from(" Support "))
    }

    @Test
    fun `from falls back to GENERAL for unknown or blank`() {
        assertEquals(CoachMode.GENERAL, CoachMode.from("therapist"))
        assertEquals(CoachMode.GENERAL, CoachMode.from(""))
        assertEquals(CoachMode.GENERAL, CoachMode.from(null))
    }
}
