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
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.data.AppEntry

private const val GridColumns = 2

/**
 * Scrolling two-column grid of apps that fills from the bottom up, right to left. In A to Z order
 * the layout is:
 * ```
 * 4 3
 * 2 1
 * ```
 * App 1 (A) sits bottom-right, nearest the search bar; app 2 is bottom-left; app 3 above app 1,
 * and so on upward. Later letters are reached by scrolling up. A trailing odd app sits alone in
 * the right column of the top row.
 *
 * Implemented with reverseLayout = true (first item anchored at the bottom, initial scroll at the
 * bottom) over a re-ordered list of cells: within each pair the two apps are swapped so the
 * earlier one lands in the right column, and an odd last app gets an empty placeholder on its
 * left.
 *
 * Each app is a transparent rounded card (no fill; press ripple is clipped to the rounded shape).
 * Outer-icon rule by column, regardless of order: left-column cards put the icon on the outer
 * (left) edge with the label after it; right-column cards are mirrored, with the label
 * right-aligned and the icon on the outer (right) edge. Designed to be reused later as the app
 * drawer.
 */
@Composable
fun AppList(
    apps: List<AppEntry>,
    cachedIcon: (AppEntry) -> Bitmap?,
    loadIcon: suspend (AppEntry) -> Bitmap?,
    onAppClick: (AppEntry) -> Unit,
    iconEpoch: Int = 0,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyGridState = rememberLazyGridState(),
) {
    val cells = remember(apps) { bottomUpCells(apps) }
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
            key = { index, cell -> if (cell is GridCell.App) cell.entry.key else "placeholder-$index" },
            contentType = { _, cell -> if (cell is GridCell.App) "app" else "placeholder" },
        ) { index, cell ->
            when (cell) {
                is GridCell.App -> AppCard(
                    entry = cell.entry,
                    iconOnRight = index % GridColumns == GridColumns - 1,
                    cachedIcon = cachedIcon,
                    loadIcon = loadIcon,
                    iconEpoch = iconEpoch,
                    onClick = { onAppClick(cell.entry) },
                )
                GridCell.Placeholder -> Spacer(Modifier)
            }
        }
    }
}

/** A grid slot: an app, or an empty slot used to push a lone trailing app into the right column. */
@Immutable
private sealed interface GridCell {
    data class App(val entry: AppEntry) : GridCell
    data object Placeholder : GridCell
}

/**
 * Re-orders A to Z [apps] for a reversed two-column grid so the screen reads, bottom row first,
 * right to left: [b, a, d, c, ..., placeholder?, last]. See [AppList].
 */
private fun bottomUpCells(apps: List<AppEntry>): List<GridCell> {
    val cells = ArrayList<GridCell>(apps.size + 1)
    var i = 0
    while (i < apps.size) {
        val right = apps[i]
        val left = apps.getOrNull(i + 1)
        cells += if (left != null) GridCell.App(left) else GridCell.Placeholder
        cells += GridCell.App(right)
        i += GridColumns
    }
    return cells
}

@Composable
private fun AppCard(
    entry: AppEntry,
    iconOnRight: Boolean,
    cachedIcon: (AppEntry) -> Bitmap?,
    loadIcon: suspend (AppEntry) -> Bitmap?,
    iconEpoch: Int,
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
            AppIcon(entry, cachedIcon, loadIcon, iconEpoch, Modifier.size(CardIconSize))
        } else {
            AppIcon(entry, cachedIcon, loadIcon, iconEpoch, Modifier.size(CardIconSize))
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
    iconEpoch: Int,
    modifier: Modifier = Modifier,
) {
    // Wrap the bitmap once per load, not on every recomposition.
    val bitmap by produceState<ImageBitmap?>(
        initialValue = cachedIcon(entry)?.asImageBitmap(),
        entry.key, iconEpoch,
    ) {
        // After a pack change the old image stays until the new one is ready (no flicker).
        val fresh = cachedIcon(entry) ?: loadIcon(entry)
        if (fresh != null) value = fresh.asImageBitmap()
    }
    val icon = bitmap
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = modifier)
    } else {
        Spacer(modifier)
    }
}
