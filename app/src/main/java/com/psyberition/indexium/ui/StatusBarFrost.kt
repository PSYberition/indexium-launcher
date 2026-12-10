package com.psyberition.indexium.ui

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private val FrostBlurRadius = 28.dp

/** Extra scrim over the blur so sharp cards never read through the status bar. */
private val FrostScrimTopAlpha = 0.30f

/** Smooth S-curve used for both the vertical fade and the scroll fade-in. */
private val FrostEasing: Easing = EaseInOut

/** Number of gradient stops used to sample [FrostEasing] for the scrim. */
private const val FrostGradientStops = 16

/**
 * Vertical gradient that is [topColor] at the top and transparent at the bottom, following
 * [FrostEasing] so the fade is smooth rather than a hard edge.
 */
private fun easedTopFade(topColor: Color): Brush {
    val stops = Array(FrostGradientStops + 1) { i ->
        val t = i / FrostGradientStops.toFloat()
        val intensity = 1f - FrostEasing.transform(t)
        t to topColor.copy(alpha = topColor.alpha * intensity)
    }
    return Brush.verticalGradient(colorStops = stops)
}

/**
 * Frosted strip over the status bar plus [StatusBarFrostExtraHeight] that blurs the grid scrolling
 * underneath it. The effect is strongest at the very top and eases smoothly to zero at the bottom
 * edge of the strip. Its overall strength fades in (eased) from 0 at the top of the grid to full
 * after [StatusBarFrostScrollFadeDistance] of scrolling. On API < 31 Haze falls back to a
 * translucent tint without blur.
 */
@Composable
fun StatusBarFrost(
    hazeState: HazeState,
    gridState: LazyGridState,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val fullAtPx = with(density) { StatusBarFrostScrollFadeDistance.toPx() }

    // Read inside the style block / layer block, so scrolling redraws without recomposing.
    val progress = remember(gridState, fullAtPx) {
        derivedStateOf {
            val linear = if (gridState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (gridState.firstVisibleItemScrollOffset / fullAtPx).coerceIn(0f, 1f)
            }
            FrostEasing.transform(linear)
        }
    }

    val scrim = remember { easedTopFade(Color.Black.copy(alpha = FrostScrimTopAlpha)) }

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
                // The fallback tint is a flat colour; mask it with the same eased fade.
                fallbackTint = HazeTint(StatusBarFrostFallbackTint)
                progressive = HazeProgressive.verticalGradient(
                    easing = FrostEasing,
                    startIntensity = 1f,
                    endIntensity = 0f,
                )
                alpha = progress.value
            }
            .drawBehind { drawRect(brush = scrim, alpha = progress.value) },
    )
}
