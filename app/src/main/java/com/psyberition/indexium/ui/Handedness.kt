package com.psyberition.indexium.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign

/**
 * Which side the launcher leans to. Right by default: single-column cards and full-width lone cards
 * put the icon on the right edge with the label to its left, section headers and long-press menus
 * are right-aligned, and a lone dock icon sits on the right. "Left-handed" mirrors those.
 *
 * In the two-column grid the paired cards keep the outer-icon rule (left column icon left, right
 * column icon right) for both hands, so the icons stay on the screen edges.
 */
enum class Handedness {
    Right,
    Left,
    ;

    /** True when a full-width card puts its icon on the right edge. */
    val fullWidthIconOnRight: Boolean get() = this == Right

    /** Horizontal alignment towards the preferred side. */
    val horizontalAlignment: Alignment.Horizontal get() = if (this == Right) Alignment.End else Alignment.Start

    /** Text alignment towards the preferred side. */
    val textAlign: TextAlign get() = if (this == Right) TextAlign.End else TextAlign.Start
}

/** The current [Handedness], provided once at the root of the UI. */
val LocalHandedness = staticCompositionLocalOf { Handedness.Right }
