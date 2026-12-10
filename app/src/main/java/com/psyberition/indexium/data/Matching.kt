package com.psyberition.indexium.data

/**
 * Filters [items] by a search [query]. Every word of the query must appear (case-insensitive) in
 * the item's [label] or in one of its [extraLabels] (so a contact is found by the name of anything
 * linked to it). Items whose label starts with the first word of the query come first; order
 * is otherwise kept (the lists arrive sorted alphabetically). A blank query returns [items].
 *
 * [tags] are the user's own tags: an item that only matches through a tag (every word found in its
 * names and tags together, but not in its names alone) is listed after all the name matches.
 */
fun <T> filterByLabel(
    items: List<T>,
    query: String,
    label: (T) -> String,
    extraLabels: (T) -> List<String> = { emptyList() },
    tags: (T) -> List<String> = { emptyList() },
): List<T> {
    val words = queryWords(query)
    if (words.isEmpty()) return items
    val prefix = ArrayList<T>()
    val rest = ArrayList<T>()
    val viaTag = ArrayList<T>()
    for (item in items) {
        val own = label(item).lowercase()
        val extra = extraLabels(item)
        val hit = if (extra.isEmpty()) {
            words.all { it in own }
        } else {
            val haystack = (listOf(own) + extra.map { it.lowercase() })
            words.all { w -> haystack.any { w in it } }
        }
        if (!hit) {
            val itemTags = tags(item)
            if (itemTags.isNotEmpty()) {
                val haystack = listOf(own) + extra.map { it.lowercase() } + itemTags.map { it.lowercase() }
                if (words.all { w -> haystack.any { w in it } }) viaTag += item
            }
            continue
        }
        if (own.startsWith(words[0])) prefix += item else rest += item
    }
    return prefix + rest + viaTag
}

internal fun queryWords(query: String): List<String> =
    query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
