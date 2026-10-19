package com.jakld.brainwave.ui.screens.ideas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.jakld.brainwave.R
import com.jakld.brainwave.ui.components.BwBottomSheet
import com.jakld.brainwave.ui.components.BwTextField
import com.jakld.brainwave.ui.components.SheetHeader
import com.jakld.brainwave.ui.theme.Spacing

/** Create or edit an idea's title and description. Asks before throwing away changes. */
@Composable
fun IdeaSheet(initialTitle: String, initialDescription: String, isNew: Boolean, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var description by rememberSaveable { mutableStateOf(initialDescription) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (isNew) focus.requestFocus() }

    BwBottomSheet(onDismiss = onDismiss, dirty = title != initialTitle || description != initialDescription) { requestDismiss ->
        SheetHeader(
            title = stringResource(if (isNew) R.string.idea_new else R.string.idea_edit),
            onCancel = requestDismiss,
            onSave = { onSave(title, description) },
            saveEnabled = title.isNotBlank(),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            BwTextField(title, { title = it }, Modifier.focusRequester(focus), label = stringResource(R.string.field_title), singleLine = true)
            BwTextField(description, { description = it }, label = stringResource(R.string.field_description), minLines = 3)
        }
    }
}
