package com.jakld.brainwave.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.jakld.brainwave.AppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

val LocalGraph = staticCompositionLocalOf<AppGraph> { error("No AppGraph") }
val LocalSnackbar = staticCompositionLocalOf<Snackbar> { error("No Snackbar") }
val LocalHaptics = staticCompositionLocalOf<Haptics> { Haptics(null) { false } }

/**
 * One snackbar host for the whole app. Messages launch on the app scope, so an "Undo" still
 * works after the screen that showed it was left (e.g. delete in the editor, then back to the list).
 */
class Snackbar(val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(message: String, actionLabel: String? = null, onAction: (suspend () -> Unit)? = null) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val result = host.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                withDismissAction = actionLabel == null,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }
}

/** Haptic feedback that respects the settings switch. */
class Haptics(private val feedback: HapticFeedback?, private val enabled: () -> Boolean) {
    private fun perform(type: HapticFeedbackType) {
        if (enabled()) feedback?.performHapticFeedback(type)
    }

    fun tick() = perform(HapticFeedbackType.SegmentTick)
    fun confirm() = perform(HapticFeedbackType.Confirm)
    fun reject() = perform(HapticFeedbackType.Reject)
    fun longPress() = perform(HapticFeedbackType.LongPress)
}
