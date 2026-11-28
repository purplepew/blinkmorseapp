package com.example.blinkmorse

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class BlinkStage {
    NONE,
    DOT_READY,
    DASH_READY,
    CANCELLED_REST
}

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
        private const val FADE_DURATION_MS = 8

        // Gentle musical progression tailored for LIS eyes-closed usability:
        // Stage 1 (80ms): C5 soft chime -> Dot ready
        private const val DOT_FREQ_HZ = 523.25
        private const val DOT_AUDIO_DURATION_MS = 55
        private const val DOT_AMPLITUDE = 0.38

        // Stage 2 (Adaptive Threshold): G5 ascending perfect fifth -> Dash locked
        private const val DASH_FREQ_HZ = 783.99
        private const val DASH_AUDIO_DURATION_MS = 135
        private const val DASH_AMPLITUDE = 0.45

        // Stage 3 (>2000ms): A4 -> E4 soft descending chime -> Blink safely cancelled / resting
        private const val CANCEL_NOTE1_FREQ_HZ = 440.0
        private const val CANCEL_NOTE1_DURATION_MS = 80
        private const val CANCEL_GAP_DURATION_MS = 15
        private const val CANCEL_NOTE2_FREQ_HZ = 329.63
        private const val CANCEL_NOTE2_DURATION_MS = 110
        private const val CANCEL_AMPLITUDE = 0.34

        // Distinct tactile patterns for each stage
        private const val DOT_HAPTIC_DURATION_MS = 30L
        private const val DOT_HAPTIC_AMPLITUDE = 120
        private const val DASH_HAPTIC_DURATION_MS = 110L
        private const val DASH_HAPTIC_AMPLITUDE = 220
        private val CANCEL_HAPTIC_TIMINGS = longArrayOf(0L, 35L, 65L, 35L)
        private val CANCEL_HAPTIC_AMPLITUDES = intArrayOf(0, 120, 0, 120)
    }

    @Volatile
    var feedbackMode: FeedbackMode = FeedbackMode.BOTH

    @Volatile
    private var isReleased: Boolean = false

    private val audioExecutor = Executors.newSingleThreadExecutor()

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vibratorManager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var dotTrack: AudioTrack? = null
    private var dashTrack: AudioTrack? = null
    private var cancelRestTrack: AudioTrack? = null

    init {
        dotTrack = buildStaticAudioTrack(
            generateSineWavePcm(
                frequencyHz = DOT_FREQ_HZ,
                durationMs = DOT_AUDIO_DURATION_MS,
                amplitude = DOT_AMPLITUDE
            )
        )
        dashTrack = buildStaticAudioTrack(
            generateSineWavePcm(
                frequencyHz = DASH_FREQ_HZ,
                durationMs = DASH_AUDIO_DURATION_MS,
                amplitude = DASH_AMPLITUDE
            )
        )
        cancelRestTrack = buildStaticAudioTrack(
            generateTwoNoteChimePcm(
                firstFreqHz = CANCEL_NOTE1_FREQ_HZ,
                firstDurationMs = CANCEL_NOTE1_DURATION_MS,
                gapDurationMs = CANCEL_GAP_DURATION_MS,
                secondFreqHz = CANCEL_NOTE2_FREQ_HZ,
                secondDurationMs = CANCEL_NOTE2_DURATION_MS,
                amplitude = CANCEL_AMPLITUDE
            )
        )
    }

    fun playDotFeedback() {
        val mode = feedbackMode
        if (mode.isAudioEnabled) {
            playStaticTrack(dotTrack, listOf(dashTrack, cancelRestTrack))
        }
        if (mode.isHapticEnabled) {
            triggerOneShotHaptic(DOT_HAPTIC_DURATION_MS, DOT_HAPTIC_AMPLITUDE)
        }
    }

    fun playDashFeedback() {
        val mode = feedbackMode
        if (mode.isAudioEnabled) {
            playStaticTrack(dashTrack, listOf(dotTrack, cancelRestTrack))
        }
        if (mode.isHapticEnabled) {
            triggerOneShotHaptic(DASH_HAPTIC_DURATION_MS, DASH_HAPTIC_AMPLITUDE)
        }
    }

    fun playCancelRestFeedback() {
        val mode = feedbackMode
        if (mode.isAudioEnabled) {
            playStaticTrack(cancelRestTrack, listOf(dotTrack, dashTrack))
        }
        if (mode.isHapticEnabled) {
            triggerCancelWaveformHaptic()
        }
    }

    fun release() {
        isReleased = true
        audioExecutor.execute {
            releaseTrack(dotTrack)
            releaseTrack(dashTrack)
            releaseTrack(cancelRestTrack)
            dotTrack = null
            dashTrack = null
            cancelRestTrack = null
        }
        audioExecutor.shutdown()
    }

    private fun generateSineWavePcm(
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

            val sample = sin(2.0 * PI * frequencyHz * i / SAMPLE_RATE) *
                amplitude *
                envelope *
                Short.MAX_VALUE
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
        val firstNote = generateSineWavePcm(firstFreqHz, firstDurationMs, amplitude)
        val gapSamples = ((gapDurationMs / 1000.0) * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val secondNote = generateSineWavePcm(secondFreqHz, secondDurationMs, amplitude)

        val combined = ShortArray(firstNote.size + gapSamples + secondNote.size)
        firstNote.copyInto(combined, destinationOffset = 0)
        secondNote.copyInto(combined, destinationOffset = firstNote.size + gapSamples)
        return combined
    }

    private fun buildStaticAudioTrack(pcmData: ShortArray): AudioTrack? {
        return try {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val bufferSizeBytes = pcmData.size * Short.SIZE_BYTES
            val track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.write(pcmData, 0, pcmData.size)
                track
            } else {
                track.release()
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to build AudioTrack: ${e.message}")
            null
        }
    }

    private fun playStaticTrack(track: AudioTrack?, otherTracks: List<AudioTrack?>) {
        if (isReleased || track == null || track.state != AudioTrack.STATE_INITIALIZED) return

        audioExecutor.execute {
            if (isReleased) return@execute
            try {
                for (other in otherTracks) {
                    if (other != null &&
                        other.state == AudioTrack.STATE_INITIALIZED &&
                        other.playState == AudioTrack.PLAYSTATE_PLAYING
                    ) {
                        other.stop()
                    }
                }
                if (track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                    track.stop()
                }
                track.reloadStaticData()
                track.play()
            } catch (e: Exception) {
                Log.w(TAG, "AudioTrack playback error: ${e.message}")
            }
        }
    }

    private fun triggerOneShotHaptic(durationMs: Long, amplitude: Int) {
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

    private fun triggerCancelWaveformHaptic() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            val effect = if (v.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(CANCEL_HAPTIC_TIMINGS, CANCEL_HAPTIC_AMPLITUDES, -1)
            } else {
                VibrationEffect.createWaveform(CANCEL_HAPTIC_TIMINGS, -1)
            }
            v.vibrate(effect)
        } catch (e: Exception) {
            Log.w(TAG, "Haptic waveform playback error: ${e.message}")
        }
    }

    private fun releaseTrack(track: AudioTrack?) {
        if (track == null) return
        try {
            if (track.state == AudioTrack.STATE_INITIALIZED &&
                track.playState == AudioTrack.PLAYSTATE_PLAYING
            ) {
                track.stop()
            }
            track.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing AudioTrack: ${e.message}")
        }
    }
}
