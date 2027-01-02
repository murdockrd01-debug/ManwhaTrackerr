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

// ---------------- Ficha del manhwa y capítulos ----------------

internal fun statusLabel(s: Int) = when (s) {
    SManga.ONGOING -> "En emisión"; SManga.COMPLETED -> "Completado"; SManga.LICENSED -> "Licenciado"
    SManga.PUBLISHING_FINISHED -> "Publicación terminada"; SManga.CANCELLED -> "Cancelado"; SManga.ON_HIATUS -> "En pausa"; else -> "Estado desconocido"
}

@Composable
internal fun DetailScreen(src: Source, pkg: String, manga: SManga, linkTitle: String?, startAfter: Double?, onAutoJumped: () -> Unit, onBack: () -> Unit, onHome: () -> Unit, onElsewhere: (String) -> Unit, onRead: (List<SChapter>, Int, String?) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf(manga) }
    var chapters by remember { mutableStateOf<List<SChapter>?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var offlineMode by remember { mutableStateOf(false) }
    val startTitle = remember { manga.title }
    val askNotif = rememberNotifAsk()
    val listState = rememberLazyListState()
    // Tu avance en la lista y el capítulo que dejaste a medias, para marcar los leídos.
    var readUp by remember { mutableStateOf<Double?>(null) }
    val inProgress = remember { ExploreMemory.readLast(ctx, linkTitle ?: manga.title)?.takeIf { !it.done }?.url }
    LaunchedEffect(manga.title) { readUp = LibraryAdd.lastChapter(ctx, linkTitle ?: manga.title) }
    LaunchedEffect(reload) {
        failure = null; chapters = null; offlineMode = false
        try {
            val up = withContext(Dispatchers.IO) { src.getMangaUpdate(manga, emptyList(), true, true) }
            detail = up.manga.also { if (it.title.isBlank()) it.title = manga.title }
            chapters = up.chapters
            withContext(Dispatchers.IO) { OfflineStore.saveManga(ctx, pkg, src.id, detail, up.chapters) }
            com.manhwatracker.app.ext.UpdateChecker.recordLatest(ctx, linkTitle ?: manga.title, up.chapters.mapNotNull { ChapterPick.number(it.chapter_number, it.name) }.maxOrNull())
        } catch (e: CancellationException) { throw e
        } catch (e: Throwable) {
            // Sin conexión: si ya la abriste antes, se muestra lo guardado (y lo que bajaste se puede leer).
            val saved = withContext(Dispatchers.IO) { OfflineStore.loadManga(ctx, src.id, manga.url) }
            if (saved != null) { detail = saved.manga; chapters = saved.chapters; offlineMode = true }
            else failure = e.report()
        }
    }
    // Para leer: del más viejo al más nuevo. Las fuentes suelen devolver el más nuevo primero.
    val asc = remember(chapters) {
        chapters?.let { l ->
            val nums = l.map { ChapterPick.number(it.chapter_number, it.name) }
            if (ChapterPick.newestFirst(nums)) l.reversed() else l
        }
    }
    // Cómo se MUESTRA la lista (leer siempre usa el orden del más viejo al más nuevo: `asc`).
    var newestFirst by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.chaptersNewestFirst(ctx)) }
    // Capítulos ya bajados para leer sin conexión (se refresca cuando termina o se borra una descarga).
    val dlVer = OfflineDownloads.version
    var have by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(chapters, dlVer) {
        val l = chapters ?: return@LaunchedEffect
        have = withContext(Dispatchers.IO) { l.filter { OfflineStore.pageCount(ctx, OfflineStore.key(src.id, manga.url, it.url)) > 0 }.map { it.url }.toSet() }
    }
    // Desde "Continuar leyendo": salta al primer capítulo después del último que leíste (una sola vez).
    var auto by remember { mutableStateOf(startAfter) }
    LaunchedEffect(asc) {
        val after = auto ?: return@LaunchedEffect
        val list = asc ?: return@LaunchedEffect
        auto = null
        onAutoJumped()
        val nums = list.map { ChapterPick.number(it.chapter_number, it.name) }
        val last = ExploreMemory.readLast(ctx, linkTitle ?: manga.title)
        val i = ChapterPick.resumeIndex(list.map { it.url }, nums, last?.url, last?.done ?: false, after)
        if (i >= 0) onRead(list, i, detail.genre)
        else if (nums.any { it != null }) Toast.makeText(ctx, "Ya estás al día en esta fuente", Toast.LENGTH_LONG).show()
        else Toast.makeText(ctx, "Esta fuente no numera sus capítulos: elige uno de la lista", Toast.LENGTH_LONG).show()
    }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Volver")) }
                Text(src.name, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                IconButton(onClick = onHome) { Text("⌂", fontSize = 24.sp, color = MaterialTheme.colorScheme.primary) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.width(110.dp).aspectRatio(0.7f).clip(RoundedCornerShape(10.dp))) {
                    AsyncImage(model = if (offlineMode) (OfflineStore.coverFile(ctx, src.id, manga.url).takeIf { it.exists() } ?: cover(src, detail.thumbnail_url)) else cover(src, detail.thumbnail_url), imageLoader = ExtensionHost.imageLoader(ctx), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(detail.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    detail.author?.takeIf { it.isNotBlank() }?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text(statusLabel(detail.status), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    detail.genre?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        item {
            val inLib = remember { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(manga.title) { inLib.value = LibraryAdd.contains(ctx, manga.title) }
            when (inLib.value) {
                true -> Text("✓ Está en tus manhwas", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                false -> Button(
                    onClick = {
                        scope.launch {
                            val nm = chapters?.map { ChapterPick.number(it.chapter_number, it.name) } ?: emptyList()
                            val info = com.manhwatracker.app.data.SourceInfo.info(detail.genre, nm, nm.size)
                            val nameToAdd = detail.title.ifBlank { manga.title }
                            if (LibraryAdd.ensure(ctx, nameToAdd, detail.thumbnail_url ?: manga.thumbnail_url, Status.PLAN, info)) {
                                if (info.adult) ThemeState.setAdultMark(ctx, com.manhwatracker.app.data.titleKeyOf(nameToAdd), true)
                                Toast.makeText(ctx, "Agregado a tus manhwas (Pendiente)", Toast.LENGTH_SHORT).show()
                            }
                            inLib.value = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("➕ Agregar a mis manhwas") }
                null -> {}
            }
        }
        detail.description?.takeIf { it.isNotBlank() }?.let { d -> item { Text(d, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis) } }
        failure?.let { f ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("No se pudieron cargar los datos", fontWeight = FontWeight.SemiBold)
                    val tech = f.lines().first()
                    val nice = com.manhwatracker.app.data.FriendlyError.network(tech)
                    Text(tr(nice), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    Text(tech, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { copyText(ctx, f) }) { Text("Copiar diagnóstico") }
                        OutlinedButton(onClick = { reload++ }) { Text("Reintentar") }
                    }
                    (src as? eu.kanade.tachiyomi.source.online.HttpSource)?.let { h ->
                        OutlinedButton(onClick = { SiteActivity.open(ctx, h.getHomeUrl(), h.name) }, modifier = Modifier.fillMaxWidth()) { Text("🌐 Abrir sitio (verificación o inicio de sesión)") }
                    }
                    Button(onClick = { onElsewhere(linkTitle ?: manga.title) }, modifier = Modifier.fillMaxWidth()) { Text("🔎 Buscar en otras fuentes") }
                }
            }
        }
        if (offlineMode) item {
            Text("Sin conexión: se muestra lo guardado. Puedes leer los capítulos marcados ✓.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { reload++ }) { Text("Reintentar") }
        }
        if (chapters == null && failure == null) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        chapters?.let { list ->
            val shown = (asc ?: list).let { if (newestFirst) it.reversed() else it }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${list.size} capítulos · ${have.size} sin conexión", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        newestFirst = !newestFirst
                        com.manhwatracker.app.data.Prefs.setChaptersNewestFirst(ctx, newestFirst)
                    }) { Text(if (newestFirst) "↕ Del 1 hacia arriba" else "↕ Más nuevo primero") }
                }
            }
            val nextNum = readUp?.let { up -> ChapterPick.nextNumber(list.map { ChapterPick.number(it.chapter_number, it.name) }, up) }
            if (nextNum != null) item {
                OutlinedButton(onClick = {
                    val i = shown.indexOfFirst { ChapterPick.number(it.chapter_number, it.name)?.let { n -> Math.abs(n - nextNum) < 0.0001 } == true }
                    if (i >= 0) scope.launch { listState.animateScrollToItem((listState.layoutInfo.totalItemsCount - shown.size + i).coerceAtLeast(0)) }
                }, modifier = Modifier.fillMaxWidth()) { Text("Ir a mi siguiente capítulo (${ReaderProgress.fmt(nextNum)})") }
            }
            if (!offlineMode) item {
                val a = asc ?: list
                val from = ExploreMemory.lastReadUrl(ctx, startTitle).let { u -> a.indexOfFirst { it.url == u }.let { if (it < 0) 0 else it } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val idx = OfflinePlan.pick(a.map { it.url }, have, from, 5)
                        if (idx.isEmpty()) Toast.makeText(ctx, "Ya tienes esos capítulos", Toast.LENGTH_SHORT).show()
                        else { askNotif(); OfflineDownloads.enqueue(ctx, src, pkg, detail, idx.map { a[it] }); Toast.makeText(ctx, "Bajando ${idx.size} capítulos", Toast.LENGTH_SHORT).show() }
                    }) { Text("⬇ Siguientes 5") }
                    OutlinedButton(onClick = {
                        val idx = OfflinePlan.pick(a.map { it.url }, have, 0, 0)
                        if (idx.isEmpty()) Toast.makeText(ctx, "Ya tienes todos", Toast.LENGTH_SHORT).show()
                        else { askNotif(); OfflineDownloads.enqueue(ctx, src, pkg, detail, idx.map { a[it] }); Toast.makeText(ctx, "Bajando ${idx.size} capítulos", Toast.LENGTH_SHORT).show() }
                    }) { Text("⬇ Todos") }
                }
            }
            item {
                if (OfflineDownloads.active.isNotEmpty()) OutlinedButton(onClick = { OfflineDownloads.cancelAll(ctx) }) {
                    Text("✕ Cancelar descargas (${OfflineDownloads.active.size})")
                }
            }
            items(shown, key = { it.url }) { ch ->
                val ckey = OfflineStore.key(src.id, manga.url, ch.url)
                val chNum = ChapterPick.number(ch.chapter_number, ch.name)
                val isRead = ChapterPick.isRead(chNum, readUp)
                val isNext = nextNum != null && chNum != null && Math.abs(chNum - nextNum) < 0.0001
                val current = ch.url == inProgress
                Card(colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = if (isNext || current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isRead) 0.35f else 1f)
                ), modifier = Modifier.fillMaxWidth().clickable {
                    val a = asc ?: list
                    onRead(a, a.indexOfFirst { it.url == ch.url }.coerceAtLeast(0), detail.genre)
                }) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.padding(12.dp).weight(1f)) {
                        Text(
                            (if (isRead) "✓ " else "") + ch.name + (if (current) "  · en curso" else if (isNext) "  · siguiente" else ""),
                            fontWeight = if (isNext || current) FontWeight.Bold else FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = if (isRead && !current) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                        val sub = listOfNotNull(
                            ch.date_upload.takeIf { it > 0 }?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) },
                            ch.scanlator?.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OfflineDownloads.errors[ckey]?.let { Text("No se pudo bajar: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 2) }
                    }
                    val pr = OfflineDownloads.active[ckey]
                    when {
                        pr != null -> Text(if (pr < 0f) "…" else "${(pr * 100).toInt()}%", modifier = Modifier.padding(end = 14.dp), color = MaterialTheme.colorScheme.primary)
                        ch.url in have -> TextButton(onClick = { OfflineDownloads.delete(ctx, ckey) }) { Text("✓ 🗑") }
                        !offlineMode -> TextButton(onClick = { askNotif(); OfflineDownloads.enqueue(ctx, src, pkg, detail, listOf(ch)) }) { Text("⬇") }
                    }
                  }
                }
            }
        }
    }
}
