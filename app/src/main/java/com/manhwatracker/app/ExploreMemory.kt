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

/** Recuerda la última fuente y el último manhwa abiertos, para volver ahí sin empezar de cero. */
internal object ExploreMemory {
    private fun p(c: Context) = c.getSharedPreferences("explore", Context.MODE_PRIVATE)
    fun saveSource(c: Context, pkg: String, id: Long) = p(c).edit().putString("pkg", pkg).putLong("src", id).apply()
    fun norm(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
    fun saveManga(c: Context, pkg: String, id: Long, m: SManga, linkTitle: String? = null) {
        val e = p(c).edit().putString("pkg", pkg).putLong("src", id).putString("url", m.url).putString("title", m.title).putString("thumb", m.thumbnail_url)
        // Recuerda qué manhwa de la fuente corresponde a cada título de tu lista (para "Continuar leyendo").
        val rec = listOf(pkg, id.toString(), m.url, m.title.replace("\n", " "), m.thumbnail_url.orEmpty()).joinToString("\u001F")
        e.putString("map_" + norm(m.title), rec)
        if (!linkTitle.isNullOrBlank()) e.putString("map_" + norm(linkTitle), rec)
        e.apply()
    }
    /** Por dónde ibas en un capítulo: página (elemento de la lista) y desplazamiento. */
    fun savePos(c: Context, title: String, chapterUrl: String, index: Int, offset: Int, done: Boolean = false) =
        p(c).edit().putString("pos_" + norm(title), listOf(chapterUrl, index.toString(), offset.toString(), if (done) "1" else "0").joinToString("\u001F")).apply()
    class LastPos(val url: String, val done: Boolean)
    /** Último capítulo abierto de [title] y si llegaste a su final. */
    fun readLast(c: Context, title: String): LastPos? {
        val f = p(c).getString("pos_" + norm(title), null)?.split("\u001F") ?: return null
        if (f.isEmpty() || f[0].isEmpty()) return null
        return LastPos(f[0], f.getOrNull(3) == "1")
    }
    fun readPos(c: Context, title: String, chapterUrl: String): Pair<Int, Int>? {
        val f = p(c).getString("pos_" + norm(title), null)?.split("\u001F") ?: return null
        if (f.size < 3 || f[0] != chapterUrl) return null
        return (f[1].toIntOrNull() ?: return null) to (f[2].toIntOrNull() ?: 0)
    }
    fun lastReadUrl(c: Context, title: String): String? =
        p(c).getString("pos_" + norm(title), null)?.split("\u001F")?.firstOrNull()
    /** Todos los manhwas de fuentes vinculados: (títulos posibles en tu lista, vínculo). Sin repetir. */
    fun allLinks(c: Context): List<Pair<List<String>, Last>> {
        val groups = LinkedHashMap<String, Pair<MutableList<String>, Last>>()
        for ((k, v) in p(c).all) {
            if (!k.startsWith("map_") || v !is String) continue
            val f = v.split("\u001F")
            if (f.size < 5) continue
            val m = SManga.create().apply { url = f[2]; title = f[3]; thumbnail_url = f[4].ifEmpty { null } }
            val last = Last(f[0], f[1].toLongOrNull() ?: continue, m)
            val g = groups.getOrPut(f[0] + "|" + f[1] + "|" + f[2]) { mutableListOf(m.title) to last }
            g.first.add(k.removePrefix("map_"))
        }
        return groups.values.map { it.first.distinct() to it.second }
    }
    /** El manhwa de la fuente que ya vinculaste con [title], si lo hay. */
    fun forTitle(c: Context, title: String): Last? {
        val f = p(c).getString("map_" + norm(title), null)?.split("\u001F") ?: return null
        if (f.size < 5) return null
        val m = SManga.create().apply { url = f[2]; this.title = f[3]; thumbnail_url = f[4].ifEmpty { null } }
        return Last(f[0], f[1].toLongOrNull() ?: return null, m)
    }
    class Last(val pkg: String, val srcId: Long, val manga: SManga?)
    fun read(c: Context): Last? {
        val sp = p(c)
        val pkg = sp.getString("pkg", null) ?: return null
        val url = sp.getString("url", null)
        val manga = if (url != null) SManga.create().apply { this.url = url; title = sp.getString("title", "") ?: ""; thumbnail_url = sp.getString("thumb", null) } else null
        return Last(pkg, sp.getLong("src", 0L), manga)
    }
}
