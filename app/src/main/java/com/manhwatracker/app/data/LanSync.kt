package com.manhwatracker.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Sincronización directa entre dos dispositivos de la misma red wifi, sin nube.
 * Un dispositivo "muestra el código" (espera) y el otro "se conecta" con la dirección y el código.
 * Cada uno manda sus datos cifrados y mezcla los del otro (misma mezcla que la sincronización por nube: no se borra nada).
 */
object LanSync {
    sealed class Outcome {
        class Ok(val result: RestoreResult) : Outcome()
        object WrongCode : Outcome()
        object TooManyTries : Outcome()
        object Unreachable : Outcome()
        object Timeout : Outcome()
        object Cancelled : Outcome()
        class Error(val message: String) : Outcome()
    }

    private const val MAX_FAILURES = 5
    private const val WAIT_MS = 180_000

    /** Direcciones de esta red (wifi o punto de acceso) para decirle al otro dispositivo adónde conectarse. */
    fun localAddresses(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { it.isSiteLocalAddress }
            .mapNotNull { it.hostAddress }
    }.getOrDefault(emptyList())

    /** Espera (hasta 3 minutos) a que el otro dispositivo se conecte con el [pin]. Cancelable. */
    suspend fun host(context: Context, pin: String): Outcome = withContext(Dispatchers.IO) {
        val server = try { ServerSocket(LanAddress.PORT) } catch (e: IOException) {
            return@withContext Outcome.Error("No se pudo abrir la conexión en este dispositivo")
        }
        val handle = currentCoroutineContext()[Job]?.invokeOnCompletion { runCatching { server.close() } }
        try {
            server.soTimeout = WAIT_MS
            var failures = 0
            while (true) {
                val sock = try { server.accept() } catch (e: SocketTimeoutException) {
                    return@withContext Outcome.Timeout
                } catch (e: IOException) {
                    return@withContext if (currentCoroutineContext().isActive) Outcome.Error("Se cortó la conexión") else Outcome.Cancelled
                }
                val step = try { sock.use { serve(context, it, pin) } } catch (e: Exception) { null }
                when (step) {
                    is Outcome.Ok -> return@withContext step
                    Outcome.WrongCode -> { failures++; if (failures >= MAX_FAILURES) return@withContext Outcome.TooManyTries }
                    else -> {}   // conexión rota o rara: se sigue esperando
                }
            }
            Outcome.Cancelled
        } finally {
            handle?.dispose()
            runCatching { server.close() }
        }
    }

    private suspend fun serve(context: Context, sock: Socket, pin: String): Outcome {
        sock.soTimeout = 30_000
        val input = DataInputStream(BufferedInputStream(sock.getInputStream()))
        val out = DataOutputStream(BufferedOutputStream(sock.getOutputStream()))
        val salt = ByteArray(LanCrypto.SALT_BYTES).also { input.readFully(it) }
        val frame = LanFrames.read(input)
        val key = LanCrypto.deriveKey(pin, salt)
        val plain = LanCrypto.decrypt(key, frame) ?: return Outcome.WrongCode
        val result = try { OwnBackup.restoreBytes(context, plain, sync = true) } catch (e: BackupFormatException) {
            return Outcome.Error(e.message ?: "Datos no válidos")
        }
        // Se responde con los datos de aquí YA mezclados con los del otro, para que ambos queden iguales.
        LanFrames.write(out, LanCrypto.encrypt(key, OwnBackup.toBytes(context)))
        return Outcome.Ok(result)
    }

    /** Se conecta al dispositivo que muestra el código, intercambia datos y los mezcla. */
    suspend fun connect(context: Context, address: String, pin: String): Outcome = withContext(Dispatchers.IO) {
        val addr = LanAddress.parse(address) ?: return@withContext Outcome.Error("La dirección no es válida. Ejemplo: 192.168.1.20")
        if (!LanCrypto.isValidPin(pin)) return@withContext Outcome.Error("El código son 6 números")
        try {
            Socket().use { s ->
                s.connect(InetSocketAddress(addr.first, addr.second), 8_000)
                s.soTimeout = 90_000
                val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
                val input = DataInputStream(BufferedInputStream(s.getInputStream()))
                val salt = LanCrypto.newSalt()
                val key = LanCrypto.deriveKey(pin, salt)
                out.write(salt)
                LanFrames.write(out, LanCrypto.encrypt(key, OwnBackup.toBytes(context)))
                val reply = try { LanFrames.read(input) } catch (e: EOFException) { return@use Outcome.WrongCode }
                val plain = LanCrypto.decrypt(key, reply) ?: return@use Outcome.WrongCode
                Outcome.Ok(OwnBackup.restoreBytes(context, plain, sync = true))
            }
        } catch (e: BackupFormatException) {
            Outcome.Error(e.message ?: "Datos no válidos")
        } catch (e: SocketTimeoutException) {
            Outcome.Timeout
        } catch (e: UnknownHostException) {
            Outcome.Unreachable
        } catch (e: IOException) {
            Outcome.Unreachable
        }
    }
}
