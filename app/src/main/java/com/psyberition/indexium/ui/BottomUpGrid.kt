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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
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
 * A card left alone in its row (the top row of this bottom-up list, or a card just before a header)
 * always takes the whole row; see [gridRows]. [singleColumn] puts every card on its own full-width row.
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
    userScrollEnabled: Boolean = true,
    animateRows: Boolean = false,
    arriveOnOpen: Boolean = false,
    itemContent: @Composable (item: T, iconOnRight: Boolean, corners: CardCorners) -> Unit,
) {
    val rows = remember(items, fullSpan, singleColumn) { gridRows(items, fullSpan, singleColumn) }
    // Full-width cards (single column, lone cards) follow the handedness; paired cards keep the
    // outer-icon rule.
    val fullWidthIconOnRight = LocalHandedness.current.fullWidthIconOnRight
    val motionOn = animationsEnabled
    // Rows composed right after the page opens arrive with a short stagger; ones scrolled into view later don't.
    var opening by remember { mutableStateOf(arriveOnOpen) }
    LaunchedEffect(arriveOnOpen) {
        if (arriveOnOpen) {
            delay(Motion.ENTER_WINDOW_MILLIS)
            opening = false
        }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = state,
        userScrollEnabled = userScrollEnabled,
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
            // Position changes (search, history) glide with minimal movement instead of jumping.
            val rowModifier = (
                if (animateRows && motionOn) {
                    Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = Motion.Place)
                } else Modifier
                ).arrive(index, play = remember { opening })
            when (val row = rows[index]) {
                is GridRow.Full<T> -> Box(rowModifier.fillMaxWidth()) { itemContent(row.item, false, CardCorners.All) }
                is GridRow.Single<T> -> Box(rowModifier.fillMaxWidth()) { itemContent(row.item, fullWidthIconOnRight, corners.right) }
                is GridRow.Pair<T> -> Row(
                    modifier = rowModifier.fillMaxWidth(),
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

    /** The only card of its row, full width (single column mode, or a lone card in two-column mode). */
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
 * The one row-chunking helper for the card grids, shared by every list that uses [BottomUpGrid]
 * (history, search results, the app drawer and settings), and usable for a top-down list too.
 *
 * Items are paired in order: items 1 and 2 share a row (1 right, 2 left), 3 and 4 the next, and so
 * on. A card left alone in its row takes the whole row (a [GridRow.Single]): the leftover last item,
 * which is the top row of a bottom-up list and the last row of a top-down one, and a card just
 * before a full-width item ([fullSpan], e.g. a section header).
 *
 * With [singleColumn] every card gets its own full-width row; full-width items stay as they are.
 */
internal fun <T : Any> gridRows(
    items: List<T>,
    fullSpan: (T) -> Boolean = { false },
    singleColumn: Boolean = false,
): List<GridRow<T>> {
    val rows = ArrayList<GridRow<T>>(items.size / 2 + 2)
    var pending: T? = null
    for (item in items) {
        if (fullSpan(item)) {
            pending?.let { rows += GridRow.Single(it) }
            pending = null
            rows += GridRow.Full(item)
        } else if (singleColumn) {
            rows += GridRow.Single(item)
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
    pending?.let { rows += GridRow.Single(it) }
    return rows
}

/**
 * The rows as they appear on screen from top to bottom, for either fill direction: a bottom-up
 * list shows the last row of [gridRows] at the top, a top-down list shows the rows in order.
 */
internal fun <T : Any> visualRowsTopToBottom(rows: List<GridRow<T>>, bottomUp: Boolean): List<GridRow<T>> =
    if (bottomUp) rows.asReversed() else rows
