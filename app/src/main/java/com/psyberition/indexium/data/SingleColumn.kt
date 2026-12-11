package com.psyberition.indexium.data

/** Rules for the "Single column" setting, whose default depends on the screen size and font size. */
object SingleColumn {
    /** Devices whose effective width is below this get one column by default; wider ones get two. */
    const val TWO_COLUMN_MIN_WIDTH_DP = 400

    /**
     * Whether card lists use a single column. An explicit [stored] choice always wins; when the
     * setting was never set ([stored] is null), it is on when the effective width,
     * [smallestScreenWidthDp] (which does not change with rotation) divided by [fontScale], is below
     * [TWO_COLUMN_MIN_WIDTH_DP], and off otherwise. A large system font therefore defaults to one
     * column even on a wide screen.
     */
    fun resolve(stored: Boolean?, smallestScreenWidthDp: Int, fontScale: Float = 1f): Boolean =
        stored ?: (smallestScreenWidthDp / effectiveScale(fontScale) < TWO_COLUMN_MIN_WIDTH_DP)

    private fun effectiveScale(fontScale: Float): Float =
        if (fontScale.isFinite() && fontScale > 0f) fontScale else 1f

    /**
     * The stored explicit choice, or null when never set. 0.8.0 and 0.8.1 only wrote the key when
     * the user flipped the toggle, so a missing key from those versions means never set.
     */
    fun storedChoice(present: Boolean, value: Boolean): Boolean? = if (present) value else null
}
