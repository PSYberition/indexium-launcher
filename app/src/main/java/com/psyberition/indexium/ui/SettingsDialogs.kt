package com.psyberition.indexium.ui

import android.os.Build

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.remember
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
enum class SettingsDialog { IconPack, HistoryMax, IconShape, SurfaceStyle, ResetHistory, FactoryReset, DefaultSearch, SearchApps, WallpaperTarget }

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

/** Picks how many entries History shows: what fits the screen (scrolls never), or a fixed maximum. */
@Composable
fun HistoryMaxDialog(
    selected: Int?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialogFrame(title = "Max history", onDismiss = onDismiss) {
        DialogOptionRow("Fit to screen", selected == null, { onSelect(null) }) {
            Spacer(Modifier.size(DialogOptionIconSize))
        }
        for (count in History.LIMIT_CHOICES) {
            DialogOptionRow("$count entries", selected == count, { onSelect(count) }) {
                Spacer(Modifier.size(DialogOptionIconSize))
            }
        }
        DialogNote("History scrolls only when the maximum is more than fits on the screen.")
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
                "renames, links and search apps. Indexium restarts as if it was just installed. " +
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
