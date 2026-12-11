package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAppsTest {
    private fun app(pkg: String, label: String) =
        SearchApp(pkg, label, SearchLaunch.IntentAction("android.intent.action.SEARCH", "$pkg.Search"))

    private val google = app(SearchApps.GOOGLE_APP_PACKAGE, "Google")
    private val maps = app("com.google.android.apps.maps", "Maps")
    private val spotify = app("com.spotify.music", "Spotify")
    private val youtube = app("com.google.android.youtube", "YouTube")

    @Test fun keepsUnreservedCharactersAndEncodesReservedOnes() {
        assertEquals("aZ09-._~", encodeQueryComponent("aZ09-._~"))
        assertEquals("hello%20world", encodeQueryComponent("hello world"))
        assertEquals("a%2Bb%26c%3Dd%23e%2Ff%3Fg", encodeQueryComponent("a+b&c=d#e/f?g"))
        assertEquals("caf%C3%A9", encodeQueryComponent("café"))
    }

    @Test fun mergeDeduplicatesByPackageKeepingTheFirstSource() {
        val declared = app("com.spotify.music", "Spotify")
        val deepLink = SearchApp("com.spotify.music", "Spotify", SearchLaunch.DeepLink("spotify:search:{q}"))
        val merged = SearchApps.merge(listOf(declared, deepLink), ownPackage = "com.psyberition.indexium")
        assertEquals(1, merged.size)
        assertEquals(declared.launch, merged.single().launch)
    }

    @Test fun mergeExcludesIndexiumAndPutsGoogleFirstThenSortsByLabel() {
        val merged = SearchApps.merge(
            listOf(youtube, app("com.psyberition.indexium", "Indexium Launcher"), spotify, maps, google),
            ownPackage = "com.psyberition.indexium",
        )
        assertEquals(listOf("Google", "Maps", "Spotify", "YouTube"), merged.map { it.label })
    }

    @Test fun defaultIsTheSavedAppWhileItIsAvailable() {
        val apps = listOf(google, maps, spotify)
        assertEquals(spotify, SearchApps.defaultApp(apps, "app:com.spotify.music"))
    }

    @Test fun defaultFallsBackToGoogleAppThenFirstAvailable() {
        assertEquals(google, SearchApps.defaultApp(listOf(maps, google), null))
        assertEquals(google, SearchApps.defaultApp(listOf(maps, google), "app:com.uninstalled"))
        assertEquals(maps, SearchApps.defaultApp(listOf(maps, spotify), null))
        assertNull(SearchApps.defaultApp(emptyList(), "app:com.spotify.music"))
    }

    @Test fun oldWebProviderDefaultsMigrateToTheirApp() {
        val apps = listOf(google, maps, youtube)
        assertEquals(youtube, SearchApps.defaultApp(apps, "web:youtube"))
        assertEquals(maps, SearchApps.defaultApp(apps, "web:maps"))
        // The provider's app isn't installed (or has no app, like Wikipedia): Google app.
        assertEquals(google, SearchApps.defaultApp(apps, "web:duckduckgo"))
        assertEquals(google, SearchApps.defaultApp(apps, "web:wikipedia"))
        assertEquals(maps, SearchApps.defaultApp(listOf(maps, spotify), "web:google"))
    }

    @Test fun barPutsTheDefaultFirst() {
        val apps = listOf(google, maps, spotify)
        assertEquals(listOf(spotify, google, maps), SearchApps.defaultFirst(apps, spotify))
        assertEquals(apps, SearchApps.defaultFirst(apps, google))
        assertEquals(apps, SearchApps.defaultFirst(apps, null))
    }

    @Test fun tapOpensTheTopResultWhenThereIsOne() {
        assertEquals(SearchButtonTap.OpenTopResult, searchButtonTap("mail", hasTopResult = true, searchAppWhenEmpty = true))
        assertEquals(SearchButtonTap.OpenTopResult, searchButtonTap("mail", hasTopResult = true, searchAppWhenEmpty = false))
    }

    @Test fun tapUsesTheDefaultSearchAppOnlyWhenAllowedAndNothingMatches() {
        assertEquals(SearchButtonTap.DefaultSearchApp, searchButtonTap("weather", hasTopResult = false, searchAppWhenEmpty = true))
        assertEquals(SearchButtonTap.Nothing, searchButtonTap("weather", hasTopResult = false, searchAppWhenEmpty = false))
    }

    @Test fun tapDoesNothingForABlankQuery() {
        for (blank in listOf("", " ", "   \t")) {
            assertEquals(SearchButtonTap.Nothing, searchButtonTap(blank, hasTopResult = true, searchAppWhenEmpty = true))
            assertEquals(SearchButtonTap.Nothing, searchButtonTap(blank, hasTopResult = false, searchAppWhenEmpty = true))
        }
    }

    @Test fun labelsThatAreBlankOrLookLikePackageNamesAreNotRealNames() {
        val pkg = "com.example.app"
        assertFalse(SearchApps.hasRealName(null, pkg))
        assertFalse(SearchApps.hasRealName("   ", pkg))
        assertFalse(SearchApps.hasRealName("com.example.app", pkg))
        assertFalse(SearchApps.hasRealName("COM.EXAMPLE.APP", pkg))
        assertFalse(SearchApps.hasRealName("com.example.app/.SearchActivity", pkg, ".SearchActivity"))
        assertFalse(SearchApps.hasRealName("com.example.app.SearchActivity", pkg, "com.example.app.SearchActivity"))
        assertFalse(SearchApps.hasRealName("com.example", pkg))
        assertTrue(SearchApps.hasRealName("Example", pkg))
        assertTrue(SearchApps.hasRealName("Booking.com", "com.booking"))
    }

    @Test fun realNameFallsBackFromTheActivityLabelToTheApplicationLabel() {
        val pkg = "com.example.app"
        assertEquals("Example", SearchApps.realName(pkg, ".Search", "Example", "Other"))
        assertEquals("Example", SearchApps.realName(pkg, ".Search", "com.example.app", "Example"))
        assertNull(SearchApps.realName(pkg, ".Search", "com.example.app", null))
    }

    @Test fun mergeDropsTargetsWithoutARealName() {
        val merged = SearchApps.merge(
            listOf(google, app("com.foo.bar", "com.foo.bar"), app("org.baz.qux", "")),
            ownPackage = "com.psyberition.indexium",
        )
        assertEquals(listOf("Google"), merged.map { it.label })
    }

    @Test fun firstSetupEnablesOnlyTheDefaultRolesThatAreAvailable() {
        val available = listOf(
            SearchApps.GOOGLE_APP_PACKAGE, SearchApps.YOUTUBE_PACKAGE, SearchApps.PLAY_STORE_PACKAGE,
            "org.mozilla.firefox", "com.spotify.music", "com.google.android.apps.maps",
        )
        assertEquals(
            setOf(
                "org.mozilla.firefox", "com.spotify.music", SearchApps.GOOGLE_APP_PACKAGE,
                SearchApps.YOUTUBE_PACKAGE, SearchApps.PLAY_STORE_PACKAGE,
            ),
            SearchApps.defaultEnabled(available, defaultBrowser = "org.mozilla.firefox", defaultMusic = "com.spotify.music"),
        )
        // No default browser or music app, and no Google app: YouTube and Play Store only.
        assertEquals(
            setOf(SearchApps.YOUTUBE_PACKAGE, SearchApps.PLAY_STORE_PACKAGE),
            SearchApps.defaultEnabled(available - SearchApps.GOOGLE_APP_PACKAGE, defaultBrowser = null, defaultMusic = null),
        )
        // A default browser that isn't a search target isn't added.
        assertFalse("com.other.browser" in SearchApps.defaultEnabled(available, "com.other.browser", null))
    }

    @Test fun newlyInstalledSearchAppsStayOff() {
        val stored = SearchApps.defaultEnabled(listOf(SearchApps.YOUTUBE_PACKAGE), null, null)
        val later = listOf(youtube, spotify, maps)
        assertEquals(listOf(youtube), SearchApps.enabledOnly(later, stored))
    }

    @Test fun disablingTheDefaultFallsBackToGoogleThenTheFirstEnabledApp() {
        val enabled = setOf(SearchApps.GOOGLE_APP_PACKAGE, "com.google.android.apps.maps")
        val shown = SearchApps.enabledOnly(listOf(google, maps, spotify), enabled)
        assertEquals(google, SearchApps.defaultApp(shown, "app:com.spotify.music"))
        val noGoogle = SearchApps.enabledOnly(listOf(google, maps, spotify), setOf("com.google.android.apps.maps"))
        assertEquals(maps, SearchApps.defaultApp(noGoogle, "app:com.spotify.music"))
        assertNull(SearchApps.defaultApp(SearchApps.enabledOnly(listOf(google, maps), emptySet()), null))
    }

    @Test fun resolverAndChooserResultsAreNotRealDefaults() {
        assertNull(SearchApps.realHandler(null))
        assertNull(SearchApps.realHandler(SearchApps.Resolved("android", "com.android.internal.app.ResolverActivity")))
        assertNull(SearchApps.realHandler(SearchApps.Resolved("com.android.intentresolver", "com.android.intentresolver.ResolverActivity")))
        assertNull(SearchApps.realHandler(SearchApps.Resolved("com.example.browser", "com.android.internal.app.ChooserActivity")))
        assertEquals("org.mozilla.firefox", SearchApps.realHandler(SearchApps.Resolved("org.mozilla.firefox", "org.mozilla.gecko.BrowserApp")))
    }

    @Test fun musicFallsBackToAKnownMusicAppWhenTheResolverReturnsTheChooserOrNothing() {
        val available = listOf(SearchApps.GOOGLE_APP_PACKAGE, SearchApps.YOUTUBE_PACKAGE, "com.spotify.music")
        val chooser = SearchApps.Resolved("android", "com.android.internal.app.ResolverActivity")
        assertEquals("com.spotify.music", SearchApps.pickDefaultMusic(chooser, available))
        assertEquals("com.spotify.music", SearchApps.pickDefaultMusic(null, available))
        // Known-music order: Spotify before YouTube Music.
        assertEquals(
            "com.spotify.music",
            SearchApps.pickDefaultMusic(null, listOf("com.google.android.apps.youtube.music", "com.spotify.music")),
        )
        // A real resolved default that is a search target wins over the known list.
        val tidal = SearchApps.Resolved("com.aspiro.tidal", "com.aspiro.tidal.MainActivity")
        assertEquals("com.aspiro.tidal", SearchApps.pickDefaultMusic(tidal, available + "com.aspiro.tidal"))
        // A resolved default that isn't a search target doesn't count.
        assertEquals("com.spotify.music", SearchApps.pickDefaultMusic(tidal, available))
        // Nothing musical among the search targets.
        assertNull(SearchApps.pickDefaultMusic(chooser, listOf(SearchApps.GOOGLE_APP_PACKAGE)))
    }

    @Test fun migrationTurnsOnOnlyTheDefaultMusicApp() {
        val stored = setOf(SearchApps.GOOGLE_APP_PACKAGE, SearchApps.YOUTUBE_PACKAGE, SearchApps.PLAY_STORE_PACKAGE)
        assertEquals(stored + "com.spotify.music", SearchApps.withDefaultMusicEnabled(stored, "com.spotify.music"))
        // Already on: unchanged. No music app: unchanged. First setup not done: stays null.
        val withSpotify = stored + "com.spotify.music"
        assertEquals(withSpotify, SearchApps.withDefaultMusicEnabled(withSpotify, "com.spotify.music"))
        assertEquals(stored, SearchApps.withDefaultMusicEnabled(stored, null))
        assertNull(SearchApps.withDefaultMusicEnabled(null, "com.spotify.music"))
    }

    @Test fun iconLookupUsesTheLauncherComponentNotTheSearchActivity() {
        val launcher = "com.spotify.music.MainActivity"
        assertEquals(listOf(launcher), SearchApps.iconLookupClasses(listOf(launcher)))
        assertEquals(listOf(launcher), SearchApps.iconLookupClasses(listOf(launcher), launcher))
        assertEquals(listOf("a.Launcher", "b.Launch"), SearchApps.iconLookupClasses(listOf("a.Launcher"), "b.Launch"))
        assertTrue(SearchApps.iconLookupClasses(emptyList()).isEmpty())
    }

    // Search apps bar long-press menu (0.7.4)
    @Test fun removeFromSearchTurnsTheAppOffAndKeepsTheOthers() {
        val enabled = setOf(google.packageName, maps.packageName, spotify.packageName)
        assertEquals(setOf(google.packageName, spotify.packageName), SearchApps.withoutSearchApp(enabled, maps.packageName))
        assertEquals(enabled, SearchApps.withoutSearchApp(enabled, "com.not.enabled"))
    }

    @Test fun removingTheDefaultFallsBackToGoogleThenTheFirstEnabledApp() {
        val all = listOf(google, maps, spotify)
        val enabled = setOf(google.packageName, maps.packageName, spotify.packageName)
        val afterSpotify = SearchApps.withoutSearchApp(enabled, spotify.packageName)
        assertEquals(google, SearchApps.defaultApp(SearchApps.enabledOnly(all, afterSpotify), spotify.key))
        val afterGoogle = SearchApps.withoutSearchApp(afterSpotify, google.packageName)
        assertEquals(maps, SearchApps.defaultApp(SearchApps.enabledOnly(all, afterGoogle), google.key))
    }

    @Test fun setAsDefaultMovesTheAppToTheFrontOfTheBar() {
        val all = listOf(google, maps, spotify)
        val enabled = SearchApps.enabledOnly(all, setOf(google.packageName, maps.packageName, spotify.packageName))
        val default = SearchApps.defaultApp(enabled, spotify.key)
        assertEquals(spotify, default)
        assertEquals(listOf(spotify, google, maps), SearchApps.defaultFirst(enabled, default))
    }

    private fun pkgs(list: List<SearchApp>) = list.map { it.packageName }
    private val a = app("a", "A")
    private val b = app("b", "B")
    private val c = app("c", "C")
    private val d = app("d", "D")

    @Test fun equalCountsKeepSharedAppsInTheirFavoritesSlot() {
        // favorites [c, x, a], search apps [a, b, c]: c stays in slot 0, a in slot 2, b fills the gap.
        val result = SearchApps.alignToFavorites(listOf(a, b, c), listOf("c", null, "a"))
        assertEquals(listOf("c", "b", "a"), pkgs(result))
    }

    @Test fun equalCountsFillFreeSlotsInTheGivenOrder() {
        val result = SearchApps.alignToFavorites(listOf(a, b, c, d), listOf(null, "d", null, "a"))
        assertEquals(listOf("b", "d", "c", "a"), pkgs(result))
    }

    @Test fun differentCountsPutSharedAppsFirstInFavoritesOrder() {
        val result = SearchApps.alignToFavorites(listOf(a, b, c, d), listOf("c", "x", "a"))
        assertEquals(listOf("c", "a", "b", "d"), pkgs(result))
    }

    @Test fun noSharedAppsLeavesTheOrderAlone() {
        assertEquals(listOf(a, b), SearchApps.alignToFavorites(listOf(a, b), listOf("x", null)))
        assertEquals(listOf(a, b), SearchApps.alignToFavorites(listOf(a, b), emptyList()))
    }

    @Test fun equalCountsWithEverythingSharedFollowFavoritesOrder() {
        val result = SearchApps.alignToFavorites(listOf(a, b, c), listOf("b", "c", "a"))
        assertEquals(listOf("b", "c", "a"), pkgs(result))
    }
}
