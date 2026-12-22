package com.manhwatracker.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.InputChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.manhwatracker.app.data.AniList
import com.manhwatracker.app.data.CoverStyle
import com.manhwatracker.app.data.Genres
import com.manhwatracker.app.data.Manhwa
import com.manhwatracker.app.data.Prefs
import com.manhwatracker.app.data.Status
import com.manhwatracker.app.data.Types
import com.manhwatracker.app.data.titleKeyOf

class MainActivity : ComponentActivity() {
    /**
     * Cada vez que la app pasa a primer plano (al abrirla o al volver a ella) se revisa AniList.
     */
    override fun onStart() {
        super.onStart()
        ViewModelProvider(this)[MainViewModel::class.java].also {
            it.syncAniList()
        }
        // Trae lo nuevo de tus otros dispositivos (si activaste la sincronización).
        com.manhwatracker.app.data.DeviceSync.inBackground(this)
    }

    /** Al salir de la app se guarda la copia automática (si hay carpeta elegida y ya toca). */
    override fun onStop() {
        super.onStop()
        com.manhwatracker.app.data.AutoSync.backupInBackground(this)
        com.manhwatracker.app.data.DeviceSync.inBackground(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Si la barra rápida está activada, la volvemos a mostrar (por si se cerró o se reinició el teléfono).
        ThemeState.load(this)
        Tr.lang = com.manhwatracker.app.data.Prefs.language(this)
        Features.load(this)
        if (Features.study && com.manhwatracker.app.data.Prefs.quickBar(this)) QuickAdd.show(this)
        setContent {
            ManhwaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (Features.needsChoice) {
                        val ctx = LocalContext.current
                        WelcomeScreen { study ->
                            Features.setStudy(ctx, study)
                            com.manhwatracker.app.data.Prefs.setLastVersion(ctx, com.manhwatracker.app.data.UpdateCheck.installedVersion(ctx))
                            Features.showIntro = true
                        }
                    } else if (Features.showIntro) {
                        IntroGuide(onDone = { Features.showIntro = false })
                    } else {
                        App()
                    }
                }
            }
        }
    }
}

private fun fmt(d: Double): String =
    if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

// ---------------------------------------------------------------- Lista

/** Formas de ordenar la lista. El texto guardado en Prefs es el valor de cada constante. */
private object SortMode {
    const val RECENT = "RECENT"
    const val TITLE = "TITLE"
    const val NEAR_END = "NEAR_END"
    const val MOST_LEFT = "MOST_LEFT"
    const val RATING = "RATING"

    val all = listOf(RECENT, TITLE, NEAR_END, MOST_LEFT, RATING)

    fun label(s: String) = when (s) {
        RECENT -> "Recientes"
        TITLE -> "Título (A–Z)"
        NEAR_END -> "Casi terminados"
        MOST_LEFT -> "Más por leer"
        RATING -> "Mejor calificados"
        else -> s
    }
}

/** Capítulos que te faltan, o null si no sabemos el total. */
private fun remaining(m: Manhwa): Double? =
    if (m.totalChapters > 0) maxOf(0.0, m.totalChapters - m.lastChapter) else null

