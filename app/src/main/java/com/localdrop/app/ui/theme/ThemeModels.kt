package com.localdrop.app.ui.theme

import androidx.compose.ui.graphics.Color

enum class SurfaceMode(
    val label: String,
    val isPro: Boolean
) {
    LIGHT("Claro", isPro = false),
    DARK("Escuro", isPro = false),
    PURE_DARK("Dark Puro", isPro = true)
}

enum class VisualProfile(
    val title: String,
    val description: String,
    val swatchColor: Color,
    val isPro: Boolean
) {
    TITANIUM_MINIMAL(
        title = "Titanium Minimal (Monocromático)",
        description = "Acabamento metálico em grafite e prata inspirado em controles físicos dedicados",
        swatchColor = Color(0xFF94A3B8),
        isPro = true
    ),
    SOLARIS_DAYLIGHT(
        title = "Solaris Daylight (Uso Diurno)",
        description = "Índigo e grafite de alto contraste projetado para ambientes claros",
        swatchColor = Color(0xFF6366F1),
        isPro = false
    ),
    OBSIDIAN_CYBER(
        title = "Obsidian Cyber",
        description = "Azul elétrico de alta nitidez sobre base marinho",
        swatchColor = Color(0xFF38BDF8),
        isPro = true
    ),
    EMERALD_PULSE(
        title = "Emerald Pulse",
        description = "Verde esmeralda tático de alto contraste",
        swatchColor = Color(0xFF10B981),
        isPro = true
    ),
    AMBER_NIGHT(
        title = "Amber Night (Conforto Noturno)",
        description = "Espectro âmbar aquecido sem emissão de luz azul para ambientes escuros",
        swatchColor = Color(0xFFF59E0B),
        isPro = true
    )
}
