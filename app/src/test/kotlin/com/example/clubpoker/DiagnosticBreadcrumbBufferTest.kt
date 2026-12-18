package com.example.clubpoker

import com.example.clubpoker.data.DiagnosticBreadcrumbBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticBreadcrumbBufferTest {
    @Test
    fun ringBufferCapsAtMaxEntriesAndRedactsTokens() {
        val buf = DiagnosticBreadcrumbBuffer(maxEntries = 100)
        for (i in 1..120) {
            buf.record("ws", "event $i Bearer secret.jwt.token eyJabc123.def456.ghi")
        }
        val snap = buf.snapshot()
        assertEquals(100, snap.size)
        assertTrue(snap.first().contains("event 21"))
        assertTrue(snap.last().contains("event 120"))
        assertFalse(snap.any { it.contains("secret.jwt.token") || it.contains("eyJabc123") })
        assertTrue(snap.all { it.contains("[REDACTED]") })
    }
}
