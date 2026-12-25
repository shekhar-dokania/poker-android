package com.example.clubpoker.ui.theme

import androidx.compose.material3.contentColorFor
import org.junit.Assert.assertEquals
import org.junit.Test

class ClubPokerThemeTest {
    @Test
    fun darkSchemeMapsSheetAndSurfaceContainersToTextPrimary() {
        assertEquals(PokerColors.TextPrimary, ClubPokerDarkScheme.contentColorFor(PokerColors.SheetBg))
        assertEquals(PokerColors.TextPrimary, ClubPokerDarkScheme.contentColorFor(PokerColors.SurfaceDark))
        assertEquals(PokerColors.TextMuted, ClubPokerDarkScheme.contentColorFor(PokerColors.SurfaceElevated))
        assertEquals(PokerColors.TextPrimary, ClubPokerDarkScheme.contentColorFor(PokerColors.SurfacePressed))
        assertEquals(PokerColors.TextPrimary, ClubPokerDarkScheme.contentColorFor(PokerColors.DeepBg))
    }
}
