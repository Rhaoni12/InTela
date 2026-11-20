package com.localdrop.app

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.localdrop.app.ui.screens.AppearanceScreen
import com.localdrop.app.ui.screens.HomeScreen
import com.localdrop.app.ui.theme.LocalDropTheme
import com.localdrop.app.ui.theme.SurfaceMode
import com.localdrop.app.ui.theme.VisualProfile

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val isTv = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val deviceName = Build.MODEL ?: if (isTv) "Smart TV" else "Dispositivo Android"

        setContent {
            var surfaceMode by remember { mutableStateOf(SurfaceMode.LIGHT) }
            var visualProfile by remember { mutableStateOf(VisualProfile.SOLARIS_DAYLIGHT) }
            var autoAccept by remember { mutableStateOf(false) }
            var showSettings by remember { mutableStateOf(false) }

            LocalDropTheme(
                surfaceMode = surfaceMode,
                visualProfile = visualProfile
            ) {
                if (showSettings) {
                    AppearanceScreen(
                        currentSurface = surfaceMode,
                        currentProfile = visualProfile,
                        isTv = isTv,
                        autoAccept = autoAccept,
                        onSelectSurface = { surfaceMode = it },
                        onSelectProfile = { visualProfile = it },
                        onToggleAutoAccept = { autoAccept = it },
                        onBack = { showSettings = false }
                    )
                } else {
                    HomeScreen(
                        deviceName = deviceName,
                        isTv = isTv,
                        localIp = "192.168.0.10",
                        onOpenSettings = { showSettings = true }
                    )
                }
            }
        }
    }
}
