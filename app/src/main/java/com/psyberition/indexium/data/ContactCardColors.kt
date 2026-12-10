package com.psyberition.indexium.data

import android.graphics.Bitmap
import androidx.palette.graphics.Palette

/**
 * Card colours for contacts when "Colored cards" is on. A contact with a photo gets a light pastel
 * derived from the photo (so the dark labels stay readable); a contact without one uses the surface
 * style's colour. Pure colour maths live here so they can be unit tested.
 */
object ContactCardColors {
    /** Swatches read from a contact photo (ARGB), any of them null when Palette found none. */
    data class Swatches(
        val lightVibrant: Int? = null,
        val vibrant: Int? = null,
        val dominant: Int? = null,
        val lightMuted: Int? = null,
        val muted: Int? = null,
    )

    /** How much the chosen swatch is mixed with white to make it a pastel. */
    private const val WHITE_MIX = 0.5f

    /** Light vibrant first (already pastel-ish), then vibrant, dominant, and the muted ones. */
    fun pickSwatch(s: Swatches): Int? =
        s.lightVibrant ?: s.vibrant ?: s.dominant ?: s.lightMuted ?: s.muted

    /** Mixes [color] halfway with white, keeping it opaque. */
    fun pastel(color: Int): Int {
        fun mix(c: Int) = (c + (255 - c) * WHITE_MIX).toInt().coerceIn(0, 255)
        val r = mix((color shr 16) and 0xFF)
        val g = mix((color shr 8) and 0xFF)
        val b = mix(color and 0xFF)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /** The pastel card colour for [swatches], or null when Palette found no usable swatch. */
    fun cardColor(swatches: Swatches): Int? = pickSwatch(swatches)?.let(::pastel)

    /** Reads the swatches of [photo] with Palette and returns the pastel card colour, or null. */
    fun fromPhoto(photo: Bitmap): Int? = runCatching {
        val p = Palette.from(photo).clearFilters().generate()
        cardColor(
            Swatches(
                lightVibrant = p.lightVibrantSwatch?.rgb,
                vibrant = p.vibrantSwatch?.rgb,
                dominant = p.dominantSwatch?.rgb,
                lightMuted = p.lightMutedSwatch?.rgb,
                muted = p.mutedSwatch?.rgb,
            ),
        )
    }.getOrNull()
}

/** What a contact card is filled with in "Colored cards" mode. */
sealed interface ContactCardFill {
    /** A pastel taken from the contact photo; dark label. */
    data class Photo(val color: Int) : ContactCardFill

    /** No photo (or no usable colour): the current surface style's fill and text colour. */
    data object Surface : ContactCardFill
}

/** Chooses the contact card fill: the photo pastel if there is one, else the surface style. */
fun contactCardFill(photoColor: Int?): ContactCardFill =
    if (photoColor != null) ContactCardFill.Photo(photoColor) else ContactCardFill.Surface
