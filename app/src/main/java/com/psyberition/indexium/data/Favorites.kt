package com.psyberition.indexium.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * The rules of the favorites dock, as plain functions over a list of link keys (see [ItemKeys]) in
 * dock order, left to right. Nothing here touches the platform, so it is unit tested.
 */
object Favorites {
    private const val MIN_CAPACITY = 3
    private const val MAX_CAPACITY = 6

    /**
     * How many favorites fit the dock on a screen [widthDp] wide: each takes its icon plus some
     * padding and a gap, inside the grid's side margins. Roughly 5 or 6 on a phone, fewer with large icons.
     */
    fun capacity(
        widthDp: Float,
        iconDp: Float,
        sideMarginDp: Float = 12f,
        gapDp: Float = 6f,
        itemPaddingDp: Float = 8f,
    ): Int {
        val perItem = iconDp + itemPaddingDp * 2 + gapDp
        return ((widthDp - sideMarginDp * 2 + gapDp) / perItem).toInt().coerceIn(MIN_CAPACITY, MAX_CAPACITY)
    }

    /** [favorites] with each key as its canonical key (links may have changed since), no duplicates, same order. */
    fun normalize(favorites: List<String>, links: LinkState): List<String> =
        History.visibleKeys(favorites, links)

    /** [favorites] with [key] added at the end (as its canonical key); unchanged if it is already there. */
    fun add(favorites: List<String>, key: String, links: LinkState): List<String> {
        val canonical = History.canonicalKey(key, links)
        val current = normalize(favorites, links)
        return if (canonical in current) current else current + canonical
    }

    /** [favorites] without [key] or anything that counts as it now. */
    fun remove(favorites: List<String>, key: String, links: LinkState): List<String> {
        val canonical = History.canonicalKey(key, links)
        return normalize(favorites, links).filter { it != canonical }
    }

    /** [favorites] with the positions of [a] and [b] exchanged; unchanged if either is missing. */
    fun swap(favorites: List<String>, a: String, b: String): List<String> {
        val i = favorites.indexOf(a)
        val j = favorites.indexOf(b)
        if (i < 0 || j < 0) return favorites
        return favorites.toMutableList().also { it[i] = b; it[j] = a }
    }

    fun encode(favorites: List<String>): String = favorites.joinToString("\n")

    fun decode(text: String?): List<String> =
        text.orEmpty().split('\n').filter { it.isNotBlank() }.distinct()
}

/** The persisted favorites, in dock order. Small, so it is read straight away. */
class FavoritesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("indexium", Context.MODE_PRIVATE)
    private val _entries = MutableStateFlow(Favorites.decode(prefs.getString(PREF_FAVORITES, null)))

    /** Stored keys in dock order. Turn them into cards with [com.psyberition.indexium.ui.Directory.favorites]. */
    val entries: StateFlow<List<String>> = _entries

    fun change(transform: (List<String>) -> List<String>) {
        _entries.update(transform)
        // apply() updates memory at once and writes the file on its own thread.
        prefs.edit().putString(PREF_FAVORITES, Favorites.encode(_entries.value)).apply()
    }

    private companion object {
        const val PREF_FAVORITES = "favorites"
    }
}
