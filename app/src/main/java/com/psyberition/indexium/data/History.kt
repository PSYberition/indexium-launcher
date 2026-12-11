package com.psyberition.indexium.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The rules of the launch history, as plain functions over a list of link keys (see [ItemKeys]),
 * most recent first. Contacts, shortcuts and apps are all stored by key; nothing here touches the
 * platform, so it is unit tested.
 */
object History {
    /** The history keeps this many entries; older ones fall off the end. */
    const val MAX_ENTRIES = 100

    /**
     * What a typed "Max history" means: a whole number from 1 up to [MAX_ENTRIES] (the most the
     * history stores), or null when the text isn't one.
     */
    fun parseLimit(text: String): Int? =
        text.trim().takeIf { it.isNotEmpty() && it.length <= 4 && it.all(Char::isDigit) }
            ?.toInt()?.takeIf { it in 1..MAX_ENTRIES }

    /**
     * How many cards of [cardDp] (with [spacingDp] between them) fit in [availableDp] of height, in [columns]
     * columns. At least one row, so the page is never empty on a tiny window.
     */
    fun fitCount(availableDp: Float, cardDp: Float, spacingDp: Float, columns: Int): Int {
        val rows = ((availableDp + spacingDp) / (cardDp + spacingDp)).toInt().coerceAtLeast(1)
        return rows * columns.coerceAtLeast(1)
    }

    /** How many entries the page shows: the chosen maximum, or what [fit]s when none was chosen (null). */
    fun limit(chosenMax: Int?, fit: Int): Int = (chosenMax ?: fit).coerceAtLeast(1)

    /** The page scrolls only when it is allowed to show more entries than [fit]. */
    fun scrolls(limit: Int, fit: Int): Boolean = limit > fit

    /**
     * What a launch of [key] is recorded as: linked shortcuts, secondary contacts and custom links
     * count as the contact they are linked to. Apps always stay themselves (they stay in the app
     * list when linked, see [LinkState.hiddenKeys]).
     */
    fun canonicalKey(key: String, links: LinkState): String =
        if (key.startsWith(ItemKeys.APP)) key else links.primaryOf(key) ?: key

    /** [history] with [key] (as its canonical key) moved to the front, no duplicates, at most [max] long. */
    fun record(history: List<String>, key: String, links: LinkState, max: Int = MAX_ENTRIES): List<String> {
        val canonical = canonicalKey(key, links)
        return (listOf(canonical) + history.filter { canonicalKey(it, links) != canonical }).take(max)
    }

    /** [history] without [key] or anything that counts as it now. */
    fun remove(history: List<String>, key: String, links: LinkState): List<String> {
        val canonical = canonicalKey(key, links)
        return history.filter { canonicalKey(it, links) != canonical }
    }

    /**
     * The keys to show: each entry as its canonical key (links may have changed since it was
     * recorded), first occurrence wins, entries hidden by linking folded into their contact.
     */
    fun visibleKeys(history: List<String>, links: LinkState): List<String> =
        history.map { canonicalKey(it, links) }.distinct()

    /**
     * The keys the History page lists: [visibleKeys], without the [favorites] unless
     * [showFavorites]. Favorites are only hidden from display, never dropped from the stored
     * history, so removing a favorite brings it back where it belongs. Search results are separate
     * and always include favorites.
     */
    fun historyPageKeys(
        history: List<String>,
        links: LinkState,
        favorites: List<String>,
        showFavorites: Boolean,
    ): List<String> {
        val keys = visibleKeys(history, links)
        if (showFavorites) return keys
        val dock = favorites.map { canonicalKey(it, links) }.toSet()
        return keys.filter { it !in dock }
    }

    /**
     * The "Exclude favorites" setting (on by default) as it should be for saved preferences.
     * [excludeSaved] is the 0.6.3+ value, or null if never written. [legacyShowSaved] is the 0.6.2
     * "Show favorites in history" value, which meant the opposite, or null if never written.
     */
    fun resolveExcludeFavorites(excludeSaved: Boolean?, legacyShowSaved: Boolean?): Boolean =
        excludeSaved ?: legacyShowSaved?.let { !it } ?: true

    fun encode(history: List<String>): String = history.joinToString("\n")

    fun decode(text: String?, max: Int = MAX_ENTRIES): List<String> =
        text.orEmpty().split('\n').filter { it.isNotBlank() }.distinct().take(max)
}

/** The persisted launch history. Reads and writes happen off the main thread. */
class HistoryStore(context: Context, private val scope: CoroutineScope) {
    private val prefs = context.applicationContext.getSharedPreferences("indexium", Context.MODE_PRIVATE)
    private val _entries = MutableStateFlow<List<String>>(emptyList())

    /** Stored keys, most recent first. Turn them into cards with [com.psyberition.indexium.ui.Directory.history]. */
    val entries: StateFlow<List<String>> = _entries

    private val _loaded = MutableStateFlow(false)

    /** False until the saved history has been read, so the page doesn't flash its empty state. */
    val loaded: StateFlow<Boolean> = _loaded

    fun start() {
        scope.launch(Dispatchers.IO) {
            val saved = History.decode(prefs.getString(PREF_HISTORY, null))
            synchronized(loadLock) {
                // A launch recorded before the load finished stays in front; a reset meanwhile wins.
                if (!clearedBeforeLoad) {
                    _entries.update { current -> (current + saved).distinct().take(History.MAX_ENTRIES) }
                }
                loadedFromDisk = true
            }
            _loaded.value = true
        }
    }

    private val loadLock = Any()
    private var loadedFromDisk = false
    private var clearedBeforeLoad = false

    /** Empties the history, also when the saved one hasn't been read yet. */
    fun clear() {
        synchronized(loadLock) {
            if (!loadedFromDisk) clearedBeforeLoad = true
            _entries.value = emptyList()
        }
        prefs.edit().remove(PREF_HISTORY).apply()
    }

    fun record(key: String, links: LinkState) = change { History.record(it, key, links) }

    fun remove(key: String, links: LinkState) = change { History.remove(it, key, links) }

    private fun change(transform: (List<String>) -> List<String>) {
        val next = _entries.updateAndGet(transform)
        // apply() updates memory at once and writes the file on its own thread.
        prefs.edit().putString(PREF_HISTORY, History.encode(next)).apply()
    }

    private fun <T> MutableStateFlow<T>.updateAndGet(transform: (T) -> T): T {
        update(transform)
        return value
    }

    private companion object {
        const val PREF_HISTORY = "history"
    }
}
