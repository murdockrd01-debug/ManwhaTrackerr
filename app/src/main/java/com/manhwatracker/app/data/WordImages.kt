package com.manhwatracker.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Reglas puras de las imágenes de las tarjetas (con pruebas). */
object ImageRules {
    const val MAX_SIDE = 640
    const val MAX_DOWNLOAD = 4 * 1024 * 1024

    /** Tamaño final al reducir una imagen para que su lado mayor no pase de [max]. Nunca la agranda. */
    fun fitSize(w: Int, h: Int, max: Int = MAX_SIDE): Pair<Int, Int> {
        if (w <= 0 || h <= 0) return 1 to 1
        val big = maxOf(w, h)
        if (big <= max) return w to h
        val f = max.toFloat() / big
        return maxOf(1, (w * f).toInt()) to maxOf(1, (h * f).toInt())
    }

    /** Potencia de 2 para decodificar sin gastar memoria de más. */
    fun sampleFor(w: Int, h: Int, max: Int = MAX_SIDE): Int {
        var s = 1
        while (maxOf(w, h) / (s * 2) >= max) s *= 2
        return s
    }

    /** La imagen automática solo se intenta con palabras sueltas (una frase no tiene una imagen que la represente). */
    fun eligibleForAuto(text: String): Boolean {
        val t = text.trim()
        return t.length in 3..24 && t.all { it.isLetter() }
    }

    /** Texto para buscar: sin signos ni espacios sobrantes. */
    fun cleanQuery(text: String): String =
        text.replace(Regex("[^\\p{L}\\p{N}' -]+"), " ").replace(Regex("\\s+"), " ").trim().take(60)

    /** Solo se aceptan nombres sencillos dentro de la carpeta de imágenes (nada de rutas). */
    fun isSafeName(name: String?): Boolean =
        !name.isNullOrBlank() && name.length <= 80 && name.all { it.isLetterOrDigit() || it == '_' || it == '.' || it == '-' } && !name.contains("..")

    fun fileName(prefix: String, stamp: Long): String = "${prefix.filter { it.isLetter() }.ifEmpty { "img" }}_$stamp.jpg"

    /** Recuadro de la captura que se guarda como imagen: alrededor del texto elegido, con bastante contexto. */
    class Region(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width get() = right - left
        val height get() = bottom - top
    }

    fun panelAround(imgW: Int, imgH: Int, l: Int, t: Int, r: Int, b: Int): Region {
        if (imgW <= 1 || imgH <= 1) return Region(0, 0, maxOf(1, imgW), maxOf(1, imgH))
        val bw = maxOf(1, r - l)
        val bh = maxOf(1, b - t)
        val w = minOf(imgW.toFloat(), maxOf(bw * 2.2f, imgW * 0.8f)).toInt()
        val h = minOf(imgH.toFloat(), maxOf(bh * 3f, imgH * 0.4f)).toInt()
        val cx = (l + r) / 2
        val cy = (t + b) / 2
        val left = (cx - w / 2).coerceIn(0, imgW - w)
        val top = (cy - h / 2).coerceIn(0, imgH - h)
        return Region(left, top, left + w, top + h)
    }
}

/** Imágenes de las tarjetas: se guardan en el teléfono (carpeta privada de la app), no en la nube. */
object WordImages {
    class Candidate(val title: String, val thumbUrl: String)

    private fun dir(ctx: Context) = File(ctx.filesDir, "word-images").apply { mkdirs() }

    fun file(ctx: Context, name: String?): File? =
        if (!ImageRules.isSafeName(name)) null else File(dir(ctx), name!!).takeIf { it.isFile }

    fun delete(ctx: Context, name: String?) {
        if (ImageRules.isSafeName(name)) runCatching { File(dir(ctx), name!!).delete() }
    }

    /** Recorta una región de [src] como copia nueva (la original no se toca). */
    fun crop(src: Bitmap, r: ImageRules.Region): Bitmap? = runCatching {
        val l = r.left.coerceIn(0, src.width - 1)
        val t = r.top.coerceIn(0, src.height - 1)
        val out = Bitmap.createBitmap(src, l, t, r.width.coerceIn(1, src.width - l), r.height.coerceIn(1, src.height - t))
        // Si el recorte es toda la imagen puede devolver la misma: se hace copia para que reciclarla no dañe la original.
        if (out === src) src.copy(Bitmap.Config.ARGB_8888, false) else out
    }.getOrNull()

