package com.manhwatracker.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** El archivo no es una copia válida de esta app. El mensaje se le muestra tal cual al usuario. */
class BackupFormatException(message: String) : Exception(message)

class ExportResult(val manhwas: Int, val words: Int)

class RestoreResult(
    val manhwasAdded: Int,
    val manhwasUpdated: Int,
    val wordsAdded: Int,
    val wordsUpdated: Int,
    /** Borrados que llegaron de otro dispositivo y se aplicaron aquí (solo al sincronizar). */
    val manhwasDeleted: Int = 0,
    val wordsDeleted: Int = 0
)

/**
 * Copia de seguridad propia en JSON (manhwas + vocabulario).
 * Es independiente del backup de Komikku: sirve para cambiar de teléfono sin perder nada.
 *
 * Al restaurar a mano se MEZCLA con lo que ya hay: nunca se borra nada.
 * Solo al sincronizar entre dispositivos se aplican los borrados hechos en el otro (ver Tombstones), y siempre tras guardar una copia.
 */
object OwnBackup {

    private const val APP = "ManhwaTracker"
    // Versión 2: agrega notas de manhwas, fecha de aprendida y actividad (estadísticas). Las copias de la versión 1 se leen igual.
    private const val VERSION = 3

    // ---------------------------------------------------------------- Exportar

    private suspend fun build(context: Context): JSONObject {
        val db = AppDatabase.get(context)
        val manhwas = db.dao().all()
        val words = db.words().all()
        val activity = db.activity().all()
        val lists = db.lists().allLists()
        val entries = db.lists().allEntries()

        val root = JSONObject()
            .put("app", APP)
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("manhwas", JSONArray().also { arr -> manhwas.forEach { arr.put(manhwaToJson(it)) } })
            .put("words", JSONArray().also { arr -> words.forEach { arr.put(wordToJson(it)) } })
            .put("activity", JSONArray().also { arr -> activity.forEach { arr.put(activityToJson(it)) } })
            .also { r ->
                val (dm, dw) = Tombstones.toJson(Tombstones.load(context))
                r.put("deletedManhwas", dm).put("deletedWords", dw)
            }
            .put("lists", JSONArray().also { arr ->
                lists.forEach { l ->
                    arr.put(
                        JSONObject().put("name", l.name).put(
                            "items",
                            JSONArray().also { items -> entries.filter { it.listId == l.id }.forEach { items.put(it.titleKey) } }
                        )
                    )
                }
            })

        return root
    }

