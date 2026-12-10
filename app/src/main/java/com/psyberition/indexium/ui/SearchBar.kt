package com.psyberition.indexium.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R

private val SearchBarHorizontalPadding = 18.dp
private val SearchIconSize = 22.dp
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
    val shape = RoundedCornerShape(percent = 50)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = Color.White,
        shadow = LabelShadow,
    )
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .height(LocalSearchBarHeight.current),
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(Color.White),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    
                    .background(SearchBarTint)
                    .padding(horizontal = SearchBarHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier.size(SearchIconSize),
                )
                Spacer(Modifier.width(SearchIconTextSpacing))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = hint,
                            style = textStyle.copy(color = Color.White.copy(alpha = 0.75f)),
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
    Box(
        modifier = modifier
            .size(LocalSearchBarHeight.current)
            .clip(CircleShape)
            .background(SearchBarTint)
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
            colorFilter = ColorFilter.tint(Color.White),
            modifier = Modifier.size(24.dp),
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
        Spacer(Modifier.width(SearchBarSideMargin))
        RoundButton(buttonIcon, buttonDescription, onButton, onLongClick = onButtonLongClick)
    }
}
