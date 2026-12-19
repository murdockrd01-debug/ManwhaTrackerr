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

/** Explorar: las fuentes de las extensiones instaladas → sus manhwas → capítulos → lectura en línea. */
class ExploreActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeState.load(this)
        val title = intent.getStringExtra("title")
        val chapter = intent.getDoubleExtra("chapter", -1.0)
        setContent { ManhwaTheme { Surface(Modifier.fillMaxSize()) { ExploreRoot(title, chapter) { finish() } } } }
    }

    // Botones de volumen para pasar de página (solo si el lector los tiene activados; si no, el volumen funciona normal).
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        val next = com.manhwatracker.app.data.ReaderKeys.direction(keyCode)
        val h = com.manhwatracker.app.data.ReaderKeys.handler
        if (next != null && h != null) {
            if (event.repeatCount == 0) h(next)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (com.manhwatracker.app.data.ReaderKeys.direction(keyCode) != null && com.manhwatracker.app.data.ReaderKeys.handler != null) return true
        return super.onKeyUp(keyCode, event)
    }

    companion object {
        fun open(ctx: Context) = ctx.startActivity(Intent(ctx, ExploreActivity::class.java))

        /** "Continuar leyendo" de un manhwa de tu lista: abre su ficha en la fuente (o la busca) y salta al capítulo siguiente. */
        fun continueIntent(ctx: Context, title: String, chapterNow: Double): Intent =
            Intent(ctx, ExploreActivity::class.java).putExtra("title", title).putExtra("chapter", chapterNow)
    }
}

private sealed class Screen {
    object Home : Screen()
    class Browse(val src: Source, val pkg: String, val initialQuery: String? = null) : Screen() { var autoOpened = false }
    class Detail(val src: Source, val pkg: String, val manga: SManga, val linkTitle: String? = null, var startAfter: Double? = null) : Screen()
    class Search(val query: String, val linkTitle: String? = null) : Screen()
    class Read(val src: Source, val pkg: String, val manga: SManga, val chapters: List<SChapter>, val index: Int, val linkTitle: String? = null, val startPos: Pair<Int, Int>? = null, val genre: String? = null) : Screen()
}

/** Clave para no apilar dos veces la misma pantalla (ver NavStack). El lector no se repite nunca de esta forma. */
private fun Screen.navKey(): String? = when (this) {
    is Screen.Browse -> com.manhwatracker.app.data.NavStack.browseKey(src.id)
    is Screen.Detail -> com.manhwatracker.app.data.NavStack.detailKey(src.id, pkg, manga.url)
    is Screen.Search -> com.manhwatracker.app.data.NavStack.searchKey(query)
    else -> null
}


/** Devuelve una función que pide el permiso de notificaciones (Android 13+) si aún no lo tienes; sirve para ver el avance de las descargas. */
@Composable
internal fun rememberNotifAsk(): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    return {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
}

internal fun copyText(ctx: Context, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("error", text))
    Toast.makeText(ctx, tr("Diagnóstico copiado"), Toast.LENGTH_SHORT).show()
}

internal fun Throwable.report(): String = (generateSequence(this) { it.cause }.last().let { "${it.javaClass.simpleName}: ${it.message}" }) +
    "\n\nÚltimas peticiones de red:\n" + eu.kanade.tachiyomi.network.interceptor.NetworkLog.dump() +
    "\n\n" + stackTraceToString().take(2500)

