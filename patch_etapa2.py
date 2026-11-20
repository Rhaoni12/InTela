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


# 1. AndroidManifest.xml: permissão de gravação para Android 8 e 9 (API 26-28)
apply_patch(
    "app/src/main/AndroidManifest.xml",
    [
        (
            '    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />',
            '    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />\n'
            '    <uses-permission\n'
            '        android:name="android.permission.WRITE_EXTERNAL_STORAGE"\n'
            '        android:maxSdkVersion="28" />',
        ),
    ],
)

# 2. DeviceDiscovery.kt: MulticastLock para melhorar descoberta UDP no Wi-Fi
apply_patch(
    "app/src/main/java/com/localdrop/app/network/DeviceDiscovery.kt",
    [
        (
            """package com.localdrop.app.network

import kotlinx.coroutines.*""",
            """package com.localdrop.app.network

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.*""",
        ),
        (
            """class DeviceDiscovery(
    private val deviceNameProvider: () -> String,
    private val isTv: Boolean,
    private val transferPort: Int = 8080
) {""",
            """class DeviceDiscovery(
    private val context: Context,
    private val deviceNameProvider: () -> String,
    private val isTv: Boolean,
    private val transferPort: Int = 8080
) {""",
        ),
        (
            """    private var listenSocket: DatagramSocket? = null
    @Volatile
    private var isRunning = false

    fun start() {
        if (isRunning) return
        isRunning = true""",
            """    private var listenSocket: DatagramSocket? = null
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
        acquireMulticastLock()""",
        ),
        (
            """        listenSocket = null
        scope.coroutineContext.cancelChildren()
    }""",
            """        listenSocket = null
        releaseMulticastLock()
        scope.coroutineContext.cancelChildren()
    }""",
        ),
    ],
)

# 3. MainActivity.kt: passa context ao DeviceDiscovery + solicita permissões em tempo de execução
apply_patch(
    "app/src/main/java/com/localdrop/app/MainActivity.kt",
    [
        (
            """import android.content.Intent""",
            """import android.Manifest
import android.content.Intent""",
        ),
        (
            """import androidx.core.view.WindowCompat""",
            """import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat""",
        ),
        (
            """    private var sharedUrisState by mutableStateOf<List<Uri>>(emptyList())""",
            """    private var sharedUrisState by mutableStateOf<List<Uri>>(emptyList())

    private val runtimePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }""",
        ),
        (
            """        discovery = DeviceDiscovery(
            deviceNameProvider = { currentDeviceName },
            isTv = isTv
        )""",
            """        requestRuntimePermissions()

        discovery = DeviceDiscovery(
            context = applicationContext,
            deviceNameProvider = { currentDeviceName },
            isTv = isTv
        )""",
        ),
        (
            """    override fun onNewIntent(intent: Intent) {""",
            """    private fun requestRuntimePermissions() {
        val missing = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
        if (missing.isNotEmpty()) {
            runtimePermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    override fun onNewIntent(intent: Intent) {""",
        ),
    ],
)

# 4. HomeScreen.kt: rolagem vertical nos painéis BentoPanel em telas grandes/TV
apply_patch(
    "app/src/main/java/com/localdrop/app/ui/screens/HomeScreen.kt",
    [
        (
            """                BentoPanel(
                    title = strings.nearbyDevices,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {""",
            """                BentoPanel(
                    title = strings.nearbyDevices,
                    scrollable = true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {""",
        ),
        (
            """                BentoPanel(
                    title = strings.activityTitle,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {""",
            """                BentoPanel(
                    title = strings.activityTitle,
                    scrollable = true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {""",
        ),
        (
            """@Composable
private fun BentoPanel(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {""",
            """@Composable
private fun BentoPanel(
    title: String,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
    ) {
        val panelColumnModifier = if (scrollable) {
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(18.dp)
        }
        Column(
            modifier = panelColumnModifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {""",
        ),
    ],
)
