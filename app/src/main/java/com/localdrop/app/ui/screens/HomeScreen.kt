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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localdrop.app.billing.ProManager
import com.localdrop.app.network.DiscoveredDevice
import com.localdrop.app.network.IncomingRequest
import com.localdrop.app.network.NetworkUtils
import com.localdrop.app.network.TransferState
import com.localdrop.app.storage.ReceivedFileItem
import com.localdrop.app.ui.components.*
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun HomeScreen(
    deviceName: String,
    isTv: Boolean,
    localIp: String,
    freeSpaceLabel: String,
    devices: List<DiscoveredDevice>,
    receivedFiles: List<ReceivedFileItem>,
    transferState: TransferState,
    incomingRequest: IncomingRequest?,
    onSendFilesClick: (DiscoveredDevice) -> Unit,
    onSendFolderClick: (DiscoveredDevice) -> Unit,
    onOpenReceivedItem: (ReceivedFileItem) -> Unit,
    onCancelTransfer: () -> Unit,
    onDismissStatus: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showQrDialog by remember { mutableStateOf(false) }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = if (isTv) 48.dp else 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Cabeçalho Minimalista
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isTv) Icons.Default.Tv else Icons.Default.Smartphone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        text = deviceName,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Pronto na rede • $freeSpaceLabel",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusableIconButton(
                    icon = Icons.Default.QrCode2,
                    contentDescription = "QR Code e IP",
                    onClick = { showQrDialog = true }
                )
                FocusableIconButton(
                    icon = Icons.Default.Settings,
                    contentDescription = "Configurações",
                    onClick = onOpenSettings
                )
            }
        }

        // Cartão de Progresso Ativo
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
                                "Enviando para ${transferState.peerName}"
                            } else {
                                "Recebendo de ${transferState.peerName}"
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
                        text = "${transferState.currentIndex}/${transferState.totalCount} •${transferState.currentFileName}",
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
                            text = "${NetworkUtils.formatBytes(transferState.bytesTransferred)} /${NetworkUtils.formatBytes(transferState.totalBytes)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FocusableActionButton(
                            text = "Cancelar",
                            isPrimary = false,
                            onClick = onCancelTransfer,
                            modifier = Modifier.height(36.dp)
                        )
                    }
                }
            }
        }

        // Aviso de Status
        transferState.statusMessage?.let { msg ->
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
                        text = "OK",
                        isPrimary = false,
                        onClick = onDismissStatus,
                        modifier = Modifier.height(36.dp)
                    )
                }
            }
        }

        Text(
            text = "Dispositivos na rede",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )

        if (devices.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Procurando dispositivos na rede local...",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Abra o LocalDrop no outro aparelho conectado ao mesmo Wi-Fi",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                    if (showFallbackHint) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FocusableActionButton(
                            text = "Ver QR Code / Conectar por IP",
                            isPrimary = false,
                            onClick = { showQrDialog = true }
                        )
                    }
                }
            }
        } else if (isTv) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(devices, key = { it.id }) { device ->
                    DeviceCard(
                        device = device,
                        modifier = Modifier.width(260.dp),
                        onClick = { selectedDevice = device }
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = topThreeReceived.isEmpty())
            ) {
                items(devices, key = { it.id }) { device ->
                    DeviceCard(
                        device = device,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { selectedDevice = device }
                    )
                }
            }
        }

        // Histórico de Recebidos Recentes (Máximo 3 itens — Arquivos e Pastas)
        if (topThreeReceived.isNotEmpty()) {
            Text(
                text = "Recebidos recentemente (últimos 3)",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                topThreeReceived.forEach { item ->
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
                                    "Pasta • ${item.fileCount} itens • ${NetworkUtils.formatBytes(item.sizeBytes)}"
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
                                    item.isFolder -> "Abrir pasta"
                                    item.isApk -> "Instalar"
                                    else -> "Abrir"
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
    }

    // Menu de Ações ao clicar no dispositivo (Gratuito primeiro -> PRO em seguida)
    selectedDevice?.let { device ->
        AlertDialog(
            onDismissRequest = { selectedDevice = null },
            title = { Text("Enviar para ${device.name}", fontWeight = FontWeight.Bold) },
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
                            Text("Enviar Arquivos", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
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
                            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Enviar Pasta Inteira", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (!ProManager.isPro) ProTag("PRO")
                        }
                    }
                }
            },
            confirmButton = {
                FocusableActionButton(
                    text = "Fechar",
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
            title = { Text("Receber de ${req.senderName}?") },
            text = {
                Text("${req.fileCount} arquivo(s) •${NetworkUtils.formatBytes(req.totalBytes)}\nSerão salvos na pasta Download.")
            },
            confirmButton = {
                FocusableActionButton(
                    text = "Aceitar",
                    onClick = { req.onDecision(true) }
                )
            },
            dismissButton = {
                FocusableActionButton(
                    text = "Recusar",
                    isPrimary = false,
                    onClick = { req.onDecision(false) }
                )
            }
        )
    }

    // Modal de QR Code Real + Conexão Manual por IP
    if (showQrDialog) {
        val qrBitmap = remember(localIp) {
            QrCodeGenerator.generate("localdrop://$localIp:8080")
        }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("QR Code e Conexão Manual") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
                                modifier = Modifier.size(180.dp)
                            )
                        }
                    }
                    Text("Seu IP: $localIp:8080", fontWeight = FontWeight.SemiBold)
                    HorizontalDivider()
                    OutlinedTextField(
                        value = manualIpInput,
                        onValueChange = { manualIpInput = it },
                        label = { Text("Conectar por IP (ex: 192.168.0.15)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                FocusableActionButton(
                    text = if (manualIpInput.isNotBlank()) "Conectar" else "Fechar",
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
                            showQrDialog = false
                            selectedDevice = manualDevice
                        } else {
                            showQrDialog = false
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
                    text = "${device.freeSpaceLabel} •${device.ip}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
