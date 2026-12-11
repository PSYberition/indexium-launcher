package com.psyberition.indexium

import com.psyberition.indexium.data.IconStyle
import com.psyberition.indexium.ui.AppInfo
import com.psyberition.indexium.ui.SettingId
import com.psyberition.indexium.ui.SettingKind
import com.psyberition.indexium.ui.buildSettingEntries
import com.psyberition.indexium.ui.filterSettings
import com.psyberition.indexium.ui.infoButtonOnLeft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsLayoutTest {
    private val app = AppInfo("Indexium Launcher", "0.9.2", 24, "com.psyberition.indexium")
    private fun entries() = buildSettingEntries(isDefaultLauncher = true, iconPackLabel = "System icons", style = IconStyle(), app = app)

    @Test fun infoButtonIsAlwaysOppositeTheGlyphOrSwitch() {
        // Right column / full-width right-handed cards: glyph right, info left.
        assertTrue(infoButtonOnLeft(glyphOnRight = true))
        // Left column / full-width left-handed cards: glyph left, info right.
        assertFalse(infoButtonOnLeft(glyphOnRight = false))
    }

    @Test fun systemSectionIsAtTheTopInTheRequestedOrder() {
        val ids = entries().map { it.id }
        // Bottom-up list: the last entries are shown at the top.
        assertEquals(
            listOf(SettingId.About, SettingId.ReplayTutorial, SettingId.FactoryReset, SettingId.Reload, SettingId.DefaultLauncher, "header_system"),
            ids.takeLast(6),
        )
        // Default launcher and reload were moved out of General.
        assertFalse(ids.take(4).contains(SettingId.DefaultLauncher))
        assertFalse(ids.take(4).contains(SettingId.Reload))
        assertEquals(1, ids.count { it == SettingId.Reload })
        assertEquals("Reload app", entries().first { it.id == SettingId.Reload }.title)
    }

    @Test fun launcherDefaultsSitJustBelowSystem() {
        val ids = entries().map { it.id }
        val system = ids.indexOf("header_system")
        // On screen, top to bottom: System rows, then the Launcher defaults header, Call, Message.
        val before = ids.subList(0, system + 1).takeLast(1)
        assertEquals(listOf("header_system"), before)
        val i = ids.indexOf(SettingId.DefaultMessage)
        assertEquals(listOf(SettingId.DefaultMessage, SettingId.DefaultCall, "header_launcher_defaults"), ids.subList(i, i + 3))
        assertEquals(i + 3, ids.indexOf(SettingId.About))
        assertTrue(filterSettings(entries(), "launcher defaults").any { it.id == SettingId.DefaultCall })
        assertEquals("Ask when there's a choice", entries().first { it.id == SettingId.DefaultCall }.subtitle)
    }

    @Test fun maxHistoryShowsTheFitAmountUntilANumberIsSet() {
        fun subtitle(max: Int?, fit: Int?) =
            buildSettingEntries(true, "System icons", IconStyle(), app, historyMax = max, historyFit = fit)
                .first { it.id == SettingId.HistoryMax }.subtitle
        assertEquals("Fit to screen (12)", subtitle(null, 12))
        assertEquals("Fit to screen", subtitle(null, null))
        assertEquals("30", subtitle(30, 12))
    }

    @Test fun settingsSearchFindsTheSystemRows() {
        val all = entries()
        assertTrue(filterSettings(all, "factory reset").any { it.id == SettingId.FactoryReset })
        assertTrue(filterSettings(all, "restart").any { it.id == SettingId.Reload })
        assertTrue(filterSettings(all, "system").map { it.id }.containsAll(listOf(SettingId.Reload, SettingId.FactoryReset, SettingId.DefaultLauncher, SettingId.About, SettingId.ReplayTutorial)))
        assertTrue(filterSettings(all, "tutorial").any { it.id == SettingId.ReplayTutorial })
        assertTrue(all.filter { it.id in listOf(SettingId.Reload, SettingId.FactoryReset) }.all { it.description != null && it.kind == SettingKind.Action })
    }
}
