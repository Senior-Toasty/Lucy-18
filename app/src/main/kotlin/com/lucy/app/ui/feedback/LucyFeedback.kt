package com.lucy.app.ui.feedback

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

interface LucyFeedbackController {
    val soundEnabled: Boolean
    val hapticsEnabled: Boolean

    fun playTap()
    fun playSuccess()
    fun playCelebration()
    fun playWarning()
}

object NoOpLucyFeedbackController : LucyFeedbackController {
    override val soundEnabled: Boolean = false
    override val hapticsEnabled: Boolean = false
    override fun playTap() = Unit
    override fun playSuccess() = Unit
    override fun playCelebration() = Unit
    override fun playWarning() = Unit
}

val LocalLucyFeedback = staticCompositionLocalOf<LucyFeedbackController> {
    NoOpLucyFeedbackController
}

internal class AndroidLucyFeedbackController(
    override val soundEnabled: Boolean,
    override val hapticsEnabled: Boolean,
    private val hapticFeedback: HapticFeedback?,
    private val tonePlayer: ((Int, Int) -> Unit)? = null,
) : LucyFeedbackController {

    override fun playTap() {
        if (hapticsEnabled) {
            hapticFeedback?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        if (soundEnabled) {
            tonePlayer?.invoke(ToneGenerator.TONE_PROP_BEEP, 45)
        }
    }

    override fun playSuccess() {
        if (hapticsEnabled) {
            hapticFeedback?.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        if (soundEnabled) {
            tonePlayer?.invoke(ToneGenerator.TONE_PROP_ACK, 90)
        }
    }

    override fun playCelebration() {
        if (hapticsEnabled) {
            hapticFeedback?.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        if (soundEnabled) {
            tonePlayer?.invoke(ToneGenerator.TONE_PROP_BEEP2, 140)
        }
    }

    override fun playWarning() {
        if (hapticsEnabled) {
            hapticFeedback?.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        if (soundEnabled) {
            tonePlayer?.invoke(ToneGenerator.TONE_PROP_NACK, 110)
        }
    }
}

@Composable
fun rememberLucyFeedbackController(
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
): LucyFeedbackController {
    val haptic = LocalHapticFeedback.current
    val toneGenerator = remember(soundEnabled) {
        if (!soundEnabled) {
            null
        } else {
            try {
                ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35)
            } catch (_: Throwable) {
                null
            }
        }
    }

    DisposableEffect(toneGenerator) {
        onDispose {
            try {
                toneGenerator?.release()
            } catch (_: Throwable) {
                // Ignore audio teardown failures on headless/test environments.
            }
        }
    }

    return remember(soundEnabled, hapticsEnabled, haptic, toneGenerator) {
        AndroidLucyFeedbackController(
            soundEnabled = soundEnabled,
            hapticsEnabled = hapticsEnabled,
            hapticFeedback = haptic,
            tonePlayer = { toneType, durationMs ->
                try {
                    toneGenerator?.startTone(toneType, durationMs)
                } catch (_: Throwable) {
                    // Ignore audio playback errors when device audio service is unavailable.
                }
            },
        )
    }
}
