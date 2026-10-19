package com.jakld.brainwave.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Radius
import com.jakld.brainwave.ui.theme.TypeScale

/** The one create action of a list: inverted (black on light, white on dark), collapses while scrolling down. */
@Composable
fun BwFab(label: String, @DrawableRes icon: Int, expanded: Boolean, onClick: () -> Unit) {
    val c = LocalPalette.current
    ExtendedFloatingActionButton(
        text = { T(label, size = TypeScale.label, weight = W700, color = c.onPrimary) },
        icon = { AppIcon(icon, color = c.onPrimary, size = 22.dp) },
        expanded = expanded,
        onClick = onClick,
        shape = RoundedCornerShape(Radius.lg),
        containerColor = c.primary,
        contentColor = c.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
    )
}
