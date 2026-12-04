package com.manhwatracker.app.data

import java.net.URLDecoder
import java.net.URLEncoder

/** Lo que lleva el código QR de la sincronización por wifi: direcciones del dispositivo que muestra el código + el código de 6 números. */
data class LanQrData(val hosts: List<String>, val pin: String)

object LanQr {
    private const val PREFIX = "lectoon://sync?"

    /** Texto que se dibuja en el QR. Varias direcciones separadas por coma (se prueba una tras otra). */
    fun encode(hosts: List<String>, pin: String): String =
        PREFIX + "h=" + URLEncoder.encode(hosts.joinToString(","), "UTF-8") + "&c=" + pin

    /** Lee un QR escaneado. Null si no es de Lectoon o trae algo no válido (nunca se conecta a nada raro). */
    fun parse(text: String?): LanQrData? {
        val t = text?.trim() ?: return null
        if (!t.startsWith(PREFIX)) return null
        val params = t.removePrefix(PREFIX).split('&').mapNotNull {
            val i = it.indexOf('=')
            if (i <= 0) null else it.substring(0, i) to runCatching { URLDecoder.decode(it.substring(i + 1), "UTF-8") }.getOrDefault("")
        }.toMap()
        val pin = params["c"] ?: return null
        if (!LanCrypto.isValidPin(pin)) return null
        val hosts = (params["h"] ?: return null).split(',').map { it.trim() }
            .filter { it.isNotEmpty() && LanAddress.parse(it) != null }
            .take(4)
        if (hosts.isEmpty()) return null
        return LanQrData(hosts, pin)
    }
}
