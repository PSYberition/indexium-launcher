package com.psyberition.indexium.data

/** Rules for the "Single column" setting, whose default depends on the screen size. */
object SingleColumn {
    /** Devices whose smallest width is below this get one column by default; wider ones get two. */
    const val TWO_COLUMN_MIN_WIDTH_DP = 400

    /**
     * Whether card lists use a single column. An explicit [stored] choice always wins; when the
     * setting was never set ([stored] is null), it is on below [TWO_COLUMN_MIN_WIDTH_DP] of
     * [smallestScreenWidthDp] (which does not change with rotation) and off otherwise.
     */
    fun resolve(stored: Boolean?, smallestScreenWidthDp: Int): Boolean =
        stored ?: (smallestScreenWidthDp < TWO_COLUMN_MIN_WIDTH_DP)

    /**
     * The stored explicit choice, or null when never set. 0.8.0 and 0.8.1 only wrote the key when
     * the user flipped the toggle, so a missing key from those versions means never set.
     */
    fun storedChoice(present: Boolean, value: Boolean): Boolean? = if (present) value else null
}
