package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebSearchTest {
    @Test fun encodesSpacesAsPercent20() {
        assertEquals("https://www.google.com/search?q=hello%20world", WebSearchProvider.Google.url("hello world"))
    }

    @Test fun trimsTheQuery() {
        assertEquals("https://duckduckgo.com/?q=cats", WebSearchProvider.DuckDuckGo.url("  cats  "))
    }

    @Test fun keepsUnreservedCharactersAndEncodesReservedOnes() {
        assertEquals("aZ09-._~", encodeQueryComponent("aZ09-._~"))
        assertEquals("a%2Bb%26c%3Dd%23e%2Ff%3Fg", encodeQueryComponent("a+b&c=d#e/f?g"))
    }

    @Test fun encodesNonAsciiAsUtf8Bytes() {
        assertEquals("caf%C3%A9", encodeQueryComponent("café"))
        assertEquals("%E6%97%A5%E6%9C%AC", encodeQueryComponent("日本"))
        assertEquals("%F0%9F%98%80", encodeQueryComponent("😀"))
    }

    @Test fun everyProviderPutsTheEncodedQueryInItsTemplate() {
        for (provider in WebSearchProvider.entries) {
            val url = provider.url("a b&c")
            assertEquals(provider.name, true, url.contains("a%20b%26c"))
            assertEquals(provider.name, false, url.contains("{q}"))
        }
    }

    @Test fun playStoreFallsBackToTheWeb() {
        assertEquals("market://search?q=maps", WebSearchProvider.PlayStore.url("maps"))
        assertEquals("https://play.google.com/store/search?q=maps&c=apps", WebSearchProvider.PlayStore.fallbackUrl("maps"))
        assertNull(WebSearchProvider.Google.fallbackUrl("maps"))
    }

    @Test fun defaultTargetComesFirstAndMissingDefaultFallsBackToGoogle() {
        val apps = listOf(WebSearchApp("com.example.search", "Example"))
        val targets = WebSearch.targets(apps, "app:com.example.search")
        assertEquals("app:com.example.search", targets.first().key)
        assertEquals(WebSearchProvider.entries.size + 1, targets.size)
        assertEquals(WebSearchProvider.Google, WebSearch.defaultTarget(apps, "app:uninstalled"))
        assertEquals(WebSearchProvider.Google, WebSearch.defaultTarget(emptyList(), null))
    }

    @Test fun tapOpensTheTopResultWhenThereIsOne() {
        assertEquals(SearchButtonTap.OpenTopResult, searchButtonTap("mail", hasTopResult = true, webSearchWhenEmpty = true))
        assertEquals(SearchButtonTap.OpenTopResult, searchButtonTap("mail", hasTopResult = true, webSearchWhenEmpty = false))
    }

    @Test fun tapRunsAWebSearchOnlyWhenAllowedAndNothingMatches() {
        assertEquals(SearchButtonTap.WebSearch, searchButtonTap("weather", hasTopResult = false, webSearchWhenEmpty = true))
        assertEquals(SearchButtonTap.Nothing, searchButtonTap("weather", hasTopResult = false, webSearchWhenEmpty = false))
    }

    @Test fun tapDoesNothingForABlankQuery() {
        for (blank in listOf("", " ", "   \t")) {
            assertEquals(SearchButtonTap.Nothing, searchButtonTap(blank, hasTopResult = true, webSearchWhenEmpty = true))
            assertEquals(SearchButtonTap.Nothing, searchButtonTap(blank, hasTopResult = false, webSearchWhenEmpty = true))
        }
    }
}
