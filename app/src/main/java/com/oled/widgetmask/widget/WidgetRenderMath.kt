package com.oled.widgetmask.widget

import kotlin.math.min

/**
 * Transform that maps a host view laid out at (baseW x baseH) dp into a frame of
 * (frameW x frameH) dp, optionally showing only the normalized crop rectangle.
 *
 * All mask / live-preview / visual-crop-editor surfaces use this same math so the
 * cropped spot is identical everywhere. Scaling is always uniform (contain), so
 * widget content is never stretched or "compacted".
 */
data class WidgetTransform(
    val scaleX: Float,
    val scaleY: Float,
    val translationXDp: Float,
    val translationYDp: Float
)

fun WidgetTransform.scaled(factor: Float): WidgetTransform = WidgetTransform(
    scaleX * factor,
    scaleY * factor,
    translationXDp * factor,
    translationYDp * factor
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

    val targetW = (frameW * extraScale).coerceAtLeast(1f)
    val targetH = (frameH * extraScale).coerceAtLeast(1f)
    // Content mode: uniform "contain" fit of the visible content into the frame
    // (text/icons grow with the frame). Frame mode: native 1:1 text/icon size.
    val scale = if (cropActive) {
        if (scaleContent) {
            min(targetW / (cw * safeBaseW), targetH / (ch * safeBaseH)).coerceAtLeast(0.01f)
        } else 1f
    } else if (scaleContent) {
        min(targetW / safeBaseW, targetH / safeBaseH).coerceAtLeast(0.01f)
    } else 1f

    val srcLeftDp = (if (cropActive) cx else 0f) * safeBaseW * scale
    val srcTopDp = (if (cropActive) cy else 0f) * safeBaseH * scale
    val shownW = (if (cropActive) cw else 1f) * safeBaseW * scale
    val shownH = (if (cropActive) ch else 1f) * safeBaseH * scale
    return WidgetTransform(
        scaleX = scale,
        scaleY = scale,
        translationXDp = (targetW - shownW) / 2f - srcLeftDp,
        translationYDp = (targetH - shownH) / 2f - srcTopDp
    )
}

/** Frame size on the mask, including the quick zoom set from the mask tool panel. */
fun MaskWidget.displayFrameSize(): Pair<Float, Float> {
    val zoom = maskZoom.coerceIn(0.5f, 3f)
    return (widthDp * zoom).coerceIn(80f, 1400f) to (heightDp * zoom).coerceIn(60f, 1400f)
}
