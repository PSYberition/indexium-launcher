package com.psyberition.indexium.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.psyberition.indexium.R
import com.psyberition.indexium.data.RenderedIcon

/** A dark rounded dialog with no title; the caller lays out the content. */
@Composable
internal fun LauncherDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(DialogShape)
                .surfaceFill(LocalSurface.current, DialogShape),
        ) { content() }
    }
}

/**
 * A tall dialog that stays above the keyboard, for pickers with a search field. The panel is as big
 * as the screen allows (inside the system bars and the keyboard), and a tap outside it closes it.
 */
@Composable
internal fun LauncherPanel(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.86f)
                    .clip(DialogShape)
                    .surfaceFill(LocalSurface.current, DialogShape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
            ) { content() }
        }
    }
}

@Composable
internal fun DialogTitle(text: String, modifier: Modifier = Modifier, alignEnd: Boolean = false) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        textAlign = if (alignEnd) LocalHandedness.current.textAlign else null,
        color = LocalSurface.current.content,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * A row of a long-press menu: label and icon, both on the right edge (right-aligned, icon last).
 * [leading] replaces the drawable when given (for example an app's own icon).
 */
@Composable
internal fun ActionRow(
    iconRes: Int?,
    text: String,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CardCornerRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val handedness = LocalHandedness.current
        val label: @Composable () -> Unit = {
            Text(
                text,
                Modifier.weight(1f),
                color = LocalSurface.current.content,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = handedness.textAlign,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val icon: @Composable () -> Unit = {
            if (leading != null) {
                leading()
            } else if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(LocalSurface.current.content),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        // Right-handed: label then icon, both on the right. Left-handed: mirrored.
        if (handedness == Handedness.Right) {
            label()
            Spacer(Modifier.width(16.dp))
            icon()
        } else {
            icon()
            Spacer(Modifier.width(16.dp))
            label()
        }
    }
}

/** A round icon button; [filled] gives it a soft white fill. */
@Composable
internal fun RoundIconButton(
    iconRes: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(LocalSurface.current.control)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = description,
            colorFilter = ColorFilter.tint(LocalSurface.current.content),
            modifier = Modifier.size(iconSize),
        )
    }
}

/** A picture loaded by icon key (see [AppListViewModel.loadIcon]), or [fallback] while there is none. */
@Composable
internal fun KeyIcon(
    iconKey: String?,
    vm: AppListViewModel,
    size: Dp,
    modifier: Modifier = Modifier,
    fallbackRes: Int? = null,
) {
    val icon: RenderedIcon? by produceState(iconKey?.let(vm::cachedIcon), iconKey) {
        if (iconKey != null) value = vm.cachedIcon(iconKey) ?: vm.loadIcon(iconKey)
    }
    val shown = icon
    when {
        shown != null -> Image(bitmap = shown.image, contentDescription = null, modifier = modifier.size(size))
        fallbackRes != null -> Image(
            painter = painterResource(fallbackRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(LocalSurface.current.contentMuted),
            modifier = modifier.size(size * 0.7f),
        )
        else -> Spacer(modifier.size(size))
    }
}

/** A single-line text input in the dialog style. */
@Composable
internal fun DialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
) {
    val surface = LocalSurface.current
    val style: TextStyle = MaterialTheme.typography.bodyLarge.copy(color = surface.content)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(surface.content),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone?.invoke() }, onSearch = { onDone?.invoke() }),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(surface.control)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Text(hint, color = surface.contentMuted, style = style, maxLines = 1)
                inner()
            }
        },
    )
}

/** Error red for destructive actions such as Factory reset. */
private val DestructiveRed = Color(0xFFB3261E)

/** A pill-shaped text button. [primary] fills it white; [destructive] fills it error red. */
@Composable
internal fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, iconRes: Int? = null, primary: Boolean = false, enabled: Boolean = true, destructive: Boolean = false) {
    val surface = LocalSurface.current
    val fg = if (destructive) Color.White else if (primary) surface.primaryContent else surface.content
    val bg = when {
        destructive -> DestructiveRed
        primary -> surface.primaryFill.copy(alpha = if (enabled) surface.primaryFill.alpha else 0.35f)
        else -> surface.control
    }
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        if (iconRes != null) {
            Image(painterResource(iconRes), null, colorFilter = ColorFilter.tint(fg), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}