private fun sortItems(list: List<Manhwa>, mode: String): List<Manhwa> = when (mode) {
    SortMode.TITLE -> list.sortedBy { it.title.lowercase() }
    // Primero los que les faltan pocos capítulos; los ya terminados y los sin total van al final.
    SortMode.NEAR_END -> list.sortedWith(
        compareBy<Manhwa>(
            { m -> val r = remaining(m); if (r == null) 2 else if (r == 0.0) 1 else 0 },
            { m -> remaining(m) ?: 0.0 }
        )
    )
    SortMode.MOST_LEFT -> list.sortedWith(
        compareBy<Manhwa> { remaining(it) == null }.thenByDescending { remaining(it) ?: 0.0 }
    )
    // Los que no tienen nota (0) quedan al final.
    SortMode.RATING -> list.sortedWith(compareByDescending<Manhwa> { it.rating }.thenBy { it.title.lowercase() })
    else -> list // RECENT: la base de datos ya los entrega del más reciente al más viejo
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ListScreen(vm: MainViewModel, onOpen: (Long) -> Unit) {
    val context = LocalContext.current
    val all by vm.items.collectAsState()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by remember { mutableStateOf(Prefs.sort(context)) }
    var sortMenu by remember { mutableStateOf(false) }
    var grid by remember { mutableStateOf(Prefs.grid(context)) }

    val lists by vm.lists.collectAsState()
    val entries by vm.entries.collectAsState()
    var listFilter by rememberSaveable { mutableStateOf<Long?>(null) }
    var genreFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var extraFilter by rememberSaveable { mutableStateOf<String?>(null) }
    // Títulos con capítulos descargados (se lee de disco fuera del hilo principal).
    var downloadedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(extraFilter, all.size) {
        if (extraFilter == com.manhwatracker.app.data.LibraryFilter.DOWNLOADED) {
            downloadedKeys = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    com.manhwatracker.app.ext.OfflineStore.downloadedManga(context)
                        .filter { it.chapters > 0 }
                        .map { titleKeyOf(it.saved.manga.title) }.toSet()
                }.getOrDefault(emptySet())
            }
        }
    }
    var newList by remember { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(searching) { if (searching) runCatching { searchFocus.requestFocus() } }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    // Trae los géneros de AniList en segundo plano (solo los que faltan).
    LaunchedEffect(all.size) { vm.fillMeta() }

    // Si la lista elegida se borró, se quita el filtro.
    val activeList = lists.firstOrNull { it.id == listFilter }
    LaunchedEffect(lists) { if (listFilter != null && activeList == null) listFilter = null }

    val genreCounts = remember(all) {
        all.flatMap { Genres.parse(it.genres) }.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(14)
    }

    val shown = remember(all, filter, query, sort, listFilter, genreFilter, entries, extraFilter, downloadedKeys) {
        val inList = listFilter?.let { id -> entries.filter { it.listId == id }.map { it.titleKey }.toSet() }
        val byList = if (inList == null) all else all.filter { it.titleKey in inList }
        val byGenre = if (genreFilter == null) byList else byList.filter { genreFilter in Genres.parse(it.genres) }
        val byExtra = if (extraFilter == null) byGenre else byGenre.filter {
            com.manhwatracker.app.data.LibraryFilter.matches(extraFilter, it.lastChapter, it.totalChapters, it.titleKey, downloadedKeys)
        }
        val byStatus = if (filter == null) byExtra else byExtra.filter { it.status == filter }
        // titleKey ya viene sin mayúsculas, espacios ni símbolos: la búsqueda los ignora también.
        val key = titleKeyOf(query.trim())
        val bySearch = if (query.isBlank()) byStatus else byStatus.filter { it.titleKey.contains(key) }
        sortItems(bySearch, sort)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(brandBrush())
                .padding(vertical = 4.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            HeroStat("${all.count { it.status == Status.READING }}", "Leyendo", filter == Status.READING) {
                filter = if (filter == Status.READING) null else Status.READING
            }
            HeroStat("${all.count { it.status == Status.COMPLETED }}", "Terminados", filter == Status.COMPLETED) {
                filter = if (filter == Status.COMPLETED) null else Status.COMPLETED
            }
            HeroStat("${all.count { it.status == Status.PLAN }}", "Pendientes", filter == Status.PLAN) {
                filter = if (filter == Status.PLAN) null else Status.PLAN
            }
            HeroStat("${all.size}", "Total", filter == null) { filter = null }
        }
        // Barra compacta: lupa, estados y menú de orden en una sola línea.
        if (searching) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).focusRequester(searchFocus)
                )
                IconButton(onClick = {
                    query = ""
                    searching = false
                }) {
                    Icon(Icons.Filled.Clear, contentDescription = tr("Cerrar búsqueda"))
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { searching = true }) {
                    Icon(Icons.Filled.Search, contentDescription = tr("Buscar"))
                }
                FilterChip(
                    selected = listFilter != null || genreFilter != null || extraFilter != null,
                    onClick = { showFilters = true },
                    label = { Text("Filtros" + if (listFilter != null || genreFilter != null || extraFilter != null) " •" else "") }
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = filter == null,
                        onClick = { filter = null },
                        label = { Text("Todos (${all.size})") }
                    )
                    Status.all.forEach { s ->
                        FilterChip(
                            selected = filter == s,
                            onClick = { filter = if (filter == s) null else s },
                            label = { Text(Status.label(s)) }
                        )
                    }
                }
                Box {
                    IconButton(onClick = { sortMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = tr("Orden y vista"))
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        SortMode.all.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(SortMode.label(mode) + if (mode == sort) "  ✓" else "") },
                                onClick = {
                                    sort = mode
                                    Prefs.setSort(context, mode)
                                    sortMenu = false
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(if (grid) "Ver como lista" else "Ver como cuadrícula de portadas") },
                            onClick = {
                                grid = !grid
                                Prefs.setGrid(context, grid)
                                sortMenu = false
                            }
                        )
                    }
                }
            }
        }

        if (activeList != null || genreFilter != null || extraFilter != null) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeList != null) InputChip(
                    selected = true, onClick = { listFilter = null },
                    label = { Text("Lista: ${activeList.name}") },
                    trailingIcon = { Icon(Icons.Filled.Clear, contentDescription = tr("Quitar filtro"), modifier = Modifier.size(16.dp)) }
                )
                if (extraFilter != null) InputChip(
                    selected = true, onClick = { extraFilter = null },
                    label = { Text(com.manhwatracker.app.data.LibraryFilter.label(extraFilter!!)) },
                    trailingIcon = { Icon(Icons.Filled.Clear, contentDescription = tr("Quitar filtro"), modifier = Modifier.size(16.dp)) }
                )
                if (genreFilter != null) InputChip(
                    selected = true, onClick = { genreFilter = null },
                    label = { Text("Género: ${Genres.label(genreFilter!!)}") },
                    trailingIcon = { Icon(Icons.Filled.Clear, contentDescription = tr("Quitar filtro"), modifier = Modifier.size(16.dp)) }
                )
            }
        }

        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    when {
                        all.isEmpty() ->
                            "Aún no tienes nada.\n\nVe a Más → Importar copia de otra app y elige un archivo .tachibk, o usa el botón + para agregar uno a mano."
                        query.isNotBlank() -> "Nada coincide con “${query.trim()}”."
                        extraFilter == com.manhwatracker.app.data.LibraryFilter.DOWNLOADED -> "Ninguno de tus manhwas tiene capítulos descargados con ese nombre."
                        extraFilter == com.manhwatracker.app.data.LibraryFilter.UNREAD -> "No tienes manhwas con capítulos por leer (solo cuentan los que tienen el total de capítulos conocido)."
                        else -> "No hay manhwas en esta categoría."
                    }
                )
            }
        } else if (grid) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = CoverStyle.gridMinDp(ThemeState.coverSize).dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shown, key = { it.id }) { m ->
                    ManhwaGridCard(
                        m = m,
                        onClick = { onOpen(m.id) },
                        onCoverMissing = { vm.coverFallback(m) }
                    )
                }
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shown, key = { it.id }) { m ->
                    ManhwaCard(
                        m = m,
                        onClick = { onOpen(m.id) },
                        onCoverMissing = { vm.coverFallback(m) }
                    )
                }
            }
        }
    }

    if (showFilters) {
        ModalBottomSheet(onDismissRequest = { showFilters = false }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Mostrar", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    com.manhwatracker.app.data.LibraryFilter.all.forEach { f ->
                        FilterChip(
                            selected = extraFilter == f,
                            onClick = { extraFilter = if (extraFilter == f) null else f },
                            label = { Text(com.manhwatracker.app.data.LibraryFilter.label(f)) }
                        )
                    }
                }
                Text("Listas", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    lists.forEach { l ->
                        FilterChip(
                            selected = listFilter == l.id,
                            onClick = { listFilter = if (listFilter == l.id) null else l.id },
                            label = { Text(l.name) }
                        )
                    }
                    AssistChip(onClick = { newList = true }, label = { Text("＋ Nueva") })
                }
                if (activeList != null) {
                    Row {
                        TextButton(onClick = { renaming = true }) { Text("Renombrar “${activeList.name}”") }
                        TextButton(onClick = { deleting = true }) { Text("Eliminar lista") }
                    }
                }
                if (genreCounts.isNotEmpty()) {
                    Text("Géneros", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        genreCounts.forEach { (g, n) ->
                            FilterChip(
                                selected = genreFilter == g,
                                onClick = { genreFilter = if (genreFilter == g) null else g },
                                label = { Text("${Genres.label(g)} ($n)") }
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { listFilter = null; genreFilter = null; extraFilter = null }) { Text("Quitar filtros") }
                    TextButton(onClick = { showFilters = false }) { Text("Listo") }
                }
            }
        }
    }

    if (newList) {
        NameDialog("Nueva lista", "", "Crear", { newList = false }) { name ->
            vm.createList(name)
            newList = false
        }
    }
    if (renaming && activeList != null) {
        NameDialog("Renombrar lista", activeList.name, "Guardar", { renaming = false }) { name ->
            vm.renameList(activeList.id, name)
            renaming = false
        }
    }
    if (deleting && activeList != null) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("¿Eliminar la lista?") },
            text = { Text("Se borrará “${activeList.name}”. Tus manhwas no se tocan.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteList(activeList.id)
                    deleting = false
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancelar") } }
        )
    }
}

