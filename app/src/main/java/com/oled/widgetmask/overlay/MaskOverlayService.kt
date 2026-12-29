package com.oled.widgetmask.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.oled.widgetmask.OledWidgetMaskApp
import com.oled.widgetmask.ui.PixelSkipOverlay
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.WidgetHostManager
import com.oled.widgetmask.widget.WidgetHostSurface
import com.oled.widgetmask.widget.fixedTopStartSize
import com.oled.widgetmask.widget.computeCropWindowNorm
import com.oled.widgetmask.widget.computeWidgetTransform
import com.oled.widgetmask.widget.displayFrameSize
import kotlinx.coroutines.delay

/**
 * Optional overlay mode: shows the widget(s) on a pure-black overlay.
 * NOTE: Fullscreen mask mode is the recommended default for OLED.
 */
class MaskOverlayService : LifecycleService(), SavedStateRegistryOwner, ViewModelStoreOwner {
    private lateinit var wm: WindowManager
    private lateinit var hostManager: WidgetHostManager
    private var rootView: View? = null

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private val serviceViewModelStore = ViewModelStore()
    override val viewModelStore: ViewModelStore
        get() = serviceViewModelStore

    override fun onCreate() {
        savedStateRegistryController.performRestore(null)
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        hostManager = (application as OledWidgetMaskApp).hostManager
        hostManager.startListening()

        startForegroundCompat()

        val compose = ComposeView(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            setContent {
                val density = LocalDensity.current
                val pxPerDp = density.density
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
                    val widgets = p?.widgets.orEmpty().filter { it.visible }
                    widgets.forEach { widget ->
                        key(widget.id, widget.appWidgetId) {
                            val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
                            val (baseWidth, baseHeight) = hostManager.nativeSize(info)
                            val hostView = remember(widget.appWidgetId, info) {
                                info?.let { hostManager.getHostView(it, widget.appWidgetId) }
                            }
                            if (hostView != null) {
                                val (frameWidthDp, frameHeightDp) = widget.displayFrameSize()
                                val xDp = widget.offsetXDp + if (p?.burnInEnabled == true) horizontalNudgeDp else 0
                                val yDp = widget.offsetYDp + if (p?.burnInEnabled == true) verticalNudgeDp else 0
                                val transform = computeWidgetTransform(
                                    baseW = baseWidth.toFloat(),
                                    baseH = baseHeight.toFloat(),
                                    frameW = frameWidthDp,
                                    frameH = frameHeightDp,
                                    scaleContent = widget.scaleContent,
                                    maskZoom = widget.maskZoom.coerceIn(0.5f, 3f),
                                    panXDp = widget.contentOffsetXDp,
                                    panYDp = widget.contentOffsetYDp
                                )
                                val win = computeCropWindowNorm(widget, frameWidthDp, frameHeightDp, baseWidth.toFloat(), baseHeight.toFloat())
                                val clipLDp = win[0] * frameWidthDp
                                val clipTDp = win[1] * frameHeightDp
                                val clipWDp = (win[2] * frameWidthDp).coerceAtLeast(1f)
                                val clipHDp = (win[3] * frameHeightDp).coerceAtLeast(1f)
                                val widgetLeftInClip = transform.translationXDp - clipLDp
                                val widgetTopInClip = transform.translationYDp - clipTDp
                                val radiusDp = widget.cornerRadiusDp.coerceIn(0f, 48f)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .offset { IntOffset(xDp.dp.roundToPx(), yDp.dp.roundToPx()) }
                                        .size(frameWidthDp.dp, frameHeightDp.dp)
                                        .graphicsLayer {
                                            alpha = widget.opacity.coerceIn(0.1f, 1f)
                                            rotationZ = widget.rotationDeg.coerceIn(-180f, 180f)
                                        }
                                        .then(
                                            if (radiusDp > 0f) Modifier.clip(RoundedCornerShape(radiusDp.dp))
                                            else Modifier.clipToBounds()
                                        ),
                                    contentAlignment = Alignment.TopStart
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .offset { IntOffset(clipLDp.dp.roundToPx(), clipTDp.dp.roundToPx()) }
                                            .size(clipWDp.dp, clipHDp.dp)
                                            .clipToBounds(),
                                        contentAlignment = Alignment.TopStart
                                    ) {
                                        WidgetHostSurface(
                                            hostManager = hostManager,
                                            hostView = hostView,
                                            surfacePriority = WidgetHostManager.SURFACE_PRIORITY_OVERLAY,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .fixedTopStartSize(baseWidth.dp, baseHeight.dp)
                                                .graphicsLayer {
                                                    transformOrigin = TransformOrigin(0f, 0f)
                                                    scaleX = if (widget.flipX) -transform.scaleX else transform.scaleX
                                                    scaleY = if (widget.flipY) -transform.scaleY else transform.scaleY
                                                    val tx = if (widget.flipX) widgetLeftInClip + baseWidth * transform.scaleX else widgetLeftInClip
                                                    val ty = if (widget.flipY) widgetTopInClip + baseHeight * transform.scaleY else widgetTopInClip
                                                    translationX = tx * pxPerDp
                                                    translationY = ty * pxPerDp
                                                },
                                            onUpdate = { view ->
                                                hostManager.applyWidgetStyle(
                                                    view,
                                                    widget.backgroundMode,
                                                    widget.forceWhiteText,
                                                    widget.backgroundColorArgb,
                                                    widget.textColorArgb
                                                )
                                                view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                                view.isClickable = false
                                                view.isLongClickable = false
                                                view.isFocusable = false
                                                view.isFocusableInTouchMode = false
                                            }
                                        )
                                    }
                                    if (widget.overlayText.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .offset {
                                                    IntOffset(
                                                        (widget.overlayTextOffsetX.coerceIn(-0.5f, 0.5f) * frameWidthDp).dp.roundToPx(),
                                                        (widget.overlayTextOffsetY.coerceIn(-0.5f, 0.5f) * frameHeightDp).dp.roundToPx()
                                                    )
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = widget.overlayText,
                                                color = Color(widget.overlayTextColorArgb),
                                                fontSize = widget.overlayTextSizeSp.coerceIn(8, 96).sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    PixelSkipOverlay(percent = p?.pixelSkipPercent ?: 0)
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
            // Compose requires ViewTree owners on WindowManager-attached service roots.
            setViewTreeLifecycleOwner(this@MaskOverlayService)
            setViewTreeSavedStateRegistryOwner(this@MaskOverlayService)
            setViewTreeViewModelStoreOwner(this@MaskOverlayService)
            addView(
                compose,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        rootView = container
        wm.addView(container, params)
    }

    override fun onDestroy() {
        rootView?.let { runCatching { wm.removeView(it) } }
        rootView = null
        hostManager.stopListening()
        serviceViewModelStore.clear()
        super.onDestroy()
    }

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
            .setContentTitle("Any Widget on Display overlay")
            .setContentText("Showing overlay. Tap the notification to manage.")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, 1001, notification, fgsType)
    }
}
