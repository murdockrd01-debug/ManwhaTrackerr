package com.manhwatracker.app.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Piezas puras (sin Android) de la sincronización por wifi: código de emparejamiento, cifrado y mensajes.
 * Los datos viajan cifrados con una clave sacada del código de 6 dígitos (AES-GCM), así que sin el código
 * nadie en la red puede leerlos ni cambiarlos.
 */
object LanCrypto {
    const val PIN_DIGITS = 6
    const val SALT_BYTES = 16
    private const val ITERATIONS = 120_000
    private const val NONCE_BYTES = 12
    private val AAD = "lectoon-lan-1".toByteArray(Charsets.UTF_8)
    private val random = SecureRandom()

    fun newPin(): String = (1..PIN_DIGITS).joinToString("") { random.nextInt(10).toString() }

    fun isValidPin(pin: String): Boolean = pin.length == PIN_DIGITS && pin.all { it in '0'..'9' }

    fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { random.nextBytes(it) }

    fun deriveKey(pin: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    /** Devuelve nonce + datos cifrados. */
    fun encrypt(key: SecretKeySpec, plain: ByteArray): ByteArray {
        val nonce = ByteArray(NONCE_BYTES).also { random.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce))
        c.updateAAD(AAD)
        return nonce + c.doFinal(plain)
    }

    /** Null si la clave es otra (código equivocado) o si alguien cambió el mensaje. */
    fun decrypt(key: SecretKeySpec, data: ByteArray): ByteArray? {
        if (data.size < NONCE_BYTES + 16) return null
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data.copyOfRange(0, NONCE_BYTES)))
            c.updateAAD(AAD)
            c.doFinal(data, NONCE_BYTES, data.size - NONCE_BYTES)
        } catch (e: Exception) {
            null
        }
    }
}

object LanFrames {
    /** Tamaño máximo de un mensaje (64 MB): evita que un aparato raro llene la memoria. */
    const val MAX = 64 * 1024 * 1024

    fun write(out: DataOutputStream, data: ByteArray) {
        out.writeInt(data.size)
        out.write(data)
        out.flush()
    }

    fun read(input: DataInputStream): ByteArray {
        val n = input.readInt()
        if (n < 0 || n > MAX) throw IOException("Mensaje demasiado grande")
        return ByteArray(n).also { input.readFully(it) }
    }
}

object LanAddress {
    const val PORT = 47821

    private val hostRegex = Regex("^[A-Za-z0-9]([A-Za-z0-9.-]{0,251}[A-Za-z0-9])?$")

    /** "192.168.1.20" o "192.168.1.20:47821" → (dirección, puerto). Null si no es válida (no se admite IPv6). */
    fun parse(text: String, defaultPort: Int = PORT): Pair<String, Int>? {
        val t = text.trim()
        if (t.isEmpty() || t.count { it == ':' } > 1) return null
        val host = t.substringBefore(':')
        val port = if (':' in t) t.substringAfter(':').toIntOrNull() ?: return null else defaultPort
        if (port !in 1..65535 || !hostRegex.matches(host)) return null
        return host to port
    }
}
