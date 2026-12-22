package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryFilterTest {
    @Test fun unreadNeedsKnownTotal() {
        assertTrue(LibraryFilter.hasUnread(10.0, 50))
        assertFalse(LibraryFilter.hasUnread(50.0, 50))
        assertFalse(LibraryFilter.hasUnread(60.0, 50))
        assertFalse(LibraryFilter.hasUnread(5.0, 0))
    }

    @Test fun downloadedMatchesByTitleKey() {
        val d = setOf("solo", "tower")
        assertTrue(LibraryFilter.matches(LibraryFilter.DOWNLOADED, 0.0, 0, "solo", d))
        assertFalse(LibraryFilter.matches(LibraryFilter.DOWNLOADED, 0.0, 0, "otro", d))
    }

    @Test fun noFilterMatchesEverything() {
        assertTrue(LibraryFilter.matches(null, 0.0, 0, "x", emptySet()))
    }

    @Test fun labelsAreStable() {
        assertEquals("Con capítulos por leer", LibraryFilter.label(LibraryFilter.UNREAD))
        assertEquals(2, LibraryFilter.all.size)
    }
}
