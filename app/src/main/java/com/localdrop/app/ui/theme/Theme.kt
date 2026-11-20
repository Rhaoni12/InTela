package com.localdrop.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Composable
fun LocalDropTheme(
    surfaceMode: SurfaceMode = SurfaceMode.LIGHT,
    visualProfile: VisualProfile = VisualProfile.SOLARIS_DAYLIGHT,
    content: @Composable () -> Unit
) {
    val colorScheme = buildLocalDropColorScheme(surfaceMode, visualProfile)

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
