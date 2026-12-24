package com.manhwatracker.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.manhwatracker.app.data.ChapterPick
import com.manhwatracker.app.data.LibraryAdd
import com.manhwatracker.app.data.Status
import com.manhwatracker.app.data.ReaderProgress
import com.manhwatracker.app.ext.ExtensionHost
import com.manhwatracker.app.ext.OfflineDownloads
import com.manhwatracker.app.ext.UpdateChecker
import com.manhwatracker.app.ext.UpdateWorker
import com.manhwatracker.app.ext.OfflineStore
import com.manhwatracker.app.ext.OnlineStore
import com.manhwatracker.app.data.OfflinePlan
import kotlinx.coroutines.CancellationException
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

// ---------------- Inicio: fuentes instaladas ----------------

internal class Row2(val pkg: String, val result: ExtensionHost.Result)

@Composable
internal fun HomeScreen(onSearch: (String) -> Unit, onExit: () -> Unit, onOpen: (Source, String) -> Unit, onOpenSaved: (Source, String, SManga) -> Unit, onOpenNew: (Source, String, SManga, String, Double) -> Unit, continueTitle: String?, onContinue: () -> Unit) {
    val ctx = LocalContext.current
    var rows by remember { mutableStateOf<List<Row2>?>(null) }
    var reload by remember { mutableStateOf(0) }
    var trusting by remember { mutableStateOf<ExtensionHost.Result.NeedsTrust?>(null) }
    LaunchedEffect(reload) {
        rows = null
        rows = withContext(Dispatchers.IO) {
            ExtensionHost.installedExtensions(ctx).map { Row2(it.packageName, ExtensionHost.load(ctx, it.packageName)) }
        }
    }
    val homeScope = rememberCoroutineScope()
    val dlVersion = OfflineDownloads.version
    var saved by remember { mutableStateOf<List<OfflineStore.Entry>>(emptyList()) }
    var confirmDelete by remember { mutableStateOf<OfflineStore.Entry?>(null) }
    var newVersion by remember { mutableStateOf(0) }
    var freshList by remember { mutableStateOf<List<Pair<String, Double>>>(emptyList()) }
    var showSettings by remember { mutableStateOf(false) }
    var dlOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val askN = rememberNotifAsk()
    LaunchedEffect(newVersion) { freshList = withContext(Dispatchers.IO) { UpdateChecker.fresh(ctx) } }
    LaunchedEffect(dlVersion) { saved = withContext(Dispatchers.IO) { OfflineStore.downloadedManga(ctx) } }
    LaunchedEffect(Unit) {
        // Primera vez: pide el permiso de notificaciones para poder avisarte.
        if (com.manhwatracker.app.data.Prefs.updatesEnabled(ctx) && !com.manhwatracker.app.data.Prefs.askedNotifications(ctx)) {
            com.manhwatracker.app.data.Prefs.setAskedNotifications(ctx); askN()
        }
    }

    // Todas las fuentes de las extensiones que cargaron bien, en una sola lista ordenada por nombre.
    val flat = remember(rows) {
        rows.orEmpty().flatMap { row ->
            (row.result as? ExtensionHost.Result.Ok)?.let { ok -> ok.ext.sources.map { Triple(it, row.pkg, ok.ext.versionName) } } ?: emptyList()
        }.sortedBy { it.first.name.lowercase() }
    }
    var favs by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.favSources(ctx)) }
    var hidden by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.hiddenSources(ctx)) }
    var showHidden by remember { mutableStateOf(false) }
    var sourceMenu by remember { mutableStateOf<String?>(null) }
    val shown = remember(flat, favs, hidden, showHidden) {
        com.manhwatracker.app.data.SourceOrder.arrange(
            flat, { com.manhwatracker.app.data.SourceOrder.key(it.second, it.first.id) }, { it.first.name }, favs, hidden, showHidden
        )
    }
    val hiddenCount = remember(flat, hidden) { flat.count { com.manhwatracker.app.data.SourceOrder.key(it.second, it.first.id) in hidden } }
    val problems = rows.orEmpty().filter { it.result !is ExtensionHost.Result.Ok }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onExit) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Volver")) }
                Text("Leer", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { showSettings = true }) { Text("⚙", fontSize = 22.sp) }
                TextButton(onClick = { SourcesActivity.open(ctx) }) { Text("Fuentes") }
            }
        }
        if (flat.isNotEmpty()) item(key = "gsearch") {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar en todas tus fuentes") }, shape = RoundedCornerShape(14.dp),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { if (query.isNotBlank()) onSearch(query.trim()) }),
                trailingIcon = { TextButton(enabled = query.isNotBlank(), onClick = { onSearch(query.trim()) }) { Text("Buscar") } }
            )
        }
        if (!continueTitle.isNullOrBlank()) item {
            Card(
                Modifier.fillMaxWidth().clickable(onClick = onContinue),
                shape = RoundedCornerShape(16.dp),
                colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Continuar donde te quedaste", style = MaterialTheme.typography.labelSmall)
                        Text(continueTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("▶", fontSize = 20.sp)
                }
            }
        }
        if (freshList.isNotEmpty()) {
            item(key = "freshh") { Text("Capítulos nuevos (${freshList.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp)) }
            items(freshList.size, key = { "fresh" + freshList[it].first }) { i ->
                val (title, latest) = freshList[i]
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.secondaryContainer).clickable {
                        homeScope.launch {
                            val link = ExploreMemory.forTitle(ctx, title)
                            val r = link?.let { withContext(Dispatchers.IO) { ExtensionHost.load(ctx, it.pkg) } }
                            val src = (r as? ExtensionHost.Result.Ok)?.ext?.sources?.firstOrNull { it.id == link?.srcId }
                            val after = LibraryAdd.lastChapter(ctx, title)
                            if (link?.manga != null && src != null && after != null) onOpenNew(src, link.pkg, link.manga, title, after)
                            else Toast.makeText(ctx, "No se pudo abrir la fuente de este manhwa", Toast.LENGTH_LONG).show()
                        }
                    }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Ya salió el cap. ${ReaderProgress.fmt(latest)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("›", fontSize = 20.sp)
                }
            }
        }
        if (saved.isNotEmpty()) {
            item(key = "dlh") {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)).clickable { dlOpen = !dlOpen }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Descargados", fontWeight = FontWeight.SemiBold)
                        Text("${saved.size} " + (if (saved.size == 1) "manhwa" else "manhwas") + " · " + com.manhwatracker.app.data.OfflinePlan.size(saved.sumOf { it.bytes }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(if (dlOpen) "▲" else "▼", color = MaterialTheme.colorScheme.outline)
                }
            }
            if (dlOpen) items(saved.size, key = { "dl" + saved[it].saved.srcId + saved[it].saved.manga.url }) { i ->
                val ent = saved[i]
                val sv = ent.saved
                Row(
                    Modifier.fillMaxWidth().clickable {
                        homeScope.launch {
                            val r = withContext(Dispatchers.IO) { ExtensionHost.load(ctx, sv.pkg) }
                            val src = (r as? ExtensionHost.Result.Ok)?.ext?.sources?.firstOrNull { it.id == sv.srcId }
                            if (src != null) onOpenSaved(src, sv.pkg, sv.manga)
                            else Toast.makeText(ctx, "La extensión de este manhwa no está disponible", Toast.LENGTH_LONG).show()
                        }
                    }.padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cf = OfflineStore.coverFile(ctx, sv.srcId, sv.manga.url)
                    if (cf.exists()) {
                        AsyncImage(model = cf, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.width(36.dp).height(50.dp).clip(RoundedCornerShape(6.dp)))
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(sv.manga.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${ent.chapters} capítulos · " + com.manhwatracker.app.data.OfflinePlan.size(ent.bytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (ent.numbers.isNotEmpty()) Text("Caps. " + com.manhwatracker.app.data.ChapterRanges.label(ent.numbers), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = { confirmDelete = ent }) { Text("🗑") }
                }
            }
        }

        // ---- Fuentes: una lista corta y buscable
        item(key = "srch") {
            Text("Fuentes" + if (flat.isNotEmpty()) " (${flat.size - if (showHidden) 0 else hiddenCount})" else "", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
        if (rows == null) item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        else if (rows!!.isEmpty()) item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No hay extensiones instaladas", fontWeight = FontWeight.SemiBold)
                    Text("1. Toca Ir a Fuentes e instala una extensión (te sugerimos una al principio de la lista).", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("2. Vuelve aquí y busca un título.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("3. Toca un capítulo para leer.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { SourcesActivity.open(ctx) }, modifier = Modifier.fillMaxWidth()) { Text("Ir a Fuentes") }
                }
            }
        }
        problems.forEach { row ->
            when (val r = row.result) {
                is ExtensionHost.Result.NeedsTrust -> item(key = row.pkg) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, fontWeight = FontWeight.SemiBold)
                            Text("Necesita tu permiso para usarse", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { trusting = r }) { Text("Confiar") }
                    }
                }
                is ExtensionHost.Result.Fail -> item(key = row.pkg) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(row.pkg.substringAfterLast('.'), fontWeight = FontWeight.SemiBold)
                        Text(tr(com.manhwatracker.app.data.FriendlyError.extension(r.message)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, maxLines = 2)
                        TextButton(onClick = { copyText(ctx, r.message + "\n" + r.detail.take(3000)) }) { Text("Copiar diagnóstico") }
                    }
                }
                else -> {}
            }
        }
        items(shown.size, key = { shown[it].second + shown[it].first.id }) { i ->
            val (src, pkg, ver) = shown[i]
            val sk = com.manhwatracker.app.data.SourceOrder.key(pkg, src.id)
            val isHidden = sk in hidden
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isHidden) 0.25f else 0.5f)).clickable { onOpen(src, pkg) }.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) { Text(src.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(src.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(com.manhwatracker.app.data.Sources.langLabel(src.lang.ifBlank { "all" }) + " · v" + ver, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!isHidden) IconButton(onClick = {
                    favs = com.manhwatracker.app.data.SourceOrder.toggled(favs, sk); com.manhwatracker.app.data.Prefs.setFavSources(ctx, favs)
                }) { Text(if (sk in favs) "★" else "☆", fontSize = 20.sp, color = if (sk in favs) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline) }
                Box {
                    IconButton(onClick = { sourceMenu = sk }) { Text("⋮", fontSize = 20.sp, color = MaterialTheme.colorScheme.outline) }
                    DropdownMenu(expanded = sourceMenu == sk, onDismissRequest = { sourceMenu = null }) {
                        DropdownMenuItem(
                            text = { Text(if (isHidden) "Mostrar esta fuente" else "Ocultar esta fuente") },
                            onClick = {
                                sourceMenu = null
                                hidden = com.manhwatracker.app.data.SourceOrder.toggled(hidden, sk); com.manhwatracker.app.data.Prefs.setHiddenSources(ctx, hidden)
                            }
                        )
                    }
                }
            }
        }
        if (hiddenCount > 0) item(key = "hiddenToggle") {
            TextButton(onClick = { showHidden = !showHidden }) { Text(if (showHidden) "Esconder las ocultas" else "Mostrar ocultas ($hiddenCount)") }
        }
    }

    if (showSettings) {
        var updatesOn by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.updatesEnabled(ctx)) }
        var wifiOnly by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.wifiOnly(ctx)) }
        var autoNext by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.autoNext(ctx)) }
        var checking by remember { mutableStateOf(false) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Ajustes de lectura") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Avisarme de capítulos nuevos", fontWeight = FontWeight.Medium)
                            Text("Revisa cada pocas horas lo que lees.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        androidx.compose.material3.Switch(checked = updatesOn, onCheckedChange = {
                            updatesOn = it
                            com.manhwatracker.app.data.Prefs.setUpdatesEnabled(ctx, it)
                            if (it) { askN(); UpdateWorker.schedule(ctx) } else UpdateWorker.cancel(ctx)
                        })
                    }
                    TextButton(enabled = !checking, onClick = {
                        checking = true
                        homeScope.launch {
                            val n = try { withContext(Dispatchers.IO) { UpdateChecker.run(ctx, notify = false) } } catch (e: CancellationException) { throw e } catch (e: Throwable) { -1 }
                            checking = false
                            newVersion++
                            Toast.makeText(ctx, if (n < 0) "No se pudo revisar" else if (n == 0) "Sin capítulos nuevos por ahora" else "$n manhwas con capítulos nuevos", Toast.LENGTH_LONG).show()
                        }
                    }) { Text(if (checking) "Revisando…" else "Revisar ahora") }
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Bajar solo con Wi-Fi", fontWeight = FontWeight.Medium)
                            Text("Las descargas esperan si usas datos móviles.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        androidx.compose.material3.Switch(checked = wifiOnly, onCheckedChange = { wifiOnly = it; com.manhwatracker.app.data.Prefs.setWifiOnly(ctx, it) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Bajar solos los siguientes", fontWeight = FontWeight.Medium)
                            Text("Al leer un capítulo se bajan los próximos 3 para leerlos sin internet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        androidx.compose.material3.Switch(checked = autoNext, onCheckedChange = { autoNext = it; com.manhwatracker.app.data.Prefs.setAutoNext(ctx, it) })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Listo") } }
        )
    }
    confirmDelete?.let { ent ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("¿Borrar descargas?") },
            text = { Text("Se borran los ${ent.chapters} capítulos bajados de ${ent.saved.manga.title} (${com.manhwatracker.app.data.OfflinePlan.size(ent.bytes)}). Tu progreso no cambia y podrás volver a bajarlos.") },
            confirmButton = { Button(onClick = { OfflineStore.deleteManga(ctx, ent.saved); OfflineDownloads.refresh(); confirmDelete = null }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancelar") } }
        )
    }
    trusting?.let { t ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { trusting = null },
            title = { Text("¿Confiar en esta extensión?") },
            text = { Text("${t.name} es código de terceros que se ejecutaría dentro de esta app, con acceso a internet. Confía solo si el repositorio del que la instalaste es de confianza.") },
            confirmButton = { Button(onClick = { ExtensionHost.trust(ctx, t.signatures); trusting = null; reload++ }) { Text("Confiar") } },
            dismissButton = { TextButton(onClick = { trusting = null }) { Text("Cancelar") } }
        )
    }
}
