package com.psyberition.indexium.data

/** Rules for the "Large icons" setting, whose default depends on the screen size. */
object LargeIconsDefault {
    /** Devices whose smallest width is at least this (tablets, unfolded foldables) start with large icons. */
    const val LARGE_SCREEN_MIN_WIDTH_DP = 600

    /**
     * Whether icons are large. An explicit [stored] choice always wins; when the setting was never
     * set ([stored] is null), it is on for large screens: [smallestScreenWidthDp] (which does not
     * change with rotation) of at least [LARGE_SCREEN_MIN_WIDTH_DP].
     */
    fun resolve(stored: Boolean?, smallestScreenWidthDp: Int): Boolean =
        stored ?: (smallestScreenWidthDp >= LARGE_SCREEN_MIN_WIDTH_DP)
}
