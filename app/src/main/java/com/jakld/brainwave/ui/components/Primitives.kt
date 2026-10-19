package com.jakld.brainwave.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.MaxContentWidth
import com.jakld.brainwave.ui.theme.Radius
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale

/** Text with an explicit style, so nothing leaks in from Material's defaults. */
@Composable
fun T(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = TypeScale.body,
    weight: FontWeight = FontWeight.Normal,
    color: Color = LocalPalette.current.text,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    uppercase: Boolean = false,
) {
    Text(
        text = if (uppercase) text.uppercase() else text,
        modifier = modifier,
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontWeight = weight,
            lineHeight = lineHeight,
            letterSpacing = letterSpacing,
            textAlign = align ?: TextAlign.Unspecified,
        ),
    )
}

val W600 = FontWeight.SemiBold
val W700 = FontWeight.Bold
val W800 = FontWeight.ExtraBold

/** The card shadow of easy-total (light theme only). */
fun Modifier.cardShadow(shape: Shape, dark: Boolean): Modifier =
    if (dark) this else shadow(2.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.16f))

/** Click + long click with "opacity while pressed" feedback (through graphicsLayer, so the shadow isn't clipped). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.pressable(
    enabled: Boolean = true,
    pressedAlpha: Float = 0.75f,
    role: Role? = null,
    onClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    return this
        .graphicsLayer { alpha = if (pressed && enabled) pressedAlpha else 1f }
        .combinedClickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

/** Full width, but centred and capped on wide screens. */
fun Modifier.widthCap(): Modifier = fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = MaxContentWidth).fillMaxWidth()

fun Modifier.topHairline(color: Color) = drawBehind { drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), 1f) }

fun Modifier.bottomHairline(color: Color) = drawBehind { drawLine(color, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f) }

@Composable
fun AppIcon(@DrawableRes res: Int, modifier: Modifier = Modifier, color: Color = LocalPalette.current.text, size: Dp = 22.dp, contentDescription: String? = null) {
    Icon(painterResource(res), contentDescription = contentDescription, tint = color, modifier = modifier.size(size))
}

enum class ButtonVariant { Primary, Tonal, Danger, Ghost }

/** easy-total's button: 12dp corners, ≥48dp tall, bold label, opacity feedback. */
@Composable
fun AppButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) {
    val c = LocalPalette.current
    val fill = when (variant) {
        ButtonVariant.Primary -> c.primary
        ButtonVariant.Tonal -> c.tonal
        ButtonVariant.Danger -> c.destructiveMuted
        ButtonVariant.Ghost -> Color.Transparent
    }
    val fg = when (variant) {
        ButtonVariant.Primary -> c.onPrimary
        ButtonVariant.Danger -> c.destructive
        else -> c.text
    }
    val bg = if (!enabled) (if (variant == ButtonVariant.Ghost) Color.Transparent else c.disabled) else fill
    val color = if (!enabled) c.textMuted else fg
    val shape = RoundedCornerShape(Radius.md)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(bg, shape)
            .then(
                when {
                    variant == ButtonVariant.Ghost -> Modifier.border(Dp.Hairline, c.border, shape)
                    variant == ButtonVariant.Danger && enabled -> Modifier.border(1.dp, c.destructiveBorder, shape)
                    else -> Modifier
                },
            )
            .pressable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = Spacing.md, horizontal = Spacing.lg + Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) AppIcon(icon, color = color, size = 18.dp)
        T(label, size = TypeScale.label, weight = W700, color = color, maxLines = 1)
    }
}

/** Surface card: 16dp corners, hairline border, light shadow. */
@Composable
fun BwCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(Spacing.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalPalette.current
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        modifier = modifier
            .cardShadow(shape, c.dark)
            .clip(shape)
            .background(c.surface, shape)
            .border(Dp.Hairline, c.border, shape)
            .padding(padding),
        content = content,
    )
}

