from pathlib import Path

BASE = Path("/home/rhaoni/LocalDrop")


def apply_patch(rel_path: str, replacements: list[tuple[str, str]]) -> None:
    file_path = BASE / rel_path
    assert file_path.exists(), f"Arquivo não encontrado: {file_path}"
    content = file_path.read_text(encoding="utf-8")

    for old, new in replacements:
        assert old in content, f"Trecho não encontrado em {rel_path}:\n{old}"
        content = content.replace(old, new, 1)

    file_path.write_text(content, encoding="utf-8")
    print(f"OK: {rel_path}")


# 1. DownloadSaver.kt: sanitização contra Path Traversal + abort() para limpar arquivos incompletos
apply_patch(
    "app/src/main/java/com/localdrop/app/storage/DownloadSaver.kt",
    [
        (
            """    data class SavedTarget(
        val outputStream: OutputStream,
        val uri: Uri?,
        val finalize: () -> Unit
    )

    fun openDownloadStream(
        context: Context,
        fileName: String,
        relativeSubFolder: String = ""
    ): SavedTarget {
        val cleanSub = relativeSubFolder
            .replace("\\\\", "/")
            .trim('/')""",
            """    data class SavedTarget(
        val outputStream: OutputStream,
        val uri: Uri?,
        val finalize: () -> Unit,
        val abort: () -> Unit = {}
    )

    fun openDownloadStream(
        context: Context,
        fileName: String,
        relativeSubFolder: String = ""
    ): SavedTarget {
        val safeFileName = fileName
            .replace("\\\\", "_")
            .replace("/", "_")
            .replace("..", "_")
            .trim()
            .ifBlank { "arquivo_${System.currentTimeMillis()}" }

        val cleanSub = relativeSubFolder
            .replace("\\\\", "/")
            .split("/")
            .filter { it.isNotBlank() && it != "." && it != ".." }
            .joinToString("/")""",
        ),
        (
            """            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)""",
            """            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeFileName)""",
        ),
        (
            """            SavedTarget(
                outputStream = stream,
                uri = uri,
                finalize = {
                    val done = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(uri, done, null, null)
                }
            )""",
            """            SavedTarget(
                outputStream = stream,
                uri = uri,
                finalize = {
                    val done = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(uri, done, null, null)
                },
                abort = {
                    try {
                        resolver.delete(uri, null, null)
                    } catch (_: Exception) {
                    }
                }
            )""",
        ),
        (
            """            val outFile = File(targetDir, fileName)
            val stream = FileOutputStream(outFile)
            SavedTarget(
                outputStream = stream,
                uri = Uri.fromFile(outFile),
                finalize = {}
            )""",
            """            val outFile = File(targetDir, safeFileName)
            val stream = FileOutputStream(outFile)
            SavedTarget(
                outputStream = stream,
                uri = Uri.fromFile(outFile),
                finalize = {},
                abort = {
                    try {
                        if (outFile.exists()) outFile.delete()
                    } catch (_: Exception) {
                    }
                }
            )""",
        ),
    ],
)

# 2. TransferEngine.kt: trava de transferência simultânea + limpeza de arquivo ao cancelar/falhar
apply_patch(
    "app/src/main/java/com/localdrop/app/network/TransferEngine.kt",
    [
        (
            """    private fun handleIncomingClient(socket: Socket) {
        activeJob = scope.launch {""",
            """    private fun handleIncomingClient(socket: Socket) {
        if (activeJob?.isActive == true) {
            try {
                socket.close()
            } catch (_: Exception) {
            }
            return
        }
        activeJob = scope.launch {""",
        ),
        (
            """                            val target = DownloadSaver.openDownloadStream(context, fileName, relativeFolder)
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
                                        val elapsedSec = ((now - startTime).coerceAtLeast(1L)) / 1000.0
                                        val speedMBps = (totalRead / (1024.0 * 1024.0)) / elapsedSec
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
                            target.finalize()""",
            """                            val target = DownloadSaver.openDownloadStream(context, fileName, relativeFolder)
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
                                            val elapsedSec = ((now - startTime).coerceAtLeast(1L)) / 1000.0
                                            val speedMBps = (totalRead / (1024.0 * 1024.0)) / elapsedSec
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
                            }""",
        ),
        (
            """    fun sendFiles(device: DiscoveredDevice, files: List<OutgoingFile>) {
        if (files.isEmpty()) return""",
            """    fun sendFiles(device: DiscoveredDevice, files: List<OutgoingFile>) {
        if (files.isEmpty() || activeJob?.isActive == true) return""",
        ),
    ],
)