/** Pide un nombre (para crear o renombrar una lista). */
@Composable
fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Nombre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onConfirm(text) }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun HeroStat(value: String, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
    }
}

@Composable
fun ManhwaCard(
    m: Manhwa,
    onClick: () -> Unit,
    onCoverMissing: () -> Unit
) {
    LaunchedEffect(m.id, m.coverUrl) {
        if (m.coverUrl.isNullOrBlank()) onCoverMissing()
    }

    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(m, onCoverMissing, Modifier.width(CoverStyle.listWidthDp(ThemeState.coverSize).dp).height(CoverStyle.listHeightDp(ThemeState.coverSize).dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    m.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(statusColor(m.status))
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(Status.label(m.status), style = MaterialTheme.typography.labelMedium)
                    val unread = unreadOf(m)
                    if (unread > 0) {
                        Spacer(Modifier.width(10.dp))
                        Text("+$unread " + tr("sin leer"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    if (m.rating > 0) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "★ ${m.rating}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ratingColor(m.rating)
                        )
                    }
                }
                val progress = if (m.totalChapters > 0)
                    "Cap. ${fmt(m.lastChapter)} de ${m.totalChapters}"
                else
                    "Cap. ${fmt(m.lastChapter)}"
                Text(progress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (m.totalChapters > 0) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (m.lastChapter / m.totalChapters).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                        color = statusColor(m.status),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }
}

/** Tarjeta de la vista en cuadrícula: portada grande con el título encima y el progreso abajo. */
@Composable
fun ManhwaGridCard(
    m: Manhwa,
    onClick: () -> Unit,
    onCoverMissing: () -> Unit
) {
    LaunchedEffect(m.id, m.coverUrl) {
        if (m.coverUrl.isNullOrBlank()) onCoverMissing()
    }

    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box {
            Cover(m, onCoverMissing, Modifier.fillMaxWidth().aspectRatio(2f / 3f))

            // Degradado oscuro para que el texto se lea sobre cualquier portada.
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0.45f to Color.Transparent,
                            1f to Color(0xE6000000)
                        )
                    )
            )

            if (m.rating > 0) {
                Text(
                    "★ ${m.rating}",
                    color = ratingColor(m.rating),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            val unread = unreadOf(m)
            if (unread > 0) {
                Text(
                    "+$unread",
                    color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 24.dp, top = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(10.dp)
                    .semantics { contentDescription = tr(Status.label(m.status)) }
                    .clip(RoundedCornerShape(50))
                    .background(statusColor(m.status))
            )

            Row(
                Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        m.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Cap. ${fmt(m.lastChapter)}" + if (m.totalChapters > 0) " / ${m.totalChapters}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

/** ¿Hay que difuminar la carátula de este manhwa? Si lo marcaste +18 a mano, siempre; si no, según el filtro general. */
@Composable
fun shouldBlur(m: Manhwa): Boolean =
    CoverStyle.shouldBlur(ThemeState.blurAdult, m.genres, ThemeState.adultMarks[m.titleKey], ThemeState.blurEcchi)

/** Capítulos sin leer de un manhwa (según lo último que vio la app en su fuente); 0 si no se sabe. */
@Composable
private fun unreadOf(m: Manhwa): Int {
    val c = LocalContext.current
    return remember(m.title, m.lastChapter, m.status) { com.manhwatracker.app.ext.UpdateChecker.unreadFor(c, m.title, m.lastChapter, m.status) }
}

@Composable
fun Cover(m: Manhwa, onError: () -> Unit, modifier: Modifier) {
    val blurred = shouldBlur(m)
    val strong = blurred && android.os.Build.VERSION.SDK_INT >= 31
    // Si el manhwa está descargado, su portada guardada se usa primero (carga al instante y funciona sin internet).
    val appCtx = LocalContext.current
    val local by androidx.compose.runtime.produceState<java.io.File?>(null, m.title, com.manhwatracker.app.ext.OfflineDownloads.version) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.manhwatracker.app.ext.OfflineStore.coverForTitle(appCtx, m.title) }
    }
    val model: Any? = local ?: m.coverUrl?.takeIf { it.isNotBlank() }
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .then(Modifier),
        contentAlignment = Alignment.Center
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceVariant) {}
        if (model != null) {
            if (blurred && !strong) {
                // Android 11 o menos: no hay desenfoque nativo; se carga la imagen minúscula y se estira (mosaico).
                AsyncImage(
                    model = coil.request.ImageRequest.Builder(LocalContext.current)
                        .data(model).size(8, 12).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
                    onError = { onError() },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = model,
                    contentDescription = if (blurred) null else m.title,
                    contentScale = ContentScale.Crop,
                    onError = { onError() },
                    modifier = Modifier.fillMaxSize().then(
                        if (strong) Modifier.blur(28.dp) else Modifier
                    )
                )
            }
        }
        if (blurred) {
            Text(
                "+18",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x99000000))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

// ---------------------------------------------------------------- Detalle

@Composable
private fun HeroPill(text: String, color: Color) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/**
 * Detalle de un manhwa: progreso, estado, tu nota y comentario, y las palabras que guardaste de él.
 * [onReviewWords] abre el repaso solo con las palabras de este manhwa (recibe su titleKey y su título).
 */
@Composable
fun DetailScreen(
    vm: MainViewModel,
    id: Long,
    onClose: () -> Unit,
    onReviewWords: (titleKey: String, title: String) -> Unit
) {
    val flow = remember(id) { vm.observe(id) }
    val m by flow.collectAsState(initial = null)
    val allWords by vm.words.collectAsState()
    val allManhwas by vm.items.collectAsState()
    val all = allManhwas
    val allLists by vm.lists.collectAsState()
    val allEntries by vm.entries.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val item = m

    // Si se borró (o no existe), volvemos a la lista.
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(item) {
        if (item != null) seen = true
        else if (seen) onClose()
    }
    if (item == null) return

    var chapterText by remember(item.id) { mutableStateOf(fmt(item.lastChapter)) }
    var totalText by remember(item.id) { mutableStateOf(if (item.totalChapters > 0) item.totalChapters.toString() else "") }
    var status by remember(item.id) { mutableStateOf(item.status) }
    var rating by remember(item.id) { mutableStateOf(item.rating) }
    var review by remember(item.id) { mutableStateOf(item.review.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var addingWord by remember { mutableStateOf(false) }
    var newListHere by remember { mutableStateOf(false) }
    var similar by remember(item.id) { mutableStateOf<List<AniList.Similar>?>(null) }
    var loadingSimilar by remember(item.id) { mutableStateOf(false) }
    var similarError by remember(item.id) { mutableStateOf<String?>(null) }

    // Las palabras de este manhwa: se comparan los títulos sin mayúsculas ni símbolos.
    val mine = remember(allWords, item.titleKey) {
        allWords.filter { w -> w.manhwaTitle?.let { titleKeyOf(it) } == item.titleKey }
    }
    val pending = mine.count { !it.learned }

    /** Guarda lo que hay escrito en la pantalla. */
    fun saveEdits() {
        val chapter = chapterText.replace(',', '.').toDoubleOrNull() ?: item.lastChapter
        val total = totalText.toIntOrNull() ?: 0
        vm.saveDetail(
            item,
            item.copy(
                lastChapter = chapter,
                totalChapters = total,
                status = status,
                rating = rating,
                review = review.trim().ifEmpty { null }
            )
        )
    }

    val chapterNow = chapterText.replace(',', '.').toDoubleOrNull() ?: item.lastChapter
    val totalNow = totalText.toIntOrNull() ?: 0
    fun setChapter(v: Double) { chapterText = fmt(maxOf(0.0, v)) }

    var menu by remember { mutableStateOf(false) }
    val isAdultNow = CoverStyle.isAdult(item.genres, ThemeState.adultMarks[item.titleKey], ThemeState.blurEcchi)
    val genreList = Genres.parse(item.genres)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // ---- Cabecera: portada pequeña, título y un menú ⋮ con lo secundario
        Box(Modifier.fillMaxWidth().background(brandBrush()).padding(start = 16.dp, top = 12.dp, bottom = 14.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Cover(
                    item, { vm.coverFallback(item) },
                    Modifier.width(84.dp).height(120.dp).clip(RoundedCornerShape(14.dp))
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeroPill(Status.label(status), statusColor(status))
                        HeroPill(Types.label(item.type), Color(0x33FFFFFF))
                        if (rating > 0) HeroPill("★ $rating", ratingColor(rating).copy(alpha = 0.9f))
                        if (isAdultNow) HeroPill("+18", Color(0x55000000))
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Text("⋮", color = Color.White, fontSize = 22.sp) }
                    androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Buscar otra portada") },
                            onClick = { menu = false; vm.coverFallback(item, force = true) }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(if (isAdultNow) "Quitar marca +18" else "Marcar como +18") },
                            onClick = { menu = false; ThemeState.setAdultMark(context, item.titleKey, !isAdultNow) }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Eliminar de mi lista", color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; confirmDelete = true }
                        )
                    }
                }
            }
        }

        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {

        // ---- Progreso: capítulo y total en una sola fila
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = chapterText,
                        onValueChange = { chapterText = it },
                        label = { Text("Capítulo") },
                        textStyle = LocalTextStyle.current.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Text("de", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = totalText,
                        onValueChange = { totalText = it.filter { c -> c.isDigit() } },
                        label = { Text("Total") },
                        textStyle = LocalTextStyle.current.copy(fontSize = 20.sp, textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (totalNow > 0) {
                    val frac = (chapterNow / totalNow).toFloat().coerceIn(0f, 1f)
                    val left = maxOf(0, (totalNow - chapterNow).toInt())
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        if (left == 1) "${(frac * 100).toInt()}% · falta 1 capítulo" else "${(frac * 100).toInt()}% · faltan $left capítulos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { context.startActivity(ExploreActivity.continueIntent(context, item.title, chapterNow)) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("▶  Continuar leyendo", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // ---- Estado y tipo, siempre a la vista
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Estado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Status.all.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(Status.label(st)) },
                            leadingIcon = { Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(statusColor(st))) }
                        )
                    }
                }
                Text("Tipo", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Types.all.forEach { t ->
                        FilterChip(selected = item.type == t, onClick = { vm.setType(item, t) }, label = { Text(Types.label(t)) })
                    }
                }
            }
        }

        // ---- Secciones plegadas: se abren al tocarlas
        CollapsibleCard(
            "Mi opinión",
            (if (rating > 0) "★ $rating / 10" else "Sin calificar") + if (review.isNotBlank()) " · con comentario" else ""
        ) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..10).forEach { n ->
                    FilterChip(
                        selected = rating == n,
                        // Tocar la nota elegida otra vez la quita.
                        onClick = { rating = if (rating == n) 0 else n },
                        label = { Text("$n") }
                    )
                }
            }
            OutlinedTextField(
                value = review,
                onValueChange = { review = it },
                label = { Text("Mi comentario (opcional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }

        val listsIn = allLists.count { l -> allEntries.any { it.listId == l.id && it.titleKey == item.titleKey } }
        CollapsibleCard(
            "Géneros y listas",
            (if (genreList.isNotEmpty()) genreList.take(3).joinToString(", ") { Genres.label(it) } else "Sin géneros") +
                " · en $listsIn " + (if (listsIn == 1) "lista" else "listas")
        ) {
            if (genreList.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    genreList.forEach { g -> AssistChip(onClick = {}, label = { Text(Genres.label(g)) }) }
                }
            }
            Text("Mis listas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                allLists.forEach { l ->
                    val inIt = allEntries.any { it.listId == l.id && it.titleKey == item.titleKey }
                    FilterChip(selected = inIt, onClick = { vm.toggleInList(l.id, item.titleKey, !inIt) }, label = { Text(l.name) })
                }
                AssistChip(onClick = { newListHere = true }, label = { Text("＋ Nueva lista") })
            }
        }

        CollapsibleCard("Reseñas de AniList", "Lo que opina la gente") {
            ReviewsSection(resetKey = item.id) { vm.loadReviews(item) }
        }

        CollapsibleCard("Parecidos", "Otros manhwas que te pueden gustar") {
            val sims = similar
            when {
                loadingSimilar -> Text("Buscando…", style = MaterialTheme.typography.bodySmall)
                sims == null -> {
                    OutlinedButton(
                        onClick = {
                            loadingSimilar = true
                            similarError = null
                            scope.launch {
                                val result = vm.loadSimilar(item)
                                if (result == null) similarError = "No pude conectar con AniList. Revisa tu internet."
                                else similar = result
                                loadingSimilar = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Ver manhwas parecidos") }
                    similarError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
                sims.isEmpty() -> Text("AniList no tiene recomendaciones para este título.", style = MaterialTheme.typography.bodySmall)
                else -> Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    sims.forEach { s ->
                        val have = all.any { it.titleKey == titleKeyOf(s.title) }
                        Column(Modifier.width(110.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                Modifier.width(110.dp).height(160.dp).clip(RoundedCornerShape(14.dp))
                            ) {
                                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceVariant) {}
                                if (!s.cover.isNullOrBlank()) {
                                    AsyncImage(
                                        model = s.cover,
                                        contentDescription = s.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                s.score?.let {
                                    Text(
                                        "★ ${it / 10.0}",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0xCC000000))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(s.title, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (have) {
                                Text("✓ Ya lo tienes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            } else {
                                TextButton(onClick = { vm.addPlanned(s.title, s.cover) }) { Text("＋ Pendiente") }
                            }
                        }
                    }
                }
            }
        }

        if (Features.study) {
            CollapsibleCard(
                "Palabras de este manhwa (${mine.size})",
                if (mine.isEmpty()) "Ninguna guardada" else if (pending > 0) "$pending por aprender" else "Todas aprendidas"
            ) {
            Button(onClick = { addingWord = true }, modifier = Modifier.fillMaxWidth()) {
                Text("＋ Guardar una palabra de este manhwa")
            }
            if (mine.isEmpty()) {
                Text(
                    "Aún no guardaste palabras de este manhwa. En Estudio, al guardar una palabra, elige este título.",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                mine.forEach { w ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            w.text + (w.translation?.let { " — $it" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (w.learned) {
                            Text("✓", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        saveEdits()
                        onReviewWords(item.titleKey, item.title)
                    },
                    enabled = pending > 0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (pending > 0) "Repasar solo estas ($pending)" else "Ya aprendiste todas estas")
                }
            }
            }
        }

        Button(
            onClick = {
                saveEdits()
                onClose()
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp)
        ) { Text("Guardar") }
        }
    }

    if (newListHere) {
        NameDialog("Nueva lista", "", "Crear y agregar", { newListHere = false }) { name ->
            vm.createList(name, addKey = item.titleKey)
            newListHere = false
        }
    }

    if (addingWord) {
        AddWordDialog(
            manhwas = allManhwas,
            initialManhwa = item.title,
            initialChapter = if (item.lastChapter > 0) fmt(item.lastChapter) else "",
            onDismiss = { addingWord = false },
            onConfirm = { text, manhwa, chapter, note ->
                vm.addWord(text, manhwa, chapter, note)
                addingWord = false
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar?") },
            text = { Text("Se quitará “${item.title}” de tu lista y, al sincronizar, también de tus otros dispositivos. Justo después podrás deshacerlo.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(item)
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") }
            }
        )
    }
}

/** Tarjeta que se pliega: muestra el título y un resumen de una línea; al tocarla se abre el contenido. */
@Composable
private fun CollapsibleCard(title: String, summary: String? = null, startOpen: Boolean = false, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    var open by remember(title) { mutableStateOf(startOpen) }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (!open && summary != null) {
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(if (open) "▲" else "▼", color = MaterialTheme.colorScheme.outline)
            }
            if (open) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
        }
    }
}

// ---------------------------------------------------------------- Agregar a mano

@Composable
fun AddDialog(onDismiss: () -> Unit, onConfirm: (String, Double, Int) -> Unit) {
    var title by remember { mutableStateOf("") }
    var chapter by remember { mutableStateOf("") }
    var total by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar manhwa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text("Capítulo actual") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = total,
                    onValueChange = { total = it.filter { c -> c.isDigit() } },
                    label = { Text("Total (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("La portada se busca sola en AniList.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    onConfirm(
                        title,
                        chapter.replace(',', '.').toDoubleOrNull() ?: 0.0,
                        total.toIntOrNull() ?: 0
                    )
                }
            ) { Text("Agregar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
