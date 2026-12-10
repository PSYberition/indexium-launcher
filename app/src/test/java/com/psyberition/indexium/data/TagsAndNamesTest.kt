package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TagsAndNamesTest {
    private data class App(val name: String, val tags: List<String> = emptyList(), val original: String = name)

    private fun search(apps: List<App>, query: String) = filterByLabel(
        apps, query, { it.name },
        { if (it.original != it.name) listOf(it.original) else emptyList() },
        { it.tags },
    ).map { it.name }

    private val apps = listOf(
        App("Calendar", listOf("work")),
        App("Docs"),
        App("Network Tools"),
        App("Slack", listOf("work", "chat")),
        App("Worklog"),
    )

    @Test fun aTagFindsTheAppsThatHaveIt() {
        assertEquals(listOf("Worklog", "Network Tools", "Calendar", "Slack"), search(apps, "work"))
    }

    @Test fun nameMatchesComeBeforeTagOnlyMatches() {
        val result = search(apps, "work")
        // "Worklog" and "Network Tools" match by name; Calendar and Slack only through the tag.
        assertTrue(result.indexOf("Worklog") < result.indexOf("Calendar"))
        assertTrue(result.indexOf("Network Tools") < result.indexOf("Slack"))
    }

    @Test fun noTagsMeansNoTagMatches() {
        assertEquals(listOf("Docs"), search(apps, "docs"))
        assertEquals(emptyList<String>(), search(apps.map { it.copy(tags = emptyList()) }, "chat"))
    }

    @Test fun aQueryCanMixANameWordAndATag() {
        assertEquals(listOf("Slack"), search(apps, "slack chat"))
        assertEquals(emptyList<String>(), search(apps, "docs chat"))
    }

    @Test fun tagMatchingIgnoresCase() {
        assertEquals(listOf("Slack"), search(apps, "CHAT"))
    }

    @Test fun customAndOriginalNamesBothMatch() {
        val renamed = listOf(App("Browser", original = "Chrome"), App("Maps"))
        assertEquals(listOf("Browser"), search(renamed, "brow"))
        assertEquals(listOf("Browser"), search(renamed, "chrome"))
    }

    @Test fun tagsAreCleaned() {
        assertEquals("work stuff", cleanTag("  Work,  STUFF "))
        assertEquals(null, cleanTag(" , "))
        assertEquals(listOf("a", "b"), cleanTags(listOf("A", "a", " ", "b")))
        assertEquals(listOf("a", "b"), decodeTags(encodeTags(listOf("a", "b"))))
    }

    @Test fun customNameIsStoredOnlyWhenItDiffers() {
        assertEquals("My Maps", cleanAppName("  My   Maps ", "Maps"))
        assertEquals(null, cleanAppName("Maps", "Maps"))
        assertEquals(null, cleanAppName("   ", "Maps"))
    }
}
