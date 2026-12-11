package com.psyberition.indexium.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.data.SearchApp

/** Extra tap and highlight room around each dock icon in the default (icon-only) look. */
private val DockHitPadding = 8.dp

/**
 * The favorites dock: one row of icon-only items that does not scroll. It lives above the search
 * pill and outside the blurred grid, so it stays crisp.
 *
 * Default look: the first and last icons sit exactly where the icons of the grid's outer columns
 * sit (left column icon x and right column icon x), with the rest spaced evenly between them; one
 * item is centred, two take the two outer positions.
 *
 * [coloredCards] look: equally sized cards, filled with each icon's background colour, spanning the
 * width of the grid with the grid's gaps. The row is one block, so the first card's left corners and
 * the last card's right corners are large and the corners between cards are small (see [rowCorners]).
 */
@Composable
fun FavoritesDock(
    items: List<HomeItem>,
    coloredCards: Boolean,
    iconSize: Dp,
    actions: ResultActions,
    iconEpoch: Int,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    IconDockRow(
        count = items.size,
        coloredCards = coloredCards,
        iconSize = iconSize,
        iconKey = { items[it].iconKey },
        label = { items[it].label },
        onClick = { actions.onClick(items[it]) },
        onLongClick = { actions.onLongClick(items[it]) },
        icon = { index, corners ->
            val item = items[index]
            val icon by rememberRenderedIcon(item.iconKey, actions, iconEpoch)
            ItemIcon(item, icon, iconSize, badgeAtStart = false, actions, iconEpoch)
        },
        actions = actions,
        iconEpoch = iconEpoch,
        modifier = modifier,
    )
}

/**
 * The shared row of the favorites dock and the search apps bar. [icon] draws the picture inside the
 * item. When [scrollWhenOverflow] is set and more than [capacity] items are given, the row scrolls
 * horizontally with items spaced as if exactly [capacity] of them fitted.
 */
@Composable
internal fun IconDockRow(
    count: Int,
    coloredCards: Boolean,
    iconSize: Dp,
    iconKey: (Int) -> String,
    label: (Int) -> String,
    onClick: (Int) -> Unit,
    onLongClick: ((Int) -> Unit)?,
    actions: ResultActions,
    iconEpoch: Int,
    modifier: Modifier = Modifier,
    scrollWhenOverflow: Boolean = false,
    capacity: Int = Int.MAX_VALUE,
    icon: @Composable (index: Int, corners: CardCorners) -> Unit,
) {
    if (count == 0) return
    val height = cardHeight(iconSize)
    val overflow = scrollWhenOverflow && count > capacity
    if (coloredCards) {
        val screenWidth = LocalConfiguration.current.screenWidthDp.dp
        val cardWidth = if (overflow) {
            (screenWidth - CardHorizontalMargin * 2 - CardSpacing * (capacity - 1)) / capacity
        } else {
            0.dp
        }
        Row(
            modifier = modifier
                .fillMaxWidth()
                .then(if (overflow) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = CardHorizontalMargin),
            horizontalArrangement = Arrangement.spacedBy(CardSpacing),
        ) {
            for (index in 0 until count) {
                DockSlot(
                    iconKey(index), label(index), rowCorners(index, count), height, actions, iconEpoch,
                    onClick = { onClick(index) },
                    onLongClick = onLongClick?.let { l -> { l(index) } },
                    modifier = if (overflow) Modifier.width(cardWidth) else Modifier.weight(1f),
                ) { icon(index, rowCorners(index, count)) }
            }
        }
    } else {
        // The hit padding grows each item outwards, so the row starts that much before the first icon.
        val itemWidth = iconSize + DockHitPadding * 2
        val screenWidth = LocalConfiguration.current.screenWidthDp.dp
        val sidePadding = CardHorizontalMargin + CardInnerHorizontalPadding - DockHitPadding
        // Gap that puts exactly [capacity] items on the two outer icon positions.
        val spreadGap = if (overflow && capacity > 1) {
            ((screenWidth - sidePadding * 2 - itemWidth * capacity) / (capacity - 1)).coerceAtLeast(CardSpacing)
        } else {
            CardSpacing
        }
        Row(
            modifier = modifier
                .fillMaxWidth()
                .then(if (overflow) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = sidePadding),
            horizontalArrangement = when {
                overflow -> Arrangement.spacedBy(spreadGap)
                // A lone icon leans to the preferred side instead of sitting in the middle.
                count == 1 -> if (LocalHandedness.current == Handedness.Right) Arrangement.End else Arrangement.Start
                else -> Arrangement.SpaceBetween
            },
        ) {
            for (index in 0 until count) {
                val corners = rowCorners(index, count)
                DockSlot(
                    iconKey(index), label(index), corners, height, actions, iconEpoch,
                    onClick = { onClick(index) },
                    onLongClick = onLongClick?.let { l -> { l(index) } },
                    modifier = Modifier.width(itemWidth),
                ) { icon(index, corners) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockSlot(
    iconKey: String,
    label: String,
    corners: CardCorners,
    height: Dp,
    actions: ResultActions,
    iconEpoch: Int,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val icon by rememberRenderedIcon(iconKey, actions, iconEpoch)
    val cardColor = cardFill(icon).fill
    val haptics = LocalHapticFeedback.current
    val shape = remember(corners) { corners.toShape() }
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .then(if (cardColor != null) Modifier.background(cardColor) else Modifier)
            .semantics { contentDescription = label }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { long ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        long()
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * The search apps bar: while the search pill has text it takes the favorites dock's place, same
 * layer (unblurred) and same layout, with the default search app first. Tapping an app runs the
 * current query there. More apps than fit scroll horizontally.
 */
@Composable
fun SearchAppsBar(
    apps: List<SearchApp>,
    coloredCards: Boolean,
    iconSize: Dp,
    capacity: Int,
    actions: ResultActions,
    iconEpoch: Int,
    onPick: (SearchApp) -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: ((SearchApp) -> Unit)? = null,
) {
    IconDockRow(
        count = apps.size,
        coloredCards = coloredCards,
        iconSize = iconSize,
        iconKey = { apps[it].iconKey() },
        label = { "Search in ${apps[it].label}" },
        onClick = { onPick(apps[it]) },
        onLongClick = onLongPress?.let { l -> { i: Int -> l(apps[i]) } },
        actions = actions,
        iconEpoch = iconEpoch,
        modifier = modifier,
        scrollWhenOverflow = true,
        capacity = capacity,
    ) { index, _ ->
        val icon by rememberRenderedIcon(apps[index].iconKey(), actions, iconEpoch)
        if (icon != null) {
            Image(
                bitmap = icon!!.image,
                contentDescription = null,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
