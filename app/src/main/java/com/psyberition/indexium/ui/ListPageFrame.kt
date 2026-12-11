package com.psyberition.indexium.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Height the optional dock takes above the search pill, including its gap. */
internal fun dockSpace(hasDock: Boolean, dockHeight: Dp): Dp =
    if (hasDock && dockHeight > 0.dp) dockHeight + DockGap else 0.dp

/** From the screen bottom to the top of the search pill (and the dock above it): the grid's bottom padding. */
internal fun searchAreaHeight(bottomInset: Dp, searchBarHeight: Dp, dockSpace: Dp): Dp =
    bottomInset + SearchBarBottomMargin + searchBarHeight + dockSpace + CardSpacing * 2

/**
 * Shared frame of the apps and settings pages: a bottom-anchored grid under the top and bottom
 * edge frost, and the search bar row above the keyboard / navigation bar.
 *
 * [grid] receives the frost modifier and content padding to apply to its grid. The bottom padding
 * sits before the first (bottom) row and keeps it above the search pill; the top padding is at
 * the far end of the list, which scrolls under the top frost. The frost is drawn by the grid
 * itself (a blurred copy of its own content).
 *
 * The optional [dock] (of height [dockHeight]) sits directly above the search pill on the same
 * layer, outside the blurred grid, so it stays crisp; the grid's bottom padding clears it.
 */
@Composable
fun ListPageFrame(
    bottomBar: @Composable () -> Unit,
    dockHeight: Dp = 0.dp,
    dock: (@Composable () -> Unit)? = null,
    searchBarHeight: Dp = CompactSearchBarHeight,
    grid: @Composable (frost: Modifier, contentPadding: PaddingValues) -> Unit,
) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val bottomInset = WindowInsets.ime.union(WindowInsets.navigationBars)
        .asPaddingValues().calculateBottomPadding()

    // From the screen bottom to the top of the search pill.
    val dockSpace = dockSpace(dock != null, dockHeight)
    val searchAreaBottom = searchAreaHeight(bottomInset, searchBarHeight, dockSpace)

    CompositionLocalProvider(LocalSearchBarHeight provides searchBarHeight) {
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
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = bottomInset + SearchBarBottomMargin),
        ) {
            if (dockSpace > 0.dp) {
                dock?.invoke()
                Spacer(Modifier.height(DockGap))
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = SearchBarSideMargin)) { bottomBar() }
        }
    }
    }
}
