package com.localdrop.app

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
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.localdrop.app.billing.ProManager
import com.localdrop.app.network.DeviceDiscovery
import com.localdrop.app.network.DiscoveredDevice
import com.localdrop.app.network.NetworkUtils
import com.localdrop.app.network.TransferEngine
import com.localdrop.app.network.TransferForegroundService
import com.localdrop.app.storage.FileOpener
import com.localdrop.app.storage.PrefsManager
import com.localdrop.app.ui.components.ProPaywallDialog
import com.localdrop.app.ui.i18n.getStrings
import com.localdrop.app.ui.screens.AppearanceScreen
import com.localdrop.app.ui.screens.HomeScreen
import com.localdrop.app.ui.theme.LocalDropTheme
import com.localdrop.app.ui.theme.SurfaceMode
import com.localdrop.app.ui.theme.VisualProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var discovery: DeviceDiscovery
    private lateinit var transferEngine: TransferEngine
    private var autoAcceptFlag = false
    private var currentDeviceName = ""
    private var pendingTargetDevice: DiscoveredDevice? = null
    private var backgroundGraceJob: Job? = null

    private var sharedUrisState by mutableStateOf<List<Uri>>(emptyList())

    private val pickFilesLauncher = registerForActivityResult(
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
    }

    private val qrScannerLauncher = registerForActivityResult(ScanContract()) { result ->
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
            )
            if (sharedUrisState.isNotEmpty()) {
                val files = transferEngine.resolveSingleUris(sharedUrisState)
                sharedUrisState = emptyList()
                transferEngine.sendFiles(scannedDevice, files)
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

        discovery = DeviceDiscovery(
            deviceNameProvider = { currentDeviceName },
            isTv = isTv
        )
        transferEngine = TransferEngine(
            context = applicationContext,
            myDeviceNameProvider = { currentDeviceName },
            isAutoAcceptEnabled = { autoAcceptFlag }
        )

        discovery.start()
        transferEngine.startServer()

        setContent {
            var deviceName by remember { mutableStateOf(currentDeviceName) }
            var appLanguage by remember { mutableStateOf(prefs.getLanguage()) }
            var surfaceMode by remember { mutableStateOf(prefs.getSurfaceMode()) }
            var visualProfile by remember { mutableStateOf(prefs.getVisualProfile()) }
            var autoAccept by remember { mutableStateOf(autoAcceptFlag) }
            var showSettings by remember { mutableStateOf(false) }
            var lastBackPressTime by remember { mutableLongStateOf(0L) }

            // Estado do Paywall e Pré-visualização de 10s
            var paywallFeature by remember { mutableStateOf<String?>(null) }
            var pendingPreviewSurface by remember { mutableStateOf<SurfaceMode?>(null) }
            var pendingPreviewProfile by remember { mutableStateOf<VisualProfile?>(null) }
            var previewSurface by remember { mutableStateOf<SurfaceMode?>(null) }
            var previewProfile by remember { mutableStateOf<VisualProfile?>(null) }
            var previewSecondsLeft by remember { mutableIntStateOf(0) }

            val strings = remember(appLanguage) { getStrings(appLanguage) }
            val devices by discovery.devices.collectAsState()
            val receivedFiles by transferEngine.receivedFiles.collectAsState()
            val transferState by transferEngine.transferState.collectAsState()
            val incomingRequest by transferEngine.incomingRequest.collectAsState()

            // Timer da pré-visualização de 10 segundos
            LaunchedEffect(previewSecondsLeft) {
                if (previewSecondsLeft > 0) {
                    delay(1000L)
                    previewSecondsLeft -= 1
                    if (previewSecondsLeft == 0) {
                        previewSurface = null
                        previewProfile = null
                    }
                }
            }

            // Atualiza ForegroundService e KEEP_SCREEN_ON durante transferências
            LaunchedEffect(transferState.isActive, transferState.bytesTransferred) {
                if (transferState.isActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val pct = (transferState.progress * 100).toInt()
                    val title = if (transferState.isSending) {
                        "Enviando para ${transferState.peerName}"
                    } else {
                        "Recebendo de ${transferState.peerName}"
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

            val activeSurface = previewSurface ?: surfaceMode
            val activeProfile = previewProfile ?: visualProfile

            LocalDropTheme(
                surfaceMode = activeSurface,
                visualProfile = activeProfile
            ) {
                if (showSettings) {
                    AppearanceScreen(
                        strings = strings,
                        deviceName = deviceName,
                        currentLanguage = appLanguage,
                        currentSurface = activeSurface,
                        currentProfile = activeProfile,
                        isTv = isTv,
                        autoAccept = autoAccept,
                        previewSecondsLeft = previewSecondsLeft,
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
                        onRequestProFeature = { featureName, surf, prof ->
                            paywallFeature = featureName
                            pendingPreviewSurface = surf
                            pendingPreviewProfile = prof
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
                        freeSpaceLabel = freeSpaceLabel,
                        devices = devices,
                        receivedFiles = receivedFiles,
                        pendingSharedCount = sharedUrisState.size,
                        transferState = transferState,
                        incomingRequest = incomingRequest,
                        onDeviceSelectedForShare = { device ->
                            val files = transferEngine.resolveSingleUris(sharedUrisState)
                            sharedUrisState = emptyList()
                            transferEngine.sendFiles(device, files)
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
                        onRequestProFeature = { featureName ->
                            paywallFeature = featureName
                            pendingPreviewSurface = null
                            pendingPreviewProfile = null
                        },
                        onScanQrClick = {
                            val options = ScanOptions().apply {
                                setPrompt("Aponte para o QR Code na tela da Smart TV")
                                setBeepEnabled(false)
                                setOrientationLocked(true)
                            }
                            qrScannerLauncher.launch(options)
                        },
                        onOpenReceivedItem = { item ->
                            FileOpener.openItem(this@MainActivity, item)
                        },
                        onCancelTransfer = { transferEngine.cancelActiveTransfer() },
                        onDismissStatus = { transferEngine.clearStatusMessage() },
                        onOpenSettings = { showSettings = true }
                    )
                }

                // Paywall PRO (Compra Única Vitalícia)
                paywallFeature?.let { feature ->
                    ProPaywallDialog(
                        strings = strings,
                        featureName = feature,
                        canPreviewTheme = pendingPreviewSurface != null || pendingPreviewProfile != null,
                        onPreview10s = {
                            previewSurface = pendingPreviewSurface
                            previewProfile = pendingPreviewProfile
                            previewSecondsLeft = 10
                            paywallFeature = null
                        },
                        onUnlockProTest = {
                            ProManager.unlockProForTesting()
                            pendingPreviewSurface?.let {
                                surfaceMode = it
                                prefs.setSurfaceMode(it)
                            }
                            pendingPreviewProfile?.let {
                                visualProfile = it
                                prefs.setVisualProfile(it)
                            }
                            paywallFeature = null
                            Toast.makeText(this@MainActivity, strings.proActivatedToast, Toast.LENGTH_SHORT).show()
                        },
                        onDismiss = { paywallFeature = null }
                    )
                }
            }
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
        TransferForegroundService.stop(applicationContext)
    }
}
