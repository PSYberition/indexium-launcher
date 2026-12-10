package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContactCardColorsTest {
    private val lightVibrant = 0xFFFF8080.toInt()
    private val vibrant = 0xFF00FF00.toInt()
    private val dominant = 0xFF0000FF.toInt()
    private val lightMuted = 0xFFFFFF00.toInt()
    private val muted = 0xFF00FFFF.toInt()

    @Test fun pickSwatchPrefersLightVibrantThenVibrantThenDominantThenMuted() {
        val all = ContactCardColors.Swatches(lightVibrant, vibrant, dominant, lightMuted, muted)
        assertEquals(lightVibrant, ContactCardColors.pickSwatch(all))
        assertEquals(vibrant, ContactCardColors.pickSwatch(all.copy(lightVibrant = null)))
        assertEquals(dominant, ContactCardColors.pickSwatch(all.copy(lightVibrant = null, vibrant = null)))
        assertEquals(lightMuted, ContactCardColors.pickSwatch(all.copy(lightVibrant = null, vibrant = null, dominant = null)))
        assertEquals(muted, ContactCardColors.pickSwatch(ContactCardColors.Swatches(muted = muted)))
    }

    @Test fun noSwatchesMeansNoColourSoTheSurfaceStyleIsUsed() {
        assertNull(ContactCardColors.pickSwatch(ContactCardColors.Swatches()))
        assertNull(ContactCardColors.cardColor(ContactCardColors.Swatches()))
        assertEquals(ContactCardFill.Surface, contactCardFill(null))
    }

    @Test fun pastelMixesHalfwayWithWhiteAndStaysOpaque() {
        assertEquals(0xFF7F7F7F.toInt(), ContactCardColors.pastel(0xFF000000.toInt()))
        assertEquals(0xFFFFFFFF.toInt(), ContactCardColors.pastel(0xFFFFFFFF.toInt()))
        assertEquals(0xFF7FFF7F.toInt(), ContactCardColors.pastel(0xFF00FF00.toInt()))
    }

    @Test fun photoColourGivesAPhotoFill() {
        val color = ContactCardColors.cardColor(ContactCardColors.Swatches(vibrant = vibrant))
        assertEquals(0xFF7FFF7F.toInt(), color)
        assertEquals(ContactCardFill.Photo(0xFF7FFF7F.toInt()), contactCardFill(color))
    }
}
