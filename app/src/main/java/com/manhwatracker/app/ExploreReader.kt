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
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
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

// ---------------- Lector en línea ----------------

private sealed class PageState {
    object Loading : PageState()
    class Ready(val file: File, val ratio: Float, val crop: com.manhwatracker.app.data.PageCrop.Crop = com.manhwatracker.app.data.PageCrop.NONE) : PageState()
    class Err(val msg: String) : PageState()
}

internal fun Context.findActivity(): android.app.Activity? {
    var c = this
    while (c is android.content.ContextWrapper) { if (c is android.app.Activity) return c; c = c.baseContext }
    return null
}

@Composable
internal fun OnlineReader(src: Source, pkg: String, manga: SManga, chapters: List<SChapter>, startIndex: Int, linkTitle: String?, startPos: Pair<Int, Int>?, genre: String?, onBack: () -> Unit, onHome: () -> Unit, onElsewhere: (String) -> Unit) {
    val ctx = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val scope = rememberCoroutineScope()
    var index by remember { mutableStateOf(startIndex) }
    val chapter = chapters[index]
    var pages by remember(index) { mutableStateOf<List<Page>?>(null) }
    var failure by remember(index) { mutableStateOf<String?>(null) }
    var noInternet by remember(index) { mutableStateOf(false) }
    var attempt by remember(index) { mutableStateOf(0) }
    var haveLabel by remember(index) { mutableStateOf<String?>(null) }
    val states = remember(index) { mutableStateMapOf<Int, PageState>() }
    // Sube al reintentar o al cambiar el recorte, para que las páginas vuelvan a cargarse.
    var reload by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // Una lista nueva por capítulo: si no, el capítulo siguiente heredaba la posición (al final) del anterior.
    val listState = remember(index) { LazyListState() }
    val total = pages?.size ?: 0
    // Modo paginado: una página por pantalla (+1 página final con el botón de siguiente capítulo).
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { if (total > 0) total + 1 else 0 })
    // Zoom con dos dedos del modo por páginas; vuelve al tamaño normal al cambiar de página o de capítulo.
    var pz by remember { mutableStateOf(com.manhwatracker.app.data.PageZoom.T()) }
    // Página sobre la que se mantuvo pulsado (archivo, número) para guardarla o compartirla.
    var pageMenu by remember { mutableStateOf<Pair<File, Int>?>(null) }
    LaunchedEffect(pagerState.currentPage, index) { pz = com.manhwatracker.app.data.PageZoom.T() }
    var mode by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerMode(ctx)) }
    val paged = mode != com.manhwatracker.app.data.ReaderTap.VERTICAL
    val rtl = mode == com.manhwatracker.app.data.ReaderTap.PAGED_RTL
    var controls by remember { mutableStateOf(true) }
    var pendingJump by remember(index) { mutableStateOf<Int?>(null) }
    var startUsed by remember(index) { mutableStateOf(false) }
    // true cuando ya se colocó la lista en su lugar (inicio o página guardada); antes de eso no se registra ni se guarda nada.
    var positioned by remember(index) { mutableStateOf(false) }
    val zoom = remember { ZoomState() }
    var recorded by remember(index) { mutableStateOf(false) }
    fun curIndex() = if (paged) pagerState.currentPage else listState.firstVisibleItemIndex

    // Ajustes de lectura (ver ReaderLook): fondo, filtro de color, oscurecer, ajuste de página, márgenes y botones de volumen.
    val look = com.manhwatracker.app.data.ReaderLook
    var bg by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerBg(ctx)) }
    var filter by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerFilter(ctx)) }
    var dim by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerDim(ctx)) }
    var fitMode by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerFit(ctx)) }
    var side by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerSide(ctx)) }
    var volumeKeys by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerVolume(ctx)) }
    var orient by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerOrient(ctx)) }
    var invertTap by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerInvertTap(ctx)) }
    var pageNum by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerPageNum(ctx)) }
    var cropBorders by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.readerCrop(ctx)) }
    val screenPx = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * ctx.resources.displayMetrics.density).toInt().coerceAtLeast(1)
    var showLook by remember { mutableStateOf(false) }
    // Orientación bloqueada solo mientras lees; al salir del lector vuelve a automática.
    DisposableEffect(orient) {
        val a = ctx.findActivity()
        a?.requestedOrientation = look.requestedOrientation(orient)
        onDispose { a?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    val colorFilter = remember(filter) {
        look.matrix(filter)?.let { androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(it)) }
    }

    // Volumen abajo = siguiente, volumen arriba = anterior. En paginado pasa de página; en vertical baja o sube casi una pantalla.
    fun step(next: Boolean) {
        if (total == 0) return
        if (paged) {
            val cur = pagerState.currentPage
            if (next) {
                if (cur < total) scope.launch { pagerState.animateScrollToPage(cur + 1) } else if (index < chapters.lastIndex) index++
            } else {
                if (cur > 0) scope.launch { pagerState.animateScrollToPage(cur - 1) } else if (index > 0) index--
            }
        } else {
            val h = listState.layoutInfo.viewportSize.height
            scope.launch { listState.animateScrollBy((if (next) 0.85f else -0.85f) * h) }
        }
    }
    val stepNow = androidx.compose.runtime.rememberUpdatedState({ n: Boolean -> step(n) })
    DisposableEffect(volumeKeys) {
        if (volumeKeys) com.manhwatracker.app.data.ReaderKeys.handler = { n -> stepNow.value(n); true }
        onDispose { com.manhwatracker.app.data.ReaderKeys.handler = null }
    }

    // "Bajar solos los siguientes": al empezar a leer un capítulo se piden los próximos 3 (solo si hay internet).
    LaunchedEffect(index, positioned) {
        if (!positioned || !com.manhwatracker.app.data.Prefs.autoNext(ctx)) return@LaunchedEffect
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        if (cm.activeNetwork == null) return@LaunchedEffect
        val have = withContext(Dispatchers.IO) {
            chapters.filter { OfflineStore.pageCount(ctx, OfflineStore.key(src.id, manga.url, it.url)) > 0 }.map { it.url }.toSet()
        }
        val idx = OfflinePlan.autoNext(chapters.map { it.url }, have, index, OfflinePlan.AUTO_NEXT)
        if (idx.isNotEmpty()) OfflineDownloads.enqueue(ctx, src, pkg, manga, idx.map { chapters[it] })
    }

    // Pantalla encendida mientras lees; al ocultar los controles también se ocultan las barras del sistema.
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    DisposableEffect(controls) {
        val w = ctx.findActivity()?.window
        val c = w?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        if (!controls) {
            c?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        } else c?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        onDispose { c?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
    }

    // Si empiezas a leer algo que no tenías, se agrega a tus manhwas (en "Leyendo").
    LaunchedEffect(Unit) {
        val nm = chapters.map { ChapterPick.number(it.chapter_number, it.name) }
        val info = com.manhwatracker.app.data.SourceInfo.info(genre, nm, nm.size)
        val nameToAdd = linkTitle ?: manga.title
        if (LibraryAdd.ensure(ctx, nameToAdd, manga.thumbnail_url, info = info)) {
            if (info.adult) ThemeState.setAdultMark(ctx, com.manhwatracker.app.data.titleKeyOf(nameToAdd), true)
            Toast.makeText(ctx, "Agregado a tus manhwas", Toast.LENGTH_SHORT).show()
        }
    }
    val key = src.id.toString() + "|" + manga.url + "|" + chapter.url
    var autoAdvance by remember { mutableStateOf(com.manhwatracker.app.data.Prefs.autoAdvance(ctx)) }
    // Listas de páginas de capítulos que se prepararon por adelantado (url del capítulo → páginas).
    val prefetched = remember { HashMap<String, List<Page>>() }

    LaunchedEffect(index, attempt) {
        val saved = OfflineStore.pageCount(ctx, key)
        if (saved > 0) { pages = List(saved) { Page(it) }; return@LaunchedEffect }
        prefetched[chapter.url]?.let { pages = it; return@LaunchedEffect }
        try { pages = withContext(Dispatchers.IO) { src.getPageList(chapter).sortedBy { it.index } } }
        catch (e: CancellationException) { throw e }
        catch (e: Throwable) {
            noInternet = com.manhwatracker.app.data.ReaderFailure.offline(e)
            failure = e.report()
        }
    }
    // Sin internet: se calcula qué capítulos de este manhwa sí están descargados, para decírtelo.
    LaunchedEffect(failure, noInternet) {
        if (failure == null || !noInternet) return@LaunchedEffect
        val nums = withContext(Dispatchers.IO) {
            chapters.filter { OfflineStore.pageCount(ctx, OfflineStore.key(src.id, manga.url, it.url)) > 0 }
                .mapNotNull { ChapterPick.number(it.chapter_number, it.name) }
        }
        haveLabel = com.manhwatracker.app.data.ChapterRanges.label(nums).ifBlank { null }
    }
    // Al abrir (o al cambiar de modo): vuelve a la página donde ibas; en un capítulo nuevo, al inicio.
    LaunchedEffect(index, pages, mode) {
        val n = pages?.size ?: return@LaunchedEffect
        positioned = false
        val jump = pendingJump
        pendingJump = null
        val saved = if (jump == null && !startUsed && index == startIndex) startPos else null
        startUsed = true
        val i = (jump ?: saved?.first ?: 0).coerceIn(0, n)
        if (paged) pagerState.scrollToPage(i) else listState.scrollToItem(i, if (jump == null) saved?.second ?: 0 else 0)
        positioned = true
    }
    // Guarda por dónde vas (con una pequeña espera para no escribir en cada pixel).
    LaunchedEffect(index, pages, positioned, mode) {
        if (pages == null || !positioned) return@LaunchedEffect
        snapshotFlow {
            if (paged) pagerState.currentPage to 0 else listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collectLatest { (i, o) ->
            delay(500)
            ExploreMemory.savePos(ctx, linkTitle ?: manga.title, chapter.url, i, o, recorded)
        }
    }

    // Al llegar a la última página, el avance se guarda en tus manhwas (si ese manhwa está en tu lista).
    val lastIdx = if (paged) pagerState.currentPage else (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1)
    if (!recorded && positioned && total > 0 && lastIdx >= total - 1) {
        recorded = true
        scope.launch {
            ExploreMemory.savePos(ctx, linkTitle ?: manga.title, chapter.url, curIndex(), if (paged) 0 else listState.firstVisibleItemScrollOffset, true)
            val saved = ReaderProgress.record(ctx, linkTitle ?: manga.title, chapter.name, preferTitle = linkTitle)
            if (saved != null) Toast.makeText(ctx, "${saved.title}: capítulo ${ReaderProgress.fmt(saved.chapter)} guardado", Toast.LENGTH_SHORT).show()
        }
    }

    // Cerca del final: se prepara el siguiente capítulo (lista de páginas y las primeras imágenes) para que el cambio sea instantáneo.
    val nearEnd = com.manhwatracker.app.data.ChapterFlow.nearEnd(lastIdx, total)
    LaunchedEffect(index, nearEnd) {
        if (!nearEnd || index >= chapters.lastIndex) return@LaunchedEffect
        val next = chapters[index + 1]
        val nkey = src.id.toString() + "|" + manga.url + "|" + next.url
        try {
            if (OfflineStore.pageCount(ctx, nkey) > 0) return@LaunchedEffect
            val list = prefetched[next.url] ?: withContext(Dispatchers.IO) { src.getPageList(next).sortedBy { it.index } }.also { prefetched[next.url] = it }
            for (p in list.take(com.manhwatracker.app.data.ChapterFlow.prefetchCount(list.size))) OnlineStore.pageFile(ctx, src, nkey, p)
        } catch (e: CancellationException) { throw e } catch (_: Throwable) { /* es solo una ayuda: si falla, se carga al abrirlo */ }
    }

    // Una página (descarga perezosa). [fit] = paginado (la página entera en pantalla); si no, ancho completo (vertical).
    @Composable
    fun PageView(i: Int, list: List<Page>, fit: Boolean) {
        val st = states[i]
        LaunchedEffect(i, index, reload) {
            if (states[i] == null) {
                states[i] = PageState.Loading
                states[i] = try {
                    val f = OnlineStore.pageFile(ctx, src, key, list[i])
                    val base = com.manhwatracker.app.data.ReaderSource.ratio(ctx, f) ?: 0.7f
                    val crop = if (cropBorders) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.manhwatracker.app.data.ReaderSource.cropFor(f) } else com.manhwatracker.app.data.PageCrop.NONE
                    PageState.Ready(f, if (crop.none) base else com.manhwatracker.app.data.PageCrop.ratio(base, crop), crop)
                } catch (e: CancellationException) {
                    // La página salió de pantalla antes de terminar: no es un error, se pide de nuevo al volver.
                    states.remove(i)
                    throw e
                } catch (e: Throwable) { PageState.Err(e.message ?: e.javaClass.simpleName) }
            }
        }
        when (st) {
            is PageState.Ready ->
                if (fit && fitMode == look.FIT_WIDTH) Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                    AsyncImage(model = pageModel(ctx, st, screenPx), contentDescription = null, contentScale = ContentScale.FillWidth, colorFilter = colorFilter, modifier = Modifier.fillMaxWidth().aspectRatio(st.ratio).onPageLongPress { pageMenu = st.file to i })
                }
                else if (fit) AsyncImage(model = pageModel(ctx, st, screenPx), contentDescription = null, contentScale = ContentScale.Fit, colorFilter = colorFilter, modifier = Modifier.fillMaxSize().onPageLongPress { pageMenu = st.file to i })
                else Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AsyncImage(model = pageModel(ctx, st, screenPx), contentDescription = null, contentScale = ContentScale.FillWidth, colorFilter = colorFilter, modifier = Modifier.fillMaxWidth(1f - 2f * side / 100f).aspectRatio(st.ratio).onPageLongPress { pageMenu = st.file to i })
                }
            is PageState.Err -> Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(tr("Página") + " ${i + 1}: " + tr(com.manhwatracker.app.data.FriendlyError.network(st.msg)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                Row {
                    TextButton(onClick = { states.remove(i); reload++ }) { Text("Reintentar") }
                    TextButton(onClick = { copyText(ctx, st.msg) }) { Text("Copiar detalle") }
                }
            }
            else -> Box(if (fit) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(360.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }

    // [active] = la tarjeta de fin está realmente a la vista (no solo preparada fuera de pantalla).
    @Composable
    fun EndCard(active: Boolean) {
        var stay by remember(index) { mutableStateOf(false) }
        var progress by remember(index) { androidx.compose.runtime.mutableFloatStateOf(0f) }
        val counting = com.manhwatracker.app.data.ChapterFlow.shouldAutoAdvance(autoAdvance && !stay, active && positioned, index, chapters.lastIndex)
        // Cuenta atrás corta; si te vas de la tarjeta o tocas "Quedarme", se cancela.
        LaunchedEffect(counting, index) {
            progress = 0f
            if (!counting) return@LaunchedEffect
            val steps = 25
            repeat(steps) { delay(com.manhwatracker.app.data.ChapterFlow.ADVANCE_MS / steps); progress = (it + 1f) / steps }
            index++
        }
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Fin de ${chapter.name}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (index < chapters.lastIndex) {
                Button(onClick = { index++ }) { Text("Siguiente capítulo") }
                if (counting) {
                    androidx.compose.material3.LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(0.6f))
                    TextButton(onClick = { stay = true }) { Text("Quedarme aquí") }
                }
            } else Text("Es el último capítulo disponible", style = MaterialTheme.typography.bodySmall)
        }
    }

    fun setMode(m: String) {
        pendingJump = curIndex()
        zoom.scale = 1f; zoom.offX = 0f
        mode = m
        com.manhwatracker.app.data.Prefs.setReaderMode(ctx, m)
    }

    Box(Modifier.fillMaxSize().then(look.bgColor(bg)?.let { Modifier.background(androidx.compose.ui.graphics.Color(it)) } ?: Modifier)) {
        val list = pages
        when {
            failure != null -> Column(Modifier.statusBarsPadding().padding(16.dp).padding(top = 56.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (noInternet) {
                    Text("Sin internet", fontWeight = FontWeight.SemiBold)
                    Text("Este capítulo no está descargado, así que no se puede abrir sin conexión. Conéctate y reintenta, o lee uno de los capítulos que ya tienes descargados.")
                    haveLabel?.let { Text("Descargados de este manhwa: caps. $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Button(onClick = { failure = null; noInternet = false; haveLabel = null; attempt++ }) { Text("Reintentar") }
                } else {
                    Text("No se pudieron cargar las páginas", fontWeight = FontWeight.SemiBold)
                    Text(failure!!.lines().first(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                OutlinedButton(onClick = { copyText(ctx, failure!!) }) { Text("Copiar diagnóstico") }
                Button(onClick = { onElsewhere(linkTitle ?: manga.title) }) { Text("🔎 Buscar en otras fuentes") }
            }
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            list.isEmpty() -> Text("Este capítulo no tiene páginas", modifier = Modifier.statusBarsPadding().padding(16.dp).padding(top = 56.dp))
            paged -> Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    // Pellizco con dos dedos; con la página ampliada, un dedo la mueve (y la página no se pasa).
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val w = size.width.toFloat(); val h = size.height.toFloat()
                        do {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = ev.changes.count { it.pressed }
                            if (pressed >= 2) {
                                val z = ev.calculateZoom(); val pan = ev.calculatePan(); val c = ev.calculateCentroid(useCurrent = true)
                                if (z != 1f || pan != Offset.Zero) {
                                    pz = com.manhwatracker.app.data.PageZoom.pinch(pz, z, c.x, c.y, pan.x, pan.y, w, h)
                                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } else if (pressed == 1 && pz.zoomed) {
                                val d = ev.changes.first().positionChange()
                                if (d != Offset.Zero) {
                                    pz = com.manhwatracker.app.data.PageZoom.drag(pz, d.x, d.y, w, h)
                                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            }
                        } while (ev.changes.any { it.pressed })
                    }
                }.pointerInput(rtl, invertTap, index) {
                    detectTapGestures(onDoubleTap = { o ->
                        pz = com.manhwatracker.app.data.PageZoom.doubleTap(pz, o.x, o.y, size.width.toFloat(), size.height.toFloat())
                    }, onTap = { o ->
                        if (pz.zoomed) { controls = !controls; return@detectTapGestures }
                        when (com.manhwatracker.app.data.ReaderTap.zone(o.x, size.width.toFloat(), rtl != invertTap)) {
                            com.manhwatracker.app.data.ReaderTap.PREV ->
                                if (pagerState.currentPage > 0) scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                else if (index > 0) index--
                            com.manhwatracker.app.data.ReaderTap.NEXT ->
                                if (pagerState.currentPage < total) scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                else if (index < chapters.lastIndex) index++
                            else -> controls = !controls
                        }
                    })
                }
            ) {
                androidx.compose.foundation.pager.HorizontalPager(
                    state = pagerState, reverseLayout = rtl, beyondViewportPageCount = 2, userScrollEnabled = !pz.zoomed,
                    key = { index.toString() + "-" + it },
                    modifier = Modifier.fillMaxSize().pageZoomLayer(pz)
                ) { p ->
                    if (p < total) PageView(p, list, true) else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EndCard(pagerState.currentPage == total && !pagerState.isScrollInProgress) }
                }
            }
            else -> LazyColumn(state = listState, modifier = Modifier.fillMaxSize().zoomable(zoom, listState) { controls = !controls }) {
                items(list.size, key = { index.toString() + "-" + it }) { i -> PageView(i, list, false) }
                item(key = "end") { EndCard(listState.layoutInfo.visibleItemsInfo.any { it.key == "end" }) }
            }
        }

        // Velos de color (modo noche) y para oscurecer: no capturan toques, así que se sigue leyendo y pasando de página igual.
        val tint = look.nightTint(filter)
        if (tint != 0) Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(tint)))
        if (dim > 0f) Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = dim)))
        pageMenu?.let { (file, pi) ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pageMenu = null },
                title = { Text("Página ${pi + 1}") },
                text = { Text(linkTitle ?: manga.title) },
                confirmButton = {
                    Row {
                        TextButton(onClick = { sharePage(ctx, file, linkTitle ?: manga.title, chapter.name, pi + 1); pageMenu = null }) { Text("Compartir") }
                        if (android.os.Build.VERSION.SDK_INT >= 29) TextButton(onClick = { savePage(ctx, file, linkTitle ?: manga.title, chapter.name, pi + 1); pageMenu = null }) { Text("Guardar en la galería") }
                    }
                },
                dismissButton = { TextButton(onClick = { pageMenu = null }) { Text("Cancelar") } }
            )
        }
        if (showLook) ReaderLookDialog(
            bg = bg, onBg = { bg = it; com.manhwatracker.app.data.Prefs.setReaderBg(ctx, it) },
            filter = filter, onFilter = { filter = it; com.manhwatracker.app.data.Prefs.setReaderFilter(ctx, it) },
            dim = dim, onDim = { dim = look.dim(it) }, onDimDone = { com.manhwatracker.app.data.Prefs.setReaderDim(ctx, dim) },
            fit = fitMode, onFit = { fitMode = it; com.manhwatracker.app.data.Prefs.setReaderFit(ctx, it) },
            side = side, onSide = { side = it; com.manhwatracker.app.data.Prefs.setReaderSide(ctx, it) },
            volume = volumeKeys, onVolume = { volumeKeys = it; com.manhwatracker.app.data.Prefs.setReaderVolume(ctx, it) },
            orient = orient, onOrient = { orient = it; com.manhwatracker.app.data.Prefs.setReaderOrient(ctx, it) },
            invertTap = invertTap, onInvertTap = { invertTap = it; com.manhwatracker.app.data.Prefs.setReaderInvertTap(ctx, it) },
            pageNum = pageNum, onPageNum = { pageNum = it; com.manhwatracker.app.data.Prefs.setReaderPageNum(ctx, it) },
            crop = cropBorders, onCrop = { cropBorders = it; com.manhwatracker.app.data.Prefs.setReaderCrop(ctx, it); states.clear(); reload++ },
            paged = paged, onClose = { showLook = false }
        )
        // Número de página ("3/24"), pequeño y abajo; no captura toques.
        if (pageNum && failure == null && total > 0) {
            val cur = (if (paged) pagerState.currentPage else listState.firstVisibleItemIndex) + 1
            val label = look.pageLabel(cur, total)
            if (label.isNotEmpty()) Surface(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f)
            ) { Text(label, color = androidx.compose.ui.graphics.Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)) }
        }

        if (controls) Surface(Modifier.align(Alignment.TopCenter).fillMaxWidth(), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
            Row(Modifier.statusBarsPadding().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Volver")) }
                IconButton(onClick = onHome) { Text("⌂", fontSize = 24.sp, color = MaterialTheme.colorScheme.primary) }
                Column(Modifier.weight(1f)) {
                    Text(manga.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(chapter.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(enabled = index > 0, onClick = { index-- }) { Text("‹ Anterior") }
                TextButton(enabled = index < chapters.lastIndex, onClick = { index++ }) { Text("Siguiente ›") }
                var menu by remember { mutableStateOf(false) }
                val askNotifR = rememberNotifAsk()
                Box {
                    IconButton(onClick = { menu = true }) { Text("⋮", fontSize = 20.sp) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        listOf(
                            com.manhwatracker.app.data.ReaderTap.VERTICAL to "Vertical continuo (webtoon)",
                            com.manhwatracker.app.data.ReaderTap.PAGED_LTR to "Paginado, de izquierda a derecha",
                            com.manhwatracker.app.data.ReaderTap.PAGED_RTL to "Paginado, de derecha a izquierda (manga)"
                        ).forEach { (m, label) ->
                            DropdownMenuItem(text = { Text((if (mode == m) "✓ " else "") + label) }, onClick = { menu = false; if (mode != m) setMode(m) })
                        }
                        DropdownMenuItem(text = { Text("Ajustes de lectura…") }, onClick = { menu = false; showLook = true })
                        DropdownMenuItem(text = { Text("⌂ Ir a Fuentes") }, onClick = { menu = false; onHome() })
                        DropdownMenuItem(
                            text = { Text((if (autoAdvance) "✓ " else "") + "Pasar solo al siguiente capítulo") },
                            onClick = { menu = false; autoAdvance = !autoAdvance; com.manhwatracker.app.data.Prefs.setAutoAdvance(ctx, autoAdvance) }
                        )
                        DropdownMenuItem(
                            text = { Text("Bajar los próximos 5 capítulos") },
                            onClick = {
                                menu = false
                                scope.launch {
                                    val have = withContext(Dispatchers.IO) {
                                        chapters.filter { OfflineStore.pageCount(ctx, OfflineStore.key(src.id, manga.url, it.url)) > 0 }.map { it.url }.toSet()
                                    }
                                    val idx = OfflinePlan.pick(chapters.map { it.url }, have, index + 1, 5)
                                    if (idx.isEmpty()) Toast.makeText(ctx, "Ya tienes los siguientes", Toast.LENGTH_SHORT).show()
                                    else {
                                        askNotifR()
                                        OfflineDownloads.enqueue(ctx, src, pkg, manga, idx.map { chapters[it] })
                                        Toast.makeText(ctx, "Bajando ${idx.size} capítulos", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Fijar como mi avance") },
                            onClick = {
                                menu = false
                                scope.launch {
                                    val r = ReaderProgress.record(ctx, linkTitle ?: manga.title, chapter.name, preferTitle = linkTitle, allowLower = true)
                                    Toast.makeText(
                                        ctx,
                                        if (r != null) "Tu avance en ${r.title} ahora es el capítulo ${ReaderProgress.fmt(r.chapter)}" else "Ese ya es tu avance (o el manhwa no está en tu lista)",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

// ---------------- Zoom del lector en línea ----------------

/** Zoom horizontal del lector: las páginas se ensanchan (se ven nítidas) y se desplazan de lado; el scroll vertical sigue siendo el de la lista. */
class ZoomState {
    var scale by mutableStateOf(1f)
    var offX by mutableStateOf(0f)
    var viewW by mutableStateOf(0f)

    fun clampX(x: Float): Float = x.coerceIn(-(viewW * scale - viewW).coerceAtLeast(0f), 0f)

    fun zoomAt(factor: Float, cx: Float) {
        val old = scale
        val ns = (old * factor).coerceIn(1f, 4f)
        offX = clampX(cx - (cx - offX) * (ns / old))
        scale = ns
        if (ns == 1f) offX = 0f
    }
}

internal fun Modifier.pageZoomLayer(t: com.manhwatracker.app.data.PageZoom.T): Modifier =
    this.graphicsLayer { scaleX = t.s; scaleY = t.s; translationX = t.tx; translationY = t.ty }

internal fun Modifier.zoomable(z: ZoomState, list: LazyListState, onTap: () -> Unit = {}): Modifier = this
    .clipToBounds()
    .onSizeChanged { z.viewW = it.width.toFloat() }
    .pointerInput(Unit) {
        detectTapGestures(onTap = { onTap() }, onDoubleTap = { p -> if (z.scale > 1.01f) z.zoomAt(1f / z.scale, p.x) else z.zoomAt(2.5f, p.x) })
    }
    .pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            do {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = ev.changes.count { it.pressed }
                if (pressed >= 2) {
                    val zoom = ev.calculateZoom()
                    val pan = ev.calculatePan()
                    val c = ev.calculateCentroid(useCurrent = true)
                    if (zoom != 1f || pan != Offset.Zero) {
                        val before = z.scale
                        z.zoomAt(zoom, c.x)
                        z.offX = z.clampX(z.offX + pan.x)
                        list.dispatchRawDelta(-pan.y + (z.scale / before - 1f) * c.y)
                        ev.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                } else if (pressed == 1 && z.scale > 1f) {
                    // Con una página ampliada, arrastrar de lado la mueve; el vertical lo sigue manejando la lista.
                    z.offX = z.clampX(z.offX + ev.changes.first().positionChange().x)
                }
            } while (ev.changes.any { it.pressed })
        }
    }
    .layout { measurable, constraints ->
        val w = (constraints.maxWidth * z.scale).toInt().coerceAtLeast(constraints.maxWidth)
        val p = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
        layout(constraints.maxWidth, p.height) { p.place(z.offX.toInt(), 0) }
    }

/** Ventana de ajustes de lectura. Cada cambio se aplica y se guarda al momento. */
@Composable
private fun ReaderLookDialog(
    bg: String, onBg: (String) -> Unit,
    filter: String, onFilter: (String) -> Unit,
    dim: Float, onDim: (Float) -> Unit, onDimDone: () -> Unit,
    fit: String, onFit: (String) -> Unit,
    side: Int, onSide: (Int) -> Unit,
    volume: Boolean, onVolume: (Boolean) -> Unit,
    orient: String, onOrient: (String) -> Unit,
    invertTap: Boolean, onInvertTap: (Boolean) -> Unit,
    pageNum: Boolean, onPageNum: (Boolean) -> Unit,
    crop: Boolean, onCrop: (Boolean) -> Unit,
    paged: Boolean, onClose: () -> Unit
) {
    val look = com.manhwatracker.app.data.ReaderLook
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Ajustes de lectura") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Fondo", fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(look.BG_THEME to "Tema", look.BG_BLACK to "Negro", look.BG_GRAY to "Gris", look.BG_WHITE to "Blanco").forEach { (k, label) ->
                        FilterChip(selected = bg == k, onClick = { onBg(k) }, label = { Text(label) })
                    }
                }
                Text("Filtro de color", fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(look.FILTER_NONE to "Ninguno", look.FILTER_SEPIA to "Sepia", look.FILTER_GRAY to "Grises", look.FILTER_NIGHT to "Noche").forEach { (k, label) ->
                        FilterChip(selected = filter == k, onClick = { onFilter(k) }, label = { Text(label) })
                    }
                }
                Text("Oscurecer", fontWeight = FontWeight.SemiBold)
                androidx.compose.material3.Slider(value = dim, onValueChange = onDim, onValueChangeFinished = onDimDone, valueRange = 0f..look.MAX_DIM)
                if (paged) {
                    Text("Ajuste de la página (modo paginado)", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(look.FIT_SCREEN to "Pantalla entera", look.FIT_WIDTH to "Al ancho").forEach { (k, label) ->
                            FilterChip(selected = fit == k, onClick = { onFit(k) }, label = { Text(label) })
                        }
                    }
                } else {
                    Text("Márgenes laterales (modo vertical)", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        look.sidePaddings.forEach { v ->
                            FilterChip(selected = side == v, onClick = { onSide(v) }, label = { Text(if (v == 0) "Ninguno" else "$v%") })
                        }
                    }
                }
                Text("Orientación", fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(look.ORIENT_AUTO to "Automática", look.ORIENT_PORTRAIT to "Vertical", look.ORIENT_LANDSCAPE to "Horizontal").forEach { (k, label) ->
                        FilterChip(selected = orient == k, onClick = { onOrient(k) }, label = { Text(label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Botones de volumen para pasar de página", modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(checked = volume, onCheckedChange = onVolume)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Invertir las zonas de toque (izquierda y derecha)", modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(checked = invertTap, onCheckedChange = onInvertTap)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mostrar el número de página", modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(checked = pageNum, onCheckedChange = onPageNum)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Recortar los bordes blancos o negros de las páginas", modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(checked = crop, onCheckedChange = onCrop)
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Listo") } }
    )
}


/** Mantener pulsado sobre la imagen. No consume los toques normales (pasar de página, mostrar controles). */
internal fun Modifier.onPageLongPress(action: () -> Unit): Modifier = this.pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val lp = awaitLongPressOrCancellation(down.id)
        if (lp != null) {
            action()
            // Se consume el resto del gesto para que al soltar no cuente como toque (no pasa de página).
            do {
                val ev = awaitPointerEvent()
                ev.changes.forEach { it.consume() }
            } while (ev.changes.any { it.pressed })
        }
    }
}

private fun pageMime(f: File): String? = android.graphics.BitmapFactory.Options().let { o ->
    o.inJustDecodeBounds = true
    runCatching { android.graphics.BitmapFactory.decodeFile(f.absolutePath, o) }
    o.outMimeType
}

internal fun sharePage(ctx: Context, file: File, title: String, chapter: String, page: Int) {
    runCatching {
        val mime = pageMime(file)
        val dir = File(ctx.cacheDir, "pages").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, com.manhwatracker.app.data.PageSave.fileName(title, chapter, page, com.manhwatracker.app.data.PageSave.extFor(mime)))
        file.copyTo(out, overwrite = true)
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", out)
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = com.manhwatracker.app.data.PageSave.mimeFor(mime)
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri(null, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { android.widget.Toast.makeText(ctx, tr("No se pudo compartir la página"), android.widget.Toast.LENGTH_SHORT).show() }
}

/** Guarda en Imágenes/Lectoon (Android 10 o más: no necesita permisos). */
internal fun savePage(ctx: Context, file: File, title: String, chapter: String, page: Int) {
    val ok = runCatching {
        val mime = pageMime(file)
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, com.manhwatracker.app.data.PageSave.fileName(title, chapter, page, com.manhwatracker.app.data.PageSave.extFor(mime)))
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, com.manhwatracker.app.data.PageSave.mimeFor(mime))
            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Lectoon")
        }
        val uri = ctx.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("sin destino")
        ctx.contentResolver.openOutputStream(uri)!!.use { o -> file.inputStream().use { it.copyTo(o) } }
    }.isSuccess
    android.widget.Toast.makeText(ctx, tr(if (ok) "Guardada en Imágenes → Lectoon" else "No se pudo guardar la página"), android.widget.Toast.LENGTH_SHORT).show()
}


/** Recorta una página según las fracciones detectadas (solo cambia lo que se dibuja, el archivo queda igual). */
private class CropTransformation(private val c: com.manhwatracker.app.data.PageCrop.Crop) : coil.transform.Transformation {
    override val cacheKey: String = "crop-${c.l}-${c.t}-${c.r}-${c.b}"
    override suspend fun transform(input: android.graphics.Bitmap, size: coil.size.Size): android.graphics.Bitmap {
        val x = (input.width * c.l).toInt().coerceIn(0, input.width - 1)
        val y = (input.height * c.t).toInt().coerceIn(0, input.height - 1)
        val w = (input.width * (1f - c.l - c.r)).toInt().coerceIn(1, input.width - x)
        val h = (input.height * (1f - c.t - c.b)).toInt().coerceIn(1, input.height - y)
        return android.graphics.Bitmap.createBitmap(input, x, y, w, h)
    }
}

/** Qué le damos a Coil: el archivo tal cual, o con el recorte (decodificado al ancho que hará falta tras recortar). */
private fun pageModel(ctx: Context, st: PageState.Ready, screenPx: Int): Any =
    if (st.crop.none) st.file
    else ImageRequest.Builder(ctx).data(st.file)
        .size(coil.size.Size(coil.size.Dimension(((screenPx / (1f - st.crop.l - st.crop.r)).toInt()).coerceAtLeast(1)), coil.size.Dimension.Undefined))
        .transformations(CropTransformation(st.crop)).build()
