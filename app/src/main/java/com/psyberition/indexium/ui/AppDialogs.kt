package com.psyberition.indexium.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R
import com.psyberition.indexium.data.AppEntry
import com.psyberition.indexium.data.cleanTag

/**
 * Rename an app: shows the name in use, a field, Save, and Reset to original (only when the app is
 * currently renamed). A name equal to the original, or a blank one, clears the custom name.
 */
@Composable
fun RenameAppDialog(app: AppEntry, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable(app.key) { mutableStateOf(app.label) }
    val renamed = app.label != app.originalLabel
    LauncherDialog(onDismiss) {
        DialogTitle("Rename app")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (renamed) {
                Text(
                    "Original name: ${app.originalLabel}",
                    Modifier.padding(horizontal = 8.dp),
                    color = LocalSurface.current.contentMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DialogTextField(
                value = name,
                onValueChange = { name = it },
                hint = app.originalLabel,
                imeAction = ImeAction.Done,
                onDone = { if (name.isNotBlank()) onSave(name) },
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
        ) {
            if (renamed) PillButton("Reset to original", { onSave(app.originalLabel) })
            PillButton("Save", { onSave(name) }, primary = true, enabled = name.isNotBlank())
        }
    }
}

/**
 * Edit an app's own tags (there are none until the user adds some). Tags show as removable chips;
 * type one and press the keyboard's Done (or Add) to add it, or tap a suggestion from the tags
 * already used on other apps. Every change is saved at once through [onChange].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditTagsDialog(
    app: AppEntry,
    suggestions: List<String>,
    onChange: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    onManage: (() -> Unit)? = null,
) {
    var typed by rememberSaveable(app.key) { mutableStateOf("") }
    val tags = app.tags
    val add = { raw: String ->
        cleanTag(raw)?.let { if (it !in tags) onChange(tags + it) }
        typed = ""
    }
    val typedClean = cleanTag(typed)
    val shown = remember(suggestions, tags, typedClean) {
        suggestions.filter { it !in tags && (typedClean == null || typedClean in it) }.take(12)
    }
    LauncherDialog(onDismiss) {
        DialogTitle("Tags: ${app.label}")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (tags.isEmpty()) {
                Text(
                    "No tags yet. Search finds this app by any tag you add.",
                    Modifier.padding(horizontal = 8.dp),
                    color = LocalSurface.current.contentMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tags.forEach { tag -> TagChip(tag, removable = true) { onChange(tags - tag) } }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                DialogTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    hint = "Add a tag",
                    modifier = Modifier.weight(1f),
                    imeAction = ImeAction.Done,
                    onDone = { add(typed) },
                )
                Spacer(Modifier.width(8.dp))
                RoundIconButton(R.drawable.ic_add, "Add tag", { add(typed) })
            }
            if (shown.isNotEmpty()) {
                Text(
                    "Suggestions",
                    Modifier.padding(horizontal = 8.dp),
                    color = LocalSurface.current.contentMuted,
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    shown.forEach { tag -> TagChip(tag, removable = false) { add(tag) } }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
        ) {
            if (onManage != null) PillButton("Manage tags", { add(typed); onManage() })
            PillButton("Done", { add(typed); onDismiss() }, primary = true)
        }
    }
}

@Composable
private fun TagChip(tag: String, removable: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(percent = 50)
    Row(
        Modifier
            .clip(shape)
            .then(
                if (removable) Modifier.background(LocalSurface.current.control)
                else Modifier.border(1.dp, LocalSurface.current.contentMuted, shape),
            )
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = if (removable) 8.dp else 14.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tag, color = LocalSurface.current.content, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (removable) {
            Spacer(Modifier.width(6.dp))
            Image(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = "Remove $tag",
                colorFilter = ColorFilter.tint(LocalSurface.current.content),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
