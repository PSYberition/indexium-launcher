package com.psyberition.indexium.ui

import com.psyberition.indexium.data.TutorialStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialStepsTest {
    private val steps = tutorialSteps(TutorialStore.BASICS)

    @Test fun basicsStaysShort() {
        assertTrue(steps.size in 1..6)
    }

    @Test fun oneStepOffersContactsAndShortcuts() {
        val offering = steps.filter { TutorialAction.Contacts in it.actions }
        assertEquals(1, offering.size)
        assertEquals(listOf(TutorialAction.Contacts, TutorialAction.Shortcuts), offering.single().actions)
        assertTrue(offering.single().body.contains("default launcher"))
        assertTrue(offering.single().body.contains("contacts", ignoreCase = true))
    }

    @Test fun theFavoritesStepOffersFavoritesAndAnIconPack() {
        val favorites = steps.single { it.title == "Favorites" }
        assertEquals(listOf(TutorialAction.Favorites, TutorialAction.IconPack), favorites.actions)
    }

    @Test fun settingsIsStillTheLastStep() {
        assertEquals("Settings", steps.last().title)
    }
}
