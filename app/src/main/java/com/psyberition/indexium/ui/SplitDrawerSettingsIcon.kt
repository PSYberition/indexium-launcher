package com.psyberition.indexium.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

// Material Symbols paths (Apache-2.0), 24x24 viewport.
private const val APPS_GRID_PATH =
    "M4,8h4V4H4v4zM10,20h4v-4h-4v4zM4,20h4v-4H4v4zM4,14h4v-4H4v4zM10,14h4v-4h-4v4zM16,4v4h4V4h-4zM10,8h4V4h-4v4zM16,14h4v-4h-4v4zM16,20h4v-4h-4v4z"
private const val SETTINGS_COG_PATH =
    "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32" +
        "c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84" +
        "c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87" +
        "C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61" +
        "l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84" +
        "c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32" +
        "c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6" +
        "S13.98,15.6 12,15.6z"

/** How much of the 24-unit glyph each small glyph uses inside its half. */
private const val GLYPH_SCALE = 0.46f

/**
 * History's round-button icon: a circle split along the diagonal from top-left to bottom-right, with
 * a small app-grid glyph in the top-right half (tap: app drawer) and a small cog in the bottom-left
 * half (hold: Settings). Drawn in the surface's text colour, so it is dark on Light and Flashbang.
 */
@Composable
fun SplitDrawerSettingsIcon(modifier: Modifier = Modifier) {
    val color = LocalSurface.current.content
    val grid = remember { PathParser().parsePathString(APPS_GRID_PATH).toPath() }
    val cog = remember { PathParser().parsePathString(SETTINGS_COG_PATH).toPath() }
    Canvas(modifier.fillMaxSize()) {
        val unit = size.minDimension / 24f
        val circle = Path().apply { addOval(Rect(Offset.Zero, size)) }
        clipPath(circle) {
            // The split: from just inside the top-left of the circle to just inside the bottom-right.
            drawLine(
                color = color.copy(alpha = 0.6f),
                start = Offset(2.6f * unit, 2.6f * unit),
                end = Offset(21.4f * unit, 21.4f * unit),
                strokeWidth = 1f * unit,
            )
            drawGlyph(grid, color, centerX = 16f, centerY = 8f, unit = unit)
            drawGlyph(cog, color, centerX = 8f, centerY = 16f, unit = unit)
        }
        // Outline of the circle ties the two halves together.
        drawCircle(
            color = color.copy(alpha = 0.7f),
            radius = size.minDimension / 2f - 0.6f * unit,
            style = Stroke(width = 1.2f * unit),
        )
    }
}

private fun DrawScope.drawGlyph(path: Path, color: Color, centerX: Float, centerY: Float, unit: Float) {
    // The glyph is 24 units; scale it and move its centre to (centerX, centerY) in 24-unit space.
    val s = GLYPH_SCALE
    translate(left = (centerX - 12f * s) * unit, top = (centerY - 12f * s) * unit) {
        scale(scale = s * unit, pivot = Offset.Zero) {
            drawPath(path, color)
        }
    }
}
