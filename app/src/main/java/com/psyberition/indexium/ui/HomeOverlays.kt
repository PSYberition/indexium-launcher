package com.psyberition.indexium.ui

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R
import com.psyberition.indexium.data.SearchApp

/** Where a long-pressed card is: the menu offers different extras (remove from history, move in the dock). */
enum class MenuSource { Grid, History, Dock }

/** The dialog currently open over the apps page, if any. [fromCard] returns to the contact card afterwards. */
sealed interface Overlay {
    /** The long-press menu of a card. */
    data class Menu(val item: HomeItem, val source: MenuSource = MenuSource.Grid) : Overlay

    /** Rename an app (by [AppEntry.linkKey]). */
    data class Rename(val appKey: String) : Overlay

    /** Edit an app's tags (by [AppEntry.linkKey]). */
    data class EditTags(val appKey: String) : Overlay

    /** The tag manager, opened from an app's tag dialog. */
    data object ManageTags : Overlay

    /** A contact's mini card. */
    data class Card(val contactKey: String) : Overlay

    /** Choose what to link to a contact (shortcut, contact, app or a custom link). */
    data class PickTarget(val contactKey: String, val fromCard: Boolean) : Overlay

    /** Choose the contact to link [childKey] (a shortcut or an app) to. */
    data class PickContact(val childKey: String) : Overlay

    data class CustomLink(val contactKey: String, val fromCard: Boolean) : Overlay

    data class PickPhoto(val contactKey: String) : Overlay

    /** The long-press menu of a search app in the search apps bar (by package). */
    data class SearchAppMenu(val packageName: String) : Overlay

    /** The Settings > Search > "Search apps" picker, opened from the search apps bar's menu. */
    data object SearchAppsSettings : Overlay
}

/** Routes the [overlay] state to the right dialog. */
@Composable
fun HomeOverlays(
    overlay: Overlay?,
    setOverlay: (Overlay?) -> Unit,
    vm: AppListViewModel,
    dir: Directory,
) {
    val dismiss = { setOverlay(null) }
    when (overlay) {
        null -> Unit
        is Overlay.SearchAppMenu -> {
            val catalog by vm.searchApps.collectAsState()
            val app = catalog.firstOrNull { it.packageName == overlay.packageName }
            if (app == null) dismiss() else SearchAppMenuDialog(app, vm, setOverlay)
        }
        is Overlay.SearchAppsSettings -> {
            val catalog = rememberSearchApps(vm)
            val enabled = rememberEnabledSearchApps(vm)
            SearchAppsDialog(
                apps = catalog,
                enabled = enabled,
                vm = vm,
                onToggle = { app, on -> vm.setSearchAppEnabled(app.packageName, on) },
                onDismiss = dismiss,
            )
        }
        is Overlay.Menu -> ItemMenuDialog(overlay.item, overlay.source, dir, vm, setOverlay)
        is Overlay.Rename -> {
            val app = dir.app(overlay.appKey)
            if (app == null) dismiss() else RenameAppDialog(
                app = app,
                onSave = {
                    vm.renameApp(app, it)
                    dismiss()
                },
                onDismiss = dismiss,
            )
        }
        is Overlay.ManageTags -> {
            val book by vm.tagBook.collectAsState()
            TagManagerDialog(
                book = book,
                onCreate = vm::createTag,
                onRename = vm::renameTag,
                onDelete = vm::deleteTag,
                onEdit = { tag ->
                    dismiss()
                    vm.startTagEdit(tag)
                },
                onDismiss = dismiss,
            )
        }
        is Overlay.EditTags -> {
            val book by vm.tagBook.collectAsState()
            val app = dir.app(overlay.appKey)
            if (app == null) dismiss() else EditTagsDialog(
                app = app,
                suggestions = book.names,
                onManage = { setOverlay(Overlay.ManageTags) },
                onChange = { vm.setAppTags(app, it) },
                onDismiss = dismiss,
            )
        }
        is Overlay.Card -> {
            val contact = dir.contact(overlay.contactKey)
            if (contact == null) dismiss() else ContactCardDialog(
                contact = contact,
                dir = dir,
                vm = vm,
                onDismiss = dismiss,
                onLink = { setOverlay(Overlay.PickTarget(contact.key, fromCard = true)) },
                onChoosePhoto = { setOverlay(Overlay.PickPhoto(contact.key)) },
            )
        }
        is Overlay.PickTarget -> {
            val contact = dir.contact(overlay.contactKey)
            if (contact == null) dismiss() else {
                val back = { setOverlay(if (overlay.fromCard) Overlay.Card(contact.key) else null) }
                LinkPickerDialog(
                    title = "Link to ${contact.name}",
                    name = contact.name,
                    rows = androidx.compose.runtime.remember(dir) { targetCandidates(dir, contact.key) },
                    vm = vm,
                    onPick = {
                        vm.link(contact.key, it.key)
                        vm.toast("Linked ${it.label} to ${contact.name}")
                        back()
                    },
                    onDismiss = back,
                    onCustom = { setOverlay(Overlay.CustomLink(contact.key, overlay.fromCard)) },
                )
            }
        }
        is Overlay.PickContact -> {
            val label = dir.labelOf(overlay.childKey).orEmpty()
            LinkPickerDialog(
                title = "Link $label to…",
                name = label,
                rows = androidx.compose.runtime.remember(dir) { contactCandidates(dir, overlay.childKey) },
                vm = vm,
                onPick = {
                    vm.link(it.key, overlay.childKey)
                    vm.toast("Linked $label to ${it.label}")
                    dismiss()
                },
                onDismiss = dismiss,
            )
        }
        is Overlay.CustomLink -> {
            val back = { setOverlay(if (overlay.fromCard) Overlay.Card(overlay.contactKey) else null) }
            CustomLinkDialog(
                vm = vm,
                dir = dir,
                onSave = { label, url, pkg ->
                    vm.addCustomLink(overlay.contactKey, label, url, pkg)
                    back()
                },
                onDismiss = back,
            )
        }
        is Overlay.PickPhoto -> {
            val contact = dir.contact(overlay.contactKey)
            if (contact == null) dismiss() else PhotoChooserDialog(
                contact = contact,
                dir = dir,
                vm = vm,
                onChoose = {
                    vm.setPhotoChoice(contact.key, it)
                    setOverlay(Overlay.Card(contact.key))
                },
                onDismiss = { setOverlay(Overlay.Card(contact.key)) },
            )
        }
    }
}

