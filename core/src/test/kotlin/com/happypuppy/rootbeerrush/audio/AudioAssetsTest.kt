package com.happypuppy.rootbeerrush.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

class AudioAssetsTest {

    private fun resolveSfxDir(): File {
        val candidates = listOf(
            File("src/main/assets/sfx"),
            File("app/src/main/assets/sfx"),
            File("../app/src/main/assets/sfx"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate assets/sfx directory from working dir ${System.getProperty("user.dir")}")
    }

    @Test
    fun allRequiredSfxFilesExistAre44100HzMono16BitPcmAndNormalized() {
        val sfxDir = resolveSfxDir()

        for (name in TapperAudioController.REQUIRED_SFX_NAMES) {
            val wavFile = File(sfxDir, "$name.wav")
            assertTrue("Missing SFX asset: ${wavFile.path}", wavFile.isFile)

            val bytes = wavFile.readBytes()
            assertTrue(
                "${wavFile.name} size ${bytes.size} outside SoundPool-safe bounds [1024, 256000]",
                bytes.size in 1_024..256_000,
            )

            val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))

            // Walk RIFF chunks safely to find fmt and data
            var offset = 12
            var audioFormat = -1
            var channels = -1
            var sampleRate = -1
            var bitsPerSample = -1
            var dataOffset = -1
            var dataSize = -1

            while (offset + 8 <= bytes.size) {
                val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
                val chunkSize = header.getInt(offset + 4)
                val bodyStart = offset + 8
                if (chunkId == "fmt " && bodyStart + 16 <= bytes.size) {
                    audioFormat = header.getShort(bodyStart).toInt() and 0xFFFF
                    channels = header.getShort(bodyStart + 2).toInt() and 0xFFFF
                    sampleRate = header.getInt(bodyStart + 4)
                    bitsPerSample = header.getShort(bodyStart + 14).toInt() and 0xFFFF
                } else if (chunkId == "data") {
                    dataOffset = bodyStart
                    dataSize = chunkSize
                    break
                }
                offset = bodyStart + chunkSize + (chunkSize and 1)
            }

            assertEquals("${wavFile.name} must be PCM (1)", 1, audioFormat)
            assertEquals("${wavFile.name} must be mono", 1, channels)
            assertEquals("${wavFile.name} must be 44100 Hz", 44100, sampleRate)
            assertEquals("${wavFile.name} must be 16-bit", 16, bitsPerSample)
            assertTrue("${wavFile.name} missing data chunk", dataOffset > 0 && dataSize >= 2)
            assertTrue("${wavFile.name} truncated data chunk", dataOffset + dataSize <= bytes.size)

            val sampleCount = dataSize / 2
            var maxAbs = 0.0
            var sumSq = 0.0
            for (i in 0 until sampleCount) {
                val sample = header.getShort(dataOffset + i * 2).toDouble() / 32768.0
                val a = abs(sample)
                if (a > maxAbs) maxAbs = a
                sumSq += sample * sample
            }
            val rms = sqrt(sumSq / sampleCount)
            val peakDb = 20.0 * log10(maxAbs.coerceAtLeast(1e-9))
            val rmsDb = 20.0 * log10(rms.coerceAtLeast(1e-9))

            assertTrue(
                "${wavFile.name} peak ${"%.2f".format(peakDb)} dB outside [-2.0, -0.2] dB",
                peakDb in -2.0..-0.2,
            )
            assertTrue(
                "${wavFile.name} RMS ${"%.2f".format(rmsDb)} dB too quiet (<= -28 dB)",
                rmsDb > -28.0,
            )
        }
    }
}
