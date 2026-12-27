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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    companion object {
        const val EXTRA_FOCUS_WIDGET_ID = "focus_widget_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the display awake while the mask is open (glanceable/prayer-time use case).
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        hostManager = (application as OledWidgetMaskApp).hostManager

        val focusWidgetId = intent?.getLongExtra(EXTRA_FOCUS_WIDGET_ID, Long.MIN_VALUE)
            ?.takeIf { it != Long.MIN_VALUE }
        setContent {
            OledWidgetMaskTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    MaskScreen(
                        hostManager = hostManager,
                        onExit = { finish() },
                        onExitAndLock = { lockAndFinish(showToastIfUnavailable = true) },
                        onLockOnExitChanged = { lockOnExitEnabled = it },
                        focusWidgetId = focusWidgetId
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
    onLockOnExitChanged: (Boolean) -> Unit,
    focusWidgetId: Long? = null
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

    fun applyWidgetEdit(
        widget: MaskWidget,
        clearFrame: Boolean = false,
        recordUndo: Boolean = true,
        transform: (MaskWidget) -> MaskWidget
    ) {
        if (recordUndo) pushUndo(widget)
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
        onSetZoom = { z -> applyWidgetEdit(widget, clearFrame = true, recordUndo = false) { it.copy(maskZoom = z.coerceIn(0.5f, 3f)) } },
        onZoomChange = { factor -> applyWidgetEdit(widget, clearFrame = true) { it.copy(maskZoom = (it.maskZoom * factor).coerceIn(0.5f, 3f)) } },
        onZoomReset = { applyWidgetEdit(widget, clearFrame = true) { it.copy(maskZoom = 1f) } },
        onResetScaleMode = { applyWidgetEdit(widget, clearFrame = true) { it.copy(scaleContent = true) } },
        onToggleHelp = { showToolHelp = !showToolHelp },
        onBeginEdit = { pushUndo(widget) },
        onUpdate = { transform -> applyWidgetEdit(widget, clearFrame = false, recordUndo = false, transform = transform) },
        onMoveText = { tx, ty ->
            applyWidgetEdit(widget, clearFrame = false, recordUndo = false) {
                it.copy(overlayTextOffsetX = tx.coerceIn(-0.5f, 0.5f), overlayTextOffsetY = ty.coerceIn(-0.5f, 0.5f))
            }
        },
        onUndo = { undoWidget(widget) },
        canUndo = (undoStacks[widget.id]?.isNotEmpty() == true)
    )

    // 1-minute widget data sync while the mask is open. Uses a broadcast-only nudge
    // (no host stop/start and no view recreation) so widgets never flicker or vanish.
    val autoSyncEnabled = p?.autoSyncEveryMinute ?: false
    LaunchedEffect(autoSyncEnabled, visibleWidgets.map { it.id to it.appWidgetId }) {
        if (!autoSyncEnabled || visibleWidgets.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(60_000L)
            hostManager.notifyWidgetsUpdated(visibleWidgets.map { it.appWidgetId })
        }
    }

    LaunchedEffect(widgets.map { it.id to it.visible }) {
        // Wait for prefs before validating focus selection (initial emission has widgets = empty).
        if (p == null) return@LaunchedEffect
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

    val nudgeTargetX = (if (p?.burnInEnabled == true) horizontalNudgeDp else 0).toFloat()
    val nudgeTargetY = (if (p?.burnInEnabled == true) verticalNudgeDp else 0).toFloat()
    val smoothNudgeX by animateDpAsState(nudgeTargetX.dp, tween(450), label = "burnInX")
    val smoothNudgeY by animateDpAsState(nudgeTargetY.dp, tween(450), label = "burnInY")

    val scrollState = rememberScrollState()
    var restoredScroll by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    // Restore ONCE after prefs emit AND the widget canvas has been measured for target.
    // Keying on (p != null) prevents burn-in/widget edits from re-running restore.
    LaunchedEffect(p != null, focusWidgetId) {
        val pref = p ?: return@LaunchedEffect
        if (restoredScroll) return@LaunchedEffect
        val focus = focusWidgetId?.let { id -> pref.widgets.firstOrNull { it.id == id && it.visible } }
        if (focus != null) {
            // Scroll to the requested widget AND select it (blue frame + corner handles)
            // so the user can tell which widget it is among the others.
            val target = with(density) { (focus.offsetYDp.dp.toPx() - 80.dp.toPx()).roundToInt().coerceAtLeast(0) }
            withTimeoutOrNull(1000L) {
                snapshotFlow { scrollState.maxValue }.first { it >= target }
            }
            scrollState.scrollTo(target.coerceIn(0, scrollState.maxValue))
            selectedId = focus.id
            editMode = true
        } else {
            val target = pref.maskScrollY
            if (target > 0) {
                withTimeoutOrNull(1000L) {
                    snapshotFlow { scrollState.maxValue }.first { it >= target }
                }
            }
            scrollState.scrollTo(target.coerceIn(0, scrollState.maxValue))
        }
        restoredScroll = true
    }
    // Persist scroll position only AFTER initial restore completes so startup never overwrites saved Y with 0.
    // Throttled to at most one DataStore write per 200ms while scrolling (plus a final flush on exit):
    // writing on every scroll frame previously emitted prefs to the still-composed SetupScreen
    // behind the mask, causing its previews to recompose and fight over the shared host view.
    LaunchedEffect(restoredScroll) {
        if (!restoredScroll) return@LaunchedEffect
        var latest = scrollState.value
        try {
            snapshotFlow { scrollState.value }
                .distinctUntilChanged()
                .onEach { latest = it }
                .sample(200L)
                .collect { MaskPrefsRepo.setMaskScrollY(context, it) }
        } finally {
            withContext(NonCancellable) {
                runCatching { MaskPrefsRepo.setMaskScrollY(context, latest) }
            }
        }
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
                                nudgeX = smoothNudgeX.value,
                                nudgeY = smoothNudgeY.value,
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

            }
        }

        // OLED power saver: screen-level black dither mask over the visible viewport only.
        // Kept outside the scrollable canvas (which can be thousands of dp tall) so no
        // oversized shader/layer is drawn over sibling AppWidgetHostViews.
        PixelSkipOverlay(percent = p?.pixelSkipPercent ?: 0)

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
                    nudgeX = smoothNudgeX.value,
                    nudgeY = smoothNudgeY.value,
                    viewportWidthDp = maxWidth.value,
                    viewportHeightDp = maxHeight.value,
                    scrollYDp = with(LocalDensity.current) { scrollState.value.toDp().value },
                    isRefreshing = refreshingWidgetId == selectedWidget.id,
                    actions = actionsFor(selectedWidget),
                    onClose = { selectedId = null; editMode = false }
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
    val onSetZoom: (Float) -> Unit,
    val onZoomChange: (factor: Float) -> Unit,
    val onZoomReset: () -> Unit,
    val onResetScaleMode: () -> Unit,
    val onToggleHelp: () -> Unit,
    val onBeginEdit: () -> Unit,
    val onUpdate: ((MaskWidget) -> MaskWidget) -> Unit,
    val onMoveText: (tx: Float, ty: Float) -> Unit,
    val onUndo: () -> Unit,
    val canUndo: Boolean
)

/** Displayed frame in dp: raw x/y (without burn-in nudge) plus width/height at zoom. */
private fun activeFrame(
    widget: MaskWidget,
    dragFrame: FloatArray?,
    nudgeX: Float,
    nudgeY: Float
): FloatArray {
    val (pw, ph) = widget.displayFrameSize()
    // During an active drag/resize (dragFrame != null) do NOT add burn-in nudge.
    // Nudge is a periodic idle anti-burn-in shift; baking it into drag coordinates
    // makes the frame drift away from the finger and can be persisted on commit.
    val nx = if (dragFrame != null) 0f else nudgeX
    val ny = if (dragFrame != null) 0f else nudgeY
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
                    "PHOTO EDITOR PANEL — Crop / Adjust / Style / Text tabs for the selected widget" to null,
                    "  Drag the '::: Photo editor' bar to move the panel anywhere" to ":::",
                    "  Done — close the panel and lock the widget" to "Done",
                    "CROP — Left/Top/Width/Height sliders + Full, 1:1, 16:9, 4:3 presets" to "Crop",
                    "ADJUST — zoom slider, Frame/Content scale mode" to "Adjust",
                    "STYLE — background & text color swatches" to "Style",
                    "TEXT — caption text, size and color; drag the text on the widget to move it" to "Text",
                    "REFRESH / UNDO / RESET / REMOVE — bottom action row" to null,
                    "CORNER SQUARES — drag any corner to resize the widget frame" to "◻",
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
    nudgeX: Float,
    nudgeY: Float,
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
    val cropW = widget.cropWidth.coerceIn(0.02f, 1f)
    val cropH = widget.cropHeight.coerceIn(0.02f, 1f)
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
            surfacePriority = WidgetHostManager.SURFACE_PRIORITY_MASK,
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

        // Overlay text sits above the gesture layer so it can be dragged independently
        // when selected in edit mode ("move the text like a photo caption").
        // Overlay text sits above the gesture layer, sized to the text itself so only
        // dragging the caption moves the caption (the rest of the widget still moves normally).
        if (widget.overlayText.isNotBlank()) {
            val latestActions by rememberUpdatedState(actions)
            val textOffsetX = widget.overlayTextOffsetX.coerceIn(-0.5f, 0.5f)
            val textOffsetY = widget.overlayTextOffsetY.coerceIn(-0.5f, 0.5f)
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (textOffsetX * frameWidthDp).dp.roundToPx(),
                                (textOffsetY * frameHeightDp).dp.roundToPx()
                            )
                        }
                        .then(
                            if (editMode && selected) {
                                Modifier.pointerInput(widget.id) {
                                    var startX = 0f
                                    var startY = 0f
                                    var accX = 0f
                                    var accY = 0f
                                    detectDragGestures(
                                        onDragStart = {
                                            startX = textOffsetX
                                            startY = textOffsetY
                                            accX = 0f; accY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            accX += with(density) { dragAmount.x.toDp().value }
                                            accY += with(density) { dragAmount.y.toDp().value }
                                            val safeW = frameWidthDp.coerceAtLeast(1f)
                                            val safeH = frameHeightDp.coerceAtLeast(1f)
                                            latestActions.onMoveText(
                                                (startX + accX / safeW).coerceIn(-0.5f, 0.5f),
                                                (startY + accY / safeH).coerceIn(-0.5f, 0.5f)
                                            )
                                        }
                                    )
                                }
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = widget.overlayText,
                        color = Color(widget.overlayTextColorArgb),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = widget.overlayTextSizeSp.coerceIn(8, 96).sp),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

}


/**
 * Corner handles and a movable photo-editor-style panel for the selected widget.
 * Rendered outside the scroll container: the widget frame may bleed past the screen
 * edges, while handles and the panel stay on screen. The panel is draggable so it
 * never has to hide the widget (treat the widget like a photo being edited).
 */
@Composable
private fun BoxScope.MaskSelectionOverlay(
    widget: MaskWidget,
    dragFrame: FloatArray?,
    onDragFrameChange: (FloatArray?) -> Unit,
    nudgeX: Float,
    nudgeY: Float,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    scrollYDp: Float,
    isRefreshing: Boolean,
    actions: MaskWidgetActions,
    onClose: () -> Unit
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
            1 -> { nw = (sw - dx).coerceIn(minW, maxW); nh = (sh - dy).coerceIn(minH, maxH); nx = sx + sw - nw; ny = sy + sh - nh }
            2 -> { nw = (sw + dx).coerceIn(minW, maxW); nh = (sh - dy).coerceIn(minH, maxH); ny = sy + sh - nh }
            3 -> { nw = (sw - dx).coerceIn(minW, maxW); nh = (sh + dy).coerceIn(minH, maxH); nx = sx + sw - nw }
            else -> { nw = (sw + dx).coerceIn(minW, maxW); nh = (sh + dy).coerceIn(minH, maxH) }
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

    // Movable photo-editor panel. Default position is bottom; drag the handle anywhere
    // so the panel never hides the widget being edited.
    val panelW = (viewportWidthDp - 16f).coerceIn(280f, 390f)
    val panelHApprox = 250f
    var panelX by remember(widget.id) { mutableStateOf(((viewportWidthDp - panelW) / 2f).coerceIn(8f, (viewportWidthDp - panelW - 8f).coerceAtLeast(8f))) }
    var panelY by remember(widget.id) { mutableStateOf((viewportHeightDp - panelHApprox - 10f).coerceIn(8f, (viewportHeightDp - 140f).coerceAtLeast(8f))) }
    val clampedX = panelX.coerceIn(4f, (viewportWidthDp - panelW - 4f).coerceAtLeast(4f))
    val clampedY = panelY.coerceIn(4f, (viewportHeightDp - 120f).coerceAtLeast(4f))

    Box(
        modifier = Modifier
            .offset { IntOffset(clampedX.dp.roundToPx(), clampedY.dp.roundToPx()) }
            .width(panelW.dp)
    ) {
        MaskEditorPanel(
            widget = widget,
            zoom = zoom,
            isRefreshing = isRefreshing,
            actions = actions,
            onClose = onClose,
            onDragPanel = { dx, dy ->
                panelX = (panelX + dx).coerceIn(4f, (viewportWidthDp - panelW - 4f).coerceAtLeast(4f))
                panelY = (panelY + dy).coerceIn(4f, (viewportHeightDp - 120f).coerceAtLeast(4f))
            }
        )
    }
}

@Composable
private fun MaskEditorPanel(
    widget: MaskWidget,
    zoom: Float,
    isRefreshing: Boolean,
    actions: MaskWidgetActions,
    onClose: () -> Unit,
    onDragPanel: (dxDp: Float, dyDp: Float) -> Unit
) {
    val density = LocalDensity.current
    var tab by remember(widget.id) { mutableStateOf(0) } // 0 Crop, 1 Adjust, 2 Style, 3 Text
    // Local text field state avoids DataStore round-trip reordering keystrokes while typing.
    var textValue by remember(widget.id) { mutableStateOf(TextFieldValue(widget.overlayText)) }
    var lastCommittedText by remember(widget.id) { mutableStateOf(widget.overlayText) }
    LaunchedEffect(widget.overlayText) {
        if (widget.overlayText != lastCommittedText) {
            textValue = textValue.copy(text = widget.overlayText)
            lastCommittedText = widget.overlayText
        }
    }
    val panelBg = Color(0xE6101620)
    val border = Color(0xFF4A90E2)
    val tabs = listOf("Crop", "Adjust", "Style", "Text")

    @Composable
    fun Chip(label: String, active: Boolean = false, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
        val b = when { danger -> Color(0xFFE53935); active -> Color(0xFF7CFFB2); else -> border }
        val bg = when { danger -> Color(0xCC3A1010); active -> Color(0xFF27405C); else -> Color(0xCC101018) }
        Box(
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).border(1.dp, b, RoundedCornerShape(8.dp))
                .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) { Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1) }
    }

    @Composable
    fun ColorDot(color: Int, selected: Boolean, label: String, onClick: () -> Unit) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp)) {
            Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(12.dp)).background(Color(color))
                .border(if (selected) 2.dp else 1.dp, if (selected) Color(0xFF7CFFB2) else Color(0xFF8899AA), RoundedCornerShape(12.dp)))
            Text(label, color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall, fontSize = 9.sp)
        }
    }

    @Composable
    fun EditorSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String, onBegin: () -> Unit, onChange: (Float) -> Unit) {
        var dragging by remember(label) { mutableStateOf(false) }
        var localValue by remember(label) { mutableFloatStateOf(value.coerceIn(range.start, range.endInclusive)) }
        LaunchedEffect(value, range.start, range.endInclusive) {
            if (!dragging) localValue = value.coerceIn(range.start, range.endInclusive)
        }
        val shown = if (dragging) localValue.coerceIn(range.start, range.endInclusive) else value.coerceIn(range.start, range.endInclusive)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(52.dp))
            Slider(
                value = shown,
                onValueChange = {
                    if (!dragging) { dragging = true; onBegin() }
                    localValue = it
                    onChange(it)
                },
                onValueChangeFinished = {
                    dragging = false
                    localValue = localValue.coerceIn(range.start, range.endInclusive)
                },
                valueRange = range,
                modifier = Modifier.weight(1f).height(32.dp)
            )
            Text(valueText, color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(46.dp))
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = panelBg),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF162233))
                    .pointerInput(widget.id) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDragPanel(with(density) { dragAmount.x.toDp().value }, with(density) { dragAmount.y.toDp().value })
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(":::", color = Color(0xFF7CFFB2), fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Photo editor", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    Text("Drag bar to move panel", color = Color(0xFF9AA7B8), style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
                }
                Chip("Done", active = true, onClick = onClose)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { i, name -> Chip(name, active = tab == i, onClick = { tab = i }) }
            }

            when (tab) {
                0 -> {
                    Text("Crop frame", color = Color(0xFF9AA7B8), style = MaterialTheme.typography.labelSmall)
                    EditorSlider("Left", widget.cropX, 0f..(1f - widget.cropWidth).coerceAtLeast(0f), "${(widget.cropX * 100).roundToInt()}%", actions.onBeginEdit) { v ->
                        actions.onUpdate { it.copy(cropX = v.coerceIn(0f, (1f - it.cropWidth).coerceAtLeast(0f))) } }
                    EditorSlider("Top", widget.cropY, 0f..(1f - widget.cropHeight).coerceAtLeast(0f), "${(widget.cropY * 100).roundToInt()}%", actions.onBeginEdit) { v ->
                        actions.onUpdate { it.copy(cropY = v.coerceIn(0f, (1f - it.cropHeight).coerceAtLeast(0f))) } }
                    EditorSlider("Width", widget.cropWidth, 0.02f..1f, "${(widget.cropWidth * 100).roundToInt()}%", actions.onBeginEdit) { v ->
                        val cw = v.coerceIn(0.02f, 1f)
                        actions.onUpdate {
                            val center = it.cropX + it.cropWidth / 2f
                            it.copy(cropWidth = cw, cropX = (center - cw / 2f).coerceIn(0f, (1f - cw).coerceAtLeast(0f)))
                        } }
                    EditorSlider("Height", widget.cropHeight, 0.02f..1f, "${(widget.cropHeight * 100).roundToInt()}%", actions.onBeginEdit) { v ->
                        val ch = v.coerceIn(0.02f, 1f)
                        actions.onUpdate {
                            val center = it.cropY + it.cropHeight / 2f
                            it.copy(cropHeight = ch, cropY = (center - ch / 2f).coerceIn(0f, (1f - ch).coerceAtLeast(0f)))
                        } }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip("Full") { actions.onUpdate { it.copy(cropX = 0f, cropY = 0f, cropWidth = 1f, cropHeight = 1f) } }
                        Chip("1:1") { actions.onUpdate { val s = minOf(it.cropWidth, it.cropHeight).coerceIn(0.02f, 1f); val cx = (it.cropX + (it.cropWidth - s) / 2f).coerceIn(0f, 1f - s); val cy = (it.cropY + (it.cropHeight - s) / 2f).coerceIn(0f, 1f - s); it.copy(cropX = cx, cropY = cy, cropWidth = s, cropHeight = s) } }
                        Chip("16:9") { actions.onUpdate { var cw = it.cropWidth; var ch = (cw * 9f / 16f); if (ch > 1f) { ch = 1f; cw = (ch * 16f / 9f).coerceAtMost(1f) }; val cx = (it.cropX + (it.cropWidth - cw) / 2f).coerceIn(0f, 1f - cw); val cy = (it.cropY + (it.cropHeight - ch) / 2f).coerceIn(0f, 1f - ch); it.copy(cropX = cx, cropY = cy, cropWidth = cw, cropHeight = ch.coerceAtLeast(0.02f)) } }
                        Chip("4:3") { actions.onUpdate { var cw = it.cropWidth; var ch = (cw * 3f / 4f); if (ch > 1f) { ch = 1f; cw = (ch * 4f / 3f).coerceAtMost(1f) }; val cx = (it.cropX + (it.cropWidth - cw) / 2f).coerceIn(0f, 1f - cw); val cy = (it.cropY + (it.cropHeight - ch) / 2f).coerceIn(0f, 1f - ch); it.copy(cropX = cx, cropY = cy, cropWidth = cw, cropHeight = ch.coerceAtLeast(0.02f)) } }
                    }
                }
                1 -> {
                    Text("Adjust size", color = Color(0xFF9AA7B8), style = MaterialTheme.typography.labelSmall)
                    EditorSlider("Zoom", zoom, 0.5f..3f, "${(zoom * 100).roundToInt()}%", actions.onBeginEdit) { v -> actions.onSetZoom(v) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Chip("Zoom -") { actions.onZoomChange(1f / 1.1f) }
                        Chip("Zoom +") { actions.onZoomChange(1.1f) }
                        Chip("Reset zoom", active = kotlin.math.abs(zoom - 1f) < 0.01f, onClick = actions.onZoomReset)
                    }
                    Text("Scale mode", color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip("Frame only", active = !widget.scaleContent) { if (widget.scaleContent) actions.onToggleScaleContent() }
                        Chip("Scale content", active = widget.scaleContent) { if (!widget.scaleContent) actions.onToggleScaleContent() }
                    }
                }
                2 -> {
                    Text("Background", color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Chip("Original", active = widget.backgroundColorArgb == null && widget.backgroundMode == 0) { actions.onUpdate { it.copy(backgroundMode = 0, backgroundColorArgb = null) } }
                        ColorDot(0x00000000, selected = widget.backgroundColorArgb == 0, label = "Clear") { actions.onUpdate { it.copy(backgroundColorArgb = 0) } }
                        ColorDot(0xFF000000.toInt(), selected = widget.backgroundColorArgb == 0xFF000000.toInt(), label = "Black") { actions.onUpdate { it.copy(backgroundColorArgb = 0xFF000000.toInt(), backgroundMode = 2) } }
                        ColorDot(0xFFFFFFFF.toInt(), selected = widget.backgroundColorArgb == 0xFFFFFFFF.toInt(), label = "White") { actions.onUpdate { it.copy(backgroundColorArgb = 0xFFFFFFFF.toInt()) } }
                        ColorDot(0xFF1A1A1A.toInt(), selected = widget.backgroundColorArgb == 0xFF1A1A1A.toInt(), label = "Dark") { actions.onUpdate { it.copy(backgroundColorArgb = 0xFF1A1A1A.toInt()) } }
                    }
                    Text("Text / icon tint", color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Chip("Original", active = widget.textColorArgb == null && !widget.forceWhiteText) { actions.onUpdate { it.copy(textColorArgb = null, forceWhiteText = false) } }
                        ColorDot(0xFFFFFFFF.toInt(), selected = widget.textColorArgb == 0xFFFFFFFF.toInt(), label = "White") { actions.onUpdate { it.copy(textColorArgb = 0xFFFFFFFF.toInt(), forceWhiteText = true) } }
                        ColorDot(0xFF000000.toInt(), selected = widget.textColorArgb == 0xFF000000.toInt(), label = "Black") { actions.onUpdate { it.copy(textColorArgb = 0xFF000000.toInt(), forceWhiteText = false) } }
                        ColorDot(0xFF00E5FF.toInt(), selected = widget.textColorArgb == 0xFF00E5FF.toInt(), label = "Cyan") { actions.onUpdate { it.copy(textColorArgb = 0xFF00E5FF.toInt(), forceWhiteText = false) } }
                        ColorDot(0xFF7CFFB2.toInt(), selected = widget.textColorArgb == 0xFF7CFFB2.toInt(), label = "Green") { actions.onUpdate { it.copy(textColorArgb = 0xFF7CFFB2.toInt(), forceWhiteText = false) } }
                    }
                }
                3 -> {
                    Text("Overlay text (drag text on widget to move)", color = Color(0xFF9AA7B8), style = MaterialTheme.typography.labelSmall)
                    OutlinedTextField(
                        value = textValue,
                        onValueChange = { v ->
                            val next = v.text.take(60)
                            textValue = v.copy(text = next)
                            lastCommittedText = next
                            actions.onUpdate { it.copy(overlayText = next) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Type text...") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Chip("A-") { actions.onUpdate { it.copy(overlayTextSizeSp = (it.overlayTextSizeSp - 2).coerceIn(8, 96)) } }
                        Text("${widget.overlayTextSizeSp}sp", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        Chip("A+") { actions.onUpdate { it.copy(overlayTextSizeSp = (it.overlayTextSizeSp + 2).coerceIn(8, 96)) } }
                        Chip("Center") { actions.onUpdate { it.copy(overlayTextOffsetX = 0f, overlayTextOffsetY = 0f) } }
                        Chip("Clear", danger = widget.overlayText.isNotBlank()) { textValue = TextFieldValue(""); lastCommittedText = ""; actions.onUpdate { it.copy(overlayText = "") } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Color", color = Color(0xFFBFD7FF), style = MaterialTheme.typography.labelSmall)
                        ColorDot(0xFFFFFFFF.toInt(), selected = widget.overlayTextColorArgb == 0xFFFFFFFF.toInt(), label = "White") { actions.onUpdate { it.copy(overlayTextColorArgb = 0xFFFFFFFF.toInt()) } }
                        ColorDot(0xFF000000.toInt(), selected = widget.overlayTextColorArgb == 0xFF000000.toInt(), label = "Black") { actions.onUpdate { it.copy(overlayTextColorArgb = 0xFF000000.toInt()) } }
                        ColorDot(0xFF7CFFB2.toInt(), selected = widget.overlayTextColorArgb == 0xFF7CFFB2.toInt(), label = "Green") { actions.onUpdate { it.copy(overlayTextColorArgb = 0xFF7CFFB2.toInt()) } }
                        ColorDot(0xFF00E5FF.toInt(), selected = widget.overlayTextColorArgb == 0xFF00E5FF.toInt(), label = "Cyan") { actions.onUpdate { it.copy(overlayTextColorArgb = 0xFF00E5FF.toInt()) } }
                    }
                }
            }


            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip("Undo", enabled = actions.canUndo, onClick = actions.onUndo)
                Chip("Reset") { actions.onUpdate { w -> w.copy(cropX=0f,cropY=0f,cropWidth=1f,cropHeight=1f,maskZoom=1f,scaleContent=true,backgroundMode=0,backgroundColorArgb=null,textColorArgb=null,forceWhiteText=false,overlayText="",overlayTextColorArgb=0xFFFFFFFF.toInt(),overlayTextSizeSp=20,overlayTextOffsetX=0f,overlayTextOffsetY=0f,previewZoom=1f,previewPanX=0f,previewPanY=0f) } }
                Spacer(Modifier.weight(1f))
                Chip("Help", onClick = actions.onToggleHelp)
                if (isRefreshing) { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) } else { Chip("Refresh", onClick = actions.onRefresh) }
                Chip("Remove", danger = true, onClick = actions.onRemove)
            }
        }
    }
}
