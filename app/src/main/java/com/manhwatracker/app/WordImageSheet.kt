package com.manhwatracker.app

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.manhwatracker.app.data.ImageRules
import com.manhwatracker.app.data.Word
import com.manhwatracker.app.data.WordImages
import kotlinx.coroutines.launch

/** La imagen de la tarjeta, si tiene (no ocupa espacio si no hay). */
@Composable
internal fun CardImage(w: Word, modifier: Modifier = Modifier, maxHeight: Dp = 180.dp) {
    val ctx = LocalContext.current
    val f = remember(w.image) { WordImages.file(ctx, w.image) }
    if (f != null) AsyncImage(
        model = f, contentDescription = null, contentScale = ContentScale.Fit,
        modifier = modifier.fillMaxWidth().heightIn(max = maxHeight).clip(RoundedCornerShape(12.dp))
    )
}

@Composable
private fun Thumb(url: String, onClick: () -> Unit, modifier: Modifier) {
    val bmp by produceState<android.graphics.Bitmap?>(null, url) { value = WordImages.thumb(url) }
    Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        else CircularProgressIndicator(Modifier.padding(24.dp))
    }
}

/** Elegir, cambiar o quitar la imagen de una palabra: sugerencias de internet o una foto de tu galería. */
@Composable
internal fun WordImageDialog(w: Word, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(ImageRules.cleanQuery(w.text)) }
    var results by remember { mutableStateOf<List<WordImages.Candidate>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var offline by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var gen by remember { mutableIntStateOf(0) }

    LaunchedEffect(gen) {
        loading = true
        val r = WordImages.search(query)
        offline = r == null
        results = r.orEmpty()
        loading = false
    }

    fun fail() = Toast.makeText(ctx, tr("No se pudo guardar la imagen"), Toast.LENGTH_SHORT).show()

    fun use(save: suspend () -> String?) {
        if (busy) return
        busy = true
        scope.launch {
            val name = save()
            if (name != null) { WordImages.attach(ctx, w.id, name); onDismiss() } else { fail(); busy = false }
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) use { WordImages.saveFromUri(ctx, uri, "mine") }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Imagen de la tarjeta") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (w.image != null) {
                    CardImage(w, maxHeight = 140.dp)
                    TextButton(onClick = { scope.launch { WordImages.attach(ctx, w.id, null); onDismiss() } }, enabled = !busy) { Text("Quitar la imagen") }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text("Buscar imagen (en inglés)") },
                    trailingIcon = { TextButton(onClick = { gen++ }) { Text("Buscar") } },
                    modifier = Modifier.fillMaxWidth()
                )
                when {
                    loading -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    offline -> Text("No se pudo buscar. Revisa tu conexión.", style = MaterialTheme.typography.bodySmall)
                    results.isEmpty() -> Text(
                        "No encontré imágenes para eso. Funciona mejor con cosas concretas (espada, castillo, dragón…). Prueba con otra palabra en inglés o elige una foto de tu galería.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    else -> {
                        Text("Toca la que mejor la represente:", style = MaterialTheme.typography.labelMedium)
                        results.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { c -> Thumb(c.thumbUrl, { use { WordImages.saveFromUrl(ctx, c.thumbUrl, "web") } }, Modifier.weight(1f)) }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { pick.launch("image/*") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("🖼 Elegir de mi galería") }
                if (busy) Text("Guardando…", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cerrar") } }
    )
}
