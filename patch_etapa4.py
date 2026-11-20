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


# 1. PrefsManager.kt: ID persistente, chave do QR Code e lista de dispositivos confiáveis
apply_patch(
    "app/src/main/java/com/localdrop/app/storage/PrefsManager.kt",
    [
        (
            """import com.localdrop.app.ui.theme.VisualProfile""",
            """import com.localdrop.app.ui.theme.VisualProfile
import java.util.UUID""",
        ),
        (
            """    fun isAutoAccept(): Boolean = prefs.getBoolean("auto_accept", false)

    fun setAutoAccept(enabled: Boolean) {
        prefs.edit().putBoolean("auto_accept", enabled).apply()
    }
}""",
            """    fun isAutoAccept(): Boolean = prefs.getBoolean("auto_accept", false)

    fun setAutoAccept(enabled: Boolean) {
        prefs.edit().putBoolean("auto_accept", enabled).apply()
    }

    fun getDeviceId(): String {
        val existing = prefs.getString("device_id", null)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString().replace("-", "").take(12)
        prefs.edit().putString("device_id", generated).apply()
        return generated
    }

    fun getPairingKey(): String {
        val existing = prefs.getString("pairing_key", null)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString().replace("-", "").take(10)
        prefs.edit().putString("pairing_key", generated).apply()
        return generated
    }

    fun isTrustedDevice(deviceId: String): Boolean {
        if (deviceId.isBlank()) return false
        val trusted = prefs.getStringSet("trusted_device_ids", emptySet()) ?: emptySet()
        return deviceId in trusted
    }

    fun addTrustedDevice(deviceId: String) {
        if (deviceId.isBlank()) return
        val updated = (prefs.getStringSet("trusted_device_ids", emptySet()) ?: emptySet()).toMutableSet()
        if (updated.add(deviceId)) {
            prefs.edit().putStringSet("trusted_device_ids", updated).apply()
        }
    }
}""",
        ),
    ],
)

# 2. DeviceDiscovery.kt: usa ID persistente e adiciona pairingKey opcional no DiscoveredDevice
apply_patch(
    "app/src/main/java/com/localdrop/app/network/DeviceDiscovery.kt",
    [
        (
            """import java.net.InetAddress
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap""",
            """import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap""",
        ),
        (
            """    val freeSpaceBytes: Long,
    val lastSeen: Long = System.currentTimeMillis()
) {""",
            """    val freeSpaceBytes: Long,
    val lastSeen: Long = System.currentTimeMillis(),
    val pairingKey: String = ""
) {""",
        ),
        (
            """class DeviceDiscovery(
    private val context: Context,
    private val deviceNameProvider: () -> String,
    private val isTv: Boolean,
    private val transferPort: Int = 8080
) {""",
            """class DeviceDiscovery(
    private val context: Context,
    private val myId: String,
    private val deviceNameProvider: () -> String,
    private val isTv: Boolean,
    private val transferPort: Int = 8080
) {""",
        ),
        (
            """    private val myId = UUID.randomUUID().toString().take(8)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())""",
            """    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())""",
        ),
    ],
)

# 3. TransferEngine.kt: validação de dispositivo confiável e chave do QR Code no protocolo V2
apply_patch(
    "app/src/main/java/com/localdrop/app/network/TransferEngine.kt",
    [
        (
            """class TransferEngine(
    private val context: Context,
    private val myDeviceNameProvider: () -> String,
    private val port: Int = 8080,
    private val isAutoAcceptEnabled: () -> Boolean
) {
    companion object {
        private const val TYPE_FILES = 1
        private const val BUFFER_SIZE = 256 * 1024
        private const val MAX_RECENT_ITEMS = 3
    }""",
            """class TransferEngine(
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
    }""",
        ),
        (
            """                    if (type == TYPE_FILES) {
                        val fileCount = input.readInt()
                        val totalBytes = input.readLong()

                        val accepted = if (isAutoAcceptEnabled()) {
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
                            decision.await()
                        }""",
            """                    if (type == TYPE_FILES || type == TYPE_FILES_V2) {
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
                        }""",
        ),
        (
            """                    output.writeInt(TYPE_FILES)
                    output.writeUTF(myDeviceNameProvider())
                    output.writeInt(files.size)
                    output.writeLong(totalBytes)
                    output.flush()""",
            """                    output.writeInt(TYPE_FILES_V2)
                    output.writeUTF(myDeviceNameProvider())
                    output.writeUTF(myDeviceId)
                    output.writeUTF(device.pairingKey)
                    output.writeInt(files.size)
                    output.writeLong(totalBytes)
                    output.flush()""",
        ),
    ],
)

