package com.voicecopilot.speaker

import com.voicecopilot.domain.speaker.SpeakerIdentifier
import com.voicecopilot.domain.speaker.SpeakerLabeling
import com.voicecopilot.domain.speaker.SpeakerStats
import javax.inject.Inject

/**
 * Stable, deterministic "Me" detection: the **first speaker to talk past a short
 * threshold** is taken as the user (you press record, then you tend to speak), and
 * that choice **sticks** for the rest of the session so the label never flaps. A
 * manual tap always wins.
 *
 * Deliberately uses only offset-invariant talk-time — no audio-level/clock
 * correlation — so it's robust and verifiable. A persistent on-device voiceprint
 * matcher is the planned upgrade behind this same [SpeakerIdentifier] interface.
 */
class FirstSpeakerIdentifier @Inject constructor() : SpeakerIdentifier {

    override fun label(
        stats: Map<Int, SpeakerStats>,
        manualMeIndex: Int?,
        currentMeIndex: Int?,
    ): SpeakerLabeling {
        if (stats.isEmpty()) return SpeakerLabeling()

        val me = when {
            manualMeIndex != null && manualMeIndex in stats -> manualMeIndex
            currentMeIndex != null && currentMeIndex in stats -> currentMeIndex // sticky: never re-pick
            else -> stats.entries.firstOrNull { it.value.speakingMs >= MIN_MS_FOR_ME }?.key
        }

        val sortedIndices = stats.keys.sorted()
        if (me == null) {
            // Not confident yet — neutral labels until someone clearly holds the floor.
            return SpeakerLabeling(names = sortedIndices.associateWith { "Speaker ${it + 1}" })
        }

        val otherCount = sortedIndices.count { it != me }
        var n = 2
        val names = sortedIndices.associateWith { idx ->
            when {
                idx == me -> "Me"
                otherCount == 1 -> "Them"
                else -> "Speaker ${n++}"
            }
        }
        return SpeakerLabeling(meIndex = me, names = names)
    }

    private companion object {
        const val MIN_MS_FOR_ME = 1_500L
    }
}
