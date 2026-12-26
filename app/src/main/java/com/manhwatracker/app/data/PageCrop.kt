package com.manhwatracker.app.data

import kotlin.math.abs

/**
 * Detecta los bordes lisos (blancos o negros) de una página para recortarlos al leer.
 * Trabaja sobre píxeles de una versión pequeña de la página. Es conservador: ante la duda NO recorta.
 */
object PageCrop {
    /** Fracciones (0..1) que se quitan de cada lado. */
    class Crop(val l: Float, val t: Float, val r: Float, val b: Float) {
        val none: Boolean get() = l <= 0f && t <= 0f && r <= 0f && b <= 0f
    }

    val NONE = Crop(0f, 0f, 0f, 0f)

    private fun luma(c: Int) = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000

    fun detect(px: IntArray, w: Int, h: Int, tol: Int = 28, pad: Float = 0.01f): Crop {
        if (w < 8 || h < 8 || px.size < w * h) return NONE
        val corners = intArrayOf(luma(px[0]), luma(px[w - 1]), luma(px[(h - 1) * w]), luma(px[h * w - 1])).sorted()
        val bg = (corners[1] + corners[2]) / 2
        // Si las esquinas no tienen el mismo color, no hay un marco liso que quitar.
        if (corners.count { abs(it - bg) <= tol } < 3) return NONE

        fun differs(i: Int) = abs(luma(px[i]) - bg) > tol
        fun rowEmpty(y: Int, x0: Int, x1: Int): Boolean {
            var n = 0
            for (x in x0..x1) if (differs(y * w + x)) n++
            return n <= (x1 - x0 + 1) / 200
        }
        fun colEmpty(x: Int, y0: Int, y1: Int): Boolean {
            var n = 0
            for (y in y0..y1) if (differs(y * w + x)) n++
            return n <= (y1 - y0 + 1) / 200
        }

        var top = 0
        while (top < h && rowEmpty(top, 0, w - 1)) top++
        if (top >= h) return NONE // página lisa: nada que recortar
        var bottom = h - 1
        while (bottom > top && rowEmpty(bottom, 0, w - 1)) bottom--
        var left = 0
        while (left < w && colEmpty(left, top, bottom)) left++
        var right = w - 1
        while (right > left && colEmpty(right, top, bottom)) right--

        val l = maxOf(0f, left.toFloat() / w - pad)
        val t = maxOf(0f, top.toFloat() / h - pad)
        val r = maxOf(0f, (w - 1 - right).toFloat() / w - pad)
        val b = maxOf(0f, (h - 1 - bottom).toFloat() / h - pad)
        // Si quedaría muy poco, algo no cuadra (por ejemplo, una página casi vacía): no se recorta.
        if (1f - l - r < 0.5f || 1f - t - b < 0.5f) return NONE
        // Si es muy poco, no vale la pena cambiar la página.
        if (l + r < 0.02f && t + b < 0.02f) return NONE
        return Crop(l, t, r, b)
    }

    /** Proporción ancho/alto de la página ya recortada. */
    fun ratio(base: Float, c: Crop): Float {
        val w = 1f - c.l - c.r
        val h = 1f - c.t - c.b
        return if (w <= 0f || h <= 0f) base else base * w / h
    }
}
