package br.com.rmax9k.intela.network

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap

data class DiscoveredDevice(
    val id: String,
    val name: String,
    val ip: String,
    val port: Int,
    val isTv: Boolean,
    val freeSpaceBytes: Long,
    val lastSeen: Long = System.currentTimeMillis(),
    val pairingKey: String = ""
) {
    val freeSpaceLabel: String
        get() = NetworkUtils.formatBytes(freeSpaceBytes)
}

class DeviceDiscovery(
    private val context: Context,
    private val myId: String,
    private val deviceNameProvider: () -> String,
    private val isTv: Boolean,
    private val transferPort: Int = 8080
) {
    companion object {
        private const val DISCOVERY_PORT = 45678
        private const val MAGIC_HEADER = "LOCALDROP_V1"
        private const val MAGIC_BYE = "LOCALDROP_BYE"
        private const val TIMEOUT_MS = 5000L
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val peerMap = ConcurrentHashMap<String, DiscoveredDevice>()

    private val _devices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val devices: StateFlow<List<DiscoveredDevice>> = _devices.asStateFlow()

    private var listenSocket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile
    private var isRunning = false

    private fun acquireMulticastLock() {
        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            if (multicastLock == null) {
                multicastLock = wm.createMulticastLock("LocalDrop::DiscoveryMulticastLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (_: Exception) {
        }
    }

    fun start() {
        if (isRunning) return
        isRunning = true
        acquireMulticastLock()

        scope.launch {
            try {
                val socket = DatagramSocket(DISCOVERY_PORT).apply {
                    broadcast = true
                    reuseAddress = true
                }
                listenSocket = socket
                val buffer = ByteArray(1024)

                while (isActive && isRunning) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val message = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val senderIp = packet.address.hostAddress ?: continue
                    parseBeacon(message, senderIp)
                }
            } catch (_: Exception) {
            }
        }

        scope.launch {
            while (isActive && isRunning) {
                sendBeacon()
                pruneStaleDevices()
                delay(1500L)
            }
        }
    }

    fun stop() {
        if (!isRunning) return
        isRunning = false
        // Envia sinal de saída para remover imediatamente da lista dos outros aparelhos
        CoroutineScope(Dispatchers.IO).launch {
            sendBye()
        }
        try {
            listenSocket?.close()
        } catch (_: Exception) {
        }
        listenSocket = null
        releaseMulticastLock()
        scope.coroutineContext.cancelChildren()
    }

    private fun sendBeacon() {
        try {
            val safeName = deviceNameProvider().replace("|", " ").trim()
            val freeBytes = NetworkUtils.getFreeSpaceBytes()
            val payload = "$MAGIC_HEADER|$myId|$safeName|$isTv|$freeBytes|$transferPort"
            sendUdpBroadcast(payload)
        } catch (_: Exception) {
        }
    }

    private fun sendBye() {
        try {
            sendUdpBroadcast("$MAGIC_BYE|$myId")
        } catch (_: Exception) {
        }
    }

    private fun sendUdpBroadcast(payload: String) {
        val data = payload.toByteArray(Charsets.UTF_8)
        DatagramSocket().use { socket ->
            socket.broadcast = true
            val packet = DatagramPacket(
                data,
                data.size,
                InetAddress.getByName("255.255.255.255"),
                DISCOVERY_PORT
            )
            socket.send(packet)
        }
    }

    private fun parseBeacon(message: String, senderIp: String) {
        val parts = message.split("|")
        if (parts.size < 2) return

        if (parts[0] == MAGIC_BYE) {
            if (parts[1] != myId && peerMap.remove(senderIp) != null) {
                emitSortedList()
            }
            return
        }

        if (parts.size < 6 || parts[0] != MAGIC_HEADER) return
        val peerId = parts[1]
        if (peerId == myId) return

        val peerName = parts[2]
        val peerIsTv = parts[3].toBoolean()
        val peerFreeSpace = parts[4].toLongOrNull() ?: 0L
        val peerPort = parts[5].toIntOrNull() ?: 8080

        // Usa senderIp como chave única para evitar qualquer duplicação do mesmo dispositivo
        peerMap[senderIp] = DiscoveredDevice(
            id = senderIp,
            name = peerName,
            ip = senderIp,
            port = peerPort,
            isTv = peerIsTv,
            freeSpaceBytes = peerFreeSpace,
            lastSeen = System.currentTimeMillis()
        )
        emitSortedList()
    }

    private fun pruneStaleDevices() {
        val now = System.currentTimeMillis()
        var changed = false
        val iterator = peerMap.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now - entry.value.lastSeen > TIMEOUT_MS) {
                iterator.remove()
                changed = true
            }
        }
        if (changed) emitSortedList()
    }

    private fun emitSortedList() {
        _devices.value = peerMap.values.sortedBy { it.name.lowercase() }
    }
}
