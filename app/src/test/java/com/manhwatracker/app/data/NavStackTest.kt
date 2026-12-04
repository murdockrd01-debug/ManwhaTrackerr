package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NavStackTest {
    private val home: String? = null
    private val browse = NavStack.browseKey(1)
    private val detailA = NavStack.detailKey(1, "pkg", "/a")
    private val search = NavStack.searchKey("Solo Leveling")

    @Test fun newScreenIsAppended() {
        assertEquals(3, NavStack.keepCount(listOf(home, browse, detailA), search))
    }

    @Test fun repeatedDetailGoesBackToThatPosition() {
        // Inicio, Fuente, Ficha A, Búsqueda → abrir otra vez la Ficha A: se conserva hasta antes de la ficha vieja.
        assertEquals(2, NavStack.keepCount(listOf(home, browse, detailA, search), detailA))
    }

    @Test fun readerIsNeverMerged() {
        assertEquals(4, NavStack.keepCount(listOf(home, browse, detailA, null), null))
    }

    @Test fun searchIgnoresCaseAndSpaces() {
        assertEquals(NavStack.searchKey(" solo leveling "), search)
        assertEquals(1, NavStack.keepCount(listOf(home, search), NavStack.searchKey("SOLO LEVELING")))
    }

    @Test fun differentMangaOrSourceAreDifferent() {
        assertNotEquals(detailA, NavStack.detailKey(1, "pkg", "/b"))
        assertNotEquals(detailA, NavStack.detailKey(2, "pkg", "/a"))
        assertNotEquals(browse, NavStack.browseKey(2))
    }
}
