package com.psyberition.indexium.data

/**
 * Keys that identify things that can be linked. They are plain strings so links can be stored and
 * compared without holding on to platform objects.
 */
object ItemKeys {
    const val CONTACT = "contact:"
    const val SHORTCUT = "shortcut:"
    const val CUSTOM = "custom:"
    const val APP = "app:"

    fun contact(lookupKey: String) = CONTACT + lookupKey
    fun custom(id: String) = CUSTOM + id
    fun isContact(key: String) = key.startsWith(CONTACT)
    fun isShortcut(key: String) = key.startsWith(SHORTCUT)
    fun isCustom(key: String) = key.startsWith(CUSTOM)
}

/** A user-made link: a label plus a URL or deep link and/or an app to open it with. */
data class CustomLink(
    val id: String,
    val label: String,
    val url: String = "",
    val openWithPackage: String? = null,
)

/**
 * All links, as an immutable value. A contact is the *primary* of its links; everything linked
 * to it (an app shortcut, another contact, a whole app, a custom link) is a *child*. A child
 * belongs to at most one primary. Children are merged into their primary: they are hidden from
 * search results until unlinked (apps are the exception, see [hiddenKeys]).
 */
data class LinkState(
    /** primary key -> child keys, in the order they were linked. */
    val links: Map<String, List<String>> = emptyMap(),
    /** primary key -> the child whose icon is the contact's picture (absent = the contact's photo). */
    val photoChoice: Map<String, String> = emptyMap(),
    /** custom link id -> link. */
    val custom: Map<String, CustomLink> = emptyMap(),
    /**
     * Shortcut keys that automatic linking must leave alone: the ones it linked itself and the ones
     * the user unlinked, so an unlink sticks.
     */
    val autoSkip: Set<String> = emptySet(),
) {
    fun childrenOf(primary: String): List<String> = links[primary].orEmpty()

    fun primaryOf(child: String): String? = links.entries.firstOrNull { child in it.value }?.key

    fun isLinked(key: String): Boolean = primaryOf(key) != null || links[key].orEmpty().isNotEmpty()

    /**
     * Keys to leave out of search results: every linked child except whole apps, which always stay
     * in the app list.
     */
    fun hiddenKeys(): Set<String> =
        links.values.flatten().filterNot { it.startsWith(ItemKeys.APP) }.toSet()

    /**
     * Links [child] under [primary]. If [primary] is itself a child, the link goes to its own primary,
     * so there are no chains. [child]'s own children move along with it. Linking something to itself,
     * or a contact under its own child, does nothing.
     */
    fun link(primary: String, child: String): LinkState {
        val root = primaryOf(primary) ?: primary
        if (root == child) return this
        val moved = listOf(child) + childrenOf(child)
        val next = LinkedHashMap<String, List<String>>()
        for ((p, kids) in links) {
            if (p == child) continue
            val kept = kids.filterNot { it in moved }
            if (kept.isNotEmpty()) next[p] = kept
        }
        next[root] = (next[root].orEmpty() + moved).distinct()
        return copy(links = next, photoChoice = photoChoice.filterKeys { it != child }.cleaned(next))
    }

    /** Detaches [child] from its primary; it shows up in search again right away. */
    fun unlink(child: String): LinkState {
        val primary = primaryOf(child) ?: return this
        val next = LinkedHashMap(links)
        val kept = childrenOf(primary).filterNot { it == child }
        if (kept.isEmpty()) next.remove(primary) else next[primary] = kept
        return copy(links = next, photoChoice = photoChoice.cleaned(next), autoSkip = autoSkip.withShortcuts(listOf(child)))
            .dropUnusedCustom()
    }

    /**
     * Links each shortcut of [pairs] (contact key to shortcut key) the way automatic linking does,
     * and remembers it in [autoSkip] so it is never linked again after an unlink.
     */
    fun withAutoLinks(pairs: List<Pair<String, String>>): LinkState =
        pairs.fold(this) { state, (contact, shortcut) -> state.link(contact, shortcut) }
            .let { it.copy(autoSkip = it.autoSkip + pairs.map { p -> p.second }) }

    /** Detaches everything linked under [primary]. */
    fun unlinkAll(primary: String): LinkState {
        val next = LinkedHashMap(links)
        next.remove(primary)
        return copy(
            links = next,
            photoChoice = photoChoice.cleaned(next),
            autoSkip = autoSkip.withShortcuts(childrenOf(primary)),
        ).dropUnusedCustom()
    }

    /** Picks which child's icon [primary] shows ([child] null = the contact's own photo). */
    fun withPhotoChoice(primary: String, child: String?): LinkState =
        if (child == null) copy(photoChoice = photoChoice - primary)
        else if (child in childrenOf(primary)) copy(photoChoice = photoChoice + (primary to child))
        else this

    fun withCustom(link: CustomLink): LinkState = copy(custom = custom + (link.id to link))

    private fun Set<String>.withShortcuts(keys: List<String>): Set<String> = this + keys.filter(ItemKeys::isShortcut)

    private fun Map<String, String>.cleaned(links: Map<String, List<String>>): Map<String, String> =
        filter { (primary, child) -> child in links[primary].orEmpty() }

    private fun dropUnusedCustom(): LinkState {
        val used = links.values.flatten().toSet()
        val keep = custom.filterKeys { ItemKeys.custom(it) in used }
        return if (keep.size == custom.size) this else copy(custom = keep)
    }
}

/**
 * Whether [candidate] looks like the same person or thing as [name]: they share a whole word of
 * two or more letters (case and punctuation ignored), or one contains the other.
 */
fun isSuggestedMatch(name: String, candidate: String): Boolean {
    val a = normalizeName(name)
    val b = normalizeName(candidate)
    if (a.isEmpty() || b.isEmpty()) return false
    if (a == b) return true
    if (a.length >= 3 && b.contains(a)) return true
    if (b.length >= 3 && a.contains(b)) return true
    val wordsA = a.split(' ').filter { it.length >= 2 }.toSet()
    return b.split(' ').any { it.length >= 2 && it in wordsA }
}

private fun normalizeName(s: String): String =
    s.lowercase().map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")
        .split(' ').filter { it.isNotEmpty() }.joinToString(" ")
