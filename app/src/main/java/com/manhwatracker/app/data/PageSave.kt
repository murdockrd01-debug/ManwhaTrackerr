package com.manhwatracker.app.data

/** Nombres y tipos de archivo al guardar o compartir una página del lector. Lógica pura, con pruebas. */
object PageSave {
    fun extFor(mime: String?): String = when (mime?.lowercase()) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/avif" -> "avif"
        else -> "jpg"
    }

    fun mimeFor(mime: String?): String = if (mime != null && mime.startsWith("image/")) mime else "image/jpeg"

    /** "Titulo - Capitulo - p03.jpg", sin símbolos que el sistema de archivos no acepta. */
    fun fileName(title: String, chapter: String, page: Int, ext: String): String {
        fun clean(s: String) = s.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+"), " ").replace(Regex("\\s+"), " ").trim().take(60)
        val parts = listOf(clean(title), clean(chapter)).filter { it.isNotEmpty() }
        val base = if (parts.isEmpty()) "Lectoon" else parts.joinToString(" - ")
        return base + " - p" + page.toString().padStart(2, '0') + "." + ext
    }
}
