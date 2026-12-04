package com.manhwatracker.app.data

import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow

/** Estado de la descarga de la actualización de la app (vive fuera de las pantallas: sigue aunque salgas). */
sealed class UpdateStatus {
    object Idle : UpdateStatus()
    /** [progress] va de 0 a 1, o -1 si no se sabe el tamaño. */
    class Downloading(val progress: Float) : UpdateStatus()
    class Ready(val file: File) : UpdateStatus()
    object Failed : UpdateStatus()
}

object UpdateState {
    val status = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)

    /** Texto de avance, p. ej. "Descargando… 37%". */
    fun label(progress: Float): String =
        if (progress < 0f) "Descargando…" else "Descargando… ${percent(progress)}%"

    fun percent(progress: Float): Int = (progress.coerceIn(0f, 1f) * 100).toInt()
}
