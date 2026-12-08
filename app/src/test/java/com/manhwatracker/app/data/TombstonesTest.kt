package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TombstonesTest {
    @Test fun deletionOnlyReachesWhatWasNotTouchedAfter() {
        assertTrue(Tombstones.appliesTo(deletedAt = 100, lastTouched = 100))
        assertTrue(Tombstones.appliesTo(deletedAt = 100, lastTouched = 50))
        assertFalse(Tombstones.appliesTo(deletedAt = 100, lastTouched = 101))   // se editó o se volvió a agregar después
    }

    @Test fun incomingItemBlockedOnlyIfDeletedAfterItsLastChange() {
        assertTrue(Tombstones.blocksIncoming(100L, 90))
        assertTrue(Tombstones.blocksIncoming(100L, 100))
        assertFalse(Tombstones.blocksIncoming(100L, 150))
        assertFalse(Tombstones.blocksIncoming(null, 1))
    }

    @Test fun mergeKeepsMostRecentDeletion() {
        val m = Tombstones.merge(mapOf("a" to 10L, "b" to 50L), mapOf("a" to 20L, "b" to 40L, "c" to 5L))
        assertEquals(mapOf("a" to 20L, "b" to 50L, "c" to 5L), m)
    }

    @Test fun pruneForgetsOldOnesAndFutureOnes() {
        val now = 1_000_000_000_000L
        val m = mapOf("old" to now - Tombstones.TTL_MS - 1, "ok" to now - 1000, "future" to now + 10 * 86_400_000L)
        assertEquals(setOf("ok"), Tombstones.prune(m, now).keys)
    }

    @Test fun wordKeyIgnoresCaseAndSpaces() {
        assertEquals("take off", Tombstones.wordKey("  Take Off "))
    }

    @Test fun emptySet() {
        assertTrue(Tombstones.Deleted().isEmpty())
        assertFalse(Tombstones.Deleted(manhwas = mapOf("a" to 1L)).isEmpty())
    }
}