# 4. MainActivity.kt: lê chave do QR Code e conecta ID/confiança ao Discovery e TransferEngine
apply_patch(
    "app/src/main/java/com/localdrop/app/MainActivity.kt",
    [
        (
            """    private val qrScannerLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents ?: return@registerForActivityResult
        val cleaned = contents.removePrefix("localdrop://").trim()
        val ip = cleaned.substringBefore(":")
        val port = cleaned.substringAfter(":", "8080").toIntOrNull() ?: 8080
        if (ip.isNotBlank()) {
            val scannedDevice = DiscoveredDevice(
                id = "qr_$ip",
                name = "TV ($ip)",
                ip = ip,
                port = port,
                isTv = true,
                freeSpaceBytes = 0L
            )""",
            """    private val qrScannerLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents ?: return@registerForActivityResult
        val cleaned = contents.removePrefix("localdrop://").trim()
        val hostPart = cleaned.substringBefore("?")
        val queryPart = cleaned.substringAfter("?", "")
        val qrKey = queryPart.split("&")
            .firstOrNull { it.startsWith("key=") }
            ?.removePrefix("key=")
            .orEmpty()
        val ip = hostPart.substringBefore(":")
        val port = hostPart.substringAfter(":", "8080").toIntOrNull() ?: 8080
        if (ip.isNotBlank()) {
            val scannedDevice = DiscoveredDevice(
                id = "qr_$ip",
                name = "TV ($ip)",
                ip = ip,
                port = port,
                isTv = true,
                freeSpaceBytes = 0L,
                pairingKey = qrKey
            )""",
        ),
        (
            """        discovery = DeviceDiscovery(
            context = applicationContext,
            deviceNameProvider = { currentDeviceName },
            isTv = isTv
        )
        transferEngine = TransferEngine(
            context = applicationContext,
            myDeviceNameProvider = { currentDeviceName },
            isAutoAcceptEnabled = { autoAcceptFlag }
        )""",
            """        val myDeviceId = prefs.getDeviceId()
        val myPairingKey = prefs.getPairingKey()

        discovery = DeviceDiscovery(
            context = applicationContext,
            myId = myDeviceId,
            deviceNameProvider = { currentDeviceName },
            isTv = isTv
        )
        transferEngine = TransferEngine(
            context = applicationContext,
            myDeviceId = myDeviceId,
            myPairingKey = myPairingKey,
            myDeviceNameProvider = { currentDeviceName },
            isAutoAcceptEnabled = { autoAcceptFlag },
            isTrustedDevice = { id -> prefs.isTrustedDevice(id) },
            onTrustDevice = { id -> prefs.addTrustedDevice(id) }
        )""",
        ),
        (
            """                    HomeScreen(
                        strings = strings,
                        deviceName = deviceName,
                        isTv = isTv,
                        isLocalNetworkConnected = isLocalNet,
                        localIp = localIp,
                        freeSpaceLabel = freeSpaceLabel,""",
            """                    HomeScreen(
                        strings = strings,
                        deviceName = deviceName,
                        isTv = isTv,
                        isLocalNetworkConnected = isLocalNet,
                        localIp = localIp,
                        pairingKey = myPairingKey,
                        freeSpaceLabel = freeSpaceLabel,""",
        ),
    ],
)

# 5. HomeScreen.kt: inclui ?key=... no QR Code
apply_patch(
    "app/src/main/java/com/localdrop/app/ui/screens/HomeScreen.kt",
    [
        (
            """@Composable
fun HomeScreen(
    strings: AppStrings,
    deviceName: String,
    isTv: Boolean,
    isLocalNetworkConnected: Boolean,
    localIp: String,
    freeSpaceLabel: String,""",
            """@Composable
fun HomeScreen(
    strings: AppStrings,
    deviceName: String,
    isTv: Boolean,
    isLocalNetworkConnected: Boolean,
    localIp: String,
    pairingKey: String,
    freeSpaceLabel: String,""",
        ),
        (
            """    if (showIpQrDialog) {
        val qrBitmap = remember(localIp) {
            QrCodeGenerator.generate("localdrop://$localIp:8080")
        }""",
            """    if (showIpQrDialog) {
        val qrBitmap = remember(localIp, pairingKey) {
            QrCodeGenerator.generate("localdrop://$localIp:8080?key=$pairingKey")
        }""",
        ),
    ],
)

# 6. app/build.gradle.kts: ativa R8 (redução de tamanho + ofuscação) no build release
apply_patch(
    "app/build.gradle.kts",
    [
        (
            """    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(""",
            """    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(""",
        ),
    ],
)

# 7. app/proguard-rules.pro: reforça ofuscação e protege classes do leitor de QR Code
proguard_path = BASE / "app/proguard-rules.pro"
rules_block = """
# --- LocalDrop R8 Hardening ---
-repackageclasses 'o'
-allowaccessmodification
-renamesourcefileattribute SourceFile

# Remove logs de depuração no release
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Mantém classes necessárias do leitor de QR Code (ZXing / JourneyApps)
-keep class com.journeyapps.barcodescanner.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
"""

existing_rules = proguard_path.read_text(encoding="utf-8") if proguard_path.exists() else ""
if "# --- LocalDrop R8 Hardening ---" not in existing_rules:
    proguard_path.write_text(existing_rules.rstrip() + "\n" + rules_block, encoding="utf-8")
    print("OK: app/proguard-rules.pro")
else:
    print("OK: app/proguard-rules.pro (regras já presentes)")
