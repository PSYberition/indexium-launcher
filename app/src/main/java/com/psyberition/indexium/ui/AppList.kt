package com.psyberition.indexium.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.data.AppEntry

private const val GridColumns = 2

/**
 * Scrolling two-column grid of apps, A to Z left to right, row by row. Each app is a
 * transparent rounded card (no fill; press ripple is clipped to the rounded shape). Cards in the left column put the icon on the outer (left) edge with the label
 * after it; cards in the right column are mirrored, with the label right-aligned and the icon
 * on the outer (right) edge. Designed to be reused later as the app drawer.
 */
@Composable
fun AppList(
    apps: List<AppEntry>,
    cachedIcon: (AppEntry) -> Bitmap?,
    loadIcon: suspend (AppEntry) -> Bitmap?,
    onAppClick: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyGridState = rememberLazyGridState(),
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(GridColumns),
        modifier = modifier.fillMaxSize(),
        state = state,
        contentPadding = PaddingValues(
            start = CardHorizontalMargin,
            end = CardHorizontalMargin,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        horizontalArrangement = Arrangement.spacedBy(CardSpacing),
        verticalArrangement = Arrangement.spacedBy(CardSpacing),
    ) {
        itemsIndexed(apps, key = { _, entry -> entry.key }) { index, entry ->
            AppCard(
                entry = entry,
                iconOnRight = index % GridColumns == GridColumns - 1,
                cachedIcon = cachedIcon,
                loadIcon = loadIcon,
                onClick = { onAppClick(entry) },
            )
        }
    }
}

@Composable
private fun AppCard(
    entry: AppEntry,
    iconOnRight: Boolean,
    cachedIcon: (AppEntry) -> Bitmap?,
    loadIcon: suspend (AppEntry) -> Bitmap?,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(CardCornerRadius)
    Row(
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = CardInnerHorizontalPadding, vertical = CardInnerVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconOnRight) {
            AppLabel(entry.label, TextAlign.End, Modifier.weight(1f))
            Spacer(Modifier.width(CardIconLabelSpacing))
            AppIcon(entry, cachedIcon, loadIcon, Modifier.size(CardIconSize))
        } else {
            AppIcon(entry, cachedIcon, loadIcon, Modifier.size(CardIconSize))
            Spacer(Modifier.width(CardIconLabelSpacing))
            AppLabel(entry.label, TextAlign.Start, Modifier.weight(1f))
        }
    }
}

@Composable
private fun AppLabel(label: String, textAlign: TextAlign, modifier: Modifier = Modifier) {
    Text(
        text = label,
        modifier = modifier,
        color = CardTextColor,
        style = MaterialTheme.typography.bodyLarge.copy(shadow = LabelShadow),
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun AppIcon(
    entry: AppEntry,
    cachedIcon: (AppEntry) -> Bitmap?,
    loadIcon: suspend (AppEntry) -> Bitmap?,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState(initialValue = cachedIcon(entry), entry.key) {
        if (value == null) value = loadIcon(entry)
    }
    val icon = bitmap
    if (icon != null) {
        Image(bitmap = icon.asImageBitmap(), contentDescription = null, modifier = modifier)
    } else {
        Spacer(modifier)
    }
}
