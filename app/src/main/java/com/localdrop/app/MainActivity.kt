package com.localdrop.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import com.localdrop.app.network.DeviceDiscovery
import com.localdrop.app.network.DiscoveredDevice
import com.localdrop.app.network.NetworkUtils
import com.localdrop.app.network.TransferEngine
import com.localdrop.app.storage.FileOpener
import com.localdrop.app.storage.PrefsManager
import com.localdrop.app.ui.screens.AppearanceScreen
import com.localdrop.app.ui.screens.HomeScreen
import com.localdrop.app.ui.theme.LocalDropTheme

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var discovery: DeviceDiscovery
    private lateinit var transferEngine: TransferEngine
    private var autoAcceptFlag = false
    private var currentDeviceName = ""
    private var pendingTargetDevice: DiscoveredDevice? = null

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val isTv = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        prefs = PrefsManager(applicationContext)
        currentDeviceName = prefs.getDeviceName(isTv)
        autoAcceptFlag = prefs.isAutoAccept()

        discovery = DeviceDiscovery(deviceName = currentDeviceName, isTv = isTv)
        transferEngine = TransferEngine(
            context = applicationContext,
            myDeviceNameProvider = { currentDeviceName },
            isAutoAcceptEnabled = { autoAcceptFlag },
            onTextReceived = { sender, text ->
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("LocalDrop", text))
                Toast.makeText(
                    this,
                    "Texto de $sender copiado para a área de transferência",
                    Toast.LENGTH_LONG
                ).show()
            }
        )

        setContent {
            var deviceName by remember { mutableStateOf(currentDeviceName) }
            var surfaceMode by remember { mutableStateOf(prefs.getSurfaceMode()) }
            var visualProfile by remember { mutableStateOf(prefs.getVisualProfile()) }
            var autoAccept by remember { mutableStateOf(autoAcceptFlag) }
            var showSettings by remember { mutableStateOf(false) }

            val devices by discovery.devices.collectAsState()
            val receivedFiles by transferEngine.receivedFiles.collectAsState()
            val transferState by transferEngine.transferState.collectAsState()
            val incomingRequest by transferEngine.incomingRequest.collectAsState()

            // Mantém a tela ativa automaticamente durante transferências grandes
            LaunchedEffect(transferState.isActive) {
                if (transferState.isActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            val localIp = remember { NetworkUtils.getLocalIpAddress() }
            val freeSpaceLabel = remember {
                "${NetworkUtils.formatBytes(NetworkUtils.getFreeSpaceBytes())} livres"
            }

            LocalDropTheme(
                surfaceMode = surfaceMode,
                visualProfile = visualProfile
            ) {
                if (showSettings) {
                    AppearanceScreen(
                        deviceName = deviceName,
                        currentSurface = surfaceMode,
                        currentProfile = visualProfile,
                        isTv = isTv,
                        autoAccept = autoAccept,
                        onChangeDeviceName = { newName ->
                            deviceName = newName
                            currentDeviceName = newName
                            prefs.setDeviceName(newName)
                            discovery.stop()
                            discovery = DeviceDiscovery(deviceName = newName, isTv = isTv)
                            discovery.start()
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
                        deviceName = deviceName,
                        isTv = isTv,
                        localIp = localIp,
                        freeSpaceLabel = freeSpaceLabel,
                        devices = devices,
                        receivedFiles = receivedFiles,
                        transferState = transferState,
                        incomingRequest = incomingRequest,
                        onSendFilesClick = { device ->
                            pendingTargetDevice = device
                            pickFilesLauncher.launch(arrayOf("*/*"))
                        },
                        onSendFolderClick = { device ->
                            pendingTargetDevice = device
                            pickFolderLauncher.launch(null)
                        },
                        onSendTextClick = { device, text ->
                            transferEngine.sendText(device, text)
                        },
                        onOpenReceivedFile = { item ->
                            FileOpener.openFile(this@MainActivity, item)
                        },
                        onCancelTransfer = { transferEngine.cancelActiveTransfer() },
                        onDismissStatus = { transferEngine.clearStatusMessage() },
                        onOpenSettings = { showSettings = true }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        discovery.start()
        transferEngine.startServer()
    }

    override fun onStop() {
        super.onStop()
        discovery.stop()
        transferEngine.stopServer()
    }
}
