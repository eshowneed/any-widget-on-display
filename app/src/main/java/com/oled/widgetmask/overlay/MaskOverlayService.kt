package com.oled.widgetmask.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationCompat
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.WidgetHostManager
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Optional overlay mode: shows the widget on a pure-black overlay.
 * NOTE: Fullscreen mask mode is the recommended default for OLED.
 */
class MaskOverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var hostManager: WidgetHostManager
    private var rootView: View? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        hostManager = WidgetHostManager(this)
        hostManager.startListening()

        startForegroundCompat()

        val compose = ComposeView(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            setContent {
                val prefs by MaskPrefsRepo.flow(this@MaskOverlayService).collectAsState(initial = null)
                val p = prefs

                var nudgeIndex by remember { mutableLongStateOf(0L) }
                LaunchedEffect(p?.burnInEnabled, p?.burnInIntervalSeconds) {
                    if (p?.burnInEnabled == true) {
                        while (true) {
                            delay((p.burnInIntervalSeconds.coerceIn(15, 600)) * 1000L)
                            nudgeIndex += 1
                        }
                    } else {
                        nudgeIndex = 0
                    }
                }

                val burnShift = (p?.burnInShiftDp ?: 6)
                val horizontalNudgeDp = when ((nudgeIndex % 4L).toInt()) {
                    0 -> 0
                    1 -> burnShift
                    2 -> 0
                    else -> -burnShift
                }
                val verticalNudgeDp = when ((nudgeIndex % 8L).toInt()) {
                    2 -> 1
                    6 -> -1
                    else -> 0
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = { stopSelf() })
                        }
                ) {
                    val widgets = p?.widgets.orEmpty()
                    widgets.forEach { widget ->
                        key(widget.id, widget.appWidgetId) {
                            val hostView = remember(widget.appWidgetId) {
                                val info = hostManager.getInfo(widget.appWidgetId)
                                if (info != null) hostManager.createHostView(info, widget.appWidgetId, widget.widthDp, widget.heightDp) else null
                            }
                            if (hostView != null) {
                                val xDp = widget.offsetXDp + if (p?.burnInEnabled == true) horizontalNudgeDp else 0
                                val yDp = widget.offsetYDp + if (p?.burnInEnabled == true) verticalNudgeDp else 0
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .offset { IntOffset(xDp.dp.roundToPx(), yDp.dp.roundToPx()) }
                                        .size(widget.widthDp.dp, widget.heightDp.dp)
                                ) {
                                    AndroidView(
                                        factory = { _ ->
                                            (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                                            hostView.apply {
                                                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                                isClickable = false
                                                isLongClickable = false
                                            }
                                        },
                                        update = { view -> hostManager.updateSize(view, widget.widthDp, widget.heightDp) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }

                    if (p?.showHint == true) {
                        Text(
                            text = "Double-tap to close overlay.",
                            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                            color = Color(0xFF222222),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }

        val container = FrameLayout(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            addView(compose, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }

        rootView = container
        wm.addView(container, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        rootView?.let { runCatching { wm.removeView(it) } }
        rootView = null
        hostManager.stopListening()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "overlay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Overlay", NotificationManager.IMPORTANCE_MIN)
            nm.createNotificationChannel(channel)
        }

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("OLED Widget Mask overlay")
            .setContentText("Showing overlay. Tap the notification to manage.")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()

        startForeground(1001, notification)
    }
}
