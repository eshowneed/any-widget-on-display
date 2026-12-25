package com.oled.widgetmask

import android.app.KeyguardManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oled.widgetmask.ui.theme.OledWidgetMaskTheme
import com.oled.widgetmask.ui.PixelSkipOverlay
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.MaskWidget
import com.oled.widgetmask.widget.WidgetHostManager
import com.oled.widgetmask.widget.WidgetHostSurface
import com.oled.widgetmask.widget.computeWidgetTransform
import com.oled.widgetmask.widget.displayFrameSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max
import kotlin.math.roundToInt

// Generous bounds so widgets can be moved well past the screen edges in either
// direction (including downward); the scroll canvas grows to follow offsetYDp.
private const val MIN_OFFSET_DP = -2000f
private const val MAX_OFFSET_DP = 4000f

class MaskActivity : ComponentActivity() {
    private lateinit var hostManager: WidgetHostManager
    @Volatile private var lockOnExitEnabled: Boolean = false
    @Volatile private var lockRequested: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the display awake while the mask is open (glanceable/prayer-time use case).
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        hostManager = (application as OledWidgetMaskApp).hostManager

        setContent {
            OledWidgetMaskTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    MaskScreen(
                        hostManager = hostManager,
                        onExit = { finish() },
                        onExitAndLock = { lockAndFinish(showToastIfUnavailable = true) },
                        onLockOnExitChanged = { lockOnExitEnabled = it }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        hideSystemBars()
        hostManager.startListening()
    }

    override fun onStop() {
        super.onStop()
        hostManager.stopListening()
        // If the user leaves the mask by any means (home/recents/gesture/system button),
        // also lock the screen when the option is enabled.
        if (lockOnExitEnabled && !isChangingConfigurations && !isFinishing) {
            lockAndFinish(showToastIfUnavailable = false)
        }
    }

    override fun onDestroy() {
        if (lockOnExitEnabled && !isChangingConfigurations && !lockRequested) {
            // Best-effort fallback.
            requestLockScreen()
        }
        super.onDestroy()
    }

    private fun lockAndFinish(showToastIfUnavailable: Boolean) {
        if (lockRequested) {
            if (!isFinishing) finish()
            return
        }
        lockRequested = true
        val locked = requestLockScreen()
        if (!locked && showToastIfUnavailable) {
            Toast.makeText(this, "Enable device admin for Any Widget on Display to lock on exit.", Toast.LENGTH_LONG).show()
            promptEnableLockPermission()
        }
        if (!isFinishing) finish()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Re-hide after transient bars were revealed by an edge swipe or a dialog.
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            // A swipe from the bottom/top edge reveals the bars temporarily; they hide again.
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun isDeviceAdminActive(): Boolean {
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as? android.app.admin.DevicePolicyManager
            ?: return false
        return dpm.isAdminActive(android.content.ComponentName(this, LockAdminReceiver::class.java))
    }

    private fun requestLockScreen(): Boolean {
        // Device Admin force-lock uses the normal keyguard, so fingerprint unlock normally still works.
        // No AccessibilityService is declared: Google Play Protect blocks sideloaded APKs that declare one.
        if (!isDeviceAdminActive()) return false
        return runCatching {
            (getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager).lockNow()
            true
        }.getOrDefault(false)
    }

    fun promptEnableLockPermission() {
        if (isDeviceAdminActive()) return
        val intent = android.content.Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(
                android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                android.content.ComponentName(this, LockAdminReceiver::class.java)
            )
            .putExtra(
                android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Allow Any Widget on Display to lock the screen when you exit the mask."
            )
        runCatching { startActivity(intent) }
    }
}

@Composable
private fun MaskScreen(
    hostManager: WidgetHostManager,
    onExit: () -> Unit,
    onExitAndLock: () -> Unit,
    onLockOnExitChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by MaskPrefsRepo.flow(context).collectAsState(initial = null)
    val p = prefs

    LaunchedEffect(Unit) { MaskPrefsRepo.ensureMigrated(context) }
    // Log after prefs emit; logging inside LaunchedEffect(Unit) always saw the initial null and printed 0.
    LaunchedEffect(p != null) {
        if (p != null) com.oled.widgetmask.util.DebugLog.log("mask", "open widgets=${p.widgets.size}")
    }
    LaunchedEffect(p?.lockScreenOnMaskExit) { onLockOnExitChanged(p?.lockScreenOnMaskExit == true) }

    // Burn-in: horizontal only, tiny vertical (global).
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

    val exitMask: () -> Unit = {
        if (p?.lockScreenOnMaskExit == true) onExitAndLock() else onExit()
    }

    BackHandler { exitMask() }

    val widgets = p?.widgets.orEmpty()
    val visibleWidgets = remember(widgets) { widgets.filter { it.visible } }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var editMode by remember { mutableStateOf(false) }
    var showToolHelp by remember { mutableStateOf(false) }
    var pendingRemoveId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(editMode) { if (!editMode) showToolHelp = false }
    val refreshNonces = remember { androidx.compose.runtime.mutableStateMapOf<Long, Int>() }
    var refreshingWidgetId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(refreshingWidgetId) {
        val id = refreshingWidgetId ?: return@LaunchedEffect
        delay(1200)
        if (refreshingWidgetId == id) refreshingWidgetId = null
    }
    // Local drag geometry shared by the widget frame and the viewport-clamped handles.
    // Kept until prefs catch up after commit to avoid snap-back/jump on release.
    val dragFrames = remember { mutableStateMapOf<Long, FloatArray>() }
    // Clear a pending drag frame once prefs have caught up (prevents jump-back on release).
    LaunchedEffect(widgets, dragFrames.size) {
        val toClear = dragFrames.keys.filter { id ->
            val w = widgets.firstOrNull { it.id == id } ?: return@filter true
            val f = dragFrames[id] ?: return@filter true
            val (fw, fh) = w.displayFrameSize()
            kotlin.math.abs(w.offsetXDp - f[0]) < 1.5f &&
                kotlin.math.abs(w.offsetYDp - f[1]) < 1.5f &&
                kotlin.math.abs(fw - f[2]) < 1.5f &&
                kotlin.math.abs(fh - f[3]) < 1.5f
        }
        toClear.forEach { dragFrames.remove(it) }
    }

    val undoStacks = remember { mutableStateMapOf<Long, MutableList<MaskWidget>>() }

    fun pushUndo(widget: MaskWidget) {
        val stack = undoStacks.getOrPut(widget.id) { mutableListOf() }
        stack.add(widget)
        while (stack.size > 20) stack.removeAt(0)
    }

    fun applyWidgetEdit(widget: MaskWidget, clearFrame: Boolean = false, transform: (MaskWidget) -> MaskWidget) {
        pushUndo(widget)
        if (clearFrame) dragFrames.remove(widget.id)
        scope.launch { MaskPrefsRepo.updateWidget(context, widget.id, transform) }
    }

    fun undoWidget(widget: MaskWidget) {
        val stack = undoStacks[widget.id] ?: return
        val prev = if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) else return
        dragFrames.remove(widget.id)
        scope.launch { MaskPrefsRepo.updateWidget(context, widget.id) { prev.copy(id = widget.id, appWidgetId = widget.appWidgetId) } }
    }

    fun actionsFor(widget: MaskWidget): MaskWidgetActions = MaskWidgetActions(
        onMove = { nx, ny ->
            // Commit absolute target position, not a delta: a stale dragFrame or in-flight
            // prefs write could otherwise double-apply the move and snap the frame back.
            val px = nx.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
            val py = ny.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
            val committed = floatArrayOf(px, py, widget.displayFrameSize().first, widget.displayFrameSize().second)
            dragFrames[widget.id] = committed
            pushUndo(widget)
            scope.launch {
                MaskPrefsRepo.updateWidget(context, widget.id) {
                    it.copy(offsetXDp = px, offsetYDp = py)
                }
                // Do NOT clear on a timer: if prefs emission is slow, clearing causes a snap-back.
                // LaunchedEffect(widgets, dragFrames.size) clears when persisted values match.
            }
        },
        onResize = { nx, ny, nw, nh, zoomAtStart ->
            val z = zoomAtStart.coerceIn(0.5f, 3f)
            val px = nx.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
            val py = ny.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
            // Convert displayed frame back to settings size (rounded), then mirror the exact
            // displayed frame that prefs will produce so release never snaps.
            val sw = (nw / z).coerceIn(120f, 1200f).roundToInt()
            val sh = (nh / z).coerceIn(80f, 1200f).roundToInt()
            // Mirror the exact frame that prefs will produce (rounded dp * zoom) so release
            // doesn't jump; LaunchedEffect clears when persisted values match.
            val committed = floatArrayOf(px, py, sw * z, sh * z)
            dragFrames[widget.id] = committed
            pushUndo(widget)
            scope.launch {
                MaskPrefsRepo.updateWidget(context, widget.id) {
                    it.copy(widthDp = sw, heightDp = sh, offsetXDp = px, offsetYDp = py)
                }
                // Do NOT clear on a timer: if prefs emission is slow, clearing causes a snap-back.
            }
        },
        onRemove = { pendingRemoveId = widget.id },
        onRefresh = {
            refreshingWidgetId = widget.id
            hostManager.reloadWidget(widget.appWidgetId)
            refreshNonces[widget.id] = (refreshNonces[widget.id] ?: 0) + 1
        },
        onToggleScaleContent = { applyWidgetEdit(widget, clearFrame = true) { it.copy(scaleContent = !it.scaleContent) } },
        onZoomChange = { factor -> applyWidgetEdit(widget, clearFrame = true) { it.copy(maskZoom = (it.maskZoom * factor).coerceIn(0.5f, 3f)) } },
        onZoomReset = { applyWidgetEdit(widget, clearFrame = true) { it.copy(maskZoom = 1f) } },
        onResetScaleMode = { applyWidgetEdit(widget, clearFrame = true) { it.copy(scaleContent = true) } },
        onToggleHelp = { showToolHelp = !showToolHelp },
        onUpdate = { transform -> applyWidgetEdit(widget, clearFrame = false, transform = transform) },
        onUndo = { undoWidget(widget) },
        canUndo = (undoStacks[widget.id]?.isNotEmpty() == true)
    )

    // 1-minute widget data sync while the mask is open. Uses the exact same reload path
    // as the mask force-reload icon (provider update broadcast + fresh host view bound to
    // the latest RemoteViews), without background alarms that would drain battery all day.
    val autoSyncEnabled = p?.autoSyncEveryMinute ?: false
    LaunchedEffect(autoSyncEnabled, visibleWidgets.map { it.id to it.appWidgetId }) {
        if (!autoSyncEnabled || visibleWidgets.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(60_000L)
            hostManager.reloadWidgets(visibleWidgets.map { it.appWidgetId })
            visibleWidgets.forEach { w ->
                refreshNonces[w.id] = (refreshNonces[w.id] ?: 0) + 1
            }
        }
    }

    LaunchedEffect(widgets.map { it.id to it.visible }) {
        if (selectedId != null && widgets.none { it.id == selectedId && it.visible }) selectedId = null
        if (visibleWidgets.isEmpty()) editMode = false
    }

    val pendingRemove = visibleWidgets.firstOrNull { it.id == pendingRemoveId }
    if (pendingRemove != null) {
        val label = hostManager.getInfo(pendingRemove.appWidgetId)?.loadLabel(context.packageManager)?.toString()
            ?: "Widget #${pendingRemove.appWidgetId}"
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingRemoveId = null },
            title = { Text("Remove widget?") },
            text = { Text("Remove \"$label\" from the mask? This cannot be undone.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val target = pendingRemove
                    pendingRemoveId = null
                    scope.launch {
                        MaskPrefsRepo.removeWidget(context, target.id)
                        hostManager.deleteId(target.appWidgetId)
                        if (selectedId == target.id) selectedId = null
                    }
                }) { Text("Remove") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingRemoveId = null }) { Text("Cancel") }
            }
        )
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

    val scrollState = rememberScrollState()
    var restoredScroll by remember { mutableStateOf(false) }
    // Restore ONCE after prefs emit AND the widget canvas has been measured for target.
    // Keying on (p != null) prevents burn-in/widget edits from re-running restore.
    LaunchedEffect(p != null) {
        val pref = p ?: return@LaunchedEffect
        if (restoredScroll) return@LaunchedEffect
        val target = pref.maskScrollY
        if (target > 0) {
            withTimeoutOrNull(1000L) {
                snapshotFlow { scrollState.maxValue }.first { it >= target }
            }
        }
        scrollState.scrollTo(target.coerceIn(0, scrollState.maxValue))
        restoredScroll = true
    }
    // Persist scroll position only AFTER initial restore completes so startup never overwrites saved Y with 0.
    LaunchedEffect(restoredScroll) {
        if (!restoredScroll) return@LaunchedEffect
        snapshotFlow { scrollState.value }
            .distinctUntilChanged()
            .collect { MaskPrefsRepo.setMaskScrollY(context, it) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val viewportHeightDp = maxHeight
        val contentBottomDp = visibleWidgets.maxOfOrNull { w ->
            val (_, fh) = w.displayFrameSize()
            w.offsetYDp + fh + 260f
        } ?: 0f
        val canvasHeight = maxOf(viewportHeightDp, contentBottomDp.dp, (viewportHeightDp.value + 200f).dp)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState, enabled = !editMode)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(canvasHeight)
                    .background(Color.Black)
            ) {
                // No visible controls: gestures own the mask.
                // View: long-press empty space enters edit mode; double-tap exits.
                // Edit: tap empty space locks/deselects; double-tap exits.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(editMode) {
                            detectTapGestures(
                                onTap = if (editMode) {
                                    {
                                        selectedId = null
                                        editMode = false
                                    }
                                } else null,
                                onLongPress = if (!editMode) {
                                    { editMode = true }
                                } else null,
                                onDoubleTap = { exitMask() }
                            )
                        }
                )

                visibleWidgets.forEach { widget ->
                    key(widget.id, widget.appWidgetId) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            MaskWidgetItem(
                                hostManager = hostManager,
                                widget = widget,
                                selected = editMode && widget.id == selectedId,
                                editMode = editMode,
                                nudgeX = if (p?.burnInEnabled == true) horizontalNudgeDp else 0,
                                nudgeY = if (p?.burnInEnabled == true) verticalNudgeDp else 0,
                                dragFrame = dragFrames[widget.id],
                                onDragFrameChange = { frame ->
                                    if (frame == null) dragFrames.remove(widget.id)
                                    else dragFrames[widget.id] = frame
                                },
                                onSelect = {
                                    selectedId = widget.id
                                    editMode = true
                                },
                                onExitMask = exitMask,
                                refreshNonce = refreshNonces[widget.id] ?: 0,
                                actions = actionsFor(widget)
                            )
                        }
                    }
                }

                // OLED power saver: black dither mask over the whole display.
                PixelSkipOverlay(percent = p?.pixelSkipPercent ?: 0)
            }
        }

        // Handles and tool icons live outside the clipped scroll container so the
        // widget itself may bleed past screen edges while controls stay reachable.
        val selectedWidget = visibleWidgets.firstOrNull { it.id == selectedId }
        if (editMode && selectedWidget != null) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                MaskSelectionOverlay(
                    widget = selectedWidget,
                    dragFrame = dragFrames[selectedWidget.id],
                    onDragFrameChange = { frame ->
                        if (frame == null) dragFrames.remove(selectedWidget.id)
                        else dragFrames[selectedWidget.id] = frame
                    },
                    nudgeX = if (p?.burnInEnabled == true) horizontalNudgeDp else 0,
                    nudgeY = if (p?.burnInEnabled == true) verticalNudgeDp else 0,
                    viewportWidthDp = maxWidth.value,
                    viewportHeightDp = maxHeight.value,
                    scrollYDp = with(LocalDensity.current) { scrollState.value.toDp().value },
                    isRefreshing = refreshingWidgetId == selectedWidget.id,
                    actions = actionsFor(selectedWidget)
                )
            }
        }
        if (showToolHelp) MaskToolLegend(onDismiss = { showToolHelp = false })
    }
}

