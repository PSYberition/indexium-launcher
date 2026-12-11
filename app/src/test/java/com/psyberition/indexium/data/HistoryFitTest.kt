package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryFitTest {
    @Test fun fitCountCountsWholeRowsTimesColumns() {
        // 5 cards of 70dp with 6dp gaps need 5*70 + 4*6 = 374dp; 380dp holds 5 rows, 373dp only 4.
        assertEquals(10, History.fitCount(380f, 70f, 6f, columns = 2))
        assertEquals(8, History.fitCount(373f, 70f, 6f, columns = 2))
        assertEquals(5, History.fitCount(380f, 70f, 6f, columns = 1))
    }

    @Test fun fitCountGrowsWithTallerCardsLess() {
        // A larger font makes taller cards, so fewer fit.
        assertTrue(History.fitCount(600f, 90f, 6f, 2) < History.fitCount(600f, 70f, 6f, 2))
    }

    @Test fun fitCountNeverDropsBelowOneRow() {
        assertEquals(2, History.fitCount(10f, 70f, 6f, 2))
        assertEquals(1, History.fitCount(-50f, 70f, 6f, 1))
    }

    @Test fun limitDefaultsToWhatFits() {
        assertEquals(12, History.limit(null, 12))
        assertEquals(30, History.limit(30, 12))
        assertEquals(1, History.limit(0, 12))
    }

    @Test fun scrollsOnlyWhenTheMaximumExceedsWhatFits() {
        assertFalse(History.scrolls(limit = History.limit(null, 12), fit = 12))
        assertFalse(History.scrolls(limit = 10, fit = 12))
        assertTrue(History.scrolls(limit = 30, fit = 12))
    }

    @Test fun choicesFitTheStoredHistory() {
        assertTrue(History.LIMIT_CHOICES.all { it <= History.MAX_ENTRIES })
    }
}
