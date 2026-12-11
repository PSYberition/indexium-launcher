package com.psyberition.indexium.data

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FactoryResetTest {
    private fun touch(file: File) {
        file.parentFile?.mkdirs()
        file.writeText("x")
    }

    @Test fun wipeRemovesEverythingExceptNativeLibraries() {
        val data = Files.createTempDirectory("indexium-data").toFile()
        for (dir in listOf("shared_prefs", "databases", "files", "files/datastore", "no_backup", "cache", "code_cache", "app_webview", "future_store")) {
            touch(File(data, "$dir/entry"))
        }
        touch(File(data, "lib/libx.so"))
        val ext = Files.createTempDirectory("indexium-ext").toFile()
        touch(File(ext, "files/photo"))

        assertTrue(FactoryReset.wipe(data, listOf(ext, null)))

        assertEquals(listOf("lib"), data.list()!!.sorted())
        assertTrue(File(data, "lib/libx.so").exists())
        assertTrue(ext.isDirectory)
        assertEquals(0, ext.list()!!.size)
        data.deleteRecursively()
        ext.deleteRecursively()
    }

    @Test fun wipeOnFreshDataDirectoryIsFine() {
        val data = Files.createTempDirectory("indexium-empty").toFile()
        assertTrue(FactoryReset.wipe(data))
        assertFalse(File(data, "shared_prefs").exists())
        data.deleteRecursively()
    }
}
