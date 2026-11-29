package com.example.blinkmorse

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class FeedbackMode(val prefValue: String, val label: String) {
    BOTH("BOTH", "BOTH"),
    AUDIO("AUDIO", "AUDIO"),
    HAPTIC("HAPTIC", "HAPTIC"),
    OFF("OFF", "OFF");

    val isAudioEnabled: Boolean
        get() = this == BOTH || this == AUDIO

    val isHapticEnabled: Boolean
        get() = this == BOTH || this == HAPTIC

    companion object {
        fun fromPrefValue(value: String?): FeedbackMode {
            return entries.firstOrNull { it.prefValue == value } ?: BOTH
        }
    }
}

class BlinkFeedbackManager(context: Context) {
    companion object {
        private const val TAG = "BlinkFeedbackManager"
        private const val SAMPLE_RATE = 44100
        private const val FADE_DURATION_MS = 6

        // Distinct classic Morse sine wave frequencies & durations
        private const val DOT_FREQ_HZ = 880.0
        private const val DOT_AUDIO_DURATION_MS = 70
        private const val DOT_AMPLITUDE = 0.78
        private const val DASH_FREQ_HZ = 520.0
        private const val DASH_AUDIO_DURATION_MS = 180
        private const val DASH_AMPLITUDE = 0.85

        // Distinct haptic pulse durations & amplitudes
        private const val DOT_HAPTIC_DURATION_MS = 35L
        private const val DOT_HAPTIC_AMPLITUDE = 140
        private const val DASH_HAPTIC_DURATION_MS = 120L
        private const val DASH_HAPTIC_AMPLITUDE = 230
    }

    @Volatile
    var feedbackMode: FeedbackMode = FeedbackMode.BOTH

    @Volatile
    private var isReleased: Boolean = false

    @Volatile
    private var activeStreamId: Int = 0

    private val loadedSoundIds = ConcurrentHashMap.newKeySet<Int>()

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vibratorManager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private var dotSoundId: Int = 0
    private var dashSoundId: Int = 0

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedSoundIds.add(sampleId)
            } else {
                Log.e(TAG, "SoundPool failed to load sampleId=$sampleId status=$status")
            }
        }

        val cacheDir = context.cacheDir
        dotSoundId = loadPcmIntoSoundPool(
            file = File(cacheDir, "blink_opt_a_dot.wav"),
            pcm = generateHarmonicTonePcm(
                frequencyHz = DOT_FREQ_HZ,
                durationMs = DOT_AUDIO_DURATION_MS,
                amplitude = DOT_AMPLITUDE
            )
        )
        dashSoundId = loadPcmIntoSoundPool(
            file = File(cacheDir, "blink_opt_a_dash.wav"),
            pcm = generateHarmonicTonePcm(
                frequencyHz = DASH_FREQ_HZ,
                durationMs = DASH_AUDIO_DURATION_MS,
                amplitude = DASH_AMPLITUDE
            )
        )
    }

    fun playDotFeedback() {
        val mode = feedbackMode
        if (mode.isAudioEnabled) {
            playSound(dotSoundId)
        }
        if (mode.isHapticEnabled) {
            triggerHaptic(DOT_HAPTIC_DURATION_MS, DOT_HAPTIC_AMPLITUDE)
        }
    }

    fun playDashFeedback() {
        val mode = feedbackMode
        if (mode.isAudioEnabled) {
            playSound(dashSoundId)
        }
        if (mode.isHapticEnabled) {
            triggerHaptic(DASH_HAPTIC_DURATION_MS, DASH_HAPTIC_AMPLITUDE)
        }
    }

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

        // RIFF header
        buffer.put('R'.code.toByte())
        buffer.put('I'.code.toByte())
        buffer.put('F'.code.toByte())
        buffer.put('F'.code.toByte())
        buffer.putInt(36 + dataSize)
        buffer.put('W'.code.toByte())
        buffer.put('A'.code.toByte())
        buffer.put('V'.code.toByte())
        buffer.put('E'.code.toByte())

        // fmt subchunk (16-bit PCM mono)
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

        // data subchunk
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

            // Warm fundamental + subtle 2nd harmonic for clarity on mobile speakers
            val phase = 2.0 * PI * frequencyHz * i / SAMPLE_RATE
            val wave = (0.82 * sin(phase)) + (0.18 * sin(2.0 * phase))
            val sample = wave * amplitude * envelope * Short.MAX_VALUE
            pcm[i] = sample.toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }

        return pcm
    }

    private fun triggerHaptic(durationMs: Long, amplitude: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            val resolvedAmplitude = if (v.hasAmplitudeControl()) {
                amplitude.coerceIn(1, 255)
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }
            v.vibrate(VibrationEffect.createOneShot(durationMs, resolvedAmplitude))
        } catch (e: Exception) {
            Log.w(TAG, "Haptic playback error: ${e.message}")
        }
    }
}
