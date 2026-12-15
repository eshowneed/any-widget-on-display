package com.oled.widgetmask.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val OledColorScheme = darkColorScheme(
    primary = Color(0xFF80CBC4),
    secondary = Color(0xFFB0BEC5),
    background = Color(0xFF000000),
    surface = Color(0xFF121212),
    onPrimary = Color(0xFF000000),
    onBackground = Color(0xFFECEFF1),
    onSurface = Color(0xFFECEFF1)
)

@Composable
fun OledWidgetMaskTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OledColorScheme,
        typography = MaterialTheme.typography,
        content = content
    )
}
