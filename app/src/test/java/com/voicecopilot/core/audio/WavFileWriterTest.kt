package com.voicecopilot.core.audio

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-JVM unit test for the WAV header logic — no Android dependencies, so it
 * runs on the local JVM. Guards the one part of Phase 1 that's easy to get
 * subtly wrong (little-endian sizes) and silently produce an unplayable file.
 */
class WavFileWriterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `writes a valid 16kHz mono header with correct sizes`() {
        val file = tempFolder.newFile("test.wav")
        val sampleCount = 1_000
        val expectedDataBytes = sampleCount * 2
        val expectedRiffSize = 36 + expectedDataBytes

        WavFileWriter(file, sampleRate = 16_000, channels = 1, bitsPerSample = 16).apply {
            open()
            writeSamples(ShortArray(sampleCount) { (it % 100).toShort() }, sampleCount)
            close()
        }

        val bytes = file.readBytes()
        assertEquals("total file size", 44 + expectedDataBytes, bytes.size)
        assertEquals("RIFF", bytes.ascii(0, 4))
        assertEquals("WAVE", bytes.ascii(8, 4))
        assertEquals("fmt ", bytes.ascii(12, 4))
        assertEquals("data", bytes.ascii(36, 4))
        assertEquals("PCM format tag", 1, bytes.le16(20))
        assertEquals("channels", 1, bytes.le16(22))
        assertEquals("sample rate", 16_000, bytes.le32(24))
        assertEquals("riff size", expectedRiffSize, bytes.le32(4))
        assertEquals("data size", expectedDataBytes, bytes.le32(40))
    }

    @Test
    fun `header reflects written audio even before close (incremental patching)`() {
        // Simulates the process dying mid-recording: close() never runs, yet the
        // on-disk file must still be a valid, non-empty WAV.
        val file = tempFolder.newFile("partial.wav")
        val sampleCount = 500
        val expectedDataBytes = sampleCount * 2

        val writer = WavFileWriter(file, sampleRate = 16_000, channels = 1, bitsPerSample = 16)
        writer.open()
        writer.writeSamples(ShortArray(sampleCount) { 1 }, sampleCount)
        // Deliberately NOT calling close().

        val bytes = file.readBytes()
        assertEquals("total bytes on disk", 44 + expectedDataBytes, bytes.size)
        assertEquals("RIFF", bytes.ascii(0, 4))
        assertEquals("riff size patched before close", 36 + expectedDataBytes, bytes.le32(4))
        assertEquals("data size patched before close", expectedDataBytes, bytes.le32(40))

        writer.close()
    }

    private fun ByteArray.ascii(offset: Int, length: Int): String =
        String(copyOfRange(offset, offset + length), Charsets.US_ASCII)

    private fun ByteArray.le16(offset: Int): Int =
        ByteBuffer.wrap(this, offset, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()

    private fun ByteArray.le32(offset: Int): Int =
        ByteBuffer.wrap(this, offset, 4).order(ByteOrder.LITTLE_ENDIAN).int
}
