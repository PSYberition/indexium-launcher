package com.psyberition.indexium.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R
import com.psyberition.indexium.data.IconShaper
import com.psyberition.indexium.data.RenderedIcon
import com.psyberition.indexium.data.ShortcutEntry

/** The most lines a card title takes before it is cut off with an ellipsis. */
const val CardTitleMaxLines = 2

/**
 * The one height of every card: room for [CardTitleMaxLines] lines of title or the icon (whichever
 * is taller), plus the inner padding. It follows the font scale, so two lines always fit.
 */
@Composable
fun cardHeight(iconSize: Dp): Dp {
    val lineHeight = MaterialTheme.typography.bodyLarge.lineHeight
    val density = LocalDensity.current
    val text = with(density) { (lineHeight * CardTitleMaxLines).toDp() }
    return maxOf(iconSize, text) + CardInnerVerticalPadding * 2
}

/** What the cards of the apps page need from the outside: pictures and taps. */
@Stable
class ResultActions(
    val cachedIcon: (iconKey: String) -> RenderedIcon?,
    val loadIcon: suspend (iconKey: String) -> RenderedIcon?,
    val cachedBadge: (ShortcutEntry) -> RenderedIcon?,
    val loadBadge: suspend (ShortcutEntry) -> RenderedIcon?,
    val onClick: (HomeItem) -> Unit,
    val onLongClick: (HomeItem) -> Unit,
)

/**
 * The scrolling two-column list of results (apps, plus contacts and shortcuts while searching),
 * laid out bottom-up and right to left by [BottomUpGrid] (item 1, the A, is bottom-right).
 *
 * Each result is a transparent rounded card (no fill; press ripple is clipped to the rounded shape).
 * The corners are adaptive: cards form one block, so only the block's outer corners are large.
 * Outer-icon rule by column, regardless of order: left-column cards put the icon on the outer
 * (left) edge with the label after it; right-column cards are mirrored, with the label
 * right-aligned and the icon on the outer (right) edge. Titles take up to [CardTitleMaxLines] lines
 * (then an ellipsis) in a card of fixed height, with the icon vertically centred.
 */
