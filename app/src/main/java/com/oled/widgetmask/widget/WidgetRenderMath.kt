package com.oled.widgetmask.widget

import kotlin.math.min

/**
 * Uniform transform mapping a host view laid out at (baseW x baseH) dp into canvas-frame
 * coordinates (0..frameW, 0..frameH). Never fits or re-centers a crop: it only places the
 * widget inside the canvas at its base scale * zoom plus the user's pan offset.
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

/**
 * Places the widget inside the canvas frame:
 * - scaleContent=true ("Content"): base scale fits the full widget inside the frame (uniform contain).
 * - scaleContent=false ("Frame"): base scale is 1 (native dp size).
 * - maskZoom scales the widget around its own center (independent of frame size and crop window).
 * - panXDp/panYDp move the widget center relative to the canvas center, in canvas dp (post-zoom).
 * At maskZoom=1, pan=(0,0) this is the exact uncropped centered placement.
 */
fun computeWidgetTransform(
    baseW: Float,
    baseH: Float,
    frameW: Float,
    frameH: Float,
    scaleContent: Boolean,
    maskZoom: Float = 1f,
    panXDp: Float = 0f,
    panYDp: Float = 0f
): WidgetTransform {
    val bw = baseW.coerceAtLeast(1f)
    val bh = baseH.coerceAtLeast(1f)
    val fw = frameW.coerceAtLeast(1f)
    val fh = frameH.coerceAtLeast(1f)
    val zoom = maskZoom.coerceIn(0.5f, 3f)
    val baseScale = if (scaleContent) min(fw / bw, fh / bh).coerceAtLeast(0.01f) else 1f
    val s = (baseScale * zoom).coerceAtLeast(0.01f)
    val centerX = fw / 2f + panXDp
    val centerY = fh / 2f + panYDp
    return WidgetTransform(
        scaleX = s,
        scaleY = s,
        translationXDp = centerX - (bw * s) / 2f,
        translationYDp = centerY - (bh * s) / 2f
    )
}

private fun sanitizeWindowNorm(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    frameW: Float,
    frameH: Float
): FloatArray {
    val fw = frameW.coerceAtLeast(1f)
    val fh = frameH.coerceAtLeast(1f)
    val minW = (minOf(14f, fw * 0.5f) / fw).coerceIn(0.001f, 1f)
    val minH = (minOf(14f, fh * 0.5f) / fh).coerceIn(0.001f, 1f)
    val nw = (if (w.isFinite()) w else 1f).coerceIn(minW, 1f)
    val nh = (if (h.isFinite()) h else 1f).coerceIn(minH, 1f)
    val nx = (if (x.isFinite()) x else 0f).coerceIn(0f, (1f - nw).coerceAtLeast(0f))
    val ny = (if (y.isFinite()) y else 0f).coerceIn(0f, (1f - nh).coerceAtLeast(0f))
    return floatArrayOf(nx, ny, nw, nh)
}

/**
 * Resolved crop window on the canvas in normalized frame coords [x, y, w, h] (inside 0..1).
 * - overrideNorm (live crop draft) wins when non-null.
 * - cropModel >= 2 uses cropWin* directly.
 * - cropModel < 2 (legacy saves): converts the legacy widget-relative crop region into a
 *   canvas window around that region on the base-placed widget, so old crops switch to
 *   hide-only immediately with no zoom-to-fit and no repositioning of the widget.
 */
fun computeCropWindowNorm(
    widget: MaskWidget,
    frameW: Float,
    frameH: Float,
    baseW: Float,
    baseH: Float,
    overrideNorm: FloatArray? = null
): FloatArray {
    val fw = frameW.coerceAtLeast(1f)
    val fh = frameH.coerceAtLeast(1f)
    if (overrideNorm != null && overrideNorm.size >= 4) {
        return sanitizeWindowNorm(overrideNorm[0], overrideNorm[1], overrideNorm[2], overrideNorm[3], fw, fh)
    }
    if (widget.cropModel >= 2) {
        return sanitizeWindowNorm(widget.cropWinX, widget.cropWinY, widget.cropWinW, widget.cropWinH, fw, fh)
    }
    val cx = widget.cropX.coerceIn(0f, 1f)
    val cy = widget.cropY.coerceIn(0f, 1f)
    val cw = widget.cropWidth.coerceIn(0.01f, 1f)
    val ch = widget.cropHeight.coerceIn(0.01f, 1f)
    if (cx <= 0.001f && cy <= 0.001f && cw >= 0.999f && ch >= 0.999f) {
        return floatArrayOf(0f, 0f, 1f, 1f)
    }
    val t = computeWidgetTransform(
        baseW = baseW,
        baseH = baseH,
        frameW = fw,
        frameH = fh,
        scaleContent = widget.scaleContent,
        maskZoom = widget.maskZoom,
        panXDp = widget.contentOffsetXDp,
        panYDp = widget.contentOffsetYDp
    )
    val wx0 = (t.translationXDp + cx * baseW * t.scaleX).coerceIn(0f, fw)
    val wy0 = (t.translationYDp + cy * baseH * t.scaleY).coerceIn(0f, fh)
    val wx1 = (t.translationXDp + (cx + cw) * baseW * t.scaleX).coerceIn(0f, fw)
    val wy1 = (t.translationYDp + (cy + ch) * baseH * t.scaleY).coerceIn(0f, fh)
    if (wx1 - wx0 < 1f || wy1 - wy0 < 1f) return floatArrayOf(0f, 0f, 1f, 1f)
    return sanitizeWindowNorm(wx0 / fw, wy0 / fh, (wx1 - wx0) / fw, (wy1 - wy0) / fh, fw, fh)
}

