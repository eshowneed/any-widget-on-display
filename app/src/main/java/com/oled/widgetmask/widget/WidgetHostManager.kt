package com.oled.widgetmask.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import android.util.SizeF
import kotlin.math.roundToInt

/**
 * Thin wrapper around [AppWidgetHost] used by both the setup screen and the mask display.
 *
 * AppWidgetHost is a "host" (launcher-like) that owns widget IDs and creates host views.
 * It must be started when the UI is visible and stopped when not, to avoid leaks and to
 * receive widget updates correctly.
 */
class WidgetHostManager(context: Context) {
    companion object {
        const val HOST_ID = 0x4F4C4544 // "OLED"
        const val EXTRA_APPWIDGET_ID = AppWidgetManager.EXTRA_APPWIDGET_ID
    }

    private val appContext = context.applicationContext
    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    val host: AppWidgetHost = AppWidgetHost(appContext, HOST_ID)

    fun startListening() {
        try {
            host.startListening()
        } catch (_: Throwable) {
            // startListening can throw if the host was in a bad state; safe to ignore and retry.
        }
    }

    fun stopListening() {
        try {
            host.stopListening()
        } catch (_: Throwable) {
            // Avoid crashing on lifecycle edges.
        }
    }

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun deleteId(appWidgetId: Int) {
        try {
            host.deleteAppWidgetId(appWidgetId)
        } catch (_: Throwable) {
            // ignore
        }
    }

    fun getInfo(appWidgetId: Int): AppWidgetProviderInfo? =
        appWidgetManager.getAppWidgetInfo(appWidgetId)

    fun installedProviders(): List<AppWidgetProviderInfo> =
        try {
            appWidgetManager.installedProviders ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }


    fun createView(appWidgetId: Int): AppWidgetHostView? {
        val info = getInfo(appWidgetId) ?: return null
        return try {
            // The host must be listening before a widget view is inflated, otherwise some
            // providers only supply their app icon / error view instead of their real content.
            startListening()

            val view = host.createView(appContext, appWidgetId, info)
            // Make sure the view is explicitly associated with this provider. Some platform
            // versions do this inside createView(), but doing it again is harmless and fixes
            // ROMs where the remote views are not bound correctly.
            view.setAppWidget(appWidgetId, info)

            view.setPadding(0, 0, 0, 0)
            view.setBackgroundColor(android.graphics.Color.TRANSPARENT)

            val density = appContext.resources.displayMetrics.density
            val minWidthPx = (info.minWidth.coerceAtLeast(40) * density).roundToInt()
            val minHeightPx = (info.minHeight.coerceAtLeast(40) * density).roundToInt()
            view.layoutParams = android.widget.FrameLayout.LayoutParams(minWidthPx, minHeightPx)

            view
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Apply size hints so the widget can render its responsive layout.
     * Sizes are in dp.
     */
    fun updateSize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val info = getInfo(view.appWidgetId) ?: return
        val options = Bundle()
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        // Responsive widgets (API 31+) also look at sizeF.
        options.putParcelableArrayList(
            AppWidgetManager.OPTION_APPWIDGET_SIZES,
            arrayListOf(SizeF(widthDp.toFloat(), heightDp.toFloat()))
        )
        try {
            view.updateAppWidgetOptions(options)
            // Some widgets also respect updateAppWidgetSize on older APIs.
            @Suppress("DEPRECATION")
            view.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
        } catch (_: Throwable) {
            // Best-effort.
        }
        // Ensure minimum size is respected by the host view.
        val density = appContext.resources.displayMetrics.density
        view.minimumWidth = (info.minWidth.coerceAtLeast(0))
        view.minimumHeight = (info.minHeight.coerceAtLeast(0))
        // Provide a sensible default layout size if the widget gave none.
        if (view.layoutParams == null) {
            view.layoutParams = android.view.ViewGroup.LayoutParams(
                (widthDp * density).toInt(),
                (heightDp * density).toInt()
            )
        }
    }
}

