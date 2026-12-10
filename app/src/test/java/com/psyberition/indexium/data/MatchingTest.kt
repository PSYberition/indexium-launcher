package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchingTest {
    private val apps = listOf("Calculator", "Camera", "Chrome", "Discord", "Maps", "Pix Material", "YouTube Music")

    @Test fun blankQueryKeepsEverything() {
        assertEquals(apps, filterByLabel(apps, "", { it }))
        assertEquals(apps, filterByLabel(apps, "   ", { it }))
    }

    @Test fun typingNarrowsTheList() {
        // The 0.3.x bug: results never changed as the query did. Each query must give its own list.
        assertEquals(listOf("Calculator", "Camera"), filterByLabel(apps, "ca", { it }))
        assertEquals(listOf("Camera"), filterByLabel(apps, "cam", { it }))
        assertEquals(emptyList<String>(), filterByLabel(apps, "zzz", { it }))
        assertEquals(apps, filterByLabel(apps, "", { it }))
    }

    @Test fun matchIsCaseInsensitiveAndAnywhere() {
        assertEquals(listOf("YouTube Music"), filterByLabel(apps, "TUBE", { it }))
    }

    @Test fun everyWordMustMatch() {
        assertEquals(listOf("YouTube Music"), filterByLabel(apps, "music you", { it }))
        assertEquals(emptyList<String>(), filterByLabel(apps, "music cam", { it }))
    }

    @Test fun prefixMatchesComeFirstOthersKeepOrder() {
        val list = listOf("Contact Card", "Calculator", "Discord Cat", "Scatter")
        assertEquals(listOf("Calculator", "Contact Card", "Discord Cat", "Scatter"), filterByLabel(list, "ca", { it }))
    }

    @Test fun extraLabelsFindTheOwner() {
        data class Contact(val name: String, val linked: List<String>)
        val contacts = listOf(Contact("Robert Smith", listOf("bobby#1234")), Contact("Ann", emptyList()))
        assertEquals(listOf(contacts[0]), filterByLabel(contacts, "bobby", { it.name }, { it.linked }))
        assertEquals(listOf(contacts[0]), filterByLabel(contacts, "robert", { it.name }, { it.linked }))
        assertEquals(emptyList<Contact>(), filterByLabel(contacts, "xyz", { it.name }, { it.linked }))
    }

    @Test fun suggestedMatchesByName() {
        assertTrue(isSuggestedMatch("Alex Rivera", "alex_r"))
        assertTrue(isSuggestedMatch("Alex Rivera", "Rivera"))
        assertTrue(isSuggestedMatch("Alex", "Alex Rivera"))
        assertFalse(isSuggestedMatch("Alex Rivera", "Calculator"))
        assertFalse(isSuggestedMatch("", "Alex"))
    }
}
