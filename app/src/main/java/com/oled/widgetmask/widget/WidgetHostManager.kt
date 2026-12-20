package com.oled.widgetmask.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import android.widget.TextView
import java.util.WeakHashMap

/**
 * Thin wrapper over [AppWidgetHost] for this app.
 *
 * Note: In this debug app we don't implement full configuration-result plumbing.
 * Many widgets work without configuration; some may require it.
 */
private const val MASK_HOST_ID = 0x4F4C4544 // "OLED"

class WidgetHostManager(private val context: Context) {
    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val host: AppWidgetHost = MaskAppWidgetHost(context)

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

    /**
     * Pull the latest RemoteViews into a specific host view.
     *
     * AppWidgetHost keeps only one view per appWidgetId in its callback map, so a preview that is
     * not the most recently created view would otherwise go stale when a dialog creates another
     * view for the same widget. Calling this from Compose `update` keeps every visible preview live.
     */
    fun refreshHostView(view: AppWidgetHostView, appWidgetId: Int) {
        runCatching { appWidgetManager.getAppWidgetViews(appWidgetId) }
            .getOrNull()
            ?.let { view.updateAppWidget(it) }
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

    /**
     * Best-effort OLED styling. `backgroundMode`: 0 original, 1 transparent, 2 black.
     * Some widgets repaint their own background/text later; we re-apply on every
     * RemoteViews update so the chosen style wins whenever the view tree changes.
     */
    fun applyWidgetStyle(view: AppWidgetHostView, backgroundMode: Int, whiteText: Boolean) {
        (view as? MaskAppWidgetHostView)?.setStyle(backgroundMode, whiteText)
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

}

/**
 * Host that renders widgets without letting their PendingIntent clicks launch
 * their apps. All mask gestures are handled by Compose above the view.
 */
private class MaskAppWidgetHost(context: Context) : AppWidgetHost(context, MASK_HOST_ID) {
    override fun onCreateView(context: Context, appWidgetId: Int, info: AppWidgetProviderInfo?): AppWidgetHostView {
        return MaskAppWidgetHostView(context)
    }
}

private class MaskAppWidgetHostView(context: Context) : AppWidgetHostView(context) {
    private var styleBackgroundMode = 0
    private var styleWhiteText = false
    private var styleInitialized = false
    private val originalBackgrounds = WeakHashMap<View, Drawable?>()
    private val originalTextColors = WeakHashMap<TextView, ColorStateList>()

    fun setStyle(backgroundMode: Int, whiteText: Boolean) {
        val mode = backgroundMode.coerceIn(0, 2)
        if (styleInitialized && styleBackgroundMode == mode && styleWhiteText == whiteText) return
        styleBackgroundMode = mode
        styleWhiteText = whiteText
        styleInitialized = true
        applyStyle(this)
    }

    override fun updateAppWidget(remoteViews: RemoteViews?) {
        super.updateAppWidget(remoteViews)
        disableClicks(this)
        // RemoteViews may replace children or repaint backgrounds; re-apply chosen styling.
        applyStyle(this)
    }

    override fun onInterceptTouchEvent(ev: android.view.MotionEvent?): Boolean = false

    override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean = false

    private fun disableClicks(view: View) {
        view.setOnClickListener(null)
        view.setOnLongClickListener(null)
        view.isClickable = false
        view.isLongClickable = false
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) disableClicks(view.getChildAt(i))
        }
    }

    private fun applyStyle(view: View) {
        when (styleBackgroundMode) {
            1 -> {
                if (!originalBackgrounds.containsKey(view)) originalBackgrounds[view] = view.background
                view.background = null
            }
            2 -> {
                if (!originalBackgrounds.containsKey(view)) originalBackgrounds[view] = view.background
                view.background = ColorDrawable(Color.BLACK)
            }
            else -> {
                if (originalBackgrounds.containsKey(view)) {
                    view.background = originalBackgrounds.remove(view)
                }
            }
        }
        if (view is TextView) {
            if (styleWhiteText) {
                if (!originalTextColors.containsKey(view)) originalTextColors[view] = view.textColors
                view.setTextColor(Color.WHITE)
            } else if (originalTextColors.containsKey(view)) {
                view.setTextColor(originalTextColors.remove(view))
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) applyStyle(view.getChildAt(i))
        }
    }
}
﻿package com.oled.widgetmask.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import android.widget.TextView
import java.util.WeakHashMap

