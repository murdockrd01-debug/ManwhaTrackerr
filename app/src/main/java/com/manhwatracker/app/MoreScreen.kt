package com.manhwatracker.app

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import com.manhwatracker.app.data.CoverStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pantalla "Más": accesos a las secciones secundarias y a las copias de seguridad. */
@Composable
fun MoreScreen(
    onRatings: () -> Unit,
    onSync: () -> Unit,
    onLook: () -> Unit,
    onIcons: () -> Unit,
    onDiscover: () -> Unit,
    onSettings: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onRestore: () -> Unit
) {
    var manual by remember { mutableStateOf(false) }
    var support by remember { mutableStateOf(false) }
    val moreCtx = LocalContext.current
    fun openLink(url: String) {
        runCatching { moreCtx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
            .onFailure { android.widget.Toast.makeText(moreCtx, tr("No se pudo abrir el enlace"), android.widget.Toast.LENGTH_SHORT).show() }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MoreGroup(null) {
            if (Features.study) MoreRow("💡", "Descubrir", "Recomendaciones y tendencias", onDiscover)
            MoreRow("🧩", "Fuentes", "Repositorios y extensiones para leer") { SourcesActivity.open(moreCtx) }
            MoreRow("⭐", "Calificaciones", "Tu ranking, favoritos y promedio", onRatings)
        }
        MoreGroup("Datos") {
            MoreRow("🔄", "Sincronización y copias", "Importar copias, AniList, guardar tus datos", onSync)
            MoreRow("📦", "Copias manuales", "Importar, exportar o restaurar un archivo") { manual = true }
        }
        MoreGroup("Personalizar") {
            MoreRow("🎨", "Apariencia", "Colores, modo claro u oscuro", onLook)
            MoreRow("🖼️", "Icono de la app", "Elige entre 6 diseños", onIcons)
        }
        MoreGroup("App") {
            MoreRow("⚙️", "Ajustes", "Estudio de inglés, idioma, actualizaciones, ayuda", onSettings)
            MoreRow("☕", "Apoyar el proyecto", "Donación voluntaria, si te gusta Lectoon") { support = true }
        }
    }
    if (support) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { support = false },
            title = { Text("Apoyar el proyecto") },
            text = {
                Column {
                    Text("Lectoon es gratis. Si te sirve y quieres ayudar a seguir mejorándola, puedes dejar una donación voluntaria. ¡Gracias!", style = MaterialTheme.typography.bodyMedium)
                    MoreRow("☕", "Ko-fi", "ko-fi.com/lectoon") { support = false; openLink(com.manhwatracker.app.data.Support.KOFI) }
                    MoreRow("💙", "PayPal", "paypal.me/lectoon") { support = false; openLink(com.manhwatracker.app.data.Support.PAYPAL) }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { support = false }) { Text("Cerrar") } }
        )
    }
    if (manual) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { manual = false },
            title = { Text("Copias manuales") },
            text = {
                Column {
                    MoreRow("📥", "Importar copia de otra app", "Komikku, Mihon, Tachiyomi (.tachibk)") { manual = false; onImport() }
                    MoreRow("📤", "Exportar mi copia", "Guarda manhwas, palabras y notas") { manual = false; onExport() }
                    MoreRow("♻️", "Restaurar mi copia", "Recupera un archivo .json") { manual = false; onRestore() }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { manual = false }) { Text("Cerrar") } }
        )
    }
}

/** Un grupo de filas dentro de una sola tarjeta, con un título pequeño opcional. */
@Composable
private fun MoreGroup(label: String?, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp))
        }
        Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(content = content)
        }
    }
}

@Composable
private fun MoreRow(icon: String, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(brandBrush()),
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 18.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("›", fontSize = 24.sp, color = MaterialTheme.colorScheme.outline)
    }
}

