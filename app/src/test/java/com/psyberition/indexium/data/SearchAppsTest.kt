package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
