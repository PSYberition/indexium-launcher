package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class TagRepositoryTest {
    private class MemoryStorage : TagStorage {
        val data = HashMap<String, String>()
        override fun all(): Map<String, String> = data.toMap()
        override fun write(changes: Map<String, String?>) {
            changes.forEach { (k, v) -> if (v == null) data.remove(k) else data[k] = v }
        }
    }

    private val apps = MemoryStorage()
    private val names = MemoryStorage()
    private fun open() = TagRepository(apps, names)

    @Test fun createdTagsSurviveARestart() {
        val repo = open()
        assertEquals("work", repo.create(" Work "))
        assertNull(repo.create("work"))
        assertEquals(listOf("work"), open().book.value.names)
    }

    @Test fun membershipSurvivesARestart() {
        val repo = open()
        repo.create("work")
        repo.toggle("app:a", "work")
        repo.toggle("app:b", "work")
        repo.toggle("app:b", "work")
        val reopened = open().book.value
        assertEquals(setOf("app:a"), reopened.appsWith("work"))
        assertEquals("work", apps.data["app:a"])
        assertFalse("app:b" in apps.data)
    }

    @Test fun renameAndDeleteAreSaved() {
        val repo = open()
        repo.create("work")
        repo.toggle("app:a", "work")
        assertEquals(true, repo.rename("work", "office"))
        assertEquals(listOf("office"), open().book.value.tagsOf("app:a"))
        assertEquals(listOf("office"), open().book.value.names)
        repo.delete("office")
        val after = open().book.value
        assertEquals(emptyList<String>(), after.names)
        assertEquals(emptyMap<String, String>(), apps.data)
        assertEquals(emptyMap<String, String>(), names.data)
    }

    @Test fun aRefusedRenameChangesNothing() {
        val repo = open()
        repo.create("a")
        repo.create("b")
        assertEquals(false, repo.rename("a", "b"))
        assertEquals(listOf("a", "b"), open().book.value.names)
    }

    @Test fun tagsStoredByAnOlderVersionAreRead() {
        apps.data["app:a"] = "x\ny"
        val repo = open()
        assertEquals(listOf("x", "y"), repo.book.value.tagsOf("app:a"))
        repo.toggle("app:a", "x")
        assertEquals("y", apps.data["app:a"])
    }

    @Test fun settingAnAppsTagsIsSaved() {
        val repo = open()
        repo.setAppTags("app:a", listOf("One", "two"))
        assertEquals(listOf("one", "two"), open().book.value.tagsOf("app:a"))
    }
}
