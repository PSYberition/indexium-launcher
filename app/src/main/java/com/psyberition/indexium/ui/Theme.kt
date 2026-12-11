package com.psyberition.indexium.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.Dp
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

/** Corner rounding where a card touches another one (see [cardCorners]). */
val CardInnerCornerRadius = 6.dp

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

/** App icon size when "Large icons" is on. The card grows to fit. */
val CardIconSizeLarge = 56.dp

// ---- Edge frost (top and bottom), modelled on the Grok chat fade ----
// Each strip is a progressive blur plus a dark scrim, both strongest at the screen edge and easing
// smoothly to zero at the inner end of the strip.

/** Blur radius of the edge frost at full strength (at the screen edge). Was 28dp. */
val EdgeFrostBlurRadius = 44.dp

/** How far the top frost reaches below the status bar. Was 60dp. */
val TopFrostExtraHeight = 140.dp

/** How far the bottom frost reaches above the search pill (and its margins/insets). */
val BottomFrostExtraHeight = 100.dp

/** Darkness of the scrim at the screen edge, fading to 0 at the inner end of the strip. */
val EdgeFrostScrimEdgeAlpha = 0.58f

/** Tint inside the blur itself at full strength (devices with blur, API 31+). */
val EdgeFrostTint = Color.Black.copy(alpha = 0.10f)

/** Tint of the frost on devices without blur (API < 31). */
val EdgeFrostFallbackTint = Color.Black.copy(alpha = 0.55f)

/**
 * Extra space between the status bar and the last row of apps (the far end of the list, which
 * starts at the bottom). Lets that row scroll clear of the top frost.
 */
val TopContentExtraPadding = 15.dp

/** Height of the bottom search pill in "Compact search bar" mode (the default is the card height). */
val CompactSearchBarHeight = 52.dp

/** Height of the bottom search pill and its round button on the current page. */
val LocalSearchBarHeight = staticCompositionLocalOf { CompactSearchBarHeight }

/** The search pill height: the grid card height (normal or large icons), or [CompactSearchBarHeight]. */
@Composable
fun searchBarHeight(iconLarge: Boolean, compact: Boolean): Dp =
    if (compact) CompactSearchBarHeight else maxOf(CompactSearchBarHeight, cardHeight(if (iconLarge) CardIconSizeLarge else CardIconSize))

/** Gap between the favorites dock and the search pill below it. */
val DockGap = 14.dp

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
