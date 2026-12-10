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
}
