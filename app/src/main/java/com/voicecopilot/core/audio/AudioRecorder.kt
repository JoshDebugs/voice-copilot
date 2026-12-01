package com.voicecopilot.core.audio

import android.Manifest
import android.annotation.SuppressLint
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.annotation.RequiresPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Owns the [AudioRecord] hardware session and turns it into a continuous PCM
 * stream written to a WAV file, while exposing observable state (level meter,
 * sample-accurate duration, lifecycle) for the UI.
 *
 * Design notes:
 *  - Capture runs on a dedicated IO coroutine so it never blocks the main thread
 *    (Performance goal: "recording should never freeze").
 *  - Duration is derived from the sample count, not the wall clock, so it can
 *    never drift away from the audio actually written to disk.
 *  - A single, app-scoped [Singleton] instance is shared between the foreground
 *    [com.voicecopilot.service.RecordingService] (which drives start/stop) and
 *    the UI ViewModel (which observes the flows). The Service owns the Android
 *    lifecycle; this class owns the audio.
 *
 * In Phase 2 the same read loop will additionally push PCM frames into an STT
 * provider; the WAV write path stays as the local source of truth.
 */
@Singleton
class AudioRecorder @Inject constructor() {

    private val _state = MutableStateFlow<RecorderState>(RecorderState.Idle)
    val state: StateFlow<RecorderState> = _state.asStateFlow()

    /** Normalised RMS amplitude in [0f, 1f] for the live level meter. */
    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _pcmStream = MutableSharedFlow<ByteArray>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST, // never block capture for a slow consumer
    )

    /** Raw little-endian 16-bit PCM frames (~100 ms each) for downstream consumers (STT). */
    val pcmStream: SharedFlow<ByteArray> = _pcmStream.asSharedFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null

    @Volatile
    var lastOutputFile: File? = null
        private set

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun start(outputFile: File) {
        if (_state.value.isRecording) return
        lastOutputFile = outputFile
        _state.value = RecorderState.Recording
        // Hand off to a new capture coroutine that FIRST waits for any previous
        // loop to fully tear down (release the mic, close its WAV) before opening
        // a new AudioRecord. A cancelled loop can still be blocked in the native
        // recorder.read() for up to one read window, so without this join a rapid
        // stop→start would briefly run two AudioRecords against the same mic and
        // the new one would fail with "mic busy".
        val previous = captureJob
        captureJob = scope.launch {
            previous?.cancelAndJoin()
            // Reset the meters only now that the old loop is guaranteed gone, so it
            // cannot clobber the new recording's freshly-zeroed duration/amplitude.
            _durationMs.value = 0
            _amplitude.value = 0f
            captureLoop(outputFile)
        }
    }

    fun stop() {
        if (!_state.value.isRecording) return
        // Flip the state first: the capture loop checks it each iteration and
        // exits cleanly within one read window, finalising the WAV header.
        _state.value = RecorderState.Stopped
        // Cancel but deliberately keep the job reference — the loop is likely still
        // blocked in recorder.read() and only tears down after that returns. The
        // next start() cancelAndJoins this job before opening a new AudioRecord.
        captureJob?.cancel()
        _amplitude.value = 0f
    }

    @SuppressLint("MissingPermission") // start() carries the @RequiresPermission contract
    private suspend fun captureLoop(outputFile: File) {
        val minBuffer = AudioRecord.getMinBufferSize(
            AudioConfig.SAMPLE_RATE,
            AudioConfig.CHANNEL_MASK,
            AudioConfig.ENCODING,
        )
        if (minBuffer <= 0) {
            fail("AudioRecord.getMinBufferSize returned $minBuffer")
            return
        }

        // Read ~100 ms per iteration, but never below the hardware minimum.
        val windowSamples = AudioConfig.SAMPLE_RATE * AudioConfig.READ_WINDOW_MS / 1000
        val bufferSizeBytes = maxOf(minBuffer, windowSamples * 2)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                AudioConfig.SAMPLE_RATE,
                AudioConfig.CHANNEL_MASK,
                AudioConfig.ENCODING,
                bufferSizeBytes,
            )
        } catch (e: Exception) {
            fail("AudioRecord construction failed: ${e.message}")
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            fail("AudioRecord failed to initialise (mic busy or permission denied)")
            return
        }

        val writer = WavFileWriter(outputFile)
        val buffer = ShortArray(bufferSizeBytes / 2)
        var totalSamples = 0L

        try {
            writer.open()
            recorder.startRecording()
            while (coroutineContext.isActive && _state.value.isRecording) {
                val read = recorder.read(buffer, 0, buffer.size)
                when {
                    read > 0 -> {
                        writer.writeSamples(buffer, read)
                        _pcmStream.tryEmit(toLittleEndianBytes(buffer, read))
                        totalSamples += read
                        _durationMs.value = totalSamples * 1000L / AudioConfig.SAMPLE_RATE
                        _amplitude.value = rms(buffer, read)
                    }
                    read < 0 -> {
                        fail("AudioRecord.read error code $read")
                        break
                    }
                }
            }
        } catch (e: Exception) {
            fail("Capture loop crashed: ${e.message}")
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
            writer.close()
            Log.i(TAG, "Recording finalised: ${outputFile.absolutePath} ($totalSamples samples)")
        }
    }

    private fun fail(message: String) {
        Log.e(TAG, message)
        _state.value = RecorderState.Error(message)
        _amplitude.value = 0f
    }

    /** Copies [count] samples as little-endian 16-bit PCM bytes for the STT stream. */
    private fun toLittleEndianBytes(buffer: ShortArray, count: Int): ByteArray {
        val out = ByteArray(count * 2)
        var j = 0
        for (i in 0 until count) {
            val sample = buffer[i].toInt()
            out[j++] = (sample and 0xFF).toByte()
            out[j++] = ((sample shr 8) and 0xFF).toByte()
        }
        return out
    }

    /** Root-mean-square of the window, normalised against full-scale 16-bit. */
    private fun rms(buffer: ShortArray, count: Int): Float {
        if (count == 0) return 0f
        var sumSquares = 0.0
        for (i in 0 until count) {
            val sample = buffer[i].toDouble()
            sumSquares += sample * sample
        }
        val rms = sqrt(sumSquares / count)
        return min(1f, (rms / Short.MAX_VALUE).toFloat())
    }

    private companion object {
        const val TAG = "AudioRecorder"
    }
}
