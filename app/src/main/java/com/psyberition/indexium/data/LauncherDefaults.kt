package com.psyberition.indexium.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The apps chosen with "Always" for the contact card's Call and Message buttons. */
data class LauncherDefaultApps(val call: String? = null, val message: String? = null) {
    fun packageFor(action: ContactAction): String? = when (action) {
        ContactAction.Call -> call
        ContactAction.Message -> message
    }

    fun with(action: ContactAction, packageName: String?): LauncherDefaultApps = when (action) {
        ContactAction.Call -> copy(call = packageName)
        ContactAction.Message -> copy(message = packageName)
    }
}

/**
 * Launcher defaults: one saved app (by package) per [ContactAction], applying to every contact. They
 * live in the "indexium" preferences, so Factory reset clears them like everything else.
 */
class LauncherDefaultsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("indexium", Context.MODE_PRIVATE)

    private val _defaults = MutableStateFlow(
        LauncherDefaultApps(prefs.getString(key(ContactAction.Call), null), prefs.getString(key(ContactAction.Message), null)),
    )
    val defaults: StateFlow<LauncherDefaultApps> = _defaults.asStateFlow()

    /** Saves [packageName] as the default for [action]; null clears it (the chooser shows again). */
    fun set(action: ContactAction, packageName: String?) {
        _defaults.value = _defaults.value.with(action, packageName)
        prefs.edit().apply { if (packageName == null) remove(key(action)) else putString(key(action), packageName) }.apply()
    }

    private companion object {
        fun key(action: ContactAction) = "launcher_default_" + action.id
    }
}
