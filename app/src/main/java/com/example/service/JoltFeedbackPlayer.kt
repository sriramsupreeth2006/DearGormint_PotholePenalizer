package com.example.service

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.domain.FeedbackCue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays distinct offline haptic vibration patterns and short alert tones when
 * Major or Severe potholes are recorded during a ride.
 */
class JoltFeedbackPlayer(
    context: Context,
) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private val toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
    }.getOrNull()

    @Volatile
    var hapticEnabled: Boolean = true

    @Volatile
    var audioEnabled: Boolean = true

    fun trigger(cue: FeedbackCue, scope: CoroutineScope) {
        if (cue == FeedbackCue.NONE) return
        if (hapticEnabled) {
            playHaptic(cue)
        }
        if (audioEnabled) {
            playAudio(cue, scope)
        }
    }

    private fun playHaptic(cue: FeedbackCue) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return

        val (timings, amplitudes) = when (cue) {
            // Double crisp tap for Major jolt
            FeedbackCue.MAJOR_IMPACT -> longArrayOf(0, 75, 55, 75) to intArrayOf(0, 190, 0, 220)
            // Urgent triple pulse for Severe impact
            FeedbackCue.SEVERE_IMPACT -> longArrayOf(0, 110, 50, 110, 50, 160) to intArrayOf(0, 255, 0, 255, 0, 255)
            FeedbackCue.NONE -> return
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (vib.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(timings, amplitudes, -1)
                } else {
                    VibrationEffect.createWaveform(timings, -1)
                }
                vib.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(timings, -1)
            }
        }
    }

    private fun playAudio(cue: FeedbackCue, scope: CoroutineScope) {
        val tone = toneGenerator ?: return
        scope.launch(Dispatchers.Default) {
            runCatching {
                when (cue) {
                    FeedbackCue.MAJOR_IMPACT -> {
                        tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
                    }
                    FeedbackCue.SEVERE_IMPACT -> {
                        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 180)
                        delay(200L)
                        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 220)
                    }
                    FeedbackCue.NONE -> Unit
                }
            }
        }
    }

    fun release() {
        runCatching {
            vibrator?.cancel()
            toneGenerator?.release()
        }
    }
}
