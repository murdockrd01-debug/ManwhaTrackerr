package com.manhwatracker.app.data

/**
 * Reglas de la pila de pantallas de Explorar. Cada pantalla tiene una clave (o null si nunca se repite, como el lector).
 * Si vas a abrir una pantalla que YA está en la pila (la misma ficha, la misma fuente o la misma búsqueda),
 * en vez de apilarla otra vez se vuelve a esa posición: así "Atrás" no te hace pasar por los mismos sitios varias veces.
 */
object NavStack {
    fun browseKey(srcId: Long) = "browse|$srcId"
    fun detailKey(srcId: Long, pkg: String, mangaUrl: String) = "detail|$srcId|$pkg|$mangaUrl"
    fun searchKey(query: String) = "search|" + query.trim().lowercase()

    /** Cuántas pantallas de la pila actual se conservan antes de poner la nueva (todas si no se repite). */
    fun keepCount(existing: List<String?>, newKey: String?): Int {
        if (newKey == null) return existing.size
        val i = existing.indexOf(newKey)
        return if (i < 0) existing.size else i
    }
}
