package com.psyberition.indexium.update

import android.content.Context

/** GitHub flavor: one process-wide update checker. */
object Updaters {
    @Volatile
    private var instance: GithubUpdater? = null

    fun get(context: Context): AppUpdater = instance ?: synchronized(this) {
        instance ?: GithubUpdater(context.applicationContext).also { instance = it }
    }
}
