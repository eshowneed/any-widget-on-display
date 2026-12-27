package com.oled.widgetmask.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.roundToInt

/**
 * Draws a black dither mask over content. On OLED, black pixels are off, so masking a
 * percentage of pixels reduces power at the cost of visible dimming/grain.
 * [percent] is clamped to 0..75. 0 disables the overlay.
 *
 * Intended to cover only the visible viewport. Uses plain bitmap blits instead of a
 * native BitmapShader: a tiled shader over a very tall scroll canvas can trigger HWUI
 * layer/GPU-limit glitches on some devices where sibling AppWidgetHostViews flash or
 * vanish until the next invalidation (scroll or burn-in nudge).
 */
@Composable
fun PixelSkipOverlay(percent: Int, modifier: Modifier = Modifier) {
    val p = percent.coerceIn(0, 75)
    if (p <= 0) return

    val tile = remember(p) { buildTileImageBitmap(p) }
    val tileSize = tile.width.toFloat()

    Canvas(modifier = modifier.fillMaxSize()) {
        var y = 0f
        while (y < size.height) {
            var x = 0f
            while (x < size.width) {
                drawImage(tile, topLeft = Offset(x, y))
                x += tileSize
            }
            y += tileSize
        }
    }
}

/**
 * Builds a pre-tiled 128x128 ARGB bitmap (16x16 repeats of an 8x8 Bayer pattern) where
 * masked pixels are opaque black and others are transparent, so the overlay can be drawn
 * with simple drawImage blits and no shader.
 */
private fun buildTileImageBitmap(percent: Int): ImageBitmap {
    val patternSize = 8
    val repeats = 16
    val tileSize = patternSize * repeats
    val bmp = Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888)
    val threshold = ((percent.coerceIn(0, 100) / 100f) * (patternSize * patternSize)).roundToInt()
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
    for (ty in 0 until repeats) {
        for (tx in 0 until repeats) {
            for (y in 0 until patternSize) {
                for (x in 0 until patternSize) {
                    val on = bayer[y * patternSize + x] < threshold
                    bmp.setPixel(tx * patternSize + x, ty * patternSize + y, if (on) 0xFF000000.toInt() else 0x00000000)
                }
            }
        }
    }
    return bmp.asImageBitmap()
}
