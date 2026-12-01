package com.voicecopilot.domain.speaker

/**
 * Resolves diarised speaker indices into display identities ("Me" / "Them" / …).
 * The pluggable seam for speaker ID: a simple, stable default implements it now; an
 * on-device voiceprint matcher can replace it later behind the same contract.
 *
 * @param stats per-speaker accumulators, iterated in first-seen order.
 * @param manualMeIndex the user's explicit "this is me" choice (overrides everything).
 * @param currentMeIndex the previously resolved "Me" (passed back in for stability).
 */
interface SpeakerIdentifier {
    fun label(
        stats: Map<Int, SpeakerStats>,
        manualMeIndex: Int?,
        currentMeIndex: Int?,
    ): SpeakerLabeling
}
