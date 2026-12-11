package com.psyberition.indexium

import com.psyberition.indexium.ui.GridRow
import com.psyberition.indexium.ui.bottomUpRows
import org.junit.Assert.assertEquals
import org.junit.Test

class BottomUpRowsTest {
    @Test fun pairsFillBottomRowRightToLeft() {
        val rows = bottomUpRows(listOf("1", "2", "3", "4"), { false })
        assertEquals(listOf(GridRow.Pair("1", "2"), GridRow.Pair("3", "4")), rows)
    }

    @Test fun oddItemSitsAloneOnTheRight() {
        assertEquals(listOf(GridRow.Pair("1", "2"), GridRow.Pair("3", null)), bottomUpRows(listOf("1", "2", "3"), { false }))
    }

    @Test fun headersTakeAFullRowAndEndThePair() {
        val rows = bottomUpRows(listOf("a", "b", "c", "H", "d"), { it == "H" })
        assertEquals(listOf(GridRow.Pair("a", "b"), GridRow.Pair("c", null), GridRow.Full("H"), GridRow.Pair("d", null)), rows)
    }

    @Test fun loneLastItemSpansTheRowWhenAsked() {
        assertEquals(
            listOf(GridRow.Pair("1", "2"), GridRow.Single("3")),
            bottomUpRows(listOf("1", "2", "3"), { false }, spanLoneItem = true),
        )
    }

    @Test fun loneItemBeforeAHeaderSpansTheRowToo() {
        val rows = bottomUpRows(listOf("a", "H", "b", "c", "d"), { it == "H" }, spanLoneItem = true)
        assertEquals(listOf(GridRow.Single("a"), GridRow.Full("H"), GridRow.Pair("b", "c"), GridRow.Single("d")), rows)
    }

    @Test fun evenCountsHaveNoSpanningItem() {
        assertEquals(listOf(GridRow.Pair("1", "2")), bottomUpRows(listOf("1", "2"), { false }, spanLoneItem = true))
    }
}
