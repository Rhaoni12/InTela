package br.com.rmax9k.intela

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import br.com.rmax9k.intela.network.DeviceDiscovery
import br.com.rmax9k.intela.network.DiscoveredDevice
import br.com.rmax9k.intela.network.NetworkUtils
import br.com.rmax9k.intela.network.TransferEngine
import br.com.rmax9k.intela.network.TransferForegroundService
import br.com.rmax9k.intela.network.WebTransferServer
import br.com.rmax9k.intela.storage.FileOpener
import br.com.rmax9k.intela.storage.PrefsManager
import br.com.rmax9k.intela.ui.i18n.getStrings
import br.com.rmax9k.intela.ui.screens.AppearanceScreen
import br.com.rmax9k.intela.ui.screens.HomeScreen
import br.com.rmax9k.intela.ui.theme.LocalDropTheme
import br.com.rmax9k.intela.ui.theme.SurfaceMode
import br.com.rmax9k.intela.ui.theme.VisualProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var discovery: DeviceDiscovery
    private lateinit var transferEngine: TransferEngine
    private lateinit var webServer: WebTransferServer
    private var autoAcceptFlag = false
    private var currentDeviceName = ""
    private var currentSurfaceMode = SurfaceMode.LIGHT
    private var currentVisualProfile = VisualProfile.SOLARIS_DAYLIGHT
    private var pendingTargetDevice: DiscoveredDevice? = null
    private var backgroundGraceJob: Job? = null

    private var sharedUrisState by mutableStateOf<List<Uri>>(emptyList())

    private val runtimePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    private val pickFilesLauncher = registerForActivityResult(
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
    }

    private val pickWebFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            lifecycleScope.launch(Dispatchers.IO) {
                webServer.setSharedFiles(transferEngine.resolveSingleUris(uris))
            }
        }
    }

    private val pickWebFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            lifecycleScope.launch(Dispatchers.IO) {
                webServer.setSharedFiles(transferEngine.resolveFolderTree(treeUri))
            }
        }
    }

    private val qrScannerLauncher = registerForActivityResult(ScanContract()) { result ->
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
            )
            if (sharedUrisState.isNotEmpty()) {
                val urisToSend = sharedUrisState
                sharedUrisState = emptyList()
                lifecycleScope.launch(Dispatchers.IO) {
                    val files = transferEngine.resolveSingleUris(urisToSend)
                    transferEngine.sendFiles(scannedDevice, files)
                }
            } else {
                pendingTargetDevice = scannedDevice
                pickFilesLauncher.launch(arrayOf("*/*"))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        handleShareIntent(intent)

        val isTv = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        prefs = PrefsManager(applicationContext)
        currentDeviceName = prefs.getDeviceName(isTv)
        autoAcceptFlag = prefs.isAutoAccept()

        requestRuntimePermissions()

        val myDeviceId = prefs.getDeviceId()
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
        )

        webServer = WebTransferServer(
            context = applicationContext,
            deviceNameProvider = { currentDeviceName },
            surfaceModeProvider = { currentSurfaceMode },
            visualProfileProvider = { currentVisualProfile },
            onFileReceivedFromPc = { item -> transferEngine.recordReceivedItem(item) }
        )

        setContent {
            var deviceName by remember { mutableStateOf(currentDeviceName) }
            var appLanguage by remember { mutableStateOf(prefs.getLanguage()) }
            var surfaceMode by remember { mutableStateOf(prefs.getSurfaceMode()) }
            var visualProfile by remember { mutableStateOf(prefs.getVisualProfile()) }
            var autoAccept by remember { mutableStateOf(autoAcceptFlag) }
            var showSettings by remember { mutableStateOf(false) }
            var lastBackPressTime by remember { mutableLongStateOf(0L) }

            val strings = remember(appLanguage) { getStrings(appLanguage) }
            val devices by discovery.devices.collectAsState()
            val receivedFiles by transferEngine.receivedFiles.collectAsState()
            val transferState by transferEngine.transferState.collectAsState()
            val incomingRequest by transferEngine.incomingRequest.collectAsState()
            val isWebServerRunning by webServer.isRunning.collectAsState()
            val webSharedFiles by webServer.sharedFiles.collectAsState()

            // Atualiza ForegroundService e KEEP_SCREEN_ON durante transferências
            val transferProgressPct = (transferState.progress * 100).toInt()
            LaunchedEffect(transferState.isActive, transferProgressPct, transferState.currentFileName) {
                if (transferState.isActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val pct = transferProgressPct
                    val title = if (transferState.isSending) {
                        "${strings.sendingTo} ${transferState.peerName}"
                    } else {
                        "${strings.receivingFrom} ${transferState.peerName}"
                    }
                    TransferForegroundService.startOrUpdate(
                        applicationContext,
                        title,
                        "${transferState.currentFileName} ($pct%)",
                        pct
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    TransferForegroundService.stop(applicationContext)
                }
            }

            // Verifica Wi-Fi/Ethernet periodicamente
            var isLocalNet by remember { mutableStateOf(NetworkUtils.isLocalNetworkConnected(this@MainActivity)) }
            var localIp by remember { mutableStateOf(NetworkUtils.getLocalIpAddress()) }
            LaunchedEffect(Unit) {
                while (true) {
                    isLocalNet = NetworkUtils.isLocalNetworkConnected(this@MainActivity)
                    localIp = NetworkUtils.getLocalIpAddress()
                    delay(3000L)
                }
            }

            BackHandler(enabled = showSettings) { showSettings = false }

            BackHandler(enabled = !showSettings && isTv) {
                val now = System.currentTimeMillis()
                if (now - lastBackPressTime < 2000L) {
                    finish()
                } else {
                    lastBackPressTime = now
                    Toast.makeText(this@MainActivity, strings.pressBackAgainToExit, Toast.LENGTH_SHORT).show()
                }
            }

            val freeSpaceLabel = remember {
                NetworkUtils.formatBytes(NetworkUtils.getFreeSpaceBytes())
            }

            currentSurfaceMode = surfaceMode
            currentVisualProfile = visualProfile

            LocalDropTheme(
                surfaceMode = surfaceMode,
                visualProfile = visualProfile
            ) {
                Crossfade(targetState = showSettings, label = "screenTransition") { inSettings ->
                if (inSettings) {
                    AppearanceScreen(
                        strings = strings,
                        deviceName = deviceName,
                        currentLanguage = appLanguage,
                        currentSurface = surfaceMode,
                        currentProfile = visualProfile,
                        isTv = isTv,
                        autoAccept = autoAccept,
                        onChangeDeviceName = { newName ->
                            deviceName = newName
                            currentDeviceName = newName
                            prefs.setDeviceName(newName)
                        },
                        onSelectLanguage = { lang ->
                            appLanguage = lang
                            prefs.setLanguage(lang)
                        },
                        onSelectSurface = {
                            surfaceMode = it
                            prefs.setSurfaceMode(it)
                        },
                        onSelectProfile = {
                            visualProfile = it
                            prefs.setVisualProfile(it)
                        },
                        onToggleAutoAccept = {
                            autoAccept = it
                            autoAcceptFlag = it
                            prefs.setAutoAccept(it)
                        },
                        onBack = { showSettings = false }
                    )
                } else {
                    HomeScreen(
                        strings = strings,
                        deviceName = deviceName,
                        isTv = isTv,
                        isLocalNetworkConnected = isLocalNet,
                        localIp = localIp,
                        pairingKey = myPairingKey,
                        freeSpaceLabel = freeSpaceLabel,
                        devices = devices,
                        receivedFiles = receivedFiles,
                        pendingSharedCount = sharedUrisState.size,
                        transferState = transferState,
                        incomingRequest = incomingRequest,
                        onDeviceSelectedForShare = { device ->
                            val urisToSend = sharedUrisState
                            sharedUrisState = emptyList()
                            lifecycleScope.launch(Dispatchers.IO) {
                                val files = transferEngine.resolveSingleUris(urisToSend)
                                transferEngine.sendFiles(device, files)
                            }
                        },
                        onCancelPendingShare = { sharedUrisState = emptyList() },
                        onSendFilesClick = { device ->
                            pendingTargetDevice = device
                            pickFilesLauncher.launch(arrayOf("*/*"))
                        },
                        onSendFolderClick = { device ->
                            pendingTargetDevice = device
                            pickFolderLauncher.launch(null)
                        },
                        onScanQrClick = {
                            val options = ScanOptions().apply {
                                setPrompt(strings.scanQrPrompt)
                                setBeepEnabled(false)
                                setOrientationLocked(true)
                            }
                            qrScannerLauncher.launch(options)
                        },
                        onOpenReceivedItem = { item ->
                            FileOpener.openItem(this@MainActivity, item)
                        },
                        onCancelTransfer = { transferEngine.cancelActiveTransfer() },
                        isPcModeActive = isWebServerRunning,
                        pcSharedFilesCount = webSharedFiles.size,
                        onStartPcMode = { webServer.start() },
                        onStopPcMode = {
                            webServer.clearSharedFiles()
                            webServer.stop()
                        },
                        onPcShareFilesClick = { pickWebFilesLauncher.launch(arrayOf("*/*")) },
                        onPcShareFolderClick = { pickWebFolderLauncher.launch(null) },
                        onDismissStatus = { transferEngine.clearStatusMessage() },
                        onOpenSettings = { showSettings = true }
                    )
                }
                }

            }
        }
    }

    private fun requestRuntimePermissions() {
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) sharedUrisState = listOf(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!uris.isNullOrEmpty()) sharedUrisState = uris
            }
        }
    }

    override fun onStart() {
        super.onStart()
        backgroundGraceJob?.cancel()
        backgroundGraceJob = null
        discovery.start()
        transferEngine.startServer()
    }

    override fun onStop() {
        super.onStop()
        backgroundGraceJob?.cancel()
        backgroundGraceJob = lifecycleScope.launch {
            while (transferEngine.transferState.value.isActive) {
                delay(2000L)
            }
            delay(60_000L)
            if (!transferEngine.transferState.value.isActive) {
                discovery.stop()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        backgroundGraceJob?.cancel()
        discovery.stop()
        transferEngine.stopServer()
        webServer.stop()
        TransferForegroundService.stop(applicationContext)
    }
}
