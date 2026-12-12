package com.manhwatracker.app.data

/** Distingue "no hay internet" de otros fallos al abrir un capítulo, para dar un mensaje claro en vez de un error técnico. */
object ReaderFailure {
    private val offlineClasses = setOf("UnknownHostException", "ConnectException", "NoRouteToHostException")
    private val offlineMarkers = listOf("ERR_INTERNET_DISCONNECTED", "ERR_NAME_NOT_RESOLVED", "Unable to resolve host", "Network is unreachable")

    fun offline(t: Throwable): Boolean =
        generateSequence(t) { it.cause }.take(12).any { c ->
            c.javaClass.simpleName in offlineClasses || offlineMarkers.any { (c.message ?: "").contains(it) }
        }
}
