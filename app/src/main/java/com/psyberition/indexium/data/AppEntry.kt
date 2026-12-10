package com.psyberition.indexium.data

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.runtime.Immutable

/**
 * One launchable app activity, possibly from a secondary profile (e.g. work profile).
 * [label] is the name shown everywhere: the user's custom name if there is one, otherwise
 * [originalLabel], the name the app gives itself.
 * [key] uniquely identifies the entry across profiles and is stable across reloads,
 * so it can be used as a list key and an icon-cache key.
 */
@Immutable
data class AppEntry(
    val label: String,
    val componentName: ComponentName,
    val user: UserHandle,
    val originalLabel: String = label,
    /** The user's own tags (never any by default); search matches them like names. */
    val tags: List<String> = emptyList(),
) {
    val key: String = componentName.flattenToString() + "#" + user.hashCode()

    /** Identifies this app in the link system (see [LinkState]). */
    val linkKey: String = ItemKeys.APP + key
}

/** Alphabetical, case-insensitive; ties broken by component so the order is deterministic. */
fun List<AppEntry>.sortedAlphabetically(): List<AppEntry> =
    sortedWith(
        compareBy<AppEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.label }
            .thenBy { it.componentName.flattenToString() }
            .thenBy { it.user.hashCode() }
    )

/** The apps with the custom [names] and [tags] (by [AppEntry.key]) applied, sorted by the name shown. */
fun List<AppEntry>.withCustomizations(names: Map<String, String>, tags: Map<String, List<String>>): List<AppEntry> =
    (if (names.isEmpty() && tags.isEmpty()) this else map { e ->
        val label = names[e.key] ?: e.label
        val own = tags[e.key].orEmpty()
        if (label == e.label && own.isEmpty()) e else e.copy(label = label, tags = own)
    }).sortedAlphabetically()

/** What a typed tag is stored as: lower case, whitespace tidied, no commas; null if nothing is left. */
fun cleanTag(typed: String): String? =
    typed.replace(',', ' ').trim().replace(Regex("\\s+"), " ").lowercase().take(MAX_TAG_LENGTH).trim().ifEmpty { null }

const val MAX_TAG_LENGTH = 24

/** [tags] cleaned and without duplicates, in order. */
fun cleanTags(tags: List<String>): List<String> = tags.mapNotNull(::cleanTag).distinct()

fun encodeTags(tags: List<String>): String = tags.joinToString("\n")

fun decodeTags(text: String?): List<String> = cleanTags(text.orEmpty().split('\n'))

/** What a typed app name is stored as: whitespace tidied, or null (use the original) if blank or unchanged. */
fun cleanAppName(typed: String, original: String): String? {
    val name = typed.trim().replace(Regex("\\s+"), " ")
    return name.takeIf { it.isNotEmpty() && it != original }
}
