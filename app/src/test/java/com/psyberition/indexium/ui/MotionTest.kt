package com.psyberition.indexium.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    @Test fun removedAnimationsTurnMotionOff() {
        assertFalse(Motion.enabled(0f))
        assertTrue(Motion.enabled(1f))
        assertTrue(Motion.enabled(0.5f))
    }

    @Test fun selectedBeatsPressed() {
        assertEquals(Motion.SelectedScale, Motion.targetScale(selected = true, pressed = true), 0f)
        assertEquals(Motion.PressedScale, Motion.targetScale(selected = false, pressed = true), 0f)
        assertEquals(1f, Motion.targetScale(selected = false, pressed = false), 0f)
    }

    @Test fun arrivalStaggerIsCapped() {
        assertEquals(0, Motion.enterDelayMillis(0))
        assertTrue(Motion.enterDelayMillis(3) > Motion.enterDelayMillis(2))
        assertEquals(Motion.enterDelayMillis(10), Motion.enterDelayMillis(500))
        assertEquals(0, Motion.enterDelayMillis(-4))
    }

    @Test fun pressInStaysShort() {
        assertTrue(Motion.MaxPressInMillis <= 60)
    }
}
