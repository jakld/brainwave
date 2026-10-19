package com.jakld.brainwave.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jakld.brainwave.R
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.TypeScale

/** Top bar in the easy-total style: bar colour, 18sp bold title on the left, hairline below once scrolled. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BwTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = LocalPalette.current
    val scrolled = (scrollBehavior?.state?.overlappedFraction ?: 0f) > 0.01f
    TopAppBar(
        title = { T(title, size = TypeScale.subtitle, weight = W700, maxLines = 1) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    AppIcon(R.drawable.ic_arrow_back, size = 24.dp, contentDescription = stringResource(R.string.action_back))
                }
            }
        },
        actions = actions,
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = c.bg,
            scrolledContainerColor = c.bar,
            titleContentColor = c.text,
            navigationIconContentColor = c.text,
            actionIconContentColor = c.text,
        ),
        modifier = if (scrolled) Modifier.bottomHairline(c.border) else Modifier,
    )
}

@Composable
fun BarIcon(@DrawableRes icon: Int, description: String, onClick: () -> Unit, enabled: Boolean = true) {
    val c = LocalPalette.current
    IconButton(onClick = onClick, enabled = enabled) {
        AppIcon(icon, color = if (enabled) c.text else c.textFaint, size = 24.dp, contentDescription = description)
    }
}

data class MenuItem(val label: String, @DrawableRes val icon: Int, val destructive: Boolean = false, val onClick: () -> Unit)

/** Overflow ("more") button with a dropdown. */
@Composable
fun OverflowMenu(items: List<MenuItem>) {
    var open by remember { mutableStateOf(false) }
    Box {
        BarIcon(R.drawable.ic_more_vert, stringResource(R.string.action_more), onClick = { open = true })
        BwDropdown(expanded = open, onDismiss = { open = false }, items = items)
    }
}

@Composable
fun BwDropdown(expanded: Boolean, onDismiss: () -> Unit, items: List<MenuItem>) {
    val c = LocalPalette.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = c.surface) {
        for (item in items) {
            val color = if (item.destructive) c.destructive else c.text
            DropdownMenuItem(
                text = { T(item.label, size = TypeScale.body, weight = W600, color = color) },
                leadingIcon = { AppIcon(item.icon, color = if (item.destructive) c.destructive else c.textMuted, size = 20.dp) },
                onClick = {
                    onDismiss()
                    item.onClick()
                },
            )
        }
    }
}
