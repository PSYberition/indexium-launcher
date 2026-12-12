package com.psyberition.indexium.data

/**
 * The user's tags. [declared] are tags that exist on their own (so a new tag can be empty);
 * [byApp] holds each app's tags by [AppEntry.key]. Every change returns a new book.
 */
data class TagBook(
    val declared: List<String> = emptyList(),
    val byApp: Map<String, List<String>> = emptyMap(),
) {
    /** Every tag, alphabetical: the declared ones and any that apps carry. */
    val names: List<String> by lazy { (declared + byApp.values.flatten()).distinct().sorted() }

    fun tagsOf(appKey: String): List<String> = byApp[appKey].orEmpty()

    fun has(appKey: String, tag: String): Boolean = tag in tagsOf(appKey)

    /** How many apps carry [tag]. */
    fun count(tag: String): Int = byApp.values.count { tag in it }

    /** The keys of the apps carrying [tag]. */
    fun appsWith(tag: String): Set<String> = byApp.filterValues { tag in it }.keys

    /** Adds the empty tag [typed]; null if it is blank or already exists. */
    fun create(typed: String): TagBook? {
        val tag = cleanTag(typed) ?: return null
        return if (tag in names) null else copy(declared = declared + tag)
    }

    /** Renames [old] to [typed] everywhere; null if [old] is unknown, [typed] is blank, or another tag has that name. */
    fun rename(old: String, typed: String): TagBook? {
        val tag = cleanTag(typed) ?: return null
        if (old !in names) return null
        if (tag == old) return this
        if (tag in names) return null
        return copy(
            declared = declared.map { if (it == old) tag else it }.distinct(),
            byApp = byApp.mapValues { (_, tags) -> tags.map { if (it == old) tag else it }.distinct() },
        )
    }

    /** Removes [tag] from the list and from every app. */
    fun delete(tag: String): TagBook = copy(
        declared = declared - tag,
        byApp = byApp.mapValues { (_, tags) -> tags - tag }.filterValues { it.isNotEmpty() },
    )

    /** Adds [tag] to the app if it isn't on it, otherwise removes it. */
    fun toggle(appKey: String, tag: String): TagBook {
        val tags = tagsOf(appKey)
        return withAppTags(appKey, if (tag in tags) tags - tag else tags + tag)
    }

    /** Replaces the tags of one app (cleaned). Tags it gains become tags of their own, kept even if later removed from every app. */
    fun withAppTags(appKey: String, tags: List<String>): TagBook {
        val clean = cleanTags(tags)
        return copy(
            declared = (declared + clean).distinct(),
            byApp = if (clean.isEmpty()) byApp - appKey else byApp + (appKey to clean),
        )
    }

    companion object {
        /** Reads a book back from stored text: [apps] by app key and the [names] text. */
        fun load(apps: Map<String, String>, names: String?): TagBook = TagBook(
            declared = decodeTags(names),
            byApp = apps.mapValues { decodeTags(it.value) }.filterValues { it.isNotEmpty() },
        )
    }
}
