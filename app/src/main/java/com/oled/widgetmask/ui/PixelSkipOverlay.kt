package com.oled.widgetmask.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.roundToInt

/**
 * Draws a black dither mask over content. On OLED, black pixels are off, so masking a
 * percentage of pixels reduces power at the cost of visible dimming/grain.
 * [percent] is clamped to 0..75. 0 disables the overlay.
 */
@Composable
fun PixelSkipOverlay(percent: Int, modifier: Modifier = Modifier) {
    val p = percent.coerceIn(0, 75)
    if (p <= 0) return

    val paint = remember(p) {
        val pattern = buildPatternBitmap(p)
        Paint().apply {
            isAntiAlias = false
            isFilterBitmap = false
            shader = BitmapShader(pattern, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
        }
    }
}

/**
 * Builds a small ARGB bitmap where masked pixels are opaque black and others are transparent.
 * Uses an ordered 8x8 Bayer threshold so the pattern looks uniform.
 */
private fun buildPatternBitmap(percent: Int): Bitmap {
    val size = 8
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val threshold = ((percent.coerceIn(0, 100) / 100f) * (size * size)).roundToInt()
    // 8x8 Bayer matrix values 0..63
    val bayer = intArrayOf(
        0, 32,  8, 40,  2, 34, 10, 42,
        48, 16, 56, 24, 50, 18, 58, 26,
        12, 44,  4, 36, 14, 46,  6, 38,
        60, 28, 52, 20, 62, 30, 54, 22,
        3, 35, 11, 43,  1, 33,  9, 41,
        51, 19, 59, 27, 49, 17, 57, 25,
        15, 47,  7, 39, 13, 45,  5, 37,
        63, 31, 55, 23, 61, 29, 53, 21
    )
    for (y in 0 until size) {
        for (x in 0 until size) {
            val rank = bayer[y * size + x]
            val on = rank < threshold
            bmp.setPixel(x, y, if (on) 0xFF000000.toInt() else 0x00000000)
        }
    }
    return bmp
}
