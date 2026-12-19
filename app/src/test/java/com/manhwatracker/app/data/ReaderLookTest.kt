package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderLookTest {
    @Test fun unknownValuesFallBackToDefaults() {
        assertEquals(ReaderLook.BG_THEME, ReaderLook.normalizeBg(null))
        assertEquals(ReaderLook.BG_THEME, ReaderLook.normalizeBg("rojo"))
        assertEquals(ReaderLook.BG_BLACK, ReaderLook.normalizeBg("black"))
        assertEquals(ReaderLook.FILTER_NONE, ReaderLook.normalizeFilter("???"))
        assertEquals(ReaderLook.FILTER_SEPIA, ReaderLook.normalizeFilter("sepia"))
        assertEquals(ReaderLook.FIT_SCREEN, ReaderLook.normalizeFit(null))
        assertEquals(ReaderLook.FIT_WIDTH, ReaderLook.normalizeFit("width"))
    }

    @Test fun dimIsClamped() {
        assertEquals(0f, ReaderLook.dim(-1f), 0f)
        assertEquals(0f, ReaderLook.dim(Float.NaN), 0f)
        assertEquals(0.3f, ReaderLook.dim(0.3f), 0f)
        assertEquals(ReaderLook.MAX_DIM, ReaderLook.dim(5f), 0f)
    }

    @Test fun sidePaddingOnlyAllowedValues() {
        assertEquals(10, ReaderLook.side(10))
        assertEquals(0, ReaderLook.side(7))
        assertEquals(0, ReaderLook.side(-5))
    }

    @Test fun backgroundColors() {
        assertNull(ReaderLook.bgColor(ReaderLook.BG_THEME))
        assertEquals(0xFF000000, ReaderLook.bgColor(ReaderLook.BG_BLACK))
        assertEquals(0xFFFFFFFF, ReaderLook.bgColor(ReaderLook.BG_WHITE))
    }

    @Test fun filtersHaveValidMatricesOrNone() {
        assertNull(ReaderLook.matrix(ReaderLook.FILTER_NONE))
        assertNull(ReaderLook.matrix(ReaderLook.FILTER_NIGHT))
        assertEquals(20, ReaderLook.matrix(ReaderLook.FILTER_SEPIA)!!.size)
        assertEquals(20, ReaderLook.matrix(ReaderLook.FILTER_GRAY)!!.size)
        // Las filas de grises son iguales entre sí (la imagen queda sin color).
        val g = ReaderLook.matrix(ReaderLook.FILTER_GRAY)!!
        assertEquals(g.slice(0..4), g.slice(5..9))
        assertEquals(g.slice(0..4), g.slice(10..14))
        // Alfa intacto en todos.
        assertEquals(1f, ReaderLook.matrix(ReaderLook.FILTER_SEPIA)!![18], 0f)
    }

    @Test fun nightTintOnlyForNight() {
        assertEquals(0, ReaderLook.nightTint(ReaderLook.FILTER_SEPIA))
        assertTrue(ReaderLook.nightTint(ReaderLook.FILTER_NIGHT) != 0)
        assertNotNull(ReaderLook.matrix(ReaderLook.FILTER_SEPIA))
    }

    @Test fun volumeKeysDirection() {
        assertEquals(true, ReaderKeys.direction(25))   // volumen abajo = siguiente
        assertEquals(false, ReaderKeys.direction(24))  // volumen arriba = anterior
        assertNull(ReaderKeys.direction(66))
    }

    @Test fun orientationMapping() {
        assertEquals(-1, ReaderLook.requestedOrientation(ReaderLook.ORIENT_AUTO))
        assertEquals(1, ReaderLook.requestedOrientation(ReaderLook.ORIENT_PORTRAIT))
        assertEquals(0, ReaderLook.requestedOrientation(ReaderLook.ORIENT_LANDSCAPE))
        assertEquals(-1, ReaderLook.requestedOrientation("raro"))
        assertEquals(ReaderLook.ORIENT_AUTO, ReaderLook.normalizeOrientation(null))
    }

    @Test fun pageLabel() {
        assertEquals("3/24", ReaderLook.pageLabel(3, 24))
        assertEquals("24/24", ReaderLook.pageLabel(30, 24))
        assertEquals("1/24", ReaderLook.pageLabel(0, 24))
        assertEquals("", ReaderLook.pageLabel(1, 0))
    }
}