private data class MaskWidgetActions(
    val onMove: (nxDp: Float, nyDp: Float) -> Unit,
    val onResize: (xDp: Float, yDp: Float, widthDp: Float, heightDp: Float, zoomAtStart: Float) -> Unit,
    val onRemove: () -> Unit,
    val onRefresh: () -> Unit,
    val onToggleScaleContent: () -> Unit,
    val onZoomChange: (factor: Float) -> Unit,
    val onZoomReset: () -> Unit,
    val onResetScaleMode: () -> Unit,
    val onToggleHelp: () -> Unit,
    val onUpdate: ((MaskWidget) -> MaskWidget) -> Unit,
    val onUndo: () -> Unit,
    val canUndo: Boolean
)

/** Displayed frame in dp: raw x/y (without burn-in nudge) plus width/height at zoom. */
private fun activeFrame(
    widget: MaskWidget,
    dragFrame: FloatArray?,
    nudgeX: Int,
    nudgeY: Int
): FloatArray {
    val (pw, ph) = widget.displayFrameSize()
    // During an active drag/resize (dragFrame != null) do NOT add burn-in nudge.
    // Nudge is a periodic idle anti-burn-in shift; baking it into drag coordinates
    // makes the frame drift away from the finger and can be persisted on commit.
    val nx = if (dragFrame != null) 0 else nudgeX
    val ny = if (dragFrame != null) 0 else nudgeY
    return floatArrayOf(
        (dragFrame?.get(0) ?: widget.offsetXDp) + nx,
        (dragFrame?.get(1) ?: widget.offsetYDp) + ny,
        dragFrame?.get(2) ?: pw,
        dragFrame?.get(3) ?: ph
    )
}

