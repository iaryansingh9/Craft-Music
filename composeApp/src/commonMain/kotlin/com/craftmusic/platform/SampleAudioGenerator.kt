package com.craftmusic.platform

import com.craftmusic.core.model.MediaTrack
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates clean, valid PCM WAV audio files for offline bundled/demo playback
 * so downloaded offline tracks can play reliably out of the box even without
 * external internet connectivity.
 */
object SampleAudioGenerator {

    fun writeWarmAmbientWav(targetFile: File, track: MediaTrack, durationSec: Int = 18): File {
        targetFile.parentFile?.mkdirs()
        if (targetFile.exists() && targetFile.length() > 1024L) {
            return targetFile
        }
        val bytes = generateChordWavBytes(
            seed = track.id.hashCode(),
            durationSec = durationSec.coerceIn(6, 30),
        )
        targetFile.writeBytes(bytes)
        return targetFile
    }

    fun generateChordWavBytes(seed: Int, durationSec: Int = 12): ByteArray {
        val sampleRate = 22050
        val totalSamples = sampleRate * durationSec
        val roots = doubleArrayOf(220.0, 246.94, 261.63, 293.66, 329.63)
        val root = roots[abs(seed) % roots.size]
        val fifth = root * 1.498
        val ninth = root * 2.245

        val pcmData = ByteArray(totalSamples * 2)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val envIn = (t / 0.6).coerceIn(0.0, 1.0)
            val envOut = ((durationSec - t) / 0.8).coerceIn(0.0, 1.0)
            val pulse = 0.68 + 0.32 * sin(2.0 * PI * 0.5 * t)
            val sampleVal = (
                0.42 * sin(2.0 * PI * root * t) +
                    0.30 * sin(2.0 * PI * fifth * t) +
                    0.18 * sin(2.0 * PI * ninth * t)
                ) * envIn * envOut * pulse * 0.45 * exp(-0.015 * (t % 3.0))

            val pcmShort = (sampleVal * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcmData[i * 2] = (pcmShort and 0xFF).toByte()
            pcmData[i * 2 + 1] = ((pcmShort ushr 8) and 0xFF).toByte()
        }

        val out = ByteArrayOutputStream(44 + pcmData.size)
        val byteRate = sampleRate * 2
        val dataLen = pcmData.size
        val totalLen = 36 + dataLen

        fun writeAscii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
            out.write((v ushr 16) and 0xFF)
            out.write((v ushr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
        }

        writeAscii("RIFF")
        writeIntLE(totalLen)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16) // PCM chunk size
        writeShortLE(1) // PCM format
        writeShortLE(1) // Mono
        writeIntLE(sampleRate)
        writeIntLE(byteRate)
        writeShortLE(2) // Block align
        writeShortLE(16) // Bits per sample
        writeAscii("data")
        writeIntLE(dataLen)
        out.write(pcmData)
        return out.toByteArray()
    }
}
