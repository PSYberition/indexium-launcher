package com.psyberition.indexium.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R
import com.psyberition.indexium.data.TagBook
import com.psyberition.indexium.data.cleanTag

private enum class TagScreen { List, New, Rename, Delete }

/**
 * The tag manager: every tag with how many apps carry it. Tap a tag to edit which apps are in it
 * ([onEdit] puts the app drawer into edit mode); the pencil renames it and the bin deletes it (after
 * asking). New tag asks for a name, then goes straight to editing it.
 */
@Composable
fun TagManagerDialog(
    book: TagBook,
    onCreate: (String) -> String?,
    onRename: (old: String, typed: String) -> Boolean,
    onDelete: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var screen by rememberSaveable { mutableStateOf(TagScreen.List) }
    var target by rememberSaveable { mutableStateOf("") }
    val toList = { screen = TagScreen.List }
    when (screen) {
        TagScreen.List -> TagListDialog(
            book = book,
            onEdit = onEdit,
            onNew = { screen = TagScreen.New },
            onRename = { target = it; screen = TagScreen.Rename },
            onDelete = { target = it; screen = TagScreen.Delete },
            onDismiss = onDismiss,
        )
        TagScreen.New -> TagNameDialog(
            title = "New tag",
            initial = "",
            book = book,
            renaming = null,
            onSave = { typed -> onCreate(typed)?.let(onEdit) },
            onDismiss = toList,
        )
        TagScreen.Rename -> TagNameDialog(
            title = "Rename tag",
            initial = target,
            book = book,
            renaming = target,
            onSave = { typed -> if (onRename(target, typed)) toList() },
            onDismiss = toList,
        )
        TagScreen.Delete -> LauncherDialog(toList) {
            val count = book.count(target)
            val apps = if (count == 1) "1 app" else "$count apps"
            DialogTitle("Delete tag?")
            Text(
                text = "The tag “$target” will be removed" + (if (count > 0) " from $apps" else "") +
                    ". The apps themselves aren't affected.",
                modifier = Modifier.padding(horizontal = 24.dp),
                color = LocalSurface.current.contentMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
            ) {
                PillButton("Cancel", toList)
                PillButton("Delete", { onDelete(target); toList() }, destructive = true)
            }
        }
    }
}

@Composable
private fun TagListDialog(
    book: TagBook,
    onEdit: (String) -> Unit,
    onNew: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val names = book.names
    LauncherDialog(onDismiss) {
        DialogTitle("Tags")
        if (names.isEmpty()) {
            Text(
                "No tags yet. Make one, then tap the apps that belong to it. Search finds an app by any of its tags.",
                Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                color = LocalSurface.current.contentMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Column(
                Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
            ) {
                names.forEach { tag -> TagRow(tag, book.count(tag), onEdit, onRename, onDelete) }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
        ) {
            PillButton("Done", onDismiss)
            PillButton("New tag", onNew, iconRes = R.drawable.ic_add, primary = true)
        }
    }
}

@Composable
private fun TagRow(
    tag: String,
    count: Int,
    onEdit: (String) -> Unit,
    onRename: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val handedness = LocalHandedness.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CardCornerRadius))
            .clickable { onEdit(tag) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val label: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(
                    tag,
                    Modifier.fillMaxWidth(),
                    color = LocalSurface.current.content,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = handedness.textAlign,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (count == 1) "1 app" else "$count apps",
                    Modifier.fillMaxWidth(),
                    color = LocalSurface.current.contentMuted,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = handedness.textAlign,
                )
            }
        }
        val buttons: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RoundIconButton(R.drawable.ic_edit, "Rename $tag", { onRename(tag) }, size = 40.dp, iconSize = 20.dp)
                RoundIconButton(R.drawable.ic_delete, "Delete $tag", { onDelete(tag) }, size = 40.dp, iconSize = 20.dp)
            }
        }
        if (handedness == Handedness.Right) {
            label(); buttons()
        } else {
            buttons(); label()
        }
    }
}

/** Asks for a tag name (new, or [renaming] an existing one) and explains a name that can't be used. */
@Composable
private fun TagNameDialog(
    title: String,
    initial: String,
    book: TagBook,
    renaming: String?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf(initial) }
    val clean = cleanTag(typed)
    val taken = clean != null && clean != renaming && clean in book.names
    val canSave = clean != null && !taken
    LauncherDialog(onDismiss) {
        DialogTitle(title)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DialogTextField(
                value = typed,
                onValueChange = { typed = it },
                hint = "Tag name",
                imeAction = ImeAction.Done,
                onDone = { if (canSave) onSave(typed) },
            )
            if (taken) {
                Text(
                    "There is already a tag called “$clean”.",
                    Modifier.padding(horizontal = 8.dp),
                    color = LocalSurface.current.contentMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
        ) {
            PillButton("Cancel", onDismiss)
            PillButton(if (renaming == null) "Create" else "Save", { onSave(typed) }, primary = true, enabled = canSave)
        }
    }
}

/**
 * The bar above the search field while the app drawer edits a tag: which tag, how many apps are
 * in it, and Done. Outlined in the accent colour like the selected cards.
 */
@Composable
fun TagEditBanner(tag: String, count: Int, onDone: () -> Unit) {
    val surface = LocalSurface.current
    val shape = RoundedCornerShape(28.dp)
    val handedness = LocalHandedness.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SearchBarSideMargin)
            .height(TagBannerHeight)
            .clip(shape)
            .background(surface.control)
            .border(2.dp, rememberAccentColor(), shape)
            .padding(start = 18.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val label: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    "Editing tag: $tag",
                    Modifier.fillMaxWidth(),
                    color = surface.content,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = handedness.textAlign,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (count == 0) "Tap apps to add them" else if (count == 1) "1 app" else "$count apps",
                    Modifier.fillMaxWidth(),
                    color = surface.contentMuted,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = handedness.textAlign,
                )
            }
        }
        if (handedness == Handedness.Right) {
            label(); PillButton("Done", onDone, primary = true)
        } else {
            PillButton("Done", onDone, primary = true); label()
        }
    }
}

val TagBannerHeight = 60.dp
