package com.psyberition.indexium.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val GridColumns = 2

/**
 * The launcher's shared list layout, used for both the apps and the settings: a scrolling
 * two-column grid that fills from the bottom up, right to left. In order the layout is:
 * ```
 * 4 3
 * 2 1
 * ```
 * Item 1 sits bottom-right, nearest the search bar; item 2 is bottom-left; item 3 above item 1,
 * and so on upward. A trailing odd item sits alone in the right column of the top row.
 *
 * Implemented with reverseLayout = true (first item anchored at the bottom, initial scroll at the
 * bottom) over a re-ordered list of cells: within each pair the two items are swapped so the
 * earlier one lands in the right column.
 *
 * Items for which [fullSpan] is true take a whole row (headers, expanded settings). They end the
 * row being filled, so a lone item before one sits in the right column.
 *
 * [itemContent] gets whether the item is in the right column, so cards can mirror: the outer-icon
 * rule is that left-column cards put the icon on the left and right-column cards on the right.
 */
@Composable
fun <T : Any> BottomUpGrid(
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyGridState = rememberLazyGridState(),
    fullSpan: (T) -> Boolean = { false },
    itemContent: @Composable (item: T, iconOnRight: Boolean) -> Unit,
) {
    val cells = remember(items, fullSpan) { bottomUpCells(items, fullSpan) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(GridColumns),
        modifier = modifier.fillMaxSize(),
        state = state,
        reverseLayout = true,
        contentPadding = PaddingValues(
            start = CardHorizontalMargin,
            end = CardHorizontalMargin,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        horizontalArrangement = Arrangement.spacedBy(CardSpacing),
        // reverseLayout does NOT flip the arrangement: Top would pin a short list (search results)
        // to the top of the screen. Bottom keeps it hugging the search pill, with the first item
        // at the bottom-right.
        verticalArrangement = Arrangement.spacedBy(CardSpacing, Alignment.Bottom),
    ) {
        itemsIndexed(
            cells,
            key = { index, cell -> if (cell is GridCell.Item<T>) key(cell.item) else "placeholder-$index" },
            span = { _, cell ->
                if (cell is GridCell.Item<T> && cell.full) GridItemSpan(maxLineSpan) else GridItemSpan(1)
            },
            contentType = { _, cell ->
                when {
                    cell is GridCell.Item<T> && cell.full -> "full"
                    cell is GridCell.Item<T> -> "card"
                    else -> "placeholder"
                }
            },
        ) { _, cell ->
            when (cell) {
                is GridCell.Item<T> -> itemContent(cell.item, cell.right)
                is GridCell.Placeholder -> Spacer(Modifier)
            }
        }
    }
}

/** A grid slot: an item, or an empty slot used to push a lone item into the right column. */
@Immutable
private sealed interface GridCell<out T> {
    data class Item<T>(val item: T, val right: Boolean, val full: Boolean) : GridCell<T>
    data object Placeholder : GridCell<Nothing>
}

/**
 * Re-orders [items] for a reversed two-column grid so the screen reads, bottom row first,
 * right to left: [b, a, d, c, ..., placeholder?, last]. See [BottomUpGrid].
 */
private fun <T : Any> bottomUpCells(items: List<T>, fullSpan: (T) -> Boolean): List<GridCell<T>> {
    val cells = ArrayList<GridCell<T>>(items.size + 2)
    var pending: T? = null
    fun flush() {
        pending?.let {
            cells += GridCell.Placeholder
            cells += GridCell.Item(it, right = true, full = false)
        }
        pending = null
    }
    for (item in items) {
        if (fullSpan(item)) {
            flush()
            cells += GridCell.Item(item, right = false, full = true)
        } else {
            val first = pending
            if (first == null) {
                pending = item
            } else {
                cells += GridCell.Item(item, right = false, full = false)
                cells += GridCell.Item(first, right = true, full = false)
                pending = null
            }
        }
    }
    flush()
    return cells
}
