package com.example.blinkmorse

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Synthesizes click-free PCM audio cues for the calibration panel:
 * - Short dot confirmation (on eye-open, 190-349 ms): crisp high 880 Hz tick (60 ms)
 * - Long dash lock (mid-hold at >=350 ms): warm deep 392 Hz tone (210 ms)
 * - Hands-free undo (mid-hold >2000 ms): descending A4 -> E4 two-note chime
 * - Out-of-phase rejection warning: brief muted 260 Hz cue (120 ms)
 */
class CalibrationAudioFeedback(context: Context) {
    companion object {
        private const val TAG = "CalibrationAudioFeedback"
        private const val SAMPLE_RATE = 44100
        private const val FADE_DURATION_MS = 7

        private const val SHORT_FREQ_HZ = 880.0
        private const val SHORT_DURATION_MS = 60
        private const val SHORT_AMPLITUDE = 0.78

        private const val LONG_FREQ_HZ = 392.0
        private const val LONG_DURATION_MS = 210
        private const val LONG_AMPLITUDE = 0.85

        private const val UNDO_NOTE1_FREQ_HZ = 440.0
        private const val UNDO_NOTE1_DURATION_MS = 85
        private const val UNDO_GAP_DURATION_MS = 18
        private const val UNDO_NOTE2_FREQ_HZ = 329.63
        private const val UNDO_NOTE2_DURATION_MS = 120
        private const val UNDO_AMPLITUDE = 0.70

        private const val REJECT_FREQ_HZ = 260.0
        private const val REJECT_DURATION_MS = 120
        private const val REJECT_AMPLITUDE = 0.60
    }

    @Volatile
    private var isReleased: Boolean = false

    @Volatile
    private var activeStreamId: Int = 0

