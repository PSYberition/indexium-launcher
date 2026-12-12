package com.psyberition.indexium.ui

import com.psyberition.indexium.data.TutorialStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TagEditorTutorialTest {
    @Test fun theTagEditorHasItsOwnShortTutorial() {
        val steps = tutorialSteps(TutorialStore.TAG_EDITOR)
        assertTrue(steps.size in 2..3)
        assertTrue(steps.all { it.title.isNotBlank() && it.body.isNotBlank() })
    }

    @Test fun itIsSeparateFromTheBasicsTour() {
        assertTrue(tutorialSteps(TutorialStore.BASICS).none { it in tutorialSteps(TutorialStore.TAG_EDITOR) })
        assertEquals("tutorial_seen_tag_editor", TutorialStore.seenKey(TutorialStore.TAG_EDITOR))
    }
}
