package com.jakld.brainwave.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jakld.brainwave.R
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Radius
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale

/** Confirmation dialog; the confirm button is red and extra bold when [destructive]. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
    dismissLabel: String = stringResource(R.string.action_cancel),
) {
    val c = LocalPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { T(title, size = TypeScale.subtitle, weight = W700) },
        text = message?.let { { T(it, size = TypeScale.label, color = c.textMuted, lineHeight = 20.sp) } },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) {
                T(confirmLabel, size = TypeScale.label, weight = if (destructive) W800 else W700, color = if (destructive) c.destructive else c.text)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { T(dismissLabel, size = TypeScale.label, weight = W600, color = c.textMuted) }
        },
    )
}

/**
 * M3 bottom sheet in the easy-total look: 22dp top corners, background colour, 40×4 grabber.
 * While [dirty], swiping it away, tapping outside, Back and the content's `requestDismiss`
 * ask before discarding the changes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BwBottomSheet(
    onDismiss: () -> Unit,
    dirty: Boolean = false,
    content: @Composable ColumnScope.(requestDismiss: () -> Unit) -> Unit,
) {
    val c = LocalPalette.current
    var confirm by remember { mutableStateOf(false) }
    val dirtyNow by rememberUpdatedState(dirty)
    val state = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { v ->
            if (v == SheetValue.Hidden && dirtyNow) {
                confirm = true
                false
            } else {
                true
            }
        },
    )
    val scope = rememberCoroutineScope()
    val requestDismiss = { if (dirtyNow) confirm = true else onDismiss() }
    ModalBottomSheet(
        onDismissRequest = requestDismiss,
        sheetState = state,
        // A tall sheet stops below the status bar instead of running under it.
        modifier = Modifier.statusBarsPadding(),
        shape = RoundedCornerShape(topStart = Radius.xl, topEnd = Radius.xl),
        containerColor = c.bg,
        scrimColor = c.overlay,
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 40.dp, height = 4.dp).background(c.border, RoundedCornerShape(2.dp)))
        },
    ) {
        Column(Modifier.widthCap().padding(horizontal = Spacing.lg).navigationBarsPadding().padding(bottom = Spacing.lg)) {
            content(requestDismiss)
        }
    }
    if (confirm) {
        ConfirmDialog(
            title = stringResource(R.string.discard_title),
            message = stringResource(R.string.discard_message),
            confirmLabel = stringResource(R.string.action_discard),
            dismissLabel = stringResource(R.string.action_keep_editing),
            onConfirm = onDismiss,
            onDismiss = {
                confirm = false
                // Back may already have started hiding the sheet: bring it back.
                scope.launch { state.show() }
            },
        )
    }
}

/** Title + Cancel/Save row at the top of an editor sheet. */
@Composable
fun SheetHeader(title: String, onCancel: () -> Unit, onSave: () -> Unit, saveEnabled: Boolean, saveLabel: String = stringResource(R.string.action_save)) {
    Row(Modifier.fillMaxWidth().padding(bottom = Spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        T(title, modifier = Modifier.weight(1f), size = TypeScale.subtitle, weight = W800, maxLines = 1)
        AppButton(stringResource(R.string.action_cancel), onCancel, variant = ButtonVariant.Ghost)
        AppButton(saveLabel, onSave, enabled = saveEnabled)
    }
}

@Composable
fun VSpace(h: androidx.compose.ui.unit.Dp) = Spacer(Modifier.height(h))

@Composable
fun HSpace(w: androidx.compose.ui.unit.Dp) = Spacer(Modifier.width(w))
