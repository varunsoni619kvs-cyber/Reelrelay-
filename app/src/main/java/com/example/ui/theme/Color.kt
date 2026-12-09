package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Monochrome Obsidian, Graphite & Brushed Silver Palette
val ObsidianBlack = Color(0xFF0A0B0E)
val CharcoalBase = Color(0xFF121419)
val GraphiteSurface = Color(0xFF1A1D24)
val SmokedPewter = Color(0xFF232730)
val SlateElevated = Color(0xFF2B303B)
val MetallicBorder = Color(0xFF39404E)
val SubtleDivider = Color(0xFF272C36)

val PlatinumSilver = Color(0xFFE7EAEF)
val ChromeHighlight = Color(0xFFF5F7FA)
val BrushedAluminum = Color(0xFFA7B0BE)
val SteelMuted = Color(0xFF727B8A)
val DarkInk = Color(0xFF0C0E12)

// Restrained Status Accents
val LiveSilverSage = Color(0xFF7AD6A8)
val LiveSilverSageContainer = Color(0xFF162C23)
val PausedSlate = Color(0xFF8A93A2)
val ErrorCoral = Color(0xFFE58C8A)
val ErrorCoralContainer = Color(0xFF341B1D)
val TestSilverBlue = Color(0xFF9EB9DC)
val TestSilverBlueContainer = Color(0xFF1C2736)

object ReelRelayGradients {
    val ScreenBackground: Brush = Brush.verticalGradient(
        colors = listOf(ObsidianBlack, CharcoalBase, Color(0xFF161920))
    )

    val CardSurface: Brush = Brush.linearGradient(
        colors = listOf(GraphiteSurface, SmokedPewter)
    )

    val ElevatedCardSurface: Brush = Brush.linearGradient(
        colors = listOf(SmokedPewter, SlateElevated)
    )

    val MetallicBorderBrush: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF565E6E), Color(0xFF2A2F3A), Color(0xFF474E5D))
    )

    val SilverPrimaryButton: Brush = Brush.horizontalGradient(
        colors = listOf(ChromeHighlight, Color(0xFFC8CFD9))
    )
}
