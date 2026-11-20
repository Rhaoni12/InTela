package com.localdrop.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localdrop.app.billing.ProManager
import com.localdrop.app.ui.components.*
import com.localdrop.app.ui.theme.SurfaceMode
import com.localdrop.app.ui.theme.VisualProfile

@Composable
fun AppearanceScreen(
    deviceName: String,
    currentSurface: SurfaceMode,
    currentProfile: VisualProfile,
    isTv: Boolean,
    autoAccept: Boolean,
    onChangeDeviceName: (String) -> Unit,
    onSelectSurface: (SurfaceMode) -> Unit,
    onSelectProfile: (VisualProfile) -> Unit,
    onToggleAutoAccept: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    var nameInput by remember(deviceName) { mutableStateOf(deviceName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (isTv) 48.dp else 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Cabeçalho com botão Voltar focável
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FocusableIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar",
                onClick = onBack
            )
            Text(
                text = "Aparência e Comportamento",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // 1. Nome do Dispositivo (Gratuito)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Nome deste dispositivo na rede",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                FocusableActionButton(
                    text = "Salvar",
                    onClick = {
                        if (nameInput.isNotBlank()) onChangeDeviceName(nameInput.trim())
                    },
                    modifier = Modifier.height(54.dp)
                )
            }
        }

        // 2. Modo de Superfície (Gratuitos primeiro -> PRO)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Modo de Superfície",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SurfaceMode.entries.forEach { mode ->
                    PillButton(
                        text = mode.label,
                        selected = currentSurface == mode,
                        badge = if (mode.isPro && !ProManager.isPro) "PRO" else null,
                        onClick = { onSelectSurface(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Perfis Visuais (Gratuito no topo -> PRO em seguida)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Perfis Visuais",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            VisualProfile.entries.forEach { profile ->
                val isSelected = currentProfile == profile
                FocusableCard(
                    selected = isSelected,
                    onClick = { onSelectProfile(profile) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ColorSwatchDot(profile.swatchColor)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = profile.title,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (profile.isPro && !ProManager.isPro) {
                                    ProTag("PRO")
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = profile.description,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                        RadioButton(
                            selected = isSelected,
                            onClick = null
                        )
                    }
                }
            }
        }

        // 4. Recursos PRO (após os gratuitos)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Automação e Conveniência",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            FocusableCard(
                onClick = { onToggleAutoAccept(!autoAccept) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Aceitar arquivos automaticamente",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!ProManager.isPro) ProTag("PRO")
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Recebe arquivos na pasta Download sem pedir confirmação na tela",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Switch(
                        checked = autoAccept,
                        onCheckedChange = null
                    )
                }
            }
        }
    }
}
