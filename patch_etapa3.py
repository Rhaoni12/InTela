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


# 1. AppStrings.kt: remove strings sem uso e adiciona textos que estavam fixos em português
apply_patch(
    "app/src/main/java/com/localdrop/app/ui/i18n/AppStrings.kt",
    [
        (
            """data class AppStrings(
    val readyOnNetwork: String,
    val freeSpace: String,""",
            """data class AppStrings(
    val freeSpace: String,""",
        ),
        (
            """    val notFoundFallback: String,
    val recentReceived: String,
    val openFolder: String,""",
            """    val notFoundFallback: String,
    val openFolder: String,""",
        ),
        (
            """    val scanTvQr: String,
    val wifiWarning: String,""",
            """    val scanTvQr: String,
    val scanQrPrompt: String,
    val manualDeviceLabel: String,
    val wifiWarning: String,""",
        ),
        (
            """    AppLanguage.PT_BR -> AppStrings(
        readyOnNetwork = "Online",
        freeSpace = "livres",""",
            """    AppLanguage.PT_BR -> AppStrings(
        freeSpace = "livres",""",
        ),
        (
            """        notFoundFallback = "Ver QR Code / IP",
        recentReceived = "Recebidos recentemente",
        openFolder = "Abrir pasta",""",
            """        notFoundFallback = "Ver QR Code / IP",
        openFolder = "Abrir pasta",""",
        ),
        (
            """        scanTvQr = "Escanear QR Code",
        wifiWarning = "Conecte-se à mesma rede Wi-Fi para encontrar dispositivos próximos.",""",
            """        scanTvQr = "Escanear QR Code",
        scanQrPrompt = "Aponte para o QR Code na tela da Smart TV",
        manualDeviceLabel = "Dispositivo",
        wifiWarning = "Conecte-se à mesma rede Wi-Fi para encontrar dispositivos próximos.",""",
        ),
        (
            """    AppLanguage.EN -> AppStrings(
        readyOnNetwork = "Online",
        freeSpace = "free",""",
            """    AppLanguage.EN -> AppStrings(
        freeSpace = "free",""",
        ),
        (
            """        notFoundFallback = "Show QR Code / IP",
        recentReceived = "Recently received",
        openFolder = "Open folder",""",
            """        notFoundFallback = "Show QR Code / IP",
        openFolder = "Open folder",""",
        ),
        (
            """        scanTvQr = "Scan QR Code",
        wifiWarning = "Connect to the same Wi-Fi network to find nearby devices.",""",
            """        scanTvQr = "Scan QR Code",
        scanQrPrompt = "Point at the QR Code on the Smart TV screen",
        manualDeviceLabel = "Device",
        wifiWarning = "Connect to the same Wi-Fi network to find nearby devices.",""",
        ),
        (
            """    AppLanguage.ES -> AppStrings(
        readyOnNetwork = "En línea",
        freeSpace = "libres",""",
            """    AppLanguage.ES -> AppStrings(
        freeSpace = "libres",""",
        ),
        (
            """        notFoundFallback = "Ver QR / IP",
        recentReceived = "Recibidos recientemente",
        openFolder = "Abrir carpeta",""",
            """        notFoundFallback = "Ver QR / IP",
        openFolder = "Abrir carpeta",""",
        ),
        (
            """        scanTvQr = "Escanear código QR",
        wifiWarning = "Conéctate a la misma red Wi-Fi para encontrar dispositivos cercanos.",""",
            """        scanTvQr = "Escanear código QR",
        scanQrPrompt = "Apunta al código QR en la pantalla del Smart TV",
        manualDeviceLabel = "Dispositivo",
        wifiWarning = "Conéctate a la misma red Wi-Fi para encontrar dispositivos cercanos.",""",
        ),
    ],
)

