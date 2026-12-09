package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ReelRelayDarkColorScheme = darkColorScheme(
    primary = PlatinumSilver,
    onPrimary = DarkInk,
    primaryContainer = SlateElevated,
    onPrimaryContainer = ChromeHighlight,
    secondary = BrushedAluminum,
    onSecondary = DarkInk,
    secondaryContainer = SmokedPewter,
    onSecondaryContainer = PlatinumSilver,
    tertiary = LiveSilverSage,
    onTertiary = DarkInk,
    tertiaryContainer = LiveSilverSageContainer,
    onTertiaryContainer = LiveSilverSage,
    background = ObsidianBlack,
    onBackground = PlatinumSilver,
    surface = CharcoalBase,
    onSurface = PlatinumSilver,
    surfaceVariant = GraphiteSurface,
    onSurfaceVariant = BrushedAluminum,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = CharcoalBase,
    surfaceContainer = GraphiteSurface,
    surfaceContainerHigh = SmokedPewter,
    surfaceContainerHighest = SlateElevated,
    outline = MetallicBorder,
    outlineVariant = SubtleDivider,
    error = ErrorCoral,
    onError = DarkInk,
    errorContainer = ErrorCoralContainer,
    onErrorContainer = ErrorCoral
)

val ReelRelayShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ReelRelayTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ReelRelayDarkColorScheme,
        typography = ReelRelayTypography,
        shapes = ReelRelayShapes,
        content = content
    )
}
