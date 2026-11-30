package br.com.rmax9k.intela.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.rmax9k.intela.network.DiscoveredDevice
import br.com.rmax9k.intela.network.IncomingRequest
import br.com.rmax9k.intela.network.NetworkUtils
import br.com.rmax9k.intela.network.TransferState
import br.com.rmax9k.intela.storage.ReceivedFileItem
import br.com.rmax9k.intela.ui.components.*
import br.com.rmax9k.intela.ui.i18n.AppStrings
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    strings: AppStrings,
    deviceName: String,
    isTv: Boolean,
    isLocalNetworkConnected: Boolean,
    localIp: String,
    pairingKey: String,
    freeSpaceLabel: String,
    devices: List<DiscoveredDevice>,
    receivedFiles: List<ReceivedFileItem>,
    pendingSharedCount: Int,
    transferState: TransferState,
    incomingRequest: IncomingRequest?,
    onDeviceSelectedForShare: (DiscoveredDevice) -> Unit,
    onCancelPendingShare: () -> Unit,
    onSendFilesClick: (DiscoveredDevice) -> Unit,
    onSendFolderClick: (DiscoveredDevice) -> Unit,
    onScanQrClick: () -> Unit,
    onOpenReceivedItem: (ReceivedFileItem) -> Unit,
    onCancelTransfer: () -> Unit,
    isPcModeActive: Boolean,
    pcSharedFilesCount: Int,
    onStartPcMode: () -> Unit,
    onStopPcMode: () -> Unit,
    onPcShareFilesClick: () -> Unit,
    onPcShareFolderClick: () -> Unit,
    onDismissStatus: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLargeScreen = isTv || configuration.screenWidthDp >= 640

    var showIpQrDialog by remember { mutableStateOf(false) }
    var showPcModeDialog by remember { mutableStateOf(false) }
    var showManualIpInputDialog by remember { mutableStateOf(false) }
    var manualIpInput by remember { mutableStateOf("") }
    var showFallbackHint by remember { mutableStateOf(false) }
    var selectedDevice by remember { mutableStateOf<DiscoveredDevice?>(null) }

    LaunchedEffect(devices.isEmpty()) {
        if (devices.isEmpty()) {
            showFallbackHint = false
            delay(5000L)
            showFallbackHint = true
        } else {
            showFallbackHint = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = if (isLargeScreen) 36.dp else 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Cabeçalho Simétrico (LocalDrop em destaque + Pílula clicável abaixo + Engrenagem à direita)
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 56.dp)
            ) {
                AppLogoTitle(fontSize = if (isLargeScreen) 26.sp else 24.sp)
                DeviceIdentityPill(
                    deviceName = deviceName,
                    isTv = isTv,
                    freeSpaceText = "$freeSpaceLabel ${strings.freeSpace}",
                    onClick = { showIpQrDialog = true }
                )
            }

            FocusableIconButton(
                icon = Icons.Default.Settings,
                contentDescription = strings.settingsTitle,
                onClick = onOpenSettings,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        // Aviso Inteligente de Wi-Fi
        if (!isLocalNetworkConnected) {
            FocusableCard(
                onClick = {},
                selected = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = strings.wifiWarning,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Banner de Compartilhamento (Share Sheet)
        if (pendingSharedCount > 0) {
            FocusableCard(
                onClick = {},
                selected = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$pendingSharedCount ${strings.filesReadyToShare}",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.tapDeviceToSend,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                    FocusableActionButton(
                        text = strings.cancel,
                        isPrimary = false,
                        onClick = onCancelPendingShare,
                        modifier = Modifier.height(36.dp)
                    )
                }
            }
        }

        // 2. Corpo Principal Bento Dashboard
        if (isLargeScreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                BentoPanel(
                    title = strings.nearbyDevices,
                    scrollable = true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    DevicesPanelContent(
                        strings = strings,
                        devices = devices,
                        showFallbackHint = showFallbackHint,
                        onDeviceClick = { device ->
                            if (pendingSharedCount > 0) onDeviceSelectedForShare(device) else selectedDevice = device
                        },
                        onShowQr = { showIpQrDialog = true }
                    )
                }

                BentoPanel(
                    title = strings.activityTitle,
                    scrollable = true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    ActivityAndReceivedContent(
                        strings = strings,
                        transferState = transferState,
                        receivedFiles = receivedFiles,
                        onOpenReceivedItem = onOpenReceivedItem,
                        onCancelTransfer = onCancelTransfer,
                        onDismissStatus = onDismissStatus
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BentoPanel(
                    title = strings.nearbyDevices,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DevicesPanelContent(
                        strings = strings,
                        devices = devices,
                        showFallbackHint = showFallbackHint,
                        onDeviceClick = { device ->
                            if (pendingSharedCount > 0) onDeviceSelectedForShare(device) else selectedDevice = device
                        },
                        onShowQr = { showIpQrDialog = true }
                    )
                }

                BentoPanel(
                    title = strings.activityTitle,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ActivityAndReceivedContent(
                        strings = strings,
                        transferState = transferState,
                        receivedFiles = receivedFiles,
                        onOpenReceivedItem = onOpenReceivedItem,
                        onCancelTransfer = onCancelTransfer,
                        onDismissStatus = onDismissStatus
                    )
                }
            }
        }
    }

    // Menu de Ações ao clicar no dispositivo de destino (BottomSheet no celular, AlertDialog na TV)
    selectedDevice?.let { device ->
        val sendOptionsContent: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusableCard(
                    onClick = {
                        selectedDevice = null
                        onSendFilesClick(device)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadgeContainer(icon = Icons.Default.InsertDriveFile, containerSize = 38.dp, iconSize = 20.dp)
                        Text(strings.sendFiles, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    }
                }
                FocusableCard(
                    onClick = {
                        selectedDevice = null
                        onSendFolderClick(device)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadgeContainer(icon = Icons.Default.Folder, containerSize = 38.dp, iconSize = 20.dp)
                        Text(strings.sendFolder, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (isTv) {
            AlertDialog(
                onDismissRequest = { selectedDevice = null },
                title = { Text("${strings.sendTo} ${device.name}", fontWeight = FontWeight.Bold) },
                text = { sendOptionsContent() },
                confirmButton = {
                    FocusableActionButton(
                        text = strings.close,
                        isPrimary = false,
                        onClick = { selectedDevice = null }
                    )
                }
            )
        } else {
            ModalBottomSheet(
                onDismissRequest = { selectedDevice = null },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "${strings.sendTo} ${device.name}",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    sendOptionsContent()
                }
            }
        }
    }

    // Diálogo de Confirmação de Recebimento
    incomingRequest?.let { req ->
        AlertDialog(
            onDismissRequest = { req.onDecision(false) },
            title = { Text("${strings.receiveFrom} ${req.senderName}?") },
            text = {
                Text("${req.fileCount} • ${NetworkUtils.formatBytes(req.totalBytes)}\n${strings.savedInDownloadHint}")
            },
            confirmButton = {
                FocusableActionButton(
                    text = strings.accept,
                    onClick = { req.onDecision(true) }
                )
            },
            dismissButton = {
                FocusableActionButton(
                    text = strings.decline,
                    isPrimary = false,
                    onClick = { req.onDecision(false) }
                )
            }
        )
    }

    // Modal de IP e QR Code (abre ao clicar na pílula do dispositivo)
    if (showIpQrDialog) {
        val qrBitmap = remember(localIp, pairingKey) {
            QrCodeGenerator.generate("localdrop://$localIp:8080?key=$pairingKey")
        }
        AlertDialog(
            onDismissRequest = { showIpQrDialog = false },
            title = { Text(strings.manualConnectionTitle, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    qrBitmap?.let { bmp ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(10.dp)
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "QR Code",
                                modifier = Modifier.size(150.dp)
                            )
                        }
                    }
                    Text(
                        text = "${strings.yourIp}: $localIp",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.manualIpHint,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isTv) {
                        FocusableActionButton(
                            text = strings.scanTvQr,
                            onClick = {
                                showIpQrDialog = false
                                onScanQrClick()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    FocusableActionButton(
                        text = strings.connectPcBrowser,
                        isPrimary = false,
                        onClick = {
                            showIpQrDialog = false
                            onStartPcMode()
                            showPcModeDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FocusableActionButton(
                        text = strings.enterIpManually,
                        isPrimary = false,
                        onClick = {
                            showIpQrDialog = false
                            manualIpInput = ""
                            showManualIpInputDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                FocusableActionButton(
                    text = strings.close,
                    isPrimary = false,
                    onClick = { showIpQrDialog = false }
                )
            }
        )
    }

    // Modal do Modo Navegador (PC Windows / Linux)
    if (showPcModeDialog) {
        AlertDialog(
            onDismissRequest = {
                showPcModeDialog = false
                onStopPcMode()
            },
            title = { Text(strings.pcModeTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.pcModeHint,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FocusableCard(
                        onClick = {},
                        selected = isPcModeActive,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "http://$localIp:8081",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (pcSharedFilesCount > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$pcSharedFilesCount ${strings.pcModeFilesReady}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                    FocusableActionButton(
                        text = strings.pcModeShareFiles,
                        onClick = onPcShareFilesClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FocusableActionButton(
                        text = strings.pcModeShareFolder,
                        isPrimary = false,
                        onClick = onPcShareFolderClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                FocusableActionButton(
                    text = strings.pcModeStop,
                    isPrimary = false,
                    onClick = {
                        showPcModeDialog = false
                        onStopPcMode()
                    }
                )
            }
        )
    }

    // Modal dedicado para digitar o IP (teclado só abre aqui)
    if (showManualIpInputDialog) {
        AlertDialog(
            onDismissRequest = { showManualIpInputDialog = false },
            title = { Text(strings.connectByIpTitle, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = manualIpInput,
                    onValueChange = { manualIpInput = it },
                    label = { Text(strings.connectByIpLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                FocusableActionButton(
                    text = strings.connect,
                    onClick = {
                        val ip = manualIpInput.trim()
                        if (ip.isNotBlank()) {
                            val manualDevice = DiscoveredDevice(
                                id = "manual_$ip",
                                name = "${strings.manualDeviceLabel} ($ip)",
                                ip = ip,
                                port = 8080,
                                isTv = true,
                                freeSpaceBytes = 0L
                            )
                            showManualIpInputDialog = false
                            if (pendingSharedCount > 0) {
                                onDeviceSelectedForShare(manualDevice)
                            } else {
                                selectedDevice = manualDevice
                            }
                        } else {
                            showManualIpInputDialog = false
                        }
                    }
                )
            },
            dismissButton = {
                FocusableActionButton(
                    text = strings.cancel,
                    isPrimary = false,
                    onClick = { showManualIpInputDialog = false }
                )
            }
        )
    }
}

@Composable
private fun AppLogoTitle(
    fontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                append("In")
            }
            withStyle(
                SpanStyle(
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Normal
                )
            ) {
                append("Tela")
            }
        },
        fontSize = fontSize,
        letterSpacing = 0.4.sp,
        modifier = modifier
    )
}

@Composable
private fun DeviceIdentityPill(
    deviceName: String,
    isTv: Boolean,
    freeSpaceText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    val bgColor = if (isFocused) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(50)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isTv) Icons.Default.Tv else Icons.Default.Smartphone,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = "$deviceName • $freeSpaceText",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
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
        ) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

@Composable
private fun DevicesPanelContent(
    strings: AppStrings,
    devices: List<DiscoveredDevice>,
    showFallbackHint: Boolean,
    onDeviceClick: (DiscoveredDevice) -> Unit,
    onShowQr: () -> Unit
) {
    if (devices.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RadarPulseIndicator()
            Text(
                text = strings.searchingDevices,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = strings.openOnOtherDevice,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
            if (showFallbackHint) {
                Spacer(modifier = Modifier.height(4.dp))
                FocusableActionButton(
                    text = strings.notFoundFallback,
                    isPrimary = false,
                    onClick = onShowQr
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            devices.forEach { device ->
                FocusableCard(
                    onClick = { onDeviceClick(device) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadgeContainer(
                            icon = if (device.isTv) Icons.Default.Tv else Icons.Default.Devices
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = device.name,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${device.freeSpaceLabel} ${strings.freeSpace} • ${device.ip}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityAndReceivedContent(
    strings: AppStrings,
    transferState: TransferState,
    receivedFiles: List<ReceivedFileItem>,
    onOpenReceivedItem: (ReceivedFileItem) -> Unit,
    onCancelTransfer: () -> Unit,
    onDismissStatus: () -> Unit
) {
    if (transferState.isActive) {
        FocusableCard(
            onClick = {},
            modifier = Modifier.fillMaxWidth(),
            selected = true
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (transferState.isSending) {
                            "${strings.sendingTo} ${transferState.peerName}"
                        } else {
                            "${strings.receivingFrom} ${transferState.peerName}"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f MB/s", transferState.speedMBps),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = "${transferState.currentIndex}/${transferState.totalCount} • ${transferState.currentFileName}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                LinearProgressIndicator(
                    progress = { transferState.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${NetworkUtils.formatBytes(transferState.bytesTransferred)} / ${NetworkUtils.formatBytes(transferState.totalBytes)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FocusableActionButton(
                        text = strings.cancel,
                        isPrimary = false,
                        onClick = onCancelTransfer,
                        modifier = Modifier.height(34.dp)
                    )
                }
            }
        }
    }

    transferState.statusMessage?.let { msg ->
        FocusableCard(
            onClick = onDismissStatus,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                FocusableActionButton(
                    text = strings.ok,
                    isPrimary = false,
                    onClick = onDismissStatus,
                    modifier = Modifier.height(34.dp)
                )
            }
        }
    }

    if (receivedFiles.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            receivedFiles.forEach { item ->
                FocusableCard(
                    onClick = { onOpenReceivedItem(item) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadgeContainer(
                            icon = if (item.isFolder) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                            containerSize = 38.dp,
                            iconSize = 20.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = if (item.isFolder) {
                                "${item.fileCount} ${strings.folderItems} • ${NetworkUtils.formatBytes(item.sizeBytes)}"
                            } else {
                                NetworkUtils.formatBytes(item.sizeBytes)
                            }
                            Text(
                                text = subtitle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = when {
                                item.isFolder -> strings.openFolder
                                item.isApk -> strings.install
                                else -> strings.open
                            },
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    } else if (!transferState.isActive && transferState.statusMessage == null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.DownloadDone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = strings.noRecentActivity,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = strings.waitingTransfersHint,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
}
