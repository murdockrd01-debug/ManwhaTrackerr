package com.manhwatracker.app.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

class LanProtocolTest {
    @Test fun pinsHaveSixDigits() {
        repeat(50) { assertTrue(LanCrypto.isValidPin(LanCrypto.newPin())) }
        assertFalse(LanCrypto.isValidPin("12345"))
        assertFalse(LanCrypto.isValidPin("1234567"))
        assertFalse(LanCrypto.isValidPin("12a456"))
        assertFalse(LanCrypto.isValidPin(""))
    }

    @Test fun encryptDecryptRoundTrip() {
        val salt = LanCrypto.newSalt()
        val key = LanCrypto.deriveKey("123456", salt)
        val msg = "hola mundo, 日本語 y más".toByteArray()
        val enc = LanCrypto.encrypt(key, msg)
        assertNotEquals(msg.toList(), enc.toList())
        assertArrayEquals(msg, LanCrypto.decrypt(LanCrypto.deriveKey("123456", salt), enc))
    }

    @Test fun wrongPinOrSaltOrTamperingFails() {
        val salt = LanCrypto.newSalt()
        val enc = LanCrypto.encrypt(LanCrypto.deriveKey("123456", salt), "datos".toByteArray())
        assertNull(LanCrypto.decrypt(LanCrypto.deriveKey("654321", salt), enc))
        assertNull(LanCrypto.decrypt(LanCrypto.deriveKey("123456", LanCrypto.newSalt()), enc))
        val tampered = enc.copyOf().also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }
        assertNull(LanCrypto.decrypt(LanCrypto.deriveKey("123456", salt), tampered))
        assertNull(LanCrypto.decrypt(LanCrypto.deriveKey("123456", salt), ByteArray(5)))
    }

    @Test fun twoEncryptionsDiffer() {
        val key = LanCrypto.deriveKey("111111", ByteArray(16))
        val a = LanCrypto.encrypt(key, "x".toByteArray())
        val b = LanCrypto.encrypt(key, "x".toByteArray())
        assertFalse(a.contentEquals(b))
    }

    @Test fun framesRoundTripAndRejectHugeOnes() {
        val bytes = ByteArrayOutputStream()
        val out = DataOutputStream(bytes)
        LanFrames.write(out, byteArrayOf(1, 2, 3))
        LanFrames.write(out, ByteArray(0))
        val input = DataInputStream(ByteArrayInputStream(bytes.toByteArray()))
        assertArrayEquals(byteArrayOf(1, 2, 3), LanFrames.read(input))
        assertEquals(0, LanFrames.read(input).size)

        val evil = ByteArrayOutputStream().also { DataOutputStream(it).writeInt(LanFrames.MAX + 1) }
        try {
            LanFrames.read(DataInputStream(ByteArrayInputStream(evil.toByteArray())))
            fail("debía rechazar un mensaje enorme")
        } catch (e: IOException) {
            // esperado
        }
        val neg = ByteArrayOutputStream().also { DataOutputStream(it).writeInt(-1) }
        try {
            LanFrames.read(DataInputStream(ByteArrayInputStream(neg.toByteArray())))
            fail("debía rechazar un tamaño negativo")
        } catch (e: IOException) {
            // esperado
        }
    }

    @Test fun parsesAddresses() {
        assertEquals("192.168.1.20" to LanAddress.PORT, LanAddress.parse("192.168.1.20"))
        assertEquals("192.168.1.20" to 5000, LanAddress.parse(" 192.168.1.20:5000 "))
        assertEquals("tablet.local" to LanAddress.PORT, LanAddress.parse("tablet.local"))
        assertNull(LanAddress.parse(""))
        assertNull(LanAddress.parse("192.168.1.20:abc"))
        assertNull(LanAddress.parse("192.168.1.20:0"))
        assertNull(LanAddress.parse("192.168.1.20:70000"))
        assertNull(LanAddress.parse("fe80::1"))
        assertNull(LanAddress.parse("http://192.168.1.20"))
        assertNull(LanAddress.parse("-malo.com"))
    }
}
