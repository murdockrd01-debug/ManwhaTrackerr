package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportTest {
    @Test fun linksAreSecureAndPointToLectoon() {
        assertEquals(2, Support.all.size)
        for (u in Support.all) {
            assertTrue(u, u.startsWith("https://"))
            assertTrue(u, u.endsWith("/lectoon"))
        }
        assertTrue(Support.KOFI.contains("ko-fi.com"))
        assertTrue(Support.PAYPAL.contains("paypal.me"))
    }
}