/** Canvas-space crop window in dp [left, top, width, height] relative to the canvas frame's top-left. */
fun computeCropWindowDp(
    widget: MaskWidget,
    frameW: Float,
    frameH: Float,
    baseW: Float,
    baseH: Float,
    overrideNorm: FloatArray? = null
): FloatArray {
    val n = computeCropWindowNorm(widget, frameW, frameH, baseW, baseH, overrideNorm)
    return floatArrayOf(n[0] * frameW, n[1] * frameH, n[2] * frameW, n[3] * frameH)
}

/**
 * Portion of the full widget (normalized 0..1 over baseW x baseH) visible through the crop
 * window + canvas frame at the current widget transform. Returns null when 100% of the
 * widget is visible (no active hiding). Returns w=0,h=0 if the widget is entirely outside.
 */
fun visibleWidgetCrop(
    widget: MaskWidget,
    frameW: Float,
    frameH: Float,
    baseW: Float,
    baseH: Float,
    overrideWindowNorm: FloatArray? = null,
    overridePanX: Float? = null,
    overridePanY: Float? = null
): FloatArray? {
    val bw = baseW.coerceAtLeast(1f)
    val bh = baseH.coerceAtLeast(1f)
    val fw = frameW.coerceAtLeast(1f)
    val fh = frameH.coerceAtLeast(1f)
    val win = computeCropWindowNorm(widget, fw, fh, bw, bh, overrideWindowNorm)
    val panX = overridePanX ?: widget.contentOffsetXDp
    val panY = overridePanY ?: widget.contentOffsetYDp
    val t = computeWidgetTransform(
        baseW = bw,
        baseH = bh,
        frameW = fw,
        frameH = fh,
        scaleContent = widget.scaleContent,
        maskZoom = widget.maskZoom,
        panXDp = panX,
        panYDp = panY
    )
    val clipL = (win[0] * fw).coerceIn(0f, fw)
    val clipT = (win[1] * fh).coerceIn(0f, fh)
    val clipR = ((win[0] + win[2]) * fw).coerceIn(clipL, fw)
    val clipB = ((win[1] + win[3]) * fh).coerceIn(clipT, fh)
    val u0 = ((clipL - t.translationXDp) / t.scaleX).coerceIn(0f, bw)
    val v0 = ((clipT - t.translationYDp) / t.scaleY).coerceIn(0f, bh)
    val u1 = ((clipR - t.translationXDp) / t.scaleX).coerceIn(0f, bw)
    val v1 = ((clipB - t.translationYDp) / t.scaleY).coerceIn(0f, bh)
    if (u1 - u0 <= 0.5f || v1 - v0 <= 0.5f) return floatArrayOf(0f, 0f, 0f, 0f)
    if (u0 <= 0.5f && v0 <= 0.5f && u1 >= bw - 0.5f && v1 >= bh - 0.5f) return null
    return floatArrayOf(u0 / bw, v0 / bh, (u1 - u0) / bw, (v1 - v0) / bh)
}

/**
 * Canvas frame size in dp on the mask. The frame is controlled ONLY by its own width/height
 * (never scaled by maskZoom; maskZoom scales the widget inside the canvas).
 */
fun MaskWidget.displayFrameSize(): Pair<Float, Float> =
    widthDp.coerceIn(80, 1200).toFloat() to heightDp.coerceIn(60, 1200).toFloat()

/** Valid canvas frame bounds (dp), independent of widget zoom. */
fun displayFrameBounds(zoom: Float = 1f): FloatArray = floatArrayOf(80f, 1200f, 60f, 1200f)
