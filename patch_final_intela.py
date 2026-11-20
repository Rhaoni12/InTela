import shutil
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


# 1. ResponsiveComponents.kt: troca texto "PRO" por ícone WorkspacePremium no ProTag
apply_patch(
    "app/src/main/java/com/localdrop/app/ui/components/ResponsiveComponents.kt",
    [
        (
            """import androidx.compose.material3.Icon""",
            """import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon""",
        ),
        (
            """@Composable
fun ProTag(text: String = "PRO") {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}""",
            """@Composable
fun ProTag(text: String = "PRO") {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.WorkspacePremium,
            contentDescription = text,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(13.dp)
        )
    }
}""",
        ),
    ],
)

# 2. AppearanceScreen.kt: corrige alinhamento do ícone PRO (InlineTextContent) e remove preview do Dark Puro
apply_patch(
    "app/src/main/java/com/localdrop/app/ui/screens/AppearanceScreen.kt",
    [
        (
            """import androidx.compose.foundation.shape.RoundedCornerShape""",
            """import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent""",
        ),
        (
            """import androidx.compose.ui.text.font.FontWeight""",
            """import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight""",
        ),
        (
            """                        onClick = {
                            if (mode.isPro && !ProManager.isPro) {
                                onRequestProFeature(mode.label, mode, null)
                            } else {
                                onSelectSurface(mode)
                            }
                        },""",
            """                        onClick = {
                            if (mode.isPro && !ProManager.isPro) {
                                onRequestProFeature(mode.label, null, null)
                            } else {
                                onSelectSurface(mode)
                            }
                        },""",
        ),
        (
            """                        Column(modifier = Modifier.weight(1f)) {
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
                            }""",
            """                        Column(modifier = Modifier.weight(1f)) {
                            TitleWithInlineProBadge(
                                title = profile.title,
                                showProBadge = profile.isPro && !ProManager.isPro
                            )""",
        ),
        (
            """                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.autoAcceptTitle,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!ProManager.isPro) ProTag("PRO")
                        }""",
            """                    Column(modifier = Modifier.weight(1f)) {
                        TitleWithInlineProBadge(
                            title = strings.autoAcceptTitle,
                            showProBadge = !ProManager.isPro
                        )""",
        ),
        (
            """            dismissButton = {
                FocusableActionButton(
                    text = strings.cancel,
                    isPrimary = false,
                    onClick = { showRenameDialog = false }
                )
            }
        )
    }
}""",
            """            dismissButton = {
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
}""",
        ),
    ],
)

# 3. ProPaywallDialog.kt: remove botão de desbloqueio de teste
apply_patch(
    "app/src/main/java/com/localdrop/app/ui/components/ProPaywallDialog.kt",
    [
        (
            """    canPreviewTheme: Boolean,
    onPreview10s: () -> Unit,
    onUnlockProTest: () -> Unit,
    onDismiss: () -> Unit""",
            """    canPreviewTheme: Boolean,
    onPreview10s: () -> Unit,
    onDismiss: () -> Unit""",
        ),
        (
            """        confirmButton = {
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
        }""",
            """        confirmButton = {
            FocusableActionButton(
                text = strings.paywallNotNow,
                isPrimary = false,
                onClick = onDismiss
            )
        }""",
        ),
    ],
)

# 4. MainActivity.kt: garante padrão gratuito (Claro + Solaris) se não for PRO e remove callback de teste
apply_patch(
    "app/src/main/java/com/localdrop/app/MainActivity.kt",
    [
        (
            """        currentDeviceName = prefs.getDeviceName(isTv)
        autoAcceptFlag = prefs.isAutoAccept()""",
            """        currentDeviceName = prefs.getDeviceName(isTv)
        autoAcceptFlag = if (ProManager.isPro) prefs.isAutoAccept() else false""",
        ),
        (
            """            var surfaceMode by remember { mutableStateOf(prefs.getSurfaceMode()) }
            var visualProfile by remember { mutableStateOf(prefs.getVisualProfile()) }""",
            """            var surfaceMode by remember {
                val saved = prefs.getSurfaceMode()
                mutableStateOf(if (saved.isPro && !ProManager.isPro) SurfaceMode.LIGHT else saved)
            }
            var visualProfile by remember {
                val saved = prefs.getVisualProfile()
                mutableStateOf(if (saved.isPro && !ProManager.isPro) VisualProfile.SOLARIS_DAYLIGHT else saved)
            }""",
        ),
        (
            """                        onPreview10s = {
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
                        onDismiss = { paywallFeature = null }""",
            """                        onPreview10s = {
                            previewSurface = pendingPreviewSurface
                            previewProfile = pendingPreviewProfile
                            previewSecondsLeft = 10
                            paywallFeature = null
                        },
                        onDismiss = { paywallFeature = null }""",
        ),
    ],
)

