package com.localdrop.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localdrop.app.billing.ProManager
import com.localdrop.app.network.DiscoveredDevice
import com.localdrop.app.network.IncomingRequest
import com.localdrop.app.network.NetworkUtils
import com.localdrop.app.network.TransferState
import com.localdrop.app.storage.ReceivedFileItem
import com.localdrop.app.ui.components.*
import com.localdrop.app.ui.i18n.AppStrings
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun HomeScreen(
    strings: AppStrings,
    deviceName: String,
    isTv: Boolean,
    isLocalNetworkConnected: Boolean,
    localIp: String,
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
    onRequestProFeature: (String) -> Unit,
    onScanQrClick: () -> Unit,
    onOpenReceivedItem: (ReceivedFileItem) -> Unit,
    onCancelTransfer: () -> Unit,
    onDismissStatus: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showIpQrDialog by remember { mutableStateOf(false) }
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

    val topThreeReceived = remember(receivedFiles) { receivedFiles.take(3) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentPadding = PaddingValues(
            horizontal = if (isTv) 48.dp else 20.dp,
            vertical = 18.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Topo com nome do App centralizado
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground)) {
                            append("Local")
                        }
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                            append("Drop")
                        }
                    },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    modifier = Modifier.align(Alignment.Center)
                )

                FocusableIconButton(
                    icon = Icons.Default.Settings,
                    contentDescription = strings.settingsTitle,
                    onClick = onOpenSettings,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        // Aviso Inteligente de Wi-Fi
        if (!isLocalNetworkConnected) {
            item {
                FocusableCard(
                    onClick = {},
                    selected = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Conecte-se ao mesmo Wi-Fi da sua TV para encontrar dispositivos.",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Banner quando o usuário veio pelo menu "Compartilhar" do Android
        if (pendingSharedCount > 0) {
            item {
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
                                text = "$pendingSharedCount arquivo(s) pronto(s) para enviar",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Toque em um dispositivo abaixo para iniciar o envio",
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
        }

        // 2. Cartão "Este Dispositivo" — clicar abre IP / QR Code / Scanner
        item {
            FocusableCard(
                onClick = { showIpQrDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = if (isTv) Icons.Default.Tv else Icons.Default.Smartphone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = deviceName,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.readyOnNetwork} • $freeSpaceLabel ${strings.freeSpace}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        if (isTv) {
                            Text(
                                text = localIp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // 3. Cartão de Progresso Ativo
        if (transferState.isActive) {
            item {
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
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f MB/s", transferState.speedMBps),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Text(
                            text = "${transferState.currentIndex}/${transferState.totalCount} • ${transferState.currentFileName}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        LinearProgressIndicator(
                            progress = { transferState.progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${NetworkUtils.formatBytes(transferState.bytesTransferred)} / ${NetworkUtils.formatBytes(transferState.totalBytes)}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FocusableActionButton(
                                text = strings.cancel,
                                isPrimary = false,
                                onClick = onCancelTransfer,
                                modifier = Modifier.height(36.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Aviso de Status
        transferState.statusMessage?.let { msg ->
            item {
                FocusableCard(
                    onClick = onDismissStatus,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        FocusableActionButton(
                            text = strings.ok,
                            isPrimary = false,
                            onClick = onDismissStatus,
                            modifier = Modifier.height(36.dp)
                        )
                    }
                }
            }
        }

        // 5. Seção Dispositivos na Rede
        item {
            Text(
                text = strings.nearbyDevices,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (devices.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(30.dp)
                        )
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
                            Spacer(modifier = Modifier.height(6.dp))
                            FocusableActionButton(
                                text = strings.notFoundFallback,
                                isPrimary = false,
                                onClick = { showIpQrDialog = true }
                            )
                        }
                    }
                }
            }
        } else if (isTv) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(devices, key = { it.id }) { device ->
                        DeviceCard(
                            device = device,
                            freeSpaceWord = strings.freeSpace,
                            modifier = Modifier.width(260.dp),
                            onClick = {
                                if (pendingSharedCount > 0) {
                                    onDeviceSelectedForShare(device)
                                } else {
                                    selectedDevice = device
                                }
                            }
                        )
                    }
                }
            }
        } else {
            items(devices, key = { it.id }) { device ->
                DeviceCard(
                    device = device,
                    freeSpaceWord = strings.freeSpace,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (pendingSharedCount > 0) {
                            onDeviceSelectedForShare(device)
                        } else {
                            selectedDevice = device
                        }
                    }
                )
            }
        }

        // 6. Histórico de Recebidos Recentes (Máximo 3 itens — Arquivos e Pastas)
        if (topThreeReceived.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.recentReceived,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(topThreeReceived, key = { it.id }) { item ->
                FocusableCard(
                    onClick = { onOpenReceivedItem(item) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (item.isFolder) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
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
    }

    // Menu de Ações ao clicar no dispositivo de destino
    selectedDevice?.let { device ->
        AlertDialog(
            onDismissRequest = { selectedDevice = null },
            title = { Text("${strings.sendTo} ${device.name}", fontWeight = FontWeight.Bold) },
            text = {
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
                            Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.sendFiles, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        }
                    }
                    FocusableCard(
                        onClick = {
                            selectedDevice = null
                            if (!ProManager.isPro) {
                                onRequestProFeature(strings.sendFolder)
                            } else {
                                onSendFolderClick(device)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.sendFolder, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (!ProManager.isPro) ProTag("PRO")
                        }
                    }
                }
            },
            confirmButton = {
                FocusableActionButton(
                    text = strings.close,
                    isPrimary = false,
                    onClick = { selectedDevice = null }
                )
            }
        )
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

    // Modal de IP deste Dispositivo + QR Code + Scanner (Celular) + Conexão Manual
    if (showIpQrDialog) {
        val qrBitmap = remember(localIp) {
            QrCodeGenerator.generate("localdrop://$localIp:8080")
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
                            text = "Escanear QR Code da TV",
                            onClick = {
                                showIpQrDialog = false
                                onScanQrClick()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    HorizontalDivider()
                    OutlinedTextField(
                        value = manualIpInput,
                        onValueChange = { manualIpInput = it },
                        label = { Text(strings.connectByIpLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                FocusableActionButton(
                    text = if (manualIpInput.isNotBlank()) strings.connect else strings.close,
                    onClick = {
                        val ip = manualIpInput.trim()
                        if (ip.isNotBlank()) {
                            val manualDevice = DiscoveredDevice(
                                id = "manual_$ip",
                                name = "Dispositivo ($ip)",
                                ip = ip,
                                port = 8080,
                                isTv = true,
                                freeSpaceBytes = 0L
                            )
                            showIpQrDialog = false
                            if (pendingSharedCount > 0) {
                                onDeviceSelectedForShare(manualDevice)
                            } else {
                                selectedDevice = manualDevice
                            }
                        } else {
                            showIpQrDialog = false
                        }
                    }
                )
            }
        )
    }
}

@Composable
private fun DeviceCard(
    device: DiscoveredDevice,
    freeSpaceWord: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FocusableCard(
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = if (device.isTv) Icons.Default.Tv else Icons.Default.Devices,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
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
                    text = "${device.freeSpaceLabel} $freeSpaceWord • ${device.ip}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
