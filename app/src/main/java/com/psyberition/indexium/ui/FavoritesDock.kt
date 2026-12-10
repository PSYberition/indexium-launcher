package com.psyberition.indexium.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
    val height = cardHeight(iconSize)
    if (coloredCards) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = CardHorizontalMargin),
            horizontalArrangement = Arrangement.spacedBy(CardSpacing),
        ) {
            items.forEachIndexed { index, item ->
                DockItem(
                    item, rowCorners(index, items.size), iconSize, height, actions, iconEpoch,
                    Modifier.weight(1f),
                )
            }
        }
    } else {
        // The hit padding grows each item outwards, so the row starts that much before the first icon.
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = CardHorizontalMargin + CardInnerHorizontalPadding - DockHitPadding),
            horizontalArrangement = if (items.size == 1) Arrangement.Center else Arrangement.SpaceBetween,
        ) {
            items.forEachIndexed { index, item ->
                DockItem(
                    item, rowCorners(index, items.size), iconSize, height, actions, iconEpoch,
                    Modifier.width(iconSize + DockHitPadding * 2),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockItem(
    item: HomeItem,
    corners: CardCorners,
    iconSize: Dp,
    height: Dp,
    actions: ResultActions,
    iconEpoch: Int,
    modifier: Modifier,
) {
    val icon by rememberRenderedIcon(item.iconKey, actions, iconEpoch)
    val cardColor = icon?.cardColor
    val haptics = LocalHapticFeedback.current
    val shape = remember(corners) { corners.toShape() }
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .then(if (cardColor != null) Modifier.background(Color(cardColor)) else Modifier)
            .semantics { contentDescription = item.label }
            .combinedClickable(
                onClick = { actions.onClick(item) },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    actions.onLongClick(item)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        ItemIcon(item, icon, iconSize, badgeAtStart = false, actions, iconEpoch)
    }
}