# 5. HomeScreen.kt: renomeia logo para InTela mantendo fonte e estilização
apply_patch(
    "app/src/main/java/com/localdrop/app/ui/screens/HomeScreen.kt",
    [
        (
            """                append("Local")
            }
            withStyle(
                SpanStyle(
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Normal
                )
            ) {
                append("Drop")""",
            """                append("In")
            }
            withStyle(
                SpanStyle(
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Normal
                )
            ) {
                append("Tela")""",
        ),
    ],
)

# 6. AppStrings.kt e TransferForegroundService.kt: troca "LocalDrop" por "InTela"
for rel in [
    "app/src/main/java/com/localdrop/app/ui/i18n/AppStrings.kt",
    "app/src/main/java/com/localdrop/app/network/TransferForegroundService.kt",
]:
    p = BASE / rel
    assert p.exists(), f"Arquivo não encontrado: {p}"
    txt = p.read_text(encoding="utf-8")
    assert "LocalDrop" in txt, f"'LocalDrop' não encontrado em {rel}"
    p.write_text(txt.replace("LocalDrop", "InTela"), encoding="utf-8")
    print(f"OK (brand): {rel}")

# 7. strings.xml e settings.gradle.kts: atualiza nome do app e do projeto
strings_xml = BASE / "app/src/main/res/values/strings.xml"
if strings_xml.exists():
    xml_txt = strings_xml.read_text(encoding="utf-8")
    if "LocalDrop" in xml_txt:
        strings_xml.write_text(xml_txt.replace("LocalDrop", "InTela"), encoding="utf-8")
        print("OK (brand): app/src/main/res/values/strings.xml")

apply_patch(
    "settings.gradle.kts",
    [
        ('rootProject.name = "LocalDrop"', 'rootProject.name = "InTela"'),
    ],
)

# 8. Mudança de pacote interno: com.localdrop.app -> br.com.rmax9k.intela
apply_patch(
    "app/build.gradle.kts",
    [
        ('    namespace = "com.localdrop.app"', '    namespace = "br.com.rmax9k.intela"'),
        ('        applicationId = "com.localdrop.app"', '        applicationId = "br.com.rmax9k.intela"'),
    ],
)

old_pkg_dir = BASE / "app/src/main/java/com/localdrop/app"
new_pkg_dir = BASE / "app/src/main/java/br/com/rmax9k/intela"
assert old_pkg_dir.exists(), f"Pasta do pacote antigo não encontrada: {old_pkg_dir}"
assert not new_pkg_dir.exists(), f"Pasta do novo pacote já existe: {new_pkg_dir}"

kt_files = list(old_pkg_dir.rglob("*.kt"))
assert kt_files, "Nenhum arquivo .kt encontrado para migrar pacote."
for kt in kt_files:
    txt = kt.read_text(encoding="utf-8")
    if "com.localdrop.app" in txt:
        kt.write_text(txt.replace("com.localdrop.app", "br.com.rmax9k.intela"), encoding="utf-8")

new_pkg_dir.parent.mkdir(parents=True, exist_ok=True)
shutil.move(str(old_pkg_dir), str(new_pkg_dir))

old_parent = BASE / "app/src/main/java/com/localdrop"
if old_parent.exists() and not any(old_parent.iterdir()):
    old_parent.rmdir()
old_com = BASE / "app/src/main/java/com"
if old_com.exists() and not any(old_com.iterdir()):
    old_com.rmdir()

print("OK: Pacote migrado para br.com.rmax9k.intela")
