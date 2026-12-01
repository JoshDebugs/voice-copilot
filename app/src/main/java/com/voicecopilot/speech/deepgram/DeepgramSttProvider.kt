package com.voicecopilot.speech.deepgram

import android.util.Log
import com.voicecopilot.core.datastore.SettingsRepository
import com.voicecopilot.domain.stt.SttEvent
import com.voicecopilot.domain.stt.SttProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import javax.inject.Inject

/**
 * Streams PCM to Deepgram's real-time API over a WebSocket and emits transcript
 * events. Audio is sent as binary frames; when the [audio] flow completes we send
 * `CloseStream` so Deepgram flushes the trailing final result before closing.
 */
class DeepgramSttProvider @Inject constructor(
    private val client: OkHttpClient,
    private val settings: SettingsRepository,
) : SttProvider {

    override val name = "Deepgram"

    override fun transcribe(audio: Flow<ByteArray>): Flow<SttEvent> = callbackFlow {
        val key = settings.apiKey.first()
        if (key.isBlank()) {
            trySend(SttEvent.Failed("No Deepgram API key configured"))
            close()
            return@callbackFlow
        }

        trySend(SttEvent.Connecting)
        val producerScope: CoroutineScope = this
        var audioJob: Job? = null

        val request = Request.Builder()
            .url(STREAM_URL)
            .addHeader("Authorization", "Token $key")
            .build()

        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                trySend(SttEvent.Open(name))
                // Pump audio frames; on completion ask Deepgram to flush + close.
                audioJob = producerScope.launch {
                    runCatching {
                        audio.collect { frame -> webSocket.send(frame.toByteString()) }
                        webSocket.send(CLOSE_STREAM)
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                DeepgramParser.parse(text).forEach { trySend(SttEvent.Segment(it)) }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                // Deepgram sends only text frames; ignore any binary.
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(NORMAL_CLOSURE, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                close()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "WebSocket failure", t)
                trySend(SttEvent.Failed(t.message ?: "Deepgram connection failed"))
                close()
            }
        }

        val webSocket = client.newWebSocket(request, listener)

        awaitClose {
            audioJob?.cancel()
            webSocket.close(NORMAL_CLOSURE, null)
        }
    }

    private companion object {
        const val TAG = "DeepgramStt"
        const val NORMAL_CLOSURE = 1000
        const val CLOSE_STREAM = "{\"type\":\"CloseStream\"}"
        const val STREAM_URL = "wss://api.deepgram.com/v1/listen" +
            "?encoding=linear16&sample_rate=16000&channels=1" +
            "&model=nova-2&punctuate=true&smart_format=true" +
            "&interim_results=true&diarize=true"
    }
}
