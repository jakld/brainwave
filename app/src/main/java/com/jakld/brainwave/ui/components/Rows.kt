package com.jakld.brainwave.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jakld.brainwave.R
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Radius
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale

data class SwipeAction(@DrawableRes val icon: Int, val label: String, val destructive: Boolean = false, val onSwipe: () -> Unit)

/**
 * Swipe a row away: [end] when swiping right-to-left (delete), [start] left-to-right (complete).
 * The action runs once, when the swipe passes the threshold, and the row springs back; the list
 * update (and the undo snackbar) does the rest. Firing from onDismiss instead ran a row's new
 * action a second time after it recomposed (done → reopened).
 */
@Composable
fun SwipeRow(
    modifier: Modifier = Modifier,
    start: SwipeAction? = null,
    end: SwipeAction? = null,
    shape: RoundedCornerShape = RoundedCornerShape(Radius.lg),
    content: @Composable () -> Unit,
) {
    val c = LocalPalette.current
    val startNow by rememberUpdatedState(start)
    val endNow by rememberUpdatedState(end)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> startNow?.onSwipe?.invoke()
                SwipeToDismissBoxValue.EndToStart -> endNow?.onSwipe?.invoke()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            value == SwipeToDismissBoxValue.Settled
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = start != null,
        enableDismissFromEndToStart = end != null,
        backgroundContent = {
            val action = when (state.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> start
                SwipeToDismissBoxValue.EndToStart -> end
                SwipeToDismissBoxValue.Settled -> null
            }
            val bg by animateColorAsState(
                when {
                    action == null -> Color.Transparent
                    action.destructive -> c.destructiveMuted
                    else -> c.strong
                },
                label = "swipe",
            )
            val fg = if (action?.destructive == true) c.destructive else c.onStrong
            Box(
                Modifier.fillMaxSize().clip(shape).background(bg).padding(horizontal = Spacing.xl),
                contentAlignment = if (state.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                if (action != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AppIcon(action.icon, color = fg, size = 22.dp)
                        T(action.label, size = TypeScale.label, weight = W700, color = fg)
                    }
                }
            }
        },
    ) { content() }
}

/** 30dp tick circle; filled with the strong grey when checked. */
@Composable
fun CheckCircle(checked: Boolean, onToggle: () -> Unit, contentDescription: String, size: Dp = 30.dp) {
    val c = LocalPalette.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { this.contentDescription = contentDescription }
            .padding((48.dp - size) / 2),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(if (checked) c.strong else Color.Transparent)
                .border(2.dp, if (checked) c.strong else c.textFaint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) AppIcon(R.drawable.ic_check, color = c.onStrong, size = size * 0.6f)
        }
    }
}

/** A row in a settings [Group]: icon, label with optional hint, trailing control. */
@Composable
fun SettingsRow(
    label: String,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    hint: String? = null,
    destructive: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        AppIcon(icon, color = if (destructive) c.destructive else c.textMuted, size = 20.dp)
        Column(Modifier.weight(1f)) {
            T(label, size = TypeScale.body, weight = W600, color = if (destructive) c.destructive else c.text)
            if (hint != null) T(hint, size = TypeScale.caption, color = c.textMuted)
        }
        trailing?.invoke(this)
    }
}
