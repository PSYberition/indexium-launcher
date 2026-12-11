package com.psyberition.indexium

import com.psyberition.indexium.ui.CardCorners
import com.psyberition.indexium.ui.GridRow
import com.psyberition.indexium.ui.gridRows
import com.psyberition.indexium.ui.cardCorners
import com.psyberition.indexium.ui.gridCorners
import com.psyberition.indexium.ui.rowCorners
import com.psyberition.indexium.ui.SearchBarPart
import com.psyberition.indexium.ui.searchBarCorners
import org.junit.Assert.assertEquals
import org.junit.Test

class CardCornersTest {
    private fun big(tl: Boolean = false, tr: Boolean = false, bl: Boolean = false, br: Boolean = false) =
        CardCorners(tl, tr, bl, br)

    private fun corners(count: Int, fullSpan: (String) -> Boolean = { false }, names: List<String> = (1..count).map { it.toString() }) =
        gridRows(names, fullSpan).let { rows -> rows.indices.map { gridCorners(rows, it) } }

    @Test fun aLoneCardHasAllLargeCorners() {
        assertEquals(CardCorners.All, cardCorners(above = false, below = false, left = false, right = false))
        val only = corners(1)
        assertEquals(CardCorners.All, only[0].right)
        assertEquals(null, only[0].left)
    }

    @Test fun fullGridOnlyHasTheBlocksOuterCornersLarge() {
        // 6 cards: rows (bottom to top) 1|2, 3|4, 5|6 (right|left).
        val rows = corners(6)
        assertEquals(big(br = true), rows[0].right) // bottom-right: only bottom-right
        assertEquals(big(bl = true), rows[0].left) // bottom-left: only bottom-left
        assertEquals(big(), rows[1].right)
        assertEquals(big(), rows[1].left)
        assertEquals(big(tr = true), rows[2].right)
        assertEquals(big(tl = true), rows[2].left)
    }

    @Test fun loneCardInTheTopRowHasBothTopCornersLarge() {
        // 3 cards: top row holds only item 3, which spans the full width.
        val rows = corners(3)
        assertEquals(big(tl = true, tr = true), rows[1].right)
        // Item 1 (bottom-right) has a card above and to its left: only its bottom-right is large.
        assertEquals(big(br = true), rows[0].right)
        // Item 2 (bottom-left) has the full-width card above it: only its bottom-left is large.
        assertEquals(big(bl = true), rows[0].left)
    }

    @Test fun singleRowIsTwoCards() {
        val rows = corners(2)
        assertEquals(big(tr = true, br = true), rows[0].right)
        assertEquals(big(tl = true, bl = true), rows[0].left)
    }

    @Test fun cornersChangeWhenTheListChanges() {
        // The same bottom-right card is a lone card with one result, and a block corner with more.
        assertEquals(CardCorners.All, corners(1)[0].right)
        assertEquals(big(tr = true, br = true), corners(2)[0].right)
        assertEquals(big(br = true), corners(4)[0].right)
    }

    @Test fun headersSplitSettingsIntoSeparateBlocks() {
        // a | b, then a header, then c: each side of the header is its own block.
        val rows = corners(0, fullSpan = { it == "H" }, names = listOf("a", "b", "H", "c"))
        assertEquals(big(tr = true, br = true), rows[0].right)
        assertEquals(CardCorners.All, rows[1].right) // the header row itself
        assertEquals(CardCorners.All, rows[2].right) // lone c under the header: nothing counts as above or below
    }

    @Test fun dockIsOneRowBlock() {
        assertEquals(CardCorners.All, rowCorners(0, 1))
        assertEquals(big(tl = true, bl = true), rowCorners(0, 3))
        assertEquals(big(), rowCorners(1, 3))
        assertEquals(big(tr = true, br = true), rowCorners(2, 3))
        assertEquals(big(tl = true, bl = true), rowCorners(0, 2))
        assertEquals(big(tr = true, br = true), rowCorners(1, 2))
    }

    @Test fun searchPillAndButtonAreOneBlock() {
        // Pill: left (outer) corners large, right (facing the button) small.
        assertEquals(big(tl = true, bl = true), searchBarCorners(SearchBarPart.Pill))
        // Button: right (outer) corners large, left (facing the pill) small.
        assertEquals(big(tr = true, br = true), searchBarCorners(SearchBarPart.Button))
    }

    @Test fun singleColumnRoundsOnlyTheTopAndBottomOfTheBlock() {
        val rows = listOf(GridRow.Single("1"), GridRow.Single("2"), GridRow.Single("3"))
        assertEquals(big(bl = true, br = true), gridCorners(rows, 0).right)
        assertEquals(big(), gridCorners(rows, 1).right)
        assertEquals(big(tl = true, tr = true), gridCorners(rows, 2).right)
        assertEquals(CardCorners.All, gridCorners(listOf(GridRow.Single("1")), 0).right)
    }

    @Test fun spanningLoneCardOnTopOfPairsRoundsOnlyItsTopCorners() {
        val rows = listOf(GridRow.Pair("1", "2"), GridRow.Single("3"))
        assertEquals(big(tl = true, tr = true), gridCorners(rows, 1).right)
        assertEquals(big(bl = true), gridCorners(rows, 0).left)
        assertEquals(big(br = true), gridCorners(rows, 0).right)
    }
}
