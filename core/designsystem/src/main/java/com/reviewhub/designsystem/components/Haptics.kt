package com.reviewhub.designsystem.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Small, deliberate haptic cues. Every call goes through the host view and is best effort:
 * a device without haptics — or an API level that does not know a constant — simply does
 * nothing, and nothing in the UI depends on the cue having fired.
 */
enum class HapticCue {
    SUCCESS,
    LIGHT,
    WARNING,
}

@Composable
fun rememberHaptics(): (HapticCue) -> Unit {
    val view = LocalView.current
    return remember(view) {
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
            view.performHapticFeedback(constant)
        }
    }
}
