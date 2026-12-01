package com.manhwatracker.app.data
import org.junit.Assert.*
import org.junit.Test

import java.time.LocalDate
import com.manhwatracker.app.data.SyncLogic.FileInfo
class SyncLogicTest {
    @Test fun fingerprintChanges() { assertNotEquals(SyncLogic.fingerprint(FileInfo("a", 1, 2)), SyncLogic.fingerprint(FileInfo("a", 2, 2))) }
    @Test fun autoNames() {
        val n = SyncLogic.autoName(LocalDate.of(2026, 10, 28))
        assertTrue(SyncLogic.isAutoName(n)); assertEquals(LocalDate.of(2026, 10, 28), SyncLogic.autoDate(n))
        assertTrue(SyncLogic.isAutoName("manhwa-tracker-auto-2026-10-28 (1).json"))
        assertFalse(SyncLogic.isAutoName("mis-fotos.json"))
    }
    @Test fun toDelete() {
        val files = (1..10).map { FileInfo(SyncLogic.autoName(LocalDate.of(2026, 10, it)), 0, 0) } + FileInfo("otro.json", 0, 0)
        val del = SyncLogic.toDelete(files, 7)
        assertEquals(3, del.size); assertFalse(del.any { it.name == "otro.json" })
        assertTrue(del.all { SyncLogic.autoDate(it.name)!!.dayOfMonth <= 3 })
    }
    @Test fun due() { assertTrue(SyncLogic.isDue(0, 10, 5)); assertTrue(SyncLogic.isDue(100, 50, 5)); assertFalse(SyncLogic.isDue(10, 12, 5)); assertTrue(SyncLogic.isDue(10, 15, 5)) }
}

class DeviceSyncLogicTest {
    private fun f(name: String, mod: Long = 1, size: Long = 10) = SyncLogic.FileInfo(name, mod, size)

    @Test fun namesRoundTrip() {
        val n = SyncLogic.syncName("a1b2c3d4e5")
        org.junit.Assert.assertTrue(SyncLogic.isSyncName(n))
        org.junit.Assert.assertEquals("a1b2c3d4e5", SyncLogic.deviceIdOf(n))
        org.junit.Assert.assertFalse(SyncLogic.isSyncName("manhwa-tracker-auto-2026-11-30.json"))
        org.junit.Assert.assertFalse(SyncLogic.isSyncName("lectoon-sync-ab.json"))
        org.junit.Assert.assertFalse(SyncLogic.isSyncName("lectoon-sync-A1B2C3D4E5.json"))
        org.junit.Assert.assertNull(SyncLogic.deviceIdOf("otro.json"))
    }

    @Test fun importsOnlyOtherDevicesNewVersions() {
        val mine = f(SyncLogic.syncName("mine123456"), 5)
        val other = f(SyncLogic.syncName("other12345"), 9)
        val older = f(SyncLogic.syncName("older12345"), 3)
        val junk = f("notas.txt", 1)
        val all = listOf(mine, other, older, junk)
        org.junit.Assert.assertEquals(listOf(older, other), SyncLogic.toImport(all, "mine123456", emptySet()))
        val seen = setOf(SyncLogic.fingerprint(older))
        org.junit.Assert.assertEquals(listOf(other), SyncLogic.toImport(all, "mine123456", seen))
        // si el otro dispositivo vuelve a escribir (cambia la hora), se importa de nuevo
        val updated = f(SyncLogic.syncName("other12345"), 20)
        org.junit.Assert.assertEquals(listOf(updated), SyncLogic.toImport(listOf(mine, updated), "mine123456", setOf(SyncLogic.fingerprint(other))))
    }

    @Test fun countsOtherDevices() {
        val files = listOf(f(SyncLogic.syncName("mine123456")), f(SyncLogic.syncName("other12345")), f(SyncLogic.syncName("third12345")), f("x.json"))
        org.junit.Assert.assertEquals(2, SyncLogic.otherDevices(files, "mine123456"))
        org.junit.Assert.assertEquals(0, SyncLogic.otherDevices(emptyList(), "mine123456"))
    }
}
