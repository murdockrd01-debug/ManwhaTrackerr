package com.manhwatracker.app.data

/** Filtros extra de la biblioteca (además de estado, lista y género). Lógica pura, con pruebas. */
object LibraryFilter {
    const val UNREAD = "UNREAD"
    const val DOWNLOADED = "DOWNLOADED"
    val all = listOf(UNREAD, DOWNLOADED)

    fun label(f: String) = when (f) {
        UNREAD -> "Con capítulos por leer"
        DOWNLOADED -> "Con capítulos descargados"
        else -> f
    }

    /** Sabemos el total y todavía no llegaste a él. Sin total conocido no se puede afirmar. */
    fun hasUnread(lastChapter: Double, totalChapters: Int): Boolean =
        totalChapters > 0 && lastChapter < totalChapters

    fun matches(filter: String?, lastChapter: Double, totalChapters: Int, titleKey: String, downloaded: Set<String>): Boolean =
        when (filter) {
            UNREAD -> hasUnread(lastChapter, totalChapters)
            DOWNLOADED -> titleKey in downloaded
            else -> true
        }
}