/** Elegir paleta de colores y modo claro / oscuro. Los cambios se ven al instante. */
@Composable
fun AppearanceScreen() {
    val context = LocalContext.current

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Paleta de colores", style = MaterialTheme.typography.titleMedium)

        val options = Palettes.all.map { it.id to it.label } +
            listOf(Palettes.CUSTOM to "Personalizada") +
            (if (Build.VERSION.SDK_INT >= 31) listOf(Palettes.DYNAMIC to "Colores del teléfono") else emptyList())

        options.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (id, label) ->
                    Swatch(id, label, Modifier.weight(1f)) {
                        ThemeState.palette = id
                        ThemeState.save(context)
                    }
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        if (ThemeState.palette == Palettes.CUSTOM) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Tu combinación", style = MaterialTheme.typography.titleSmall)
                    Text("Color principal", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = ThemeState.customHue,
                        onValueChange = { ThemeState.customHue = it },
                        onValueChangeFinished = { ThemeState.save(context) },
                        valueRange = 0f..360f
                    )
                    Text("Color de acento", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = ThemeState.customAccent,
                        onValueChange = { ThemeState.customAccent = it },
                        onValueChangeFinished = { ThemeState.save(context) },
                        valueRange = 0f..360f
                    )
                }
            }
        }

        Text("Modo", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("SYSTEM" to "Automático", "LIGHT" to "Claro", "DARK" to "Oscuro").forEach { (id, label) ->
                FilterChip(
                    selected = ThemeState.mode == id,
                    onClick = {
                        ThemeState.mode = id
                        ThemeState.save(context)
                    },
                    label = { Text(label) }
                )
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Negro puro (AMOLED)", style = MaterialTheme.typography.titleSmall)
                Text(
                    "En modo oscuro usa fondo negro. Ahorra batería en pantallas OLED.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = ThemeState.amoled,
                onCheckedChange = {
                    ThemeState.amoled = it
                    ThemeState.save(context)
                }
            )
        }

        Text("Carátulas", style = MaterialTheme.typography.titleMedium)
        Text(
            "Tamaño en tu pantalla principal (cuadrícula y lista).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CoverStyle.sizes.forEach { (id, label) ->
                FilterChip(
                    selected = ThemeState.coverSize == id,
                    onClick = { ThemeState.coverSize = id; ThemeState.saveCovers(context) },
                    label = { Text(label) }
                )
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Difuminar carátulas +18", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Desactivado por defecto. Difumina las carátulas de los manhwas +18 (género Hentai). En la ficha de cada uno puedes marcarlo o quitarle la marca a mano. En Android 11 o menos se ve como mosaico.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = ThemeState.blurAdult,
                onCheckedChange = { ThemeState.blurAdult = it; ThemeState.saveCovers(context) }
            )
        }
        if (ThemeState.blurAdult) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Incluir también Ecchi", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Difumina además los de género Ecchi (menos explícito).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = ThemeState.blurEcchi,
                    onCheckedChange = { ThemeState.blurEcchi = it; ThemeState.saveCovers(context) }
                )
            }
        }
    }
}

/** Un círculo de color con su nombre debajo; el elegido lleva un aro. */
@Composable
private fun Swatch(id: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    val selected = ThemeState.palette == id
    val colors: List<Color> = if (id == Palettes.DYNAMIC) {
        listOf(Color(0xFF8AB4F8), Color(0xFFF28B82), Color(0xFFFDD663))
    } else {
        val p = Palettes.resolve(id)
        listOf(
            Color.hsv(p.hue, 0.7f * p.sat, 0.85f),
            Color.hsv(p.accentHue, 0.8f * p.sat, 0.9f)
        )
    }
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier
                .size(50.dp)
                .clip(CircleShape)
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape
                )
                .padding(4.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(colors)),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Vista previa redonda de un icono, con su nombre debajo. */
@Composable
private fun IconChoice(o: AppIcons.Option, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape
                )
                .padding(4.dp)
                .clip(CircleShape)
        ) {
            // El sistema recorta los iconos adaptables; aquí se acerca un poco para que se vea igual.
            Image(painterResource(o.bg), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
            Image(painterResource(o.fg), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
        }
        Text(
            o.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Primera pantalla al instalar: elegir si quiere solo tracker o también estudio de inglés. */
@Composable
fun WelcomeScreen(onChoose: (study: Boolean) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(brandBrush())
                .padding(horizontal = 24.dp, vertical = 48.dp)
        ) {
            Column {
                Text("Bienvenido", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Lectoon es tu lector de manga y manhwa. ¿Cómo quieres usarlo?",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChoiceCard(
                "📚", "Solo tracker",
                "Tu biblioteca con portadas, progreso, notas, listas y recomendaciones. Sin nada de estudio."
            ) { onChoose(false) }
            ChoiceCard(
                "🔤", "Tracker + estudio de inglés",
                "Además guarda palabras de los diálogos, con traducción y definiciones, repásalas con tarjetas y sigue tu racha."
            ) { onChoose(true) }
            Text(
                "Puedes cambiarlo cuando quieras en Más.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChoiceCard(icon: String, title: String, text: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 30.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Elegir el icono de la app (pantalla aparte para no tocarlo sin querer al cambiar colores). */
@Composable
fun IconScreen() {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        var currentIcon by remember { mutableStateOf(AppIcons.current(context)) }
        // Resultado del último cambio: se queda en pantalla (null = todavía no se cambió nada; true/false = lo que dijo Android).
        var applied by remember { mutableStateOf<Boolean?>(null) }
        AppIcons.all.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { o ->
                    IconChoice(o, o.id == currentIcon.id, Modifier.weight(1f)) {
                        val ok = runCatching { AppIcons.set(context, o); AppIcons.isApplied(context, o) }.getOrDefault(false)
                        currentIcon = o
                        applied = ok
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        applied?.let { ok ->
            Card(Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = if (ok) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
            )) {
                Text(
                    if (ok) "✓ Android confirmó el cambio a «${currentIcon.label}». Si no lo ves en la pantalla de inicio, es que tu teléfono tarda en actualizar los iconos: reinícialo."
                    else "✗ Android no aplicó el cambio de icono en este teléfono.",
                    modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Text(
            "Al cambiarlo, la pantalla de inicio puede tardar unos segundos en mostrar el nuevo icono. " +
                "Si el acceso directo desaparece, búscalo en la lista de apps y vuelve a colocarlo.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

    }
}