@Composable
private fun BoxScope.MaskToolLegend(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.84f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clickable { }
                .border(1.dp, Color(0xFF4A90E2), RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0A1018)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text("MASK TOOLS GUIDE", color = Color(0xFF4A90E2), fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Tap anywhere outside to close.", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9AA7B8))
                Spacer(Modifier.height(12.dp))
                val entries = listOf(
                    "ZOOM  (magnifier) — solid zoom of frame + widget, independent of scale mode" to null,
                    "  −  Zoom out widget" to "−",
                    "  +  Zoom in widget" to "+",
                    "  ↺  Reset zoom to the size set in Widget Control" to "↺",
                    "SCALE  (aspect ratio) — how the widget fits inside the frame when resizing" to null,
                    "  Frame only — keeps native text/icon size" to "□",
                    "  Scale content — text/icons grow with the frame" to "▣",
                    "  Reset — restores Scale content mode" to "Reset",
                    "REFRESH  (circular arrow) — ask the source app to reload this widget" to "↻",
                    "INFO  (i) — show or hide this guide" to "i",
                    "X  (red) — remove this widget from the mask" to "X",
                    "CORNER SQUARES — drag any corner to resize; the frame follows the widget" to "◻",
                    "DRAG INSIDE FRAME — move widget · DOUBLE-TAP — exit mask" to null
                )
                entries.forEach { (text, badge) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (badge != null) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xCC101018))
                                    .border(1.dp, Color(0xFF4A90E2), RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(badge, color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(text, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD8E2EE))
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.MaskWidgetItem(
    hostManager: WidgetHostManager,
    widget: MaskWidget,
    selected: Boolean,
    editMode: Boolean,
    nudgeX: Int,
    nudgeY: Int,
    dragFrame: FloatArray?,
    onDragFrameChange: (FloatArray?) -> Unit,
    onSelect: () -> Unit,
    onExitMask: () -> Unit,
    refreshNonce: Int = 0,
    actions: MaskWidgetActions
) {
    val density = LocalDensity.current
    val pxPerDp = density.density
    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
    // One cached host view per appWidgetId at the provider's native size, shared with
    // every preview. Visual scale/crop is applied uniformly via computeWidgetTransform.
    val (baseWidth, baseHeight) = hostManager.nativeSize(info)
    val hostView = remember(widget.appWidgetId, info, refreshNonce) {
        info?.let { hostManager.getHostView(it, widget.appWidgetId) }
    }

    // Live drag geometry keeps the frame glued to the finger even while DataStore writes
    // are in flight (fixes "widget scales but the frame sometimes does not move").
    val frame = activeFrame(widget, dragFrame, nudgeX, nudgeY)
    val xDp = frame[0]
    val yDp = frame[1]
    val frameWidthDp = frame[2]
    val frameHeightDp = frame[3]
    val cropX = widget.cropX.coerceIn(0f, 1f)
    val cropY = widget.cropY.coerceIn(0f, 1f)
    val cropW = widget.cropWidth.coerceIn(0.05f, 1f)
    val cropH = widget.cropHeight.coerceIn(0.05f, 1f)
    val transform = computeWidgetTransform(
        baseW = baseWidth.toFloat(),
        baseH = baseHeight.toFloat(),
        frameW = frameWidthDp,
        frameH = frameHeightDp,
        scaleContent = widget.scaleContent,
        cropX = cropX, cropY = cropY, cropW = cropW, cropH = cropH,
        // Frame-only mode caps at native size x zoom, so zoom grows both
        // frame and content by the same factor in either scale mode.
        nativeScaleCap = widget.maskZoom.coerceIn(0.5f, 3f)
    )

    if (hostView == null) {
        // Keep missing widgets silent: no text, just an empty black slot.
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(xDp.dp.roundToPx(), yDp.dp.roundToPx()) }
                .size(frameWidthDp.dp, frameHeightDp.dp)
                .background(Color.Black)
        )
        return
    }

    // Frame = the user-controlled window on the mask. The transform maps the selected
    // crop region (or full widget) into this exact frame, so editor selection == mask/preview.
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset { IntOffset(xDp.dp.roundToPx(), yDp.dp.roundToPx()) }
            .size(frameWidthDp.dp, frameHeightDp.dp)
            .then(
                if (selected) Modifier.border(2.dp, Color(0xFF4A90E2), RoundedCornerShape(4.dp))
                else Modifier
            )
            .clipToBounds(),
        contentAlignment = Alignment.TopStart
    ) {
        WidgetHostSurface(
            hostManager = hostManager,
            hostView = hostView,
            // Same uniform transform as Widget Control live preview and the visual crop editor.
            // requiredSize ignores the smaller frame constraints so the host view always
            // lays out at its true native size (no double-shrink of widget content).
            modifier = Modifier
                .align(Alignment.TopStart)
                .requiredSize(baseWidth.dp, baseHeight.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = transform.scaleX
                    scaleY = transform.scaleY
                    // RenderNode matrix = Translate * Scale(about pivot 0,0); translation
                    // is additive in parent coordinates, not multiplied by scale.
                    translationX = transform.translationXDp * pxPerDp
                    translationY = transform.translationYDp * pxPerDp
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
                // Prevent widget PendingIntent clicks from leaving the mask.
                view.isClickable = false
                view.isLongClickable = false
                view.isFocusable = false
                view.isFocusableInTouchMode = false
            }
        )

        // Widget touches stay inside the mask. In edit mode they select/move;
        // in view mode a long-press selects and enters edit mode.
        if (widget.overlayText.isNotBlank()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = widget.overlayText,
                    color = Color(widget.overlayTextColorArgb),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = widget.overlayTextSizeSp.coerceIn(8, 96).sp),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (editMode) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(widget.id) {
                            var start: FloatArray? = null
                            var accDx = 0f
                            var accDy = 0f
                            detectDragGestures(
                                onDragStart = {
                                    // Baseline must ignore burn-in nudge; nudge is applied at render
                                    // time and must NOT be baked into persisted offsets (causes drift/jump).
                                    start = floatArrayOf(dragFrame?.get(0) ?: widget.offsetXDp, dragFrame?.get(1) ?: widget.offsetYDp, frameWidthDp, frameHeightDp)
                                    accDx = 0f; accDy = 0f
                                    onDragFrameChange(start)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    accDx += with(density) { dragAmount.x.toDp().value }
                                    accDy += with(density) { dragAmount.y.toDp().value }
                                    val s = start ?: return@detectDragGestures
                                    onDragFrameChange(floatArrayOf(s[0] + accDx, s[1] + accDy, s[2], s[3]))
                                },
                                onDragEnd = {
                                    val s = start
                                    if (s != null && (accDx != 0f || accDy != 0f)) {
                                        val nx = (s[0] + accDx).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                        val ny = (s[1] + accDy).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                        // Commit the displayed position directly so prefs and
                                        // dragFrame match exactly (no post-release jump).
                                        onDragFrameChange(floatArrayOf(nx, ny, s[2], s[3]))
                                        actions.onMove(nx, ny)
                                    } else {
                                        onDragFrameChange(null)
                                    }
                                    start = null
                                },
                                onDragCancel = {
                                    onDragFrameChange(null)
                                    start = null
                                }
                            )
                        }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(widget.id) {
                            detectTapGestures(
                                onTap = { onSelect() },
                                onLongPress = { onSelect() },
                                onDoubleTap = { onExitMask() }
                            )
                        }
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(widget.id) {
                        detectTapGestures(
                            onLongPress = { onSelect() },
                            onDoubleTap = { onExitMask() }
                        )
                    }
            )
        }
    }

}

