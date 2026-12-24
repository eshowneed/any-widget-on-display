package com.oled.widgetmask.widget

import kotlin.math.min

/**
 * Uniform transform mapping a host view laid out at (baseW x baseH) dp into a
 * (frameW x frameH) dp box, optionally showing only the normalized crop rectangle.
 *
 * [nativeSizeOnly] (Frame scale mode) caps the base scale at [nativeScaleCap] —
 * native size (1x) at default zoom — so enlarging the frame by resizing does not
 * enlarge text/icons. Content mode fits the region to the frame. Zoom enters via
 * the displayed frame size AND [nativeScaleCap] (= maskZoom), so zoom grows the
 * frame and its content by the exact same factor in both scale modes, independent
 * of the scale mode. The chosen region is always centered, never stretched.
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

    var scale = min(targetW / srcW, targetH / srcH)
    if (nativeSizeOnly) scale = min(scale, nativeScaleCap)
    scale = scale.coerceAtLeast(0.01f)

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
