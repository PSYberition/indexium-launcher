package com.psyberition.indexium.ui

import android.os.Build

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import com.psyberition.indexium.R
import com.psyberition.indexium.data.History
import com.psyberition.indexium.data.IconPackInfo
import com.psyberition.indexium.data.IconShape
import com.psyberition.indexium.data.SurfaceStyle
import com.psyberition.indexium.data.WallpaperTarget
import com.psyberition.indexium.data.iconShapePath

/** Which settings dialog is open. */
enum class SettingsDialog { IconPack, HistoryMax, DefaultCall, DefaultMessage, IconShape, SurfaceStyle, ResetHistory, FactoryReset, DefaultSearch, SearchApps, WallpaperTarget, Tags }

internal val DialogShape = RoundedCornerShape(28.dp)
private val DialogOptionIconSize = 32.dp

/** Picks the icon pack. Choosing an option applies it and closes the dialog. */
@Composable
fun IconPackDialog(
    packs: List<IconPackInfo>?,
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialogFrame(title = "Icon pack", onDismiss = onDismiss) {
        DialogOptionRow("System icons", selected == null, { onSelect(null) }) {
            Spacer(Modifier.size(DialogOptionIconSize))
        }
        when {
            packs == null -> DialogNote("Looking for icon packs…")
            packs.isEmpty() -> DialogNote("No icon packs installed. Install one and it will show up here.")
            else -> for (pack in packs) {
                DialogOptionRow(pack.label, pack.packageName == selected, { onSelect(pack.packageName) }) {
                    val icon = remember(pack.packageName) { pack.icon?.asImageBitmap() }
                    if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(DialogOptionIconSize))
                    else Spacer(Modifier.size(DialogOptionIconSize))
                }
            }
        }
        DialogNote("Try Pix Material Expressive")
    }
}

/**
 * Picks favorites during the tutorial: the apps, alphabetical, each with a star showing whether it is
 * in the favorites row. Tapping one adds or removes it right away; Done or Back returns to the tutorial.
 */
@Composable
fun FavoritesPickerDialog(
    apps: List<HomeItem>,
    isFavorite: (HomeItem) -> Boolean,
    onToggle: (HomeItem) -> Unit,
    onDismiss: () -> Unit,
    vm: AppListViewModel,
    iconEpoch: Int,
) {
    val surface = LocalSurface.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .clip(DialogShape)
                .surfaceFill(surface, DialogShape)
                .padding(vertical = 12.dp),
        ) {
            Text(
                text = "Choose favorites",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                color = surface.content,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
            )
            DialogNote("Tap an app to add it to your favorites, or tap it again to remove it.")
            LazyColumn(
                Modifier
                    .heightIn(max = 380.dp)
                    .padding(horizontal = 8.dp),
            ) {
                items(apps, key = { it.key }) { item ->
                    val favorite = isFavorite(item)
                    DialogOptionRow(
                        item.label,
                        favorite,
                        { onToggle(item) },
                        trailing = {
                            Image(
                                painter = painterResource(if (favorite) R.drawable.ic_star else R.drawable.ic_star_border),
                                contentDescription = if (favorite) "Favorite" else null,
                                colorFilter = ColorFilter.tint(if (favorite) surface.content else surface.contentMuted),
                                modifier = Modifier.size(22.dp),
                            )
                        },
                    ) {
                        PickerAppIcon(item.iconKey, vm, iconEpoch)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
            ) {
                PillButton("Done", onDismiss, primary = true)
            }
        }
    }
}

/** An app's icon in the favorites picker, following icon pack and style changes. */
@Composable
private fun PickerAppIcon(iconKey: String, vm: AppListViewModel, iconEpoch: Int) {
    val icon by produceState(vm.cachedIcon(iconKey), iconKey, iconEpoch) {
        value = vm.cachedIcon(iconKey) ?: vm.loadIcon(iconKey)
    }
    val shown = icon
    if (shown != null) Image(shown.image, contentDescription = null, modifier = Modifier.size(DialogOptionIconSize))
    else Spacer(Modifier.size(DialogOptionIconSize))
}

/**
 * Sets how many entries History shows: a number from 1 to 100 typed in a field, or Default, which goes
 * back to what fits the screen ([fit], when known). History scrolls only when the number is more than fits.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun HistoryMaxDialog(
    current: Int?,
    fit: Int?,
    onSave: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf((current ?: fit)?.toString().orEmpty()) }
    val parsed = History.parseLimit(text)
    val invalid = text.isNotEmpty() && parsed == null
    LauncherDialog(onDismiss) {
        DialogTitle("Max history")
        Column(Modifier.padding(horizontal = 24.dp)) {
            DialogTextField(
                value = text,
                onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) text = it },
                hint = "Number of entries",
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                onDone = { parsed?.let(onSave) },
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = when {
                    invalid -> "Enter a number from 1 to ${History.MAX_ENTRIES}."
                    fit != null -> "Default: $fit, which is what fits on your screen. History scrolls only if the number is higher."
                    else -> "Default: as many as fit on your screen. History scrolls only if the number is higher."
                },
                color = if (invalid) androidx.compose.ui.graphics.Color(0xFFE57373) else LocalSurface.current.contentMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton("Default", { onSave(null) })
            PillButton("Cancel", onDismiss)
            PillButton("Save", { parsed?.let(onSave) }, primary = true, enabled = parsed != null)
        }
    }
}

/**
 * Picks the app a contact card's Call or Message button uses without asking: one of [choices], or
 * "Ask when there's a choice", which clears the default. Choosing applies it and closes the dialog.
 */
