package br.com.rmax9k.intela.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.rmax9k.intela.billing.ProManager
import br.com.rmax9k.intela.ui.components.*
import br.com.rmax9k.intela.ui.i18n.AppLanguage
import br.com.rmax9k.intela.ui.i18n.AppStrings
import br.com.rmax9k.intela.ui.theme.SurfaceMode
import br.com.rmax9k.intela.ui.theme.VisualProfile

@Composable
fun AppearanceScreen(
    strings: AppStrings,
    deviceName: String,
    currentLanguage: AppLanguage,
    currentSurface: SurfaceMode,
    currentProfile: VisualProfile,
    isTv: Boolean,
    autoAccept: Boolean,
    previewSecondsLeft: Int,
    onChangeDeviceName: (String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectSurface: (SurfaceMode) -> Unit,
    onSelectProfile: (VisualProfile) -> Unit,
    onToggleAutoAccept: (Boolean) -> Unit,
    onRequestProFeature: (featureName: String, previewSurface: SurfaceMode?, previewProfile: VisualProfile?) -> Unit,
    onBack: () -> Unit
) {
    var showRenameDialog by remember { mutableStateOf(false) }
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
        // Cabeçalho
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FocusableIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = strings.close,
                onClick = onBack
            )
            Text(
                text = strings.settingsTitle,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (previewSecondsLeft > 0) {
            FocusableCard(
                onClick = {},
                selected = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${strings.previewBanner} (${previewSecondsLeft}s)",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 1. Nome do Dispositivo (Teclado só abre ao clicar OK no card)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.deviceNameSection,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            FocusableCard(
                onClick = {
                    nameInput = deviceName
                    showRenameDialog = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = deviceName,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.tapToRename,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 2. Modo de Superfície
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.surfaceModeSection,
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
                        onClick = {
                            if (mode.isPro && !ProManager.isPro) {
                                onRequestProFeature(mode.label, null, null)
                            } else {
                                onSelectSurface(mode)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Perfis Visuais (Gratuito primeiro -> PRO em seguida)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.visualProfilesSection,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            VisualProfile.entries.forEach { profile ->
                val isSelected = currentProfile == profile
                FocusableCard(
                    selected = isSelected,
                    onClick = {
                        if (profile.isPro && !ProManager.isPro) {
                            onRequestProFeature(profile.title, null, profile)
                        } else {
                            onSelectProfile(profile)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ColorSwatchDot(profile.swatchColor)
                        Column(modifier = Modifier.weight(1f)) {
                            TitleWithInlineProBadge(
                                title = profile.title,
                                showProBadge = profile.isPro && !ProManager.isPro
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = profile.description,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                        RadioButton(selected = isSelected, onClick = null)
                    }
                }
            }
        }

        // 4. Automação e Conveniência (PRO)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.automationSection,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            FocusableCard(
                onClick = {
                    if (!ProManager.isPro) {
                        onRequestProFeature(strings.autoAcceptTitle, null, null)
                    } else {
                        onToggleAutoAccept(!autoAccept)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        TitleWithInlineProBadge(
                            title = strings.autoAcceptTitle,
                            showProBadge = !ProManager.isPro
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.autoAcceptDesc,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Switch(checked = autoAccept, onCheckedChange = null)
                }
            }
        }

        // 5. Idioma (ao final das configurações, com bandeiras à esquerda)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.languageSection,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            AppLanguage.entries.forEach { lang ->
                val isSelected = currentLanguage == lang
                FocusableCard(
                    selected = isSelected,
                    onClick = { onSelectLanguage(lang) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(text = lang.flag, fontSize = 22.sp)
                        Text(
                            text = lang.displayName,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        RadioButton(selected = isSelected, onClick = null)
                    }
                }
            }
        }

        // 6. Como usar (resumo rápido ao final das configurações)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.howToUseSection,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            FocusableCard(
                onClick = {},
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.howToUseStep1,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = strings.howToUseStep2,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = strings.howToUseStep3,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(strings.renameDeviceTitle, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                FocusableActionButton(
                    text = strings.save,
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            onChangeDeviceName(nameInput.trim())
                        }
                        showRenameDialog = false
                    }
                )
            },
            dismissButton = {
                FocusableActionButton(
                    text = strings.cancel,
                    isPrimary = false,
                    onClick = { showRenameDialog = false }
                )
            }
        )
    }
}

@Composable
private fun TitleWithInlineProBadge(
    title: String,
    showProBadge: Boolean
) {
    if (!showProBadge) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        return
    }

    val badgeId = "pro_badge"
    val annotated = buildAnnotatedString {
        append(title)
        append(" ")
        appendInlineContent(badgeId, "[PRO]")
    }
    val inlineContent = mapOf(
        badgeId to InlineTextContent(
            Placeholder(
                width = 24.sp,
                height = 18.sp,
                placeholderVerticalAlign = PlaceholderVerticalAlign.Center
            )
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                ProTag("PRO")
            }
        }
    )

    Text(
        text = annotated,
        inlineContent = inlineContent,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    )
}
