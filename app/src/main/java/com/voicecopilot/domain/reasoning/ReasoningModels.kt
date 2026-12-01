package com.voicecopilot.domain.reasoning

/**
 * The coaching lens the copilot decides the next cue through. Each mode only reframes
 * the prompt — the output shape is identical — so the user can switch mid-conversation
 * and the next cue adopts the new lens.
 */
enum class CoachMode(val displayName: String, val lens: String) {
    GENERAL("General", "Aim for the best overall outcome for Me in this conversation."),
    NEGOTIATION("Negotiation", "Maximise Me's leverage: anchors, concessions, walk-away. Counter pressure tactics."),
    SALES("Sales", "Move toward a clear commitment: surface the real objection, build value, close."),
    INTERVIEW("Interview", "Help Me answer what's really being probed and land strong, concrete answers."),
    DATING("Dating", "Build genuine rapport and warmth; read interest and keep the connection flowing."),
    DEBATE("Debate", "Strengthen Me's argument, expose logical gaps, and counter rhetorical tactics."),
    SUPPORT("Support", "Help Me make the other person feel genuinely heard and supported.");

    companion object {
        fun from(raw: String?): CoachMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: GENERAL
    }
}

/**
 * One live coaching cue — "what to say next" — shown one at a time in the orb. This is
 * the UI contract the Live screen renders and the production reasoning pipeline emits.
 */
data class Cue(
    /** Short uppercase tag for the moment, e.g. "Open strong". */
    val label: String,
    /** The hero line: the literal thing to say (often quoted) or a short action. */
    val text: String,
    /** One short sentence of rationale, e.g. "Lead with a number, not the ask." */
    val why: String,
)

/** Observable, UI-facing state of the reasoning engine for the current conversation. */
data class ReasoningState(
    val mode: CoachMode = CoachMode.GENERAL,
    val cue: Cue? = null,
    val isThinking: Boolean = false,
    val error: String? = null,
)
