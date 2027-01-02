package com.manhwatracker.app.data

import android.content.Context
import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Preferencias pequeñas: último manhwa usado y si la barra rápida está activada. */
object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    fun lastManhwa(c: Context): String? = p(c).getString("last_manhwa", null)
    fun lastChapter(c: Context): String? = p(c).getString("last_chapter", null)

    fun setLast(c: Context, manhwa: String?, chapter: String?) {
        p(c).edit().putString("last_manhwa", manhwa).putString("last_chapter", chapter).apply()
    }

    // ---- Modo de la app (con o sin estudio de inglés)
    /** null = todavía no se eligió. */
    fun studyEnabled(c: Context): Boolean? =
        if (p(c).contains("study_enabled")) p(c).getBoolean("study_enabled", true) else null

    fun setStudyEnabled(c: Context, on: Boolean) {
        p(c).edit().putBoolean("study_enabled", on).apply()
    }

    /** true si la app ya guardó alguna preferencia (o sea, no es una instalación nueva). */
    fun hasAnySettings(c: Context): Boolean = p(c).all.isNotEmpty()

    // ---- Apariencia
    fun palette(c: Context): String = p(c).getString("palette", "VIOLET") ?: "VIOLET"
    fun themeMode(c: Context): String = p(c).getString("theme_mode", "SYSTEM") ?: "SYSTEM"
    fun amoled(c: Context): Boolean = p(c).getBoolean("amoled", false)
    fun customHue(c: Context): Float = p(c).getFloat("custom_hue", 200f)
    fun customAccent(c: Context): Float = p(c).getFloat("custom_accent", 320f)
    fun setLook(c: Context, palette: String, mode: String, amoled: Boolean, hue: Float, accent: Float) {
        p(c).edit().putString("palette", palette).putString("theme_mode", mode).putBoolean("amoled", amoled)
            .putFloat("custom_hue", hue).putFloat("custom_accent", accent).apply()
    }

    // ---- Avisos de capítulos nuevos
    fun updatesEnabled(c: Context): Boolean = p(c).getBoolean("updates_enabled", true)
    fun setUpdatesEnabled(c: Context, on: Boolean) { p(c).edit().putBoolean("updates_enabled", on).apply() }
    fun askedNotifications(c: Context): Boolean = p(c).getBoolean("asked_notif", false)
    fun setAskedNotifications(c: Context) { p(c).edit().putBoolean("asked_notif", true).apply() }

    // ---- Lector en línea
    fun readerMode(c: Context): String = ReaderTap.normalizeMode(p(c).getString("reader_mode", null))
    fun setReaderMode(c: Context, v: String) { p(c).edit().putString("reader_mode", v).apply() }

    // ---- Ajustes de lectura (ver ReaderLook)
    fun readerBg(c: Context): String = ReaderLook.normalizeBg(p(c).getString("reader_bg", null))
    fun setReaderBg(c: Context, v: String) { p(c).edit().putString("reader_bg", v).apply() }
    fun readerFilter(c: Context): String = ReaderLook.normalizeFilter(p(c).getString("reader_filter", null))
    fun setReaderFilter(c: Context, v: String) { p(c).edit().putString("reader_filter", v).apply() }
    fun readerDim(c: Context): Float = ReaderLook.dim(p(c).getFloat("reader_dim", 0f))
    fun setReaderDim(c: Context, v: Float) { p(c).edit().putFloat("reader_dim", ReaderLook.dim(v)).apply() }
    fun readerFit(c: Context): String = ReaderLook.normalizeFit(p(c).getString("reader_fit", null))
    fun setReaderFit(c: Context, v: String) { p(c).edit().putString("reader_fit", v).apply() }
    fun readerSide(c: Context): Int = ReaderLook.side(p(c).getInt("reader_side", 0))
    fun setReaderSide(c: Context, v: Int) { p(c).edit().putInt("reader_side", ReaderLook.side(v)).apply() }
    fun readerVolume(c: Context): Boolean = p(c).getBoolean("reader_volume", false)
    fun setReaderVolume(c: Context, on: Boolean) { p(c).edit().putBoolean("reader_volume", on).apply() }

    fun readerOrient(c: Context): String = ReaderLook.normalizeOrientation(p(c).getString("reader_orient", null))
    fun setReaderOrient(c: Context, v: String) { p(c).edit().putString("reader_orient", v).apply() }
    fun readerInvertTap(c: Context): Boolean = p(c).getBoolean("reader_invert_tap", false)
    fun setReaderInvertTap(c: Context, on: Boolean) { p(c).edit().putBoolean("reader_invert_tap", on).apply() }
    /** Orden de la lista de capítulos al abrir un manhwa: false = del 1 hacia arriba (por defecto), true = el más nuevo primero. */
    fun chaptersNewestFirst(c: Context): Boolean = p(c).getBoolean("chapters_newest_first", false)
    fun setChaptersNewestFirst(c: Context, on: Boolean) { p(c).edit().putBoolean("chapters_newest_first", on).apply() }
    /** Al guardar texto desde una captura, guardar también el recorte de la página como imagen de la tarjeta. */
    fun captureImage(c: Context): Boolean = p(c).getBoolean("capture_image", true)
    fun setCaptureImage(c: Context, on: Boolean) { p(c).edit().putBoolean("capture_image", on).apply() }
    /** Poner sola una imagen de Wikipedia a las palabras sueltas (puede equivocarse; se puede cambiar o quitar). */
    fun autoImage(c: Context): Boolean = p(c).getBoolean("auto_image", false)
    fun setAutoImage(c: Context, on: Boolean) { p(c).edit().putBoolean("auto_image", on).apply() }
    fun readerCrop(c: Context): Boolean = p(c).getBoolean("reader_crop", false)
    fun setReaderCrop(c: Context, on: Boolean) { p(c).edit().putBoolean("reader_crop", on).apply() }
    fun readerPageNum(c: Context): Boolean = p(c).getBoolean("reader_page_num", false)
    fun setReaderPageNum(c: Context, on: Boolean) { p(c).edit().putBoolean("reader_page_num", on).apply() }

    // ---- Descargas
    fun wifiOnly(c: Context): Boolean = p(c).getBoolean("dl_wifi_only", false)
    fun setWifiOnly(c: Context, on: Boolean) { p(c).edit().putBoolean("dl_wifi_only", on).apply() }

    // ---- Filtros guardados por fuente
    fun sourceFilters(c: Context, srcId: Long): String? = p(c).getString("src_filters_$srcId", null)
    fun setSourceFilters(c: Context, srcId: Long, v: String?) {
        p(c).edit().apply { if (v == null) remove("src_filters_$srcId") else putString("src_filters_$srcId", v) }.apply()
    }

    /** Fuentes favoritas y ocultas (claves "paquete:id", ver SourceOrder). */
    fun favSources(c: Context): Set<String> = p(c).getStringSet("fav_sources", emptySet())?.toSet() ?: emptySet()
    fun setFavSources(c: Context, v: Set<String>) { p(c).edit().putStringSet("fav_sources", v).apply() }
    fun hiddenSources(c: Context): Set<String> = p(c).getStringSet("hidden_sources", emptySet())?.toSet() ?: emptySet()
    fun setHiddenSources(c: Context, v: Set<String>) { p(c).edit().putStringSet("hidden_sources", v).apply() }

    /** Estructuras gramaticales: cuáles marcaste como entendidas y tus notas. */
    fun structDone(c: Context): Set<String> = p(c).getStringSet("struct_done", emptySet())?.toSet() ?: emptySet()
    fun setStructDone(c: Context, v: Set<String>) { p(c).edit().putStringSet("struct_done", v).apply() }
    fun structNote(c: Context, id: String): String = p(c).getString("struct_note_$id", "") ?: ""
    fun setStructNote(c: Context, id: String, v: String) {
        p(c).edit().apply { if (v.isBlank()) remove("struct_note_$id") else putString("struct_note_$id", v) }.apply()
    }

    /** Resultados de los ejercicios de gramática (ver DrillStats). */
    fun drillStats(c: Context): String = p(c).getString("drill_stats", "") ?: ""
    fun setDrillStats(c: Context, v: String) { p(c).edit().putString("drill_stats", v).apply() }

    /** Frases propias que el usuario quiere analizar y practicar en Estructuras (una por línea). */
    fun structPhrases(c: Context): List<String> =
        (p(c).getString("struct_phrases", "") ?: "").split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    fun setStructPhrases(c: Context, v: List<String>) { p(c).edit().putString("struct_phrases", v.joinToString("\n")).apply() }

    /** Pasar solo al siguiente capítulo al llegar al final (por defecto sí). */
    fun autoAdvance(c: Context): Boolean = p(c).getBoolean("auto_advance", true)
    fun setAutoAdvance(c: Context, on: Boolean) { p(c).edit().putBoolean("auto_advance", on).apply() }

    /** Bajar solos los siguientes capítulos mientras lees. */
    fun autoNext(c: Context): Boolean = p(c).getBoolean("auto_next", false)
    fun setAutoNext(c: Context, on: Boolean) { p(c).edit().putBoolean("auto_next", on).apply() }

    // ---- Carátulas
    fun coverSize(c: Context): String = CoverStyle.normalize(p(c).getString("cover_size", null))
    fun setCoverSize(c: Context, v: String) { p(c).edit().putString("cover_size", v).apply() }
    fun blurAdult(c: Context): Boolean = p(c).getBoolean("blur_adult", false)
    fun setBlurAdult(c: Context, on: Boolean) { p(c).edit().putBoolean("blur_adult", on).apply() }
    fun blurEcchi(c: Context): Boolean = p(c).getBoolean("blur_ecchi", false)
    fun setBlurEcchi(c: Context, on: Boolean) { p(c).edit().putBoolean("blur_ecchi", on).apply() }
    /** Marcas manuales +18: "titleKey" = sí, "!titleKey" = no (aunque el género diga lo contrario). */
    fun adultMarks(c: Context): Map<String, Boolean> =
        (p(c).getStringSet("adult_marks", emptySet()) ?: emptySet()).associate {
            if (it.startsWith("!")) it.substring(1) to false else it to true
        }
    fun setAdultMarks(c: Context, m: Map<String, Boolean>) {
        p(c).edit().putStringSet("adult_marks", m.map { (k, v) -> if (v) k else "!$k" }.toSet()).apply()
    }

    fun sort(c: Context): String = p(c).getString("sort", "RECENT") ?: "RECENT"
    fun setSort(c: Context, value: String) {
        p(c).edit().putString("sort", value).apply()
    }

    /** true = la lista de manhwas se ve como cuadrícula de portadas. */
    fun grid(c: Context): Boolean = p(c).getBoolean("grid", false)
    fun setGrid(c: Context, on: Boolean) {
        p(c).edit().putBoolean("grid", on).apply()
    }

    // ---- Sincronización por wifi (ver LanSync): última dirección usada
    fun lanAddress(c: Context): String = p(c).getString("lan_address", "") ?: ""
    fun setLanAddress(c: Context, v: String) { p(c).edit().putString("lan_address", v).apply() }

    // ---- Sincronizar entre dispositivos (ver DeviceSync)
    fun syncEnabled(c: Context): Boolean = p(c).getBoolean("sync_enabled", false)
    fun setSyncEnabled(c: Context, on: Boolean) { p(c).edit().putBoolean("sync_enabled", on).apply() }
    /** Identificador de este dispositivo (se crea una vez y no cambia). */
    fun deviceId(c: Context): String {
        p(c).getString("device_id", null)?.let { return it }
        val id = java.util.UUID.randomUUID().toString().replace("-", "").take(10)
        p(c).edit().putString("device_id", id).apply()
        return id
    }
    fun syncSeen(c: Context): Set<String> = p(c).getStringSet("sync_seen", emptySet())?.toSet() ?: emptySet()
    fun setSyncSeen(c: Context, v: Set<String>) { p(c).edit().putStringSet("sync_seen", v).apply() }
    fun syncHash(c: Context): String? = p(c).getString("sync_hash", null)
    fun setSyncHash(c: Context, v: String?) { p(c).edit().putString("sync_hash", v).apply() }
    fun syncLastAt(c: Context): Long = p(c).getLong("sync_last_at", 0L)
    fun syncOthers(c: Context): Int = p(c).getInt("sync_others", 0)
    fun syncError(c: Context): String? = p(c).getString("sync_error", null)
    fun setSyncResult(c: Context, at: Long, others: Int, error: String?) {
        p(c).edit().putLong("sync_last_at", at).putInt("sync_others", others).putString("sync_error", error).apply()
    }

    // ---- Copia automática de mis datos (ver AutoSync)
    fun backupFolder(c: Context): String? = p(c).getString("backup_folder", null)
    fun setBackupFolder(c: Context, uri: String?) {
        p(c).edit().putString("backup_folder", uri).apply()
    }

    fun lastBackupAt(c: Context): Long = p(c).getLong("backup_last_at", 0L)
    fun lastBackupName(c: Context): String? = p(c).getString("backup_last_name", null)
    fun setLastBackup(c: Context, at: Long, name: String?) {
        p(c).edit().putLong("backup_last_at", at).putString("backup_last_name", name).apply()
    }

    fun backupError(c: Context): String? = p(c).getString("backup_error", null)
    fun setBackupError(c: Context, message: String?) {
        p(c).edit().putString("backup_error", message).apply()
    }

    /** true = en el repaso salen primero las palabras más útiles. */
    fun reviewByUse(c: Context): Boolean = p(c).getBoolean("review_by_use", true)
    fun setReviewByUse(c: Context, on: Boolean) {
        p(c).edit().putBoolean("review_by_use", on).apply()
    }

    /** Burbuja flotante para escribir palabras (la muestra el servicio de captura). */
    fun bubble(c: Context): Boolean = p(c).getBoolean("bubble", false)
    fun setBubble(c: Context, on: Boolean) {
        p(c).edit().putBoolean("bubble", on).apply()
    }
    fun bubbleX(c: Context): Int = p(c).getInt("bubble_x", -1)
    fun bubbleY(c: Context): Int = p(c).getInt("bubble_y", -1)
    fun setBubblePos(c: Context, x: Int, y: Int) {
        p(c).edit().putInt("bubble_x", x).putInt("bubble_y", y).apply()
    }

    /** Última versión con la que se abrió la app (para mostrar las novedades tras actualizar). */
    fun lastVersion(c: Context): String? = p(c).getString("last_version", null)
    fun setLastVersion(c: Context, v: String) {
        p(c).edit().putString("last_version", v).apply()
    }

    /** true = la app se cerró por un error y todavía no se avisó al usuario. */
    fun crashPending(c: Context): Boolean = p(c).getBoolean("crash_pending", false)
    fun setCrashPending(c: Context, on: Boolean) {
        p(c).edit().putBoolean("crash_pending", on).apply()
    }

    /** Huella del contenido de la última copia automática (para no repetirla si nada cambió). */
    fun lastBackupHash(c: Context): String? = p(c).getString("backup_hash", null)
    fun setLastBackupHash(c: Context, h: String) {
        p(c).edit().putString("backup_hash", h).apply()
    }

    // ---- Progreso con AniList (Komikku lo sube solo cuando terminas un capítulo)
    fun anilistUser(c: Context): String? = p(c).getString("anilist_user", null)?.takeIf { it.isNotBlank() }
    fun setAnilistUser(c: Context, v: String?) {
        p(c).edit().putString("anilist_user", v).apply()
    }
    fun anilistAuto(c: Context): Boolean = p(c).getBoolean("anilist_auto", true)
    fun setAnilistAuto(c: Context, on: Boolean) {
        p(c).edit().putBoolean("anilist_auto", on).apply()
    }
    fun anilistAddNew(c: Context): Boolean = p(c).getBoolean("anilist_add_new", false)
    fun setAnilistAddNew(c: Context, on: Boolean) {
        p(c).edit().putBoolean("anilist_add_new", on).apply()
    }
    fun anilistLastAt(c: Context): Long = p(c).getLong("anilist_last_at", 0L)
    fun setAnilistLastAt(c: Context, at: Long) {
        p(c).edit().putLong("anilist_last_at", at).apply()
    }

    fun language(c: Context): String = p(c).getString("language", "auto") ?: "auto"
    fun setLanguage(c: Context, v: String) {
        p(c).edit().putString("language", v).apply()
    }

    // ---- Avisos de versión nueva
    fun updateCheck(c: Context): Boolean = p(c).getBoolean("update_check", true)
    fun setUpdateCheck(c: Context, on: Boolean) {
        p(c).edit().putBoolean("update_check", on).apply()
    }
    /** Versión nueva que el usuario ya vio, para no repetir el aviso. */
    fun seenUpdate(c: Context): String? = p(c).getString("seen_update", null)
    fun setSeenUpdate(c: Context, v: String) {
        p(c).edit().putString("seen_update", v).apply()
    }

    fun quickBar(c: Context): Boolean = p(c).getBoolean("quick_bar", false)
    fun setQuickBar(c: Context, on: Boolean) {
        p(c).edit().putBoolean("quick_bar", on).apply()
    }
}

