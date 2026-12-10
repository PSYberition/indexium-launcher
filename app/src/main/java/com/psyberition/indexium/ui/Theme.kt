package com.psyberition.indexium.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.dp

// Core visual constants. Tweak these to restyle the launcher.

/** Pastel pink fill of each app card. Kept for if card backgrounds return; not drawn for now. */
val CardColor = Color(0xFFF8C8DC)

/** Label colour. White, with [LabelShadow] for readability over the wallpaper. */
val CardTextColor = Color.White

/** Subtle dark shadow behind app labels and search text. */
val LabelShadowColor = Color.Black.copy(alpha = 0.6f)
val LabelShadowBlurRadius = 6f
val LabelShadowOffsetY = 2f

/** The shadow applied to labels over the wallpaper. */
val LabelShadow = Shadow(
    color = LabelShadowColor,
    offset = Offset(0f, LabelShadowOffsetY),
    blurRadius = LabelShadowBlurRadius,
)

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
 * screen and fades to nothing at the bottom of the strip. Was 10dp, then 30dp; doubled again to
 * 60dp for a longer, more gradual fade.
 */
val StatusBarFrostExtraHeight = 60.dp

/**
 * Extra space between the status bar and the first row of apps at rest. Half of the 30dp added
 * last time, so the first row starts partly under the weak lower part of the frost.
 */
val TopContentExtraPadding = 15.dp

/** Height of the bottom search pill. */
val SearchBarHeight = 52.dp

/** Side margin and gap above the navigation bar / keyboard for the search pill. */
val SearchBarSideMargin = 12.dp
val SearchBarBottomMargin = 12.dp

/** Tint of the search pill's frosted background. */
val SearchBarTint = Color.Black.copy(alpha = 0.35f)

/** Tint of the search pill on devices without blur (API < 31). */
val SearchBarFallbackTint = Color.Black.copy(alpha = 0.6f)

private val IndexiumColors = darkColorScheme(
    primary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White,
)

@Composable
fun IndexiumTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = IndexiumColors, content = content)
}
