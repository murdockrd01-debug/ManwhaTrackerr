package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageCropTest {
    private val WHITE = 0xFFFFFFFF.toInt()
    private val BLACK = 0xFF000000.toInt()

    private fun page(w: Int, h: Int, bg: Int, x0: Int, y0: Int, x1: Int, y1: Int, fg: Int): IntArray =
        IntArray(w * h) { i -> val x = i % w; val y = i / w; if (x in x0..x1 && y in y0..y1) fg else bg }

    @Test fun whiteBorderIsDetected() {
        val c = PageCrop.detect(page(100, 200, WHITE, 10, 20, 89, 179, BLACK), 100, 200, pad = 0f)
        assertEquals(0.10f, c.l, 0.011f); assertEquals(0.10f, c.t, 0.011f)
        assertEquals(0.10f, c.r, 0.011f); assertEquals(0.10f, c.b, 0.011f)
    }

    @Test fun blackBorderIsDetected() {
        val c = PageCrop.detect(page(100, 100, BLACK, 20, 0, 79, 99, WHITE), 100, 100, pad = 0f)
        assertEquals(0.20f, c.l, 0.011f); assertEquals(0.20f, c.r, 0.011f)
        assertEquals(0f, c.t, 0.001f); assertEquals(0f, c.b, 0.001f)
    }

    @Test fun noBorderMeansNoCrop() {
        assertTrue(PageCrop.detect(IntArray(100 * 100) { BLACK }, 100, 100).none)
        assertTrue(PageCrop.detect(page(100, 100, WHITE, 0, 0, 99, 99, BLACK), 100, 100).none)
    }

    @Test fun cornersThatDisagreeMeanNoCrop() {
        val px = page(100, 100, WHITE, 10, 10, 89, 89, BLACK)
        px[0] = BLACK; px[99] = BLACK
        assertTrue(PageCrop.detect(px, 100, 100).none)
    }

    @Test fun tinyContentIsNotCropped() {
        assertTrue(PageCrop.detect(page(100, 100, WHITE, 45, 45, 54, 54, BLACK), 100, 100).none)
    }

    @Test fun ratioFollowsCrop() {
        val c = PageCrop.Crop(0.1f, 0f, 0.1f, 0f)
        assertEquals(0.4f, PageCrop.ratio(0.5f, c), 0.0001f)
        assertEquals(0.5f, PageCrop.ratio(0.5f, PageCrop.NONE), 0.0001f)
    }

    @Test fun badInputIsSafe() {
        assertTrue(PageCrop.detect(IntArray(4), 2, 2).none)
        assertTrue(PageCrop.detect(IntArray(10), 100, 100).none)
    }
}