/**
 * Corner handles and the categorized tool palette for the selected widget.
 * Rendered outside the scroll container: the widget frame may bleed past the screen
 * edges, while every handle and icon is clamped to remain visible on screen.
 */
@Composable
private fun BoxScope.MaskSelectionOverlay(
    widget: MaskWidget,
    dragFrame: FloatArray?,
    onDragFrameChange: (FloatArray?) -> Unit,
    nudgeX: Int,
    nudgeY: Int,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    scrollYDp: Float,
    isRefreshing: Boolean,
    actions: MaskWidgetActions
) {
    val density = LocalDensity.current
    val zoom = widget.maskZoom.coerceIn(0.5f, 3f)
    val frame = activeFrame(widget, dragFrame, nudgeX, nudgeY)
    val xVis = frame[0]
    val yVis = frame[1] - scrollYDp
    val fw = frame[2]
    val fh = frame[3]
    val handleDp = 26f

    val latestWidget by rememberUpdatedState(widget)
    val latestDragFrame by rememberUpdatedState(dragFrame)
    val latestZoom by rememberUpdatedState(zoom)
    val latestOnDragFrameChange by rememberUpdatedState(onDragFrameChange)
    val latestActions by rememberUpdatedState(actions)

    fun cornerGeometry(s: FloatArray, dragZoom: Float, corner: Int, dx: Float, dy: Float): FloatArray {
        val sx = s[0]; val sy = s[1]; val sw = s[2]; val sh = s[3]
        val minW = 120f * dragZoom; val maxW = 1200f * dragZoom
        val minH = 80f * dragZoom; val maxH = 1200f * dragZoom
        var nx = sx; var ny = sy; var nw = sw; var nh = sh
        when (corner) {
            1 -> { // top-left: bottom-right corner stays pinned
                nw = (sw - dx).coerceIn(minW, maxW)
                nh = (sh - dy).coerceIn(minH, maxH)
                nx = sx + sw - nw
                ny = sy + sh - nh
            }
            2 -> { // top-right: bottom-left corner stays pinned
                nw = (sw + dx).coerceIn(minW, maxW)
                nh = (sh - dy).coerceIn(minH, maxH)
                ny = sy + sh - nh
            }
            3 -> { // bottom-left: top-right corner stays pinned
                nw = (sw - dx).coerceIn(minW, maxW)
                nh = (sh + dy).coerceIn(minH, maxH)
                nx = sx + sw - nw
            }
            else -> { // bottom-right: top-left corner stays pinned
                nw = (sw + dx).coerceIn(minW, maxW)
                nh = (sh + dy).coerceIn(minH, maxH)
            }
        }
        return floatArrayOf(nx, ny, nw, nh)
    }

    @Composable
    fun cornerHandle(corner: Int, rawX: Float, rawY: Float) {
        val cx = rawX.coerceIn(0f, (viewportWidthDp - handleDp).coerceAtLeast(0f))
        val cy = rawY.coerceIn(0f, (viewportHeightDp - handleDp).coerceAtLeast(0f))
        Box(
            modifier = Modifier
                .offset { IntOffset(cx.dp.roundToPx(), cy.dp.roundToPx()) }
                .size(handleDp.dp)
                .background(Color(0xFF4A90E2), RoundedCornerShape(4.dp))
                .pointerInput(widget.id, corner) {
                    var start: FloatArray? = null
                    var dragZoom = 1f
                    var accDx = 0f
                    var accDy = 0f
                    detectDragGestures(
                        onDragStart = {
                            // Capture raw frame without burn-in nudge so committed offsets
                            // don't bake the nudge in (which causes post-release jump/drift).
                            val w = latestWidget
                            val df = latestDragFrame
                            dragZoom = latestZoom
                            val baseW = df?.get(2) ?: w.displayFrameSize().first
                            val baseH = df?.get(3) ?: w.displayFrameSize().second
                            start = floatArrayOf(df?.get(0) ?: w.offsetXDp, df?.get(1) ?: w.offsetYDp, baseW, baseH)
                            accDx = 0f; accDy = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val s = start ?: return@detectDragGestures
                            accDx += with(density) { dragAmount.x.toDp().value }
                            accDy += with(density) { dragAmount.y.toDp().value }
                            latestOnDragFrameChange(cornerGeometry(s, dragZoom, corner, accDx, accDy))
                        },
                        onDragEnd = {
                            val s = start
                            if (s != null && (accDx != 0f || accDy != 0f)) {
                                val g = cornerGeometry(s, dragZoom, corner, accDx, accDy)
                                // Keep local frame until prefs catch up to prevent snap-back.
                                latestOnDragFrameChange(g)
                                latestActions.onResize(g[0], g[1], g[2], g[3], dragZoom)
                            } else {
                                latestOnDragFrameChange(null)
                            }
                            start = null
                        },
                        onDragCancel = { latestOnDragFrameChange(null); start = null }
                    )
                }
        )
    }

    cornerHandle(1, xVis, yVis)
    cornerHandle(2, xVis + fw - handleDp, yVis)
    cornerHandle(3, xVis, yVis + fh - handleDp)
    cornerHandle(4, xVis + fw - handleDp, yVis + fh - handleDp)

    val paletteWidthDp = 196f
    val paletteLeft = (xVis + fw - paletteWidthDp)
        .coerceIn(6f, (viewportWidthDp - paletteWidthDp - 6f).coerceAtLeast(6f))
    val placeAbove = yVis >= 150f
    val panelHeightDp = 106f
    val paletteTop = (if (placeAbove) yVis - panelHeightDp - 6f else yVis + fh + 6f)
        .coerceIn(6f, (viewportHeightDp - panelHeightDp - 6f).coerceAtLeast(6f))

    val paletteMaxW = (viewportWidthDp - 12f).coerceAtLeast(220f)
    val clampedLeft = paletteLeft.coerceIn(6f, (viewportWidthDp - 220f).coerceAtLeast(6f))
    Box(modifier = Modifier.offset { IntOffset(clampedLeft.dp.roundToPx(), paletteTop.dp.roundToPx()) }.widthIn(max = paletteMaxW.dp)) {
        MaskToolPalette(
            widget = widget,
            zoom = zoom,
            placeAbove = placeAbove,
            isRefreshing = isRefreshing,
            actions = actions
        )
    }
}