    /** Huella del contenido (sin la hora), para saber si algo cambió desde la última copia. */
    suspend fun fingerprint(context: Context): String {
        val root = build(context)
        root.remove("exportedAt")
        val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(root.toString().toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun write(context: Context, uri: Uri): ExportResult {
        val root = build(context)
        val out = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw BackupFormatException("No se pudo abrir el archivo para guardar")
        out.use { it.write(root.toString(2).toByteArray(Charsets.UTF_8)) }
        return ExportResult(root.getJSONArray("manhwas").length(), root.getJSONArray("words").length())
    }

    private fun manhwaToJson(m: Manhwa) = JSONObject()
        .put("title", m.title)
        .put("coverUrl", m.coverUrl)
        .put("lastChapter", m.lastChapter)
        .put("totalChapters", m.totalChapters)
        .put("status", m.status)
        .put("updatedAt", m.updatedAt)
        .put("rating", m.rating)
        .put("review", m.review)
        .put("genres", m.genres)
        .put("anilistId", m.anilistId)
        .put("type", m.type)

    private fun activityToJson(a: Activity) = JSONObject()
        .put("day", a.day)
        .put("kind", a.kind)
        .put("amount", a.amount)

    private fun wordToJson(w: Word) = JSONObject()
        .put("text", w.text)
        .put("translation", w.translation)
        .put("definition", w.definition)
        .put("definitionEs", w.definitionEs)
        .put("example", w.example)
        .put("manhwaTitle", w.manhwaTitle)
        .put("chapter", w.chapter)
        .put("note", w.note)
        .put("learned", w.learned)
        .put("lookupDone", w.lookupDone)
        .put("createdAt", w.createdAt)
        .put("box", w.box)
        .put("dueAt", w.dueAt)
        .put("learnedAt", w.learnedAt)

    // ---------------------------------------------------------------- Restaurar

    /**
     * Capítulo que queda al mezclar. En una copia restaurada a mano gana la copia más reciente;
     * al sincronizar entre dispositivos nunca se retrocede (gana el capítulo más alto).
     */
    internal fun mergedChapter(existing: Double, incoming: Double, incomingNewer: Boolean, sync: Boolean): Double = when {
        sync -> maxOf(existing, incoming)
        incomingNewer -> incoming
        else -> existing
    }

    suspend fun restore(context: Context, uri: Uri, sync: Boolean = false): RestoreResult {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw BackupFormatException("No se pudo abrir el archivo")
        return restoreBytes(context, bytes, sync)
    }

    /** Los datos de esta app como bytes (para mandarlos a otro dispositivo). */
    suspend fun toBytes(context: Context): ByteArray = build(context).toString().toByteArray(Charsets.UTF_8)

    /**
     * Recupera lo que la sincronización borró aquí: vuelve a poner lo que estaba en la copia y falta, y lo marca como
     * tocado AHORA para que el borrado que viene del otro dispositivo ya no lo vuelva a quitar.
     */
    suspend fun recover(context: Context, bytes: ByteArray): RestoreResult {
        val db = AppDatabase.get(context)
        val root = runCatching { JSONObject(bytes.toString(Charsets.UTF_8)) }.getOrNull()
        val missingM = root?.optJSONArray("manhwas").objects().mapNotNull { parseManhwa(it)?.titleKey }
            .filter { db.dao().findByKey(it) == null }
        val missingW = root?.optJSONArray("words").objects().mapNotNull { parseWord(it)?.text }
            .filter { db.words().findByText(it) == null }
        val r = restoreBytes(context, bytes, sync = false)
        val now = System.currentTimeMillis()
        for (k in missingM) db.dao().findByKey(k)?.let { db.dao().update(it.copy(updatedAt = now)) }
        for (t in missingW) db.words().findByText(t)?.let { db.words().update(it.copy(createdAt = now)) }
        return r
    }

    /** Mezcla una copia ya leída en memoria con lo que hay (misma lógica que restaurar un archivo). */
    suspend fun restoreBytes(context: Context, bytes: ByteArray, sync: Boolean = false): RestoreResult {
        val root = try {
            JSONObject(bytes.toString(Charsets.UTF_8))
        } catch (e: JSONException) {
            throw BackupFormatException("Ese archivo no es una copia de Lectoon")
        }
        if (root.optString("app") != APP) {
            throw BackupFormatException("Ese archivo no es una copia de Lectoon")
        }
        if (root.optInt("version", 0) !in 1..VERSION) {
            throw BackupFormatException("Esa copia es de una versión más nueva de la app. Actualiza la app e inténtalo otra vez")
        }

        // Primero se lee y valida todo; solo después se toca la base de datos.
        val manhwas = root.optJSONArray("manhwas").objects().mapNotNull { parseManhwa(it) }
        val words = root.optJSONArray("words").objects().mapNotNull { parseWord(it) }
        val activity = root.optJSONArray("activity").objects().mapNotNull { parseActivity(it) }
        val lists = root.optJSONArray("lists").objects()

        val db = AppDatabase.get(context)

        // Borrados hechos en el otro dispositivo: solo se tienen en cuenta al sincronizar.
        val remote = if (sync) Tombstones.fromJson(root.optJSONArray("deletedManhwas"), root.optJSONArray("deletedWords")) else Tombstones.Deleted()
        val local = Tombstones.load(context)
        // Si algo se va a borrar aquí, antes se guarda una copia por si hay que recuperarlo.
        if (!remote.isEmpty()) {
            val willDelete = remote.manhwas.any { (k, at) -> db.dao().findByKey(k)?.let { Tombstones.appliesTo(at, it.updatedAt) } == true } ||
                remote.words.any { (k, at) -> db.words().findByText(k)?.let { Tombstones.appliesTo(at, maxOf(it.createdAt, it.learnedAt)) } == true }
            if (willDelete) SyncSafety.save(context, toBytes(context))
        }
        var localManhwas = local.manhwas
        var localWords = local.words
        val result = db.withTransaction {
            var mAdded = 0
            var mUpdated = 0
            var wAdded = 0
            var wUpdated = 0
            var mDeleted = 0
            var wDeleted = 0

            for (b in manhwas) {
                val existing = db.dao().findByKey(b.titleKey)
                if (existing == null) {
                    // Si aquí se borró después de la última vez que se tocó, al sincronizar se queda borrado.
                    if (sync && Tombstones.blocksIncoming(localManhwas[b.titleKey], b.updatedAt)) continue
                    db.dao().insert(b)
                    localManhwas = localManhwas - b.titleKey
                    mAdded++
                } else if (b.updatedAt > existing.updatedAt) {
                    // Gana la copia más reciente de cada manhwa.
                    db.dao().update(
                        existing.copy(
                            lastChapter = mergedChapter(existing.lastChapter, b.lastChapter, true, sync),
                            totalChapters = maxOf(existing.totalChapters, b.totalChapters),
                            status = b.status,
                            coverUrl = b.coverUrl ?: existing.coverUrl,
                            updatedAt = b.updatedAt,
                            rating = if (b.rating > 0) b.rating else existing.rating,
                            review = b.review ?: existing.review,
                            genres = existing.genres ?: b.genres,
                            anilistId = if (existing.anilistId > 0) existing.anilistId else b.anilistId,
                            type = if (existing.type == Types.MANHWA) b.type else existing.type
                        )
                    )
                    mUpdated++
                } else if ((existing.rating == 0 && b.rating > 0) || (existing.review == null && b.review != null) ||
                    (sync && b.lastChapter > existing.lastChapter)
                ) {
                    // La copia es más vieja, pero trae una nota o comentario que aquí faltaba
                    // (o, al sincronizar, un capítulo más avanzado).
                    db.dao().update(
                        existing.copy(
                            lastChapter = mergedChapter(existing.lastChapter, b.lastChapter, false, sync),
                            rating = if (existing.rating == 0) b.rating else existing.rating,
                            review = existing.review ?: b.review
                        )
                    )
                    mUpdated++
                }
            }

            for (b in words) {
                val existing = db.words().findByText(b.text)
                if (existing == null) {
                    if (sync && Tombstones.blocksIncoming(localWords[Tombstones.wordKey(b.text)], maxOf(b.createdAt, b.learnedAt))) continue
                    db.words().insert(b)
                    localWords = localWords - Tombstones.wordKey(b.text)
                    wAdded++
                } else {
                    val merged = existing.copy(
                        learned = existing.learned || b.learned,
                        translation = existing.translation ?: b.translation,
                        definition = existing.definition ?: b.definition,
                        definitionEs = existing.definitionEs ?: b.definitionEs,
                        example = existing.example ?: b.example,
                        manhwaTitle = existing.manhwaTitle ?: b.manhwaTitle,
                        chapter = existing.chapter ?: b.chapter,
                        note = existing.note ?: b.note,
                        lookupDone = existing.lookupDone || b.lookupDone,
                        box = maxOf(existing.box, b.box),
                        dueAt = if (b.box > existing.box) b.dueAt else existing.dueAt
                    ).let { m ->
                        // Si queda aprendida, conservamos la fecha más antigua que se conozca.
                        val date = listOf(existing.learnedAt, b.learnedAt).filter { it > 0 }.minOrNull() ?: 0L
                        if (m.learned) m.copy(learnedAt = date) else m
                    }
                    if (merged != existing) {
                        db.words().update(merged)
                        wUpdated++
                    }
                }
            }

            // Borrados del otro dispositivo: solo alcanzan lo que no se tocó después de borrarlo.
            for ((k, at) in remote.manhwas) {
                val m = db.dao().findByKey(k)
                if (m == null) localManhwas = Tombstones.merge(localManhwas, mapOf(k to at))
                else if (Tombstones.appliesTo(at, m.updatedAt)) {
                    db.dao().delete(m); mDeleted++
                    localManhwas = Tombstones.merge(localManhwas, mapOf(k to at))
                }
            }
            for ((k, at) in remote.words) {
                val w = db.words().findByText(k)
                if (w == null) localWords = Tombstones.merge(localWords, mapOf(k to at))
                else if (Tombstones.appliesTo(at, maxOf(w.createdAt, w.learnedAt))) {
                    db.words().delete(w); wDeleted++
                    localWords = Tombstones.merge(localWords, mapOf(k to at))
                }
            }

            // Actividad (rachas y gráficas): por cada día y tipo gana el número más alto, nunca se resta.
            val known = db.activity().all().associateBy { it.day to it.kind }
            for (a in activity) {
                val current = known[a.day to a.kind]
                if (current == null) db.activity().insertIgnore(a)
                else if (a.amount > current.amount) db.activity().setAmount(a.day, a.kind, a.amount)
            }

            // Listas personalizadas: se juntan por nombre y solo se agregan manhwas, nunca se quitan.
            for (l in lists) {
                val name = l.str("name") ?: continue
                val existing = db.lists().allLists().firstOrNull { it.name.equals(name, ignoreCase = true) }
                val listId = existing?.id ?: db.lists().insertList(ManhwaList(name = name))
                val items = l.optJSONArray("items")
                for (i in 0 until (items?.length() ?: 0)) {
                    val key = items?.optString(i)?.takeIf { it.isNotBlank() } ?: continue
                    db.lists().addEntry(ListEntry(listId = listId, titleKey = key))
                }
            }

            RestoreResult(mAdded, mUpdated, wAdded, wUpdated, mDeleted, wDeleted)
        }
        Tombstones.save(context, Tombstones.Deleted(localManhwas, localWords))
        return result
    }

    // ---------------------------------------------------------------- Lectura segura

    private fun JSONArray?.objects(): List<JSONObject> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optJSONObject(it) }
    }

