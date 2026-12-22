package com.protex.b.dns.presentation.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.protex.b.dns.R
import com.protex.b.dns.data.models.DnsProfiles
import com.protex.b.dns.data.models.DnsProfile
import com.protex.b.dns.presentation.activities.MainActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Collections
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

class DnsVpnService : VpnService() {
    data class State(val dnsId: String? = null, val connected: Boolean = false, val connecting: Boolean = false, val error: String? = null)

    companion object {
        private val mutableState = MutableStateFlow(State())
        val state = mutableState.asStateFlow()
        const val ACTION_START = "com.example.dnschanger.action.START"
        const val ACTION_STOP = "com.example.dnschanger.action.STOP"
        const val EXTRA_DNS_ID = "extra_dns_id"
        private const val NOTIF_CHANNEL_ID = "dns_vpn_channel"
        private const val NOTIF_ID = 42
        fun isServiceRunning() = state.value.connected
        fun getActiveDnsId() = state.value.dnsId

        fun start(context: Context, dnsId: String) {
            val id = DnsProfiles.byId(dnsId).id
            if (state.value.dnsId == id && (state.value.connected || state.value.connecting)) return
            val intent = Intent(context, DnsVpnService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DNS_ID, dnsId)
            }
            mutableState.value = State(id, connecting = true)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
                else context.startService(intent)
            } catch (error: Exception) {
                mutableState.value = State(error = error.message ?: "Unable to start DNS")
            }
        }

        fun stop(context: Context) {
            // Android also binds VpnService; stopService alone does not close a bound tunnel.
            context.startService(Intent(context, DnsVpnService::class.java).apply { action = ACTION_STOP })
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunnel: ParcelFileDescriptor? = null
    private var tunnelJob: Job? = null
    private var healthJob: Job? = null
    private var activeProfile: DnsProfile? = null
    private var networkCallbackRegistered = false
    private var underlyingNetworks = emptyMap<Network, Boolean>()
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = recheckNetwork()
        override fun onLost(network: Network) = recheckNetwork()
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = recheckNetwork()
    }

    private fun recheckNetwork() {
        scope.launch {
            val connectivity = getSystemService(ConnectivityManager::class.java)
            val networks = connectivity.allNetworks.mapNotNull { network ->
                val caps = connectivity.getNetworkCapabilities(network) ?: return@mapNotNull null
                if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) ||
                    !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return@mapNotNull null
                network to caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }.toMap()
            if (networks == underlyingNetworks) return@launch
            underlyingNetworks = networks
            val descriptor = tunnel ?: return@launch
            val profile = activeProfile ?: return@launch
            updateConnection(profile, false)
            withContext(Dispatchers.IO) {
                resolver.dispatcher.cancelAll()
                resolver.connectionPool.evictAll()
            }
            if (tunnel !== descriptor) return@launch
            monitorConnection(descriptor, profile)
        }
    }
    private val sockets = Collections.synchronizedSet(mutableSetOf<Closeable>())

    override fun onCreate() {
        super.onCreate()
        getSystemService(ConnectivityManager::class.java).registerNetworkCallback(
            NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), networkCallback)
        networkCallbackRegistered = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(NOTIF_CHANNEL_ID, "Protex.B DNS connection", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> connect(intent.getStringExtra(EXTRA_DNS_ID) ?: "google")
            else -> {
                closeTunnel()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun connect(dnsId: String) {
        if (activeProfile?.id == DnsProfiles.byId(dnsId).id && tunnel != null) return
        closeTunnel()
        val profile = DnsProfiles.byId(dnsId)
        try {
            // Only virtual DNS traffic enters the TUN. Normal IPv4/IPv6 traffic bypasses it.
            val descriptor = Builder()
                .setSession("Protex.B – ${profile.displayName}")
                .setMtu(32767)
                .addAddress("10.111.222.1", 32)
                .addDnsServer(DnsPacket.ADDRESS)
                .addRoute(DnsPacket.ADDRESS, 32)
                .allowFamily(OsConstants.AF_INET6)
                .setBlocking(false)
                .establish() ?: throw IOException("VPN permission is no longer available")
            tunnel = descriptor
            activeProfile = profile
            mutableState.value = State(profile.id, connecting = true)
            // Establish the approved VPN before using the active-VPN foreground exemption.
            ServiceCompat.startForeground(this, NOTIF_ID,
                notification("Connecting to ${profile.displayName}…", false),
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED else 0
            )
            tunnelJob = scope.launch {
                try {
                    withContext(Dispatchers.IO) { forwardPackets(descriptor, profile) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (tunnel === descriptor) fail(error)
                }
            }
            monitorConnection(descriptor, profile)
        } catch (error: Exception) {
            fail(error)
        }
    }

    private fun monitorConnection(descriptor: ParcelFileDescriptor, profile: DnsProfile) {
        healthJob?.cancel()
        healthJob = scope.launch {
            while (isActive && tunnel === descriptor) {
                val answer = withContext(Dispatchers.IO) { resolve(DnsPacket.healthQuery(), profile) }
                ensureActive()
                if (tunnel !== descriptor) return@launch
                updateConnection(profile, answer != null && DnsPacket.successful(answer),
                    answer != null && answer[3].toInt() and 15 == 5)
                delay(30_000)
            }
        }
    }

    private suspend fun forwardPackets(descriptor: ParcelFileDescriptor, profile: DnsProfile) = coroutineScope {
        val buffer = ByteArray(65535)
        val capacity = Semaphore(32)
        val writeLock = Any()
        fun reply(query: DnsPacket.Query, payload: ByteArray) {
            val packet = DnsPacket.response(query, payload)
            synchronized(writeLock) {
                ensureActive()
                Os.write(descriptor.fileDescriptor, packet, 0, packet.size)
            }
        }
        while (isActive) {
            val length = try {
                Os.read(descriptor.fileDescriptor, buffer, 0, buffer.size)
            } catch (error: ErrnoException) {
                if (error.errno != OsConstants.EAGAIN) throw error
                delay(10)
                continue
            }
            if (length <= 0) throw IOException("DNS tunnel closed")
            val query = DnsPacket.parse(buffer, length) ?: continue
            if (!capacity.tryAcquire()) {
                reply(query, DnsPacket.failure(query))
                continue
            }
            launch {
                try {
                    val resolved = resolve(query.payload, profile)
                    ensureActive()
                    withContext(Dispatchers.Main) {
                        if (tunnel === descriptor) updateConnection(profile,
                            resolved != null && resolved[3].toInt() and 15 != 2 && resolved[3].toInt() and 15 != 5,
                            resolved != null && resolved[3].toInt() and 15 == 5)
                    }
                    val answer = resolved ?: DnsPacket.failure(query)
                    reply(query, answer)
                } finally {
                    capacity.release()
                }
            }
        }
    }

    private val resolver by lazy {
        OkHttpClient.Builder()
            .dns(object : okhttp3.Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    val profile = DnsProfiles.ALL.firstOrNull { it.dohHost == hostname } ?: throw UnknownHostException(hostname)
                    // Bootstrap without recursive VPN DNS lookups.
                    return profile.ipv4.map { InetAddress.getByName(it) }
                }
            })
            .socketFactory(object : SocketFactory() {
                private fun protectedSocket(local: InetSocketAddress = InetSocketAddress(0)): Socket {
                    val socket = object : Socket() {
                        override fun close() {
                            sockets.remove(this)
                            super.close()
                        }
                    }
                    // Allocate the native descriptor before VpnService.protect on Android.
                    socket.bind(local)
                    if (!protect(socket)) {
                        socket.close()
                        throw IOException("Cannot protect DNS socket")
                    }
                    sockets.add(socket)
                    return socket
                }
                override fun createSocket(): Socket = protectedSocket()
                override fun createSocket(host: String, port: Int) = createSocket().apply { connect(InetSocketAddress(host, port)) }
                override fun createSocket(host: InetAddress, port: Int) = createSocket().apply { connect(InetSocketAddress(host, port)) }
                override fun createSocket(host: String, port: Int, local: InetAddress, localPort: Int) = protectedSocket(InetSocketAddress(local, localPort)).apply {
                    connect(InetSocketAddress(host, port))
                }
                override fun createSocket(host: InetAddress, port: Int, local: InetAddress, localPort: Int) = protectedSocket(InetSocketAddress(local, localPort)).apply {
                    connect(InetSocketAddress(host, port))
                }
            })
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private suspend fun resolve(query: ByteArray, profile: DnsProfile): ByteArray? {
        currentCoroutineContext().ensureActive()
        return try {
            val request = Request.Builder().url("https://${profile.dohHost}/dns-query")
                .header("Accept", "application/dns-message")
                .post(query.toRequestBody("application/dns-message".toMediaType())).build()
            resolver.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                if (body.contentType()?.let { "${it.type}/${it.subtype}" } != "application/dns-message") return null
                val input = body.byteStream()
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    if (output.size() + count > 65507) return null
                    output.write(buffer, 0, count)
                }
                output.toByteArray().takeIf { DnsPacket.matches(query, it) }
            }
        } catch (error: IOException) {
            // Network failures become SERVFAIL; never log users' DNS queries.
            null
        }
    }

    private fun closeTunnel() {
        activeProfile = null
        healthJob?.cancel()
        healthJob = null
        tunnelJob?.cancel()
        tunnelJob = null
        resolver.dispatcher.cancelAll()
        synchronized(sockets) {
            sockets.toList().forEach { runCatching { it.close() } }
            sockets.clear()
        }
        runCatching { tunnel?.close() }
        tunnel = null
        mutableState.value = State()
    }

    private fun fail(error: Exception) {
        closeTunnel()
        mutableState.value = State(error = error.message ?: "Unable to start DNS")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        scope.launch {
            closeTunnel()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        super.onRevoke()
    }

    override fun onDestroy() {
        val error = state.value.error
        if (networkCallbackRegistered) {
            getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(networkCallback)
            networkCallbackRegistered = false
        }
        resolver.dispatcher.cancelAll()
        cleanupScope.launch {
            try {
                resolver.connectionPool.evictAll()
                resolver.dispatcher.executorService.shutdown()
            } finally {
                cleanupScope.cancel()
            }
        }
        closeTunnel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (error != null) mutableState.value = State(error = error)
        scope.cancel()
        super.onDestroy()
    }

    private fun updateConnection(profile: DnsProfile, working: Boolean, refused: Boolean = false) {
        val next = if (working) State(profile.id, connected = true)
            else State(profile.id, connecting = true, error = if (refused)
                "${profile.displayName} refused DNS requests on this network" else "DNS is unavailable; retrying")
        if (mutableState.value == next) return
        mutableState.value = next
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID,
            notification(if (working) "Connected to ${profile.displayName}. DNS protection is active."
                else if (refused) "${profile.displayName} refused DNS requests. DNS protection is unavailable."
                else "${profile.displayName} unavailable. Retrying DNS connection.", working))
    }

    private fun notification(text: String, connected: Boolean): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1,
            Intent(this, DnsVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, NOTIF_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_check)
            .setContentTitle(if (connected) "Protex.B — DNS Connected" else "Protex.B — DNS Connecting")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(R.drawable.app_icon, "Stop", stop)
            .build()
    }
}







