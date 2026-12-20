package com.example.clubpoker.ui.table

import com.example.clubpoker.data.TableLedgerPlayerRow
import com.example.clubpoker.data.TableLedgerResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TableLedgerShareFormatTest {

    @Test
    fun formatsLiveLedgerSortedWinnersFirstWithoutNetCheckNoise() {
        val ledger = TableLedgerResponse(
            tableId = 1L,
            tableName = "ROE 10/20 • 12:22 pm",
            clubId = 10L,
            clubName = "Dwalers Test",
            roomCode = "ABC123",
            status = "RUNNING",
            variant = "roe",
            smallBlind = 10L,
            bigBlind = 20L,
            createdAtMs = 0L,
            terminatedAtMs = null,
            totalBuyIn = 9300L,
            totalChipsOut = 9300L,
            netCheck = 0L,
            rows = listOf(
                TableLedgerPlayerRow(1L, "Shehkar", 4100L, 2110L, -1990L, 17, 1, true),
                TableLedgerPlayerRow(2L, "Manish Ranjan", 1200L, 1200L, 0L, 0, 1, true),
                TableLedgerPlayerRow(3L, "Gg", 4000L, 5990L, 1990L, 17, 1, true),
            ),
        )

        val expected = """
            ♠️ ROE 10/20 • 12:22 pm (Live)
            Dwalers Test • 3 players • Total 9,300

            🟢 Gg: +1,990
               In 4,000 → Stack 5,990 • 17h
            ⚪️ Manish Ranjan: 0
               In 1,200 → Stack 1,200
            🔴 Shehkar: -1,990
               In 4,100 → Stack 2,110 • 17h

            Shared from Ace Kicker
        """.trimIndent()

        assertEquals(expected, formatTableLedgerShareText(ledger))
        assertFalse(formatTableLedgerShareText(ledger).contains("|"))
    }

    @Test
    fun formatsFinalLedgerWithUnbalancedWarning() {
        val ledger = TableLedgerResponse(
            tableId = 2L,
            tableName = "NLH 10/20",
            clubId = null,
            clubName = null,
            roomCode = null,
            status = "TERMINATED",
            variant = "nlh",
            smallBlind = 10L,
            bigBlind = 20L,
            createdAtMs = 0L,
            terminatedAtMs = 1L,
            totalBuyIn = 2000L,
            totalChipsOut = 1950L,
            netCheck = -50L,
            rows = listOf(
                TableLedgerPlayerRow(1L, "Alice", 2000L, 1950L, -50L, 5, 1, false),
            ),
        )

        val text = formatTableLedgerShareText(ledger)
        assertTrue(text.contains("♠️ NLH 10/20 (Final)"))
        assertTrue(text.contains("1 player • Total 2,000"))
        assertTrue(text.contains("   In 2,000 → Out 1,950 • 5h"))
        assertTrue(text.contains("⚠️ Unbalanced: -50"))
    }
}
