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
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

// Layout in a 24x24 space, scaled from PSY's 512px sketch (glyph spans about 55-456 px).
/** Top-left corner of the 3x3 grid, cell side, cell pitch and cell corner radius. */
private const val GRID_ORIGIN = 2.6016f
private const val GRID_CELL = 5.2266f
private const val GRID_PITCH = 6.7969f
private const val GRID_CORNER = 1.0312f
/**
 * The diagonal cut is a transparent band of even width along x + y = 24 (top-right to bottom-left).
 * The grid is kept where x + y <= GRID_CUT; the cog is kept where x + y >= COG_CUT.
 */
private const val GRID_CUT = 22.859f
private const val COG_CUT = 25.047f

// Symmetric 8-tooth gear: centre (11.977, 11.977), body radius 7.148, tooth tips at 9.363,
// hub hole radius 2.93. Teeth point straight right, down, left and up, plus the four diagonals.
private const val COG_PATH =
    "M18.945,10.381L21.251,10.69L21.251,13.263L18.945,13.572A7.148,7.148 0 0,1 18.032,15.775" +
        "L19.445,17.625L17.625,19.445L15.775,18.032A7.148,7.148 0 0,1 13.572,18.945L13.263,21.251" +
        "L10.69,21.251L10.381,18.945A7.148,7.148 0 0,1 8.178,18.032L6.329,19.445L4.509,17.625" +
        "L5.921,15.775A7.148,7.148 0 0,1 5.009,13.572L2.702,13.263L2.702,10.69L5.009,10.381" +
        "A7.148,7.148 0 0,1 5.921,8.178L4.509,6.329L6.329,4.509L8.178,5.921A7.148,7.148 0 0,1 10.381,5.009" +
        "L10.69,2.702L13.263,2.702L13.572,5.009A7.148,7.148 0 0,1 15.775,5.921L17.625,4.509L19.445,6.329" +
        "L18.032,8.178A7.148,7.148 0 0,1 18.945,10.381Z" +
        "M14.906,11.977A2.93,2.93 0 1,1 9.047,11.977A2.93,2.93 0 1,1 14.906,11.977Z"

/**
 * The bottom bar's round-button icon (tap: app drawer, hold: Settings), after PSY's sketch: a 3x3
 * grid of rounded squares in the upper-left and an 8-tooth cog in the lower-right, split by a
 * transparent 45-degree band from the top-right to the bottom-left. The band clips three grid cells
 * into triangles and cuts the cog (and its hub hole) so only its lower-right half shows. Drawn in
 * the surface's text colour, so it is dark on Light and Flashbang.
 */
@Composable
fun SplitDrawerSettingsIcon(modifier: Modifier = Modifier) {
    val color = LocalSurface.current.content
    val cog = remember {
        PathParser().parsePathString(COG_PATH).toPath().apply { fillType = PathFillType.EvenOdd }
    }
    Canvas(modifier.fillMaxSize()) {
        val unit = size.minDimension / 24f
        val upperLeft = Path().apply {
            moveTo(0f, 0f)
            lineTo(GRID_CUT * unit, 0f)
            lineTo(0f, GRID_CUT * unit)
            close()
        }
        clipPath(upperLeft) {
            for (i in 0..2) {
                for (j in 0..2) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset((GRID_ORIGIN + i * GRID_PITCH) * unit, (GRID_ORIGIN + j * GRID_PITCH) * unit),
                        size = Size(GRID_CELL * unit, GRID_CELL * unit),
                        cornerRadius = CornerRadius(GRID_CORNER * unit),
                    )
                }
            }
        }
        val lowerRight = Path().apply {
            moveTo(24f * unit, (COG_CUT - 24f) * unit)
            lineTo(24f * unit, 24f * unit)
            lineTo((COG_CUT - 24f) * unit, 24f * unit)
            close()
        }
        clipPath(lowerRight) {
            scale(scale = unit, pivot = Offset.Zero) {
                drawPath(cog, color)
            }
        }
    }
}
