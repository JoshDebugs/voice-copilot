package com.voicecopilot.feature.cue

import com.voicecopilot.domain.reasoning.Cue

/** The six screens of the Cue state machine. */
enum class CueScreen { ONBOARDING, IDLE, LIVE, RECAP, HISTORY, SETTINGS }

/** Per-screen particle-energy target the orb eases toward (from the handoff). */
fun energyFor(screen: CueScreen): Float = when (screen) {
    CueScreen.IDLE -> 0.34f
    CueScreen.LIVE -> 0.70f
    CueScreen.RECAP -> 0.14f
    CueScreen.ONBOARDING -> 0.42f
    CueScreen.HISTORY -> 0.10f
    CueScreen.SETTINGS -> 0.08f
}

/**
 * Scripted demo cues — the salary-negotiation session from the prototype. In production
 * these come live from the speech + reasoning pipeline; the UI contract is identical
 * (a stream of [Cue] objects rendered one at a time). See [CueViewModel.USE_SCRIPTED_DEMO].
 */
val DEMO_CUES: List<Cue> = listOf(
    Cue("Open strong", "\"Let's start with the billing redesign — it cut churn 12%.\"", "Lead with a number, not the ask."),
    Cue("Make the ask", "\"Given that, I'd like to move my salary to \$145k.\"", "They just agreed you're valuable — ask now."),
    Cue("Hold the silence", "Say nothing. Let them respond first.", "Whoever speaks first usually concedes."),
    Cue("Lock the next step", "\"Can we agree to revisit this by Friday?\"", "Leave with a commitment, not a maybe."),
)

/** A past coached session (sample data; real persistence is a TODO). */
data class HistoryItem(val title: String, val meta: String)

val SAMPLE_HISTORY: List<HistoryItem> = listOf(
    HistoryItem("Salary check-in with Dana", "just now · 4 cues"),
    HistoryItem("First call with a new client", "today, 11:30 · 7 cues"),
    HistoryItem("Hard feedback for Sam", "yesterday · 5 cues"),
    HistoryItem("Landlord about the deposit", "Mon · 3 cues"),
    HistoryItem("Reconnecting with an old friend", "Sun · 6 cues"),
    HistoryItem("Pitch to the design team", "last week · 9 cues"),
)
