package com.psyberition.indexium

import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import com.psyberition.indexium.ui.Handedness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandednessTest {
    @Test fun rightHandedPutsFullWidthIconsAndContentOnTheRight() {
        assertTrue(Handedness.Right.fullWidthIconOnRight)
        assertEquals(Alignment.End, Handedness.Right.horizontalAlignment)
        assertEquals(TextAlign.End, Handedness.Right.textAlign)
    }

    @Test fun leftHandedMirrorsToTheLeft() {
        assertFalse(Handedness.Left.fullWidthIconOnRight)
        assertEquals(Alignment.Start, Handedness.Left.horizontalAlignment)
        assertEquals(TextAlign.Start, Handedness.Left.textAlign)
    }
}
