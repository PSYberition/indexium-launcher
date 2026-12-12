package com.psyberition.indexium.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LargeIconsDefaultTest {
    @Test fun largeScreensStartWithLargeIcons() {
        assertTrue(LargeIconsDefault.resolve(null, 600))
        assertTrue(LargeIconsDefault.resolve(null, 800))
        assertTrue(LargeIconsDefault.resolve(null, 673))
    }

    @Test fun phonesStartWithNormalIcons() {
        assertFalse(LargeIconsDefault.resolve(null, 411))
        assertFalse(LargeIconsDefault.resolve(null, 448))
        assertFalse(LargeIconsDefault.resolve(null, 599))
    }

    @Test fun anExplicitChoiceWins() {
        assertFalse(LargeIconsDefault.resolve(false, 800))
        assertTrue(LargeIconsDefault.resolve(true, 360))
    }
}
