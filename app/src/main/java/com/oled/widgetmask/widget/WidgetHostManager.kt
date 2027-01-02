package com.oled.widgetmask.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.FrameLayout
import android.widget.ImageView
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
    companion object {
        // Lifecycle priority for the single shared AppWidgetHostView per appWidgetId.
        // The fullscreen mask owns it while open; the overlay owns it over setup previews;
        // setup card/dialog previews own it only when no higher-priority surface is active.
        const val SURFACE_PRIORITY_SETUP = 1
        const val SURFACE_PRIORITY_OVERLAY = 2
        const val SURFACE_PRIORITY_MASK = 3
    }

    private data class SurfaceEntry(val priority: Int, val reattach: () -> Unit)

    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    // AppWidgetHost.mViews keeps only ONE host view per appWidgetId. Recreating a view
    // for the same id in every preview replaces that entry, so older previews stop
    // receiving RemoteViews updates. Keep a single shared instance per id instead.
    private val cachedViews = HashMap<Int, AppWidgetHostView>()
    val host: AppWidgetHost = MaskAppWidgetHost(context, cachedViews)
    // Surfaces (card preview, settings preview, crop editor, mask, overlay) that currently
    // display the cached host view. A stopped-but-still-composed SetupScreen keeps its
    // registrations alive, so priority (not composition order) decides who owns the view.
    private val hostContainers = HashMap<Int, LinkedHashMap<android.view.ViewGroup, SurfaceEntry>>()
    // Ref-count active Activities/Services so MainActivity.onStop() never stops listening
    // while MaskActivity or MaskOverlayService is already started on the same hostId.
    private var listenCount = 0

    /** Highest-priority surface for an id (ties broken by most recent registration). */
    private fun activeEntry(map: LinkedHashMap<android.view.ViewGroup, SurfaceEntry>): Pair<android.view.ViewGroup, SurfaceEntry>? =
        map.entries.reversed().maxByOrNull { it.value.priority }?.let { it.key to it.value }

    @Synchronized
    fun registerHostContainer(
        appWidgetId: Int,
        container: android.view.ViewGroup,
        priority: Int,
        reattach: () -> Unit
    ) {
        hostContainers.getOrPut(appWidgetId) { LinkedHashMap() }[container] = SurfaceEntry(priority, reattach)
    }

    /** True only if this container is the highest-priority registered surface. */
    @Synchronized
    fun claimHostContainer(appWidgetId: Int, container: android.view.ViewGroup, priority: Int): Boolean {
        val map = hostContainers.getOrPut(appWidgetId) { LinkedHashMap() }
        val entry = map[container] ?: return false
        val active = activeEntry(map)
        // A lower-priority surface (e.g. SetupScreen behind the mask) must NEVER steal
        // the shared AppWidgetHostView on a DataStore emission or recomposition.
        if (active != null && active.first !== container && priority < active.second.priority) return false
        // Move to the end so equal-priority surfaces prefer the most recently composed one.
        map.remove(container)
        map[container] = entry
        return true
    }

    @Synchronized
    fun unregisterHostContainer(appWidgetId: Int, container: android.view.ViewGroup) {
        val map = hostContainers[appWidgetId] ?: return
        map.remove(container) ?: return
        val next = activeEntry(map)
        if (next != null) {
            next.second.reattach()
        } else {
            hostContainers.remove(appWidgetId)
        }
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
        val (w, h) = nativeSize(info)
        // Always route through AppWidgetHost.createView so mViews contains this view and
        // appWidgetId/info are restored after any stopListening() cycle.
        val view = createHostView(info, appWidgetId, w, h)
        cachedViews[appWidgetId] = view
        return view
    }

    /** Look up the existing cached host view without creating/replacing it. */
    @Synchronized
    fun cachedHostView(appWidgetId: Int): AppWidgetHostView? = cachedViews[appWidgetId]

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
     * Recreate the cached host views for these ids through AppWidgetHost (which refreshes
     * its internal mViews map) and nudge their providers. Never calls stopListening(),
     * which would clear mViews / detach cached views and make widgets vanish mid-edit.
     */
    @Synchronized
    fun reloadWidgets(appWidgetIds: List<Int>) {
        val ids = appWidgetIds.distinct()
        if (ids.isEmpty()) return
        DebugLog.log("widget", "reloadWidgets ids=$ids rebind views + update")
        ids.forEach { id ->
            val info = getInfo(id)
            if (info != null) {
                val (w, h) = nativeSize(info)
                cachedViews[id] = createHostView(info, id, w, h)
            }
        }
        notifyWidgetsUpdated(ids)
    }

    /** Best-effort provider nudge without recreating host views (no flicker). */
    fun notifyWidgetsUpdated(appWidgetIds: List<Int>) {
        val ids = appWidgetIds.distinct()
        if (ids.isEmpty()) return
        ids.groupBy { getInfo(it)?.provider }.forEach { (provider, grouped) ->
            if (provider == null) return@forEach
            runCatching {
                context.sendBroadcast(android.content.Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                    component = provider
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, grouped.toIntArray())
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, grouped.first())
                })
            }
        }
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
        // AppWidgetHostView adds default padding (historically 8dp) which insets RemoteViews content
        // inside our fixed base box and creates a left/top gap ("black cover" inside crop window).
        // Remove it so widget content origin aligns with the canvas/crop coordinate origin.
        // This is the deep fix for content-position mismatch; crop model (v59 model 3) stays unchanged.
        view.setPadding(0, 0, 0, 0)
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
    val currentParent = hostView.parent as? android.view.ViewGroup
    // Never detach and re-add the same host view when it is already in this container:
    // that happens on every Compose recomposition and makes widgets visibly flash/shake.
    if (currentParent === container) return
    currentParent?.removeView(hostView)
    container.removeAllViews()
    container.addView(
        hostView,
        android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        )
    )
}

