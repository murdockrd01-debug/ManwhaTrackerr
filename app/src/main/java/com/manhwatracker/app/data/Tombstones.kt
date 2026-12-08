package com.manhwatracker.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Registro de lo que se borró (manhwas y palabras) con la hora del borrado, para poder sincronizar los borrados entre
 * dispositivos. Reglas (todas puras, probadas sin teléfono):
 *  - Un borrado solo alcanza a lo que NO se tocó después de borrarlo: si lo volviste a agregar o editar, gana lo nuevo.
 *  - Los registros se olvidan a los [TTL_MS] (180 días).
 */
object Tombstones {
    const val TTL_MS = 180L * 24 * 60 * 60 * 1000

    class Deleted(val manhwas: Map<String, Long> = emptyMap(), val words: Map<String, Long> = emptyMap()) {
        fun isEmpty() = manhwas.isEmpty() && words.isEmpty()
    }

    /** La palabra se identifica sin importar mayúsculas ni espacios de los lados. */
    fun wordKey(text: String) = text.trim().lowercase()

    /** Un borrado hecho en [deletedAt] se aplica a algo que se tocó por última vez en [lastTouched] solo si no se tocó después. */
    fun appliesTo(deletedAt: Long, lastTouched: Long) = lastTouched <= deletedAt

    /** Algo que llega de otro dispositivo se ignora si aquí se borró después de su última modificación. */
    fun blocksIncoming(deletedAt: Long?, incomingTouched: Long) = deletedAt != null && incomingTouched <= deletedAt

    /** Junta dos registros: de cada elemento se queda con la hora de borrado más reciente. */
    fun merge(a: Map<String, Long>, b: Map<String, Long>): Map<String, Long> {
        val out = a.toMutableMap()
        for ((k, v) in b) if (v > (out[k] ?: Long.MIN_VALUE)) out[k] = v
        return out
    }

    fun prune(m: Map<String, Long>, now: Long): Map<String, Long> = m.filterValues { now - it < TTL_MS && it <= now + 86_400_000L }

    fun toJson(s: Deleted): Pair<JSONArray, JSONArray> {
        fun arr(m: Map<String, Long>, name: String) = JSONArray().also { a ->
            m.forEach { (k, v) -> a.put(JSONObject().put(name, k).put("at", v)) }
        }
        return arr(s.manhwas, "key") to arr(s.words, "key")
    }

    fun fromJson(manhwas: JSONArray?, words: JSONArray?): Deleted {
        fun read(a: JSONArray?): Map<String, Long> {
            if (a == null) return emptyMap()
            val out = HashMap<String, Long>()
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val k = o.optString("key", "").takeIf { it.isNotBlank() } ?: continue
                val at = o.optLong("at", 0L)
                if (at > 0 && at > (out[k] ?: 0L)) out[k] = at
            }
            return out
        }
        return Deleted(read(manhwas), read(words))
    }

    // ---------------------------------------------------------------- Guardado en el teléfono

    private const val FILE = "deleted-items.json"
    private val lock = Any()

    private fun file(c: Context) = File(c.filesDir, FILE)

    fun load(c: Context): Deleted = synchronized(lock) {
        runCatching {
            val f = file(c)
            if (!f.exists()) return Deleted()
            val o = JSONObject(f.readText())
            fromJson(o.optJSONArray("manhwas"), o.optJSONArray("words"))
        }.getOrDefault(Deleted())
    }

    fun save(c: Context, s: Deleted) = synchronized(lock) {
        runCatching {
            val now = System.currentTimeMillis()
            val pruned = Deleted(prune(s.manhwas, now), prune(s.words, now))
            val (m, w) = toJson(pruned)
            file(c).writeText(JSONObject().put("manhwas", m).put("words", w).toString())
        }
        Unit
    }

    fun recordManhwa(c: Context, titleKey: String, now: Long = System.currentTimeMillis()) {
        if (titleKey.isBlank()) return
        val cur = load(c)
        save(c, Deleted(merge(cur.manhwas, mapOf(titleKey to now)), cur.words))
    }

    fun recordWord(c: Context, text: String, now: Long = System.currentTimeMillis()) {
        val k = wordKey(text)
        if (k.isEmpty()) return
        val cur = load(c)
        save(c, Deleted(cur.manhwas, merge(cur.words, mapOf(k to now))))
    }
}

/** Copias de seguridad que se hacen justo antes de aplicar borrados que vienen de otro dispositivo (se guardan las últimas 5). */
object SyncSafety {
    private const val KEEP = 5
    private fun dir(c: Context) = File(c.filesDir, "sync-safety").apply { mkdirs() }

    fun save(c: Context, bytes: ByteArray, now: Long = System.currentTimeMillis()) {
        runCatching {
            val d = dir(c)
            File(d, "antes-$now.json").writeBytes(bytes)
            d.listFiles()?.sortedByDescending { it.name }?.drop(KEEP)?.forEach { it.delete() }
        }
    }

    /** La copia más reciente, o null si nunca hubo borrados aplicados. */
    fun latest(c: Context): File? =
        runCatching { dir(c).listFiles()?.filter { it.name.startsWith("antes-") }?.maxByOrNull { it.name } }.getOrNull()
}
