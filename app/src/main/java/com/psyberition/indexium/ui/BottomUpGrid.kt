package com.psyberition.indexium.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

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
 * Implemented as a reversed [LazyColumn] of rows (first row anchored at the bottom, initial scroll
 * at the bottom). Each row is two equal-width cells; every card has the same fixed height
 * (see [cardHeight]), so rows are always even.
 *
 * Items for which [fullSpan] is true take a whole row (headers). They end the row being filled, so
 * a lone item before one sits in the right column.
 *
 * [itemContent] gets whether the item is in the right column, so cards can mirror: the outer-icon
 * rule is that left-column cards put the icon on the left and right-column cards on the right.
 * It also gets the [CardCorners] of its card, worked out from its neighbours (see [gridCorners]):
 * only the outer corners of a block of cards are large. Headers split the cards into blocks.
 * It should fill the width it is given and set its own fixed height.
 */
@Composable
fun <T : Any> BottomUpGrid(
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyListState = rememberLazyListState(),
    fullSpan: (T) -> Boolean = { false },
    singleColumn: Boolean = false,
    spanLoneItem: Boolean = false,
    itemContent: @Composable (item: T, iconOnRight: Boolean, corners: CardCorners) -> Unit,
) {
    val rows = remember(items, fullSpan, singleColumn, spanLoneItem) {
        if (singleColumn) items.map { if (fullSpan(it)) GridRow.Full(it) else GridRow.Single(it) } else bottomUpRows(items, fullSpan, spanLoneItem)
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = state,
        reverseLayout = true,
        contentPadding = PaddingValues(
            start = CardHorizontalMargin,
            end = CardHorizontalMargin,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        // The default for a reversed list, with spacing: a short list (search results) hugs the
        // search pill instead of sitting at the top of the screen.
        verticalArrangement = Arrangement.spacedBy(CardSpacing, Alignment.Bottom),
    ) {
        items(
            count = rows.size,
            key = { rows[it].key(key) },
            contentType = { rows[it].type },
        ) { index ->
            // Corners follow the neighbours, so they change as soon as the rows do (search, history).
            val corners = gridCorners(rows, index)
            when (val row = rows[index]) {
                is GridRow.Full<T> -> Box(Modifier.fillMaxWidth()) { itemContent(row.item, false, CardCorners.All) }
                is GridRow.Single<T> -> Box(Modifier.fillMaxWidth()) { itemContent(row.item, false, corners.right) }
                is GridRow.Pair<T> -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(CardSpacing),
                ) {
                    Box(Modifier.weight(1f)) {
                        row.left?.let { itemContent(it, false, corners.left ?: CardCorners.All) }
                    }
                    Box(Modifier.weight(1f)) { itemContent(row.right, true, corners.right) }
                }
            }
        }
    }
}

/** A row of the list: one full-width item, or a right item with an optional left neighbour. */
@Immutable
internal sealed interface GridRow<out T> {
    val type: String
    fun key(itemKey: (T) -> Any): Any

    data class Full<T>(val item: T) : GridRow<T> {
        override val type get() = "full"
        override fun key(itemKey: (T) -> Any): Any = itemKey(item)
    }

    /** The only card of its row, full width (single column mode). */
    data class Single<T>(val item: T) : GridRow<T> {
        override val type get() = "single"
        override fun key(itemKey: (T) -> Any): Any = itemKey(item)
    }

    data class Pair<T>(val right: T, val left: T?) : GridRow<T> {
        override val type get() = "pair"
        override fun key(itemKey: (T) -> Any): Any = itemKey(right)
    }
}

/**
 * Groups [items] into rows for the bottom-up layout: items 1 and 2 share the first row (1 right, 2
 * left), 3 and 4 the next, and so on. A leftover odd item gets a row of its own, on the right; with
 * [spanLoneItem] it takes the whole row instead (a [GridRow.Single]), also before a full-width item.
 */
internal fun <T : Any> bottomUpRows(items: List<T>, fullSpan: (T) -> Boolean, spanLoneItem: Boolean = false): List<GridRow<T>> {
    fun lone(item: T): GridRow<T> = if (spanLoneItem) GridRow.Single(item) else GridRow.Pair(item, null)
    val rows = ArrayList<GridRow<T>>(items.size / 2 + 2)
    var pending: T? = null
    for (item in items) {
        if (fullSpan(item)) {
            pending?.let { rows += lone(it) }
            pending = null
            rows += GridRow.Full(item)
        } else {
            val first = pending
            if (first == null) {
                pending = item
            } else {
                rows += GridRow.Pair(first, item)
                pending = null
            }
        }
    }
    pending?.let { rows += lone(it) }
    return rows
}
