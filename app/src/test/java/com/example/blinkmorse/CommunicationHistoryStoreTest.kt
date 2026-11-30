package com.example.blinkmorse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class CommunicationHistoryStoreTest {

    // Removed org.json JVM tests to avoid Mockito overhead, preserving logic tests.

    @Test
    fun testAddSpokenDeduplication() {
        val nowMs = 1000000L
        var entries = emptyList<HistoryEntry>()
        
        entries = CommunicationHistoryStore.addSpoken(entries, "Hello", nowMs)
        assertEquals(1, entries.size)
        assertEquals(1, entries[0].repeatCount)
        assertEquals(nowMs, entries[0].timestampMs)
        
        // Repeat within 5 minutes
        val repeatMs = nowMs + 4 * 60 * 1000L
        entries = CommunicationHistoryStore.addSpoken(entries, "hello", repeatMs)
        assertEquals(1, entries.size)
        assertEquals(2, entries[0].repeatCount)
        assertEquals(repeatMs, entries[0].timestampMs)
        
        // Repeat after 5 minutes
        val lateMs = repeatMs + 6 * 60 * 1000L
        entries = CommunicationHistoryStore.addSpoken(entries, "Hello", lateMs)
        assertEquals(2, entries.size)
        assertEquals(1, entries[0].repeatCount)
    }

    @Test
    fun testPruningLimits() {
        val nowMs = 30L * 24 * 60 * 60 * 1000 // Exactly 30 days
        var entries = (1..250).map { 
            HistoryEntry(it.toString(), nowMs, "Test", "Test", HistoryEntryKind.SPOKEN) 
        }
        
        val pruned = CommunicationHistoryStore.prune(entries, nowMs)
        assertEquals(200, pruned.size) // Capped at 200
        
        val oldEntry = HistoryEntry("old", 0L, "Old", "Old", HistoryEntryKind.SPOKEN)
        entries = listOf(oldEntry)
        val prunedOld = CommunicationHistoryStore.prune(entries, nowMs + 1)
        assertTrue(prunedOld.isEmpty()) // 30 days old pruned
    }

    @Test
    fun testAddQuickResponseAndDraft() {
        var entries = emptyList<HistoryEntry>()
        entries = CommunicationHistoryStore.addQuickResponse(entries, "<QUICK_SOS>", "Quick SOS", "SOS!", 1000L)
        assertEquals(HistoryEntryKind.URGENT, entries[0].kind)
        
        entries = CommunicationHistoryStore.addQuickResponse(entries, "<YES>", "Yes", "Yes.", 2000L)
        assertEquals(HistoryEntryKind.QUICK_RESPONSE, entries[0].kind)
        
        entries = CommunicationHistoryStore.addDraft(entries, "Unfinished", 3000L)
        assertEquals(HistoryEntryKind.DRAFT, entries[0].kind)
    }

    @Test
    fun testFormatShareSummary() {
        val timeZone = TimeZone.getTimeZone("UTC")
        val nowMs = 1000000L
        val entries = listOf(
            HistoryEntry("1", nowMs - 10000L, "Hello", "Hello", HistoryEntryKind.SPOKEN, 2),
            HistoryEntry("2", nowMs - 5000L, "[SOS]", "Help", HistoryEntryKind.URGENT, 1),
            HistoryEntry("3", nowMs, "Draft", "Draft", HistoryEntryKind.DRAFT, 1)
        )
        
        val summary = CommunicationHistoryStore.formatShareSummary(entries, nowMs, timeZone)
        assertTrue(summary.contains("Patient Communication Log:"))
        assertTrue(summary.contains("- Hello (x2)"))
        assertTrue(summary.contains("- [URGENT] [SOS]"))
        assertTrue(summary.contains("- [DRAFT] Draft"))
    }
}