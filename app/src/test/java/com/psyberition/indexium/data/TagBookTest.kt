package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagBookTest {
    private val empty = TagBook()

    @Test fun aNewTagExistsWithoutAnyApps() {
        val book = empty.create("  Work ")!!
        assertEquals(listOf("work"), book.names)
        assertEquals(0, book.count("work"))
    }

    @Test fun aBlankOrDuplicateTagIsRefused() {
        val book = empty.create("work")!!
        assertNull(book.create("WORK"))
        assertNull(book.create(" , "))
        // A tag only an app carries counts as existing too.
        assertNull(empty.withAppTags("a", listOf("games")).create("games"))
    }

    @Test fun renamingMovesEveryAppToTheNewName() {
        val book = empty.create("work")!!.toggle("a", "work").toggle("b", "work").toggle("b", "fun")
        val renamed = book.rename("work", "Office")!!
        assertEquals(listOf("fun", "office"), renamed.names)
        assertEquals(listOf("office"), renamed.tagsOf("a"))
        assertEquals(listOf("fun", "office"), renamed.tagsOf("b").sorted())
        assertEquals(2, renamed.count("office"))
        assertEquals(0, renamed.count("work"))
    }

    @Test fun renamingToATakenOrBlankNameIsRefused() {
        val book = empty.create("a")!!.create("b")!!
        assertNull(book.rename("a", "b"))
        assertNull(book.rename("a", "  "))
        assertNull(book.rename("missing", "c"))
        assertEquals(book, book.rename("a", "A"))
    }

    @Test fun deletingRemovesTheTagFromEveryApp() {
        val book = empty.create("work")!!.toggle("a", "work").toggle("a", "fun").toggle("b", "work")
        val after = book.delete("work")
        assertEquals(listOf("fun"), after.names)
        assertEquals(listOf("fun"), after.tagsOf("a"))
        assertEquals(emptyList<String>(), after.tagsOf("b"))
        assertFalse("b" in after.byApp)
    }

    @Test fun deletingAnEmptyTagWorks() {
        assertEquals(emptyList<String>(), empty.create("x")!!.delete("x").names)
    }

    @Test fun togglingAddsThenRemoves() {
        val book = empty.create("work")!!
        val on = book.toggle("a", "work")
        assertTrue(on.has("a", "work"))
        assertEquals(setOf("a"), on.appsWith("work"))
        val off = on.toggle("a", "work")
        assertFalse(off.has("a", "work"))
        assertEquals(emptySet<String>(), off.appsWith("work"))
        // The tag itself stays, ready to be filled again.
        assertEquals(listOf("work"), off.names)
    }

    @Test fun editingAnAppsTagsKeepsTheTagsAfterTheyLeaveTheLastApp() {
        val book = empty.withAppTags("a", listOf("Games", "games", "fun"))
        assertEquals(listOf("games", "fun"), book.tagsOf("a"))
        assertEquals(listOf("fun", "games"), book.withAppTags("a", emptyList()).names)
    }

    @Test fun loadsLegacyPerAppTagsWithoutAList() {
        val book = TagBook.load(mapOf("a" to "x\ny", "b" to ""), null)
        assertEquals(listOf("x", "y"), book.names)
        assertEquals(listOf("x", "y"), book.tagsOf("a"))
        assertFalse("b" in book.byApp)
    }
}
