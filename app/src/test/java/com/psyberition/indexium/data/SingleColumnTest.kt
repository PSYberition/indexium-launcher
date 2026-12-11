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

    @Test fun missingStoredKeyMeansNeverSet() {
        assertNull(SingleColumn.storedChoice(present = false, value = false))
        assertEquals(true, SingleColumn.storedChoice(present = true, value = true))
        assertEquals(false, SingleColumn.storedChoice(present = true, value = false))
    }
}