@Composable
fun LauncherDefaultDialog(
    action: com.psyberition.indexium.data.ContactAction,
    selected: String?,
    choices: List<com.psyberition.indexium.data.ActionOption>?,
    vm: AppListViewModel,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val title = if (action == com.psyberition.indexium.data.ContactAction.Call) "Default for Call" else "Default for Message"
    SettingsDialogFrame(title = title, onDismiss = onDismiss) {
        DialogOptionRow("Ask when there's a choice", selected == null, { onSelect(null) }) {
            Spacer(Modifier.size(DialogOptionIconSize))
        }
        when {
            choices == null -> DialogNote("Looking for apps…")
            else -> for (choice in choices) {
                DialogOptionRow(choice.label, choice.packageName == selected, { onSelect(choice.packageName) }) {
                    PackageIcon(choice.packageName, vm, DialogOptionIconSize)
                }
            }
        }
        DialogNote(
            "Used by every contact's ${if (action == com.psyberition.indexium.data.ContactAction.Call) "Call" else "Message"} button. " +
                "A contact without that app still gets the chooser, or the usual phone or SMS app.",
        )
    }
}

/** Where a picked photo goes: the home screen, the lock screen or both. Choosing an option applies it. */
@Composable
fun WallpaperTargetDialog(
    onSelect: (WallpaperTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialogFrame(title = "Set wallpaper on", onDismiss = onDismiss) {
        for (target in WallpaperTarget.entries) {
            DialogOptionRow(target.label, false, { onSelect(target) }) {
                Spacer(Modifier.size(DialogOptionIconSize))
            }
        }
    }
}

/** Picks the icon shape. Choosing an option applies it and closes the dialog. */
@Composable
fun IconShapeDialog(
    selected: IconShape,
    onSelect: (IconShape) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialogFrame(title = "Icon shape", onDismiss = onDismiss) {
        for (shape in IconShape.entries) {
            DialogOptionRow(shape.label, shape == selected, { onSelect(shape) }) { ShapePreview(shape) }
        }
    }
}

/** Picks the surface style. Choosing an option applies it right away and closes the dialog. */
@Composable
fun SurfaceStyleDialog(
    selected: SurfaceStyle,
    onSelect: (SurfaceStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialogFrame(title = "Surface style", onDismiss = onDismiss) {
        for (style in SurfaceStyle.available(Build.VERSION.SDK_INT)) {
            DialogOptionRow(style.label, style == selected, { onSelect(style) }) { SurfacePreview(style) }
        }
    }
}

/** Small swatch of a surface style. */
@Composable
private fun SurfacePreview(style: SurfaceStyle) {
    val palette = rememberSurfacePalette(style)
    val shape = RoundedCornerShape(9.dp)
    Box(
        Modifier
            .size(DialogOptionIconSize)
            .clip(shape)
            .background(LocalSurface.current.control)
            .padding(3.dp)
            .clip(RoundedCornerShape(6.dp))
            .surfaceFill(palette, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width = 16.dp, height = 3.dp).clip(CircleShape).background(palette.content.copy(alpha = 0.8f)))
    }
}

/** Dark, translucent, rounded dialog that matches the launcher's look. */
@Composable
internal fun SettingsDialogFrame(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val surface = LocalSurface.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .clip(DialogShape)
                .surfaceFill(surface, DialogShape)
                .padding(vertical = 12.dp),
        ) {
            Text(
                text = title,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                color = surface.content,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
            )
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
internal fun DialogOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    leading: @Composable () -> Unit,
) {
    val rowShape = RoundedCornerShape(CardCornerRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .then(if (selected) Modifier.background(LocalSurface.current.selected) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = LocalSurface.current.content,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) {
            trailing()
        } else if (selected) {
            Image(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = "Selected",
                colorFilter = ColorFilter.tint(LocalSurface.current.content),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
internal fun DialogNote(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        color = LocalSurface.current.contentMuted,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Small filled preview of a shape. */
@Composable
private fun ShapePreview(shape: IconShape) {
    val content = LocalSurface.current.content
    Box(Modifier.size(DialogOptionIconSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(DialogOptionIconSize)) {
            val side = size.minDimension * 0.86f
            val path = iconShapePath(if (shape == IconShape.System) IconShape.RoundedSquare else shape, side, seed = 0)
                .asComposePath()
            val inset = (size.minDimension - side) / 2f
            translate(inset, inset) {
                drawPath(path, content.copy(alpha = if (shape == IconShape.System) 0.55f else 0.92f))
            }
        }
    }
}

/** Asks before clearing the launch history. Favorites, tags and custom names are kept. */
@Composable
fun ResetHistoryDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    LauncherDialog(onDismiss) {
        DialogTitle("Reset history?")
        Text(
            text = "This clears the list of recent apps, contacts and shortcuts on the History page. " +
                "Your favorites, tags and custom names are kept.",
            modifier = Modifier.padding(horizontal = 24.dp),
            color = LocalSurface.current.contentMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
        ) {
            PillButton("Cancel", onDismiss)
            PillButton("Reset", onConfirm, primary = true)
        }
    }
}

/** Asks before a factory reset, which erases everything the app has stored. */
@Composable
fun FactoryResetDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    LauncherDialog(onDismiss) {
        DialogTitle("Factory reset?")
        Text(
            text = "This erases all customization and data: settings, history, favorites, tags, " +
                "renames, links, launcher defaults and search apps. Indexium restarts as if it was just installed. " +
                "This can't be undone.",
            modifier = Modifier.padding(horizontal = 24.dp),
            color = LocalSurface.current.contentMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
        ) {
            PillButton("Cancel", onDismiss)
            PillButton("Reset", onConfirm, destructive = true)
        }
    }
}
