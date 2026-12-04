package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanQrTest {
    @Test fun roundTrip() {
        val t = LanQr.encode(listOf("192.168.1.20", "10.0.0.5"), "123456")
        val d = LanQr.parse(t)!!
        assertEquals(listOf("192.168.1.20", "10.0.0.5"), d.hosts)
        assertEquals("123456", d.pin)
    }

    @Test fun rejectsForeignOrBrokenCodes() {
        assertNull(LanQr.parse(null))
        assertNull(LanQr.parse("https://example.com"))
        assertNull(LanQr.parse("lectoon://sync?h=192.168.1.20&c=12"))
        assertNull(LanQr.parse("lectoon://sync?h=&c=123456"))
        assertNull(LanQr.parse("lectoon://sync?c=123456"))
        assertNull(LanQr.parse("lectoon://sync?h=192.168.1.20"))
    }

    @Test fun dropsInvalidHostsButKeepsGoodOnes() {
        val d = LanQr.parse("lectoon://sync?h=" + java.net.URLEncoder.encode("bad host!,192.168.1.7", "UTF-8") + "&c=000111")!!
        assertEquals(listOf("192.168.1.7"), d.hosts)
    }

    @Test fun limitsNumberOfHosts() {
        val hosts = (1..9).map { "192.168.1.$it" }
        assertEquals(4, LanQr.parse(LanQr.encode(hosts, "654321"))!!.hosts.size)
    }
}
