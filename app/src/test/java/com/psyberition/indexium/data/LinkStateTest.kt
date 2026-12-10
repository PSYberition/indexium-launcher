package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkStateTest {
    private val alex = "contact:alex"
    private val alexDm = "shortcut:discord/dm-alex"
    private val alexAlt = "contact:alex2"
    private val discordApp = "app:com.discord/.Main#0"

    @Test fun linkMergesAndHidesChildren() {
        val s = LinkState().link(alex, alexDm).link(alex, alexAlt)
        assertEquals(listOf(alexDm, alexAlt), s.childrenOf(alex))
        assertEquals(alex, s.primaryOf(alexDm))
        assertEquals(setOf(alexDm, alexAlt), s.hiddenKeys())
    }

    @Test fun linkedAppsStayVisible() {
        val s = LinkState().link(alex, discordApp)
        assertEquals(listOf(discordApp), s.childrenOf(alex))
        assertFalse(discordApp in s.hiddenKeys())
    }

    @Test fun unlinkRestoresRightAway() {
        val s = LinkState().link(alex, alexDm).link(alex, alexAlt).unlink(alexDm)
        assertEquals(setOf(alexAlt), s.hiddenKeys())
        assertNull(s.primaryOf(alexDm))
        assertTrue(LinkState().link(alex, alexDm).unlink(alexDm).links.isEmpty())
    }

    @Test fun linkingIsFromEitherSide() {
        // Linking contact A under B keeps A's own links with it.
        val s = LinkState().link(alex, alexDm).link("contact:bob", alex)
        assertEquals(listOf(alex, alexDm), s.childrenOf("contact:bob"))
        assertTrue(s.childrenOf(alex).isEmpty())
    }

    @Test fun noChainsAndNoSelfLinks() {
        val s = LinkState().link(alex, alexAlt).link(alexAlt, alexDm)
        assertEquals(listOf(alexAlt, alexDm), s.childrenOf(alex))
        assertEquals(s, s.link(alex, alex))
        assertEquals(s, s.link(alexAlt, alex))
    }

    @Test fun movingAChildToAnotherPrimary() {
        val s = LinkState().link(alex, alexDm).link("contact:bob", alexDm)
        assertTrue(s.childrenOf(alex).isEmpty())
        assertEquals("contact:bob", s.primaryOf(alexDm))
    }

    @Test fun photoChoiceFollowsLinks() {
        val s = LinkState().link(alex, alexDm).withPhotoChoice(alex, alexDm)
        assertEquals(alexDm, s.photoChoice[alex])
        assertTrue(s.unlink(alexDm).photoChoice.isEmpty())
        assertTrue(s.withPhotoChoice(alex, null).photoChoice.isEmpty())
        assertTrue(LinkState().link(alex, alexDm).withPhotoChoice(alex, "x").photoChoice.isEmpty())
    }

    @Test fun unlinkAllAndCustomCleanup() {
        val custom = CustomLink("1", "Alex on Signal", "sgnl://x")
        val key = ItemKeys.custom("1")
        val s = LinkState().withCustom(custom).link(alex, key).link(alex, alexDm)
        assertEquals(custom, s.custom["1"])
        assertTrue(s.unlinkAll(alex).links.isEmpty())
        assertTrue(s.unlinkAll(alex).custom.isEmpty())
        assertTrue(s.unlink(key).custom.isEmpty())
    }
}
