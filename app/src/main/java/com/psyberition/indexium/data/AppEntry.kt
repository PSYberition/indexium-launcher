package com.psyberition.indexium.data

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.runtime.Immutable

/**
 * One launchable app activity, possibly from a secondary profile (e.g. work profile).
 * [key] uniquely identifies the entry across profiles and is stable across reloads,
 * so it can be used as a list key and an icon-cache key.
 */
@Immutable
data class AppEntry(
    val label: String,
    val componentName: ComponentName,
    val user: UserHandle,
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
