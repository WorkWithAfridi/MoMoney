package com.workwithafridi.momoney.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** Whether the user enabled haptic feedback (Settings). Provided at the app root. */
val LocalHapticsEnabled = compositionLocalOf { true }

class AppHaptics(private val feedback: HapticFeedback, private val enabled: Boolean) {
    fun tick() { if (enabled) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    fun confirm() { if (enabled) feedback.performHapticFeedback(HapticFeedbackType.Confirm) }
    fun reject() { if (enabled) feedback.performHapticFeedback(HapticFeedbackType.Reject) }
}

@Composable
fun rememberAppHaptics(): AppHaptics {
    val feedback = LocalHapticFeedback.current
    val enabled = LocalHapticsEnabled.current
    return remember(feedback, enabled) { AppHaptics(feedback, enabled) }
}
