package br.com.rmax9k.intela.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

fun buildLocalDropColorScheme(
    surfaceMode: SurfaceMode,
    profile: VisualProfile
): ColorScheme {
    val accent = profile.swatchColor

    return when (surfaceMode) {
        SurfaceMode.LIGHT -> lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            background = Color(0xFFF4F6F9),
            onBackground = Color(0xFF111827),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF111827),
            surfaceVariant = Color(0xFFE9EDF4),
            onSurfaceVariant = Color(0xFF4B5563),
            outline = Color(0xFFD1D5DB)
        )

        SurfaceMode.DARK -> darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF0B0E14),
            background = Color(0xFF12151C),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF1B202B),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF242B38),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF334155)
        )

        SurfaceMode.PURE_DARK -> darkColorScheme(
            primary = accent,
            onPrimary = Color.Black,
            background = Color(0xFF000000),
            onBackground = Color(0xFFF8FAFC),
            surface = Color(0xFF0D0F14),
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = Color(0xFF161922),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF272C38)
        )
    }
}
