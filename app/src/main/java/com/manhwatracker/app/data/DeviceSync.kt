package com.manhwatracker.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Sincroniza esta app con tus otros dispositivos a través de una carpeta compartida (Google Drive, Dropbox, OneDrive…).
 * Cada dispositivo escribe su propio archivo `lectoon-sync-<id>.json` y mezcla los de los demás.
 * Usa la misma carpeta que la copia automática. Los borrados también se sincronizan (ver Tombstones): antes de aplicarlos
 * se guarda una copia (SyncSafety) y lo que se volvió a editar después de borrarlo se conserva.
 */
object DeviceSync {
    class Result(val imported: Int, val wrote: Boolean, val others: Int, val deleted: Int = 0)

    private val mutex = Mutex()

    /** Mínimo entre dos sincronizaciones automáticas (al cambiar rápido de app no se repite). */
    private const val MIN_INTERVAL = 20_000L

    /** Importa lo nuevo de otros dispositivos y publica lo de este. Null si no hay carpeta o se hizo hace muy poco. */
    suspend fun syncNow(context: Context, force: Boolean = false): Result? = mutex.withLock {
        withContext(Dispatchers.IO) {
            val tree = Prefs.backupFolder(context)?.let { Uri.parse(it) } ?: return@withContext null
            val now = System.currentTimeMillis()
            if (!force && now - Prefs.syncLastAt(context) < MIN_INTERVAL && Prefs.syncError(context) == null) return@withContext null

            val own = Prefs.deviceId(context)
            val files = AutoSync.list(context, tree)
            val seen = Prefs.syncSeen(context).toMutableSet()
            var imported = 0
            var deleted = 0
            var problem: String? = null

            for (info in SyncLogic.toImport(files.map { it.info }, own, seen)) {
                val entry = files.firstOrNull { it.info == info } ?: continue
                try {
                    val r = OwnBackup.restore(context, entry.uri, sync = true)
                    deleted += r.manhwasDeleted + r.wordsDeleted
                    imported++
                    seen += SyncLogic.fingerprint(info)
                } catch (e: BackupFormatException) {
                    seen += SyncLogic.fingerprint(info)   // archivo que no es una copia válida: no se reintenta
                } catch (e: Exception) {
                    problem = "No pude leer el archivo de otro dispositivo (${info.name}). Se reintenta después."
                }
            }

            var wrote = false
            try {
                val fp = OwnBackup.fingerprint(context)
                val ownFile = files.firstOrNull { it.info.name == SyncLogic.syncName(own) }
                if (force || ownFile == null || fp != Prefs.syncHash(context)) {
                    val target = ownFile?.uri ?: AutoSync.createFile(context, tree, SyncLogic.syncName(own))
                        ?: throw BackupFormatException("No se pudo crear el archivo en esa carpeta")
                    OwnBackup.write(context, target)
                    Prefs.setSyncHash(context, fp)
                    wrote = true
                }
            } catch (e: Exception) {
                problem = "No pude guardar los datos de este dispositivo en la carpeta. Elígela otra vez."
            }

            // Solo se recuerdan las versiones que siguen en la carpeta.
            val present = files.map { SyncLogic.fingerprint(it.info) }.toSet()
            Prefs.setSyncSeen(context, seen.filter { it in present }.toSet())
            val others = SyncLogic.otherDevices(files.map { it.info }, own)
            Prefs.setSyncResult(context, System.currentTimeMillis(), others, problem)
            Result(imported, wrote, others, deleted)
        }
    }

    /** Se llama al abrir y al salir de la app. No molesta si falla. */
    fun inBackground(context: Context) {
        val app = context.applicationContext
        if (!Prefs.syncEnabled(app) || Prefs.backupFolder(app) == null) return
        CoroutineScope(Dispatchers.IO).launch {
            try { syncNow(app) } catch (e: Exception) {
                Prefs.setSyncResult(app, System.currentTimeMillis(), Prefs.syncOthers(app), "La sincronización falló. Revisa la carpeta.")
            }
        }
    }
}