    /** Guarda [bmp] reducida como JPEG. Devuelve el nombre del archivo o null si falló. */
    suspend fun saveBitmap(ctx: Context, bmp: Bitmap, prefix: String): String? = withContext(Dispatchers.IO) {
        try {
            val (w, h) = ImageRules.fitSize(bmp.width, bmp.height)
            val scaled = if (w == bmp.width && h == bmp.height) bmp else Bitmap.createScaledBitmap(bmp, w, h, true)
            val name = ImageRules.fileName(prefix, System.currentTimeMillis())
            File(dir(ctx), name).outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 78, it) }
            if (scaled !== bmp) scaled.recycle()
            name
        } catch (_: Throwable) { null }
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        val s = ImageRules.sampleFor(o.outWidth, o.outHeight)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
    }

    suspend fun saveFromUri(ctx: Context, uri: android.net.Uri, prefix: String): String? = withContext(Dispatchers.IO) {
        try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            if (bytes.size > 20 * 1024 * 1024) return@withContext null
            val bmp = decode(bytes) ?: return@withContext null
            saveBitmap(ctx, bmp, prefix).also { bmp.recycle() }
        } catch (_: Throwable) { null }
    }

    private fun httpBytes(url: String, max: Int): ByteArray? {
        if (!url.startsWith("https://")) return null
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 8_000; c.readTimeout = 10_000
            c.setRequestProperty("User-Agent", "ManhwaTracker/1.1 (personal English study app)")
            if (c.responseCode != 200) return null
            val out = ByteArrayOutputStream()
            c.inputStream.use { ins ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > max) return null
                }
            }
            out.toByteArray()
        } catch (_: Throwable) { null } finally { c.disconnect() }
    }

    /** Miniatura para mostrar en la lista de opciones (se baja con la identificación de la app, que Wikimedia pide). */
    suspend fun thumb(url: String): Bitmap? = withContext(Dispatchers.IO) {
        val b = httpBytes(url, ImageRules.MAX_DOWNLOAD) ?: return@withContext null
        try { decode(b) } catch (_: Throwable) { null }
    }

    suspend fun saveFromUrl(ctx: Context, url: String, prefix: String): String? = withContext(Dispatchers.IO) {
        val bytes = httpBytes(url, ImageRules.MAX_DOWNLOAD) ?: return@withContext null
        val bmp = try { decode(bytes) } catch (_: Throwable) { null } ?: return@withContext null
        saveBitmap(ctx, bmp, prefix).also { bmp.recycle() }
    }

    /**
     * Imágenes de Wikipedia relacionadas con [query] (la foto principal de cada artículo que coincide).
     * Funciona bien con cosas concretas; con ideas abstractas puede traer poco o nada. Null = no hubo conexión.
     */
    suspend fun search(query: String): List<Candidate>? = withContext(Dispatchers.IO) {
        val q = ImageRules.cleanQuery(query)
        if (q.isEmpty()) return@withContext emptyList()
        val url = "https://en.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=" +
            URLEncoder.encode(q, "UTF-8") + "&gsrlimit=12&prop=pageimages&piprop=thumbnail&pithumbsize=480&pilimit=12" +
            "&format=json&formatversion=2"
        val bytes = httpBytes(url, 512 * 1024) ?: return@withContext null
        try {
            val pages = JSONObject(String(bytes)).optJSONObject("query")?.optJSONArray("pages") ?: return@withContext emptyList()
            val list = ArrayList<Pair<Int, Candidate>>()
            for (i in 0 until pages.length()) {
                val p = pages.optJSONObject(i) ?: continue
                val title = p.optString("title")
                val src = p.optJSONObject("thumbnail")?.optString("source").orEmpty()
                if (src.isEmpty() || title.contains("disambiguation", true) || title.startsWith("List of", true)) continue
                list += p.optInt("index", i) to Candidate(title, src)
            }
            list.sortedBy { it.first }.map { it.second }.take(8)
        } catch (_: Throwable) { emptyList() }
    }

    /** Pone [name] como imagen de la palabra y borra la anterior (si había). */
    suspend fun attach(ctx: Context, wordId: Long, name: String?) {
        val dao = AppDatabase.get(ctx).words()
        val w = dao.findById(wordId)
        if (w == null) { delete(ctx, name); return }
        if (w.image != name) delete(ctx, w.image)
        dao.update(w.copy(image = name))
    }
}
