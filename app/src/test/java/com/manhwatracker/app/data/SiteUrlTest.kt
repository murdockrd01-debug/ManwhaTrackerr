package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteUrlTest {
    @Test fun acceptsOnlyWebAddresses() {
        assertEquals("https://example.com/a", SiteUrl.safe(" https://example.com/a "))
        assertEquals("http://example.com", SiteUrl.safe("http://example.com"))
        assertNull(SiteUrl.safe("file:///sdcard/x.html"))
        assertNull(SiteUrl.safe("javascript:alert(1)"))
        assertNull(SiteUrl.safe("intent://x#Intent;end"))
        assertNull(SiteUrl.safe("example.com"))
        assertNull(SiteUrl.safe(""))
        assertNull(SiteUrl.safe(null))
    }

    @Test fun hostWithoutWww() {
        assertEquals("example.com", SiteUrl.host("https://www.example.com/x"))
        assertEquals("", SiteUrl.host("???"))
    }
}
