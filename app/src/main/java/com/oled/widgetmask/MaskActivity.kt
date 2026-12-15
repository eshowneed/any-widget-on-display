package com.oled.widgetmask

import android.appwidget.AppWidgetHostView
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.oled.widgetmask.widget.MaskPrefs
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.WidgetHostManager
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Fullscreen, pure-black mask that renders only the selected AppWidget.
 *
 * OLED power note: only pixels that are actually #000000 are turned off by OLED hardware.
 * This activity uses a solid black background and hides system bars so, on an OLED device,
 * non-widget pixels are truly off. The widget's own content may still light pixels (including
 * its own background if it is not transparent/dark).
 */
class MaskActivity : ComponentActivity() {

    private lateinit var hostManager: WidgetHostManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hostManager = WidgetHostManager(this)
        // Keep screen on while the mask is intentionally displayed. This is a trade-off:
        // the user asked to show a widget; turning the screen off would hide it. The OLED
        // savings come from black pixels, not from screen-off.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveMode()

        setContent {
            val prefs by MaskPrefsRepo.flow(this).collectAsState(initial = MaskPrefs())
            MaskScreen(
                hostManager = hostManager,
                prefs = prefs,
                onExit = { finish() }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        hostManager.startListening()
    }

    override fun onStop() {
        // Stop listening when not visible to avoid unnecessary update traffic/leaks.
        hostManager.stopListening()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    private fun applyImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        // Ensure nav/status bars are black if they ever transiently appear.
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
    }
}

@Composable
private fun MaskScreen(
    hostManager: WidgetHostManager,
    prefs: MaskPrefs,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    // Burn-in protection: nudge the widget by a few dp on a slow interval.
    // We cycle through a small deterministic pattern so movement is subtle and bounded.
    var shiftStep by remember { mutableIntStateOf(0) }
    val shiftDp = prefs.burnInShiftDp.toFloat()
    val burnInDx = when (shiftStep % 4) {
        0 -> 0f
        1 -> shiftDp
        2 -> 0f
        else -> -shiftDp
    }
    val burnInDy = when (shiftStep % 4) {
        0 -> 0f
        1 -> 0f
        2 -> shiftDp
        else -> 0f
    }
    LaunchedEffect(prefs.burnInEnabled, prefs.burnInIntervalSeconds, prefs.burnInShiftDp) {
        if (!prefs.burnInEnabled) {
            shiftStep = 0
            return@LaunchedEffect
        }
        // Reset when settings change so the widget doesn't jump unexpectedly far.
        shiftStep = 0
        while (true) {
            delay(prefs.burnInIntervalSeconds.coerceIn(30, 600) * 1000L)
            shiftStep = (shiftStep + 1) % 4
        }
    }

    val totalOffsetX = prefs.offsetXDp + if (prefs.burnInEnabled) burnInDx else 0f
    val totalOffsetY = prefs.offsetYDp + if (prefs.burnInEnabled) burnInDy else 0f

    // Pure black canvas. This is the key to OLED pixel-off.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            // Long-press anywhere to exit (unobtrusive, no visible controls).
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { onExit() },
                    onDoubleTap = { onExit() } // secondary exit gesture for convenience
               )
            },
        contentAlignment = Alignment.Center
    ) {
        val widgetId = prefs.appWidgetId
        val info = remember(widgetId) { if (widgetId != -1) hostManager.getInfo(widgetId) else null }

        if (widgetId == -1 || info == null) {
            Text(
                text = "No widget selected.\nLong-press to go back.",
                color = Color(0xFF666666),
                fontSize = 14.sp,
                modifier = Modifier.padding(24.dp)
            )
        } else {
            val widthPx = with(density) { prefs.widthDp.dp.roundToPx() }
            val heightPx = with(density) { prefs.heightDp.dp.roundToPx() }

            Box(
                modifier = Modifier
                    .offset { IntOffset(totalOffsetX.dp.roundToPx(), totalOffsetY.dp.roundToPx()) }
                    .size(prefs.widthDp.dp, prefs.heightDp.dp)
            ) {
                // Key by widgetId so the host view is recreated when the user selects a different widget.
                androidx.compose.runtime.key(widgetId) {
                    AndroidView(
                        factory = {
                            hostManager.createView(widgetId) ?: View(it).apply {
                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            }
                        },
                        update = { view ->
                            if (view is AppWidgetHostView) {
                                hostManager.updateSize(view, prefs.widthDp, prefs.heightDp)
                                // Force exact size; the widget renders within these bounds.
                                view.layoutParams = android.widget.FrameLayout.LayoutParams(widthPx, heightPx)
                                // Keep the host view background transparent so only widget content draws.
                                view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                view.setPadding(0, 0, 0, 0)
                                view.requestLayout()
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Tiny, dim exit hint near the bottom edge. Very low brightness to limit lit pixels.
        if (prefs.showHint) {
            Text(
                text = "Long-press or double-tap to exit",
                color = Color(0xFF1A1A1A), // very dim gray, minimal pixel emission
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
            )
        }
    }
}
