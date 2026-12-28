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

// ---------------- Fuente: populares / recientes / búsqueda ----------------

@Composable
internal fun cover(src: Source, url: String?): ImageRequest {
    val ctx = LocalContext.current
    return ImageRequest.Builder(ctx).data(url).apply { (src as? HttpSource)?.headers?.let { headers(it) } }.build()
}

@Composable
internal fun BrowseScreen(src: Source, initialQuery: String?, alreadyAutoOpened: Boolean, onAutoOpened: () -> Unit, onBack: () -> Unit, onHome: () -> Unit, onOpen: (SManga) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val items = remember { mutableStateListOf<SManga>() }
    var mode by remember { mutableStateOf(if (initialQuery.isNullOrBlank()) 0 else 2) }   // 0 populares, 1 recientes, 2 búsqueda
    var query by remember { mutableStateOf(initialQuery.orEmpty()) }
    var applied by remember { mutableStateOf(initialQuery.orEmpty()) }
    var page by remember { mutableStateOf(0) }
    var hasNext by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var gen by remember { mutableStateOf(0) }
    var autoDone by remember { mutableStateOf(initialQuery.isNullOrBlank() || alreadyAutoOpened) }
    // Filtros de la fuente (géneros, estado, orden...): una sola lista que se va modificando y se reutiliza en cada página.
    var filters by remember { mutableStateOf<FilterList?>(null) }
    var showFilters by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var ftick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        filters = try { withContext(Dispatchers.IO) { (src as? CatalogueSource)?.getFilterList() } } catch (e: CancellationException) { throw e } catch (e: Throwable) { null }
        // Lo que elegiste la última vez en esta fuente (se ve al abrir "Filtros"; se usa al tocar Aplicar).
        filters?.let { fl -> com.manhwatracker.app.data.FilterState.apply(fl, com.manhwatracker.app.data.Prefs.sourceFilters(ctx, src.id)); ftick++ }
    }

    fun loadMore() {
        if (loading || !hasNext) return
        val my = gen
        scope.launch {
            loading = true; failure = null
            try {
                val next = page + 1
                val res = withContext(Dispatchers.IO) {
                    when (mode) {
                        0 -> src.getPopularManga(next)
                        1 -> src.getLatestUpdates(next)
                        else -> src.getSearchManga(next, applied, filters ?: (src as? CatalogueSource)?.getFilterList() ?: FilterList())
                    }
                }
                if (my == gen) {
                    val have = items.map { it.url }.toSet()
                    items.addAll(res.mangas.filter { it.url !in have })
                    page = next
                    hasNext = res.hasNextPage && res.mangas.isNotEmpty()
                    // Desde "Continuar leyendo": si un resultado se llama igual que tu manhwa, se abre solo.
                    if (!autoDone && mode == 2) {
                        autoDone = true
                        val want = ExploreMemory.norm(initialQuery.orEmpty())
                        val exact = items.filter { ExploreMemory.norm(it.title) == want }
                        if (exact.size == 1 || (exact.isNotEmpty() && items.first() === exact.first())) { onAutoOpened(); onOpen(exact.first()) }
                    }
                }
            } catch (e: CancellationException) { loading = false; throw e
            } catch (e: Throwable) {
                if (my == gen) { failure = e.report(); hasNext = false }
            }
            loading = false
        }
    }
    fun restart() { gen++; items.clear(); page = 0; hasNext = true; loading = false; failure = null; loadMore() }
    LaunchedEffect(Unit) { loadMore() }

    if (showFilters) filters?.let { fl ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showFilters = false },
            title = { Text("Filtros") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { FilterEditor(fl, ftick) { ftick++ } } },
            confirmButton = { Button(onClick = {
                showFilters = false; applied = query.trim(); mode = 2
                com.manhwatracker.app.data.Prefs.setSourceFilters(ctx, src.id, com.manhwatracker.app.data.FilterState.encode(fl))
                restart()
            }) { Text("Aplicar") } },
            dismissButton = {
                TextButton(onClick = {
                    scope.launch {
                        filters = try { withContext(Dispatchers.IO) { (src as? CatalogueSource)?.getFilterList() } } catch (e: CancellationException) { throw e } catch (e: Throwable) { fl }
                        com.manhwatracker.app.data.Prefs.setSourceFilters(ctx, src.id, null)
                        ftick++
                    }
                }) { Text("Restablecer") }
            }
        )
    }
    if (showSettings) (src as? eu.kanade.tachiyomi.source.ConfigurableSource)?.let { cs ->
        SourceSettingsDialog(cs) { showSettings = false; restart() }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Volver")) }
            Column(Modifier.weight(1f)) {
                Text(src.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(com.manhwatracker.app.data.Sources.langLabel(src.lang.ifBlank { "all" }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (filters?.isNotEmpty() == true) TextButton(onClick = { showFilters = true }) { Text("Filtros") }
            IconButton(onClick = onHome) { Text("⌂", fontSize = 24.sp, color = MaterialTheme.colorScheme.primary) }
            if (src is eu.kanade.tachiyomi.source.online.HttpSource) TextButton(onClick = { SiteActivity.open(ctx, src.getHomeUrl(), src.name) }) { Text("Sitio") }
            if (src is eu.kanade.tachiyomi.source.ConfigurableSource) TextButton(onClick = { showSettings = true }) { Text("Ajustes") }
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0; restart() }, label = { Text("Populares") })
            if (src.supportsLatest) FilterChip(selected = mode == 1, onClick = { mode = 1; restart() }, label = { Text("Recientes") })
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.weight(1f),
                label = { Text("Buscar en ${src.name}") }
            )
            Spacer(Modifier.width(8.dp))
            Button(enabled = query.isNotBlank(), onClick = { applied = query.trim(); mode = 2; restart() }) { Text("Buscar") }
        }
        failure?.let { f ->
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("La fuente dio un error", fontWeight = FontWeight.SemiBold)
                val tech = f.lines().first()
                val nice = com.manhwatracker.app.data.FriendlyError.network(tech)
                Text(tr(nice), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                Text(tech, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { copyText(ctx, f) }) { Text("Copiar diagnóstico") }
                    OutlinedButton(onClick = { restart() }) { Text("Reintentar") }
                }
                (src as? eu.kanade.tachiyomi.source.online.HttpSource)?.let { h ->
                    OutlinedButton(onClick = { SiteActivity.open(ctx, h.getHomeUrl(), h.name) }) { Text("🌐 Abrir sitio (verificación o inicio de sesión)") }
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(items, key = { _, m -> m.url }) { i, m ->
                if (i >= items.size - 6) LaunchedEffect(items.size) { loadMore() }
                Column(Modifier.clickable { onOpen(m) }) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.7f).clip(RoundedCornerShape(8.dp))) {
                        AsyncImage(model = cover(src, m.thumbnail_url), imageLoader = ExtensionHost.imageLoader(ctx), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    Text(m.title, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            }
            if (loading) item(span = { GridItemSpan(3) }) { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            if (!loading && items.isEmpty() && failure == null) item(span = { GridItemSpan(3) }) { Text("No hay resultados", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
