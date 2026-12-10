package com.shieldstream.tv.settings.transfer

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.provider.Settings
import com.shieldstream.tv.domain.ConfigBackupRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import fi.iki.elonen.NanoHTTPD
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

/** Una tele de casa que está ofreciendo su configuración. */
data class TransferPeer(val name: String, val host: String, val port: Int)

data class SendSession(val code: String, val address: String, val expiresAt: Long)

enum class ReceiveResult { DONE, WRONG_CODE, LOCKED, EXPIRED, UNREACHABLE, FAILED }

/**
 * Copia la configuración de una tele a otra por la red de casa, sin pasar por internet.
 *
 * La tele que ya está configurada abre un pequeño servidor local durante 10 minutos, se anuncia en la red (mDNS) y
 * enseña un código de 6 cifras. La otra tele la encuentra, pide el código y descarga la copia de configuración
 * ([ConfigBackupRepository]: claves, addons, perfiles y preferencias). Tras 5 códigos erróneos el envío se bloquea.
 */
@Singleton
class ConfigTransfer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backup: ConfigBackupRepository,
) {
    private val nsd: NsdManager? = context.getSystemService(NsdManager::class.java)
    private var server: SendServer? = null
    private var registration: NsdManager.RegistrationListener? = null

    private val _sent = MutableStateFlow(false)
    /** true en cuanto otra tele se ha llevado la configuración con el código correcto. */
    val sent: StateFlow<Boolean> = _sent.asStateFlow()

    @Synchronized
    fun startSending(): SendSession {
        stopSending()
        _sent.value = false
        val address = localIpv4Address() ?: throw IOException("no_network")
        val code = (SecureRandom().nextInt(900_000) + 100_000).toString()
        val expiresAt = System.currentTimeMillis() + SESSION_MS
        val started = listOf(PORT, 0).firstNotNullOfOrNull { port ->
            val candidate = SendServer(address, port, code, expiresAt)
            runCatching { candidate.start(5_000) }.map { candidate }.getOrElse { candidate.stop(); null }
        } ?: throw IOException("server")
        server = started
        register(started.listeningPort)
        val shown = if (started.listeningPort == PORT) address else "$address:${started.listeningPort}"
        return SendSession(code, shown, expiresAt)
    }

    @Synchronized
    fun stopSending() {
        registration?.let { listener -> runCatching { nsd?.unregisterService(listener) } }
        registration = null
        server?.stop()
        server = null
    }

    /** Teles de casa que están ofreciendo su configuración ahora mismo. */
    fun discover(): Flow<List<TransferPeer>> = callbackFlow {
        val manager = nsd
        if (manager == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val lock = Any()
        val found = LinkedHashMap<String, TransferPeer>()
        val pending = ArrayDeque<NsdServiceInfo>()
        var resolving = false

        fun resolveNext() {
            val info = synchronized(lock) {
                if (resolving) return
                pending.removeFirstOrNull()?.also { resolving = true } ?: return
            }
            @Suppress("DEPRECATION")
            manager.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    synchronized(lock) { resolving = false }
                    resolveNext()
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    @Suppress("DEPRECATION")
                    val host = serviceInfo.host?.hostAddress?.substringBefore('%')
                    synchronized(lock) {
                        if (host != null) found[serviceInfo.serviceName] = TransferPeer(serviceInfo.serviceName, host, serviceInfo.port)
                        resolving = false
                        trySend(found.values.toList())
                    }
                    resolveNext()
                }
            })
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                synchronized(lock) { pending.addLast(serviceInfo) }
                resolveNext()
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                synchronized(lock) {
                    found.remove(serviceInfo.serviceName)
                    trySend(found.values.toList())
                }
            }
        }
        trySend(emptyList())
        runCatching { manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }
        awaitClose { runCatching { manager.stopServiceDiscovery(listener) } }
    }

    /**
     * Descarga la configuración de [address] («192.168.1.20» o «192.168.1.20:47321») con [code] y la guarda en esta
     * tele. Si sale bien hay que reiniciar la app.
     */
    suspend fun receive(address: String, code: String): ReceiveResult = withContext(Dispatchers.IO) {
        val trimmed = address.trim()
        val hostPort = if (trimmed.count { it == ':' } == 1) trimmed else "$trimmed:$PORT"
        val host = hostPort.substringBeforeLast(':')
        val port = hostPort.substringAfterLast(':').toIntOrNull() ?: return@withContext ReceiveResult.UNREACHABLE
        receive(TransferPeer(host, host, port), code)
    }

    suspend fun receive(peer: TransferPeer, code: String): ReceiveResult = withContext(Dispatchers.IO) {
        val host = if (':' in peer.host) "[${peer.host}]" else peer.host
        val connection = try {
            (URL("http://$host:${peer.port}$PATH").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 30_000
                setRequestProperty(CODE_HEADER, code.trim())
            }
        } catch (_: Exception) {
            return@withContext ReceiveResult.UNREACHABLE
        }
        try {
            when (connection.responseCode) {
                200 -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    backup.restore(body)
                    ReceiveResult.DONE
                }
                401 -> ReceiveResult.WRONG_CODE
                429 -> ReceiveResult.LOCKED
                410 -> ReceiveResult.EXPIRED
                else -> ReceiveResult.FAILED
            }
        } catch (_: IllegalArgumentException) {
            ReceiveResult.FAILED
        } catch (_: IOException) {
            ReceiveResult.UNREACHABLE
        } finally {
            connection.disconnect()
        }
    }

    private fun register(port: Int) {
        val manager = nsd ?: return
        val info = NsdServiceInfo().apply {
            serviceName = deviceName()
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        if (runCatching { manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }.isSuccess) {
            registration = listener
        }
    }

    private fun deviceName(): String =
        runCatching { Settings.Global.getString(context.contentResolver, "device_name") }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: Build.MODEL

    private inner class SendServer(
        address: String,
        port: Int,
        private val code: String,
        private val expiresAt: Long,
    ) : NanoHTTPD(address, port) {
        private var failures = 0

        override fun serve(session: IHTTPSession): Response {
            if (session.method != Method.GET || session.uri != PATH) return text(Response.Status.NOT_FOUND)
            if (System.currentTimeMillis() >= expiresAt) return text(Response.Status.GONE)
            synchronized(this) {
                if (failures >= MAX_FAILURES) return text(TOO_MANY)
                val supplied = session.headers[CODE_HEADER.lowercase()].orEmpty().toByteArray(Charsets.UTF_8)
                if (!MessageDigest.isEqual(supplied, code.toByteArray(Charsets.UTF_8))) {
                    failures++
                    return text(if (failures >= MAX_FAILURES) TOO_MANY else Response.Status.UNAUTHORIZED)
                }
            }
            val body = backup.export()
            _sent.value = true
            return newFixedLengthResponse(Response.Status.OK, "application/json; charset=utf-8", body).apply {
                addHeader("Cache-Control", "no-store")
            }
        }

        private fun text(status: Response.IStatus): Response =
            newFixedLengthResponse(status, "text/plain; charset=utf-8", status.description)
    }

    private object TOO_MANY : NanoHTTPD.Response.IStatus {
        override fun getDescription(): String = "429 Too Many Requests"
        override fun getRequestStatus(): Int = 429
    }

    private fun localIpv4Address(): String? = NetworkInterface.getNetworkInterfaces().toList()
        .sortedBy { iface -> if (iface.name == "wlan0") 0 else if (iface.name == "eth0") 1 else 2 }
        .flatMap { iface -> iface.inetAddresses.toList() }
        .firstOrNull { address -> address is Inet4Address && !address.isLoopbackAddress && !address.isLinkLocalAddress }
        ?.hostAddress

    companion object {
        const val PORT = 47321
        private const val SERVICE_TYPE = "_pepinoplus._tcp"
        private const val PATH = "/pepino-transfer"
        private const val CODE_HEADER = "X-Pepino-Code"
        private const val SESSION_MS = 10 * 60 * 1000L
        private const val MAX_FAILURES = 5
    }
}
