package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SurfaceStyleTest {
    @Test fun android12AndNewerDefaultToForYou() {
        assertEquals(SurfaceStyle.ForYou, SurfaceStyle.resolve(null, 31))
        assertEquals(SurfaceStyle.ForYou, SurfaceStyle.resolve(null, 36))
        assertEquals(SurfaceStyle.ForYou, SurfaceStyle.defaultFor(31))
    }

    @Test fun olderDevicesKeepDarkDefault() {
        assertEquals(SurfaceStyle.Dark, SurfaceStyle.resolve(null, 30))
        assertEquals(SurfaceStyle.Dark, SurfaceStyle.resolve(null, 26))
    }

    @Test fun explicitChoiceAlwaysWins() {
        for (style in listOf(SurfaceStyle.Amoled, SurfaceStyle.Dark, SurfaceStyle.Transparent, SurfaceStyle.Light, SurfaceStyle.Flashbang)) {
            assertEquals(style, SurfaceStyle.resolve(style.name, 36))
            assertEquals(style, SurfaceStyle.resolve(style.name, 28))
        }
        assertEquals(SurfaceStyle.ForYou, SurfaceStyle.resolve("ForYou", 31))
    }

    @Test fun storedForYouBelowAndroid12FallsBackToDark() {
        assertEquals(SurfaceStyle.Dark, SurfaceStyle.resolve("ForYou", 30))
    }

    @Test fun unknownStoredValueCountsAsNeverSet() {
        assertEquals(SurfaceStyle.ForYou, SurfaceStyle.resolve("Nope", 33))
        assertEquals(SurfaceStyle.Dark, SurfaceStyle.resolve("Nope", 29))
    }

    @Test fun forYouIsHiddenBelowAndroid12() {
        assertFalse(SurfaceStyle.ForYou in SurfaceStyle.available(30))
        assertTrue(SurfaceStyle.ForYou in SurfaceStyle.available(31))
        assertEquals(5, SurfaceStyle.available(30).size)
        assertEquals(6, SurfaceStyle.available(31).size)
    }
}
