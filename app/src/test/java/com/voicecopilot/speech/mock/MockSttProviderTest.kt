package com.voicecopilot.speech.mock

import com.voicecopilot.domain.stt.SttEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class MockSttProviderTest {

    @Test
    fun `completes when the audio flow ends instead of streaming forever`() = runTest {
        val provider = MockSttProvider()
        // Audio that ends immediately, as if the user stopped recording right away.
        val audio = flow {
            emit(ByteArray(8))
            emit(ByteArray(8))
        }

        // If the mock ignored end-of-audio (the bug), toList() would never return and
        // runTest would fail by timeout. Reaching the assertions proves it terminates.
        val events = provider.transcribe(audio).toList()

        assertTrue("expected a Connecting event", events.any { it is SttEvent.Connecting })
        assertTrue("expected an Open event", events.any { it is SttEvent.Open })
    }

    @Test
    fun `streams transcript segments while audio is flowing`() = runTest {
        val provider = MockSttProvider()
        // ~3s of audio (virtual time) so the scripted loop has time to finalise a line.
        val audio: Flow<ByteArray> = flow {
            repeat(12) {
                emit(ByteArray(8))
                delay(250)
            }
        }

        val events = provider.transcribe(audio).toList()

        assertTrue("expected an Open event", events.any { it is SttEvent.Open })
        assertTrue(
            "expected at least one finalised segment while audio flowed",
            events.any { it is SttEvent.Segment && it.segment.isFinal },
        )
    }
}
