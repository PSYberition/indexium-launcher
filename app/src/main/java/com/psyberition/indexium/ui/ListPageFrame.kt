package com.psyberition.indexium.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Shared frame of the apps and settings pages: a bottom-anchored grid under the top and bottom
 * edge frost, and the search bar row above the keyboard / navigation bar.
 *
 * [grid] receives the frost modifier and content padding to apply to its grid. The bottom padding
 * sits before the first (bottom) row and keeps it above the search pill; the top padding is at
 * the far end of the list, which scrolls under the top frost. The frost is drawn by the grid
 * itself (a blurred copy of its own content).
 */
@Composable
fun ListPageFrame(
    bottomBar: @Composable () -> Unit,
    grid: @Composable (frost: Modifier, contentPadding: PaddingValues) -> Unit,
) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val bottomInset = WindowInsets.ime.union(WindowInsets.navigationBars)
        .asPaddingValues().calculateBottomPadding()

    // From the screen bottom to the top of the search pill.
    val searchAreaBottom = bottomInset + SearchBarBottomMargin + SearchBarHeight + CardSpacing * 2

    Box(Modifier.fillMaxSize()) {
        grid(
            Modifier.edgeFrost(
                topHeight = safe.calculateTopPadding() + TopFrostExtraHeight,
                bottomHeight = searchAreaBottom + BottomFrostExtraHeight,
            ),
            PaddingValues(
                top = safe.calculateTopPadding() + TopContentExtraPadding,
                bottom = searchAreaBottom,
            ),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = SearchBarSideMargin,
                    end = SearchBarSideMargin,
                    bottom = bottomInset + SearchBarBottomMargin,
                ),
        ) { bottomBar() }
    }
}
