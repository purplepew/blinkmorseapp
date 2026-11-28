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

        // Distinct classic Morse sine wave frequencies & durations
        private const val DOT_FREQ_HZ = 880.0
        private const val DOT_AUDIO_DURATION_MS = 70
        private const val DASH_FREQ_HZ = 520.0
        private const val DASH_AUDIO_DURATION_MS = 180
        private const val FADE_DURATION_MS = 6
        private const val TONE_AMPLITUDE = 0.45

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

    init {
        dotTrack = buildStaticAudioTrack(
            generateSineWavePcm(
                frequencyHz = DOT_FREQ_HZ,
                durationMs = DOT_AUDIO_DURATION_MS
            )
        )
        dashTrack = buildStaticAudioTrack(
            generateSineWavePcm(
                frequencyHz = DASH_FREQ_HZ,
                durationMs = DASH_AUDIO_DURATION_MS
            )
        )
    }

    fun playDotFeedback() {
        val mode = feedbackMode
        if (mode.isAudioEnabled) {
            playStaticTrack(dotTrack, dashTrack)
        }
        if (mode.isHapticEnabled) {
            triggerHaptic(DOT_HAPTIC_DURATION_MS, DOT_HAPTIC_AMPLITUDE)
        }
    }

    fun playDashFeedback() {
        val mode = feedbackMode
        if (mode.isAudioEnabled) {
            playStaticTrack(dashTrack, dotTrack)
        }
        if (mode.isHapticEnabled) {
            triggerHaptic(DASH_HAPTIC_DURATION_MS, DASH_HAPTIC_AMPLITUDE)
        }
    }

    fun release() {
        isReleased = true
        audioExecutor.execute {
            releaseTrack(dotTrack)
            releaseTrack(dashTrack)
            dotTrack = null
            dashTrack = null
        }
        audioExecutor.shutdown()
    }

    private fun generateSineWavePcm(
        frequencyHz: Double,
        durationMs: Int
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
                TONE_AMPLITUDE *
                envelope *
                Short.MAX_VALUE
            pcm[i] = sample.toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }

        return pcm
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

    private fun playStaticTrack(track: AudioTrack?, otherTrack: AudioTrack?) {
        if (isReleased || track == null || track.state != AudioTrack.STATE_INITIALIZED) return

        audioExecutor.execute {
            if (isReleased) return@execute
            try {
                if (otherTrack != null &&
                    otherTrack.state == AudioTrack.STATE_INITIALIZED &&
                    otherTrack.playState == AudioTrack.PLAYSTATE_PLAYING
                ) {
                    otherTrack.stop()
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
