package br.com.rmax9k.intela.network

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import br.com.rmax9k.intela.storage.DownloadSaver
import br.com.rmax9k.intela.storage.ReceivedFileItem
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

data class OutgoingFile(
    val uri: Uri,
    val name: String,
    val relativeFolder: String,
    val sizeBytes: Long
)

data class IncomingRequest(
    val senderName: String,
    val fileCount: Int,
    val totalBytes: Long,
    val onDecision: (Boolean) -> Unit
)

data class TransferState(
    val isActive: Boolean = false,
    val isSending: Boolean = false,
    val peerName: String = "",
    val currentFileName: String = "",
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val speedMBps: Double = 0.0,
    val statusMessage: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0L) (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

class TransferEngine(
    private val context: Context,
    private val myDeviceId: String,
    private val myPairingKey: String,
    private val myDeviceNameProvider: () -> String,
    private val port: Int = 8080,
    private val isAutoAcceptEnabled: () -> Boolean,
    private val isTrustedDevice: (String) -> Boolean,
    private val onTrustDevice: (String) -> Unit
) {
    companion object {
        private const val TYPE_FILES = 1
        private const val TYPE_FILES_V2 = 2
        private const val BUFFER_SIZE = 256 * 1024
        private const val MAX_RECENT_ITEMS = 3
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var serverSocket: ServerSocket? = null
    private var activeJob: Job? = null
    @Volatile
    private var isRunning = false

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    private val _transferState = MutableStateFlow(TransferState())
    val transferState: StateFlow<TransferState> = _transferState.asStateFlow()

    private val _incomingRequest = MutableStateFlow<IncomingRequest?>(null)
    val incomingRequest: StateFlow<IncomingRequest?> = _incomingRequest.asStateFlow()

    private val _receivedFiles = MutableStateFlow<List<ReceivedFileItem>>(emptyList())
    val receivedFiles: StateFlow<List<ReceivedFileItem>> = _receivedFiles.asStateFlow()

    private fun acquireLocks() {
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (wakeLock == null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LocalDrop::TransferWakeLock")
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(30 * 60 * 1000L)
            }

            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            if (wifiLock == null) {
                @Suppress("DEPRECATION")
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "LocalDrop::TransferWifiLock")
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseLocks() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
            if (wifiLock?.isHeld == true) wifiLock?.release()
        } catch (_: Exception) {
        }
    }

    fun startServer() {
        if (isRunning) return
        isRunning = true

        scope.launch {
            try {
                val server = ServerSocket(port).apply { reuseAddress = true }
                serverSocket = server
                while (isActive && isRunning) {
                    val client = server.accept()
                    client.tcpNoDelay = true
                    client.receiveBufferSize = BUFFER_SIZE
                    handleIncomingClient(client)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun stopServer() {
        isRunning = false
        releaseLocks()
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        scope.coroutineContext.cancelChildren()
    }

    fun cancelActiveTransfer() {
        activeJob?.cancel()
        releaseLocks()
        _transferState.value = TransferState(statusMessage = "Transferência cancelada")
    }

    fun clearStatusMessage() {
        _transferState.value = _transferState.value.copy(statusMessage = null)
    }

    private fun calculateSpeedMBps(bytes: Long, startTimeMs: Long, nowMs: Long): Double {
        val elapsedSec = ((nowMs - startTimeMs).coerceAtLeast(1L)) / 1000.0
        return (bytes / (1024.0 * 1024.0)) / elapsedSec
    }

    fun recordReceivedItem(item: ReceivedFileItem) {
        addRecentItem(item)
    }

    private fun addRecentItem(item: ReceivedFileItem) {
        _receivedFiles.value = (listOf(item) + _receivedFiles.value).take(MAX_RECENT_ITEMS)
    }

    private fun handleIncomingClient(socket: Socket) {
        if (activeJob?.isActive == true) {
            try {
                socket.close()
            } catch (_: Exception) {
            }
            return
        }
        activeJob = scope.launch {
            acquireLocks()
            try {
                socket.use { s ->
                    val input = DataInputStream(BufferedInputStream(s.getInputStream(), BUFFER_SIZE))
                    val output = DataOutputStream(BufferedOutputStream(s.getOutputStream()))

                    val type = input.readInt()
                    val senderName = input.readUTF()

                    if (type == TYPE_FILES || type == TYPE_FILES_V2) {
                        val senderId = if (type == TYPE_FILES_V2) input.readUTF() else ""
                        val providedKey = if (type == TYPE_FILES_V2) input.readUTF() else ""
                        val fileCount = input.readInt()
                        val totalBytes = input.readLong()

                        val hasValidKey = providedKey.isNotBlank() && providedKey == myPairingKey
                        val trusted = senderId.isNotBlank() && isTrustedDevice(senderId)
                        if (hasValidKey && senderId.isNotBlank()) {
                            onTrustDevice(senderId)
                        }

                        val accepted = if (isAutoAcceptEnabled() && (trusted || hasValidKey)) {
                            true
                        } else {
                            val decision = CompletableDeferred<Boolean>()
                            _incomingRequest.value = IncomingRequest(
                                senderName = senderName,
                                fileCount = fileCount,
                                totalBytes = totalBytes,
                                onDecision = { allow ->
                                    _incomingRequest.value = null
                                    decision.complete(allow)
                                }
                            )
                            val userAllowed = decision.await()
                            if (userAllowed && senderId.isNotBlank()) {
                                onTrustDevice(senderId)
                            }
                            userAllowed
                        }

                        output.writeBoolean(accepted)
                        output.flush()

                        if (!accepted) return@launch

                        // Exibe imediatamente o cartão de progresso no receptor
                        _transferState.value = TransferState(
                            isActive = true,
                            isSending = false,
                            peerName = senderName,
                            currentFileName = "...",
                            currentIndex = 1,
                            totalCount = fileCount,
                            bytesTransferred = 0L,
                            totalBytes = totalBytes,
                            speedMBps = 0.0
                        )

                        var totalRead = 0L
                        val startTime = System.currentTimeMillis()
                        val buffer = ByteArray(BUFFER_SIZE)
                        var detectedRootFolder: String? = null
                        val looseFiles = mutableListOf<ReceivedFileItem>()

                        for (index in 1..fileCount) {
                            val relativeFolder = input.readUTF()
                            val fileName = input.readUTF()
                            val fileSize = input.readLong()

                            if (relativeFolder.isNotBlank() && detectedRootFolder == null) {
                                detectedRootFolder = relativeFolder.substringBefore('/')
                            }

                            _transferState.value = _transferState.value.copy(
                                isActive = true,
                                isSending = false,
                                currentFileName = fileName,
                                currentIndex = index
                            )

                            val target = DownloadSaver.openDownloadStream(context, fileName, relativeFolder)
                            try {
                                target.outputStream.use { fileOut ->
                                    var remaining = fileSize
                                    var lastUiUpdate = 0L

                                    while (remaining > 0L) {
                                        ensureActive()
                                        val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                                        val read = input.read(buffer, 0, toRead)
                                        if (read == -1) throw IllegalStateException("Conexão encerrada antes do fim")

                                        fileOut.write(buffer, 0, read)
                                        remaining -= read
                                        totalRead += read

                                        val now = System.currentTimeMillis()
                                        if (now - lastUiUpdate > 120L || remaining == 0L) {
                                            lastUiUpdate = now
                                            val speedMBps = calculateSpeedMBps(totalRead, startTime, now)
                                            _transferState.value = TransferState(
                                                isActive = true,
                                                isSending = false,
                                                peerName = senderName,
                                                currentFileName = fileName,
                                                currentIndex = index,
                                                totalCount = fileCount,
                                                bytesTransferred = totalRead,
                                                totalBytes = totalBytes,
                                                speedMBps = speedMBps
                                            )
                                        }
                                    }
                                }
                                target.finalize()
                            } catch (t: Throwable) {
                                target.abort()
                                throw t
                            }

                            if (relativeFolder.isBlank()) {
                                looseFiles.add(
                                    ReceivedFileItem(
                                        name = fileName,
                                        sizeBytes = fileSize,
                                        uri = target.uri,
                                        isFolder = false
                                    )
                                )
                            }
                        }

                        if (detectedRootFolder != null) {
                            addRecentItem(
                                ReceivedFileItem(
                                    name = detectedRootFolder,
                                    sizeBytes = totalBytes,
                                    isFolder = true,
                                    folderRelativePath = detectedRootFolder,
                                    fileCount = fileCount
                                )
                            )
                        } else {
                            looseFiles.forEach { addRecentItem(it) }
                        }

                        _transferState.value = TransferState(
                            isActive = false,
                            statusMessage = null
                        )
                    }
                }
            } catch (_: CancellationException) {
                _transferState.value = TransferState(statusMessage = "Recebimento cancelado")
            } catch (e: Exception) {
                _transferState.value = TransferState(statusMessage = "Erro ao receber: ${e.message}")
            } finally {
                _incomingRequest.value = null
                releaseLocks()
            }
        }
    }

    fun sendFiles(device: DiscoveredDevice, files: List<OutgoingFile>) {
        if (files.isEmpty() || activeJob?.isActive == true) return
        val totalBytes = files.sumOf { it.sizeBytes }

        if (device.freeSpaceBytes > 0L && totalBytes > device.freeSpaceBytes) {
            _transferState.value = TransferState(
                statusMessage = "Espaço insuficiente em ${device.name} (${device.freeSpaceLabel})"
            )
            return
        }

        activeJob = scope.launch {
            acquireLocks()
            try {
                _transferState.value = TransferState(
                    isActive = true,
                    isSending = true,
                    peerName = device.name,
                    currentFileName = "Aguardando aceitação...",
                    currentIndex = 0,
                    totalCount = files.size,
                    totalBytes = totalBytes
                )

                Socket().use { socket ->
                    socket.connect(InetSocketAddress(device.ip, device.port), 5000)
                    socket.tcpNoDelay = true
                    socket.sendBufferSize = BUFFER_SIZE

                    val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream(), BUFFER_SIZE))
                    val input = DataInputStream(socket.getInputStream())

                    output.writeInt(TYPE_FILES_V2)
                    output.writeUTF(myDeviceNameProvider())
                    output.writeUTF(myDeviceId)
                    output.writeUTF(device.pairingKey)
                    output.writeInt(files.size)
                    output.writeLong(totalBytes)
                    output.flush()

                    val accepted = input.readBoolean()
                    if (!accepted) {
                        _transferState.value = TransferState(statusMessage = "${device.name} recusou o envio")
                        return@launch
                    }

                    var totalSent = 0L
                    val startTime = System.currentTimeMillis()
                    val buffer = ByteArray(BUFFER_SIZE)

                    files.forEachIndexed { idx, file ->
                        output.writeUTF(file.relativeFolder)
                        output.writeUTF(file.name)
                        output.writeLong(file.sizeBytes)

                        context.contentResolver.openInputStream(file.uri)?.use { fileIn ->
                            var lastUiUpdate = 0L
                            while (true) {
                                ensureActive()
                                val read = fileIn.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                totalSent += read

                                val now = System.currentTimeMillis()
                                if (now - lastUiUpdate > 120L) {
                                    lastUiUpdate = now
                                    val speedMBps = calculateSpeedMBps(totalSent, startTime, now)
                                    _transferState.value = TransferState(
                                        isActive = true,
                                        isSending = true,
                                        peerName = device.name,
                                        currentFileName = file.name,
                                        currentIndex = idx + 1,
                                        totalCount = files.size,
                                        bytesTransferred = totalSent,
                                        totalBytes = totalBytes,
                                        speedMBps = speedMBps
                                    )
                                }
                            }
                        }
                        output.flush()
                    }
                }

                _transferState.value = TransferState(
                    isActive = false,
                    statusMessage = "Envio concluído para ${device.name}"
                )
            } catch (_: CancellationException) {
                _transferState.value = TransferState(statusMessage = "Envio cancelado")
            } catch (e: Exception) {
                _transferState.value = TransferState(statusMessage = "Erro no envio: ${e.message}")
            } finally {
                releaseLocks()
            }
        }
    }

    fun resolveSingleUris(uris: List<Uri>): List<OutgoingFile> {
        val result = mutableListOf<OutgoingFile>()
        val resolver = context.contentResolver
        for (uri in uris) {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0) ?: "arquivo_${System.currentTimeMillis()}"
                        val size = cursor.getLong(1)
                        result.add(OutgoingFile(uri, name, "", size))
                    }
                }
        }
        return result
    }

    fun resolveFolderTree(treeUri: Uri): List<OutgoingFile> {
        val result = mutableListOf<OutgoingFile>()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootName = rootDocId.substringAfterLast('/').substringAfterLast(':')
        collectTreeRecursive(treeUri, rootDocId, rootName, result)
        return result
    }

    private fun collectTreeRecursive(
        treeUri: Uri,
        parentDocId: String,
        currentRelPath: String,
        out: MutableList<OutgoingFile>
    ) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0)
                val name = cursor.getString(1) ?: continue
                val mime = cursor.getString(2) ?: ""
                val size = cursor.getLong(3)

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    val nextPath = if (currentRelPath.isEmpty()) name else "$currentRelPath/$name"
                    collectTreeRecursive(treeUri, docId, nextPath, out)
                } else {
                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    out.add(OutgoingFile(fileUri, name, currentRelPath, size))
                }
            }
        }
    }
}
