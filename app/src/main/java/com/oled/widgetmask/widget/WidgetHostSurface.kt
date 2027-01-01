package com.oled.widgetmask.widget

import android.appwidget.AppWidgetHostView
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Measures the child at an exact fixed dp size (ignoring parent max constraints) and
 * places its top-left corner at EXACT (0, 0) of the parent.
 *
 * Unlike [androidx.compose.foundation.layout.requiredSize], which centers an oversized
 * child inside smaller parent bounds and silently shifts TransformOrigin(0, 0), this
 * keeps crop clipping and preview transforms pixel-exact at every window/box size.
 */
fun Modifier.fixedTopStartSize(width: Dp, height: Dp): Modifier = this.layout { measurable, constraints ->
    val wPx = width.roundToPx().coerceAtLeast(1)
    val hPx = height.roundToPx().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(wPx, hPx))
    // Report a size inside parent constraints so Compose never injects a centering
    // apparentToRealOffset, while keeping the child measured/drawn at exact (wPx, hPx) from (0, 0).
    val reportedW = if (constraints.hasBoundedWidth) {
        wPx.coerceIn(constraints.minWidth, constraints.maxWidth)
    } else {
        wPx.coerceAtLeast(constraints.minWidth)
    }
    val reportedH = if (constraints.hasBoundedHeight) {
        hPx.coerceIn(constraints.minHeight, constraints.maxHeight)
    } else {
        hPx.coerceAtLeast(constraints.minHeight)
    }
    layout(reportedW, reportedH) {
        placeable.place(0, 0)
    }
}

/**
 * Renders the single shared [AppWidgetHostView] for an app widget.
 *
 * Android's AppWidgetHost keeps only one host view per appWidgetId, so every preview,
 * dialog and the mask must display the *same* view instance. This container tracks all
 * active surfaces and lets only the highest-[surfacePriority] one attach the view, so a
 * background SetupScreen recomposition can never steal the view from the foreground mask.
 */
@Composable
fun WidgetHostSurface(
    hostManager: WidgetHostManager,
    hostView: AppWidgetHostView,
    modifier: Modifier = Modifier,
    surfacePriority: Int = WidgetHostManager.SURFACE_PRIORITY_SETUP,
    onUpdate: (AppWidgetHostView) -> Unit = {}
) {
    var container by remember { mutableStateOf<FrameLayout?>(null) }
    val appWidgetId = hostView.appWidgetId

    DisposableEffect(hostManager, hostView, container) {
        val c = container
        if (c != null) {
            hostManager.registerHostContainer(appWidgetId, c, surfacePriority) { reattachHostView(hostView, c) }
            if (hostManager.claimHostContainer(appWidgetId, c, surfacePriority)) {
                reattachHostView(hostView, c)
                onUpdate(hostView)
            }
        }
        onDispose {
            if (c != null) hostManager.unregisterHostContainer(appWidgetId, c)
        }
    }

    AndroidView(
        factory = { context ->
            FrameLayout(context).also { frame ->
                container = frame
                hostManager.registerHostContainer(appWidgetId, frame, surfacePriority) { reattachHostView(hostView, frame) }
                if (hostManager.claimHostContainer(appWidgetId, frame, surfacePriority)) {
                    reattachHostView(hostView, frame)
                    onUpdate(hostView)
                }
            }
        },
        update = { frame ->
            if (hostManager.claimHostContainer(appWidgetId, frame, surfacePriority)) {
                reattachHostView(hostView, frame)
                onUpdate(hostView)
            }
        },
        modifier = modifier
    )
}