/** Long-press menu of a card, in the launcher's dialog style. */
@Composable
private fun ItemMenuDialog(
    item: HomeItem,
    source: MenuSource,
    dir: Directory,
    vm: AppListViewModel,
    setOverlay: (Overlay?) -> Unit,
) {
    val dismiss = { setOverlay(null) }
    val links = dir.links
    LauncherDialog(dismiss) {
        DialogTitle(item.label, alignEnd = true)
        Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp)) {
            if (source == MenuSource.Dock) {
                val dock = vm.favorites.collectAsState().value
                val index = dock.indexOfFirst { it.key == item.key }
                if (index > 0) {
                    ActionRow(R.drawable.ic_arrow_left, "Move left") {
                        vm.moveFavorite(item, -1)
                        dismiss()
                    }
                }
                if (index in 0 until dock.lastIndex) {
                    ActionRow(R.drawable.ic_arrow_right, "Move right") {
                        vm.moveFavorite(item, 1)
                        dismiss()
                    }
                }
            }
            val favoriteKeys by vm.favoriteKeys.collectAsState()
            val isFavorite = androidx.compose.runtime.remember(item, favoriteKeys, links) { vm.isFavorite(item, favoriteKeys) }
            if (isFavorite) {
                ActionRow(R.drawable.ic_star, "Remove from favorites") {
                    vm.removeFavorite(item)
                    dismiss()
                }
            } else {
                ActionRow(R.drawable.ic_star_border, "Add to favorites") {
                    vm.addFavorite(item)
                    dismiss()
                }
            }
            if (source == MenuSource.History) {
                ActionRow(R.drawable.ic_close, "Remove from history") {
                    vm.removeFromHistory(item.historyKey)
                    dismiss()
                }
            }
            when (item) {
                is ContactItem -> {
                    ActionRow(R.drawable.ic_link, "Link app or contact") {
                        setOverlay(Overlay.PickTarget(item.contact.key, fromCard = false))
                    }
                    if (item.linkedCount > 0) {
                        ActionRow(R.drawable.ic_close, "Unlink all (${item.linkedCount})") {
                            vm.unlinkAll(item.contact.key)
                            dismiss()
                        }
                    }
                    ActionRow(R.drawable.ic_open_in_new, "Open in Contacts") {
                        vm.launchContactAction(item.contact, Intent(Intent.ACTION_VIEW, item.contact.lookupUri))
                        dismiss()
                    }
                }
                is AppItem -> {
                    ActionRow(R.drawable.ic_info, "App info") {
                        vm.openAppInfo(item.app)
                        dismiss()
                    }
                    ActionRow(R.drawable.ic_edit, "Rename") { setOverlay(Overlay.Rename(item.app.linkKey)) }
                    ActionRow(R.drawable.ic_label, "Edit tags") { setOverlay(Overlay.EditTags(item.app.linkKey)) }
                    if (androidx.compose.runtime.remember(item.app) { vm.canUninstall(item.app) }) {
                        ActionRow(R.drawable.ic_delete, "Uninstall") {
                            vm.uninstall(item.app)
                            dismiss()
                        }
                    }
                }
                is ShortcutItem -> {
                    val childKey = item.shortcut.key
                    val owner = links.primaryOf(childKey)
                    val ownerName = owner?.let(dir::labelOf)
                    ActionRow(
                        R.drawable.ic_link,
                        if (owner != null) "Linked contact: ${ownerName ?: "contact"}" else "Link to contact",
                    ) {
                        if (dir.contacts.isEmpty()) {
                            vm.toast("Turn on Contacts in Settings to link")
                            dismiss()
                        } else {
                            setOverlay(Overlay.PickContact(childKey))
                        }
                    }
                    if (owner != null) {
                        ActionRow(R.drawable.ic_close, "Unlink") {
                            vm.unlink(childKey)
                            dismiss()
                        }
                    }
                }
            }
        }
    }
}


/** Long-press menu of a search app in the search apps bar, in the app long-press menu's style. */
@Composable
private fun SearchAppMenuDialog(
    app: SearchApp,
    vm: AppListViewModel,
    setOverlay: (Overlay?) -> Unit,
) {
    val dismiss = { setOverlay(null) }
    val default = rememberDefaultSearchApp(vm)
    LauncherDialog(dismiss) {
        DialogTitle(app.label, alignEnd = true)
        Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp)) {
            ActionRow(R.drawable.ic_close, "Remove from search") {
                vm.removeSearchApp(app.packageName)
                dismiss()
            }
            if (default?.packageName != app.packageName) {
                ActionRow(R.drawable.ic_search, "Set as default search") {
                    vm.setDefaultSearch(app.key)
                    dismiss()
                }
            }
            ActionRow(R.drawable.ic_apps, "Search apps settings…") {
                setOverlay(Overlay.SearchAppsSettings)
            }
            ActionRow(R.drawable.ic_info, "App info") {
                vm.openPackageInfo(app.packageName)
                dismiss()
            }
        }
    }
}
