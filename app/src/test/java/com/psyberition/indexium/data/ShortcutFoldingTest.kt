package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutFoldingTest {
    private val whatsapp = "com.whatsapp"
    private val jane = FoldContact("contact:jane", "Jane Doe")
    private val mom = FoldContact("contact:mom", "Mom")
    private fun shortcut(label: String, pkg: String = whatsapp, id: String = label) =
        FoldShortcut("shortcut:$pkg/$id#0", label, pkg)

    @Test fun classifiesByLabelWordsThenAppThenCategory() {
        assertEquals(ContactAction.Call, ShortcutFolding.classify("Call Jane Doe", whatsapp))
        assertEquals(ContactAction.Call, ShortcutFolding.classify("Video call Jane", whatsapp))
        assertEquals(ContactAction.Message, ShortcutFolding.classify("Message Jane", "com.example.dialer"))
        assertEquals(ContactAction.Message, ShortcutFolding.classify("Voice message to Jane", whatsapp))
        assertEquals(ContactAction.Call, ShortcutFolding.classify("Jane Doe", "com.google.android.dialer"))
        assertEquals(ContactAction.Message, ShortcutFolding.classify("Jane Doe", "com.google.android.apps.messaging"))
        assertEquals(ContactAction.Message, ShortcutFolding.classify("Jane Doe", "org.signal.messenger"))
        assertEquals(ContactAction.Message, ShortcutFolding.classify("Jane Doe", "com.unknown.chat", setOf("android.shortcut.conversation")))
    }

    @Test fun shortcutsThatAreNeitherCallsNorMessagesAreIgnored() {
        assertNull(ShortcutFolding.classify("New incognito tab", "com.android.chrome"))
        assertNull(ShortcutFolding.classify("Jane Doe", "com.example.maps"))
    }

    @Test fun contactsAppShortcutsFoldIntoTheMatchingContact() {
        val rebecca = FoldContact("contact:rebecca", "Rebecca Dawn Matthies")
        for (pkg in listOf("com.google.android.contacts", "com.android.contacts", "com.samsung.android.contacts")) {
            val s = shortcut("Rebecca Dawn Matthies", pkg = pkg)
            assertEquals(listOf("contact:rebecca" to s.key), ShortcutFolding.plan(listOf(s), listOf(rebecca, jane), LinkState()))
        }
        val reordered = shortcut("Matthies, Rebecca Dawn", pkg = "com.google.android.contacts")
        assertEquals(listOf("contact:rebecca" to reordered.key), ShortcutFolding.plan(listOf(reordered), listOf(rebecca), LinkState()))
    }

    @Test fun contactsAppShortcutsAreNeverCallsOrMessages() {
        assertNull(ShortcutFolding.classify("Rebecca Dawn Matthies", "com.google.android.contacts"))
        assertTrue(ShortcutFolding.isContactsApp("com.google.android.contacts"))
        assertFalse(ShortcutFolding.isContactsApp("com.whatsapp"))
    }

    @Test fun contactsAppShortcutsFollowTheSameMatchingRules() {
        val firstNameOnly = shortcut("Jane", pkg = "com.google.android.contacts")
        assertEquals(emptyList<Pair<String, String>>(), ShortcutFolding.plan(listOf(firstNameOnly), listOf(jane), LinkState()))
        val shared = shortcut("Mom", pkg = "com.android.contacts")
        val twoMoms = listOf(mom, FoldContact("contact:mom2", "Mom"))
        assertEquals(emptyList<Pair<String, String>>(), ShortcutFolding.plan(listOf(shared), twoMoms, LinkState()))
        val otherApp = shortcut("Jane Doe", pkg = "com.example.maps")
        assertEquals(emptyList<Pair<String, String>>(), ShortcutFolding.plan(listOf(otherApp), listOf(jane), LinkState()))
    }

    @Test fun unlinkingAContactsAppShortcutSticks() {
        val s = shortcut("Jane Doe", pkg = "com.google.android.contacts")
        val contacts = listOf(jane)
        var links = LinkState().withAutoLinks(ShortcutFolding.plan(listOf(s), contacts, LinkState()))
        assertEquals(listOf(s.key), links.childrenOf("contact:jane"))
        links = links.unlink(s.key)
        assertEquals(emptyList<Pair<String, String>>(), ShortcutFolding.plan(listOf(s), contacts, links))
    }

    @Test fun matchesTheWholeNameOnly() {
        assertTrue(ShortcutFolding.matchesContact("Jane Doe", "Jane Doe"))
        assertTrue(ShortcutFolding.matchesContact("jane  DOE", "Jane Doe"))
        assertTrue(ShortcutFolding.matchesContact("Doe, Jane", "Jane Doe"))
        assertTrue(ShortcutFolding.matchesContact("Call Jane Doe", "Jane Doe"))
        assertTrue(ShortcutFolding.matchesContact("Chat with Jane Doe", "Jane Doe"))
        assertTrue(ShortcutFolding.matchesContact("Mom", "Mom"))
        assertTrue(ShortcutFolding.matchesContact("Message Mom", "Mom"))
        assertFalse(ShortcutFolding.matchesContact("Jane", "Jane Doe"))
        assertFalse(ShortcutFolding.matchesContact("Jane Doe Jr", "Jane Doe"))
        assertFalse(ShortcutFolding.matchesContact("Janet Doe", "Jane Doe"))
        assertFalse(ShortcutFolding.matchesContact("Call", "Jane Doe"))
        assertFalse(ShortcutFolding.matchesContact("Jane Doe", ""))
    }

    @Test fun aContactNamedLikeANoiseWordStillMatchesItself() {
        assertTrue(ShortcutFolding.matchesContact("Chat Jones", "Chat Jones"))
    }

    @Test fun plansLinksForMatchingCallAndMessageShortcuts() {
        val a = shortcut("Jane Doe")
        val b = shortcut("Call Jane Doe", id = "call")
        val c = shortcut("Mom", pkg = "org.signal.messenger")
        val other = shortcut("Stranger", id = "x")
        val plan = ShortcutFolding.plan(listOf(a, b, c, other), listOf(jane, mom), LinkState())
        assertEquals(listOf("contact:jane" to a.key, "contact:jane" to b.key, "contact:mom" to c.key), plan)
    }

    @Test fun leavesAlreadyLinkedAndUnclassifiedShortcutsAlone() {
        val linked = shortcut("Jane Doe")
        val notChat = shortcut("Jane Doe", pkg = "com.example.maps")
        val links = LinkState().link("contact:mom", linked.key)
        assertEquals(emptyList<Pair<String, String>>(), ShortcutFolding.plan(listOf(linked, notChat), listOf(jane, mom), links))
    }

    @Test fun skipsNamesSharedByTwoContacts() {
        val s = shortcut("Mom")
        val twoMoms = listOf(mom, FoldContact("contact:mom2", "Mom"))
        assertEquals(emptyList<Pair<String, String>>(), ShortcutFolding.plan(listOf(s), twoMoms, LinkState()))
    }

    @Test fun aSecondaryContactResolvesToItsPrimary() {
        val s = shortcut("Mom")
        val links = LinkState().link("contact:jane", "contact:mom")
        assertEquals(listOf("contact:jane" to s.key), ShortcutFolding.plan(listOf(s), listOf(jane, mom), links))
    }

    @Test fun anUnlinkSticks() {
        val s = shortcut("Jane Doe")
        val contacts = listOf(jane)
        var links = LinkState().withAutoLinks(ShortcutFolding.plan(listOf(s), contacts, LinkState()))
        assertEquals(listOf(s.key), links.childrenOf("contact:jane"))
        links = links.unlink(s.key)
        assertEquals(emptyList<String>(), links.childrenOf("contact:jane"))
        assertEquals(emptyList<Pair<String, String>>(), ShortcutFolding.plan(listOf(s), contacts, links))
    }

    @Test fun unlinkingAllAlsoSticksForShortcuts() {
        val s = shortcut("Jane Doe")
        val links = LinkState().withAutoLinks(listOf("contact:jane" to s.key)).unlinkAll("contact:jane")
        assertEquals(emptyList<Pair<String, String>>(), ShortcutFolding.plan(listOf(s), listOf(jane), links))
    }

    @Test fun aLinkTheUserMadeAndRemovedByHandIsNotRedone() {
        val s = shortcut("Jane Doe")
        val links = LinkState().link("contact:jane", s.key).unlink(s.key)
        assertTrue(s.key in links.autoSkip)
        assertEquals(emptyList<Pair<String, String>>(), ShortcutFolding.plan(listOf(s), listOf(jane), links))
    }

    @Test fun userCanStillLinkByHandAfterAnUnlink() {
        val s = shortcut("Jane Doe")
        val links = LinkState().withAutoLinks(listOf("contact:jane" to s.key)).unlink(s.key).link("contact:jane", s.key)
        assertEquals(listOf(s.key), links.childrenOf("contact:jane"))
        assertTrue(s.key in links.hiddenKeys())
    }
}
