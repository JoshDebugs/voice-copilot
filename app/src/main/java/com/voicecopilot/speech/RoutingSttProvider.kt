package com.voicecopilot.speech

import com.voicecopilot.core.datastore.SettingsRepository
import com.voicecopilot.domain.stt.SttEvent
import com.voicecopilot.domain.stt.SttProvider
import com.voicecopilot.speech.deepgram.DeepgramSttProvider
import com.voicecopilot.speech.mock.MockSttProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Chooses the concrete STT engine per session: Deepgram when an API key is set,
 * otherwise the mock. Decided at session start so adding a key takes effect on the
 * next recording without any restart.
 */
@Singleton
class RoutingSttProvider @Inject constructor(
    private val deepgram: DeepgramSttProvider,
    private val mock: MockSttProvider,
    private val settings: SettingsRepository,
) : SttProvider {

    override val name = "Routing"

    override fun transcribe(audio: Flow<ByteArray>): Flow<SttEvent> = flow {
        val hasKey = settings.apiKey.first().isNotBlank()
        val provider: SttProvider = if (hasKey) deepgram else mock
        emitAll(provider.transcribe(audio))
    }
}
