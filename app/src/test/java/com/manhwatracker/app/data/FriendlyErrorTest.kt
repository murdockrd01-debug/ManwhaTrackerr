package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendlyErrorTest {
    @Test fun offline() {
        assertEquals("Sin conexión a internet.", FriendlyError.network("UnknownHostException: Unable to resolve host x"))
        assertEquals("Sin conexión a internet.", FriendlyError.network("net::ERR_INTERNET_DISCONNECTED"))
    }
    @Test fun timeoutAndBlocked() {
        assertTrue(FriendlyError.network("SocketTimeoutException: timeout").contains("tardó"))
        assertTrue(FriendlyError.network("HTTP error 403").contains("bloqueó"))
        assertTrue(FriendlyError.network("HTTP error 404").contains("ya no tiene"))
        assertTrue(FriendlyError.network("HTTP error 502").contains("servidor"))
    }
    @Test fun refreshChapterList() {
        assertTrue(FriendlyError.network("Exception: Refresh Chapter List").contains("recargar"))
    }
    @Test fun unknownFallsBack() {
        assertEquals("No se pudo cargar.", FriendlyError.network("algo raro"))
        assertEquals("No se pudo cargar.", FriendlyError.extension("algo raro"))
    }
    @Test fun extensions() {
        assertTrue(FriendlyError.extension("NoSuchMethodError: foo").contains("compatible"))
        assertTrue(FriendlyError.extension("UnsatisfiedLinkError: x").contains("componente"))
        assertTrue(FriendlyError.extension("SecurityException").contains("firma"))
    }
}
