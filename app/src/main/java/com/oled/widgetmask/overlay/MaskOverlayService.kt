package com.oled.widgetmask.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.oled.widgetmask.MainActivity
import com.oled.widgetmask.R
import com.oled.widgetmask.widget.MaskPrefs
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.WidgetHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Optional overlay mode: draws the selected widget on a pure-black full-screen overlay window.
 *
 * Important limitations (Android system behavior):
 * - An overlay cannot force-hide the status bar or navigation bar. Immersive "pixel-off"
 *   of system bars is only reliable in a foreground Activity (see MaskActivity).
 * - On Android 8.0+ overlays use TYPE_APPLICATION_OVERLAY and require the user-granted
 *   "Display over other apps" permission.
 * - A foreground service notification is required while the overlay is active.
 *
 * For true OLED pixel-off of everything except the widget, prefer MaskActivity.
 */
class MaskOverlayService : Service() {

    companion object {
        const val ACTION_SHOW = "com.oled.widgetmask.action.SHOW"
        const val ACTION_HIDE = "com.oled.widgetmask.action.HIDE"
        private const val CHANNEL_ID = "mask_overlay"
        private const val NOTIF_ID = 42
    }

    private val serviceScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var hostManager: WidgetHostManager

    private var rootView: FrameLayout? = null
    private var widgetContainer: FrameLayout? = null
    private var hintView: TextView? = null
    private var hostView: AppWidgetHostView? = null
    private var prefsJob: Job? = null
    private var burnInJob: Job? = null
    private var currentPrefs: MaskPrefs = MaskPrefs()
    private var shiftStep: Int = 0

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        hostManager = WidgetHostManager(this)
        hostManager.startListening()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> {
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                    // Permission missing; nothing to show.
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForeground(NOTIF_ID, buildNotification())
                showOverlay()
                observePrefs()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        prefsJob?.cancel()
        burnInJob?.cancel()
        removeOverlay()
        hostManager.stopListening()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun observePrefs() {
        prefsJob?.cancel()
        prefsJob = serviceScope.launch {
            MaskPrefsRepo.flow(this@MaskOverlayService).collectLatest { prefs ->
                currentPrefs = prefs
                applyPrefs(prefs)
                restartBurnInLoop()
            }
        }
    }

    private fun showOverlay() {
        if (rootView != null) return

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK) // Pure black: OLED pixels off.
            isClickable = true
            isLongClickable = true
            // Long-press anywhere to close the overlay (reliable exit without visible controls).
            setOnLongClickListener {
                stopSelf()
                true
            }
        }

        // Also support double-tap as a secondary exit gesture.
        root.setOnTouchListener(object : View.OnTouchListener {
            private var lastTap = 0L
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                if (event.action == MotionEvent.ACTION_DOWN) {
                    val now = System.currentTimeMillis()
                    if (now - lastTap < 300) {
                        stopSelf()
                        return true
                    }
                    lastTap = now
                }
                return false // allow long-press to be detected too
            }
        })

        val container = FrameLayout(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }
        val hint = TextView(this).apply {
            text = getString(R.string.mask_hint)
            setTextColor(Color.parseColor("#1A1A1A")) // dim, minimal lit pixels
            textSize = 10f
            setBackgroundColor(Color.TRANSPARENT)
        }

        val hintLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(10)
        }
        root.addView(container, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))
        root.addView(hint, hintLp)

        rootView = root
        widgetContainer = container
        hintView = hint

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            // Full-screen touchable overlay so we can detect the exit long-press/double-tap.
            // (This means it will consume touches while shown; use the notification/action to hide.)
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "OLED Widget Mask Overlay"
            // Black background at window level as well.
            format = PixelFormat.OPAQUE
        }

        try {
            windowManager.addView(root, params)
        } catch (_: Throwable) {
            // Permission/window issues; fail gracefully.
            stopSelf()
        }
    }

    private fun removeOverlay() {
        val root = rootView ?: return
        try {
            windowManager.removeView(root)
        } catch (_: Throwable) {
            // ignore
        }
        rootView = null
        widgetContainer = null
        hintView = null
        hostView = null
    }

    private fun applyPrefs(prefs: MaskPrefs) {
        val container = widgetContainer ?: return
        val root = rootView ?: return
        hintView?.visibility = if (prefs.showHint) View.VISIBLE else View.GONE

        val id = prefs.appWidgetId
        val info = if (id != -1) hostManager.getInfo(id) else null
        if (id == -1 || info == null) {
            container.removeAllViews()
            hostView = null
            val tv = TextView(this).apply {
                text = "No widget selected. Open the app."
                setTextColor(Color.DKGRAY)
                textSize = 14f
            }
            container.addView(tv)
            return
        }

        val view = hostView?.takeIf { it.appWidgetId == id } ?: run {
            container.removeAllViews()
            val created = hostManager.createView(id)
            if (created == null) {
                val tv = TextView(this).apply {
                    text = "Unable to render widget."
                    setTextColor(Color.DKGRAY)
                }
                container.addView(tv)
                hostView = null
                return
            }
            created.setBackgroundColor(Color.TRANSPARENT)
            created.setPadding(0, 0, 0, 0)
            container.addView(created)
            hostView = created
            created
        }

        val wPx = dp(prefs.widthDp)
        val hPx = dp(prefs.heightDp)
        hostManager.updateSize(view, prefs.widthDp, prefs.heightDp)
        view.layoutParams = FrameLayout.LayoutParams(wPx, hPx)

        val lp = (container.layoutParams as FrameLayout.LayoutParams)
        lp.gravity = Gravity.CENTER
        lp.width = FrameLayout.LayoutParams.WRAP_CONTENT
        lp.height = FrameLayout.LayoutParams.WRAP_CONTENT
        val (dx, dy) = burnInOffsetDp(prefs)
        lp.leftMargin = dp((prefs.offsetXDp + dx).roundToInt())
        lp.topMargin = dp((prefs.offsetYDp + dy).roundToInt())
        container.layoutParams = lp

        // Ensure the root stays pure black.
        root.setBackgroundColor(Color.BLACK)
    }

    private fun burnInOffsetDp(prefs: MaskPrefs): Pair<Float, Float> {
        if (!prefs.burnInEnabled) return 0f to 0f
        val s = prefs.burnInShiftDp.toFloat()
        val dx = when (shiftStep % 4) { 1 -> s; 3 -> -s; else -> 0f }
        val dy = when (shiftStep % 4) { 2 -> s; else -> 0f }
        return dx to dy
    }

    private fun restartBurnInLoop() {
        burnInJob?.cancel()
        val prefs = currentPrefs
        if (!prefs.burnInEnabled) {
            shiftStep = 0
            applyPrefs(prefs)
            return
        }
        burnInJob = serviceScope.launch {
            while (true) {
                kotlinx.coroutines.delay(prefs.burnInIntervalSeconds.coerceIn(30, 600) * 1000L)
                shiftStep = (shiftStep + 1) % 4
                applyPrefs(currentPrefs)
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the OLED widget overlay active"
                enableLights(false)
                enableVibration(false)
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val openPi = PendingIntent.getActivity(
            this, 1, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or pendingIntentFlags()
        )
        val hideIntent = Intent(this, MaskOverlayService::class.java).apply { action = ACTION_HIDE }
        val hidePi = PendingIntent.getService(
            this, 2, hideIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or pendingIntentFlags()
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openPi)
            .setOngoing(true)
            .setColor(Color.BLACK)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hide overlay", hidePi)
            .build()
    }

    private fun pendingIntentFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
}
