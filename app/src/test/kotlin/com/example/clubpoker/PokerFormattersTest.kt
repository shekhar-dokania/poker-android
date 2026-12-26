package com.example.clubpoker

import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.Street
import com.example.clubpoker.ui.table.computeBetSizingPresets
import com.example.clubpoker.ui.table.computeMaxLegalStreetBet
import com.example.clubpoker.ui.table.computePloMaxStreetBet
import com.example.clubpoker.ui.table.formatChipAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PokerFormattersTest {

    @Test
    fun formatsChipsAndBigBlindsCleanly() {
        assertEquals("970", formatChipAmount(970L, 20L, displayInBigBlinds = false))
        assertEquals("48.5 BB", formatChipAmount(970L, 20L, displayInBigBlinds = true))
        assertEquals("50 BB", formatChipAmount(1000L, 20L, displayInBigBlinds = true))
    }

    @Test
    fun preflopPresetsUseRaiseMultipliersAndPostflopUsesPotFractions() {
        val pre = computeBetSizingPresets(
            street = Street.PREFLOP,
            currentBet = 20L,
            potTotal = 30L,
            bigBlind = 20L,
            minRaise = 40L,
            maxTotal = 1000L,
            smallBlind = 10L,
        )
        assertEquals(listOf("2x", "2.5x", "3x", "All-In"), pre.map { it.label })
        assertEquals(listOf(40L, 50L, 60L, 1000L), pre.map { it.amount })

        val post = computeBetSizingPresets(
            street = Street.FLOP,
            currentBet = 0L,
            potTotal = 120L,
            bigBlind = 20L,
            minRaise = 20L,
            maxTotal = 1000L,
            smallBlind = 10L,
        )
        assertEquals(listOf("1/3", "1/2", "3/4", "Pot", "All-In"), post.map { it.label })
        assertEquals(listOf(40L, 60L, 90L, 120L, 1000L), post.map { it.amount })

        // Odd fractional pot (100) on 10/20 rounds cleanly to multiples of 10
        val post100 = computeBetSizingPresets(
            street = Street.FLOP,
            currentBet = 0L,
            potTotal = 100L,
            bigBlind = 20L,
            minRaise = 20L,
            maxTotal = 1000L,
            smallBlind = 10L,
        )
        assertEquals(listOf(30L, 50L, 80L, 100L, 1000L), post100.map { it.amount })

        // 1/2 blinds keeps chip_unit = 1
        val pre12 = computeBetSizingPresets(
            street = Street.PREFLOP,
            currentBet = 2L,
            potTotal = 3L,
            bigBlind = 2L,
            minRaise = 4L,
            maxTotal = 200L,
            smallBlind = 1L,
        )
        assertEquals(listOf("2x", "2.5x", "3x", "All-In"), pre12.map { it.label })
        assertEquals(listOf(4L, 5L, 6L, 200L), pre12.map { it.amount })
    }

    @Test
    fun ploCapsMaxLegalBetToPotLimitAndOmitsIllegalAllIn() {
        // Preflop 10/20 blinds, UTG facing 20 (pot=30): call=20, potAfterCall=50, max=20+50=70
        assertEquals(70L, computePloMaxStreetBet(currentBet = 20L, playerStreetBet = 0L, totalPotIncludingStreetBets = 30L))
        assertEquals(
            70L,
            computeMaxLegalStreetBet(
                variant = GameVariant.PLO4,
                currentBet = 20L,
                playerStreetBet = 0L,
                heroStack = 2000L,
                potTotal = 30L,
            ),
        )
        // NLH allows full stack
        assertEquals(
            2000L,
            computeMaxLegalStreetBet(
                variant = GameVariant.NLH,
                currentBet = 20L,
                playerStreetBet = 0L,
                heroStack = 2000L,
                potTotal = 30L,
            ),
        )

        // PLO postflop with pot=120 and stack=1000 -> allowAllIn = false, no "All-In" preset
        val ploPost = computeBetSizingPresets(
            street = Street.FLOP,
            currentBet = 0L,
            potTotal = 120L,
            bigBlind = 20L,
            minRaise = 20L,
            maxTotal = 120L,
            allowAllIn = false,
        )
        assertFalse(ploPost.any { it.label == "All-In" })
        assertEquals(listOf("1/3", "1/2", "3/4", "Pot"), ploPost.map { it.label })
        assertEquals(listOf(40L, 60L, 90L, 120L), ploPost.map { it.amount })

        // PLO preflop uses pot-relative fractions (1/3, 1/2, 3/4, Pot) instead of NLH multipliers
        val ploPre = computeBetSizingPresets(
            street = Street.PREFLOP,
            currentBet = 20L,
            potTotal = 30L,
            bigBlind = 20L,
            minRaise = 40L,
            maxTotal = 70L,
            allowAllIn = false,
            variant = GameVariant.PLO4,
            playerStreetBet = 0L,
            smallBlind = 10L,
        )
        assertFalse(ploPre.any { it.label == "All-In" })
        assertEquals(listOf("Min", "1/2", "3/4", "Pot"), ploPre.map { it.label })
        assertEquals(listOf(40L, 50L, 60L, 70L), ploPre.map { it.amount })

        // NLH postflop facing a bet uses Min / 3x / Pot (pot-sized raise) / All-In
        val nlhFacing = computeBetSizingPresets(
            street = Street.FLOP,
            currentBet = 100L,
            potTotal = 300L,
            bigBlind = 20L,
            minRaise = 200L,
            maxTotal = 2000L,
            allowAllIn = true,
            variant = GameVariant.NLH,
            playerStreetBet = 0L,
        )
        assertEquals(listOf("Min", "3x", "Pot", "All-In"), nlhFacing.map { it.label })
        assertEquals(listOf(200L, 300L, 500L, 2000L), nlhFacing.map { it.amount })
    }

    @Test
    fun plo5UsesPotLimitCapAndPotRelativePresets() {
        assertEquals(
            70L,
            computeMaxLegalStreetBet(
                variant = GameVariant.PLO5,
                currentBet = 20L,
                playerStreetBet = 0L,
                heroStack = 2000L,
                potTotal = 30L,
            ),
        )
        val plo5Pre = computeBetSizingPresets(
            street = Street.PREFLOP,
            currentBet = 20L,
            potTotal = 30L,
            bigBlind = 20L,
            minRaise = 40L,
            maxTotal = 70L,
            allowAllIn = false,
            variant = GameVariant.PLO5,
            playerStreetBet = 0L,
            smallBlind = 10L,
        )
        assertFalse(plo5Pre.any { it.label == "All-In" })
        assertEquals(listOf("Min", "1/2", "3/4", "Pot"), plo5Pre.map { it.label })
        assertEquals(listOf(40L, 50L, 60L, 70L), plo5Pre.map { it.amount })
    }
}