/**
 * Host that renders widgets without letting their PendingIntent clicks launch
 * their apps. All mask gestures are handled by Compose above the view.
 */
private class MaskAppWidgetHost(context: Context, private val cachedViews: HashMap<Int, AppWidgetHostView>) :
    AppWidgetHost(context, MASK_HOST_ID) {
    override fun onCreateView(context: Context, appWidgetId: Int, info: AppWidgetProviderInfo?): AppWidgetHostView {
        // Reuse the cached view when AppWidgetHost.createView() is called so mViews is
        // repopulated with the same instance instead of leaving cached views orphaned.
        return cachedViews[appWidgetId] ?: MaskAppWidgetHostView(context)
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
    private val originalImageTints = WeakHashMap<ImageView, ColorStateList?>()
    private val originalImageTintModes = WeakHashMap<ImageView, PorterDuff.Mode?>()
    private var layoutLogged = false

    init {
        enforceNoPadding()
    }

    private fun enforceNoPadding() {
        if (paddingLeft != 0 || paddingTop != 0 || paddingRight != 0 || paddingBottom != 0) {
            setPadding(0, 0, 0, 0)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        enforceNoPadding()
        super.onLayout(changed, left, top, right, bottom)
        alignInflatedRootToOrigin()
        if (!layoutLogged && width > 0 && height > 0) {
            layoutLogged = true
            post { runCatching { DebugLog.log("layout", describeLayoutTree()) } }
        }
    }

    /** One-time diagnostic dump of this host view's actual laid-out tree (dp units). */
    private fun describeLayoutTree(): String {
        val d = resources.displayMetrics.density.coerceAtLeast(0.01f)
        val info = appWidgetInfo
        val sb = StringBuilder()
        sb.append("widget id=$appWidgetId provider=${info?.provider?.flattenToShortString()} ")
        sb.append("infoMin=${info?.minWidth}x${info?.minHeight}dp ")
        sb.append("host=${width / d}x${height / d}dp min=${minimumWidth / d}x${minimumHeight / d}dp ")
        sb.append("hostPad=${paddingLeft / d},${paddingTop / d},${paddingRight / d},${paddingBottom / d}\n")
        appendViewTree(this, 0, d, sb)
        return sb.toString()
    }

    private fun appendViewTree(v: View, depth: Int, d: Float, sb: StringBuilder) {
        val indent = "  ".repeat(depth)
        val bgPad = v.background?.let { bg ->
            val r = android.graphics.Rect()
            if (bg.getPadding(r)) " bgPad=${r.left / d},${r.top / d},${r.right / d},${r.bottom / d}" else ""
        } ?: ""
        val lp = v.layoutParams
        val lpInfo = when (lp) {
            is FrameLayout.LayoutParams -> " lpGrav=${lp.gravity} lpMarg=${lp.leftMargin / d},${lp.topMargin / d}"
            else -> ""
        }
        sb.append(indent).append(v.javaClass.simpleName)
            .append(" vis=").append(v.visibility)
            .append(" LTHW=").append((v.left / d).toInt()).append(',').append((v.top / d).toInt())
            .append(',').append((v.width / d).toInt()).append(',').append((v.height / d).toInt()).append("dp")
            .append(" pad=").append((v.paddingLeft / d).toInt()).append(',').append((v.paddingTop / d).toInt())
            .append(',').append((v.paddingRight / d).toInt()).append(',').append((v.paddingBottom / d).toInt())
            .append(bgPad).append(lpInfo).append('\n')
        if (v is ViewGroup && depth < 5) {
            for (i in 0 until minOf(v.childCount, 10)) appendViewTree(v.getChildAt(i), depth + 1, d, sb)
        }
    }

    /**
     * Align the inflated RemoteViews root to (0,0) of the host view so the widget picture
     * starts at the same origin as crop/canvas math. Providers such as Salatuk/Weawow add
     * their own left/top padding, positive margins, or centering gravity on their root view,
     * which leaves a black strip inside the left edge of the crop window even after the host
     * view's own default padding is removed. Only clears those origin offsets; never resizes
     * or repositions the provider's children, and only requests layout when something changed.
     */
    private fun alignInflatedRootToOrigin() {
        val root = getChildAt(0) ?: return
        var changed = false
        val lp = root.layoutParams
        if (lp is FrameLayout.LayoutParams) {
            val centeredOrEnd = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL or
                Gravity.END or Gravity.RIGHT or Gravity.BOTTOM
            if ((lp.gravity and centeredOrEnd) != 0) {
                lp.gravity = Gravity.TOP or Gravity.START
                changed = true
            }
            if (lp.leftMargin > 0 || lp.topMargin > 0) {
                lp.leftMargin = 0
                lp.topMargin = 0
                changed = true
            }
            if (changed) root.layoutParams = lp
        }
        if (root.paddingLeft > 0 || root.paddingTop > 0) {
            root.setPadding(0, 0, root.paddingRight, root.paddingBottom)
            changed = true
        }
        // requestLayout() during onLayout is deferred to the next frame; guarded so it fires
        // only once per RemoteViews inflate/update, never in a loop.
        if (changed) post { requestLayout() }
    }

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
        runCatching { disableClicks(this) }
        runCatching { applyStyle(this, 0) }
        // RemoteViews children may inflate/populate slightly after updateAppWidget or after reattach.
        post { runCatching { disableClicks(this); applyStyle(this, 0) } }
        postDelayed({ runCatching { applyStyle(this, 0) } }, 250L)
    }

    override fun updateAppWidget(remoteViews: RemoteViews?) {
        super.updateAppWidget(remoteViews)
        // Never let a third-party widget view tree crash the host.
        runCatching { disableClicks(this) }
        // RemoteViews may replace children or repaint backgrounds; re-apply chosen styling.
        runCatching { applyStyle(this, 0) }
        post { runCatching { disableClicks(this); applyStyle(this, 0) } }
        postDelayed({ runCatching { applyStyle(this, 0) } }, 250L)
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

    private fun applyStyle(view: View, depth: Int) {
        val customBg = styleBackgroundColorArgb
        // Background color: paint the host root once and clear inner opaque backgrounds so the
        // custom color shows through uniformly (never paint colored boxes on every text row).
        if (customBg != null || styleBackgroundMode == 1 || styleBackgroundMode == 2) {
            if (!originalBackgrounds.containsKey(view)) originalBackgrounds[view] = view.background
            view.background = when {
                customBg != null && depth == 0 -> if (customBg == 0) null else ColorDrawable(customBg)
                customBg != null -> null
                styleBackgroundMode == 1 -> null
                else -> ColorDrawable(Color.BLACK)
            }
        } else {
            // Mode 0 ("Auto"/original) and no custom background: restore exact original backgrounds.
            if (originalBackgrounds.containsKey(view)) {
                view.background = originalBackgrounds.remove(view)
            }
        }

        val textOverride = styleTextColorArgb ?: if (styleWhiteText) Color.WHITE else null
        if (view is TextView) {
            if (textOverride != null) {
                if (!originalTextColors.containsKey(view)) originalTextColors[view] = view.textColors
                view.setTextColor(textOverride)
            } else if (originalTextColors.containsKey(view)) {
                view.setTextColor(originalTextColors.remove(view))
            }
        }
        if (view is ImageView) {
            val d = resources.displayMetrics.density
            val maxIconPx = 72f * d
            val wPx = if (view.width > 0) view.width.toFloat() else (view.drawable?.intrinsicWidth ?: 0).toFloat()
            val hPx = if (view.height > 0) view.height.toFloat() else (view.drawable?.intrinsicHeight ?: 0).toFloat()
            val isIcon = (wPx in 1f..maxIconPx && hPx in 1f..maxIconPx) || originalImageTints.containsKey(view)
            if (isIcon) {
                if (textOverride != null) {
                    if (!originalImageTints.containsKey(view)) {
                        originalImageTints[view] = view.imageTintList
                        originalImageTintModes[view] = view.imageTintMode
                    }
                    view.imageTintMode = PorterDuff.Mode.SRC_IN
                    view.imageTintList = ColorStateList.valueOf(textOverride)
                } else if (originalImageTints.containsKey(view)) {
                    view.imageTintList = originalImageTints.remove(view)
                    view.imageTintMode = originalImageTintModes.remove(view)
                }
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) applyStyle(view.getChildAt(i), depth + 1)
        }
    }
}
