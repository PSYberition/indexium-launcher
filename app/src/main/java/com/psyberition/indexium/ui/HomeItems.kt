package com.psyberition.indexium.ui

import androidx.compose.runtime.Immutable
import com.psyberition.indexium.data.AppEntry
import com.psyberition.indexium.data.ContactEntry
import com.psyberition.indexium.data.CustomLink
import com.psyberition.indexium.data.Favorites
import com.psyberition.indexium.data.History
import com.psyberition.indexium.data.ItemKeys
import com.psyberition.indexium.data.LinkState
import com.psyberition.indexium.data.ShortcutEntry
import com.psyberition.indexium.data.filterByLabel

/** One card in the apps page: an app, a contact or an app shortcut. */
sealed interface HomeItem {
    /** Unique list key. */
    val key: String
    val label: String

    /** Identifies the picture to load (see [AppListViewModel.loadIcon]). */
    val iconKey: String

    /** The key this item is stored under in the launch history. */
    val historyKey: String
}

@Immutable
data class AppItem(val app: AppEntry) : HomeItem {
    override val key get() = app.key
    override val label get() = app.label
    override val iconKey get() = app.linkKey
    override val historyKey get() = app.linkKey
}

/**
 * A contact card. [linkedCount] > 0 shows the link badge. [iconSource] is the key of the linked
 * item whose icon replaces the contact's photo, or null for the photo.
 */
@Immutable
data class ContactItem(val contact: ContactEntry, val linkedCount: Int, val iconSource: String?) : HomeItem {
    override val key get() = contact.key
    override val label get() = contact.name
    override val iconKey get() = iconSource ?: contact.key
    override val historyKey get() = contact.key
}

@Immutable
class ShortcutItem(val shortcut: ShortcutEntry) : HomeItem {
    override val key get() = shortcut.key
    override val label get() = shortcut.label
    override val iconKey get() = shortcut.key
    override val historyKey get() = shortcut.key
    override fun equals(other: Any?) = other is ShortcutItem && other.shortcut === shortcut
    override fun hashCode() = shortcut.key.hashCode()
}

/**
 * Everything that can be searched or linked, with lookups by link key. Rebuilt whenever apps,
 * contacts, shortcuts or links change, never while scrolling.
 */
@Immutable
class Directory(
    val apps: List<AppEntry>,
    val contacts: List<ContactEntry>,
    val shortcuts: List<ShortcutEntry>,
    val links: LinkState,
) {
    private val appsByKey = apps.associateBy { it.linkKey }
    private val contactsByKey = contacts.associateBy { it.key }
    private val shortcutsByKey = shortcuts.associateBy { it.key }
    private val hidden = links.hiddenKeys()

    /** Every tag the user has given any app, alphabetical: suggestions for the tag editor. */
    val allTags: List<String> = apps.flatMap { it.tags }.distinct().sorted()

    /**
     * Apps matching [query] by the name shown (a renamed app only matches its custom name; the
     * original can be added as a tag) or by tag; name matches first.
     */
    private fun matchingApps(query: String): List<AppEntry> =
        filterByLabel(apps, query, { it.label }, tags = { it.tags })

    fun app(key: String): AppEntry? = appsByKey[key]
    fun contact(key: String): ContactEntry? = contactsByKey[key]
    fun shortcut(key: String): ShortcutEntry? = shortcutsByKey[key]
    fun custom(key: String): CustomLink? = if (ItemKeys.isCustom(key)) links.custom[key.removePrefix(ItemKeys.CUSTOM)] else null

    fun labelOf(key: String): String? =
        appsByKey[key]?.label ?: contactsByKey[key]?.name ?: shortcutsByKey[key]?.label ?: custom(key)?.label

    /** The contact card item for [contact], with its link state resolved. */
    fun contactItem(contact: ContactEntry): ContactItem {
        val kids = links.childrenOf(contact.key)
        val choice = links.photoChoice[contact.key]?.takeIf { labelOf(it) != null }
        return ContactItem(contact, kids.size, choice)
    }

    /**
     * The history page: [stored] launch keys as cards, most recent first. Entries are folded into
     * their linked contact, and anything that can't be found right now (an uninstalled app, a
     * contact or shortcut source that is switched off) is skipped without being forgotten.
     */
    fun history(
        stored: List<String>,
        favorites: List<String> = emptyList(),
        showFavorites: Boolean = true,
    ): List<HomeItem> = itemsFor(History.historyPageKeys(stored, links, favorites, showFavorites))

    /** The favorites dock: [stored] keys in dock order, resolved like [history]. */
    fun favorites(stored: List<String>): List<HomeItem> = itemsFor(Favorites.normalize(stored, links))

    private fun itemsFor(keys: List<String>): List<HomeItem> =
        keys.mapNotNull { key ->
            when {
                ItemKeys.isContact(key) -> contact(key)?.let(::contactItem)
                ItemKeys.isShortcut(key) -> shortcut(key)?.let(::ShortcutItem)
                else -> app(key)?.let(::AppItem)
            }
        }

    /** Apps only, for the app drawer: a blank query lists them all. */
    fun appResults(query: String): List<HomeItem> =
        if (query.isBlank()) apps.map(::AppItem) else matchingApps(query).map(::AppItem)

    /**
     * The results for [query]. A blank query shows just the apps. Otherwise apps, then contacts,
     * then shortcuts. Linked shortcuts and linked secondary contacts are hidden (they live on
     * their primary contact's card), and a contact also matches the names of what is linked to it.
     */
    fun results(query: String): List<HomeItem> {
        if (query.isBlank()) return apps.map(::AppItem)
        val out = ArrayList<HomeItem>()
        matchingApps(query).mapTo(out, ::AppItem)
        val visibleContacts = contacts.filter { it.key !in hidden }
        filterByLabel(
            visibleContacts, query, { it.name },
            { c -> links.childrenOf(c.key).mapNotNull(::labelOf) },
        ).mapTo(out) { contactItem(it) }
        filterByLabel(shortcuts.filter { it.key !in hidden }, query, { it.label }).mapTo(out, ::ShortcutItem)
        return out
    }
}
