package com.psyberition.indexium

import com.psyberition.indexium.ui.GridRow
import com.psyberition.indexium.ui.gridRows
import com.psyberition.indexium.ui.visualRowsTopToBottom
import org.junit.Assert.assertEquals
import org.junit.Test

class BottomUpRowsTest {
    @Test fun pairsFillBottomRowRightToLeft() {
        val rows = gridRows(listOf("1", "2", "3", "4"), { false })
        assertEquals(listOf(GridRow.Pair("1", "2"), GridRow.Pair("3", "4")), rows)
    }

    @Test fun loneLastItemSpansTheWholeRow() {
        assertEquals(listOf(GridRow.Pair("1", "2"), GridRow.Single("3")), gridRows(listOf("1", "2", "3"), { false }))
    }

    @Test fun singleCardSpansTheWholeRow() {
        assertEquals(listOf(GridRow.Single("1")), gridRows(listOf("1"), { false }))
    }

    @Test fun headersTakeAFullRowAndALoneCardBeforeOrAfterOneSpans() {
        val rows = gridRows(listOf("a", "b", "c", "H", "d"), { it == "H" })
        assertEquals(listOf(GridRow.Pair("a", "b"), GridRow.Single("c"), GridRow.Full("H"), GridRow.Single("d")), rows)
    }

    @Test fun loneCardBeforeAHeaderSpansTheRowToo() {
        val rows = gridRows(listOf("a", "H", "b", "c", "d"), { it == "H" })
        assertEquals(listOf(GridRow.Single("a"), GridRow.Full("H"), GridRow.Pair("b", "c"), GridRow.Single("d")), rows)
    }

    @Test fun evenCountsHaveNoSpanningItem() {
        assertEquals(listOf(GridRow.Pair("1", "2")), gridRows(listOf("1", "2"), { false }))
    }

    @Test fun bottomUpListShowsTheLoneCardSpanningTheTopRow() {
        // Five search results fill bottom-up: the lone fifth card is in the top row on screen.
        val topToBottom = visualRowsTopToBottom(gridRows(listOf("1", "2", "3", "4", "5")), bottomUp = true)
        assertEquals(listOf(GridRow.Single("5"), GridRow.Pair("3", "4"), GridRow.Pair("1", "2")), topToBottom)
    }

    @Test fun topDownListShowsTheLoneCardSpanningTheLastRow() {
        val topToBottom = visualRowsTopToBottom(gridRows(listOf("1", "2", "3", "4", "5")), bottomUp = false)
        assertEquals(listOf(GridRow.Pair("1", "2"), GridRow.Pair("3", "4"), GridRow.Single("5")), topToBottom)
    }

    @Test fun singleColumnGivesEveryCardItsOwnRow() {
        assertEquals(
            listOf(GridRow.Single("1"), GridRow.Single("2"), GridRow.Single("3")),
            gridRows(listOf("1", "2", "3"), { false }, singleColumn = true),
        )
    }

    @Test fun singleColumnKeepsHeadersFullWidth() {
        assertEquals(
            listOf(GridRow.Single("a"), GridRow.Full("H"), GridRow.Single("b"), GridRow.Single("c")),
            gridRows(listOf("a", "H", "b", "c"), { it == "H" }, singleColumn = true),
        )
    }
}
