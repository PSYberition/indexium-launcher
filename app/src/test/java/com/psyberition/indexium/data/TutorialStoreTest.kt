package com.psyberition.indexium.data

import com.psyberition.indexium.ui.tutorialSteps
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialStoreTest {
    private fun dataDir(): File = Files.createTempDirectory("indexium-tutorial").toFile()

    private fun write(dir: File, path: String, text: String) {
        File(dir, path).apply { parentFile?.mkdirs(); writeText(text) }
    }

    @Test fun freshInstallHasNoStoredData() {
        val dir = dataDir()
        assertFalse(TutorialStore.hasExistingData(dir))
        write(dir, "shared_prefs/indexium.xml", "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map />\n")
        assertFalse(TutorialStore.hasExistingData(dir))
        dir.deleteRecursively()
    }

    @Test fun upgradeIsRecognisedFromPrefsOrHistory() {
        val dir = dataDir()
        write(dir, "shared_prefs/indexium.xml", "<map>\n    <string name=\"history\">app:a</string>\n</map>\n")
        assertTrue(TutorialStore.hasExistingData(dir))
        dir.deleteRecursively()

        val tags = dataDir()
        write(tags, "shared_prefs/indexium_app_tags.xml", "<map><string name=\"app:a\">x</string></map>")
        assertTrue(TutorialStore.hasExistingData(tags))
        tags.deleteRecursively()

        val packs = dataDir()
        write(packs, "files/iconpacks/com.example.pack.tsv", "x")
        assertTrue(TutorialStore.hasExistingData(packs))
        packs.deleteRecursively()
    }

    @Test fun basicsSeenDecision() {
        // Fresh install: not seen. Upgrade from an earlier version: seen.
        assertFalse(TutorialStore.initialBasicsSeen(storedSeen = null, existingData = false))
        assertTrue(TutorialStore.initialBasicsSeen(storedSeen = null, existingData = true))
        // Once written, the stored flag wins (Skip, or Replay tutorial which resets it).
        assertTrue(TutorialStore.initialBasicsSeen(storedSeen = true, existingData = false))
        assertFalse(TutorialStore.initialBasicsSeen(storedSeen = false, existingData = true))
        assertEquals("tutorial_seen_basics", TutorialStore.seenKey(TutorialStore.BASICS))
    }

    @Test fun basicsTourIsShortAndCoversTheEssentials() {
        val steps = tutorialSteps(TutorialStore.BASICS)
        assertTrue(steps.size in 3..5)
        assertTrue(steps.all { it.title.isNotBlank() && it.body.isNotBlank() })
        assertTrue(tutorialSteps("unknown").isEmpty())
    }
}
