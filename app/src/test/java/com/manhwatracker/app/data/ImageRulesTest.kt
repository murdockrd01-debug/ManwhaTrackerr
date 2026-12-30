package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageRulesTest {
    @Test fun fitSizeShrinksButNeverEnlarges() {
        assertEquals(640 to 320, ImageRules.fitSize(1280, 640))
        assertEquals(320 to 640, ImageRules.fitSize(500, 1000))
        assertEquals(300 to 200, ImageRules.fitSize(300, 200))
        assertEquals(1 to 1, ImageRules.fitSize(0, 10))
    }

    @Test fun sampleIsPowerOfTwo() {
        assertEquals(1, ImageRules.sampleFor(600, 400))
        assertEquals(2, ImageRules.sampleFor(1400, 900))
        assertEquals(4, ImageRules.sampleFor(2800, 1000))
    }

    @Test fun autoOnlyForSingleWords() {
        assertTrue(ImageRules.eligibleForAuto("sword"))
        assertFalse(ImageRules.eligibleForAuto("let it go"))
        assertFalse(ImageRules.eligibleForAuto("no"))
        assertFalse(ImageRules.eligibleForAuto("don't"))
    }

    @Test fun cleanQuery() {
        assertEquals("let it go", ImageRules.cleanQuery("  “Let it go!”  "))
        assertEquals("don't", ImageRules.cleanQuery("don't"))
    }

    @Test fun safeNames() {
        assertTrue(ImageRules.isSafeName("panel_123.jpg"))
        assertFalse(ImageRules.isSafeName("../x.jpg"))
        assertFalse(ImageRules.isSafeName("a/b.jpg"))
        assertFalse(ImageRules.isSafeName(null))
        assertFalse(ImageRules.isSafeName(""))
    }

    @Test fun fileNames() {
        assertEquals("panel_5.jpg", ImageRules.fileName("panel", 5))
        assertEquals("img_5.jpg", ImageRules.fileName("123", 5))
    }

    @Test fun panelAroundStaysInsideAndContainsText() {
        val r = ImageRules.panelAround(1080, 2400, 300, 1000, 700, 1150)
        assertTrue(r.left >= 0 && r.top >= 0 && r.right <= 1080 && r.bottom <= 2400)
        assertTrue(r.left <= 300 && r.right >= 700 && r.top <= 1000 && r.bottom >= 1150)
        assertTrue(r.width >= 800)
    }

    @Test fun panelAroundClampsAtEdges() {
        val r = ImageRules.panelAround(1000, 1000, 0, 0, 100, 50)
        assertEquals(0, r.left); assertEquals(0, r.top)
        val r2 = ImageRules.panelAround(1000, 1000, 900, 950, 1000, 1000)
        assertEquals(1000, r2.right); assertEquals(1000, r2.bottom)
    }

    @Test fun panelAroundBadInput() {
        val r = ImageRules.panelAround(0, 0, 0, 0, 0, 0)
        assertTrue(r.width >= 1 && r.height >= 1)
    }
}
