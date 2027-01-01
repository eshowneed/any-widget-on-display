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
 * Maps a widget-picture-space crop [u, v, uw, uh] (normalized over the widget's base size)
 * to the matching hide-only window on the canvas frame, normalized over [frameW, frameH].
 * Because it uses the widget's current transform, the window moves and scales with the
 * widget picture whenever pan or zoom changes, and is clipped to the canvas bounds.
 */
fun widgetCropToCanvasNorm(
    widgetCrop: FloatArray,
    widget: MaskWidget,
    frameW: Float,
    frameH: Float,
    baseW: Float,
    baseH: Float,
    panXDp: Float = widget.contentOffsetXDp,
    panYDp: Float = widget.contentOffsetYDp
): FloatArray {
    val fw = frameW.coerceAtLeast(1f)
    val fh = frameH.coerceAtLeast(1f)
    val bw = baseW.coerceAtLeast(1f)
    val bh = baseH.coerceAtLeast(1f)
    val t = computeWidgetTransform(
        baseW = bw,
        baseH = bh,
        frameW = fw,
        frameH = fh,
        scaleContent = widget.scaleContent,
        maskZoom = widget.maskZoom,
        panXDp = panXDp,
        panYDp = panYDp
    )
    val u0 = widgetCrop[0].coerceIn(0f, 1f)
    val v0 = widgetCrop[1].coerceIn(0f, 1f)
    val uw = widgetCrop[2].coerceIn(0.001f, (1f - u0).coerceAtLeast(0.001f))
    val vh = widgetCrop[3].coerceIn(0.001f, (1f - v0).coerceAtLeast(0.001f))
    // Flip mirrors the picture inside its transformed box; mirror the normalized region too.
    val du0 = (if (widget.flipX) 1f - u0 - uw else u0).coerceIn(0f, 1f)
    val dv0 = (if (widget.flipY) 1f - v0 - vh else v0).coerceIn(0f, 1f)
    val cl = (t.translationXDp + du0 * bw * t.scaleX).coerceIn(0f, fw)
    val ct = (t.translationYDp + dv0 * bh * t.scaleY).coerceIn(0f, fh)
    val cr = (t.translationXDp + (du0 + uw) * bw * t.scaleX).coerceIn(cl, fw)
    val cb = (t.translationYDp + (dv0 + vh) * bh * t.scaleY).coerceIn(ct, fh)
    return sanitizeWindowNorm(cl / fw, ct / fh, (cr - cl) / fw, (cb - ct) / fh, fw, fh)
}

/** Inverse of [widgetCropToCanvasNorm]: converts a canvas window into a widget-picture crop. */
fun canvasToWidgetCropNorm(
    canvasNorm: FloatArray,
    widget: MaskWidget,
    frameW: Float,
    frameH: Float,
    baseW: Float,
    baseH: Float,
    panXDp: Float = widget.contentOffsetXDp,
    panYDp: Float = widget.contentOffsetYDp
): FloatArray {
    val fw = frameW.coerceAtLeast(1f)
    val fh = frameH.coerceAtLeast(1f)
    val bw = baseW.coerceAtLeast(1f)
    val bh = baseH.coerceAtLeast(1f)
    val t = computeWidgetTransform(
        baseW = bw,
        baseH = bh,
        frameW = fw,
        frameH = fh,
        scaleContent = widget.scaleContent,
        maskZoom = widget.maskZoom,
        panXDp = panXDp,
        panYDp = panYDp
    )
    val cl = canvasNorm[0].coerceIn(0f, 1f) * fw
    val ct = canvasNorm[1].coerceIn(0f, 1f) * fh
    val cr = (canvasNorm[0] + canvasNorm[2]).coerceIn(0f, 1f) * fw
    val cb = (canvasNorm[1] + canvasNorm[3]).coerceIn(0f, 1f) * fh
    val du0 = ((cl - t.translationXDp) / (bw * t.scaleX)).coerceIn(0f, 1f)
    val dv0 = ((ct - t.translationYDp) / (bh * t.scaleY)).coerceIn(0f, 1f)
    val du1 = ((cr - t.translationXDp) / (bw * t.scaleX)).coerceIn(du0, 1f)
    val dv1 = ((cb - t.translationYDp) / (bh * t.scaleY)).coerceIn(dv0, 1f)
    val u0 = if (widget.flipX) 1f - du1 else du0
    val v0 = if (widget.flipY) 1f - dv1 else dv0
    return floatArrayOf(u0, v0, (du1 - du0).coerceAtLeast(0.001f), (dv1 - dv0).coerceAtLeast(0.001f))
}

/** Current crop in widget-picture-space coordinates, for any saved crop model. */
fun currentWidgetCropNorm(
    widget: MaskWidget,
    frameW: Float,
    frameH: Float,
    baseW: Float,
    baseH: Float
): FloatArray =
    if (widget.cropModel == 3) {
        floatArrayOf(widget.cropX, widget.cropY, widget.cropWidth, widget.cropHeight)
    } else {
        canvasToWidgetCropNorm(
            computeCropWindowNorm(widget, frameW, frameH, baseW, baseH),
            widget, frameW, frameH, baseW, baseH
        )
    }

/**
 * Resolved crop window on the canvas in normalized frame coords [x, y, w, h] (inside 0..1).
 * - overrideNorm (canvas-space override, used by previews) wins when non-null.
 * - cropModel == 3 uses widget-picture-space cropX/Y/Width/Height, mapped through the
 *   widget's current transform so hiding follows the widget picture.
 * - cropModel == 2 uses cropWin* directly (canvas-space hide-only window).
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
    if (widget.cropModel == 3) {
        return widgetCropToCanvasNorm(
            floatArrayOf(widget.cropX, widget.cropY, widget.cropWidth, widget.cropHeight),
            widget, fw, fh, baseW, baseH
        )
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
