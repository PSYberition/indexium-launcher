package com.psyberition.indexium.update

import androidx.compose.runtime.Composable
import com.psyberition.indexium.ui.SettingEntry

/**
 * The only thing shared code knows about app updates. The GitHub flavor implements it with a real
 * updater (src/github); the Play flavor ships a no-op (src/play), so no updater code, permission or
 * UI exists in a Play build. Each flavor provides its own `Updaters` object that returns the instance.
 */
interface AppUpdater {
    /** Called whenever the launcher comes to the foreground; may start a throttled background check. */
    fun onResume()

    /** Extra Settings rows for this build (empty when updates aren't supported). */
    @Composable
    fun settingRows(): List<SettingEntry>

    /** Handles a tap on one of [settingRows]; returns false when [id] isn't one of them. */
    fun onSettingClick(id: String): Boolean

    /** Overlay shown on top of the launcher (the update prompt); draws nothing when idle. */
    @Composable
    fun Prompt()
}