# 2. MainActivity.kt: remove inicialização duplicada no onCreate e traduz textos fixos
apply_patch(
    "app/src/main/java/com/localdrop/app/MainActivity.kt",
    [
        (
            """        discovery.start()
        transferEngine.startServer()

        setContent {""",
            """        setContent {""",
        ),
        (
            """                    val title = if (transferState.isSending) {
                        "Enviando para ${transferState.peerName}"
                    } else {
                        "Recebendo de ${transferState.peerName}"
                    }""",
            """                    val title = if (transferState.isSending) {
                        "${strings.sendingTo} ${transferState.peerName}"
                    } else {
                        "${strings.receivingFrom} ${transferState.peerName}"
                    }""",
        ),
        (
            """                            val options = ScanOptions().apply {
                                setPrompt("Aponte para o QR Code na tela da Smart TV")""",
            """                            val options = ScanOptions().apply {
                                setPrompt(strings.scanQrPrompt)""",
        ),
    ],
)

# 3. HomeScreen.kt: remove take(3) duplicado e usa rótulo traduzido para IP manual
apply_patch(
    "app/src/main/java/com/localdrop/app/ui/screens/HomeScreen.kt",
    [
        (
            """    val topThreeReceived = remember(receivedFiles) { receivedFiles.take(3) }

    Column(""",
            """    Column(""",
        ),
        (
            """                    ActivityAndReceivedContent(
                        strings = strings,
                        transferState = transferState,
                        receivedFiles = topThreeReceived,""",
            """                    ActivityAndReceivedContent(
                        strings = strings,
                        transferState = transferState,
                        receivedFiles = receivedFiles,""",
        ),
        (
            """                    ActivityAndReceivedContent(
                        strings = strings,
                        transferState = transferState,
                        receivedFiles = topThreeReceived,""",
            """                    ActivityAndReceivedContent(
                        strings = strings,
                        transferState = transferState,
                        receivedFiles = receivedFiles,""",
        ),
        (
            """                            val manualDevice = DiscoveredDevice(
                                id = "manual_$ip",
                                name = "Dispositivo ($ip)",""",
            """                            val manualDevice = DiscoveredDevice(
                                id = "manual_$ip",
                                name = "${strings.manualDeviceLabel} ($ip)",""",
        ),
    ],
)

# 4. ProManager.kt: remove método sem uso
apply_patch(
    "app/src/main/java/com/localdrop/app/billing/ProManager.kt",
    [
        (
            """    fun unlockProForTesting() {
        isPro = true
    }

    fun lockProForTesting() {
        isPro = false
    }""",
            """    fun unlockProForTesting() {
        isPro = true
    }""",
        ),
    ],
)

# 5. TransferEngine.kt: extrai cálculo duplicado de velocidade para função auxiliar
apply_patch(
    "app/src/main/java/com/localdrop/app/network/TransferEngine.kt",
    [
        (
            """    fun clearStatusMessage() {
        _transferState.value = _transferState.value.copy(statusMessage = null)
    }""",
            """    fun clearStatusMessage() {
        _transferState.value = _transferState.value.copy(statusMessage = null)
    }

    private fun calculateSpeedMBps(bytes: Long, startTimeMs: Long, nowMs: Long): Double {
        val elapsedSec = ((nowMs - startTimeMs).coerceAtLeast(1L)) / 1000.0
        return (bytes / (1024.0 * 1024.0)) / elapsedSec
    }""",
        ),
        (
            """                                            lastUiUpdate = now
                                            val elapsedSec = ((now - startTime).coerceAtLeast(1L)) / 1000.0
                                            val speedMBps = (totalRead / (1024.0 * 1024.0)) / elapsedSec""",
            """                                            lastUiUpdate = now
                                            val speedMBps = calculateSpeedMBps(totalRead, startTime, now)""",
        ),
        (
            """                                    lastUiUpdate = now
                                    val elapsedSec = ((now - startTime).coerceAtLeast(1L)) / 1000.0
                                    val speedMBps = (totalSent / (1024.0 * 1024.0)) / elapsedSec""",
            """                                    lastUiUpdate = now
                                    val speedMBps = calculateSpeedMBps(totalSent, startTime, now)""",
        ),
    ],
)
