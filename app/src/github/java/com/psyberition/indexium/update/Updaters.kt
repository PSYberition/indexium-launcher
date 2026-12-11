package com.psyberition.indexium.update

import android.content.Context

/** GitHub flavor: one process-wide updater. */
object Updaters {
    @Volatile
    private var instance: GithubUpdater? = null

    fun get(context: Context): AppUpdater = instance ?: synchronized(this) {
        instance ?: GithubUpdater(context.applicationContext).also { instance = it }
    }

    /** For [InstallResultReceiver], which only needs the updater if it already exists. */
    internal fun peek(): GithubUpdater? = instance
}
