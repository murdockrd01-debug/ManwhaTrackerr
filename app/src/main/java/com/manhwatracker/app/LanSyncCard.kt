package com.manhwatracker.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manhwatracker.app.data.LanAddress
import com.manhwatracker.app.data.FoundDevice
import com.manhwatracker.app.data.LanCrypto
import com.manhwatracker.app.data.LanDiscovery
import com.manhwatracker.app.data.LanQr
import com.manhwatracker.app.data.LanSync
import com.manhwatracker.app.data.Prefs
import kotlinx.coroutines.Job
import android.widget.Toast
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch

private enum class LanMode { NONE, HOST, CONNECT }

/** Texto (en español) para cada resultado de la sincronización por wifi. */
internal fun lanOutcomeText(o: LanSync.Outcome): String = when (o) {
    is LanSync.Outcome.Ok -> {
        val r = o.result
        val changes = r.manhwasAdded + r.manhwasUpdated + r.wordsAdded + r.wordsUpdated
        val removed = r.manhwasDeleted + r.wordsDeleted
        if (changes == 0 && removed == 0) "✓ Listo: los dos dispositivos ya estaban iguales."
        else "✓ Sincronizado: ${r.manhwasAdded + r.manhwasUpdated} manhwas y ${r.wordsAdded + r.wordsUpdated} palabras nuevas o actualizadas aquí." +
            (if (removed > 0) " Se quitaron $removed elementos que borraste en el otro dispositivo (puedes recuperarlos en la tarjeta de sincronización de nube)." else "")
    }
    LanSync.Outcome.WrongCode -> "El código no coincide. Revisa los 6 números en el otro dispositivo."
    LanSync.Outcome.TooManyTries -> "Demasiados intentos con un código equivocado. Empieza de nuevo."
    LanSync.Outcome.Unreachable -> "No pude conectarme. Revisa que los dos estén en la misma wifi, que la dirección sea la correcta y que el otro siga mostrando el código."
    LanSync.Outcome.Timeout -> "Se acabó el tiempo de espera. Inténtalo otra vez."
    LanSync.Outcome.Cancelled -> "Cancelado."
    is LanSync.Outcome.Error -> o.message
}

/** Prueba cada dirección en orden y se queda con el primer resultado que no sea "no pude conectarme". */
private suspend fun connectAny(ctx: android.content.Context, hosts: List<String>, pin: String): LanSync.Outcome {
    var last: LanSync.Outcome = LanSync.Outcome.Unreachable
    for (h in hosts) {
        last = LanSync.connect(ctx, h, pin)
        if (last !is LanSync.Outcome.Unreachable) return last
    }
    return last
}