# 3. MainActivity.kt: resolução de arquivos/pastas em Dispatchers.IO + atualização controlada do ForegroundService
apply_patch(
    "app/src/main/java/com/localdrop/app/MainActivity.kt",
    [
        (
            """import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch""",
            """import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch""",
        ),
        (
            """    private val pickFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val target = pendingTargetDevice ?: return@registerForActivityResult
        if (uris.isNotEmpty()) {
            val files = transferEngine.resolveSingleUris(uris)
            transferEngine.sendFiles(target, files)
        }
    }

    private val pickFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val target = pendingTargetDevice ?: return@registerForActivityResult
        if (treeUri != null) {
            val files = transferEngine.resolveFolderTree(treeUri)
            transferEngine.sendFiles(target, files)
        }
    }""",
            """    private val pickFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val target = pendingTargetDevice ?: return@registerForActivityResult
        if (uris.isNotEmpty()) {
            lifecycleScope.launch(Dispatchers.IO) {
                val files = transferEngine.resolveSingleUris(uris)
                transferEngine.sendFiles(target, files)
            }
        }
    }

    private val pickFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val target = pendingTargetDevice ?: return@registerForActivityResult
        if (treeUri != null) {
            lifecycleScope.launch(Dispatchers.IO) {
                val files = transferEngine.resolveFolderTree(treeUri)
                transferEngine.sendFiles(target, files)
            }
        }
    }""",
        ),
        (
            """            if (sharedUrisState.isNotEmpty()) {
                val files = transferEngine.resolveSingleUris(sharedUrisState)
                sharedUrisState = emptyList()
                transferEngine.sendFiles(scannedDevice, files)
            } else {""",
            """            if (sharedUrisState.isNotEmpty()) {
                val urisToSend = sharedUrisState
                sharedUrisState = emptyList()
                lifecycleScope.launch(Dispatchers.IO) {
                    val files = transferEngine.resolveSingleUris(urisToSend)
                    transferEngine.sendFiles(scannedDevice, files)
                }
            } else {""",
        ),
        (
            """            // Atualiza ForegroundService e KEEP_SCREEN_ON durante transferências
            LaunchedEffect(transferState.isActive, transferState.bytesTransferred) {
                if (transferState.isActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val pct = (transferState.progress * 100).toInt()""",
            """            // Atualiza ForegroundService e KEEP_SCREEN_ON durante transferências
            val transferProgressPct = (transferState.progress * 100).toInt()
            LaunchedEffect(transferState.isActive, transferProgressPct, transferState.currentFileName) {
                if (transferState.isActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val pct = transferProgressPct""",
        ),
        (
            """                        onDeviceSelectedForShare = { device ->
                            val files = transferEngine.resolveSingleUris(sharedUrisState)
                            sharedUrisState = emptyList()
                            transferEngine.sendFiles(device, files)
                        },""",
            """                        onDeviceSelectedForShare = { device ->
                            val urisToSend = sharedUrisState
                            sharedUrisState = emptyList()
                            lifecycleScope.launch(Dispatchers.IO) {
                                val files = transferEngine.resolveSingleUris(urisToSend)
                                transferEngine.sendFiles(device, files)
                            }
                        },""",
        ),
    ],
)
