package com.psyberition.indexium.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

// Material Symbols settings cog (Apache-2.0), 24x24 viewport.
private const val SETTINGS_COG_PATH =
    "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32" +
        "c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84" +
        "c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87" +
        "C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61" +
        "l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84" +
        "c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32" +
        "c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6" +
        "S13.98,15.6 12,15.6z"

// Layout in a 24x24 space, matching PSY's sketch (preview: icon-preview/split-v2.png).
/** Top-left corner and side of the 2x2 grid of squares. */
private const val GRID_ORIGIN = 2.5f
private const val GRID_SIDE = 8.5f
/** Centre of the cog; it sits just below-right of the divider (x + y = 24), which cuts it. */
private const val COG_CENTER = 14.5f
private const val COG_SCALE = 0.62f
/** The divider runs from (DIVIDER_START, 24 - DIVIDER_START) at the bottom-left to the top-right. */
private const val DIVIDER_START = 1f
private const val DIVIDER_END = 23f
private const val DIVIDER_WIDTH = 1.2f

/**
 * History's round-button icon, after PSY's sketch: no enclosing circle. A 2x2 grid of four small
 * squares sits in the top-left (tap: app drawer); a single diagonal divider runs from the bottom-left
 * up to the top-right through the middle; a cog sits in the bottom-right (hold: Settings), cut by the
 * divider so only its lower-right half shows, teeth pointing outwards. Drawn in the surface's text
 * colour, so it is dark on Light and Flashbang.
 */
@Composable
fun SplitDrawerSettingsIcon(modifier: Modifier = Modifier) {
    val color = LocalSurface.current.content
    val cog = remember { PathParser().parsePathString(SETTINGS_COG_PATH).toPath() }
    Canvas(modifier.fillMaxSize()) {
        val unit = size.minDimension / 24f
        // Bottom-right half-plane of the divider line x + y = 24.
        val lowerRight = Path().apply {
            moveTo(24f * unit, 0f)
            lineTo(24f * unit, 24f * unit)
            lineTo(0f, 24f * unit)
            close()
        }
        clipPath(lowerRight) {
            val s = COG_SCALE
            translate(left = (COG_CENTER - 12f * s) * unit, top = (COG_CENTER - 12f * s) * unit) {
                scale(scale = s * unit, pivot = Offset.Zero) {
                    drawPath(cog, color)
                }
            }
        }
        drawLine(
            color = color,
            start = Offset(DIVIDER_START * unit, (24f - DIVIDER_START) * unit),
            end = Offset(DIVIDER_END * unit, (24f - DIVIDER_END) * unit),
            strokeWidth = DIVIDER_WIDTH * unit,
            cap = StrokeCap.Round,
        )
        val cell = GRID_SIDE / 2f
        val square = cell * 0.74f
        val inset = (cell - square) / 2f
        for (i in 0..1) {
            for (j in 0..1) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset((GRID_ORIGIN + i * cell + inset) * unit, (GRID_ORIGIN + j * cell + inset) * unit),
                    size = Size(square * unit, square * unit),
                    cornerRadius = CornerRadius(0.6f * unit),
                )
            }
        }
    }
}
