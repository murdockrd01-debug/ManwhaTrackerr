package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanDiscoveryTest {
    @Test fun serviceNameIsCleanAndShort() {
        assertEquals("Lectoon Pixel 7", LanDiscoveryLogic.serviceName("Pixel 7"))
        assertEquals("Lectoon dispositivo", LanDiscoveryLogic.serviceName(null))
        assertEquals("Lectoon dispositivo", LanDiscoveryLogic.serviceName("@@@"))
        assertTrue(LanDiscoveryLogic.serviceName("A".repeat(80)).length <= 32)
    }

    @Test fun displayNameDropsPrefix() {
        assertEquals("Pixel 7", LanDiscoveryLogic.displayName("Lectoon Pixel 7"))
        assertEquals("Pixel 7 (2)", LanDiscoveryLogic.displayName("Lectoon Pixel 7 (2)"))
        assertEquals("Otro", LanDiscoveryLogic.displayName("Otro"))
    }

    @Test fun usableOnlyValidAddresses() {
        assertTrue(LanDiscoveryLogic.isUsable("192.168.1.20"))
        assertFalse(LanDiscoveryLogic.isUsable(null))
        assertFalse(LanDiscoveryLogic.isUsable("fe80::1:2:3"))
    }

    @Test fun cleanRemovesOwnAndDuplicatesAndSorts() {
        val list = listOf(
            FoundDevice("Tablet", "192.168.1.30"),
            FoundDevice("Celular", "192.168.1.20"),
            FoundDevice("Celular (2)", "192.168.1.20"),
            FoundDevice("Yo", "192.168.1.10"),
            FoundDevice("Raro", "fe80::1:2:3")
        )
        val out = LanDiscoveryLogic.clean(list, setOf("192.168.1.10"))
        assertEquals(listOf("Celular", "Tablet"), out.map { it.name })
    }
}
