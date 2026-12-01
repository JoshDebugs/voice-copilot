package com.voicecopilot.core.audio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Streams 16-bit PCM samples into a valid WAV file.
 *
 * WAV stores the total file/data sizes in its 44-byte header, but those are
 * unknown until recording finishes. We therefore write a placeholder header on
 * [open], stream sample data as it arrives, and patch the size fields on [close]
 * via [RandomAccessFile]. This keeps memory flat regardless of recording length
 * (a one-hour conversation never lives in RAM).
 */
class WavFileWriter(
    private val file: File,
    private val sampleRate: Int = AudioConfig.SAMPLE_RATE,
    private val channels: Int = AudioConfig.CHANNELS,
    private val bitsPerSample: Int = AudioConfig.BITS_PER_SAMPLE,
) {
    private var raf: RandomAccessFile? = null
    private var dataBytes = 0L

    fun open() {
        val out = RandomAccessFile(file, "rw")
        out.setLength(0)
        out.write(buildHeader(dataSize = 0)) // placeholder, patched on close
        raf = out
        dataBytes = 0
    }

    /** Writes [count] little-endian 16-bit samples from the front of [samples]. */
    fun writeSamples(samples: ShortArray, count: Int) {
        val out = raf ?: error("WavFileWriter.open() must be called first")
        val bytes = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) bytes.putShort(samples[i])
        out.write(bytes.array())
        dataBytes += count * 2L
        // Patch the size fields in place after every write so the file on disk is a
        // valid, playable WAV at all times. If the process is killed before close()
        // runs (e.g. during the brief teardown window after stop), no audio is lost.
        patchSizesInPlace(out)
    }

    private fun patchSizesInPlace(out: RandomAccessFile) {
        val resume = out.filePointer // == end of file; restore so the next write appends
        out.seek(4)
        writeLeInt(out, (36 + dataBytes).toInt())  // RIFF chunk size
        out.seek(40)
        writeLeInt(out, dataBytes.toInt())          // data chunk size
        out.seek(resume)
    }

    private fun writeLeInt(out: RandomAccessFile, value: Int) {
        out.write(
            byteArrayOf(
                (value and 0xFF).toByte(),
                ((value shr 8) and 0xFF).toByte(),
                ((value shr 16) and 0xFF).toByte(),
                ((value shr 24) and 0xFF).toByte(),
            ),
        )
    }

    /** Patches the header with the final sizes and closes the file. */
    fun close() {
        val out = raf ?: return
        try {
            out.seek(0)
            out.write(buildHeader(dataSize = dataBytes))
        } finally {
            out.close()
            raf = null
        }
    }

    private fun buildHeader(dataSize: Long): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val riffSize = 36 + dataSize

        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(riffSize.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            // fmt chunk
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)                       // PCM fmt chunk size
            putShort(1)                      // audio format = PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            // data chunk
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize.toInt())
        }.array()
    }
}