@Composable
fun ResultList(
    items: List<HomeItem>,
    actions: ResultActions,
    iconEpoch: Int = 0,
    iconSize: Dp = CardIconSize,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyListState = rememberLazyListState(),
    singleColumn: Boolean = false,
    userScrollEnabled: Boolean = true,
    /** Key of the card whose context menu is open (shown as selected), if any. */
    selectedKey: String? = null,
    /** Keys of cards shown as picked in an edit mode (outlined and checked), like a gallery selection. */
    selectedKeys: Set<String> = emptySet(),
    /** Play the arrival animation for the cards visible as the page opens (the app drawer). */
    arriveOnOpen: Boolean = false,
) {
    val height = cardHeight(iconSize)
    BottomUpGrid(
        items = items,
        key = { it.key },
        modifier = modifier,
        contentPadding = contentPadding,
        state = state,
        singleColumn = singleColumn,
        userScrollEnabled = userScrollEnabled,
        animateRows = true,
        arriveOnOpen = arriveOnOpen,
    ) { item, iconOnRight, corners ->
        ResultCard(item, iconOnRight, corners, iconSize, height, actions, iconEpoch, selected = item.key == selectedKey || item.key in selectedKeys, checked = item.key in selectedKeys)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ResultCard(
    item: HomeItem,
    iconOnRight: Boolean,
    corners: CardCorners,
    iconSize: Dp,
    height: Dp,
    actions: ResultActions,
    iconEpoch: Int,
    selected: Boolean,
    checked: Boolean,
) {
    val icon by rememberRenderedIcon(item.iconKey, actions, iconEpoch)
    val press = rememberPressMotion()
    // "Colored cards": the card is filled with the icon's background colour (contacts: photo pastel
    // or the surface style); otherwise transparent.
    val (cardColor, labelColor) = cardFill(icon)
    val haptics = LocalHapticFeedback.current
    // Large corners only on the outer corners of the block of cards (see [cardCorners]); the card fill
    // and the press highlight both follow this shape.
    val shape = remember(corners) { corners.toShape() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .selectedAccent(selected, shape)
            .then(press.modifier)
            .clip(shape)
            .then(if (cardColor != null) Modifier.background(cardColor) else Modifier)
            .combinedClickable(
                interactionSource = press.interactionSource,
                indication = LocalIndication.current,
                onClick = { press.click { actions.onClick(item) } },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    actions.onLongClick(item)
                },
            )
            .padding(horizontal = CardInnerHorizontalPadding, vertical = CardInnerVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val label: @Composable (TextAlign) -> Unit = { align ->
            CardLabel(item.label, align, labelColor, onCard = cardColor != null, Modifier.weight(1f))
        }
        if (iconOnRight) {
            label(TextAlign.End)
            Spacer(Modifier.width(CardIconLabelSpacing))
            ItemIcon(item, icon, iconSize, badgeAtStart = true, actions, iconEpoch, checked)
        } else {
            ItemIcon(item, icon, iconSize, badgeAtStart = false, actions, iconEpoch, checked)
            Spacer(Modifier.width(CardIconLabelSpacing))
            label(TextAlign.Start)
        }
    }
}

@Composable
private fun CardLabel(
    label: String,
    textAlign: TextAlign,
    color: Color,
    onCard: Boolean,
    modifier: Modifier = Modifier,
) {
    Text(
        text = label,
        modifier = modifier,
        color = color,
        // The shadow helps white labels over the wallpaper; on a solid card it only muddies them.
        style = MaterialTheme.typography.bodyLarge.let { if (onCard) it else it.copy(shadow = LabelShadow) },
        textAlign = textAlign,
        maxLines = CardTitleMaxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun rememberRenderedIcon(
    iconKey: String,
    actions: ResultActions,
    iconEpoch: Int,
): State<RenderedIcon?> {
    // Keyed by the item only: after a pack or style change the old image stays until the new one is ready.
    val state = remember(iconKey) { mutableStateOf(actions.cachedIcon(iconKey)) }
    LaunchedEffect(iconKey, iconEpoch) {
        val fresh = actions.cachedIcon(iconKey) ?: actions.loadIcon(iconKey)
        if (fresh != null) state.value = fresh
    }
    return state
}

/** The picture of a card, with the corner badge for shortcuts (their app) and linked contacts (a link). */
@Composable
internal fun ItemIcon(
    item: HomeItem,
    icon: RenderedIcon?,
    size: Dp,
    badgeAtStart: Boolean,
    actions: ResultActions,
    iconEpoch: Int,
    checked: Boolean = false,
) {
    Box(Modifier.size(size)) {
        if (icon != null) Image(bitmap = icon.image, contentDescription = null, modifier = Modifier.fillMaxSize())
        // The badge sits on the corner towards the label, so the card edge never clips it.
        val corner = Modifier
            .align(if (badgeAtStart) Alignment.BottomStart else Alignment.BottomEnd)
            .offset(x = if (badgeAtStart) (-4).dp else 4.dp, y = 4.dp)
        when (item) {
            is ShortcutItem -> AppBadge(item.shortcut, actions, iconEpoch, corner)
            is ContactItem -> if (item.linkedCount > 0) LinkBadge(corner)
            is AppItem -> Unit
        }
        if (checked) {
            CheckBadge(
                Modifier
                    .align(if (badgeAtStart) Alignment.TopStart else Alignment.TopEnd)
                    .offset(x = if (badgeAtStart) (-4).dp else 4.dp, y = (-4).dp),
            )
        }
    }
}

/** The small check on a card picked in an edit mode, in the accent colour. */
@Composable
private fun CheckBadge(modifier: Modifier) {
    val accent = rememberAccentColor()
    Box(
        modifier.size(BadgeSize).clip(CircleShape).background(accent).border(1.5.dp, BadgeRing, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = "In tag",
            colorFilter = ColorFilter.tint(if (accent.luminance() > 0.5f) Color.Black else Color.White),
            modifier = Modifier.size(12.dp),
        )
    }
}

private val BadgeSize = 20.dp

@Composable
private fun AppBadge(shortcut: ShortcutEntry, actions: ResultActions, iconEpoch: Int, modifier: Modifier) {
    val badge by produceState(actions.cachedBadge(shortcut), shortcut.key, iconEpoch) {
        value = actions.cachedBadge(shortcut) ?: actions.loadBadge(shortcut)
    }
    badge?.let {
        Image(
            bitmap = it.image,
            contentDescription = null,
            modifier = modifier.size(BadgeSize).clip(CircleShape).border(1.5.dp, BadgeRing, CircleShape),
        )
    }
}

@Composable
private fun LinkBadge(modifier: Modifier) {
    Box(
        modifier
            .size(BadgeSize)
            .clip(CircleShape)
            .background(BadgeFill)
            .border(1.5.dp, BadgeRing, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_link),
            contentDescription = "Linked",
            colorFilter = ColorFilter.tint(Color.White),
            modifier = Modifier.size(12.dp),
        )
    }
}

private val BadgeRing = Color(0xFF16161A)
private val BadgeFill = Color(0xFF3A3A44)
