package com.manhwatracker.app.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

object ReaderSource {
    /** Bordes lisos de una página (para recortarlos). Mide una copia pequeña; ante cualquier fallo, no recorta. */
    fun cropFor(file: File): PageCrop.Crop = try {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, b)
        var s = 1
        while (maxOf(b.outWidth, b.outHeight) / s > 1500) s *= 2
        val o = BitmapFactory.Options().apply { inSampleSize = s; inPreferredConfig = android.graphics.Bitmap.Config.RGB_565 }
        val bm = BitmapFactory.decodeFile(file.path, o)
        if (bm == null) PageCrop.NONE else {
            val w = bm.width; val h = bm.height
            val px = IntArray(w * h)
            bm.getPixels(px, 0, w, 0, 0, w, h)
            bm.recycle()
            PageCrop.detect(px, w, h)
        }
    } catch (_: Throwable) { PageCrop.NONE }

    /** Proporción ancho/alto de una página sin cargarla entera (null si no se pudo medir). */
    fun ratio(ctx: Context, model: Any): Float? {
        val o = BitmapFactory.Options()
        o.inJustDecodeBounds = true
        try {
            when (model) {
                is File -> BitmapFactory.decodeFile(model.path, o)
                is Uri -> ctx.contentResolver.openInputStream(model)?.use { BitmapFactory.decodeStream(it, null, o) }
            }
        } catch (_: Exception) {
            return null
        }
        return ReaderLogic.safeRatio(o.outWidth, o.outHeight)
    }
}
