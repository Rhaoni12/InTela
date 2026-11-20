package com.localdrop.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localdrop.app.ui.i18n.AppStrings

@Composable
fun ProPaywallDialog(
    strings: AppStrings,
    featureName: String,
    canPreviewTheme: Boolean,
    onPreview10s: () -> Unit,
    onUnlockProTest: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.WorkspacePremium,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text(
                text = strings.paywallTitle,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${strings.paywallSelected}: $featureName",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = strings.paywallSubtitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BenefitRow(strings.paywallBenefit1)
                    BenefitRow(strings.paywallBenefit2)
                    BenefitRow(strings.paywallBenefit3)
                    BenefitRow(strings.paywallBenefit4)
                }

                if (canPreviewTheme) {
                    Spacer(modifier = Modifier.height(4.dp))
                    FocusableActionButton(
                        text = strings.paywallPreview10s,
                        isPrimary = false,
                        onClick = onPreview10s,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            FocusableActionButton(
                text = strings.paywallUnlockTest,
                onClick = onUnlockProTest
            )
        },
        dismissButton = {
            FocusableActionButton(
                text = strings.paywallNotNow,
                isPrimary = false,
                onClick = onDismiss
            )
        }
    )
}

@Composable
private fun BenefitRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
