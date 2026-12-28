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
    // Clamp size first, then position against (1 - size) so the coerceIn range can
    // never become empty from float rounding (e.g. cropX=0.98 -> 1f - 0.98f = 0.01999998).
    val cw = cropW.coerceIn(0.02f, 1f)
    val ch = cropH.coerceIn(0.02f, 1f)
    val cx = cropX.coerceIn(0f, (1f - cw).coerceAtLeast(0f))
    val cy = cropY.coerceIn(0f, (1f - ch).coerceAtLeast(0f))
    val srcW = (cw * safeBaseW).coerceAtLeast(1f)
    val srcH = (ch * safeBaseH).coerceAtLeast(1f)
    val targetW = (frameW * extraScale).coerceAtLeast(1f)
    val targetH = (frameH * extraScale).coerceAtLeast(1f)

    val scale = when {
        // Frame-only: keep native content size (scaled only by zoom) when full,
        // but magnify a smaller crop so Width/Height sliders zoom the selected
        // region instead of just panning it like Left/Top do.
        nativeSizeOnly -> nativeScaleCap / ((cw + ch) / 2f)
        // Content mode (cropped or full): fit the selected region into the frame.
        else -> min(targetW / srcW, targetH / srcH)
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

/**
 * Valid displayed frame bounds (dp) for the given zoom, matching [displayFrameSize]
 * and persisted widthDp (80..1200) / heightDp (60..1200) limits so drag/resize
 * commit values always match what prefs emit (no snap-back or stuck drag frames).
 */
fun displayFrameBounds(zoom: Float): FloatArray {
    val z = zoom.coerceIn(0.5f, 3f)
    val minW = maxOf(80f, 120f * z)
    val maxW = minOf(1400f, 1200f * z)
    val minH = maxOf(60f, 80f * z)
    val maxH = minOf(1400f, 1200f * z)
    return floatArrayOf(minW, maxW, minH, maxH)
}
