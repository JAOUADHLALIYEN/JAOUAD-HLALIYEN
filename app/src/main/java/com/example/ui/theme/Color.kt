package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Obsidian Phosphor Core Surfaces
val ObsidianBg = Color(0xFF0A0D12)
val ObsidianSurface = Color(0xFF10151E)
val ObsidianElevated = Color(0xFF161D29)
val ObsidianHighlight = Color(0xFF1E2838)
val ObsidianBorder = Color(0xFF253244)

// Signature Accents
val PhosphorGreen = Color(0xFF34D399)
val PhosphorGreenDim = Color(0xFF0E3A2E)
val ElectricCyan = Color(0xFF38BDF8)
val AiViolet = Color(0xFFA78BFA)
val AiVioletDim = Color(0xFF281E47)
val SignalAmber = Color(0xFFFBBF24)
val SignalRed = Color(0xFFF87171)

// Neutrals
val TextPrimary = Color(0xFFE6EDF3)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF5D6B7E)

data class TerminalPalette(
    val id: String,
    val displayName: String,
    val background: Color,
    val chrome: Color,
    val elevated: Color,
    val border: Color,
    val promptUser: Color,
    val promptPath: Color,
    val output: Color,
    val muted: Color,
    val info: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val aiAccent: Color,
    val directory: Color,
    val executable: Color
)

val ObsidianPalette = TerminalPalette(
    id = "obsidian",
    displayName = "Obsidian",
    background = ObsidianBg,
    chrome = ObsidianSurface,
    elevated = ObsidianElevated,
    border = ObsidianBorder,
    promptUser = PhosphorGreen,
    promptPath = ElectricCyan,
    output = TextPrimary,
    muted = TextMuted,
    info = ElectricCyan,
    success = PhosphorGreen,
    warning = SignalAmber,
    error = SignalRed,
    aiAccent = AiViolet,
    directory = Color(0xFF60A5FA),
    executable = PhosphorGreen
)

val DraculaPalette = TerminalPalette(
    id = "dracula",
    displayName = "Dracula",
    background = Color(0xFF181926),
    chrome = Color(0xFF212233),
    elevated = Color(0xFF282A3E),
    border = Color(0xFF3D405B),
    promptUser = Color(0xFF50FA7B),
    promptPath = Color(0xFF8BE9FD),
    output = Color(0xFFF8F8F2),
    muted = Color(0xFF6272A4),
    info = Color(0xFF8BE9FD),
    success = Color(0xFF50FA7B),
    warning = Color(0xFFF1FA8C),
    error = Color(0xFFFF5555),
    aiAccent = Color(0xFFBD93F9),
    directory = Color(0xFFBD93F9),
    executable = Color(0xFF50FA7B)
)

val MatrixPalette = TerminalPalette(
    id = "matrix",
    displayName = "Matrix",
    background = Color(0xFF040A06),
    chrome = Color(0xFF08140C),
    elevated = Color(0xFF0E2114),
    border = Color(0xFF1A3D24),
    promptUser = Color(0xFF4ADE80),
    promptPath = Color(0xFF22C55E),
    output = Color(0xFFBBF7D0),
    muted = Color(0xFF4D7C5F),
    info = Color(0xFF86EFAC),
    success = Color(0xFF4ADE80),
    warning = Color(0xFFFDE047),
    error = Color(0xFFFB7185),
    aiAccent = Color(0xFF2DD4BF),
    directory = Color(0xFF34D399),
    executable = Color(0xFFA3E635)
)

val SolarizedPalette = TerminalPalette(
    id = "solarized",
    displayName = "Solarized",
    background = Color(0xFF00212B),
    chrome = Color(0xFF002B36),
    elevated = Color(0xFF073642),
    border = Color(0xFF194B57),
    promptUser = Color(0xFF859900),
    promptPath = Color(0xFF268BD2),
    output = Color(0xFFEEE8D5),
    muted = Color(0xFF657B83),
    info = Color(0xFF2AA198),
    success = Color(0xFF859900),
    warning = Color(0xFFB58900),
    error = Color(0xFFDC322F),
    aiAccent = Color(0xFF6C71C4),
    directory = Color(0xFF268BD2),
    executable = Color(0xFF859900)
)

val AllTerminalPalettes = listOf(
    ObsidianPalette,
    DraculaPalette,
    MatrixPalette,
    SolarizedPalette
)

fun paletteById(id: String): TerminalPalette =
    AllTerminalPalettes.firstOrNull { it.id == id } ?: ObsidianPalette
