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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlignHorizontalCenter
import androidx.compose.material.icons.filled.AlignVerticalCenter
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BorderLeft
import androidx.compose.material.icons.filled.BorderTop
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Crop169
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.CropLandscape
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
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
import com.oled.widgetmask.widget.WidgetTransform
import com.oled.widgetmask.widget.computeCropWindowDp
import com.oled.widgetmask.widget.computeCropWindowNorm
import com.oled.widgetmask.widget.computeWidgetTransform
import com.oled.widgetmask.widget.displayFrameBounds
import com.oled.widgetmask.widget.displayFrameSize
import com.oled.widgetmask.widget.fixedTopStartSize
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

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


    val widgets = p?.widgets.orEmpty()
    val visibleWidgets = remember(widgets) { widgets.filter { it.visible } }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var editMode by remember { mutableStateOf(false) }
    var showToolHelp by remember { mutableStateOf(false) }
    var pendingRemoveId by remember { mutableStateOf<Long?>(null) }
    // Window crop tool: cropDraft = normalized [x, y, w, h] window on the CANVAS frame.
    // cropPanDraft = [panX, panY] of the widget inside the canvas (canvas dp). Drafts are
    // local-only until Apply, so Cancel restores exact pre-crop pixels with zero writes.
    var cropToolActive by remember { mutableStateOf(false) }
    var cropDraft by remember { mutableStateOf<FloatArray?>(null) }
    var cropPanDraft by remember { mutableStateOf<FloatArray?>(null) }
    var cropSnapshot by remember { mutableStateOf<FloatArray?>(null) }
    var cropStartZoom by remember { mutableStateOf(1f) }
    var cropMoveCanvas by remember { mutableStateOf(false) }

    LaunchedEffect(editMode) { if (!editMode) showToolHelp = false }
    LaunchedEffect(selectedId, editMode) {
        if (!editMode || selectedId == null) {
            cropToolActive = false
            cropDraft = null
            cropPanDraft = null
            cropSnapshot = null
        }
    }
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
    // Tracks which widgets have an active touch drag/resize so stale DataStore emissions
    // never wipe dragFrames mid-gesture.
    val activeDragIds = remember { mutableStateMapOf<Long, Boolean>() }
    // Clear a pending drag frame once prefs have caught up (prevents jump-back on release).
    LaunchedEffect(widgets, dragFrames.size, activeDragIds.size) {
        val toClear = dragFrames.keys.filter { id ->
            if (activeDragIds[id] == true) return@filter false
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

    val undoStacks = MaskUndoStore.stacks

    fun pushUndo(widget: MaskWidget) {
        val stack = undoStacks.getOrPut(widget.id) { mutableStateListOf() }
        stack.add(widget)
        while (stack.size > 40) stack.removeAt(0)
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

    // Interactive window crop (normalized [x, y, w, h] on canvas frame + widget pan in dp).
    fun clearCropState() {
        cropToolActive = false
        cropDraft = null
        cropPanDraft = null
        cropSnapshot = null
    }
    fun startCropDraft(w: MaskWidget) {
        val df = dragFrames[w.id]
        val fw = df?.getOrNull(2) ?: w.displayFrameSize().first
        val fh = df?.getOrNull(3) ?: w.displayFrameSize().second
        val (bw, bh) = hostManager.nativeSize(hostManager.getInfo(w.appWidgetId))
        val win = computeCropWindowNorm(w, fw, fh, bw.toFloat(), bh.toFloat())
        val px = w.contentOffsetXDp
        val py = w.contentOffsetYDp
        cropDraft = win.copyOf()
        cropPanDraft = floatArrayOf(px, py)
        cropSnapshot = floatArrayOf(win[0], win[1], win[2], win[3], px, py)
        cropStartZoom = w.maskZoom
        cropMoveCanvas = false
        cropToolActive = true
    }
    fun isCropDraftEdited(d: FloatArray?, p: FloatArray?): Boolean {
        val s = cropSnapshot ?: return false
        if (d == null || d.size < 4) return false
        val px = p?.getOrNull(0) ?: 0f
        val py = p?.getOrNull(1) ?: 0f
        return abs(d[0] - s[0]) > 0.0005f ||
            abs(d[1] - s[1]) > 0.0005f ||
            abs(d[2] - s[2]) > 0.0005f ||
            abs(d[3] - s[3]) > 0.0005f ||
            abs(px - s[4]) > 0.5f ||
            abs(py - s[5]) > 0.5f
    }
    fun commitCropDraft(w: MaskWidget) {
        val d = cropDraft
        val p = cropPanDraft
        if (d != null) {
            val df = dragFrames[w.id]
            val fw = df?.getOrNull(2) ?: w.displayFrameSize().first
            val fh = df?.getOrNull(3) ?: w.displayFrameSize().second
            val (bw, bh) = hostManager.nativeSize(hostManager.getInfo(w.appWidgetId))
            val win = computeCropWindowNorm(w, fw, fh, bw.toFloat(), bh.toFloat(), d)
            val px = (p?.getOrNull(0) ?: w.contentOffsetXDp).coerceIn(-2000f, 2000f)
            val py = (p?.getOrNull(1) ?: w.contentOffsetYDp).coerceIn(-2000f, 2000f)
            applyWidgetEdit(w) {
                it.copy(
                    cropModel = 2,
                    cropWinX = win[0],
                    cropWinY = win[1],
                    cropWinW = win[2],
                    cropWinH = win[3],
                    cropX = 0f,
                    cropY = 0f,
                    cropWidth = 1f,
                    cropHeight = 1f,
                    contentOffsetXDp = px,
                    contentOffsetYDp = py
                )
            }
        }
        clearCropState()
    }
    fun discardCropDraft(w: MaskWidget?, revertZoom: Boolean = false) {
        if (revertZoom && w != null && abs(w.maskZoom - cropStartZoom) > 0.001f) {
            applyWidgetEdit(w, clearFrame = true, recordUndo = false) { it.copy(maskZoom = cropStartZoom) }
        }
        clearCropState()
    }

    BackHandler {
        if (cropToolActive) {
            discardCropDraft(visibleWidgets.firstOrNull { it.id == selectedId }, revertZoom = true)
        } else {
            exitMask()
        }
    }

    fun actionsFor(widget: MaskWidget): MaskWidgetActions = MaskWidgetActions(
        onMove = { nx, ny ->
            // Commit absolute target position, not a delta: a stale dragFrame or in-flight
            // prefs write could otherwise double-apply the move and snap the frame back.
            if (!nx.isFinite() || !ny.isFinite()) return@MaskWidgetActions
            val px = nx.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
            val py = ny.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
            val curFrame = dragFrames[widget.id]
            val fw = curFrame?.get(2) ?: widget.displayFrameSize().first
            val fh = curFrame?.get(3) ?: widget.displayFrameSize().second
            dragFrames[widget.id] = floatArrayOf(px, py, fw, fh)
            pushUndo(widget)
            scope.launch {
                MaskPrefsRepo.updateWidget(context, widget.id) {
                    it.copy(offsetXDp = px, offsetYDp = py)
                }
                // Do NOT clear on a timer: if prefs emission is slow, clearing causes a snap-back.
                // LaunchedEffect(widgets, dragFrames.size, activeDragIds.size) clears when persisted values match.
            }
        },
        onResize = { nx, ny, nw, nh, _ ->
            // Canvas frame size is controlled ONLY by widthDp/heightDp (maskZoom scales the
            // widget inside the canvas, never the frame).
            if (!nx.isFinite() || !ny.isFinite() || !nw.isFinite() || !nh.isFinite()) {
                return@MaskWidgetActions
            }
            val bounds = displayFrameBounds()
            val px = nx.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
            val py = ny.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
            val sw = nw.coerceIn(bounds[0], bounds[1]).roundToInt().coerceIn(80, 1200)
            val sh = nh.coerceIn(bounds[2], bounds[3]).roundToInt().coerceIn(60, 1200)
            dragFrames[widget.id] = floatArrayOf(px, py, sw.toFloat(), sh.toFloat())
            pushUndo(widget)
            scope.launch {
                MaskPrefsRepo.updateWidget(context, widget.id) {
                    it.copy(widthDp = sw, heightDp = sh, offsetXDp = px, offsetYDp = py)
                }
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
                                        val sw = visibleWidgets.firstOrNull { it.id == selectedId }
                                        if (cropToolActive && sw != null && isCropDraftEdited(cropDraft, cropPanDraft)) {
                                            commitCropDraft(sw)
                                        } else {
                                            discardCropDraft(sw)
                                        }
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
                                onDragActiveChange = { active ->
                                    if (active) activeDragIds[widget.id] = true
                                    else activeDragIds.remove(widget.id)
                                },
                                onSelect = {
                                    selectedId = widget.id
                                    editMode = true
                                },
                                onExitMask = exitMask,
                                refreshNonce = refreshNonces[widget.id] ?: 0,
                                cropPreview = cropToolActive && widget.id == selectedId,
                                cropDraft = if (cropToolActive && widget.id == selectedId) cropDraft else null,
                                cropPanDraft = if (cropToolActive && widget.id == selectedId) cropPanDraft else null,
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
            val selectedInfo = remember(selectedWidget.appWidgetId) { hostManager.getInfo(selectedWidget.appWidgetId) }
            val (contentW, contentH) = hostManager.nativeSize(selectedInfo)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                MaskSelectionOverlay(
                    widget = selectedWidget,
                    dragFrame = dragFrames[selectedWidget.id],
                    onDragFrameChange = { frame ->
                        if (frame == null) dragFrames.remove(selectedWidget.id)
                        else dragFrames[selectedWidget.id] = frame
                    },
                    onDragActiveChange = { active ->
                        if (active) activeDragIds[selectedWidget.id] = true
                        else activeDragIds.remove(selectedWidget.id)
                    },
                    nudgeX = smoothNudgeX.value,
                    nudgeY = smoothNudgeY.value,
                    viewportWidthDp = maxWidth.value,
                    viewportHeightDp = maxHeight.value,
                    scrollYDp = with(LocalDensity.current) { scrollState.value.toDp().value },
                    isRefreshing = refreshingWidgetId == selectedWidget.id,
                    actions = actionsFor(selectedWidget),
                    contentSize = contentW.toFloat() to contentH.toFloat(),
                    cropActive = cropToolActive,
                    cropDraft = cropDraft,
                    cropDirty = isCropDraftEdited(cropDraft, cropPanDraft),
                    cropPanDraft = cropPanDraft,
                    onCropPanChange = { px, py -> cropPanDraft = floatArrayOf(px, py) },
                    cropMoveCanvas = cropMoveCanvas,
                    onCropMoveCanvasChange = { cropMoveCanvas = it },
                    onStartCrop = { startCropDraft(selectedWidget) },
                    onCropDraftChange = { cropDraft = it },
                    onApplyCrop = { commitCropDraft(selectedWidget) },
                    onDiscardCrop = { discardCropDraft(selectedWidget, revertZoom = true) },
                    onClose = {
                        if (cropToolActive && isCropDraftEdited(cropDraft, cropPanDraft)) commitCropDraft(selectedWidget)
                        else discardCropDraft(selectedWidget, revertZoom = false)
                        selectedId = null
                        editMode = false
                    }
                )
            }
        }
        if (showToolHelp) MaskToolLegend(onDismiss = { showToolHelp = false })
    }
}

/**
 * In-memory undo history that survives recomposition/navigation within the app process
 * (e.g. Done -> reopen card) but is cleared when the app process dies.
 */
private object MaskUndoStore {
    val stacks = mutableStateMapOf<Long, SnapshotStateList<MaskWidget>>()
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
    val cyan = Color(0xFF00E5FF)
    val accent = Color(0xFF4A90E2)
    val green = Color(0xFF7CFFB2)
    val amber = Color(0xFFFFC107)
    val subtle = Color(0xFF9AA7B8)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.86f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .clickable { }
                .border(1.dp, accent, RoundedCornerShape(18.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0A1018)),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cyan.copy(alpha = 0.14f))
                            .border(1.dp, cyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.HelpOutline, contentDescription = null, tint = cyan, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("MASK EDITOR GUIDE", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text("Tap outside anywhere to close", style = MaterialTheme.typography.labelSmall, color = subtle)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = subtle, modifier = Modifier.size(18.dp))
                    }
                }

                data class GuideItem(val icon: ImageVector, val tint: Color, val title: String, val desc: String)
                val sections = listOf(
                    "Panel & Gestures" to listOf(
                        GuideItem(Icons.Filled.DragIndicator, accent, "Move panel", "Drag the top header bar to place the editor panel anywhere on screen."),
                        GuideItem(Icons.Filled.KeyboardArrowDown, accent, "Collapse / Expand", "Tap the arrow in the header to fold the panel and inspect the widget."),
                        GuideItem(Icons.Filled.Check, green, "Done & Exit", "Tap Done or empty space to lock. Double-tap empty space or press Back to exit.")
                    ),
                    "Canvas Frame" to listOf(
                        GuideItem(Icons.Filled.DragIndicator, accent, "Move canvas bar", "Drag the blue MOVE CANVAS pill above the top edge to move the frame anywhere."),
                        GuideItem(Icons.Filled.CropFree, accent, "Resize frame", "Drag any blue corner bracket (outside Crop tab) to resize the canvas frame."),
                        GuideItem(Icons.Filled.OpenWith, green, "Move widget inside", "While the canvas is selected (in any tab), drag inside to reposition the widget inside the frame.")
                    ),
                    "Crop Window" to listOf(
                        GuideItem(Icons.Filled.Crop, cyan, "Hide-only crop", "Cyan window hides outside pixels without zooming. Presets snap to Full, 1:1, 16:9, or 4:3."),
                        GuideItem(Icons.Filled.AspectRatio, cyan, "4 corner knobs", "Drag any of the 4 glowing corner knobs to resize freely. Drag the cyan edge to move the window."),
                        GuideItem(Icons.Filled.CenterFocusStrong, cyan, "Center & Apply", "Use Center widget to reset pan. Apply saves the exact selected area; Cancel reverts.")
                    ),
                    "Transform, Look & Text" to listOf(
                        GuideItem(Icons.Filled.ZoomIn, green, "Transform tab", "Zoom widget inside the canvas, switch Frame/Content scale, rotate, flip H/V, or nudge."),
                        GuideItem(Icons.Filled.Palette, amber, "Look & color picker", "Set opacity, corner radius, background, and tint. Tap Pick for full RGBA & hex color picker."),
                        GuideItem(Icons.Filled.TextFields, amber, "Text tab", "Add a draggable caption with size slider, center/clear buttons, and full color picker.")
                    ),
                    "Bottom Toolbar" to listOf(
                        GuideItem(Icons.Filled.Undo, cyan, "Undo history", "Restores previous edits even after tapping Done and reselecting (kept until app closes)."),
                        GuideItem(Icons.Filled.RestartAlt, amber, "Reset", "Returns crop, position, zoom, colors, opacity, rotation, and caption to defaults."),
                        GuideItem(Icons.Filled.Refresh, green, "Refresh", "Forces the widget to reload fresh data from its source app."),
                        GuideItem(Icons.Filled.DeleteOutline, Color(0xFFFF5252), "Remove", "Deletes this widget from the mask (asks for confirmation first).")
                    )
                )

                sections.forEach { (heading, items) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0E1622))
                            .border(1.dp, Color(0xFF21344B), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = heading.uppercase(),
                            color = accent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(item.tint.copy(alpha = 0.14f))
                                        .border(1.dp, item.tint.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(item.icon, contentDescription = null, tint = item.tint, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    Text(item.desc, color = Color(0xFFB4C4D8), style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
                                }
                            }
                        }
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
    onDragActiveChange: (Boolean) -> Unit,
    onSelect: () -> Unit,
    onExitMask: () -> Unit,
    refreshNonce: Int = 0,
    cropPreview: Boolean = false,
    cropDraft: FloatArray? = null,
    cropPanDraft: FloatArray? = null,
    actions: MaskWidgetActions
) {
    val density = LocalDensity.current
    val pxPerDp = density.density
    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
    // One cached host view per appWidgetId at the provider's native size, shared with
    // every preview. Placement/zoom/pan inside canvas + window clipping via shared math.
    val (baseWidth, baseHeight) = hostManager.nativeSize(info)
    val hostView = remember(widget.appWidgetId, info, refreshNonce) {
        info?.let { hostManager.getHostView(it, widget.appWidgetId) }
    }

    val frame = activeFrame(widget, dragFrame, nudgeX, nudgeY)
    val xDp = frame[0]
    val yDp = frame[1]
    val frameWidthDp = frame[2]
    val frameHeightDp = frame[3]
    val winNorm = computeCropWindowNorm(
        widget, frameWidthDp, frameHeightDp, baseWidth.toFloat(), baseHeight.toFloat(),
        if (cropPreview) cropDraft else null
    )
    val winLeftDp = winNorm[0] * frameWidthDp
    val winTopDp = winNorm[1] * frameHeightDp
    val winWDp = (winNorm[2] * frameWidthDp).coerceAtLeast(1f)
    val winHDp = (winNorm[3] * frameHeightDp).coerceAtLeast(1f)
    var livePanX by remember(widget.id) { mutableStateOf<Float?>(null) }
    var livePanY by remember(widget.id) { mutableStateOf<Float?>(null) }
    var draggingPan by remember(widget.id) { mutableStateOf(false) }
    LaunchedEffect(widget.contentOffsetXDp, widget.contentOffsetYDp, draggingPan) {
        if (!draggingPan) {
            livePanX = null
            livePanY = null
        }
    }
    val panX = if (cropPreview) (cropPanDraft?.getOrNull(0) ?: widget.contentOffsetXDp) else (livePanX ?: widget.contentOffsetXDp)
    val panY = if (cropPreview) (cropPanDraft?.getOrNull(1) ?: widget.contentOffsetYDp) else (livePanY ?: widget.contentOffsetYDp)
    val transform = computeWidgetTransform(
        baseW = baseWidth.toFloat(),
        baseH = baseHeight.toFloat(),
        frameW = frameWidthDp,
        frameH = frameHeightDp,
        scaleContent = widget.scaleContent,
        maskZoom = widget.maskZoom,
        panXDp = panX,
        panYDp = panY
    )

    if (hostView == null) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(xDp.dp.roundToPx(), yDp.dp.roundToPx()) }
                .size(frameWidthDp.dp, frameHeightDp.dp)
                .background(Color.Black)
        )
        return
    }

    // Outer frame = the user-controlled canvas on the mask. Inside it, a window-sized
    // clipped container hides all widget pixels outside the crop window (no zoom-to-fit).
    // During crop editing we clip to the full frame and dim outside in CropWindowOverlay,
    // so Apply only removes the dimming and never moves/scales a single visible pixel.
    val clipLeft = if (cropPreview) 0f else winLeftDp
    val clipTop = if (cropPreview) 0f else winTopDp
    val clipW = if (cropPreview) frameWidthDp else winWDp
    val clipH = if (cropPreview) frameHeightDp else winHDp
    val widgetLeftInClip = transform.translationXDp - clipLeft
    val widgetTopInClip = transform.translationYDp - clipTop
    val radiusDp = widget.cornerRadiusDp.coerceIn(0f, 48f)
    val rotDeg = widget.rotationDeg.coerceIn(-180f, 180f)
    val latestWidget by rememberUpdatedState(widget)
    val latestDragFrame by rememberUpdatedState(dragFrame)
    val latestFrameW by rememberUpdatedState(frameWidthDp)
    val latestFrameH by rememberUpdatedState(frameHeightDp)
    val latestRotDeg by rememberUpdatedState(rotDeg)
    val latestOnDragFrameChange by rememberUpdatedState(onDragFrameChange)
    val latestOnDragActiveChange by rememberUpdatedState(onDragActiveChange)
    val latestActions by rememberUpdatedState(actions)
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset { IntOffset(xDp.dp.roundToPx(), yDp.dp.roundToPx()) }
            .size(frameWidthDp.dp, frameHeightDp.dp)
            .graphicsLayer {
                alpha = widget.opacity.coerceIn(0.1f, 1f)
                rotationZ = rotDeg
            }
            .then(
                if (radiusDp > 0f) Modifier.clip(RoundedCornerShape(radiusDp.dp))
                else Modifier.clipToBounds()
            ),
        contentAlignment = Alignment.TopStart
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(clipLeft.dp.roundToPx(), clipTop.dp.roundToPx()) }
                .size(clipW.dp, clipH.dp)
                .clipToBounds(),
            contentAlignment = Alignment.TopStart
        ) {
            WidgetHostSurface(
                hostManager = hostManager,
                hostView = hostView,
                surfacePriority = WidgetHostManager.SURFACE_PRIORITY_MASK,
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

        if (cropPreview) {
            // CropWindowOverlay (viewport level, unclipped) owns all touches in crop mode.
        } else if (editMode) {
            if (selected) {
                // While the canvas is selected (in ANY editor tab: Crop, Transform, Look, Text),
                // dragging inside the frame repositions the widget INSIDE the canvas.
                // To move the outer canvas frame, drag the blue MOVE CANVAS pill above the top edge.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(widget.id) {
                            var startPanX = 0f
                            var startPanY = 0f
                            var accDx = 0f
                            var accDy = 0f
                            var cosR = 1f
                            var sinR = 0f
                            detectDragGestures(
                                onDragStart = {
                                    val w = latestWidget
                                    val rad = Math.toRadians(latestRotDeg.toDouble())
                                    cosR = cos(rad).toFloat()
                                    sinR = sin(rad).toFloat()
                                    startPanX = livePanX ?: w.contentOffsetXDp
                                    startPanY = livePanY ?: w.contentOffsetYDp
                                    accDx = 0f; accDy = 0f
                                    draggingPan = true
                                    latestActions.onBeginEdit()
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val dxScreen = with(density) { dragAmount.x.toDp().value }
                                    val dyScreen = with(density) { dragAmount.y.toDp().value }
                                    if (!dxScreen.isFinite() || !dyScreen.isFinite()) return@detectDragGestures
                                    // Convert screen drag delta to canvas-local unrotated coordinates.
                                    accDx += dxScreen * cosR + dyScreen * sinR
                                    accDy += -dxScreen * sinR + dyScreen * cosR
                                    livePanX = (startPanX + accDx).coerceIn(-2000f, 2000f)
                                    livePanY = (startPanY + accDy).coerceIn(-2000f, 2000f)
                                },
                                onDragEnd = {
                                    draggingPan = false
                                    if (accDx != 0f || accDy != 0f) {
                                        val npx = (startPanX + accDx).coerceIn(-2000f, 2000f)
                                        val npy = (startPanY + accDy).coerceIn(-2000f, 2000f)
                                        livePanX = npx
                                        livePanY = npy
                                        latestActions.onUpdate { it.copy(contentOffsetXDp = npx, contentOffsetYDp = npy) }
                                    } else {
                                        livePanX = null
                                        livePanY = null
                                    }
                                },
                                onDragCancel = {
                                    draggingPan = false
                                    livePanX = null
                                    livePanY = null
                                }
                            )
                        }
                )
            } else {
                // In edit mode, dragging any widget's frame moves its canvas immediately
                // (and selects it); a tap selects without moving.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(widget.id) {
                            detectTapGestures(
                                onTap = { onSelect() },
                                onDoubleTap = { onExitMask() }
                            )
                        }
                        .pointerInput(widget.id) {
                            var start: FloatArray? = null
                            var accDx = 0f
                            var accDy = 0f
                            var cosR = 1f
                            var sinR = 0f
                            detectDragGestures(
                                onDragStart = {
                                    val w = latestWidget
                                    val df = latestDragFrame
                                    val rad = Math.toRadians(latestRotDeg.toDouble())
                                    cosR = cos(rad).toFloat()
                                    sinR = sin(rad).toFloat()
                                    start = floatArrayOf(
                                        df?.get(0) ?: w.offsetXDp,
                                        df?.get(1) ?: w.offsetYDp,
                                        df?.get(2) ?: latestFrameW,
                                        df?.get(3) ?: latestFrameH
                                    )
                                    accDx = 0f; accDy = 0f
                                    latestOnDragActiveChange(true)
                                    latestOnDragFrameChange(start)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val s = start ?: return@detectDragGestures
                                    val lx = with(density) { dragAmount.x.toDp().value }
                                    val ly = with(density) { dragAmount.y.toDp().value }
                                    if (!lx.isFinite() || !ly.isFinite()) return@detectDragGestures
                                    accDx += lx * cosR - ly * sinR
                                    accDy += lx * sinR + ly * cosR
                                    val nx = (s[0] + accDx).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                    val ny = (s[1] + accDy).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                    latestOnDragFrameChange(floatArrayOf(nx, ny, s[2], s[3]))
                                },
                                onDragEnd = {
                                    val s = start
                                    latestOnDragActiveChange(false)
                                    if (s != null && (accDx != 0f || accDy != 0f)) {
                                        val nx = (s[0] + accDx).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                        val ny = (s[1] + accDy).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                        latestActions.onMove(nx, ny)
                                    } else {
                                        latestOnDragFrameChange(null)
                                        onSelect()
                                    }
                                    start = null
                                },
                                onDragCancel = {
                                    latestOnDragActiveChange(false)
                                    latestOnDragFrameChange(null)
                                    start = null
                                }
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
 * Viewport-level crop overlay (NOT inside the canvas clipToBounds or rotation layer for
 * touch). Draws the cyan crop window + dim outside + overlap-safe corner brackets, and
 * handles all crop gestures in one multi-touch controller:
 * - Drag widget / outside window: pan widget inside canvas (Move target = Widget).
 * - Drag cyan edge: move crop window. Drag corners: resize window (pins opposite corner, down to ~14dp).
 * - Two-finger drag anywhere: pan widget inside canvas from any finger position.
 * - Move target = Canvas: single-finger drag moves the outer canvas frame on the mask.
 */
@Composable
private fun CropWindowOverlay(
    widget: MaskWidget,
    canvasX: Float,
    canvasY: Float,
    canvasW: Float,
    canvasH: Float,
    dragFrame: FloatArray?,
    nudgeX: Float,
    nudgeY: Float,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    contentW: Float,
    contentH: Float,
    draft: FloatArray?,
    onDraftChange: (FloatArray) -> Unit,
    panDraft: FloatArray?,
    onPanChange: (Float, Float) -> Unit,
    moveCanvasMode: Boolean,
    onDragFrameChange: (FloatArray?) -> Unit,
    onDragActiveChange: (Boolean) -> Unit,
    actions: MaskWidgetActions
) {
    val density = LocalDensity.current
    val pxPerDp = density.density
    val rotDeg = widget.rotationDeg.coerceIn(-180f, 180f)
    val rad = Math.toRadians(rotDeg.toDouble())
    val cosR = cos(rad).toFloat()
    val sinR = sin(rad).toFloat()

    val winNorm = computeCropWindowNorm(widget, canvasW, canvasH, contentW, contentH, draft)
    val winXdp = winNorm[0] * canvasW
    val winYdp = winNorm[1] * canvasH
    val winWdp = winNorm[2] * canvasW
    val winHdp = winNorm[3] * canvasH

    val latestDraft by rememberUpdatedState(draft)
    val latestPan by rememberUpdatedState(panDraft)
    val latestMoveCanvas by rememberUpdatedState(moveCanvasMode)
    val latestWidget by rememberUpdatedState(widget)
    val latestDragFrame by rememberUpdatedState(dragFrame)
    val latestOnDraftChange by rememberUpdatedState(onDraftChange)
    val latestOnPanChange by rememberUpdatedState(onPanChange)
    val latestOnDragFrameChange by rememberUpdatedState(onDragFrameChange)
    val latestOnDragActiveChange by rememberUpdatedState(onDragActiveChange)
    val latestActions by rememberUpdatedState(actions)

    val cyan = Color(0xFF00E5FF)
    val activeGreen = Color(0xFF7CFFB2)

    // Touch controller covers the whole viewport; drawing is separate so draw order and
    // hit priority never compete with 44dp handle boxes overlapping each other.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(widget.id, canvasW, canvasH, rotDeg) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val startVx = down.position.x / pxPerDp
                    val startVy = down.position.y / pxPerDp
                    // Viewport -> unrotated canvas-local coordinates around canvas center.
                    val frameCx = canvasX + canvasW / 2f
                    val frameCy = canvasY + canvasH / 2f
                    val ddx = startVx - frameCx
                    val ddy = startVy - frameCy
                    val u = canvasW / 2f + ddx * cosR + ddy * sinR
                    val v = canvasH / 2f - ddx * sinR + ddy * cosR

                    val initNorm = computeCropWindowNorm(latestWidget, canvasW, canvasH, contentW, contentH, latestDraft)
                    var curWin = floatArrayOf(initNorm[0] * canvasW, initNorm[1] * canvasH, initNorm[2] * canvasW, initNorm[3] * canvasH)
                    var curPanX = latestPan?.getOrNull(0) ?: latestWidget.contentOffsetXDp
                    var curPanY = latestPan?.getOrNull(1) ?: latestWidget.contentOffsetYDp
                    val minW = minOf(14f, canvasW * 0.5f).coerceAtLeast(4f)
                    val minH = minOf(14f, canvasH * 0.5f).coerceAtLeast(4f)
                    val band = minOf(20f, curWin[2] * 0.35f, curWin[3] * 0.35f).coerceAtLeast(6f)

                    fun hitMode(): Int {
                        val wl = curWin[0]; val wt = curWin[1]
                        val wr = wl + curWin[2]; val wb = wt + curWin[3]
                        val corners = listOf(Offset(wl, wt), Offset(wr, wt), Offset(wl, wb), Offset(wr, wb))
                        var best = 0
                        var bestD = Float.MAX_VALUE
                        for (i in 0 until 4) {
                            val cxp = corners[i].x - u
                            val cyp = corners[i].y - v
                            val d = cxp * cxp + cyp * cyp
                            if (d < bestD) { bestD = d; best = i }
                        }
                        if (bestD <= 52f * 52f) return 2 + best
                        val wl0 = curWin[0]; val wt0 = curWin[1]
                        val wr0 = wl0 + curWin[2]; val wb0 = wt0 + curWin[3]
                        val inOuter = u >= wl0 - band && u <= wr0 + band && v >= wt0 - band && v <= wb0 + band
                        val onEdge = inOuter && (u <= wl0 + band || u >= wr0 - band || v <= wt0 + band || v >= wb0 - band)
                        if (onEdge) return 1
                        return if (latestMoveCanvas) 6 else 0
                    }

                    var mode = hitMode()
                    var panAccX = 0f
                    var panAccY = 0f
                    var frameAccX = 0f
                    var frameAccY = 0f
                    var movedCanvas = false
                    val df0 = latestDragFrame
                    val frameStartX = df0?.get(0) ?: latestWidget.offsetXDp
                    val frameStartY = df0?.get(1) ?: latestWidget.offsetYDp
                    val frameW0 = df0?.get(2) ?: canvasW
                    val frameH0 = df0?.get(3) ?: canvasH
                    if (mode == 6) latestOnDragActiveChange(true)

                    val prevMap = mutableMapOf<PointerId, Offset>()
                    prevMap[down.id] = down.position

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2 && mode != 0) {
                            // Two fingers anywhere immediately switch to widget pan (no jump).
                            mode = 0
                            if (movedCanvas) {
                                latestActions.onMove(
                                    (frameStartX + frameAccX).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP),
                                    (frameStartY + frameAccY).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                )
                                movedCanvas = false
                            }
                            latestOnDragActiveChange(false)
                        }

                        var sumDxPx = 0f
                        var sumDyPx = 0f
                        var cnt = 0
                        val nextMap = mutableMapOf<PointerId, Offset>()
                        for (ch in pressed) {
                            nextMap[ch.id] = ch.position
                            val prev = prevMap[ch.id]
                            if (prev != null) {
                                sumDxPx += (ch.position.x - prev.x)
                                sumDyPx += (ch.position.y - prev.y)
                                cnt++
                            }
                            if (ch.positionChanged()) ch.consume()
                        }
                        prevMap.clear()
                        prevMap.putAll(nextMap)
                        if (cnt == 0) continue

                        val dxScreen = (sumDxPx / cnt) / pxPerDp
                        val dyScreen = (sumDyPx / cnt) / pxPerDp
                        if (!dxScreen.isFinite() || !dyScreen.isFinite()) continue
                        // Screen delta -> canvas-local unrotated delta (for widget pan & window resize/move).
                        val ldx = dxScreen * cosR + dyScreen * sinR
                        val ldy = -dxScreen * sinR + dyScreen * cosR

                        when (mode) {
                            1 -> {
                                val nx = (curWin[0] + ldx).coerceIn(0f, (canvasW - curWin[2]).coerceAtLeast(0f))
                                val ny = (curWin[1] + ldy).coerceIn(0f, (canvasH - curWin[3]).coerceAtLeast(0f))
                                curWin = floatArrayOf(nx, ny, curWin[2], curWin[3])
                                latestOnDraftChange(floatArrayOf(nx / canvasW, ny / canvasH, curWin[2] / canvasW, curWin[3] / canvasH))
                            }
                            in 2..5 -> {
                                val k = mode - 2
                                val l = curWin[0]; val t = curWin[1]
                                val r = l + curWin[2]; val b = t + curWin[3]
                                val next = when (k) {
                                    0 -> {
                                        val nl = (l + ldx).coerceIn(0f, (r - minW).coerceAtLeast(0f))
                                        val nt = (t + ldy).coerceIn(0f, (b - minH).coerceAtLeast(0f))
                                        floatArrayOf(nl, nt, (r - nl).coerceAtLeast(minW), (b - nt).coerceAtLeast(minH))
                                    }
                                    1 -> {
                                        val nr = (r + ldx).coerceIn((l + minW).coerceAtMost(canvasW), canvasW)
                                        val nt = (t + ldy).coerceIn(0f, (b - minH).coerceAtLeast(0f))
                                        floatArrayOf(l, nt, (nr - l).coerceAtLeast(minW), (b - nt).coerceAtLeast(minH))
                                    }
                                    2 -> {
                                        val nl = (l + ldx).coerceIn(0f, (r - minW).coerceAtLeast(0f))
                                        val nb = (b + ldy).coerceIn((t + minH).coerceAtMost(canvasH), canvasH)
                                        floatArrayOf(nl, t, (r - nl).coerceAtLeast(minW), (nb - t).coerceAtLeast(minH))
                                    }
                                    else -> {
                                        val nr = (r + ldx).coerceIn((l + minW).coerceAtMost(canvasW), canvasW)
                                        val nb = (b + ldy).coerceIn((t + minH).coerceAtMost(canvasH), canvasH)
                                        floatArrayOf(l, t, (nr - l).coerceAtLeast(minW), (nb - t).coerceAtLeast(minH))
                                    }
                                }
                                curWin = next
                                latestOnDraftChange(
                                    floatArrayOf(
                                        (next[0] / canvasW).coerceIn(0f, 1f),
                                        (next[1] / canvasH).coerceIn(0f, 1f),
                                        (next[2] / canvasW).coerceIn(0f, 1f),
                                        (next[3] / canvasH).coerceIn(0f, 1f)
                                    )
                                )
                            }
                            6 -> {
                                frameAccX += dxScreen
                                frameAccY += dyScreen
                                val nx = (frameStartX + frameAccX).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                val ny = (frameStartY + frameAccY).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                movedCanvas = true
                                latestOnDragFrameChange(floatArrayOf(nx, ny, frameW0, frameH0))
                            }
                            else -> {
                                // Widget pan (also 2-finger pan anywhere).
                                curPanX = (curPanX + ldx).coerceIn(-2000f, 2000f)
                                curPanY = (curPanY + ldy).coerceIn(-2000f, 2000f)
                                panAccX += ldx
                                panAccY += ldy
                                if (panAccX != 0f || panAccY != 0f) latestOnPanChange(curPanX, curPanY)
                            }
                        }
                    }

                    if (movedCanvas) {
                        latestActions.onMove(
                            (frameStartX + frameAccX).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP),
                            (frameStartY + frameAccY).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                        )
                    }
                    latestOnDragActiveChange(false)
                }
            }
    )

    // Visual crop overlay in canvas-local space (rotated with the frame). Pure drawing, no touch.
    Box(
        modifier = Modifier
            .offset { IntOffset(canvasX.dp.roundToPx(), canvasY.dp.roundToPx()) }
            .size(canvasW.dp, canvasH.dp)
            .graphicsLayer { rotationZ = rotDeg }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val l = (winXdp / canvasW * w).coerceIn(0f, w)
            val t = (winYdp / canvasH * h).coerceIn(0f, h)
            val r = ((winXdp + winWdp) / canvasW * w).coerceIn(l, w)
            val b = ((winYdp + winHdp) / canvasH * h).coerceIn(t, h)
            val dim = Color.Black.copy(alpha = 0.68f)
            drawRect(dim, Offset(0f, 0f), Size(w, t))
            drawRect(dim, Offset(0f, b), Size(w, (h - b).coerceAtLeast(0f)))
            drawRect(dim, Offset(0f, t), Size(l, (b - t).coerceAtLeast(0f)))
            drawRect(dim, Offset(r, t), Size((w - r).coerceAtLeast(0f), (b - t).coerceAtLeast(0f)))

            drawRect(Color.Black.copy(alpha = 0.7f), Offset(l, t), Size(r - l, b - t), style = Stroke(width = 5.dp.toPx()))
            drawRect(cyan, Offset(l, t), Size(r - l, b - t), style = Stroke(width = 2.2.dp.toPx()))

            // Corner brackets + thumb-sized grab knobs on all 4 corners so every corner is
            // obvious and effortless to drag without accidentally grabbing the widget.
            val arm = minOf(22.dp.toPx(), (r - l) * 0.44f, (b - t) * 0.44f).coerceAtLeast(6.dp.toPx())
            val knobOuter = minOf(9.dp.toPx(), (r - l) * 0.25f, (b - t) * 0.25f).coerceAtLeast(5.5.dp.toPx())
            val knobInner = (knobOuter - 2.2.dp.toPx()).coerceAtLeast(3.dp.toPx())
            val corners = listOf(
                Triple(l, t, 1f to 1f),
                Triple(r, t, -1f to 1f),
                Triple(l, b, 1f to -1f),
                Triple(r, b, -1f to -1f)
            )
            corners.forEach { (px, py, s) ->
                val (sx, sy) = s
                val path = Path().apply {
                    moveTo(px + sx * arm, py)
                    lineTo(px, py)
                    lineTo(px, py + sy * arm)
                }
                drawPath(path, Color.Black.copy(alpha = 0.88f), style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, activeGreen, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(Color.Black.copy(alpha = 0.9f), radius = knobOuter, center = Offset(px, py))
                drawCircle(cyan, radius = knobInner, center = Offset(px, py))
                drawCircle(Color.White, radius = (knobInner * 0.36f).coerceAtLeast(1.8.dp.toPx()), center = Offset(px, py))
            }
        }
    }

    // Dimension readout near the window's rotated top-left corner (always unrotated & on-screen).
    val localOffX = winXdp - canvasW / 2f
    val localOffY = winYdp - canvasH / 2f
    val cornerScreenX = (canvasX + canvasW / 2f) + localOffX * cosR - localOffY * sinR
    val cornerScreenY = (canvasY + canvasH / 2f) + localOffX * sinR + localOffY * cosR
    val badgeX = (cornerScreenX - 4f).coerceIn(8f, (viewportWidthDp - 116f).coerceAtLeast(8f))
    val badgeY = (cornerScreenY - 30f).coerceIn(8f, (viewportHeightDp - 36f).coerceAtLeast(8f))
    Box(
        modifier = Modifier
            .offset { IntOffset(badgeX.dp.roundToPx(), badgeY.dp.roundToPx()) }
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xE6101A24))
            .border(1.dp, cyan, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            "${winWdp.roundToInt()}×${winHdp.roundToInt()}dp",
            color = cyan,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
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
    onDragActiveChange: (Boolean) -> Unit,
    nudgeX: Float,
    nudgeY: Float,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    scrollYDp: Float,
    isRefreshing: Boolean,
    actions: MaskWidgetActions,
    contentSize: Pair<Float, Float>,
    cropActive: Boolean,
    cropDraft: FloatArray?,
    cropDirty: Boolean,
    cropPanDraft: FloatArray?,
    onCropPanChange: (Float, Float) -> Unit,
    cropMoveCanvas: Boolean,
    onCropMoveCanvasChange: (Boolean) -> Unit,
    onStartCrop: () -> Unit,
    onCropDraftChange: (FloatArray) -> Unit,
    onApplyCrop: () -> Unit,
    onDiscardCrop: () -> Unit,
    onClose: () -> Unit
) {
    val density = LocalDensity.current
    val zoom = widget.maskZoom.coerceIn(0.5f, 3f)
    val rotDeg = widget.rotationDeg.coerceIn(-180f, 180f)
    val rad = Math.toRadians(rotDeg.toDouble())
    val cosR = cos(rad).toFloat()
    val sinR = sin(rad).toFloat()
    val frame = activeFrame(widget, dragFrame, nudgeX, nudgeY)
    val xVis = frame[0]
    val yVis = frame[1] - scrollYDp
    val fw = frame[2]
    val fh = frame[3]
    val centerX = xVis + fw / 2f
    val centerY = yVis + fh / 2f
    val touchDp = 48f
    val halfTouch = touchDp / 2f
    val edgePad = 14f
    val accentBlue = Color(0xFF4A90E2)
    val activeGreen = Color(0xFF7CFFB2)

    var resizingCorner by remember(widget.id) { mutableIntStateOf(0) }

    val latestWidget by rememberUpdatedState(widget)
    val latestDragFrame by rememberUpdatedState(dragFrame)
    val latestZoom by rememberUpdatedState(zoom)
    val latestRotDeg by rememberUpdatedState(rotDeg)
    val latestOnDragFrameChange by rememberUpdatedState(onDragFrameChange)
    val latestOnDragActiveChange by rememberUpdatedState(onDragActiveChange)
    val latestActions by rememberUpdatedState(actions)

    // Keep the opposite corner anchored in world space at any rotation angle.
    fun cornerGeometry(
        s: FloatArray,
        dragZoom: Float,
        dragRotDeg: Float,
        corner: Int,
        dxScreen: Float,
        dyScreen: Float
    ): FloatArray {
        val sx = s[0]; val sy = s[1]; val sw = s[2]; val sh = s[3]
        val bounds = displayFrameBounds()
        val minW = bounds[0]; val maxW = bounds[1]
        val minH = bounds[2]; val maxH = bounds[3]
        val r = Math.toRadians(dragRotDeg.toDouble())
        val c = cos(r).toFloat()
        val sn = sin(r).toFloat()
        // Convert screen-space drag delta into the widget's local unrotated frame.
        val lx = dxScreen * c + dyScreen * sn
        val ly = -dxScreen * sn + dyScreen * c
        val signX = if (corner == 1 || corner == 3) -1f else 1f
        val signY = if (corner == 1 || corner == 2) -1f else 1f
        val nw = (sw + signX * lx).coerceIn(minW, maxW)
        val nh = (sh + signY * ly).coerceIn(minH, maxH)
        // Pin opposite corner in world coordinates.
        val cx0 = sx + sw / 2f
        val cy0 = sy + sh / 2f
        val ax = -signX * sw / 2f
        val ay = -signY * sh / 2f
        val anchorX = cx0 + ax * c - ay * sn
        val anchorY = cy0 + ax * sn + ay * c
        val dcx = signX * nw / 2f
        val dcy = signY * nh / 2f
        val cxNew = anchorX + dcx * c - dcy * sn
        val cyNew = anchorY + dcx * sn + dcy * c
        val nx = (cxNew - nw / 2f).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
        val ny = (cyNew - nh / 2f).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
        return floatArrayOf(nx, ny, nw, nh)
    }

    fun rotatedCorner(signX: Float, signY: Float): Offset {
        val lx = signX * fw / 2f
        val ly = signY * fh / 2f
        return Offset(
            x = centerX + lx * cosR - ly * sinR,
            y = centerY + lx * sinR + ly * cosR
        )
    }

    // Window crop overlay sits UNDER the blue canvas frame controls, so the user can
    // always control the cyan window/widget and the blue canvas frame independently.
    if (cropActive && cropDraft != null) {
        CropWindowOverlay(
            widget = widget,
            canvasX = xVis,
            canvasY = yVis,
            canvasW = fw,
            canvasH = fh,
            dragFrame = dragFrame,
            nudgeX = nudgeX,
            nudgeY = nudgeY,
            viewportWidthDp = viewportWidthDp,
            viewportHeightDp = viewportHeightDp,
            contentW = contentSize.first,
            contentH = contentSize.second,
            draft = cropDraft,
            onDraftChange = onCropDraftChange,
            panDraft = cropPanDraft,
            onPanChange = onCropPanChange,
            moveCanvasMode = cropMoveCanvas,
            onDragFrameChange = onDragFrameChange,
            onDragActiveChange = onDragActiveChange,
            actions = actions
        )
    }

    // Canvas frame controls (blue): always on top, even while crop tool is open.
    run {
    // Crisp selection border rendered outside opacity/clip so it is always visible and
    // aligned with the rotated corner handles even when opacity is low or corners are rounded.
    val isResizing = resizingCorner != 0
    val frameColor = if (isResizing) activeGreen else accentBlue
    val frameRadius = widget.cornerRadiusDp.coerceIn(0f, 48f)
    Box(
        modifier = Modifier
            .offset { IntOffset(xVis.dp.roundToPx(), yVis.dp.roundToPx()) }
            .size(fw.dp, fh.dp)
            .graphicsLayer { rotationZ = rotDeg }
            .border(3.5.dp, Color.Black.copy(alpha = 0.55f), RoundedCornerShape(frameRadius.coerceAtLeast(2f).dp))
            .border(2.dp, frameColor, RoundedCornerShape(frameRadius.coerceAtLeast(2f).dp))
    )

    // Compute rotated world positions of all 4 corners.
    val corners = listOf(
        1 to rotatedCorner(-1f, -1f),
        2 to rotatedCorner(1f, -1f),
        3 to rotatedCorner(-1f, 1f),
        4 to rotatedCorner(1f, 1f)
    )
    // Only show handles when the widget's rotated bounding box overlaps the viewport
    // (prevents 4 handles from piling up in a screen corner when scrolled far away).
    val minBx = corners.minOf { it.second.x }
    val maxBx = corners.maxOf { it.second.x }
    val minBy = corners.minOf { it.second.y }
    val maxBy = corners.maxOf { it.second.y }
    val widgetVisible = maxBx >= 0f && minBx <= viewportWidthDp && maxBy >= 0f && minBy <= viewportHeightDp

    @Composable
    fun cornerHandle(corner: Int, pos: Offset) {
        val isActive = resizingCorner == corner
        val strokeColor = if (isActive) activeGreen else accentBlue
        val clampedCx = pos.x.coerceIn(edgePad, (viewportWidthDp - edgePad).coerceAtLeast(edgePad))
        val clampedCy = pos.y.coerceIn(edgePad, (viewportHeightDp - edgePad).coerceAtLeast(edgePad))
        val signX = if (corner == 1 || corner == 3) -1f else 1f
        val signY = if (corner == 1 || corner == 2) -1f else 1f
        Box(
            modifier = Modifier
                .offset { IntOffset((clampedCx - halfTouch).dp.roundToPx(), (clampedCy - halfTouch).dp.roundToPx()) }
                .size(touchDp.dp)
                .pointerInput(widget.id, corner) {
                    var start: FloatArray? = null
                    var dragZoom = 1f
                    var dragRot = 0f
                    var accDx = 0f
                    var accDy = 0f
                    detectDragGestures(
                        onDragStart = {
                            val w = latestWidget
                            val df = latestDragFrame
                            dragZoom = latestZoom
                            dragRot = latestRotDeg
                            val baseW = df?.get(2) ?: w.displayFrameSize().first
                            val baseH = df?.get(3) ?: w.displayFrameSize().second
                            start = floatArrayOf(df?.get(0) ?: w.offsetXDp, df?.get(1) ?: w.offsetYDp, baseW, baseH)
                            accDx = 0f; accDy = 0f
                            resizingCorner = corner
                            latestOnDragActiveChange(true)
                            latestOnDragFrameChange(start)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val s = start ?: return@detectDragGestures
                            val dx = with(density) { dragAmount.x.toDp().value }
                            val dy = with(density) { dragAmount.y.toDp().value }
                            if (!dx.isFinite() || !dy.isFinite()) return@detectDragGestures
                            accDx += dx
                            accDy += dy
                            latestOnDragFrameChange(cornerGeometry(s, dragZoom, dragRot, corner, accDx, accDy))
                        },
                        onDragEnd = {
                            val s = start
                            resizingCorner = 0
                            latestOnDragActiveChange(false)
                            if (s != null && (accDx != 0f || accDy != 0f)) {
                                val g = cornerGeometry(s, dragZoom, dragRot, corner, accDx, accDy)
                                latestOnDragFrameChange(g)
                                latestActions.onResize(g[0], g[1], g[2], g[3], dragZoom)
                            } else {
                                latestOnDragFrameChange(null)
                            }
                            start = null
                        },
                        onDragCancel = {
                            resizingCorner = 0
                            latestOnDragActiveChange(false)
                            latestOnDragFrameChange(null)
                            start = null
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer { rotationZ = rotDeg }
            ) {
                val cX = size.width / 2f
                val cY = size.height / 2f
                val arm = 10.dp.toPx()
                val dirX = -signX // points inward along X edge
                val dirY = -signY // points inward along Y edge
                val path = Path().apply {
                    moveTo(cX + dirX * arm, cY)
                    lineTo(cX, cY)
                    lineTo(cX, cY + dirY * arm)
                }
                // Dark halo for contrast on bright/white widgets.
                drawPath(
                    path = path,
                    color = Color.Black.copy(alpha = 0.78f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = strokeColor,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawCircle(color = Color.Black.copy(alpha = 0.78f), radius = 4.2.dp.toPx(), center = Offset(cX, cY))
                drawCircle(color = strokeColor, radius = 2.6.dp.toPx(), center = Offset(cX, cY))
            }
        }
    }

    if (widgetVisible) {
        // Blue corner handles only outside crop so they never collide with cyan crop corners.
        if (!cropActive) {
            corners.forEach { (id, pos) -> cornerHandle(id, pos) }
        }

        // Blue CANVAS MOVE bar above the top edge: easiest way to reposition the canvas
        // frame anywhere on the mask, without overlapping top crop edges or corners.
        val topMidX = centerX + (0f * cosR - (-fh / 2f) * sinR)
        val topMidY = centerY + (0f * sinR + (-fh / 2f) * cosR)
        val barW = 108f
        val barH = 30f
        val barOffsetY = if (cropActive) -24f else -18f
        val barCx = topMidX.coerceIn(barW / 2f + 6f, (viewportWidthDp - barW / 2f - 6f).coerceAtLeast(barW / 2f + 6f))
        val barCy = (topMidY + barOffsetY).coerceIn(barH / 2f + 6f, (viewportHeightDp - barH / 2f - 6f).coerceAtLeast(barH / 2f + 6f))
        var movingBar by remember(widget.id) { mutableStateOf(false) }
        Box(
            modifier = Modifier
                .offset { IntOffset((barCx - barW / 2f).dp.roundToPx(), (barCy - barH / 2f).dp.roundToPx()) }
                .size(barW.dp, barH.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (movingBar) Color(0xFF1B4F8A) else Color(0xE6101A24))
                .border(2.dp, if (movingBar) activeGreen else accentBlue, RoundedCornerShape(16.dp))
                .pointerInput(widget.id) {
                    var start: FloatArray? = null
                    var accX = 0f
                    var accY = 0f
                    detectDragGestures(
                        onDragStart = {
                            val w = latestWidget
                            val df = latestDragFrame
                            start = floatArrayOf(
                                df?.get(0) ?: w.offsetXDp,
                                df?.get(1) ?: w.offsetYDp,
                                df?.get(2) ?: w.displayFrameSize().first,
                                df?.get(3) ?: w.displayFrameSize().second
                            )
                            accX = 0f; accY = 0f
                            movingBar = true
                            latestOnDragActiveChange(true)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val s = start ?: return@detectDragGestures
                            val dx = with(density) { dragAmount.x.toDp().value }
                            val dy = with(density) { dragAmount.y.toDp().value }
                            if (!dx.isFinite() || !dy.isFinite()) return@detectDragGestures
                            accX += dx; accY += dy
                            val nx = (s[0] + accX).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                            val ny = (s[1] + accY).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                            latestOnDragFrameChange(floatArrayOf(nx, ny, s[2], s[3]))
                        },
                        onDragEnd = {
                            val s = start
                            movingBar = false
                            latestOnDragActiveChange(false)
                            if (s != null && (accX != 0f || accY != 0f)) {
                                latestActions.onMove(
                                    (s[0] + accX).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP),
                                    (s[1] + accY).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                )
                            } else {
                                latestOnDragFrameChange(null)
                            }
                            start = null
                        },
                        onDragCancel = {
                            movingBar = false
                            latestOnDragActiveChange(false)
                            latestOnDragFrameChange(null)
                            start = null
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    Icons.Default.DragIndicator,
                    contentDescription = "Move canvas",
                    tint = if (movingBar) activeGreen else accentBlue,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    "MOVE CANVAS",
                    color = if (movingBar) activeGreen else Color(0xFF9CC7FF),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }

    // Live dimension badge while dragging a corner handle.
    if (isResizing) {
        val badgeW = 96f
        val badgeX = (centerX - badgeW / 2f).coerceIn(8f, (viewportWidthDp - badgeW - 8f).coerceAtLeast(8f))
        val badgeY = (minBy - 36f).coerceIn(8f, (viewportHeightDp - 36f).coerceAtLeast(8f))
        Box(
            modifier = Modifier
                .offset { IntOffset(badgeX.dp.roundToPx(), badgeY.dp.roundToPx()) }
                .widthIn(min = badgeW.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xE60A1018))
                .border(1.dp, activeGreen, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "${fw.roundToInt()} × ${fh.roundToInt()}",
                color = activeGreen,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }

    }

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
            viewportWidthDp = viewportWidthDp,
            viewportHeightDp = viewportHeightDp,
            scrollYDp = scrollYDp,
            isRefreshing = isRefreshing,
            actions = actions,
            contentSize = contentSize,
            cropActive = cropActive,
            cropDraft = cropDraft,
            cropDirty = cropDirty,
            cropPanDraft = cropPanDraft,
            onCropPanChange = onCropPanChange,
            cropMoveCanvas = cropMoveCanvas,
            onCropMoveCanvasChange = onCropMoveCanvasChange,
            onStartCrop = onStartCrop,
            onCropDraftChange = onCropDraftChange,
            onApplyCrop = onApplyCrop,
            onDiscardCrop = onDiscardCrop,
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
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    scrollYDp: Float,
    isRefreshing: Boolean,
    actions: MaskWidgetActions,
    contentSize: Pair<Float, Float>,
    cropActive: Boolean,
    cropDraft: FloatArray?,
    cropDirty: Boolean,
    cropPanDraft: FloatArray?,
    onCropPanChange: (Float, Float) -> Unit,
    cropMoveCanvas: Boolean,
    onCropMoveCanvasChange: (Boolean) -> Unit,
    onStartCrop: () -> Unit,
    onCropDraftChange: (FloatArray) -> Unit,
    onApplyCrop: () -> Unit,
    onDiscardCrop: () -> Unit,
    onClose: () -> Unit,
    onDragPanel: (dxDp: Float, dyDp: Float) -> Unit
) {
    val density = LocalDensity.current
    var tab by remember(widget.id) { mutableStateOf(0) } // 0 Crop, 1 Transform, 2 Look, 3 Text
    var collapsed by remember(widget.id) { mutableStateOf(false) }
    // Local text field state avoids DataStore round-trip reordering keystrokes while typing.
    var textValue by remember(widget.id) { mutableStateOf(TextFieldValue(widget.overlayText)) }
    var lastCommittedText by remember(widget.id) { mutableStateOf(widget.overlayText) }
    LaunchedEffect(widget.overlayText) {
        if (widget.overlayText != lastCommittedText) {
            textValue = textValue.copy(text = widget.overlayText)
            lastCommittedText = widget.overlayText
        }
    }

    var colorPickerTarget by remember(widget.id) { mutableStateOf<String?>(null) }
    val panelBg = Color(0xEC0B111A)
    val headerBg = Color(0xFF142030)
    val accent = Color(0xFF4A90E2)
    val activeGreen = Color(0xFF7CFFB2)
    val dangerRed = Color(0xFFFF5252)
    val subtleText = Color(0xFF8FA3BA)
    val labelText = Color(0xFFC8DCF5)
    val (dispW, dispH) = widget.displayFrameSize()

    val tabs = listOf(
        "Crop" to Icons.Filled.Crop,
        "Transform" to Icons.Filled.OpenWith,
        "Look" to Icons.Filled.Palette,
        "Text" to Icons.Filled.TextFields
    )

    @Composable
    fun ActionChip(
        label: String,
        icon: ImageVector? = null,
        active: Boolean = false,
        danger: Boolean = false,
        enabled: Boolean = true,
        rotateIconDeg: Float = 0f,
        onClick: () -> Unit
    ) {
        val borderColor = when {
            !enabled -> Color(0xFF2B3A4D)
            danger -> dangerRed
            active -> activeGreen
            else -> Color(0xFF355070)
        }
        val bg = when {
            !enabled -> Color(0x6610151D)
            danger -> Color(0xCC3A1216)
            active -> Color(0xFF1E3A54)
            else -> Color(0xCC111925)
        }
        val fg = when {
            !enabled -> Color(0xFF5A6B7D)
            danger -> Color(0xFFFFB3B3)
            active -> activeGreen
            else -> Color.White
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(bg)
                .border(1.dp, borderColor, RoundedCornerShape(9.dp))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = fg,
                    modifier = Modifier
                        .size(14.dp)
                        .then(if (rotateIconDeg != 0f) Modifier.graphicsLayer { rotationZ = rotateIconDeg } else Modifier)
                )
            }
            if (label.isNotEmpty()) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, fontSize = 11.sp)
            }
        }
    }

    @Composable
    fun ToolbarIcon(
        icon: ImageVector,
        label: String,
        danger: Boolean = false,
        enabled: Boolean = true,
        onClick: () -> Unit
    ) {
        val fg = when {
            !enabled -> Color(0xFF4B5B6E)
            danger -> dangerRed
            else -> Color(0xFFD6E4F5)
        }
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(18.dp))
            Text(label, color = fg, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, maxLines = 1)
        }
    }

    @Composable
    fun ColorDot(color: Int, selected: Boolean, label: String, onClick: () -> Unit) {
        val isClear = color == 0
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 3.dp, vertical = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isClear) Color(0xFF202A36) else Color(color))
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) activeGreen else Color(0xFF6B7F94),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isClear) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear", tint = Color(0xFFFF8A80), modifier = Modifier.size(14.dp))
                } else if (selected) {
                    val checkTint = if (color == 0xFFFFFFFF.toInt() || color == 0xFF7CFFB2.toInt() || color == 0xFF00E5FF.toInt() || color == 0xFFFFC107.toInt()) Color.Black else Color.White
                    Icon(Icons.Filled.Check, contentDescription = null, tint = checkTint, modifier = Modifier.size(13.dp))
                }
            }
            Text(label, color = if (selected) activeGreen else subtleText, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, maxLines = 1)
        }
    }

    @Composable
    fun EditorSlider(
        icon: ImageVector,
        label: String,
        value: Float,
        range: ClosedFloatingPointRange<Float>,
        valueText: String,
        onBegin: () -> Unit,
        onChange: (Float) -> Unit
    ) {
        var dragging by remember(label) { mutableStateOf(false) }
        var localValue by remember(label) { mutableFloatStateOf(value.coerceIn(range.start, range.endInclusive)) }
        LaunchedEffect(value, range.start, range.endInclusive) {
            if (!dragging) localValue = value.coerceIn(range.start, range.endInclusive)
        }
        val shown = if (dragging) localValue.coerceIn(range.start, range.endInclusive) else value.coerceIn(range.start, range.endInclusive)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, color = labelText, style = MaterialTheme.typography.labelSmall, fontSize = 11.sp, modifier = Modifier.width(46.dp))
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
                colors = SliderDefaults.colors(
                    thumbColor = activeGreen,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color(0xFF253447)
                ),
                modifier = Modifier.weight(1f).height(28.dp)
            )
            Text(
                valueText,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                modifier = Modifier.width(42.dp)
            )
        }
    }

    if (colorPickerTarget != null) {
        val target = colorPickerTarget!!
        val pickerTitle = when (target) {
            "bg" -> "Background color"
            "tint" -> "Widget text / icon tint"
            else -> "Caption text color"
        }
        val initial = when (target) {
            "bg" -> widget.backgroundColorArgb ?: 0xFF000000.toInt()
            "tint" -> widget.textColorArgb ?: 0xFFFFFFFF.toInt()
            else -> widget.overlayTextColorArgb
        }
        var cr by remember(target, initial) { mutableIntStateOf((initial shr 16) and 0xFF) }
        var cg by remember(target, initial) { mutableIntStateOf((initial shr 8) and 0xFF) }
        var cb by remember(target, initial) { mutableIntStateOf(initial and 0xFF) }
        var ca by remember(target, initial) { mutableIntStateOf((initial ushr 24) and 0xFF) }
        val previewArgb = (ca shl 24) or (cr shl 16) or (cg shl 8) or cb
        var hexInput by remember(target, initial) { mutableStateOf(String.format("%08X", initial)) }
        fun syncFromRgb(r: Int, g: Int, b: Int, a: Int) {
            cr = r.coerceIn(0, 255)
            cg = g.coerceIn(0, 255)
            cb = b.coerceIn(0, 255)
            ca = a.coerceIn(0, 255)
            hexInput = String.format("%08X", (ca shl 24) or (cr shl 16) or (cg shl 8) or cb)
        }
        val sliderColors = listOf(
            Color(0xFFFF5252),
            Color(0xFF69F0AE),
            Color(0xFF40C4FF),
            Color(0xFFB0BEC5)
        )
        val swatchRow1 = listOf(
            0x00000000, 0xFF000000.toInt(), 0xFF1A1A1A.toInt(), 0xFF424242.toInt(),
            0xFF9E9E9E.toInt(), 0xFFFFFFFF.toInt()
        )
        val swatchRow2 = listOf(
            0xFF00E5FF.toInt(), 0xFF7CFFB2.toInt(), 0xFF4A90E2.toInt(),
            0xFFB388FF.toInt(), 0xFFFFC107.toInt(), 0xFFFF5252.toInt()
        )
        AlertDialog(
            onDismissRequest = { colorPickerTarget = null },
            containerColor = Color(0xFF111925),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Palette, contentDescription = null, tint = activeGreen, modifier = Modifier.size(20.dp))
                    Text(pickerTitle, color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(initial))
                                    .border(1.dp, Color(0xFF6B7F94), RoundedCornerShape(8.dp))
                            )
                            Text("Old", color = subtleText, fontSize = 9.sp)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(previewArgb))
                                    .border(1.5.dp, activeGreen, RoundedCornerShape(8.dp))
                            )
                            Text("New", color = activeGreen, fontSize = 9.sp)
                        }
                        OutlinedTextField(
                            value = hexInput,
                            onValueChange = { raw ->
                                val cleaned = raw.replace("#", "").uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(8)
                                hexInput = cleaned
                                val parsed = when (cleaned.length) {
                                    6 -> ("FF$cleaned").toLongOrNull(16)
                                    8 -> cleaned.toLongOrNull(16)
                                    else -> null
                                }
                                if (parsed != null) {
                                    val c = parsed.toInt()
                                    cr = (c shr 16) and 0xFF
                                    cg = (c shr 8) and 0xFF
                                    cb = c and 0xFF
                                    ca = (c ushr 24) and 0xFF
                                }
                            },
                            singleLine = true,
                            prefix = { Text("#", color = subtleText, fontSize = 12.sp) },
                            label = { Text("ARGB hex", fontSize = 10.sp) },
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = activeGreen, fontWeight = FontWeight.SemiBold),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = Color(0xFF355070),
                                focusedLabelColor = accent,
                                unfocusedLabelColor = subtleText,
                                cursorColor = activeGreen
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val labels = listOf("R", "G", "B", "A")
                    val vals = listOf(cr, cg, cb, ca)
                    labels.forEachIndexed { idx, lbl ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(lbl, color = sliderColors[idx], fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp), fontSize = 12.sp)
                            Slider(
                                value = vals[idx].toFloat(),
                                onValueChange = { v ->
                                    val iv = v.roundToInt().coerceIn(0, 255)
                                    when (idx) {
                                        0 -> syncFromRgb(iv, cg, cb, ca)
                                        1 -> syncFromRgb(cr, iv, cb, ca)
                                        2 -> syncFromRgb(cr, cg, iv, ca)
                                        else -> syncFromRgb(cr, cg, cb, iv)
                                    }
                                },
                                valueRange = 0f..255f,
                                colors = SliderDefaults.colors(
                                    thumbColor = sliderColors[idx],
                                    activeTrackColor = sliderColors[idx],
                                    inactiveTrackColor = Color(0xFF253447)
                                ),
                                modifier = Modifier.weight(1f).height(26.dp)
                            )
                            Text(vals[idx].toString(), color = Color.White, modifier = Modifier.width(32.dp), fontSize = 11.sp)
                        }
                    }
                    listOf(swatchRow1, swatchRow2).forEach { rowColors ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            rowColors.forEach { preset ->
                                val isClear = preset == 0
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (isClear) Color(0xFF202A36) else Color(preset))
                                        .border(
                                            width = if (previewArgb == preset) 2.dp else 1.dp,
                                            color = if (previewArgb == preset) activeGreen else Color(0xFF8FA3BA),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            syncFromRgb(
                                                (preset shr 16) and 0xFF,
                                                (preset shr 8) and 0xFF,
                                                preset and 0xFF,
                                                (preset ushr 24) and 0xFF
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isClear) {
                                        Icon(Icons.Filled.Close, contentDescription = "Transparent", tint = Color(0xFFFF8A80), modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    actions.onBeginEdit()
                    when (target) {
                        "bg" -> actions.onUpdate { it.copy(backgroundColorArgb = previewArgb) }
                        "tint" -> actions.onUpdate { it.copy(textColorArgb = previewArgb, forceWhiteText = previewArgb == 0xFFFFFFFF.toInt()) }
                        else -> actions.onUpdate { it.copy(overlayTextColorArgb = previewArgb) }
                    }
                    colorPickerTarget = null
                }) { Text("Apply", color = activeGreen, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { colorPickerTarget = null }) { Text("Cancel", color = subtleText) }
            }
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = panelBg),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(9.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            // Draggable header bar with collapse & Done actions.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(headerBg)
                    .pointerInput(widget.id) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDragPanel(with(density) { dragAmount.x.toDp().value }, with(density) { dragAmount.y.toDp().value })
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.DragIndicator, contentDescription = "Drag panel", tint = activeGreen, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Photo Editor", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    Text(
                        "${dispW.roundToInt()}×${dispH.roundToInt()} · ${(zoom * 100).roundToInt()}% · ${(widget.opacity * 100).roundToInt()}%",
                        color = subtleText,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
                IconButton(onClick = { collapsed = !collapsed }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = if (collapsed) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (collapsed) "Expand panel" else "Collapse panel",
                        tint = labelText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(2.dp))
                ActionChip("Done", icon = Icons.Filled.Check, active = true, onClick = onClose)
            }

            if (!collapsed) {
                // Icon + label tab bar.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E1622))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    tabs.forEachIndexed { i, (name, icon) ->
                        val active = tab == i
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color(0xFF1D3550) else Color.Transparent)
                                .then(if (active) Modifier.border(1.dp, accent, RoundedCornerShape(8.dp)) else Modifier)
                                .clickable {
                                    if (i == 0) {
                                        if (!cropActive) onStartCrop()
                                        tab = 0
                                    } else {
                                        if (cropActive) {
                                            if (cropDirty) onApplyCrop() else onDiscardCrop()
                                        }
                                        tab = i
                                    }
                                }
                                .padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(icon, contentDescription = name, tint = if (active) activeGreen else subtleText, modifier = Modifier.size(16.dp))
                            Text(name, color = if (active) Color.White else subtleText, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }

                when (tab) {
                    // CROP TAB — canvas window crop (hide-only) + widget pan inside canvas
                    0 -> {
                        Text(
                            "Drag any of the 4 corner knobs to resize window, cyan edge to move window, inside to slide widget. Blue MOVE CANVAS bar moves frame.",
                            color = subtleText,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            maxLines = 3
                        )
                        val curDraft = if (cropActive) cropDraft else computeCropWindowNorm(widget, dispW, dispH, contentSize.first, contentSize.second)
                        val d = curDraft ?: floatArrayOf(0f, 0f, 1f, 1f)
                        fun setDraft(next: FloatArray) {
                            if (!cropActive) onStartCrop()
                            onCropDraftChange(next)
                        }
                        fun setAspect(targetRatio: Float?) {
                            if (targetRatio == null) {
                                setDraft(floatArrayOf(0f, 0f, 1f, 1f))
                                return
                            }
                            val minWN = (minOf(14f, dispW * 0.5f) / dispW).coerceIn(0.01f, 1f)
                            val minHN = (minOf(14f, dispH * 0.5f) / dispH).coerceIn(0.01f, 1f)
                            // Largest window of this dp aspect that fits inside the canvas frame.
                            var hDp = minOf(dispH, dispW / targetRatio).coerceAtLeast(14f)
                            var wDp = (hDp * targetRatio).coerceAtLeast(14f)
                            if (wDp > dispW) {
                                wDp = dispW
                                hDp = wDp / targetRatio
                            }
                            val cw = (wDp / dispW).coerceIn(minWN, 1f)
                            val ch = (hDp / dispH).coerceIn(minHN, 1f)
                            val centerX = d[0] + d[2] / 2f
                            val centerY = d[1] + d[3] / 2f
                            setDraft(
                                floatArrayOf(
                                    (centerX - cw / 2f).coerceIn(0f, (1f - cw).coerceAtLeast(0f)),
                                    (centerY - ch / 2f).coerceIn(0f, (1f - ch).coerceAtLeast(0f)),
                                    cw,
                                    ch
                                )
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                            ActionChip("Full", icon = Icons.Filled.CropFree, active = d[2] > 0.995f && d[3] > 0.995f && d[0] < 0.005f && d[1] < 0.005f) {
                                setAspect(null)
                            }
                            ActionChip("1:1", icon = Icons.Filled.CropSquare) { setAspect(1f) }
                            ActionChip("16:9", icon = Icons.Filled.Crop169) { setAspect(16f / 9f) }
                            ActionChip("4:3", icon = Icons.Filled.CropLandscape) { setAspect(4f / 3f) }
                        }
                        // Move target toggle: single-finger drag moves widget vs moves canvas frame.
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Drag:", color = labelText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            ActionChip("Widget", icon = Icons.Filled.OpenWith, active = !cropMoveCanvas) {
                                onCropMoveCanvasChange(false)
                            }
                            ActionChip("Canvas", icon = Icons.Filled.CropFree, active = cropMoveCanvas) {
                                onCropMoveCanvasChange(true)
                            }
                        }
                        // Widget zoom inside canvas + recenter widget inside canvas (no window move).
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            ActionChip("", icon = Icons.Filled.Remove) { actions.onZoomChange(1f / 1.15f) }
                            ActionChip("${(zoom * 100).roundToInt()}%", icon = Icons.Filled.ZoomIn, active = kotlin.math.abs(zoom - 1f) < 0.01f, onClick = actions.onZoomReset)
                            ActionChip("", icon = Icons.Filled.Add) { actions.onZoomChange(1.15f) }
                            Spacer(Modifier.weight(1f))
                            ActionChip("Center widget", icon = Icons.Filled.CenterFocusStrong) {
                                if (cropActive) onCropPanChange(0f, 0f)
                                else actions.onUpdate { it.copy(contentOffsetXDp = 0f, contentOffsetYDp = 0f) }
                            }
                        }
                        if (cropActive) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                Box(Modifier.weight(1f)) {
                                    ActionChip("Apply", icon = Icons.Filled.Check, active = true) { onApplyCrop() }
                                }
                                Box(Modifier.weight(1f)) {
                                    ActionChip("Cancel", icon = Icons.Filled.Close, danger = true) { onDiscardCrop() }
                                }
                            }
                        } else {
                            ActionChip("Open crop window", icon = Icons.Filled.Crop, active = true) { onStartCrop() }
                        }
                        Text(
                            "Window ${(d[2] * 100).roundToInt()}% × ${(d[3] * 100).roundToInt()}% of canvas (${(d[2] * dispW).roundToInt()}×${(d[3] * dispH).roundToInt()}dp)",
                            color = activeGreen,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp
                        )
                    }

                    // TRANSFORM TAB (Widget Zoom inside canvas, Scale Mode, Rotate, Flip, Canvas Align/Nudge)
                    1 -> {
                        Text("Zoom scales the widget inside the canvas (canvas frame size stays fixed).", color = subtleText, fontSize = 9.sp, maxLines = 2)
                        EditorSlider(Icons.Filled.ZoomIn, "Zoom", zoom, 0.5f..3f, "${(zoom * 100).roundToInt()}%", actions.onBeginEdit) { v ->
                            actions.onSetZoom(v)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            ActionChip("", icon = Icons.Filled.Remove) { actions.onZoomChange(1f / 1.1f) }
                            ActionChip("100%", active = kotlin.math.abs(zoom - 1f) < 0.01f, onClick = actions.onZoomReset)
                            ActionChip("", icon = Icons.Filled.Add) { actions.onZoomChange(1.1f) }
                            Spacer(Modifier.weight(1f))
                            ActionChip("Frame", icon = Icons.Filled.CropFree, active = !widget.scaleContent) {
                                if (widget.scaleContent) actions.onToggleScaleContent()
                            }
                            ActionChip("Content", icon = Icons.Filled.AspectRatio, active = widget.scaleContent) {
                                if (!widget.scaleContent) actions.onToggleScaleContent()
                            }
                        }
                        EditorSlider(Icons.Filled.RotateRight, "Rotate", widget.rotationDeg, -180f..180f, "${widget.rotationDeg.roundToInt()}°", actions.onBeginEdit) { v ->
                            actions.onUpdate { it.copy(rotationDeg = v.coerceIn(-180f, 180f)) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            ActionChip("-90°", icon = Icons.Filled.RotateLeft) {
                                actions.onBeginEdit()
                                actions.onUpdate {
                                    var next = it.rotationDeg - 90f
                                    if (next < -180f) next += 360f
                                    it.copy(rotationDeg = next)
                                }
                            }
                            ActionChip("0°", active = kotlin.math.abs(widget.rotationDeg) < 0.5f) {
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(rotationDeg = 0f) }
                            }
                            ActionChip("+90°", icon = Icons.Filled.RotateRight) {
                                actions.onBeginEdit()
                                actions.onUpdate {
                                    var next = it.rotationDeg + 90f
                                    if (next > 180f) next -= 360f
                                    it.copy(rotationDeg = next)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            ActionChip("Flip H", icon = Icons.Filled.Flip, active = widget.flipX) {
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(flipX = !it.flipX) }
                            }
                            ActionChip("Flip V", icon = Icons.Filled.Flip, rotateIconDeg = 90f, active = widget.flipY) {
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(flipY = !it.flipY) }
                            }
                            Spacer(Modifier.weight(1f))
                            ActionChip("H", icon = Icons.Filled.AlignHorizontalCenter) {
                                val targetX = ((viewportWidthDp - dispW) / 2f).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                actions.onMove(targetX, widget.offsetYDp)
                            }
                            ActionChip("V", icon = Icons.Filled.AlignVerticalCenter) {
                                val targetY = (scrollYDp + (viewportHeightDp - dispH) / 2f).coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
                                actions.onMove(widget.offsetXDp, targetY)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Canvas:", color = labelText, fontSize = 10.sp)
                            ActionChip("←", icon = Icons.Filled.KeyboardArrowUp, rotateIconDeg = 90f) { actions.onMove(widget.offsetXDp - 10f, widget.offsetYDp) }
                            ActionChip("→", icon = Icons.Filled.KeyboardArrowUp, rotateIconDeg = -90f) { actions.onMove(widget.offsetXDp + 10f, widget.offsetYDp) }
                            ActionChip("↑", icon = Icons.Filled.KeyboardArrowUp) { actions.onMove(widget.offsetXDp, widget.offsetYDp - 10f) }
                            ActionChip("↓", icon = Icons.Filled.KeyboardArrowDown) { actions.onMove(widget.offsetXDp, widget.offsetYDp + 10f) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("In frame:", color = labelText, fontSize = 10.sp)
                            ActionChip("", icon = Icons.Filled.KeyboardArrowUp, rotateIconDeg = 90f) {
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(contentOffsetXDp = (it.contentOffsetXDp - 10f).coerceIn(-2000f, 2000f)) }
                            }
                            ActionChip("", icon = Icons.Filled.KeyboardArrowUp, rotateIconDeg = -90f) {
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(contentOffsetXDp = (it.contentOffsetXDp + 10f).coerceIn(-2000f, 2000f)) }
                            }
                            ActionChip("", icon = Icons.Filled.KeyboardArrowUp) {
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(contentOffsetYDp = (it.contentOffsetYDp - 10f).coerceIn(-2000f, 2000f)) }
                            }
                            ActionChip("", icon = Icons.Filled.KeyboardArrowDown) {
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(contentOffsetYDp = (it.contentOffsetYDp + 10f).coerceIn(-2000f, 2000f)) }
                            }
                        }
                    }

                    // LOOK TAB (Opacity, Corners, Background, Tint)
                    2 -> {
                        EditorSlider(Icons.Filled.Opacity, "Opacity", widget.opacity, 0.1f..1f, "${(widget.opacity * 100).roundToInt()}%", actions.onBeginEdit) { v ->
                            actions.onUpdate { it.copy(opacity = v.coerceIn(0.1f, 1f)) }
                        }
                        EditorSlider(Icons.Filled.RoundedCorner, "Corners", widget.cornerRadiusDp, 0f..48f, "${widget.cornerRadiusDp.roundToInt()}dp", actions.onBeginEdit) { v ->
                            actions.onUpdate { it.copy(cornerRadiusDp = v.coerceIn(0f, 48f)) }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Background", color = subtleText, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
                            ActionChip("Pick", icon = Icons.Filled.Palette, active = widget.backgroundColorArgb != null) { colorPickerTarget = "bg" }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            ActionChip("Auto", active = widget.backgroundColorArgb == null && widget.backgroundMode == 0) {
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(backgroundMode = 0, backgroundColorArgb = null) }
                            }
                            ColorDot(0x00000000, selected = widget.backgroundColorArgb == 0, label = "Clear") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(backgroundColorArgb = 0) }
                            }
                            ColorDot(0xFF000000.toInt(), selected = widget.backgroundColorArgb == 0xFF000000.toInt(), label = "Black") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(backgroundColorArgb = 0xFF000000.toInt(), backgroundMode = 2) }
                            }
                            ColorDot(0xFF1A1A1A.toInt(), selected = widget.backgroundColorArgb == 0xFF1A1A1A.toInt(), label = "Dark") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(backgroundColorArgb = 0xFF1A1A1A.toInt()) }
                            }
                            ColorDot(0xFFFFFFFF.toInt(), selected = widget.backgroundColorArgb == 0xFFFFFFFF.toInt(), label = "White") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(backgroundColorArgb = 0xFFFFFFFF.toInt()) }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Text / icon tint", color = subtleText, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
                            ActionChip("Pick", icon = Icons.Filled.Palette, active = widget.textColorArgb != null) { colorPickerTarget = "tint" }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                            ActionChip("Auto", active = widget.textColorArgb == null && !widget.forceWhiteText) {
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(textColorArgb = null, forceWhiteText = false) }
                            }
                            ColorDot(0xFFFFFFFF.toInt(), selected = widget.textColorArgb == 0xFFFFFFFF.toInt(), label = "White") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(textColorArgb = 0xFFFFFFFF.toInt(), forceWhiteText = true) }
                            }
                            ColorDot(0xFF00E5FF.toInt(), selected = widget.textColorArgb == 0xFF00E5FF.toInt(), label = "Cyan") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(textColorArgb = 0xFF00E5FF.toInt(), forceWhiteText = false) }
                            }
                            ColorDot(0xFF7CFFB2.toInt(), selected = widget.textColorArgb == 0xFF7CFFB2.toInt(), label = "Green") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(textColorArgb = 0xFF7CFFB2.toInt(), forceWhiteText = false) }
                            }
                            ColorDot(0xFFFFC107.toInt(), selected = widget.textColorArgb == 0xFFFFC107.toInt(), label = "Amber") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(textColorArgb = 0xFFFFC107.toInt(), forceWhiteText = false) }
                            }
                            ColorDot(0xFFFF5252.toInt(), selected = widget.textColorArgb == 0xFFFF5252.toInt(), label = "Red") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(textColorArgb = 0xFFFF5252.toInt(), forceWhiteText = false) }
                            }
                        }
                    }

                    // TEXT TAB (Caption, Size slider, Center/Clear, Color)
                    3 -> {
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
                            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp)) },
                            trailingIcon = if (textValue.text.isNotEmpty()) {
                                {
                                    IconButton(
                                        onClick = {
                                            textValue = TextFieldValue("")
                                            lastCommittedText = ""
                                            actions.onBeginEdit()
                                            actions.onUpdate { it.copy(overlayText = "") }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) { Icon(Icons.Filled.Close, contentDescription = "Clear text", tint = subtleText, modifier = Modifier.size(16.dp)) }
                                }
                            } else null,
                            placeholder = { Text("Caption on widget (drag to move)", color = subtleText, fontSize = 12.sp) },
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = Color(0xFF355070),
                                cursorColor = activeGreen
                            )
                        )
                        EditorSlider(Icons.Filled.FormatSize, "Size", widget.overlayTextSizeSp.toFloat(), 8f..96f, "${widget.overlayTextSizeSp}sp", actions.onBeginEdit) { v ->
                            actions.onUpdate { it.copy(overlayTextSizeSp = v.roundToInt().coerceIn(8, 96)) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            ActionChip("Center", icon = Icons.Filled.CenterFocusStrong) {
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(overlayTextOffsetX = 0f, overlayTextOffsetY = 0f) }
                            }
                            ActionChip("Clear", icon = Icons.Filled.DeleteSweep, danger = widget.overlayText.isNotBlank(), enabled = widget.overlayText.isNotBlank()) {
                                textValue = TextFieldValue("")
                                lastCommittedText = ""
                                actions.onBeginEdit()
                                actions.onUpdate { it.copy(overlayText = "") }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Caption color", color = subtleText, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
                            ActionChip("Pick", icon = Icons.Filled.Palette, active = true) { colorPickerTarget = "overlay" }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            ColorDot(0xFFFFFFFF.toInt(), selected = widget.overlayTextColorArgb == 0xFFFFFFFF.toInt(), label = "White") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(overlayTextColorArgb = 0xFFFFFFFF.toInt()) }
                            }
                            ColorDot(0xFF000000.toInt(), selected = widget.overlayTextColorArgb == 0xFF000000.toInt(), label = "Black") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(overlayTextColorArgb = 0xFF000000.toInt()) }
                            }
                            ColorDot(0xFF7CFFB2.toInt(), selected = widget.overlayTextColorArgb == 0xFF7CFFB2.toInt(), label = "Green") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(overlayTextColorArgb = 0xFF7CFFB2.toInt()) }
                            }
                            ColorDot(0xFF00E5FF.toInt(), selected = widget.overlayTextColorArgb == 0xFF00E5FF.toInt(), label = "Cyan") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(overlayTextColorArgb = 0xFF00E5FF.toInt()) }
                            }
                            ColorDot(0xFFFFC107.toInt(), selected = widget.overlayTextColorArgb == 0xFFFFC107.toInt(), label = "Amber") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(overlayTextColorArgb = 0xFFFFC107.toInt()) }
                            }
                            ColorDot(0xFFFF5252.toInt(), selected = widget.overlayTextColorArgb == 0xFFFF5252.toInt(), label = "Red") {
                                actions.onBeginEdit(); actions.onUpdate { it.copy(overlayTextColorArgb = 0xFFFF5252.toInt()) }
                            }
                        }
                    }
                }

                // Bottom icon action bar.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E1622))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolbarIcon(Icons.Filled.Undo, "Undo", enabled = actions.canUndo, onClick = actions.onUndo)
                    ToolbarIcon(Icons.Filled.RestartAlt, "Reset") {
                        if (cropActive) onDiscardCrop()
                        actions.onBeginEdit()
                        actions.onUpdate { w ->
                            w.copy(
                                cropX = 0f, cropY = 0f, cropWidth = 1f, cropHeight = 1f,
                                cropModel = 2,
                                cropWinX = 0f, cropWinY = 0f, cropWinW = 1f, cropWinH = 1f,
                                contentOffsetXDp = 0f, contentOffsetYDp = 0f,
                                maskZoom = 1f, scaleContent = true,
                                backgroundMode = 0, backgroundColorArgb = null,
                                textColorArgb = null, forceWhiteText = false,
                                overlayText = "", overlayTextColorArgb = 0xFFFFFFFF.toInt(),
                                overlayTextSizeSp = 20, overlayTextOffsetX = 0f, overlayTextOffsetY = 0f,
                                opacity = 1f, rotationDeg = 0f, flipX = false, flipY = false, cornerRadiusDp = 0f,
                                previewZoom = 1f, previewPanX = 0f, previewPanY = 0f
                            )
                        }
                    }
                    ToolbarIcon(Icons.Filled.HelpOutline, "Help", onClick = actions.onToggleHelp)
                    if (isRefreshing) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = activeGreen, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        ToolbarIcon(Icons.Filled.Refresh, "Refresh", onClick = actions.onRefresh)
                    }
                    ToolbarIcon(Icons.Filled.DeleteOutline, "Remove", danger = true, onClick = actions.onRemove)
                }
            }
        }
    }
}
