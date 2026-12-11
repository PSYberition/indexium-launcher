package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryTest {
    private val alex = "contact:alex"
    private val alexDm = "shortcut:discord/dm-alex"
    private val alexAlt = "contact:alex2"
    private val discord = "app:com.discord/.Main#0"
    private val mail = "app:com.mail/.Main#0"
    private val none = LinkState()

    @Test fun recordPutsNewestFirst() {
        val h = History.record(History.record(emptyList(), discord, none), mail, none)
        assertEquals(listOf(mail, discord), h)
    }

    @Test fun relaunchMovesToFrontWithoutDuplicating() {
        val h = listOf(mail, alex, discord)
        assertEquals(listOf(discord, mail, alex), History.record(h, discord, none))
    }

    @Test fun capDropsTheOldest() {
        var h = emptyList<String>()
        for (i in 1..(History.MAX_ENTRIES + 10)) h = History.record(h, "app:p$i/.A#0", none)
        assertEquals(History.MAX_ENTRIES, h.size)
        assertEquals("app:p${History.MAX_ENTRIES + 10}/.A#0", h.first())
        assertEquals("app:p11/.A#0", h.last())
    }

    @Test fun smallCapIsHonoured() {
        assertEquals(listOf("c", "b"), History.record(listOf("b", "a"), "c", none, max = 2))
    }

    @Test fun linkedShortcutIsRecordedAsItsContact() {
        val links = LinkState().link(alex, alexDm)
        assertEquals(listOf(alex), History.record(emptyList(), alexDm, links))
    }

    @Test fun launchingAChildReplacesTheContactsEarlierEntry() {
        val links = LinkState().link(alex, alexDm)
        val h = History.record(listOf(mail, alex), alexDm, links)
        assertEquals(listOf(alex, mail), h)
    }

    @Test fun linkedAppsStayApps() {
        val links = LinkState().link(alex, discord)
        assertEquals(listOf(discord), History.record(emptyList(), discord, links))
    }

    @Test fun linkingLaterFoldsOldEntriesIntoTheContact() {
        // alexDm was launched before it got linked; alex was launched after.
        val stored = listOf(alex, mail, alexDm)
        val links = LinkState().link(alex, alexDm)
        assertEquals(listOf(alex, mail), History.visibleKeys(stored, links))
    }

    @Test fun secondaryContactCountsAsPrimary() {
        val links = LinkState().link(alex, alexAlt)
        assertEquals(listOf(alex), History.visibleKeys(listOf(alexAlt, alex), links))
    }

    @Test fun removeDropsTheEntryAndAnythingFoldedIntoIt() {
        val links = LinkState().link(alex, alexDm)
        val stored = listOf(mail, alexDm, discord, alex)
        assertEquals(listOf(mail, discord), History.remove(stored, alex, links))
    }

    @Test fun removeUnknownKeyChangesNothing() {
        assertEquals(listOf(mail), History.remove(listOf(mail), discord, none))
    }

    @Test fun encodeDecodeRoundTrips() {
        val h = listOf(mail, alex, alexDm)
        assertEquals(h, History.decode(History.encode(h)))
    }

    @Test fun decodeIgnoresBlanksDuplicatesAndExcess() {
        assertEquals(listOf("a", "b"), History.decode("a\n\nb\na\n"))
        assertEquals(emptyList<String>(), History.decode(null))
        assertEquals(listOf("a"), History.decode("a\nb", max = 1))
    }

    @Test fun favoritesAreHiddenFromTheHistoryPageByDefault() {
        val stored = listOf(mail, discord, alex)
        assertEquals(listOf(mail, alex), History.historyPageKeys(stored, none, listOf(discord), showFavorites = false))
    }

    @Test fun showFavoritesKeepsFavoritesInTheHistoryPage() {
        val stored = listOf(mail, discord, alex)
        assertEquals(listOf(mail, discord, alex), History.historyPageKeys(stored, none, listOf(discord), showFavorites = true))
    }

    @Test fun removingAFavoriteBringsItBackToItsPlaceInHistory() {
        val stored = listOf(mail, discord, alex)
        // discord is still stored; once it leaves the dock it shows again between mail and alex.
        assertEquals(listOf(mail, discord, alex), History.historyPageKeys(stored, none, emptyList(), showFavorites = false))
    }

    @Test fun linkedFavoriteHidesItsContactFromTheHistoryPage() {
        val links = LinkState().link(alex, alexDm)
        val stored = listOf(alexDm, mail)
        assertEquals(listOf(mail), History.historyPageKeys(stored, links, listOf(alex), showFavorites = false))
    }

    @Test fun excludeFavoritesDefaultsToOn() {
        assertEquals(true, History.resolveExcludeFavorites(excludeSaved = null, legacyShowSaved = null))
    }

    @Test fun legacyShowFavoritesOnBecomesExcludeOff() {
        // 0.6.2 user turned "Show favorites in history" on, so favorites stay listed.
        assertEquals(false, History.resolveExcludeFavorites(excludeSaved = null, legacyShowSaved = true))
    }

    @Test fun legacyShowFavoritesOffBecomesExcludeOn() {
        assertEquals(true, History.resolveExcludeFavorites(excludeSaved = null, legacyShowSaved = false))
    }

    @Test fun savedExcludeFavoritesWinsOverLegacy() {
        assertEquals(false, History.resolveExcludeFavorites(excludeSaved = false, legacyShowSaved = false))
        assertEquals(true, History.resolveExcludeFavorites(excludeSaved = true, legacyShowSaved = true))
    }
}
