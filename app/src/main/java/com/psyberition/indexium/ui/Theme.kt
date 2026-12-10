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

/** Gap between neighbouring cards, both vertically and between the two columns. */
val CardSpacing = 6.dp

/** Side margin between cards and the screen edges. */
val CardHorizontalMargin = 12.dp

/** Padding inside each card, around the icon and label. */
val CardInnerHorizontalPadding = 10.dp
val CardInnerVerticalPadding = 10.dp

/** Gap between an app icon and its label. */
val CardIconLabelSpacing = 10.dp

/** App icon size inside a card. */
val CardIconSize = 44.dp

/** Tint of the frosted strip under the status bar (used with blur). */
val StatusBarFrostTint = Color.Black.copy(alpha = 0.25f)

/** Tint of the frosted strip on devices without blur (API < 31). */
val StatusBarFrostFallbackTint = Color.Black.copy(alpha = 0.55f)

/**
 * How far the frosted strip extends below the status bar. The blur is strongest at the top of the
 * screen and fades to nothing at the bottom of the strip. Was 10dp; ~3x lower so the fade is long
 * and gradual.
 */
val StatusBarFrostExtraHeight = 30.dp

/** Scroll distance after which the frost reaches full strength (eased). */
val StatusBarFrostScrollFadeDistance = 200.dp

private val IndexiumColors = darkColorScheme(
    primary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White,
)

@Composable
fun IndexiumTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = IndexiumColors, content = content)
}
