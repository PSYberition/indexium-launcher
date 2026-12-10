package com.psyberition.indexium.ui

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/** Which screen edge a frost strip is anchored to (where it is strongest). */
enum class FrostEdge { Top, Bottom }

/** Smooth S-curve used for the vertical fade of both the blur and the scrim. */
private val FrostEasing: Easing = EaseInOut

/** Number of gradient stops used to sample [FrostEasing]. */
private const val FrostGradientStops = 24

/**
 * How strong the frost is at [fraction] of the way from the screen edge (0) to the inner end of
 * the strip (1): 1 at the edge, 0 at the inner end, shaped by [FrostEasing].
 */
private fun edgeIntensity(fraction: Float): Float = 1f - FrostEasing.transform(fraction)

/**
 * Scrim gradient that is [edgeColor] at the screen edge and transparent at the inner end.
 * [edgeAtTop] says which end of the strip touches the screen edge.
 */
private fun easedEdgeScrim(edgeColor: Color, edgeAtTop: Boolean): Brush {
    val stops = Array(FrostGradientStops + 1) { i ->
        val t = i / FrostGradientStops.toFloat()
        val fromEdge = if (edgeAtTop) t else 1f - t
        t to edgeColor.copy(alpha = edgeColor.alpha * edgeIntensity(fromEdge))
    }
    return Brush.verticalGradient(colorStops = stops)
}

/**
 * Frosted strip anchored to the top or bottom screen edge that blurs the grid scrolling underneath.
 * Always on and purely position-based: blur and scrim are strongest at the screen edge and ease
 * smoothly to zero at the inner end of the strip, like the Grok chat fade.
 *
 * Haze's verticalGradient runs from startY (top of the strip, default 0) to endY (bottom of the
 * strip, default infinity), so a top strip uses startIntensity = 1 / endIntensity = 0 and a bottom
 * strip uses the reverse. The caller sizes the strip with [modifier] (fillMaxWidth + height).
 * On API < 31 Haze falls back to a translucent tint without blur, masked by the same fade.
 */
@Composable
fun EdgeFrost(
    hazeState: HazeState,
    edge: FrostEdge,
    modifier: Modifier = Modifier,
    blurRadius: Dp = EdgeFrostBlurRadius,
    scrimEdgeAlpha: Float = EdgeFrostScrimEdgeAlpha,
) {
    val edgeAtTop = edge == FrostEdge.Top
    val scrim = remember(edgeAtTop, scrimEdgeAlpha) {
        easedEdgeScrim(Color.Black.copy(alpha = scrimEdgeAlpha), edgeAtTop)
    }

    Spacer(
        modifier = modifier
            .hazeEffect(state = hazeState) {
                this.blurRadius = blurRadius
                noiseFactor = 0f
                tints = listOf(HazeTint(EdgeFrostTint))
                // The fallback tint is a flat colour; mask it with the same eased fade.
                fallbackTint = HazeTint(EdgeFrostFallbackTint)
                progressive = HazeProgressive.verticalGradient(
                    easing = FrostEasing,
                    startIntensity = if (edgeAtTop) 1f else 0f,
                    endIntensity = if (edgeAtTop) 0f else 1f,
                )
            }
            .drawBehind { drawRect(brush = scrim) },
    )
}
