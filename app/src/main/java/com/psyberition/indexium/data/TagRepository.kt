package com.psyberition.indexium.data

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the tags are kept: text values by key. A null value removes the key. */
interface TagStorage {
    fun all(): Map<String, String>
    fun write(changes: Map<String, String?>)
}

/** [TagStorage] over a SharedPreferences file. */
class PrefsTagStorage(private val prefs: SharedPreferences) : TagStorage {
    override fun all(): Map<String, String> = prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()

    override fun write(changes: Map<String, String?>) {
        if (changes.isEmpty()) return
        prefs.edit().apply { changes.forEach { (k, v) -> if (v == null) remove(k) else putString(k, v) } }.apply()
    }
}

/**
 * The user's tags, saved as they change. Each app's tags are one entry in [appStorage] (as before,
 * so existing tags carry over); the list of tags that exist on their own is one entry in [nameStorage].
 */
class TagRepository(private val appStorage: TagStorage, private val nameStorage: TagStorage) {
    private val state = MutableStateFlow(TagBook.load(appStorage.all(), nameStorage.all()[NAMES_KEY]))
    val book: StateFlow<TagBook> = state.asStateFlow()

    /** Makes the new empty tag [typed]; returns its cleaned name, or null if blank or already there. */
    fun create(typed: String): String? = change { it.create(typed) }?.let { cleanTag(typed) }

    /** Renames [old]; false if the new name is blank or taken. */
    fun rename(old: String, typed: String): Boolean = change { it.rename(old, typed) } != null

    fun delete(tag: String) {
        change { it.delete(tag) }
    }

    /** Adds [tag] to the app, or removes it if it is already there. */
    fun toggle(appKey: String, tag: String) {
        change { it.toggle(appKey, tag) }
    }

    fun setAppTags(appKey: String, tags: List<String>) {
        change { it.withAppTags(appKey, tags) }
    }

    private fun change(edit: (TagBook) -> TagBook?): TagBook? {
        val old = state.value
        val new = edit(old) ?: return null
        if (new == old) return new
        val appChanges = HashMap<String, String?>()
        for (key in old.byApp.keys + new.byApp.keys) {
            val before = old.byApp[key]
            val after = new.byApp[key]
            if (before != after) appChanges[key] = after?.let(::encodeTags)
        }
        appStorage.write(appChanges)
        if (old.declared != new.declared) {
            nameStorage.write(mapOf(NAMES_KEY to if (new.declared.isEmpty()) null else encodeTags(new.declared)))
        }
        state.value = new
        return new
    }

    private companion object {
        const val NAMES_KEY = "names"
    }
}
