package com.psyberition.indexium.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.data.AppEntry

/**
 * Scrolling list of apps: one rounded pastel card (icon + label) per app. Designed to be
 * reused later as the app drawer inside a larger home layout.
 */
@Composable
fun AppList(
    apps: List<AppEntry>,
    cachedIcon: (AppEntry) -> Bitmap?,
    loadIcon: suspend (AppEntry) -> Bitmap?,
    onAppClick: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyListState = rememberLazyListState(),
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = state,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(CardSpacing),
    ) {
        items(apps, key = { it.key }) { entry ->
            AppRow(
                entry = entry,
                cachedIcon = cachedIcon,
                loadIcon = loadIcon,
                onClick = { onAppClick(entry) },
            )
        }
    }
}

@Composable
private fun AppRow(
    entry: AppEntry,
    cachedIcon: (AppEntry) -> Bitmap?,
    loadIcon: suspend (AppEntry) -> Bitmap?,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(CardCornerRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CardHorizontalMargin)
            .clip(shape)
            .background(CardColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(entry, cachedIcon, loadIcon, Modifier.size(44.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            text = entry.label,
            color = CardTextColor,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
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