/**
 * Thin wrapper over [AppWidgetHost] for this app.
 *
 * Note: In this debug app we don't implement full configuration-result plumbing.
 * Many widgets work without configuration; some may require it.
 */
private const val MASK_HOST_ID = 0x4F4C4544 // "OLED"

class WidgetHostManager(private val context: Context) {
    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val host: AppWidgetHost = MaskAppWidgetHost(context)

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

    /**
     * Best-effort OLED styling. `backgroundMode`: 0 original, 1 transparent, 2 black.
     * Some widgets repaint their own background/text later; we re-apply on every
     * RemoteViews update so the chosen style wins whenever the view tree changes.
     */
    fun applyWidgetStyle(view: AppWidgetHostView, backgroundMode: Int, whiteText: Boolean) {
        (view as? MaskAppWidgetHostView)?.setStyle(backgroundMode, whiteText)
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

}

/**
 * Host that renders widgets without letting their PendingIntent clicks launch
 * their apps. All mask gestures are handled by Compose above the view.
 */
private class MaskAppWidgetHost(context: Context) : AppWidgetHost(context, MASK_HOST_ID) {
    override fun onCreateView(context: Context, appWidgetId: Int, info: AppWidgetProviderInfo?): AppWidgetHostView {
        return MaskAppWidgetHostView(context)
    }
}

private class MaskAppWidgetHostView(context: Context) : AppWidgetHostView(context) {
    private var styleBackgroundMode = 0
    private var styleWhiteText = false
    private var styleInitialized = false
    private val originalBackgrounds = WeakHashMap<View, Drawable?>()
    private val originalTextColors = WeakHashMap<TextView, ColorStateList>()

    fun setStyle(backgroundMode: Int, whiteText: Boolean) {
        val mode = backgroundMode.coerceIn(0, 2)
        if (styleInitialized && styleBackgroundMode == mode && styleWhiteText == whiteText) return
        styleBackgroundMode = mode
        styleWhiteText = whiteText
        styleInitialized = true
        applyStyle(this)
    }

    override fun updateAppWidget(remoteViews: RemoteViews?) {
        super.updateAppWidget(remoteViews)
        disableClicks(this)
        // RemoteViews may replace children or repaint backgrounds; re-apply chosen styling.
        applyStyle(this)
    }

    override fun onInterceptTouchEvent(ev: android.view.MotionEvent?): Boolean = false

    override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean = false

    private fun disableClicks(view: View) {
        view.setOnClickListener(null)
        view.setOnLongClickListener(null)
        view.isClickable = false
        view.isLongClickable = false
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) disableClicks(view.getChildAt(i))
        }
    }

    private fun applyStyle(view: View) {
        when (styleBackgroundMode) {
            1 -> {
                if (!originalBackgrounds.containsKey(view)) originalBackgrounds[view] = view.background
                view.background = null
            }
            2 -> {
                if (!originalBackgrounds.containsKey(view)) originalBackgrounds[view] = view.background
                view.background = ColorDrawable(Color.BLACK)
            }
            else -> {
                if (originalBackgrounds.containsKey(view)) {
                    view.background = originalBackgrounds.remove(view)
                }
            }
        }
        if (view is TextView) {
            if (styleWhiteText) {
                if (!originalTextColors.containsKey(view)) originalTextColors[view] = view.textColors
                view.setTextColor(Color.WHITE)
            } else if (originalTextColors.containsKey(view)) {
                view.setTextColor(originalTextColors.remove(view))
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) applyStyle(view.getChildAt(i))
        }
    }
}
