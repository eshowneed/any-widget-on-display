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
import android.widget.AdapterView
import android.widget.RemoteViews
import android.widget.TextView
import java.util.WeakHashMap
import com.oled.widgetmask.util.DebugLog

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
    // AppWidgetHost.mViews keeps only ONE host view per appWidgetId. Recreating a view
    // for the same id in every preview replaces that entry, so older previews stop
    // receiving RemoteViews updates. Keep a single shared instance per id instead.
    private val cachedViews = HashMap<Int, AppWidgetHostView>()
    // Surfaces (card preview, settings preview, crop editor, mask) that currently display
    // the cached host view. When one leaves composition, the view is reattached to the
    // most recently registered surface so previews never go blank after closing a dialog.
    private val hostContainers = HashMap<Int, LinkedHashMap<android.view.ViewGroup, () -> Unit>>()
    // Ref-count active Activities/Services so MainActivity.onStop() never stops listening
    // while MaskActivity or MaskOverlayService is already started on the same hostId.
    private var listenCount = 0

    @Synchronized
    fun registerHostContainer(appWidgetId: Int, container: android.view.ViewGroup, reattach: () -> Unit) {
        hostContainers.getOrPut(appWidgetId) { LinkedHashMap() }[container] = reattach
    }

    @Synchronized
    fun isActiveHostContainer(appWidgetId: Int, container: android.view.ViewGroup): Boolean {
        val map = hostContainers[appWidgetId] ?: return true
        val last = map.keys.lastOrNull() ?: return true
        return last === container
    }

    @Synchronized
    fun promoteHostContainer(appWidgetId: Int, container: android.view.ViewGroup) {
        val map = hostContainers[appWidgetId] ?: return
        val cb = map.remove(container) ?: return
        map[container] = cb
    }

    @Synchronized
    fun unregisterHostContainer(appWidgetId: Int, container: android.view.ViewGroup) {
        val map = hostContainers[appWidgetId] ?: return
        map.remove(container)
        val reattach = map.values.lastOrNull()
        if (reattach != null) reattach() else hostContainers.remove(appWidgetId)
    }

    @Synchronized
    fun startListening() {
        listenCount += 1
        if (listenCount == 1) {
            runCatching { host.startListening() }
        }
    }

    @Synchronized
    fun stopListening() {
        if (listenCount <= 0) return
        listenCount -= 1
        if (listenCount == 0) {
            runCatching { host.stopListening() }
        }
    }

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun deleteId(appWidgetId: Int) {
        synchronized(this) { cachedViews.remove(appWidgetId) }
        host.deleteAppWidgetId(appWidgetId)
    }

    /** Provider's native minimum layout size in dp (used by mask and all previews). */
    fun nativeSize(info: AppWidgetProviderInfo?): Pair<Int, Int> =
        (info?.minWidth?.coerceAtLeast(120) ?: 240) to (info?.minHeight?.coerceAtLeast(80) ?: 120)

    /** One host view per appWidgetId, laid out at native size and shared by all surfaces. */
    @Synchronized
    fun getHostView(info: AppWidgetProviderInfo, appWidgetId: Int): AppWidgetHostView {
        cachedViews[appWidgetId]?.let { return it }
        val (w, h) = nativeSize(info)
        val view = createHostView(info, appWidgetId, w, h)
        cachedViews[appWidgetId] = view
        return view
    }

    fun getInfo(appWidgetId: Int): AppWidgetProviderInfo? = appWidgetManager.getAppWidgetInfo(appWidgetId)

    fun installedProviders(): List<AppWidgetProviderInfo> = appWidgetManager.installedProviders

    /**
     * Best-effort manual refresh. Some widgets update only on their own schedule
     * or via provider-internal triggers; this nudges the provider with the standard
     * ACTION_APPWIDGET_UPDATE broadcast for this specific widget id.
     */
    fun requestUpdate(appWidgetId: Int) {
        DebugLog.log("widget", "requestUpdate id=$appWidgetId")
        val info = getInfo(appWidgetId) ?: return
        val intent = android.content.Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
            component = info.provider
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(appWidgetId))
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        runCatching { context.sendBroadcast(intent) }
    }

    /**
     * Force the host to rebind and receive the latest RemoteViews.
     * Matches the lifecycle effect of exiting/re-entering the mask (stopListening/startListening),
     * which the user observed to show fresh content when a plain update broadcast did not.
     */
    fun reloadWidget(appWidgetId: Int) {
        reloadWidgets(listOf(appWidgetId))
    }

    /**
     * Rebind the host once and nudge each given widget id so multi-widget auto-sync
     * doesn't bounce stopListening/startListening once per widget.
     */
    fun reloadWidgets(appWidgetIds: List<Int>) {
        if (appWidgetIds.isEmpty()) return
        DebugLog.log("widget", "reloadWidgets ids=$appWidgetIds rebind+update")
        runCatching {
            host.stopListening()
            host.startListening()
        }
        appWidgetIds.distinct().forEach { requestUpdate(it) }
    }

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
     * Optional custom colors override mode/whiteText when non-null.
     */
    fun applyWidgetStyle(
        view: AppWidgetHostView,
        backgroundMode: Int,
        whiteText: Boolean,
        backgroundColorArgb: Int? = null,
        textColorArgb: Int? = null
    ) {
        (view as? MaskAppWidgetHostView)?.setStyle(backgroundMode, whiteText, backgroundColorArgb, textColorArgb)
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

}

