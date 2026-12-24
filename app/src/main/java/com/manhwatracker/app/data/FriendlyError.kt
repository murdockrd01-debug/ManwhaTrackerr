package com.manhwatracker.app.data

/**
 * Convierte un mensaje técnico de error en una explicación clara. Solo cambia lo que se MUESTRA:
 * el detalle técnico original se sigue pudiendo copiar con "Copiar diagnóstico". Lógica pura, con pruebas.
 */
object FriendlyError {
    private fun has(raw: String, vararg k: String) = k.any { raw.contains(it, ignoreCase = true) }

    /** Fallo de una página o de la red al leer. */
    fun network(raw: String): String = when {
        has(raw, "UnknownHost", "ERR_INTERNET_DISCONNECTED", "ERR_NAME_NOT_RESOLVED", "Unable to resolve host", "Network is unreachable", "NoRouteToHost") ->
            "Sin conexión a internet."
        has(raw, "SocketTimeout", "timeout", "timed out") ->
            "La fuente tardó demasiado en responder."
        has(raw, "HTTP error 403", "HTTP error 503", "Cloudflare", "captcha") ->
            "La fuente bloqueó el acceso. Abre la fuente en el navegador de la app para resolver la verificación."
        has(raw, "HTTP error 404") -> "La fuente ya no tiene esta página."
        has(raw, "HTTP error 5") -> "El servidor de la fuente tiene problemas ahora mismo."
        has(raw, "SSL", "Certificate") -> "No se pudo hacer una conexión segura con la fuente."
        has(raw, "Refresh Chapter List") -> "La fuente pide recargar la lista de capítulos. Vuelve al manhwa y actualiza la lista."
        else -> "No se pudo cargar."
    }

    /** Fallo al cargar una extensión instalada. */
    fun extension(raw: String): String = when {
        has(raw, "ClassNotFound", "NoSuchMethod", "NoSuchField", "AbstractMethodError", "IncompatibleClassChange", "LinkageError") ->
            "Esta extensión no es compatible con esta versión de la app o está incompleta."
        has(raw, "UnsatisfiedLink") -> "A esta extensión le falta un componente del sistema."
        has(raw, "Security", "signature", "firma") -> "No se pudo verificar la firma de esta extensión."
        has(raw, "OutOfMemory") -> "No hubo memoria suficiente para cargarla."
        else -> "No se pudo cargar."
    }
}
