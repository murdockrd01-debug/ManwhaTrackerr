package com.manhwatracker.app.data

import java.net.URI

/** Comprueba que una dirección sea una web normal (http o https) antes de abrirla dentro de la app. */
object SiteUrl {
    fun safe(url: String?): String? {
        val u = url?.trim().orEmpty()
        if (u.isEmpty()) return null
        val uri = runCatching { URI(u) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        return if (uri.host.isNullOrBlank()) null else u
    }

    /** Solo el dominio, para mostrarlo en la barra. */
    fun host(url: String): String = runCatching { URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")
}