@Composable
private fun MaskToolPalette(
    widget: MaskWidget,
    zoom: Float,
    placeAbove: Boolean,
    isRefreshing: Boolean,
    actions: MaskWidgetActions
) {
    var openCategory by remember(widget.id) { mutableStateOf(0) } // 0 none, 1 zoom, 2 scale, 3 crop, 4 style, 5 text
    val panelBg = Color(0xEE080C12)
    val border = Color(0xFF4A90E2)

    @Composable
    fun SmallBtn(label: String, active: Boolean = false, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
        val b = when { danger -> Color(0xFFE53935); active -> Color(0xFF7CFFB2); else -> border }
        val bg = when { danger -> Color(0xCC3A1010); active -> Color(0xFF27405C); else -> Color(0xCC101018) }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(bg)
                .border(1.dp, b, RoundedCornerShape(8.dp))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) { Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1) }
    }

    val subPanel: (@Composable () -> Unit)? = when (openCategory) {
        1 -> {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(panelBg).border(1.dp, border, RoundedCornerShape(10.dp)).padding(6.dp)) {
                    SmallBtn("Out") { actions.onZoomChange(1f / 1.1f) }
                    SmallBtn("In") { actions.onZoomChange(1.1f) }
                    SmallBtn("Reset", active = kotlin.math.abs(zoom - 1f) < 0.01f, onClick = actions.onZoomReset)
                    Text("${(zoom * 100).roundToInt()}%", color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        2 -> {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(panelBg).border(1.dp, border, RoundedCornerShape(10.dp)).padding(6.dp)) {
                    SmallBtn("Frame", active = !widget.scaleContent) { if (widget.scaleContent) actions.onToggleScaleContent() }
                    SmallBtn("Content", active = widget.scaleContent) { if (!widget.scaleContent) actions.onToggleScaleContent() }
                    SmallBtn("Reset", active = widget.scaleContent, onClick = actions.onResetScaleMode)
                }
            }
        }
        3 -> {
            {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(10.dp)).background(panelBg).border(1.dp, border, RoundedCornerShape(10.dp)).padding(8.dp)) {
                    Text("Crop (exact frame)", color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("X", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(14.dp))
                        SmallBtn("-") { actions.onUpdate { it.copy(cropX = (it.cropX - 0.02f).coerceIn(0f, 1f - it.cropWidth)) } }
                        SmallBtn("+") { actions.onUpdate { it.copy(cropX = (it.cropX + 0.02f).coerceIn(0f, 1f - it.cropWidth)) } }
                        Text("Y", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        SmallBtn("-") { actions.onUpdate { it.copy(cropY = (it.cropY - 0.02f).coerceIn(0f, 1f - it.cropHeight)) } }
                        SmallBtn("+") { actions.onUpdate { it.copy(cropY = (it.cropY + 0.02f).coerceIn(0f, 1f - it.cropHeight)) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("W", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(14.dp))
                        SmallBtn("-") { actions.onUpdate { it.copy(cropWidth = (it.cropWidth - 0.02f).coerceIn(0.05f, 1f - it.cropX)) } }
                        SmallBtn("+") { actions.onUpdate { it.copy(cropWidth = (it.cropWidth + 0.02f).coerceIn(0.05f, 1f - it.cropX)) } }
                        Text("H", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        SmallBtn("-") { actions.onUpdate { it.copy(cropHeight = (it.cropHeight - 0.02f).coerceIn(0.05f, 1f - it.cropY)) } }
                        SmallBtn("+") { actions.onUpdate { it.copy(cropHeight = (it.cropHeight + 0.02f).coerceIn(0.05f, 1f - it.cropY)) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallBtn("Full") { actions.onUpdate { it.copy(cropX = 0f, cropY = 0f, cropWidth = 1f, cropHeight = 1f) } }
                        Text("x${(widget.cropX*100).roundToInt()} y${(widget.cropY*100).roundToInt()} w${(widget.cropWidth*100).roundToInt()} h${(widget.cropHeight*100).roundToInt()}%", color = Color(0xFF9AA7B8), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        4 -> {
            {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(10.dp)).background(panelBg).border(1.dp, border, RoundedCornerShape(10.dp)).padding(8.dp)) {
                    Text("Background", color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallBtn("Original", active = widget.backgroundColorArgb == null && widget.backgroundMode == 0) { actions.onUpdate { it.copy(backgroundMode = 0, backgroundColorArgb = null) } }
                        SmallBtn("Transparent", active = widget.backgroundColorArgb == 0) { actions.onUpdate { it.copy(backgroundColorArgb = 0) } }
                        SmallBtn("Black", active = widget.backgroundColorArgb == 0xFF000000.toInt()) { actions.onUpdate { it.copy(backgroundColorArgb = 0xFF000000.toInt(), backgroundMode = 2) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallBtn("White", active = widget.backgroundColorArgb == 0xFFFFFFFF.toInt()) { actions.onUpdate { it.copy(backgroundColorArgb = 0xFFFFFFFF.toInt()) } }
                        SmallBtn("Dark", active = widget.backgroundColorArgb == 0xFF1A1A1A.toInt()) { actions.onUpdate { it.copy(backgroundColorArgb = 0xFF1A1A1A.toInt()) } }
                    }
                    Text("Text color", color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallBtn("White", active = widget.textColorArgb == 0xFFFFFFFF.toInt()) { actions.onUpdate { it.copy(textColorArgb = 0xFFFFFFFF.toInt(), forceWhiteText = true) } }
                        SmallBtn("Black", active = widget.textColorArgb == 0xFF000000.toInt()) { actions.onUpdate { it.copy(textColorArgb = 0xFF000000.toInt(), forceWhiteText = false) } }
                        SmallBtn("Cyan", active = widget.textColorArgb == 0xFF00E5FF.toInt()) { actions.onUpdate { it.copy(textColorArgb = 0xFF00E5FF.toInt(), forceWhiteText = false) } }
                        SmallBtn("Original", active = widget.textColorArgb == null && !widget.forceWhiteText) { actions.onUpdate { it.copy(textColorArgb = null, forceWhiteText = false) } }
                    }
                }
            }
        }
        5 -> {
            {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(10.dp)).background(panelBg).border(1.dp, border, RoundedCornerShape(10.dp)).padding(8.dp)) {
                    Text("Overlay text", color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        SmallBtn("Add 'Hello'") { actions.onUpdate { it.copy(overlayText = if (it.overlayText.isBlank()) "Hello" else it.overlayText) } }
                        SmallBtn("Clear", danger = widget.overlayText.isNotBlank()) { actions.onUpdate { it.copy(overlayText = "") } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        SmallBtn("A-") { actions.onUpdate { it.copy(overlayTextSizeSp = (it.overlayTextSizeSp - 2).coerceIn(8, 96)) } }
                        SmallBtn("A+") { actions.onUpdate { it.copy(overlayTextSizeSp = (it.overlayTextSizeSp + 2).coerceIn(8, 96)) } }
                        SmallBtn("White", active = widget.overlayTextColorArgb == 0xFFFFFFFF.toInt()) { actions.onUpdate { it.copy(overlayTextColorArgb = 0xFFFFFFFF.toInt()) } }
                        SmallBtn("Black", active = widget.overlayTextColorArgb == 0xFF000000.toInt()) { actions.onUpdate { it.copy(overlayTextColorArgb = 0xFF000000.toInt()) } }
                    }
                    Text(if (widget.overlayText.isBlank()) "(no text)" else "Text: ${widget.overlayText}", color = Color(0xFF9AA7B8), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
        else -> null
    }

    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (placeAbove) subPanel?.invoke()
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            MaskToolButton(Icons.Filled.ZoomIn, "Zoom", active = openCategory == 1, onClick = { openCategory = if (openCategory == 1) 0 else 1 })
            MaskToolButton(Icons.Filled.AspectRatio, "Scale", active = openCategory == 2, onClick = { openCategory = if (openCategory == 2) 0 else 2 })
            MaskToolButton(Icons.Filled.CropFree, "Crop", active = openCategory == 3, onClick = { openCategory = if (openCategory == 3) 0 else 3 })
            MaskToolButton(Icons.Filled.PhotoSizeSelectLarge, "Style", active = openCategory == 4, onClick = { openCategory = if (openCategory == 4) 0 else 4 })
            SmallBtn("Text", active = openCategory == 5) { openCategory = if (openCategory == 5) 0 else 5 }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            MaskToolButton(Icons.Filled.Refresh, "Force reload widget", active = isRefreshing, enabled = !isRefreshing, loading = isRefreshing, onClick = actions.onRefresh)
            SmallBtn("Undo", enabled = actions.canUndo, onClick = actions.onUndo)
            SmallBtn("Reset") { actions.onUpdate { w -> w.copy(cropX=0f,cropY=0f,cropWidth=1f,cropHeight=1f,maskZoom=1f,scaleContent=true,backgroundMode=0,backgroundColorArgb=null,textColorArgb=null,forceWhiteText=false,overlayText="",overlayTextColorArgb=0xFFFFFFFF.toInt(),overlayTextSizeSp=20,previewZoom=1f,previewPanX=0f,previewPanY=0f) } }
            MaskToolButton(Icons.Filled.Info, "Show tools guide", onClick = actions.onToggleHelp)
            MaskToolButton(Icons.Filled.Close, "Remove widget", danger = true, onClick = actions.onRemove)
        }
        if (!placeAbove) subPanel?.invoke()
    }
}

@Composable
private fun MaskToolButton(
    icon: ImageVector?,
    contentDescription: String,
    label: String? = null,
    active: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    val border = when {
        danger -> Color(0xFFE53935)
        active -> Color(0xFF7CFFB2)
        else -> Color(0xFF4A90E2)
    }
    val bg = when {
        danger -> Color(0xCC3A1010)
        active -> Color(0xFF4A90E2)
        else -> Color(0xCC101018)
    }
    Column(
        modifier = Modifier
            .width(if (label == null) 36.dp else 56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp)
            )
        } else if (icon != null) {
            Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
        }
    }
}
