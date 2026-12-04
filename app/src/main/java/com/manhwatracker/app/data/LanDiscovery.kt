package com.manhwatracker.app.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import java.net.Inet4Address

/** Un dispositivo encontrado en la wifi que está mostrando su código. */
data class FoundDevice(val name: String, val address: String)

/** Reglas puras (sin Android) para nombrar y limpiar lo que se encuentra. */
object LanDiscoveryLogic {
    const val SERVICE_TYPE = "_lectoon._tcp."
    private const val PREFIX = "Lectoon "

    /** Nombre que ve el otro dispositivo, p. ej. "Lectoon Pixel 7". Sin símbolos raros y con largo razonable. */
    fun serviceName(model: String?): String {
        val clean = (model ?: "").replace(Regex("[^A-Za-z0-9 _-]"), "").trim().take(24)
        return PREFIX + clean.ifBlank { "dispositivo" }
    }

    /** Nombre amigable para mostrar (Android agrega " (2)" cuando hay nombres repetidos). */
    fun displayName(raw: String): String = raw.removePrefix(PREFIX).trim().ifBlank { raw }

    /** Solo direcciones IPv4 de red local, que es lo que usa la conexión. */
    fun isUsable(address: String?): Boolean = address != null && LanAddress.parse(address) != null

    /** Quita repetidos (misma dirección) y el propio dispositivo; ordena por nombre. */
    fun clean(found: List<FoundDevice>, own: Set<String>): List<FoundDevice> =
        found.filter { it.address !in own && isUsable(it.address) }
            .distinctBy { it.address }
            .sortedBy { it.name.lowercase() }
}

/**
 * Busca/anuncia dispositivos Lectoon en la misma wifi con el servicio de nombres de Android (NSD, sin permisos extra).
 * Es solo una comodidad: escribir la dirección a mano sigue funcionando igual.
 */
class LanDiscovery(context: Context) {
    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private var registration: NsdManager.RegistrationListener? = null
    private var discovery: NsdManager.DiscoveryListener? = null
    private val pending = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    private val found = LinkedHashMap<String, FoundDevice>()
    @Volatile private var ownName: String? = null

    /** Anuncia este dispositivo mientras se muestra el código. */
    fun advertise() {
        val mgr = nsd ?: return
        val info = NsdServiceInfo().apply {
            serviceName = LanDiscoveryLogic.serviceName(Build.MODEL)
            serviceType = LanDiscoveryLogic.SERVICE_TYPE
            port = LanAddress.PORT
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) { ownName = i.serviceName }
            override fun onRegistrationFailed(i: NsdServiceInfo, code: Int) {}
            override fun onServiceUnregistered(i: NsdServiceInfo) {}
            override fun onUnregistrationFailed(i: NsdServiceInfo, code: Int) {}
        }
        registration = l
        runCatching { mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, l) }
    }

    fun stopAdvertising() {
        val l = registration ?: return
        registration = null
        runCatching { nsd?.unregisterService(l) }
    }

    /** Empieza a buscar; [onChange] recibe la lista actualizada cada vez que aparece o desaparece alguno. */
    fun startSearch(onChange: (List<FoundDevice>) -> Unit) {
        val mgr = nsd ?: return
        stopSearch()
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}
            override fun onStartDiscoveryFailed(t: String, code: Int) {}
            override fun onStopDiscoveryFailed(t: String, code: Int) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onServiceFound(i: NsdServiceInfo) {
                if (i.serviceName == ownName) return
                synchronized(pending) { pending.addLast(i) }
                next(onChange)
            }
            override fun onServiceLost(i: NsdServiceInfo) {
                synchronized(found) { found.remove(i.serviceName) }
                onChange(snapshot())
            }
        }
        discovery = l
        runCatching { mgr.discoverServices(LanDiscoveryLogic.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l) }
    }

    fun stopSearch() {
        val l = discovery ?: return
        discovery = null
        runCatching { nsd?.stopServiceDiscovery(l) }
        synchronized(pending) { pending.clear(); resolving = false }
        synchronized(found) { found.clear() }
    }

    fun stopAll() { stopAdvertising(); stopSearch() }

    private fun snapshot(): List<FoundDevice> = synchronized(found) {
        LanDiscoveryLogic.clean(found.values.toList(), emptySet())
    }

    // Android resuelve de uno en uno: se hace una cola.
    @Suppress("DEPRECATION")
    private fun next(onChange: (List<FoundDevice>) -> Unit) {
        val mgr = nsd ?: return
        val item = synchronized(pending) {
            if (resolving || pending.isEmpty()) return
            resolving = true
            pending.removeFirst()
        }
        val done = {
            synchronized(pending) { resolving = false }
            next(onChange)
        }
        val ok = runCatching {
            mgr.resolveService(item, object : NsdManager.ResolveListener {
                override fun onResolveFailed(i: NsdServiceInfo, code: Int) { done() }
                override fun onServiceResolved(i: NsdServiceInfo) {
                    val ip = (i.host as? Inet4Address)?.hostAddress
                    if (ip != null && i.serviceName != ownName) {
                        synchronized(found) { found[i.serviceName] = FoundDevice(LanDiscoveryLogic.displayName(i.serviceName), ip) }
                        onChange(snapshot())
                    }
                    done()
                }
            })
        }.isSuccess
        if (!ok) done()
    }
}
