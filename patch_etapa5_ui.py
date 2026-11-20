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


# 1. ResponsiveComponents.kt: animações suaves de foco + IconBadgeContainer + RadarPulseIndicator
apply_patch(
    "app/src/main/java/com/localdrop/app/ui/components/ResponsiveComponents.kt",
    [
        (
            """package com.localdrop.app.ui.components

import androidx.compose.foundation.BorderStroke""",
            """package com.localdrop.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke""",
        ),
        (
            """import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged""",
            """import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged""",
        ),
        (
            """import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp""",
            """import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp""",
        ),
        (
            """    val borderColor = when {
        isFocused -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }

    val containerColor = when {
        isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        else -> MaterialTheme.colorScheme.surface
    }""",
            """    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> MaterialTheme.colorScheme.primary
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        },
        label = "cardBorder"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "cardContainer"
    )""",
        ),
        (
            """    val bgColor = if (isFocused) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }""",
            """    val bgColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "iconBtnBg"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        },
        label = "iconBtnBorder"
    )""",
        ),
        (
            """    val bgColor = when {
        isPrimary && isFocused -> MaterialTheme.colorScheme.primary
        isPrimary -> MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
        isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
        else -> MaterialTheme.colorScheme.surface
    }

    val textColor = when {
        isPrimary -> MaterialTheme.colorScheme.onPrimary
        isFocused -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    val borderColor = when {
        isFocused -> MaterialTheme.colorScheme.onBackground
        isPrimary -> Color.Transparent
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }""",
            """    val bgColor by animateColorAsState(
        targetValue = when {
            isPrimary && isFocused -> MaterialTheme.colorScheme.primary
            isPrimary -> MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
            isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "actionBtnBg"
    )

    val textColor by animateColorAsState(
        targetValue = when {
            isPrimary -> MaterialTheme.colorScheme.onPrimary
            isFocused -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        label = "actionBtnText"
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> MaterialTheme.colorScheme.onBackground
            isPrimary -> Color.Transparent
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        },
        label = "actionBtnBorder"
    )""",
        ),
        (
            """    val borderColor = when {
        isFocused -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    val containerColor = when {
        isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.surface
    }""",
            """    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> MaterialTheme.colorScheme.primary
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        },
        label = "pillBorder"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "pillContainer"
    )""",
        ),
        (
            """@Composable
fun ColorSwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(color)
    )
}""",
            """@Composable
fun ColorSwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun IconBadgeContainer(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    containerSize: Dp = 42.dp,
    iconSize: Dp = 22.dp
) {
    Box(
        modifier = modifier
            .size(containerSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun RadarPulseIndicator(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radarPulse")
    val scale by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarScale"
    )
    val alpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarAlpha"
    )

    Box(
        modifier = modifier.size(48.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .scale(scale)
                .alpha(alpha)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}""",
        ),
    ],
)

# 2. MainActivity.kt: transição suave (Crossfade) entre HomeScreen e AppearanceScreen
apply_patch(
    "app/src/main/java/com/localdrop/app/MainActivity.kt",
    [
        (
            """import androidx.compose.runtime.*""",
            """import androidx.compose.animation.Crossfade
import androidx.compose.runtime.*""",
        ),
        (
            """            LocalDropTheme(
                surfaceMode = activeSurface,
                visualProfile = activeProfile
            ) {
                if (showSettings) {""",
            """            LocalDropTheme(
                surfaceMode = activeSurface,
                visualProfile = activeProfile
            ) {
                Crossfade(targetState = showSettings, label = "screenTransition") { inSettings ->
                if (inSettings) {""",
        ),
        (
            """                        onDismissStatus = { transferEngine.clearStatusMessage() },
                        onOpenSettings = { showSettings = true }
                    )
                }

                // Paywall PRO (Compra Única Vitalícia)""",
            """                        onDismissStatus = { transferEngine.clearStatusMessage() },
                        onOpenSettings = { showSettings = true }
                    )
                }
                }

                // Paywall PRO (Compra Única Vitalícia)""",
        ),
    ],
)

# 3. HomeScreen.kt: ModalBottomSheet no celular, RadarPulseIndicator, IconBadgeContainer e barra de progresso moderna
apply_patch(
    "app/src/main/java/com/localdrop/app/ui/screens/HomeScreen.kt",
    [
        (
            """@Composable
fun HomeScreen(""",
            """@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(""",
        ),
        (
            """    // Menu de Ações ao clicar no dispositivo de destino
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
    }""",
            """    // Menu de Ações ao clicar no dispositivo de destino (BottomSheet no celular, AlertDialog na TV)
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
                        IconBadgeContainer(icon = Icons.Default.Folder, containerSize = 38.dp, iconSize = 20.dp)
                        Text(strings.sendFolder, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (!ProManager.isPro) ProTag("PRO")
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
    }""",
        ),
        (
            """            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(28.dp)
            )""",
            """            RadarPulseIndicator()""",
        ),
        (
            """                        Icon(
                            imageVector = if (device.isTv) Icons.Default.Tv else Icons.Default.Devices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )""",
            """                        IconBadgeContainer(
                            icon = if (device.isTv) Icons.Default.Tv else Icons.Default.Devices
                        )""",
        ),
        (
            """                LinearProgressIndicator(
                    progress = { transferState.progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )""",
            """                LinearProgressIndicator(
                    progress = { transferState.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                )""",
        ),
        (
            """                        Icon(
                            imageVector = if (item.isFolder) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )""",
            """                        IconBadgeContainer(
                            icon = if (item.isFolder) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                            containerSize = 38.dp,
                            iconSize = 20.dp
                        )""",
        ),
    ],
)
