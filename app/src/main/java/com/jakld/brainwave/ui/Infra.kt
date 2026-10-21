package com.jakld.brainwave.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.jakld.brainwave.AppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

val LocalGraph = staticCompositionLocalOf<AppGraph> { error("No AppGraph") }
val LocalSnackbar = staticCompositionLocalOf<Snackbar> { error("No Snackbar") }
val LocalHaptics = staticCompositionLocalOf<Haptics> { Haptics(null) { false } }

/**
 * One snackbar host for the whole app. Messages launch on the app scope, so an "Undo" still
 * works after the screen that showed it was left (e.g. delete in the editor, then back to the list).
 *
 * M3's own durations are 4 s and 10 s; an undo hint lingering for 10 s felt sluggish, so the
 * snackbar is shown indefinitely and dismissed after [UNDO_MILLIS] / [INFO_MILLIS]. [timeout]
 * lets the accessibility settings stretch that (Android's "time to take action").
 */
class Snackbar(
    val host: SnackbarHostState,
    private val scope: CoroutineScope,
    private val timeout: (millis: Long, hasAction: Boolean) -> Long = { ms, _ -> ms },
) {
    private var current: Job? = null

    fun show(message: String, actionLabel: String? = null, onAction: (suspend () -> Unit)? = null) {
        current?.cancel()
        current = scope.launch {
            host.currentSnackbarData?.dismiss()
            val hasAction = actionLabel != null
            val result = withTimeoutOrNull(timeout(if (hasAction) UNDO_MILLIS else INFO_MILLIS, hasAction)) {
                host.showSnackbar(
                    message = message,
                    actionLabel = actionLabel,
                    withDismissAction = !hasAction,
                    duration = SnackbarDuration.Indefinite,
                )
            }
            // Timed out: cancelling showSnackbar already removed it from the host.
            if (result == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    companion object {
        const val UNDO_MILLIS = 4_000L
        const val INFO_MILLIS = 2_500L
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
