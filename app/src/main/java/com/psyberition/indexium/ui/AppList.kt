package com.psyberition.indexium.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.data.AppEntry

/**
 * The scrolling two-column list of apps, laid out bottom-up and right to left by [BottomUpGrid]
 * (app 1, the A, is bottom-right).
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
    iconSize: Dp = CardIconSize,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyGridState = rememberLazyGridState(),
) {
    BottomUpGrid(
        items = apps,
        key = { it.key },
        modifier = modifier,
        contentPadding = contentPadding,
        state = state,
    ) { app, iconOnRight ->
        AppCard(
            entry = app,
            iconOnRight = iconOnRight,
            iconSize = iconSize,
            cachedIcon = cachedIcon,
            loadIcon = loadIcon,
            iconEpoch = iconEpoch,
            onClick = { onAppClick(app) },
        )
    }
}

@Composable
private fun AppCard(
    entry: AppEntry,
    iconOnRight: Boolean,
    iconSize: Dp,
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
            AppIcon(entry, cachedIcon, loadIcon, iconEpoch, Modifier.size(iconSize))
        } else {
            AppIcon(entry, cachedIcon, loadIcon, iconEpoch, Modifier.size(iconSize))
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
