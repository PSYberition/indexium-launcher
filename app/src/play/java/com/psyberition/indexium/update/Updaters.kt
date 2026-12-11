package com.psyberition.indexium.update

import android.content.Context
import androidx.compose.runtime.Composable
import com.psyberition.indexium.ui.SettingEntry

/** Play flavor: updates come from the Play Store, so there is nothing to do here. */
object Updaters {
    @Suppress("UNUSED_PARAMETER")
    fun get(context: Context): AppUpdater = NoOpUpdater
}

private object NoOpUpdater : AppUpdater {
    override fun onResume() = Unit

    @Composable
    override fun settingRows(): List<SettingEntry> = emptyList()

    override fun onSettingClick(id: String): Boolean = false

    @Composable
    override fun Prompt() = Unit
}
