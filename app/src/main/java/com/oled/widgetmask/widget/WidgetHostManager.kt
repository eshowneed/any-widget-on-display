package com.oled.widgetmask.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import android.util.TypedValue
import android.view.View

/**
 * Thin wrapper over [AppWidgetHost] for this app.
 *
 * Note: In this debug app we don't implement full configuration-result plumbing.
 * Many widgets work without configuration; some may require it.
 */
class WidgetHostManager(private val context: Context) {
    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val host: AppWidgetHost = AppWidgetHost(context, HOST_ID)

    fun startListening() {
        host.startListening()
    }

    fun stopListening() {
        host.stopListening()
    }

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun deleteId(appWidgetId: Int) {
        host.deleteAppWidgetId(appWidgetId)
    }

    fun getInfo(appWidgetId: Int): AppWidgetProviderInfo? = appWidgetManager.getAppWidgetInfo(appWidgetId)

    fun installedProviders(): List<AppWidgetProviderInfo> = appWidgetManager.installedProviders

    fun canBind(appWidgetId: Int, provider: android.content.ComponentName): Boolean {
        return appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider)
    }

    /**
     * Create a host view sized to the given dp box.
     * The view is set to LTR and uses a black background to avoid bright edges.
     */
    fun createHostView(info: AppWidgetProviderInfo, appWidgetId: Int, widthDp: Int, heightDp: Int): AppWidgetHostView {
        val view = host.createView(context, appWidgetId, info)
        view.setAppWidget(appWidgetId, info)
        view.layoutDirection = View.LAYOUT_DIRECTION_LTR

        // Size: provide both min and max options in dp.
        val widthPx = dpToPx(widthDp)
        val heightPx = dpToPx(heightDp)
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        }
        view.updateAppWidgetOptions(options)
        view.setBackgroundColor(0xFF000000.toInt())
        // Ensure it has a stable layout size when used inside Compose AndroidView.
        view.minimumWidth = widthPx
        view.minimumHeight = heightPx
        return view
    }

    fun updateSize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        }
        view.updateAppWidgetOptions(options)
        view.minimumWidth = dpToPx(widthDp)
        view.minimumHeight = dpToPx(heightDp)
        view.requestLayout()
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    companion object {
        private const val HOST_ID = 0x4F4C4544 // "OLED"
    }
}
