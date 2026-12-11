package com.example.clubpoker.ui.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TopUpRangeTest {

    @Test
    fun returnsNullWhenAtOrAboveMaxBuyin() {
        assertNull(computeTopUpRange(currentStack = 2000L, maxBuyin = 2000L, bigBlind = 20L))
        assertNull(computeTopUpRange(currentStack = 2500L, maxBuyin = 2000L, bigBlind = 20L))
    }

    @Test
    fun computesValidRangeForPartialTopUp() {
        val range = computeTopUpRange(currentStack = 1200L, maxBuyin = 2000L, bigBlind = 20L)
        assertNotNull(range)
        assertEquals(20L, range!!.minAdd)
        assertEquals(800L, range.maxAdd)
        assertEquals(200L, range.quarterAdd)
        assertEquals(400L, range.halfAdd)
    }

    @Test
    fun clampsMinAddWhenRemainingRoomIsSmallerThanBigBlind() {
        val range = computeTopUpRange(currentStack = 1990L, maxBuyin = 2000L, bigBlind = 20L)
        assertNotNull(range)
        assertEquals(10L, range!!.minAdd)
        assertEquals(10L, range.maxAdd)
    }

    @Test
    fun computesFullRebuyRangeWhenBusted() {
        val range = computeTopUpRange(currentStack = 0L, maxBuyin = 2000L, bigBlind = 20L)
        assertNotNull(range)
        assertEquals(20L, range!!.minAdd)
        assertEquals(2000L, range.maxAdd)
        assertEquals(500L, range.quarterAdd)
        assertEquals(1000L, range.halfAdd)
    }
}
