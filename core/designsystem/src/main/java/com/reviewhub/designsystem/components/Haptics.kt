package com.reviewhub.designsystem.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.HapticFeedbackType

/**
 * Small, deliberate haptic cues. Each call is guarded so a device without haptics — or an
 * API level that does not know the constant — simply does nothing.
 */
enum class HapticCue {
    SUCCESS,
    LIGHT,
    WARNING,
}

@Composable
fun rememberHaptics(): (HapticCue) -> Unit {
    val hapticFeedback = LocalHapticFeedback.current
    val view = LocalView.current
    return remember(view, hapticFeedback) {
        { cue ->
            val constant = when (cue) {
                HapticCue.SUCCESS ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        // API 26-29 has no confirmation constant; a light tick is close enough.
                        HapticFeedbackConstants.CLOCK_TICK
                    }
                HapticCue.LIGHT -> HapticFeedbackConstants.KEYBOARD_TAP
                HapticCue.WARNING -> HapticFeedbackConstants.LONG_PRESS
            }
            val performed = view.performHapticFeedback(constant)
            if (!performed) {
                hapticFeedback.performHapticFeedback(
                    when (cue) {
                        HapticCue.SUCCESS -> HapticFeedbackType.LongPress
                        HapticCue.LIGHT -> HapticFeedbackType.TextHandleMove
                        HapticCue.WARNING -> HapticFeedbackType.LongPress
                    },
                )
            }
        }
    }
}
