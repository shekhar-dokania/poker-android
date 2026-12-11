package com.example.clubpoker.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PokerAvatarTest {

    @Test
    fun catalogHas16UniquePresets() {
        assertEquals(16, PokerAvatarCatalog.presets.size)
        val ids = PokerAvatarCatalog.presets.map { it.id }.toSet()
        assertEquals(16, ids.size)
        assertTrue(PokerAvatarCatalog.presets.all { it.label.isNotBlank() && it.glyph.isNotBlank() })
    }

    @Test
    fun findResolvesPresetCaseInsensitively() {
        val shark = PokerAvatarCatalog.find("SHARK")
        assertNotNull(shark)
        assertEquals("shark", shark?.id)
        assertEquals("Shark", shark?.label)

        val trimmed = PokerAvatarCatalog.find("  high_roller  ")
        assertNotNull(trimmed)
        assertEquals("high_roller", trimmed?.id)
    }

    @Test
    fun findReturnsNullForBlankOrUnknownIds() {
        assertNull(PokerAvatarCatalog.find(null))
        assertNull(PokerAvatarCatalog.find(""))
        assertNull(PokerAvatarCatalog.find("   "))
        assertNull(PokerAvatarCatalog.find("unknown_avatar"))
    }
}