/** Attach a single cached host view into the given Compose-owned container. */
fun reattachHostView(hostView: AppWidgetHostView, container: android.view.ViewGroup) {
    (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
    if (hostView.parent !== container) {
        container.removeAllViews()
        container.addView(
            hostView,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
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
    private var styleBackgroundColorArgb: Int? = null
    private var styleTextColorArgb: Int? = null
    private var styleInitialized = false
    private val originalBackgrounds = WeakHashMap<View, Drawable?>()
    private val originalTextColors = WeakHashMap<TextView, ColorStateList>()

    fun setStyle(backgroundMode: Int, whiteText: Boolean, backgroundColorArgb: Int? = null, textColorArgb: Int? = null) {
        val mode = backgroundMode.coerceIn(0, 2)
        if (styleInitialized && styleBackgroundMode == mode && styleWhiteText == whiteText &&
            styleBackgroundColorArgb == backgroundColorArgb && styleTextColorArgb == textColorArgb
        ) return
        styleBackgroundMode = mode
        styleWhiteText = whiteText
        styleBackgroundColorArgb = backgroundColorArgb
        styleTextColorArgb = textColorArgb
        styleInitialized = true
        runCatching { applyStyle(this) }
    }

    override fun updateAppWidget(remoteViews: RemoteViews?) {
        super.updateAppWidget(remoteViews)
        // Never let a third-party widget view tree crash the host.
        runCatching { disableClicks(this) }
        // RemoteViews may replace children or repaint backgrounds; re-apply chosen styling.
        runCatching { applyStyle(this) }
    }

    override fun onInterceptTouchEvent(ev: android.view.MotionEvent?): Boolean = false

    override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean = false

    private fun disableClicks(view: View) {
        // AdapterView (ListView/GridView/StackView/...) throws on ANY setOnClickListener
        // call — even with null — so never call it there. Touches never reach children
        // anyway because dispatchTouchEvent above returns false.
        if (view !is AdapterView<*>) {
            runCatching { view.setOnClickListener(null) }
        } else {
            runCatching { view.setOnItemClickListener(null) }
            runCatching { view.setOnItemLongClickListener(null) }
        }
        runCatching { view.setOnLongClickListener(null) }
        view.isClickable = false
        view.isLongClickable = false
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) disableClicks(view.getChildAt(i))
        }
    }

    private fun applyStyle(view: View) {
        val customBg = styleBackgroundColorArgb
        if (customBg != null) {
            if (!originalBackgrounds.containsKey(view)) originalBackgrounds[view] = view.background
            if (customBg == 0) view.background = null else view.background = ColorDrawable(customBg)
        } else {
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
        }
        if (view is TextView) {
            val customText = styleTextColorArgb
            if (customText != null) {
                if (!originalTextColors.containsKey(view)) originalTextColors[view] = view.textColors
                view.setTextColor(customText)
            } else if (styleWhiteText) {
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
