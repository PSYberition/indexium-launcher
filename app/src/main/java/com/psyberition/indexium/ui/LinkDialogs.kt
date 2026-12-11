package com.psyberition.indexium.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R
import com.psyberition.indexium.data.filterByLabel
import com.psyberition.indexium.data.isSuggestedMatch

/** A row in a link picker: something that can be linked. */
@Immutable
data class PickRow(val key: String, val label: String, val subtitle: String, val iconKey: String?)

/** What a picker list shows: a section header, the "Custom link…" row, or a pickable row. */
@Immutable
sealed interface PickEntry {
    data class Header(val text: String) : PickEntry
    data object Custom : PickEntry
    data class Item(val row: PickRow) : PickEntry
}

/**
 * Everything [contact] can be linked to: app shortcuts first, then other contacts, then apps, each
 * alphabetical.
 */
fun targetCandidates(dir: Directory, contactKey: String): List<PickRow> =
    dir.shortcuts.map { PickRow(it.key, it.label, "Shortcut · ${it.appLabel}", it.key) } +
        dir.contacts.filter { it.key != contactKey }.map { PickRow(it.key, it.name, "Contact", it.key) } +
        dir.apps.map { PickRow(it.linkKey, it.label, "App", it.linkKey) }

/** All contacts a shortcut or app can be linked to. */
fun contactCandidates(dir: Directory, childKey: String): List<PickRow> =
    dir.contacts.filter { it.key != childKey }.map { PickRow(it.key, it.name, "Contact", it.key) }

/**
 * The picker list for [query]. With no query: the custom-link row (when [withCustom]), then
 * suggested matches for [name], then everything else. With a query: the matching rows only.
 */
fun pickerEntries(rows: List<PickRow>, name: String, query: String, withCustom: Boolean): List<PickEntry> {
    val out = ArrayList<PickEntry>()
    if (withCustom) out += PickEntry.Custom
    if (query.isBlank()) {
        val suggested = rows.filter { isSuggestedMatch(name, it.label) }
        if (suggested.isNotEmpty()) {
            out += PickEntry.Header("Suggested matches")
            suggested.mapTo(out) { PickEntry.Item(it) }
        }
        val rest = if (suggested.isEmpty()) rows else rows.filterNot { it in suggested }
        if (rest.isNotEmpty()) {
            out += PickEntry.Header("Everything")
            rest.mapTo(out) { PickEntry.Item(it) }
        }
    } else {
        filterByLabel(rows, query, { it.label }).mapTo(out) { PickEntry.Item(it) }
    }
    return out
}

/**
 * A searchable picker. [onCustom] non-null adds the "Custom link…" row at the top. Picking a row
 * calls [onPick] with its key.
 */
@Composable
fun LinkPickerDialog(
    title: String,
    name: String,
    rows: List<PickRow>,
    vm: AppListViewModel,
    onPick: (PickRow) -> Unit,
    onDismiss: () -> Unit,
    onCustom: (() -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val entries = remember(rows, name, query, onCustom != null) {
        pickerEntries(rows, name, query, withCustom = onCustom != null)
    }
    LauncherPanel(onDismiss) {
        DialogTitle(title)
        DialogTextField(
            value = query,
            onValueChange = { query = it },
            hint = "Search",
            modifier = Modifier.padding(horizontal = 16.dp),
            imeAction = ImeAction.Search,
        )
        Spacer(Modifier.padding(top = 8.dp))
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            items(
                entries,
                key = {
                    when (it) {
                        is PickEntry.Header -> "h:" + it.text
                        PickEntry.Custom -> "custom"
                        is PickEntry.Item -> it.row.key
                    }
                },
                contentType = { it::class },
            ) { entry ->
                when (entry) {
                    is PickEntry.Header -> Text(
                        entry.text,
                        Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                        color = LocalSurface.current.contentMuted,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    PickEntry.Custom -> PickerRow(
                        title = "Custom link…",
                        subtitle = "A URL, deep link or app",
                        onClick = { onCustom?.invoke() },
                    ) { KeyIcon(null, vm, 36.dp, fallbackRes = R.drawable.ic_add) }
                    is PickEntry.Item -> PickerRow(entry.row.label, entry.row.subtitle, { onPick(entry.row) }) {
                        KeyIcon(entry.row.iconKey, vm, 36.dp)
                    }
                }
            }
            if (entries.none { it is PickEntry.Item }) {
                item(key = "empty") {
                    DialogNote(if (query.isBlank()) "Nothing to link yet." else "No matches.")
                }
            }
        }
        Spacer(Modifier.padding(bottom = 8.dp))
    }
}

@Composable
private fun PickerRow(title: String, subtitle: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CardCornerRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Box(Modifier.width(36.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = LocalSurface.current.content, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = LocalSurface.current.contentMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Makes a custom link: a label plus a URL or deep link and/or an app to open it with. Saving
 * needs a label and at least one of the other two.
 */
@Composable
fun CustomLinkDialog(
    vm: AppListViewModel,
    dir: Directory,
    onSave: (label: String, url: String, openWithPackage: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var label by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var openWith by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingApp by remember { mutableStateOf(false) }

    val packages = remember(dir.apps) { dir.apps.distinctBy { it.componentName.packageName } }
    val openWithApp = openWith?.let { pkg -> packages.firstOrNull { it.componentName.packageName == pkg } }
    val valid = label.isNotBlank() && (url.isNotBlank() || openWith != null)

    if (pickingApp) {
        val rows = remember(packages) {
            packages.map { PickRow(it.componentName.packageName, it.label, "App", it.linkKey) }
        }
        LinkPickerDialog(
            title = "Open with",
            name = "",
            rows = listOf(PickRow("", "Any app", "Let Android choose", null)) + rows,
            vm = vm,
            onPick = {
                openWith = it.key.ifEmpty { null }
                pickingApp = false
            },
            onDismiss = { pickingApp = false },
        )
        return
    }

    LauncherDialog(onDismiss) {
        DialogTitle("Custom link")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DialogTextField(label, { label = it }, "Label (e.g. Signal)")
            DialogTextField(
                url, { url = it }, "URL or deep link (discord://, tel:, https://…)",
                keyboardType = KeyboardType.Uri,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { pickingApp = true }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Open with", color = LocalSurface.current.contentMuted, style = MaterialTheme.typography.bodySmall)
                    Text(
                        openWithApp?.label ?: openWith ?: "Any app",
                        color = LocalSurface.current.content, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                KeyIcon(openWithApp?.linkKey, vm, 32.dp)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
        ) {
            PillButton("Cancel", onDismiss)
            PillButton("Save", { onSave(label.trim(), url.trim(), openWith) }, primary = true, enabled = valid)
        }
    }
}
