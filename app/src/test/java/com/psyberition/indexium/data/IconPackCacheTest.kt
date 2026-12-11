package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IconPackCacheTest {
    private val names = linkedMapOf(
        "com.a/com.a.Main" to "a_icon",
        "com.b/com.b.Home" to "b_icon",
    )

    @Test fun roundTripsTheTable() {
        val text = IconPacks.encodeCache("12:3456", names)
        assertEquals(names, IconPacks.decodeCache(text, "12:3456"))
    }

    @Test fun anUpdatedPackInvalidatesTheCache() {
        val text = IconPacks.encodeCache("12:3456", names)
        assertNull(IconPacks.decodeCache(text, "13:3456"))
        assertNull(IconPacks.decodeCache(text, "12:9999"))
    }

    @Test fun aDamagedFileIsIgnored() {
        assertNull(IconPacks.decodeCache("v1\t1:1\nno-tab-here\n", "1:1"))
        assertNull(IconPacks.decodeCache("", "1:1"))
        assertNull(IconPacks.decodeCache("v0\t1:1\ncom.a/x\ty\n", "1:1"))
    }

    @Test fun anEmptyTableIsStillValid() {
        assertEquals(emptyMap<String, String>(), IconPacks.decodeCache(IconPacks.encodeCache("1:1", emptyMap()), "1:1"))
    }
}