/** Rounded, bordered group of rows (the settings cards). */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalPalette.current
    val shape = RoundedCornerShape(Radius.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface, shape)
            .border(Dp.Hairline, c.border, shape),
        content = content,
    )
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false, @DrawableRes icon: Int? = null) {
    val c = LocalPalette.current
    val shape = RoundedCornerShape(Radius.pill)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = if (compact) 32.dp else 40.dp)
            .clip(shape)
            .background(if (selected) c.chipSelected else c.surface, shape)
            .border(Dp.Hairline, if (selected) c.chipSelected else c.border, shape)
            .pressable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) Spacing.xs else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) AppIcon(icon, color = if (selected) c.onChipSelected else c.textMuted, size = 16.dp)
        T(
            label,
            size = if (compact) 13.sp else TypeScale.label,
            weight = if (compact) W700 else W600,
            color = if (selected) c.onChipSelected else c.text,
            maxLines = 1,
        )
    }
}

enum class TagStyle { Strong, Tonal, Danger, Outline }

/** Small pill label: dates, statuses. */
@Composable
fun PillTag(text: String, modifier: Modifier = Modifier, style: TagStyle = TagStyle.Tonal, @DrawableRes icon: Int? = null) {
    val c = LocalPalette.current
    val (bg, fg) = when (style) {
        TagStyle.Strong -> c.strong to c.onStrong
        TagStyle.Tonal -> c.tonal to c.text
        TagStyle.Danger -> c.destructiveMuted to c.destructive
        TagStyle.Outline -> Color.Transparent to c.textMuted
    }
    val shape = RoundedCornerShape(Radius.pill)
    Row(
        modifier = modifier
            .background(bg, shape)
            .then(if (style == TagStyle.Outline) Modifier.border(Dp.Hairline, c.border, shape) else Modifier)
            .then(if (style == TagStyle.Danger) Modifier.border(Dp.Hairline, c.destructiveBorder, shape) else Modifier)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) AppIcon(icon, color = fg, size = 13.dp)
        T(text, size = 11.sp, weight = W700, color = fg, maxLines = 1)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        T(
            text,
            modifier = Modifier.weight(1f),
            size = TypeScale.caption,
            weight = W700,
            color = LocalPalette.current.textMuted,
            letterSpacing = 0.8.sp,
            uppercase = true,
        )
        trailing?.invoke(this)
    }
}

@Composable
fun EmptyState(title: String, modifier: Modifier = Modifier, hint: String? = null, @DrawableRes icon: Int? = null) {
    val c = LocalPalette.current
    Column(
        modifier = modifier.fillMaxSize().padding(Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) Logo(icon = icon)
        T(title, size = TypeScale.subtitle, weight = W700, align = TextAlign.Center)
        if (hint != null) T(hint, size = TypeScale.label, color = c.textMuted, align = TextAlign.Center, lineHeight = 21.sp)
    }
}

/** An icon on a rounded plate, the app mark's look. */
@Composable
fun Logo(@DrawableRes icon: Int, modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val c = LocalPalette.current
    Box(
        modifier = modifier.size(size).background(c.strong, RoundedCornerShape(size * 0.22f)),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(icon, color = c.onStrong, size = size * 0.5f)
    }
}

@Composable
fun HDivider(modifier: Modifier = Modifier) {
    Spacer(modifier.fillMaxWidth().height(Dp.Hairline).background(LocalPalette.current.divider))
}

@Composable
fun MonoSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?, enabled: Boolean = true) {
    val c = LocalPalette.current
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedTrackColor = c.strong,
            checkedThumbColor = c.switchThumbOn,
            checkedBorderColor = c.strong,
            uncheckedTrackColor = c.surfaceAlt,
            uncheckedThumbColor = c.textMuted,
            uncheckedBorderColor = c.border,
            disabledCheckedTrackColor = c.strong.copy(alpha = 0.4f),
            disabledCheckedThumbColor = c.switchThumbOn,
            disabledCheckedBorderColor = Color.Transparent,
            disabledUncheckedTrackColor = c.surfaceAlt,
            disabledUncheckedThumbColor = c.textMuted.copy(alpha = 0.5f),
            disabledUncheckedBorderColor = c.border,
        ),
    )
}

@Composable
fun RowScope.Fill() = Spacer(Modifier.weight(1f))
