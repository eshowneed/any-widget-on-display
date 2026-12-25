package com.oled.widgetmask.widget

import kotlin.math.min

/**
 * Uniform transform mapping a host view laid out at (baseW x baseH) dp into a
 * (frameW x frameH) dp box, optionally showing only the normalized crop rectangle.
 *
 * Content mode (scaleContent=true): fits the selected region to the frame (uniform contain).
 * Frame mode (scaleContent=false): keeps content at native size * [nativeScaleCap] so
 * resizing the frame does not resize text/icons; zoom still scales frame+content together.
 * The selected region is always centered and never stretched.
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
    extraScale: Float = 1f,
    nativeSizeOnly: Boolean = !scaleContent,
    nativeScaleCap: Float = 1f
): WidgetTransform {
    val safeBaseW = baseW.coerceAtLeast(1f)
    val safeBaseH = baseH.coerceAtLeast(1f)
    val cx = cropX.coerceIn(0f, 0.95f)
    val cy = cropY.coerceIn(0f, 0.95f)
    val cw = cropW.coerceIn(0.05f, 1f - cx)
    val ch = cropH.coerceIn(0.05f, 1f - cy)
    val srcW = (cw * safeBaseW).coerceAtLeast(1f)
    val srcH = (ch * safeBaseH).coerceAtLeast(1f)
    val targetW = (frameW * extraScale).coerceAtLeast(1f)
    val targetH = (frameH * extraScale).coerceAtLeast(1f)
    val isCropped = cx > 0.001f || cy > 0.001f || cw < 0.999f || ch < 0.999f

    val scale = when {
        // Cropped region: always fit the selected region exactly into the frame so
        // editor selection == preview == mask (no "shows more than cropped area").
        isCropped -> min(targetW / srcW, targetH / srcH)
        nativeSizeOnly -> {
            // Frame-only (no crop): keep native content size (scaled only by zoom).
            // Resizing the frame changes the window, not the content size.
            nativeScaleCap
        }
        else -> {
            // Content mode: fit the whole widget into the frame.
            min(targetW / srcW, targetH / srcH)
        }
    }.coerceAtLeast(0.01f)

    // Center of the selected source region in host coordinates.
    val centerSrcX = (cx + cw / 2f) * safeBaseW
    val centerSrcY = (cy + ch / 2f) * safeBaseH
    return WidgetTransform(
        scaleX = scale,
        scaleY = scale,
        translationXDp = targetW / 2f - centerSrcX * scale,
        translationYDp = targetH / 2f - centerSrcY * scale
    )
}

/** Frame size on the mask, including the quick zoom set from the mask tool panel. */
fun MaskWidget.displayFrameSize(): Pair<Float, Float> {
    val zoom = maskZoom.coerceIn(0.5f, 3f)
    return (widthDp * zoom).coerceIn(80f, 1400f) to (heightDp * zoom).coerceIn(60f, 1400f)
}
