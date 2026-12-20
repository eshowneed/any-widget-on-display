package com.oled.widgetmask.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Futuristic OLED palette shared by the setup UI and dialogs.
 * Pure black stays the canvas; neon accents are only used on controls and frames.
 */
object OledPalette {
    val Cyan = Color(0xFF00E5FF)
    val Violet = Color(0xFF8B5CF6)
    val Blue = Color(0xFF3D7EFF)
    val Green = Color(0xFF00FFA3)
    val Danger = Color(0xFFFF4D6D)

    val Panel = Color(0xFF0A1017)
    val PanelElevated = Color(0xFF101A24)
    val PanelDeep = Color(0xFF060A10)
    val Border = Color(0xFF1D3746)
    val TextDim = Color(0xFF8BA3B5)
}

private val OledColorScheme = darkColorScheme(
    primary = OledPalette.Cyan,
    secondary = OledPalette.Violet,
    tertiary = OledPalette.Blue,
    background = Color(0xFF000000),
    surface = OledPalette.Panel,
    surfaceVariant = OledPalette.PanelElevated,
    onPrimary = Color(0xFF000000),
    onSecondary = Color(0xFFFFFFFF),
    onTertiary = Color(0xFFFFFFFF),
    onBackground = Color(0xFFE8F6FF),
    onSurface = Color(0xFFE8F6FF),
    onSurfaceVariant = OledPalette.TextDim,
    outline = OledPalette.Border,
    error = OledPalette.Danger,
    onError = Color(0xFF000000)
)

@Composable
fun OledWidgetMaskTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OledColorScheme,
        typography = MaterialTheme.typography,
        content = content
    )
}
