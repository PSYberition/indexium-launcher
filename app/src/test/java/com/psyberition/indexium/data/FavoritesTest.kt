package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoritesTest {
    private val none = LinkState()

    @Test fun addKeepsOrderAndIgnoresDuplicates() {
        val list = Favorites.add(Favorites.add(emptyList(), "app:a", none), "app:b", none)
        assertEquals(listOf("app:a", "app:b"), list)
        assertEquals(list, Favorites.add(list, "app:a", none))
    }

    @Test fun removeDropsTheKey() {
        assertEquals(listOf("app:b"), Favorites.remove(listOf("app:a", "app:b"), "app:a", none))
    }

    @Test fun swapExchangesTwoPositions() {
        assertEquals(listOf("b", "a", "c"), Favorites.swap(listOf("a", "b", "c"), "a", "b"))
        assertEquals(listOf("a", "b"), Favorites.swap(listOf("a", "b"), "a", "missing"))
    }

    @Test fun linkedItemsCountAsTheirContact() {
        val links = LinkState().link("contact:x", "shortcut:s")
        assertEquals(listOf("contact:x"), Favorites.add(emptyList(), "shortcut:s", links))
        assertEquals(listOf("contact:x"), Favorites.normalize(listOf("shortcut:s", "contact:x"), links))
    }

    @Test fun capacityFitsAPhoneAndShrinksWithLargeIcons() {
        assertEquals(6, Favorites.capacity(448f, 44f))
        assertEquals(5, Favorites.capacity(448f, 56f))
        assertEquals(5, Favorites.capacity(412f, 44f))
        assertEquals(3, Favorites.capacity(200f, 56f))
    }

    @Test fun encodeRoundTrips() {
        assertEquals(listOf("a", "b"), Favorites.decode(Favorites.encode(listOf("a", "b", "a"))))
    }
}
