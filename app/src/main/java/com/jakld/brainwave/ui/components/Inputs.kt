package com.jakld.brainwave.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Radius
import com.jakld.brainwave.ui.theme.TypeScale

@Composable
fun bwFieldColors(): TextFieldColors {
    val c = LocalPalette.current
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = c.surface,
        unfocusedContainerColor = c.surface,
        focusedBorderColor = c.text,
        unfocusedBorderColor = c.border,
        cursorColor = c.text,
        focusedTextColor = c.text,
        unfocusedTextColor = c.text,
        focusedPlaceholderColor = c.textFaint,
        unfocusedPlaceholderColor = c.textFaint,
        focusedLabelColor = c.text,
        unfocusedLabelColor = c.textMuted,
    )
}

/** Outlined field with 12dp corners, hairline border and the text colour as cursor and focus. */
@Composable
fun BwTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    label: String? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    imeAction: ImeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = placeholder?.let { { T(it, color = LocalPalette.current.textFaint) } },
        label = label?.let { { T(it, size = TypeScale.label) } },
        singleLine = singleLine,
        minLines = minLines,
        isError = isError,
        shape = RoundedCornerShape(Radius.md),
        textStyle = TextStyle(fontSize = TypeScale.body, color = LocalPalette.current.text),
        colors = bwFieldColors(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onImeAction?.invoke() }),
    )
}

/** Borderless field colours for the full-screen editors. */
@Composable
fun plainFieldColors(): TextFieldColors {
    val c = LocalPalette.current
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedBorderColor = Color.Transparent,
        unfocusedBorderColor = Color.Transparent,
        cursorColor = c.text,
        focusedTextColor = c.text,
        unfocusedTextColor = c.text,
        focusedPlaceholderColor = c.textFaint,
        unfocusedPlaceholderColor = c.textFaint,
    )
}
