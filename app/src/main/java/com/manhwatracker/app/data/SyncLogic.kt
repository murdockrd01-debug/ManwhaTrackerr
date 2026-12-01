package com.manhwatracker.app.data

import java.time.LocalDate

/** Reglas de la sincronización de carpetas. Son funciones puras, para poder probarlas sin el teléfono. */
object SyncLogic {

    /** Lo que sabemos de un archivo de la carpeta. */
    data class FileInfo(val name: String, val lastModified: Long, val size: Long)

    /** Identifica una versión concreta de un archivo, para saber si ya la importamos. */
    fun fingerprint(f: FileInfo): String = "${f.name}|${f.lastModified}|${f.size}"

    // ---------------------------------------------------------------- Copia propia

    const val AUTO_PREFIX = "manhwa-tracker-auto-"

    /** Una copia por día: si se repite el día, se reescribe el mismo archivo. */
    fun autoName(date: LocalDate): String = "$AUTO_PREFIX$date.json"

    private val autoRegex =
        Regex("^" + Regex.escape(AUTO_PREFIX) + "(\\d{4}-\\d{2}-\\d{2})(?: \\(\\d+\\))?\\.json$")

    /** true solo para los archivos que creó esta función (nunca toca archivos de otro tipo). */
    fun isAutoName(name: String): Boolean = autoRegex.matches(name)

    fun autoDate(name: String): LocalDate? =
        autoRegex.find(name)?.groupValues?.get(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /** Qué copias automáticas borrar para quedarse con las [keep] más recientes. */
    fun toDelete(files: List<FileInfo>, keep: Int = 7): List<FileInfo> =
        files.filter { isAutoName(it.name) }
            .sortedWith(compareByDescending<FileInfo> { autoDate(it.name) }.thenBy { it.name })
            .drop(keep)

    /** Si ya toca hacer otra copia. Si el reloj retrocedió, también toca. */
    fun isDue(lastAt: Long, now: Long, minInterval: Long): Boolean =
        lastAt <= 0 || now < lastAt || now - lastAt >= minInterval

    // ---------------------------------------------------------------- Sincronizar entre dispositivos

    const val SYNC_PREFIX = "lectoon-sync-"

    /** Cada dispositivo escribe SU propio archivo (así dos dispositivos nunca se pisan). */
    fun syncName(deviceId: String): String = "$SYNC_PREFIX$deviceId.json"

    private val syncRegex = Regex("^" + Regex.escape(SYNC_PREFIX) + "([a-z0-9]{6,32})\\.json$")

    fun isSyncName(name: String): Boolean = syncRegex.matches(name)

    fun deviceIdOf(name: String): String? = syncRegex.find(name)?.groupValues?.get(1)

    /**
     * Archivos de OTROS dispositivos que hay que mezclar: los que no son el nuestro y cuya versión
     * (nombre, hora y tamaño) todavía no importamos. Del más viejo al más nuevo.
     */
    fun toImport(files: List<FileInfo>, ownId: String, seen: Set<String>): List<FileInfo> =
        files.filter { isSyncName(it.name) && deviceIdOf(it.name) != ownId && fingerprint(it) !in seen }
            .sortedBy { it.lastModified }

    /** Cuántos otros dispositivos hay en la carpeta. */
    fun otherDevices(files: List<FileInfo>, ownId: String): Int =
        files.mapNotNull { if (isSyncName(it.name)) deviceIdOf(it.name) else null }.filter { it != ownId }.distinct().size
}