    /** Devuelve el texto o null si falta o es "null". */
    private fun JSONObject.str(key: String): String? =
        if (has(key) && !isNull(key)) getString(key).takeIf { it.isNotBlank() } else null

    private fun parseManhwa(o: JSONObject): Manhwa? {
        val title = o.str("title")?.trim() ?: return null
        val status = o.str("status")?.takeIf { it in Status.all } ?: Status.READING
        return Manhwa(
            title = title,
            titleKey = titleKeyOf(title),
            coverUrl = o.str("coverUrl"),
            lastChapter = o.optDouble("lastChapter", 0.0).takeIf { !it.isNaN() } ?: 0.0,
            totalChapters = o.optInt("totalChapters", 0),
            status = status,
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
            rating = o.optInt("rating", 0).coerceIn(0, 10),
            review = o.str("review"),
            genres = o.str("genres"),
            anilistId = o.optLong("anilistId", 0),
            type = o.str("type")?.takeIf { it in Types.all } ?: Types.MANHWA
        )
    }

    private fun parseActivity(o: JSONObject): Activity? {
        val kind = o.str("kind")?.takeIf { it == ActivityKind.REVIEW || it == ActivityKind.CHAPTER } ?: return null
        if (!o.has("day")) return null
        val amount = o.optInt("amount", 0)
        if (amount <= 0) return null
        return Activity(day = o.optLong("day"), kind = kind, amount = amount)
    }

    private fun parseWord(o: JSONObject): Word? {
        val text = o.str("text")?.trim() ?: return null
        return Word(
            text = text,
            translation = o.str("translation"),
            definition = o.str("definition"),
            definitionEs = o.str("definitionEs"),
            example = o.str("example"),
            manhwaTitle = o.str("manhwaTitle"),
            chapter = o.str("chapter"),
            note = o.str("note"),
            learned = o.optBoolean("learned", false),
            lookupDone = o.optBoolean("lookupDone", false),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            box = o.optInt("box", 0).coerceIn(0, Srs.MAX_BOX),
            dueAt = o.optLong("dueAt", 0L),
            learnedAt = o.optLong("learnedAt", 0L)
        )
    }
}
