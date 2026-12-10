package com.psyberition.indexium.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R

private val SearchBarHorizontalPadding = 18.dp
private val RoundButtonIconSize = 24.dp

/**
 * Pill-shaped search field for the bottom of the home screen. Dark translucent pill sitting over
 * the bottom edge frost of the app grid. White text and hint with a subtle shadow. No icon: the
 * placeholder text is enough.
 */
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "Search apps",
) {
    val shape = remember { searchBarShape(SearchBarPart.Pill) }
    val surface = LocalSurface.current
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = surface.content,
        shadow = surface.contentShadow,
    )
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .height(LocalSearchBarHeight.current),
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(surface.content),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .surfaceFill(surface, shape)
                    .padding(horizontal = SearchBarHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = hint,
                            style = textStyle.copy(color = surface.contentMuted),
                        )
                    }
                    innerTextField()
                }
            }
        },
    )
}

/** Round button beside the search pill: same height and tint as the pill. Optionally also long-pressable. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RoundButton(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val shape = remember { searchBarShape(SearchBarPart.Button) }
    val surface = LocalSurface.current
    Box(
        modifier = modifier
            .size(LocalSearchBarHeight.current)
            .clip(shape)
            .surfaceFill(surface, shape)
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
        Box(
            Modifier.size(RoundButtonIconSize).semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
    }
}

/** A drawable glyph for the round button, tinted with the surface's text colour. */
@Composable
fun RoundButtonGlyph(iconRes: Int) {
    Image(
        painter = painterResource(iconRes),
        contentDescription = null,
        colorFilter = ColorFilter.tint(LocalSurface.current.content),
        modifier = Modifier.fillMaxSize(),
    )
}

/** The glyph currently shown in the round button. */
enum class RoundButtonIcon { Idle, Search }

/**
 * The bottom bar shared by the pages: search pill plus a round button. While the pill has text the
 * button shows a magnifier: tap runs [onSearch] (same as the keyboard's Search key) and long-press
 * runs [onSearchLongClick] (the list of search options). With an empty pill it shows [idleIcon] and
 * uses [onButton] / [onButtonLongClick].
 */
@Composable
fun BottomBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    hint: String,
    buttonDescription: String,
    onButton: () -> Unit,
    modifier: Modifier = Modifier,
    onButtonLongClick: (() -> Unit)? = null,
    idleIcon: @Composable () -> Unit,
    onSearchLongClick: (() -> Unit)? = null,
    searchDescription: String = "Search",
) {
    // Whitespace alone does not count as typing: the magnifier would have nothing to search.
    val typing = query.isNotBlank()
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        SearchBar(
            query = query,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
            hint = hint,
            modifier = Modifier.weight(1f),
        )
        // Same gap as between grid cards, so the pill and button read as one grouped block.
        Spacer(Modifier.width(CardSpacing))
        RoundButton(
            description = if (typing) searchDescription else buttonDescription,
            onClick = if (typing) onSearch else onButton,
            onLongClick = if (typing) onSearchLongClick else onButtonLongClick,
            icon = {
                Crossfade(
                    targetState = if (typing) RoundButtonIcon.Search else RoundButtonIcon.Idle,
                    animationSpec = tween(160),
                    label = "roundButtonIcon",
                ) { shown ->
                    when (shown) {
                        RoundButtonIcon.Search -> RoundButtonGlyph(R.drawable.ic_search)
                        RoundButtonIcon.Idle -> idleIcon()
                    }
                }
            },
        )
    }
}
