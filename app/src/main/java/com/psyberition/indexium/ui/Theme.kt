package com.psyberition.indexium.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Core visual constants. Tweak these to restyle the launcher.

/** Pastel pink fill of each app card. */
val CardColor = Color(0xFFF8C8DC)

/** Label colour on the pink cards. */
val CardTextColor = Color(0xFF2A1B24)

/** Corner rounding of each app card. */
val CardCornerRadius = 20.dp

/** Vertical gap between cards. */
val CardSpacing = 6.dp

/** Side margin between cards and the screen edges. */
val CardHorizontalMargin = 12.dp

/** Tint of the frosted strip under the status bar (used with blur). */
val StatusBarFrostTint = Color.Black.copy(alpha = 0.25f)

/** Tint of the frosted strip on devices without blur (API < 31). */
val StatusBarFrostFallbackTint = Color.Black.copy(alpha = 0.55f)

/** How far the frosted strip extends below the status bar. */
val StatusBarFrostExtraHeight = 10.dp

private val IndexiumColors = darkColorScheme(
    primary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White,
)

@Composable
fun IndexiumTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = IndexiumColors, content = content)
}
