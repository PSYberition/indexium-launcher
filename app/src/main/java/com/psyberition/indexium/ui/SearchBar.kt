package com.psyberition.indexium.ui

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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R

private val SearchBarHorizontalPadding = 18.dp
private val SearchIconSize = 24.dp
private val RoundButtonIconSize = 24.dp
private val SearchIconTextSpacing = 12.dp

/**
 * Pill-shaped search field for the bottom of the home screen. Dark translucent pill sitting over
 * the bottom edge frost of the app grid. White text and hint with a subtle shadow.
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
                Image(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(surface.content),
                    modifier = Modifier.size(SearchIconSize),
                )
                Spacer(Modifier.width(SearchIconTextSpacing))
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
    iconRes: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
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
        Image(
            painter = painterResource(iconRes),
            contentDescription = description,
            colorFilter = ColorFilter.tint(surface.content),
            modifier = Modifier.size(RoundButtonIconSize),
        )
    }
}

/** The bottom bar shared by the apps and settings pages: search pill plus a round button. */
@Composable
fun BottomBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    hint: String,
    buttonIcon: Int,
    buttonDescription: String,
    onButton: () -> Unit,
    modifier: Modifier = Modifier,
    onButtonLongClick: (() -> Unit)? = null,
) {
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
        RoundButton(buttonIcon, buttonDescription, onButton, onLongClick = onButtonLongClick)
    }
}