    private val loadedSoundIds = ConcurrentHashMap.newKeySet<Int>()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private var shortSoundId: Int = 0
    private var longSoundId: Int = 0
    private var undoSoundId: Int = 0
    private var rejectSoundId: Int = 0

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedSoundIds.add(sampleId)
            } else {
                Log.e(TAG, "SoundPool failed to load sampleId=$sampleId status=$status")
            }
        }

        val cacheDir = context.cacheDir
        shortSoundId = loadPcmIntoSoundPool(
            file = File(cacheDir, "calib_v1_short.wav"),
            pcm = generateHarmonicTonePcm(SHORT_FREQ_HZ, SHORT_DURATION_MS, SHORT_AMPLITUDE)
        )
        longSoundId = loadPcmIntoSoundPool(
            file = File(cacheDir, "calib_v1_long.wav"),
            pcm = generateHarmonicTonePcm(LONG_FREQ_HZ, LONG_DURATION_MS, LONG_AMPLITUDE)
        )
        undoSoundId = loadPcmIntoSoundPool(
            file = File(cacheDir, "calib_v1_undo.wav"),
            pcm = generateTwoNoteChimePcm(
                firstFreqHz = UNDO_NOTE1_FREQ_HZ,
                firstDurationMs = UNDO_NOTE1_DURATION_MS,
                gapDurationMs = UNDO_GAP_DURATION_MS,
                secondFreqHz = UNDO_NOTE2_FREQ_HZ,
                secondDurationMs = UNDO_NOTE2_DURATION_MS,
                amplitude = UNDO_AMPLITUDE
            )
        )
        rejectSoundId = loadPcmIntoSoundPool(
            file = File(cacheDir, "calib_v1_reject.wav"),
            pcm = generateHarmonicTonePcm(REJECT_FREQ_HZ, REJECT_DURATION_MS, REJECT_AMPLITUDE)
        )
    }

    fun playShortConfirm() = playSound(shortSoundId)

    fun playLongLock() = playSound(longSoundId)

    fun playUndoChime() = playSound(undoSoundId)

    fun playRejectWarning() = playSound(rejectSoundId)

    fun release() {
        isReleased = true
        loadedSoundIds.clear()
        try {
            soundPool.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing SoundPool: ${e.message}")
        }
    }

    private fun playSound(soundId: Int) {
        if (isReleased || soundId == 0 || !loadedSoundIds.contains(soundId)) return
        try {
            if (activeStreamId != 0) {
                soundPool.stop(activeStreamId)
            }
            activeStreamId = soundPool.play(soundId, 1.0f, 1.0f, 1, 0, 1.0f)
        } catch (e: Exception) {
            Log.w(TAG, "SoundPool playback error: ${e.message}")
        }
    }

    private fun loadPcmIntoSoundPool(file: File, pcm: ShortArray): Int {
        return try {
            writeWavFile(file, pcm)
            soundPool.load(file.absolutePath, 1)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare WAV cue ${file.name}: ${e.message}")
            0
        }
    }

    private fun writeWavFile(file: File, pcm: ShortArray) {
        val dataSize = pcm.size * Short.SIZE_BYTES
        val byteRate = SAMPLE_RATE * Short.SIZE_BYTES
        val buffer = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)

        buffer.put('R'.code.toByte())
        buffer.put('I'.code.toByte())
        buffer.put('F'.code.toByte())
        buffer.put('F'.code.toByte())
        buffer.putInt(36 + dataSize)
        buffer.put('W'.code.toByte())
        buffer.put('A'.code.toByte())
        buffer.put('V'.code.toByte())
        buffer.put('E'.code.toByte())

        buffer.put('f'.code.toByte())
        buffer.put('m'.code.toByte())
        buffer.put('t'.code.toByte())
        buffer.put(' '.code.toByte())
        buffer.putInt(16)
        buffer.putShort(1)
        buffer.putShort(1)
        buffer.putInt(SAMPLE_RATE)
        buffer.putInt(byteRate)
        buffer.putShort(Short.SIZE_BYTES.toShort())
        buffer.putShort(16)

        buffer.put('d'.code.toByte())
        buffer.put('a'.code.toByte())
        buffer.put('t'.code.toByte())
        buffer.put('a'.code.toByte())
        buffer.putInt(dataSize)
        for (sample in pcm) {
            buffer.putShort(sample)
        }

        file.writeBytes(buffer.array())
    }

    private fun generateHarmonicTonePcm(
        frequencyHz: Double,
        durationMs: Int,
        amplitude: Double
    ): ShortArray {
        val numSamples = ((durationMs / 1000.0) * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val fadeSamples = ((FADE_DURATION_MS / 1000.0) * SAMPLE_RATE)
            .toInt()
            .coerceAtMost(numSamples / 2)
        val pcm = ShortArray(numSamples)

        for (i in 0 until numSamples) {
            val envelope = when {
                fadeSamples > 0 && i < fadeSamples -> {
                    0.5 * (1.0 - cos(PI * i / fadeSamples))
                }
                fadeSamples > 0 && i >= numSamples - fadeSamples -> {
                    val remaining = numSamples - 1 - i
                    0.5 * (1.0 - cos(PI * remaining / fadeSamples))
                }
                else -> 1.0
            }

            val phase = 2.0 * PI * frequencyHz * i / SAMPLE_RATE
            val wave = (0.82 * sin(phase)) + (0.18 * sin(2.0 * phase))
            val sample = wave * amplitude * envelope * Short.MAX_VALUE
            pcm[i] = sample.toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }

        return pcm
    }

    private fun generateTwoNoteChimePcm(
        firstFreqHz: Double,
        firstDurationMs: Int,
        gapDurationMs: Int,
        secondFreqHz: Double,
        secondDurationMs: Int,
        amplitude: Double
    ): ShortArray {
        val firstNote = generateHarmonicTonePcm(firstFreqHz, firstDurationMs, amplitude)
        val gapSamples = ((gapDurationMs / 1000.0) * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val secondNote = generateHarmonicTonePcm(secondFreqHz, secondDurationMs, amplitude)

        val combined = ShortArray(firstNote.size + gapSamples + secondNote.size)
        firstNote.copyInto(combined, destinationOffset = 0)
        secondNote.copyInto(combined, destinationOffset = firstNote.size + gapSamples)
        return combined
    }
}
