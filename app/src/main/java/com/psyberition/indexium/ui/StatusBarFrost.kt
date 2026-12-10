package com.psyberition.indexium.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private val FrostBlurRadius = 28.dp

/** Scroll distance after which the frost reaches full strength (about one card). */
private val FrostFullAt = 70.dp

/** Extra scrim over the blur so sharp cards never read through the status bar. */
private val FrostScrimTopAlpha = 0.30f

/**
 * Frosted strip over the status bar (plus [StatusBarFrostExtraHeight]) that blurs the list
 * scrolling underneath it. The effect is strongest at the top and fades out downward, and its
 * overall strength fades in from 0 at the top of the list to full after about one card's height
 * of scrolling. On API < 31 Haze falls back to a translucent tint without blur.
 */
@Composable
fun StatusBarFrost(
    hazeState: HazeState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val fullAtPx = with(density) { FrostFullAt.toPx() }

    // Read inside the style block / layer block, so scrolling redraws without recomposing.
    val progress = remember(listState, fullAtPx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / fullAtPx).coerceIn(0f, 1f)
            }
        }
    }

    val scrim = remember {
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = FrostScrimTopAlpha),
            0.6f to Color.Black.copy(alpha = FrostScrimTopAlpha * 0.6f),
            1f to Color.Transparent,
        )
    }

    val height = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() +
        StatusBarFrostExtraHeight

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .hazeEffect(state = hazeState) {
                blurRadius = FrostBlurRadius
                noiseFactor = 0f
                tints = listOf(HazeTint(StatusBarFrostTint))
                fallbackTint = HazeTint(StatusBarFrostFallbackTint)
                progressive = HazeProgressive.verticalGradient(
                    startIntensity = 1f,
                    endIntensity = 0f,
                )
                alpha = progress.value
            }
            .drawBehind { drawRect(brush = scrim, alpha = progress.value) },
    )
}
