package com.oled.widgetmask.widget

import kotlin.math.min

/**
 * Transform that maps a host view laid out at (baseW x baseH) dp into a frame of
 * (frameW x frameH) dp, optionally showing only the normalized crop rectangle.
 *
 * All mask / live-preview / visual-crop-editor surfaces use this same math so the
 * cropped spot is identical everywhere. The crop is scaled uniformly (contain) and
 * centered, so it never stretches or "compacts" the widget content.
 */
data class WidgetTransform(
    val scaleX: Float,
    val scaleY: Float,
    val translationXDp: Float,
    val translationYDp: Float
)

fun computeWidgetTransform(
    baseW: Float,
    baseH: Float,
    frameW: Float,
    frameH: Float,
    scaleContent: Boolean,
    cropX: Float,
    cropY: Float,
    cropW: Float,
    cropH: Float,
    extraScale: Float = 1f
): WidgetTransform {
    val safeBaseW = baseW.coerceAtLeast(1f)
    val safeBaseH = baseH.coerceAtLeast(1f)
    val cx = cropX.coerceIn(0f, 0.95f)
    val cy = cropY.coerceIn(0f, 0.95f)
    val cw = cropW.coerceIn(0.05f, 1f - cx)
    val ch = cropH.coerceIn(0.05f, 1f - cy)
    val cropActive = cx > 0.0001f || cy > 0.0001f || cw < 0.9999f || ch < 0.9999f

    val targetW = frameW * extraScale
    val targetH = frameH * extraScale
    var sX = (if (scaleContent) frameW / safeBaseW else 1f) * extraScale
    var sY = (if (scaleContent) frameH / safeBaseH else 1f) * extraScale

    // With crop active, magnify the selected region uniformly until it just fits the
    // frame (no distortion, no extra content outside the selected rectangle).
    if (cropActive) {
        val zoom = min(targetW / (cw * safeBaseW * sX), targetH / (ch * safeBaseH * sY))
            .coerceAtLeast(0.01f)
        sX *= zoom
        sY *= zoom
    }

    val srcLeftDp = (if (cropActive) cx else 0f) * safeBaseW * sX
    val srcTopDp = (if (cropActive) cy else 0f) * safeBaseH * sY
    val shownW = (if (cropActive) cw else 1f) * safeBaseW * sX
    val shownH = (if (cropActive) ch else 1f) * safeBaseH * sY
    val tx = (targetW - shownW) / 2f - srcLeftDp
    val ty = (targetH - shownH) / 2f - srcTopDp

    return WidgetTransform(sX, sY, tx, ty)
}

/** Frame size on the mask, including the quick zoom set from the mask tool panel. */
fun MaskWidget.displayFrameSize(): Pair<Float, Float> {
    val zoom = maskZoom.coerceIn(0.5f, 3f)
    return (widthDp * zoom).coerceIn(80f, 1400f) to (heightDp * zoom).coerceIn(60f, 1400f)
}