/** Sincroniza dos dispositivos por la misma wifi, sin nube: uno muestra un código y el otro se conecta con él. */
@Composable
fun LanSyncCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var mode by remember { mutableStateOf(LanMode.NONE) }
    var pin by remember { mutableStateOf("") }
    var addresses by remember { mutableStateOf(emptyList<String>()) }
    var address by remember { mutableStateOf(Prefs.lanAddress(ctx)) }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var nearby by remember { mutableStateOf(emptyList<FoundDevice>()) }
    val discovery = remember { LanDiscovery(ctx) }

    // Anunciar al mostrar el código y buscar al conectar; siempre se detiene al cambiar de modo o salir.
    DisposableEffect(mode) {
        nearby = emptyList()
        when (mode) {
            LanMode.HOST -> discovery.advertise()
            LanMode.CONNECT -> discovery.startSearch { list -> view.post { nearby = list } }
            LanMode.NONE -> {}
        }
        onDispose { discovery.stopAll() }
    }

    // Mientras se espera o se conecta, la pantalla no se apaga; al salir se cancela todo.
    DisposableEffect(mode, busy) {
        view.keepScreenOn = mode == LanMode.HOST || busy
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sincronizar por wifi (sin nube)", style = MaterialTheme.typography.titleMedium)
            Text(
                "Para dos dispositivos que estén juntos en la misma wifi. En uno toca \"Mostrar código\"; en el otro, \"Conectar\" " +
                    "y elige el dispositivo que aparece (o escribe la dirección) y el código. Los datos viajan cifrados con ese código y se mezclan " +
                    "igual que en la sincronización por nube (gana el capítulo más avanzado y no se borra nada). " +
                    "Los dos deben tener esta pantalla abierta.",
                style = MaterialTheme.typography.bodySmall
            )

            when (mode) {
                LanMode.NONE -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        result = null
                        pin = LanCrypto.newPin()
                        addresses = LanSync.localAddresses()
                        mode = LanMode.HOST
                        job = scope.launch {
                            val o = LanSync.host(ctx, pin)
                            result = lanOutcomeText(o)
                            mode = LanMode.NONE
                        }
                    }) { Text("Mostrar código") }
                    OutlinedButton(onClick = { result = null; mode = LanMode.CONNECT }) { Text("Conectar") }
                }

                LanMode.HOST -> {
                    Text("Código", style = MaterialTheme.typography.labelMedium)
                    Text(pin.chunked(3).joinToString(" "), fontSize = 36.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(
                        if (addresses.isEmpty()) "No encontré la dirección de este dispositivo. ¿Estás conectado a una wifi?"
                        else "Dirección: " + addresses.joinToString("  ·  "),
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium
                    )
                    val qr = remember(pin, addresses) { if (addresses.isEmpty()) null else qrBitmap(LanQr.encode(addresses, pin)) }
                    if (qr != null) {
                        Text("O escanea este QR desde el otro dispositivo (Conectar → Escanear QR):", style = MaterialTheme.typography.bodySmall)
                        Image(bitmap = qr.asImageBitmap(), contentDescription = "Código QR", modifier = Modifier.size(200.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.padding(2.dp), strokeWidth = 2.dp)
                        Text("Esperando al otro dispositivo (hasta 3 minutos)…", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { job?.cancel() }) { Text("Cancelar") }
                }

                LanMode.CONNECT -> {
                    OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                        val opts = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
                        GmsBarcodeScanning.getClient(ctx, opts).startScan()
                            .addOnSuccessListener { bc ->
                                val data = LanQr.parse(bc.rawValue)
                                if (data == null) {
                                    Toast.makeText(ctx, tr("Ese QR no es de Lectoon."), Toast.LENGTH_LONG).show()
                                } else {
                                    address = data.hosts.first(); code = data.pin
                                    busy = true; result = null
                                    job = scope.launch {
                                        val o = connectAny(ctx, data.hosts, data.pin)
                                        result = lanOutcomeText(o)
                                        busy = false
                                        if (o is LanSync.Outcome.Ok) mode = LanMode.NONE
                                    }
                                }
                            }
                            .addOnFailureListener {
                                Toast.makeText(ctx, tr("No se pudo abrir el escáner. Escribe la dirección y el código a mano."), Toast.LENGTH_LONG).show()
                            }
                    }) { Text("📷 Escanear QR") }
                    if (nearby.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(Modifier.padding(2.dp), strokeWidth = 2.dp)
                            Text(
                                "Buscando dispositivos que estén mostrando su código… Si no aparece, escribe la dirección a mano.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        Text("Encontrados (toca para elegir):", style = MaterialTheme.typography.labelMedium)
                        nearby.forEach { d ->
                            OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = { address = d.address }) {
                                Text(d.name + "  ·  " + d.address)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = address, onValueChange = { address = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        label = { Text("Dirección del otro dispositivo") }, placeholder = { Text("192.168.1.20") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), enabled = !busy
                    )
                    OutlinedTextField(
                        value = code, onValueChange = { code = it.filter { c -> c.isDigit() }.take(LanCrypto.PIN_DIGITS) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(), label = { Text("Código de 6 números") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), enabled = !busy
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(enabled = !busy && address.isNotBlank() && LanCrypto.isValidPin(code), onClick = {
                            busy = true; result = null
                            Prefs.setLanAddress(ctx, address.trim())
                            job = scope.launch {
                                val o = LanSync.connect(ctx, address, code)
                                result = lanOutcomeText(o)
                                busy = false
                                if (o is LanSync.Outcome.Ok) mode = LanMode.NONE
                            }
                        }) { Text("Sincronizar") }
                        if (busy) CircularProgressIndicator(Modifier.padding(2.dp), strokeWidth = 2.dp)
                        TextButton(enabled = !busy, onClick = { mode = LanMode.NONE }) { Text("Cancelar") }
                    }
                    Text("Puerto: ${LanAddress.PORT} (se usa solo; no hace falta escribirlo)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            result?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
        }
    }
}