@Composable
private fun ExploreRoot(openTitle: String?, openChapter: Double, onExit: () -> Unit) {
    val ctx = LocalContext.current
    var stack by remember { mutableStateOf(listOf<Screen>(Screen.Home)) }
    var resume by remember { mutableStateOf<Pair<Screen.Browse, Screen.Detail?>?>(null) }
    // Retoma las descargas que quedaron a medias si la app se cerró.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            OfflineDownloads.pending(ctx).groupBy { it[0] + "|" + it[1] + "|" + it[2] }.values.forEach { group ->
                val (pkg, sid, murl) = group.first()
                val srcId = sid.toLongOrNull() ?: return@forEach
                val saved = OfflineStore.loadManga(ctx, srcId, murl) ?: return@forEach
                val src = (ExtensionHost.load(ctx, pkg) as? ExtensionHost.Result.Ok)?.ext?.sources?.firstOrNull { it.id == srcId } ?: return@forEach
                val urls = group.map { it[3] }.toSet()
                OfflineDownloads.enqueue(ctx, src, pkg, saved.manga, saved.chapters.filter { it.url in urls })
            }
        }
    }
    // Al abrir: vuelve a la última fuente (y deja un acceso al último manhwa en el inicio).
    LaunchedEffect(Unit) {
        // Si vienes de "Continuar leyendo" de un manhwa de tu lista: abre su ficha en la fuente, o lo busca.
        if (!openTitle.isNullOrBlank()) {
            // Solo se usa la fuente donde ESE manhwa se leyó. Si nunca se vinculó, se busca en todas las fuentes
            // (antes se abría la última fuente que usaste, que podía ser la de otro manhwa).
            val linked = ExploreMemory.forTitle(ctx, openTitle)
            val r = linked?.let { withContext(Dispatchers.IO) { ExtensionHost.load(ctx, it.pkg) } }
            val src = (r as? ExtensionHost.Result.Ok)?.ext?.sources?.firstOrNull { it.id == linked?.srcId }
            stack = when (com.manhwatracker.app.data.OpenTarget.decide(linked != null, linked?.manga != null, src != null)) {
                com.manhwatracker.app.data.OpenTarget.Target.DETAIL ->
                    listOf(Screen.Home, Screen.Detail(src!!, linked!!.pkg, linked.manga!!, openTitle, openChapter.takeIf { it >= 0 }))
                com.manhwatracker.app.data.OpenTarget.Target.BROWSE ->
                    listOf(Screen.Home, Screen.Browse(src!!, linked!!.pkg, openTitle))
                com.manhwatracker.app.data.OpenTarget.Target.SEARCH ->
                    listOf(Screen.Home, Screen.Search(openTitle, openTitle))
            }
            return@LaunchedEffect
        }
        val last = ExploreMemory.read(ctx) ?: return@LaunchedEffect
        val r = withContext(Dispatchers.IO) { ExtensionHost.load(ctx, last.pkg) }
        val src = (r as? ExtensionHost.Result.Ok)?.ext?.sources?.firstOrNull { it.id == last.srcId } ?: return@LaunchedEffect
        val browse = Screen.Browse(src, last.pkg)
        resume = browse to last.manga?.let { Screen.Detail(src, last.pkg, it) }
        if (stack.size == 1) stack = listOf(Screen.Home, browse)
    }
    fun push(s: Screen) {
        when (s) {
            is Screen.Browse -> ExploreMemory.saveSource(ctx, s.pkg, s.src.id)
            is Screen.Detail -> ExploreMemory.saveManga(ctx, s.pkg, s.src.id, s.manga, s.linkTitle)
            else -> {}
        }
        val keep = com.manhwatracker.app.data.NavStack.keepCount(stack.map { it.navKey() }, s.navKey())
        stack = stack.take(keep) + s
    }
    fun pop() { if (stack.size > 1) stack = stack.dropLast(1) else onExit() }
    fun goHome() { stack = listOf(Screen.Home) }
    BackHandler { pop() }
    when (val s = stack.last()) {
        is Screen.Search -> GlobalSearchScreen(s.query, onBack = { pop() }, onOpen = { src, pkg, m -> push(Screen.Detail(src, pkg, m, linkTitle = s.linkTitle)) })
        is Screen.Home -> HomeScreen(
            onSearch = { push(Screen.Search(it)) },
            onExit = onExit, onOpen = { src, pkg -> push(Screen.Browse(src, pkg)) },
            onOpenSaved = { src, pkg, m -> push(Screen.Detail(src, pkg, m)) },
            onOpenNew = { src, pkg, m, title, after -> push(Screen.Detail(src, pkg, m, title, after)) },
            continueTitle = resume?.second?.manga?.title,
            onContinue = { resume?.let { (b, d) -> stack = listOfNotNull(Screen.Home, b, d) } }
        )
        is Screen.Browse -> BrowseScreen(s.src, s.initialQuery, s.autoOpened, onAutoOpened = { s.autoOpened = true }, onBack = { pop() }, onHome = { goHome() }, onOpen = { push(Screen.Detail(s.src, s.pkg, it, s.initialQuery)) })
        is Screen.Detail -> DetailScreen(s.src, s.pkg, s.manga, s.linkTitle, s.startAfter, onAutoJumped = { s.startAfter = null }, onBack = { pop() }, onHome = { goHome() }, onElsewhere = { push(Screen.Search(it, s.linkTitle ?: s.manga.title)) }, onRead = { list, i, genre -> push(Screen.Read(s.src, s.pkg, s.manga, list, i, s.linkTitle, genre = genre, startPos = ExploreMemory.readPos(ctx, s.linkTitle ?: s.manga.title, list[i].url))) })
        is Screen.Read -> OnlineReader(s.src, s.pkg, s.manga, s.chapters, s.index, s.linkTitle, s.startPos, s.genre, onBack = { pop() }, onHome = { goHome() }, onElsewhere = { push(Screen.Search(it, s.linkTitle ?: s.manga.title)) })
    }
}
