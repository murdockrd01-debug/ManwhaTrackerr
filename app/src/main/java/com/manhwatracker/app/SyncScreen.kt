package com.manhwatracker.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

private fun formatTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(millis))

/**
 * Sincronización: la app guarda sola una copia de tus datos.
 * Solo hace falta elegir las carpetas una vez.
 */
@Composable
fun SyncScreen(vm: MainViewModel) {
    val info by vm.sync.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current

    // Por si se cambió algo mientras la pantalla estaba cerrada (por ejemplo, una copia hecha al salir de la app).
    LaunchedEffect(Unit) { vm.refreshSync() }

    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.setBackupFolder(uri)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ---------------- Sincronizar mis dispositivos
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sincronizar mis dispositivos", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Para tener lo mismo en tu celular y tu tablet: en cada dispositivo elige LA MISMA carpeta de tu nube " +
                        "(Google Drive, Dropbox, OneDrive…; la app de esa nube debe estar instalada) y activa esto. " +
                        "Cada dispositivo guarda su archivo y mezcla los de los otros al abrir y al salir de la app. " +
                        "Se unen biblioteca, capítulos (gana el más avanzado), palabras y estadísticas. " +
                        "Lo que borres en un dispositivo también se borra en los otros (salvo lo que hayas vuelto a editar allá). " +
                        "Antes de borrar algo que viene de otro dispositivo, la app guarda una copia y puedes recuperarlo con el botón de abajo.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (info.backupFolder == null) {
                    Text("Primero elige la carpeta (abajo, en Copia automática).", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { backupPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) { Text("Elegir carpeta de la nube") }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Sincronizar con mis otros dispositivos", Modifier.weight(1f))
                        androidx.compose.material3.Switch(checked = info.syncEnabled, onCheckedChange = { vm.setSyncEnabled(it) })
                    }
                    if (info.syncEnabled) {
                        Text(
                            if (info.syncLastAt > 0) "Última sincronización: ${formatTime(info.syncLastAt)} · otros dispositivos en la carpeta: ${info.syncOthers}"
                            else "Todavía no se sincronizó.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        info.syncError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                        Button(onClick = { vm.syncNow() }, modifier = Modifier.fillMaxWidth()) { Text("Sincronizar ahora") }
                    }
                    Text("Identificador de este dispositivo: ${info.deviceId}", style = MaterialTheme.typography.bodySmall)
                    if (com.manhwatracker.app.data.SyncSafety.latest(ctx) != null) {
                        androidx.compose.material3.OutlinedButton(onClick = { vm.undoSyncDeletes() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Recuperar lo que borró la sincronización")
                        }
                    }
                }
            }
        }

        // ---------------- Sincronizar por wifi
        LanSyncCard()

        // ---------------- Copia propia
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Copia automática de mis datos", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Guarda una copia de tus manhwas, palabras, notas y estadísticas en la carpeta que elijas. " +
                        "Se hace sola cada vez que sales de la app (con un minuto de margen), " +
                        "se guarda un archivo por día y se conservan los 7 más recientes. Elige una carpeta que sincronice Google Drive para tenerla también en la nube.",
                    style = MaterialTheme.typography.bodySmall
                )

                val folder = info.backupFolder
                if (folder == null) {
                    Text("Todavía no elegiste carpeta.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { backupPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Elegir carpeta para mis copias")
                    }
                } else {
                    Text("Carpeta: $folder", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (info.backupLastName != null)
                            "Última copia: ${info.backupLastName} (${formatTime(info.backupLastAt)})"
                        else
                            "Todavía no se hizo ninguna copia.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    info.backupError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = { vm.backupNow() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Hacer una copia ahora")
                    }
                    OutlinedButton(onClick = { backupPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Cambiar carpeta")
                    }
                    TextButton(onClick = { vm.clearBackupFolder() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Dejar de hacer copias automáticas")
                    }
                }
                Text(
                    "Para recuperar una copia: menú ⋮ → Restaurar mi copia y elige el archivo .json.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // ---------------- AniList
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val ani = vm.aniState.collectAsState().value
                var user by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.manhwatracker.app.data.Prefs.anilistUser(ctx) ?: "") }
                var auto by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.manhwatracker.app.data.Prefs.anilistAuto(ctx)) }
                var addNew by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.manhwatracker.app.data.Prefs.anilistAddNew(ctx)) }
                var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

                Text("Progreso en tiempo real con AniList", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tu app lectora (Mihon, Tachiyomi…) puede subir tu progreso a AniList cada vez que terminas un capítulo. " +
                        "Esta app lo lee al abrirla o al volver a ella, y así tus capítulos se actualizan sin copias.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "1. En tu app lectora: Ajustes › Seguimiento › AniList, e inicia sesión.\n" +
                        "2. En cada manhwa de esa app, toca el ícono de seguimiento y vincúlalo con AniList.\n" +
                        "3. Escribe aquí tu usuario de AniList (tu lista debe ser pública).",
                    style = MaterialTheme.typography.bodySmall
                )
                androidx.compose.material3.OutlinedTextField(
                    value = user, onValueChange = { user = it }, singleLine = true,
                    label = { Text("Usuario de AniList") }, modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Actualizar solo al abrir la app", modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(checked = auto, onCheckedChange = {
                        auto = it
                        com.manhwatracker.app.data.Prefs.setAnilistAuto(ctx, it)
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Agregar también los que no tengo", modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(checked = addNew, onCheckedChange = {
                        addNew = it
                        com.manhwatracker.app.data.Prefs.setAnilistAddNew(ctx, it)
                    })
                }
                Text(
                    if (ani.lastAt > 0) "Última vez: " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(ani.lastAt))
                    else "Todavía no se ha actualizado.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !ani.syncing && user.isNotBlank(), onClick = {
                        com.manhwatracker.app.data.Prefs.setAnilistUser(ctx, user.trim().removePrefix("@"))
                        vm.syncAniList(manual = true)
                    }) { Text(if (ani.syncing) "Actualizando…" else "Actualizar ahora") }
                    androidx.compose.material3.OutlinedButton(enabled = !busy && user.isNotBlank(), onClick = {
                        busy = true
                        vm.importAniList(user) { busy = false }
                    }) { Text(if (busy) "Importando…" else "Importar toda mi lista") }
                }
                Text(
                    "Nunca baja tu capítulo ni cambia tu nota. Si usas MyAnimeList, AniList puede importar tu lista desde su web.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
