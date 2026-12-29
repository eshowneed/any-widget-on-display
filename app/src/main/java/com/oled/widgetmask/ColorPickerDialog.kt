package com.oled.widgetmask

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

private fun argbFromHsv(hue: Float, sat: Float, value: Float, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    return android.graphics.Color.HSVToColor(a, floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)))
}

/**
 * Full HSV color picker (saturation/value square, rainbow hue bar, alpha bar, hex input,
 * curated presets, original-vs-new preview). Previews live via [onPreview] while editing;
 * [onApply] commits, [onCancel] dismisses (caller reverts live preview on cancel).
 */
@Composable
fun ColorPickerDialog(
    title: String,
    initialArgb: Int,
    onPreview: (Int) -> Unit,
    onApply: (Int) -> Unit,
    onCancel: () -> Unit
) {
    val startArgb = remember { initialArgb }
    val startHsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(startArgb, it) }
    }
    var hue by remember { mutableFloatStateOf(startHsv[0].coerceIn(0f, 360f)) }
    var sat by remember { mutableFloatStateOf(startHsv[1].coerceIn(0f, 1f)) }
    var value by remember { mutableFloatStateOf(startHsv[2].coerceIn(0f, 1f)) }
    var alpha by remember { mutableFloatStateOf(((startArgb ushr 24) and 0xFF) / 255f) }
    var hexText by remember { mutableStateOf(String.format("%06X", startArgb and 0xFFFFFF)) }
    var editingHex by remember { mutableStateOf(false) }

    val latestOnPreview by rememberUpdatedState(onPreview)

    val currentArgb = argbFromHsv(hue, sat, value, alpha)

    fun applyHsv(newHue: Float, newSat: Float, newVal: Float, newAlpha: Float) {
        hue = newHue.coerceIn(0f, 360f)
        sat = newSat.coerceIn(0f, 1f)
        value = newVal.coerceIn(0f, 1f)
        alpha = newAlpha.coerceIn(0f, 1f)
        editingHex = false
        hexText = String.format("%06X", argbFromHsv(hue, sat, value, 1f) and 0xFFFFFF)
        latestOnPreview(argbFromHsv(hue, sat, value, alpha))
    }

    val cyan = Color(0xFF00E5FF)
    val green = Color(0xFF7CFFB2)
    val accent = Color(0xFF4A90E2)
    val subtle = Color(0xFF9AA7B8)
    val maxCardH = (LocalConfiguration.current.screenHeightDp.dp - 32.dp).coerceAtLeast(300.dp)

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onCancel() }) },
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxCardH)
                .padding(horizontal = 14.dp, vertical = 16.dp)
                .imePadding()
                .pointerInput(Unit) { detectTapGestures { } }
                .border(1.5.dp, cyan.copy(alpha = 0.75f), RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xF5121A26)),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = cyan, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text("Live preview on widget · Apply to save, Cancel to revert", color = subtle, fontSize = 10.sp, maxLines = 1)
                    }
                    IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = subtle, modifier = Modifier.size(18.dp))
                    }
                }

                // Old vs New preview + hex input
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(startArgb))
                                .border(1.dp, Color(0xFF6B7F94), RoundedCornerShape(9.dp))
                        )
                        Text("Old", color = subtle, fontSize = 9.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(currentArgb))
                                .border(2.dp, green, RoundedCornerShape(9.dp))
                        )
                        Text("New", color = green, fontSize = 9.sp)
                    }
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { raw ->
                            editingHex = true
                            val cleaned = raw.replace("#", "").uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(8)
                            hexText = cleaned
                            val hsv = FloatArray(3)
                            when (cleaned.length) {
                                6 -> {
                                    val rgb = cleaned.toInt(16)
                                    android.graphics.Color.colorToHSV(0xFF000000.toInt() or rgb, hsv)
                                    hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                                    latestOnPreview(argbFromHsv(hue, sat, value, alpha))
                                }
                                8 -> {
                                    val argb = cleaned.toLong(16).toInt()
                                    android.graphics.Color.colorToHSV(argb, hsv)
                                    hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                                    alpha = ((argb ushr 24) and 0xFF) / 255f
                                    latestOnPreview(argbFromHsv(hue, sat, value, alpha))
                                }
                            }
                        },
                        singleLine = true,
                        prefix = { Text("#", color = subtle, fontSize = 13.sp) },
                        label = { Text("RRGGBB or AARRGGBB", fontSize = 9.sp) },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = green, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = cyan,
                            unfocusedBorderColor = Color(0xFF355070),
                            focusedLabelColor = cyan,
                            unfocusedLabelColor = subtle,
                            cursorColor = green
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Saturation / Value square
                var padSize by remember { mutableStateOf(IntSize.Zero) }
                val pureHue = Color(android.graphics.Color.HSVToColor(255, floatArrayOf(hue.coerceIn(0f, 360f), 1f, 1f)))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(166.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.5.dp, Color(0xFF4A607A), RoundedCornerShape(12.dp))
                        .onSizeChanged { padSize = it }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                fun applyAt(pos: Offset) {
                                    val w = padSize.width.toFloat().coerceAtLeast(1f)
                                    val h = padSize.height.toFloat().coerceAtLeast(1f)
                                    val ns = (pos.x / w).coerceIn(0f, 1f)
                                    val nv = (1f - pos.y / h).coerceIn(0f, 1f)
                                    applyHsv(hue, ns, nv, alpha)
                                }
                                applyAt(down.position)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) break
                                    if (ch.positionChanged()) {
                                        ch.consume()
                                        applyAt(ch.position)
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pureHue)))
                        drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        val cx = sat * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(Color.Black, radius = 11.dp.toPx(), center = Offset(cx, cy))
                        drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx()))
                        drawCircle(Color(currentArgb), radius = 5.dp.toPx(), center = Offset(cx, cy))
                    }
                }

                // Hue bar
                var hueWidth by remember { mutableStateOf(1f) }
                val hueStops = listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map {
                    Color(android.graphics.Color.HSVToColor(255, floatArrayOf(it.coerceAtMost(359.99f), 1f, 1f)))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .onSizeChanged { hueWidth = it.width.toFloat().coerceAtLeast(1f) }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                fun applyHueAt(pos: Offset) {
                                    applyHsv((pos.x / hueWidth).coerceIn(0f, 1f) * 360f, sat, value, alpha)
                                }
                                applyHueAt(down.position)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) break
                                    if (ch.positionChanged()) {
                                        ch.consume()
                                        applyHueAt(ch.position)
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRoundRect(brush = Brush.horizontalGradient(hueStops), size = Size(size.width, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                        val hx = (hue / 360f).coerceIn(0f, 1f) * size.width
                        drawRect(Color.Black.copy(alpha = 0.7f), Offset(hx - 4.dp.toPx(), 0f), Size(8.dp.toPx(), size.height))
                        drawRect(Color.White, Offset(hx - 2.5.dp.toPx(), 0f), Size(5.dp.toPx(), size.height))
                    }
                }

                // Alpha bar
                var alphaWidth by remember { mutableStateOf(1f) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .onSizeChanged { alphaWidth = it.width.toFloat().coerceAtLeast(1f) }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                fun applyAlphaAt(pos: Offset) {
                                    applyHsv(hue, sat, value, (pos.x / alphaWidth).coerceIn(0f, 1f))
                                }
                                applyAlphaAt(down.position)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) break
                                    if (ch.positionChanged()) {
                                        ch.consume()
                                        applyAlphaAt(ch.position)
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cell = 10.dp.toPx()
                        val cols = (size.width / cell).toInt() + 1
                        val rows = (size.height / cell).toInt() + 1
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                val shade = if ((r + c) % 2 == 0) Color(0xFF5A6B7D) else Color(0xFF2A3542)
                                drawRect(shade, Offset(c * cell, r * cell), Size(cell, cell))
                            }
                        }
                        val transparentHue = Color(android.graphics.Color.HSVToColor(0, floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))))
                        val opaqueHue = Color(android.graphics.Color.HSVToColor(255, floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))))
                        drawRect(brush = Brush.horizontalGradient(listOf(transparentHue, opaqueHue)), size = size)
                        val ax = alpha.coerceIn(0f, 1f) * size.width
                        drawCircle(Color.Black.copy(alpha = 0.85f), radius = 11.dp.toPx(), center = Offset(ax, size.height / 2f))
                        drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(ax, size.height / 2f))
                        drawCircle(opaqueHue, radius = 6.dp.toPx(), center = Offset(ax, size.height / 2f))
                    }
                }
                Text("Opacity ${(alpha * 100).roundToInt()}%", color = subtle, fontSize = 10.sp, modifier = Modifier.align(Alignment.End))

                // Presets
                val presets = listOf(
                    0x00000000, 0xFF000000.toInt(), 0xFF1A1A1A.toInt(), 0xFF555555.toInt(), 0xFFFFFFFF.toInt(), 0xFF00E5FF.toInt(), 0xFF7CFFB2.toInt(),
                    0xFF4A90E2.toInt(), 0xFFB388FF.toInt(), 0xFFFFC107.toInt(), 0xFFFF7A45.toInt(), 0xFFFF5252.toInt(), 0xFFFF80AB.toInt(), 0xFF00BFA5.toInt()
                )
                presets.chunked(7).forEach { rowColors ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        rowColors.forEach { preset ->
                            val isClear = preset == 0
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isClear) Color(0xFF1C2733) else Color(preset))
                                    .border(
                                        width = if (currentArgb == preset) 2.5.dp else 1.dp,
                                        color = if (currentArgb == preset) green else Color(0xFF6B7F94),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(preset, hsv)
                                        applyHsv(hsv[0], hsv[1], hsv[2], ((preset ushr 24) and 0xFF) / 255f)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isClear) {
                                    Icon(Icons.Filled.Close, contentDescription = "Transparent", tint = Color(0xFFFF8A80), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val hsv = FloatArray(3)
                        android.graphics.Color.colorToHSV(startArgb, hsv)
                        applyHsv(hsv[0], hsv[1], hsv[2], ((startArgb ushr 24) and 0xFF) / 255f)
                    }) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", color = accent, fontSize = 12.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onCancel) { Text("Cancel", color = subtle, fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { onApply(argbFromHsv(hue, sat, value, alpha)) }) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = green, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Apply", color = green, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    }
}
