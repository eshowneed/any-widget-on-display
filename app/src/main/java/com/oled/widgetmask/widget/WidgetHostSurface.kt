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
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Renders the single shared [AppWidgetHostView] for an app widget.
 *
 * Android's AppWidgetHost keeps only one host view per appWidgetId, so every preview,
 * dialog and the mask must display the *same* view instance. This container tracks all
 * active surfaces and reattaches the view to the most recently registered one when a
 * dialog closes (otherwise the card preview behind it goes blank).
 */
@Composable
fun WidgetHostSurface(
    hostManager: WidgetHostManager,
    hostView: AppWidgetHostView,
    modifier: Modifier = Modifier,
    onUpdate: (AppWidgetHostView) -> Unit = {}
) {
    var container by remember { mutableStateOf<FrameLayout?>(null) }
    val appWidgetId = hostView.appWidgetId

    DisposableEffect(hostManager, hostView, container) {
        val c = container
        if (c != null) {
            hostManager.registerHostContainer(appWidgetId, c) { reattachHostView(hostView, c) }
            reattachHostView(hostView, c)
            onUpdate(hostView)
        }
        onDispose {
            if (c != null) hostManager.unregisterHostContainer(appWidgetId, c)
        }
    }

    AndroidView(
        factory = { context ->
            FrameLayout(context).also { frame ->
                container = frame
                reattachHostView(hostView, frame)
                onUpdate(hostView)
            }
        },
        update = { frame ->
            // A single AppWidgetHostView can only be attached to one parent.
            // Prefer the latest surface that is actually being composed (e.g. an open dialog/editor)
            // so it doesn't stay blank behind a still-registered card preview.
            if (!hostManager.isActiveHostContainer(appWidgetId, frame)) {
                hostManager.promoteHostContainer(appWidgetId, frame)
            }
            reattachHostView(hostView, frame)
            onUpdate(hostView)
        },
        modifier = modifier
    )
}
