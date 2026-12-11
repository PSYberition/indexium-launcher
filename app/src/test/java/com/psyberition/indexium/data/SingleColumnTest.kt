package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SingleColumnTest {
    @Test fun smallScreenDefaultsToSingleColumn() {
        assertTrue(SingleColumn.resolve(null, 360))
        assertTrue(SingleColumn.resolve(null, 399))
    }

    @Test fun largeScreenDefaultsToTwoColumns() {
        assertFalse(SingleColumn.resolve(null, 400))
        assertFalse(SingleColumn.resolve(null, 412))
    }

    @Test fun explicitOnWinsOnAnyScreen() {
        assertTrue(SingleColumn.resolve(true, 360))
        assertTrue(SingleColumn.resolve(true, 412))
    }

    @Test fun explicitOffWinsOnAnyScreen() {
        assertFalse(SingleColumn.resolve(false, 360))
        assertFalse(SingleColumn.resolve(false, 412))
    }

    @Test fun largeFontDefaultsToSingleColumnOnWideScreen() {
        // 412dp at 1.3x font is about 317 effective dp.
        assertTrue(SingleColumn.resolve(null, 412, 1.3f))
        // 360dp at 0.85x font is about 424 effective dp.
        assertFalse(SingleColumn.resolve(null, 360, 0.85f))
    }

    @Test fun defaultFontScaleMatchesScreenWidthRule() {
        assertTrue(SingleColumn.resolve(null, 399, 1f))
        assertFalse(SingleColumn.resolve(null, 400, 1f))
        assertFalse(SingleColumn.resolve(null, 412, 1f))
    }

    @Test fun explicitChoiceWinsRegardlessOfFontScale() {
        assertFalse(SingleColumn.resolve(false, 412, 2f))
        assertTrue(SingleColumn.resolve(true, 412, 0.85f))
    }

    @Test fun invalidFontScaleIsTreatedAsDefault() {
        assertFalse(SingleColumn.resolve(null, 412, 0f))
        assertTrue(SingleColumn.resolve(null, 360, Float.NaN))
    }

    @Test fun missingStoredKeyMeansNeverSet() {
        assertNull(SingleColumn.storedChoice(present = false, value = false))
        assertEquals(true, SingleColumn.storedChoice(present = true, value = true))
        assertEquals(false, SingleColumn.storedChoice(present = true, value = false))
    }
}