private object Http {
    suspend fun get(url: String): String? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
                // Wikimedia pide identificar la app.
                setRequestProperty("User-Agent", "ManhwaTracker/1.1 (personal English study app)")
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            text
        } catch (e: Exception) {
            null
        }
    }
}

private fun htmlToText(html: String): String =
    Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString().replace(Regex("\\s+"), " ").trim()

/** Traducción inglés -> español con MyMemory (gratis, sin cuenta). */
object Translator {

    // MyMemory acepta unos 500 caracteres por consulta, así que se parte el texto largo.
    private fun chunks(text: String, max: Int = 400): List<String> {
        if (text.length <= max) return listOf(text)
        val out = mutableListOf<String>()
        var current = StringBuilder()
        for (word in text.split(Regex("\\s+"))) {
            if (current.isNotEmpty() && current.length + word.length + 1 > max) {
                out += current.toString()
                current = StringBuilder()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(word)
        }
        if (current.isNotEmpty()) out += current.toString()
        return out
    }

    private suspend fun translateChunk(text: String): String? {
        val q = URLEncoder.encode(text, "UTF-8")
        val body = Http.get("https://api.mymemory.translated.net/get?q=$q&langpair=en%7Ces") ?: return null
        return try {
            val json = JSONObject(body)
            if (json.optInt("responseStatus", 200) != 200) return null
            val raw = json.optJSONObject("responseData")?.optString("translatedText").orEmpty()
            // Si se acabó el cupo diario gratis, MyMemory devuelve un aviso en vez de traducción.
            if (raw.isBlank() || raw.contains("MYMEMORY WARNING", ignoreCase = true)) null
            else htmlToText(raw)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun toSpanish(text: String): String? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        val parts = mutableListOf<String>()
        for (chunk in chunks(clean)) {
            parts += translateChunk(chunk) ?: return null
        }
        return parts.joinToString(" ")
    }
}

/** Lo que devuelve una búsqueda de diccionario: hasta 2 significados y un ejemplo. */
private class Entry(val definitions: List<String>, val example: String?, val source: String)

/** Definición lista para guardar: en inglés, en español y un ejemplo. */
class Defined(val english: String, val spanish: String?, val example: String?)

/** Diccionarios gratuitos y sin cuenta: dictionaryapi.dev y Wiktionary. */
object Dictionary {

    private val stopWords = setOf(
        "the", "and", "but", "for", "you", "your", "are", "was", "were", "with", "that", "this",
        "have", "has", "had", "not", "what", "when", "where", "who", "how", "why", "can", "will",
        "would", "could", "should", "from", "they", "them", "their", "there", "here", "our", "his",
        "her", "its", "been", "being", "just", "than", "then", "about", "into", "over", "some",
        "very", "also", "only", "even", "much", "more", "such", "does", "did", "get", "got"
    )

    private suspend fun fromDictionaryApi(word: String): Entry? {
        val body = Http.get(
            "https://api.dictionaryapi.dev/api/v2/entries/en/" + URLEncoder.encode(word, "UTF-8")
        ) ?: return null
        return try {
            val meanings = JSONArray(body).optJSONObject(0)?.optJSONArray("meanings") ?: return null
            val definitions = mutableListOf<String>()
            val examples = mutableListOf<String>()
            for (i in 0 until meanings.length()) {
                val m = meanings.getJSONObject(i)
                val pos = m.optString("partOfSpeech")
                val defs = m.optJSONArray("definitions") ?: continue
                for (j in 0 until defs.length()) {
                    val d = defs.getJSONObject(j)
                    val text = d.optString("definition")
                    if (examples.size < 3) {
                        val e = d.optString("example")
                        if (e.isNotBlank()) examples += e
                    }
                    if (j == 0 && text.isNotBlank() && definitions.size < 2) {
                        definitions += if (pos.isNotBlank()) "($pos) $text" else text
                    }
                }
            }
            if (definitions.isEmpty()) null else Entry(definitions, examples.joinToString("\n").ifEmpty { null }, "dictionaryapi.dev")
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun fromWiktionary(term: String): Entry? {
        for (candidate in listOf(term.lowercase(), term).distinct()) {
            val path = URLEncoder.encode(candidate, "UTF-8").replace("+", "%20")
            val body = Http.get("https://en.wiktionary.org/api/rest_v1/page/definition/$path") ?: continue
            try {
                val entries = JSONObject(body).optJSONArray("en") ?: continue
                val definitions = mutableListOf<String>()
                val examples = mutableListOf<String>()
                for (i in 0 until entries.length()) {
                    val e = entries.getJSONObject(i)
                    val pos = e.optString("partOfSpeech").lowercase()
                    val defs = e.optJSONArray("definitions") ?: continue
                    for (j in 0 until defs.length()) {
                        val d = defs.getJSONObject(j)
                        val text = htmlToText(d.optString("definition"))
                        if (text.isBlank()) continue
                        if (examples.size < 3) {
                            val parsed = d.optJSONArray("parsedExamples")?.optJSONObject(0)?.optString("example")
                            val plain = d.optJSONArray("examples")?.optString(0)
                            val raw = parsed?.takeIf { it.isNotBlank() } ?: plain
                            if (!raw.isNullOrBlank()) examples += htmlToText(raw)
                        }
                        if (definitions.size < 2) {
                            definitions += if (pos.isNotBlank()) "($pos) $text" else text
                        }
                        break // solo la primera definición de cada categoría gramatical
                    }
                }
                if (definitions.isNotEmpty()) return Entry(definitions, examples.joinToString("\n").ifEmpty { null }, "Wiktionary")
            } catch (e: Exception) {
                // pasa a la siguiente variante
            }
        }
        return null
    }

    /** WordNet vía Datamuse: tiene muchas palabras que los otros diccionarios no traen. */
    private suspend fun fromDatamuse(word: String): Entry? {
        val body = Http.get(
            "https://api.datamuse.com/words?sp=" + URLEncoder.encode(word, "UTF-8") + "&md=d&max=1"
        ) ?: return null
        return try {
            val first = JSONArray(body).optJSONObject(0) ?: return null
            if (!first.optString("word").equals(word, ignoreCase = true)) return null
            val defs = first.optJSONArray("defs") ?: return null
            val seen = mutableSetOf<String>()
            val out = mutableListOf<String>()
            for (i in 0 until defs.length()) {
                val parts = defs.optString(i).split("\t", limit = 2)
                if (parts.size < 2) continue
                val pos = when (parts[0]) {
                    "n" -> "noun"
                    "v" -> "verb"
                    "adj" -> "adjective"
                    "adv" -> "adverb"
                    else -> ""
                }
                if (out.size >= 2 || !seen.add(pos)) continue
                val text = parts[1].trim()
                out += if (pos.isNotBlank()) "($pos) $text" else text
            }
            if (out.isEmpty()) null else Entry(out, null, "WordNet")
        } catch (e: Exception) {
            null
        }
    }

    /** Busca el primer texto en español dentro de la respuesta de Tatoeba (que anida listas y objetos). */
    private fun findSpanish(node: Any?): String? = when (node) {
        is JSONObject ->
            if (node.optString("lang") == "spa" && node.optString("text").isNotBlank()) node.optString("text").trim()
            else node.keys().asSequence().firstNotNullOfOrNull { findSpanish(node.opt(it)) }
        is JSONArray -> (0 until node.length()).firstNotNullOfOrNull { findSpanish(node.opt(it)) }
        else -> null
    }

    /**
     * Oraciones reales de ejemplo (Tatoeba, gratis y sin cuenta), con su traducción al español si la tienen.
     * Cada línea sale como "inglés⇒español".
     */
    private suspend fun fromTatoeba(term: String): List<String> {
        val q = URLEncoder.encode(term.trim(), "UTF-8")
        val body = Http.get(
            "https://tatoeba.org/en/api_v0/search?from=eng&query=$q&orphans=no&unapproved=no" +
                "&sort=relevance&trans_filter=limit&trans_to=spa"
        ) ?: return emptyList()
        return try {
            val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
            val out = mutableListOf<String>()
            for (i in 0 until results.length()) {
                val r = results.getJSONObject(i)
                val text = r.optString("text").trim()
                if (text.length !in 15..120 || !text.contains(term.trim(), ignoreCase = true)) continue
                val spanish = findSpanish(r.opt("translations"))
                out += if (spanish != null) "$text⇒$spanish" else text
                if (out.size >= 3) break
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Frecuencia aproximada en veces por millón, con Datamuse.
     * Para frases se calcula una estimación geométrica de sus palabras importantes,
     * ignorando artículos, pronombres y auxiliares. No representa la frecuencia exacta
     * de la expresión completa. null significa que falló la conexión y se puede reintentar.
     */
    suspend fun frequency(text: String): Double? {
        val tokens = Regex("[\\p{L}]+").findAll(text.lowercase()).map { it.value }.toList()
        if (tokens.isEmpty()) return null
        if (tokens.size == 1) return frequencyOfWord(tokens.first())

        val ignored = setOf(
            "a", "an", "the", "and", "but", "or", "nor", "for", "so", "yet",
            "i", "you", "he", "she", "it", "we", "they", "me", "him", "her", "us", "them",
            "my", "your", "his", "its", "our", "their", "this", "that", "these", "those",
            "am", "is", "are", "was", "were", "be", "been", "being",
            "do", "does", "did", "have", "has", "had",
            "will", "would", "shall", "should", "can", "could", "may", "might", "must",
            "not", "no", "if", "then", "than", "when", "while", "because", "who", "what",
            "where", "why", "how", "of", "at", "from", "into", "with", "as"
        )
        // Se conservan partículas cortas como "up", "off" y "out": son esenciales
        // para reconocer expresiones como "come up" o "give up".
        val important = tokens.filter { it !in ignored }.distinct().take(4)
        if (important.isEmpty()) return null

        val values = mutableListOf<Double>()
        for (word in important) {
            val value = frequencyOfWord(word) ?: return null
            if (value <= 0.0) return 0.0
            values += value
            delay(120)
        }
        if (values.isEmpty()) return 0.0
        return kotlin.math.exp(values.map { kotlin.math.ln(it) }.average())
    }

    private suspend fun frequencyOfWord(word: String): Double? {
        val w = word.lowercase().trim { !it.isLetter() }
        if (w.isEmpty()) return null
        val body = Http.get(
            "https://api.datamuse.com/words?sp=" + URLEncoder.encode(w, "UTF-8") + "&md=f&max=1"
        ) ?: return null
        return try {
            val first = JSONArray(body).optJSONObject(0)
            if (first == null || !first.optString("word").equals(w, ignoreCase = true)) {
                0.0
            } else {
                val tags = first.optJSONArray("tags")
                val list = (0 until (tags?.length() ?: 0)).map { tags!!.optString(it) }
                Utility.parseFreqTag(list) ?: 0.0
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun cleanUrban(s: String) =
        s.replace("[", "").replace("]", "").replace(Regex("\\s+"), " ").trim()

    /** Jerga y expresiones informales (escrito por usuarios, puede ser crudo o impreciso). */
    private suspend fun fromUrban(term: String): Entry? {
        val body = Http.get(
            "https://api.urbandictionary.com/v0/define?term=" + URLEncoder.encode(term, "UTF-8")
        ) ?: return null
        return try {
            val list = JSONObject(body).optJSONArray("list") ?: return null
            var best: JSONObject? = null
            for (i in 0 until minOf(list.length(), 5)) {
                val o = list.getJSONObject(i)
                if (best == null || o.optInt("thumbs_up") > best.optInt("thumbs_up")) best = o
            }
            val b = best ?: return null
            val def = cleanUrban(b.optString("definition"))
            if (def.isBlank()) return null
            val ex = cleanUrban(b.optString("example")).takeIf { it.isNotBlank() }
            Entry(listOf("(slang) " + def.take(250)), ex?.take(200), "Urban Dictionary")
        } catch (e: Exception) {
            null
        }
    }

    /** Nombres propios, lugares y términos que no están en un diccionario. */
    private suspend fun fromWikipedia(term: String): Entry? {
        val title = URLEncoder.encode(
            term.trim().replaceFirstChar { it.uppercase() }.replace(' ', '_'), "UTF-8"
        )
        val body = Http.get("https://en.wikipedia.org/api/rest_v1/page/summary/$title") ?: return null
        return try {
            val json = JSONObject(body)
            if (json.optString("type") != "standard") return null
            val extract = json.optString("extract").trim()
            if (extract.isBlank()) return null
            val first = extract.split(Regex("(?<=[.!?])\\s+")).first().take(300)
            Entry(listOf("(Wikipedia) $first"), null, "Wikipedia")
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Prueba las fuentes en orden hasta que una responda.
     * deep = false se usa para las palabras sueltas de una frase (más rápido).
     */
    private suspend fun lookupEntry(term: String, deep: Boolean = true): Entry? {
        val isSingleWord = !term.contains(' ')
        val w = term.lowercase().trim { !it.isLetter() }

        if (isSingleWord && w.isNotEmpty()) fromDictionaryApi(w)?.let { return it }
        fromWiktionary(term)?.let { return it }
        if (isSingleWord && w.isNotEmpty()) fromDatamuse(w)?.let { return it }
        if (!deep) return null

        // Con mayúscula inicial parece un nombre propio: Wikipedia primero. Si no, jerga primero.
        val looksLikeName = term.firstOrNull()?.isUpperCase() == true
        if (looksLikeName) {
            fromWikipedia(term)?.let { return it }
            fromUrban(term)?.let { return it }
        } else {
            fromUrban(term)?.let { return it }
            fromWikipedia(term)?.let { return it }
        }
        return null
    }

    private fun stripPos(line: String) = line.replace(Regex("^\\([^)]*\\)\\s*"), "")

    /** Palabras importantes de una frase (sin las más comunes), máximo 4. */
    private fun keyWords(text: String): List<String> =
        text.split(Regex("\\s+"))
            .map { it.lowercase().trim { c -> !c.isLetter() } }
            .filter { it.length >= 4 && it !in stopWords && it.all { c -> c.isLetter() } }
            .distinct()
            .take(4)

    suspend fun define(text: String): Defined? {
        val clean = text.trim()
        if (clean.isEmpty()) return null

        // 1) El texto completo como entrada: palabras sueltas y expresiones (give up, piece of cake...)
        lookupEntry(clean)?.let { entry ->
            val spanish = entry.definitions
                .map { Translator.toSpanish(stripPos(it).take(400)) }
                .takeIf { list -> list.any { it != null } }
                ?.joinToString("\n") { it ?: "" }
            val english = entry.definitions.joinToString("\n") + "\n(fuente: ${entry.source})"
            // Si el diccionario trajo pocos ejemplos, se completan con oraciones reales de Tatoeba.
            val examples = entry.example?.split("\n")?.filter { it.isNotBlank() }.orEmpty().toMutableList()
            if (examples.size < 3 && clean.length <= 40) {
                for (extra in fromTatoeba(clean)) {
                    if (examples.size >= 4) break
                    if (examples.none { it.equals(extra, ignoreCase = true) }) examples += extra
                }
            }
            return Defined(english, spanish, examples.joinToString("\n").ifEmpty { null })
        }

        // 2) Frase larga: definimos sus palabras clave una por una.
        if (!clean.contains(' ')) return null
        val english = mutableListOf<String>()
        val spanish = mutableListOf<String>()
        for (word in keyWords(clean)) {
            val entry = lookupEntry(word, deep = false) ?: continue
            english += "• $word " + entry.definitions.first()
            Translator.toSpanish(word)?.let { spanish += "• $word: $it" }
            delay(200)
        }
        if (english.isEmpty()) return null
        return Defined(
            english.joinToString("\n"),
            spanish.takeIf { it.isNotEmpty() }?.joinToString("\n"),
            null
        )
    }
}

data class SaveResult(val added: Boolean, val id: Long)

/** Lógica compartida por la app, la barra de notificaciones y el menú de seleccionar texto. */
object WordRepo {

    suspend fun save(
        context: Context,
        text: String,
        manhwa: String?,
        chapter: String?,
        note: String?,
        image: android.graphics.Bitmap? = null
    ): SaveResult {
        val dao = AppDatabase.get(context).words()
        val clean = text.trim()
        if (clean.isEmpty()) return SaveResult(false, -1)

        val existing = dao.findByText(clean)
        if (existing != null) {
            // Si la tenías sin imagen y ahora llega una captura, se aprovecha.
            if (image != null && existing.image == null) WordImages.saveBitmap(context, image, "panel")?.let { WordImages.attach(context, existing.id, it) }
            return SaveResult(false, existing.id)
        }

        val id = dao.insert(
            Word(
                text = clean,
                manhwaTitle = manhwa?.trim()?.takeIf { it.isNotEmpty() },
                chapter = chapter?.trim()?.takeIf { it.isNotEmpty() },
                note = note?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
        if (image != null) WordImages.saveBitmap(context, image, "panel")?.let { WordImages.attach(context, id, it) }
        lookup(context, id)
        return SaveResult(true, id)
    }

    /** Busca traducción, definiciones y ejemplo. Devuelve true si consiguió la traducción. */
    suspend fun lookup(context: Context, id: Long): Boolean {
        val dao = AppDatabase.get(context).words()
        val word = dao.findById(id) ?: return false
        val clean = word.text.trim()

        val translation = Translator.toSpanish(clean)
        val defined = Dictionary.define(clean)
        val freq = Dictionary.frequency(clean)

        // Se vuelve a leer por si la palabra cambió mientras esperábamos la red.
        val fresh = dao.findById(id) ?: return false
        dao.update(
            fresh.copy(
                translation = translation ?: fresh.translation,
                definition = defined?.english ?: fresh.definition,
                definitionEs = defined?.spanish ?: fresh.definitionEs,
                example = defined?.example ?: fresh.example,
                freq = freq ?: fresh.freq,
                lookupDone = translation != null || fresh.lookupDone
            )
        )
        // Imagen automática (solo si la activaste, solo palabras sueltas y solo si no tiene ya una).
        if (Prefs.autoImage(context) && fresh.image == null && ImageRules.eligibleForAuto(clean)) {
            WordImages.search(clean)?.firstOrNull()?.let { c ->
                WordImages.saveFromUrl(context, c.thumbUrl, "auto")?.let { WordImages.attach(context, id, it) }
            }
        }
        return translation != null
    }

    /** Mide la utilidad de palabras y frases guardadas antes de esta versión o sin internet. */
    suspend fun fillFrequencies(context: Context) {
        val dao = AppDatabase.get(context).words()
        for (w in dao.needFreq()) {
            val f = Dictionary.frequency(w.text) ?: continue
            val fresh = dao.findById(w.id) ?: continue
            dao.update(fresh.copy(freq = f))
            delay(250)
        }
    }
}
