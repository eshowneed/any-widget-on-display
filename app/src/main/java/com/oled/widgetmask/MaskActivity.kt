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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.oled.widgetmask.widget.WidgetTransform
import com.oled.widgetmask.widget.computeWidgetTransform
import com.oled.widgetmask.widget.displayFrameBounds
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

    BackHandler { exitMask() }

    val widgets = p?.widgets.orEmpty()
    val visibleWidgets = remember(widgets) { widgets.filter { it.visible } }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var editMode by remember { mutableStateOf(false) }
    var showToolHelp by remember { mutableStateOf(false) }
    var pendingRemoveId by remember { mutableStateOf<Long?>(null) }
    // Interactive crop tool: tapping the Crop icon spawns a movable/resizable crop
    // frame centered on the canvas. Draft = normalized [x, y, w, h] over widget content.
    var cropToolActive by remember { mutableStateOf(false) }
    var cropDraft by remember { mutableStateOf<FloatArray?>(null) }

    LaunchedEffect(editMode) { if (!editMode) showToolHelp = false }
    LaunchedEffect(selectedId, editMode) {
        if (!editMode || selectedId == null) {
            cropToolActive = false
            cropDraft = null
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

    // Interactive crop frame (normalized over widget content).
    val defaultCropDraft = floatArrayOf(0.2f, 0.2f, 0.6f, 0.6f)
    fun startCropDraft() {
        cropDraft = defaultCropDraft.copyOf()
        cropToolActive = true
    }
    fun isCropDraftEdited(d: FloatArray?): Boolean = d != null && (
        abs(d[0] - defaultCropDraft[0]) > 0.001f ||
            abs(d[1] - defaultCropDraft[1]) > 0.001f ||
            abs(d[2] - defaultCropDraft[2]) > 0.001f ||
            abs(d[3] - defaultCropDraft[3]) > 0.001f
        )
    fun commitCropDraft(widget: MaskWidget) {
        val d = cropDraft ?: return
        val cw = d[2].coerceIn(0.05f, 1f)
        val ch = d[3].coerceIn(0.05f, 1f)
        applyWidgetEdit(widget) {
            it.copy(
                cropX = d[0].coerceIn(0f, 1f - cw),
                cropY = d[1].coerceIn(0f, 1f - ch),
                cropWidth = cw,
                cropHeight = ch
            )
        }
        cropToolActive = false
        cropDraft = null
    }
    fun discardCropDraft() {
        cropToolActive = false
        cropDraft = null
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
        onResize = { nx, ny, nw, nh, zoomAtStart ->
            if (!nx.isFinite() || !ny.isFinite() || !nw.isFinite() || !nh.isFinite() || !zoomAtStart.isFinite()) {
                return@MaskWidgetActions
            }
            val z = zoomAtStart.coerceIn(0.5f, 3f)
            val bounds = displayFrameBounds(z)
            val px = nx.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
            val py = ny.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)
            // Use the exact same bounds as displayFrameSize() so committed dragFrames
            // always converge with persisted prefs at every zoom level.
            val clampedW = nw.coerceIn(bounds[0], bounds[1])
            val clampedH = nh.coerceIn(bounds[2], bounds[3])
            val sw = (clampedW / z).coerceIn(80f, 1200f).roundToInt()
            val sh = (clampedH / z).coerceIn(60f, 1200f).roundToInt()
            val committedW = (sw * z).coerceIn(80f, 1400f)
            val committedH = (sh * z).coerceIn(60f, 1400f)
            dragFrames[widget.id] = floatArrayOf(px, py, committedW, committedH)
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
                                        val sw = visibleWidgets.firstOrNull { it.id == selectedId }
                                        if (cropToolActive && sw != null && isCropDraftEdited(cropDraft)) {
                                            commitCropDraft(sw)
                                        } else {
                                            discardCropDraft()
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
                                onCropDraftChange = { cropDraft = it },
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
                    cropDirty = isCropDraftEdited(cropDraft),
                    onStartCrop = { startCropDraft() },
                    onCropDraftChange = { cropDraft = it },
                    onApplyCrop = { commitCropDraft(selectedWidget) },
                    onDiscardCrop = { discardCropDraft() },
                    onClose = {
                        if (cropToolActive && isCropDraftEdited(cropDraft)) commitCropDraft(selectedWidget)
                        else discardCropDraft()
                        selectedId = null
                        editMode = false
                    }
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
                    "Drag the header bar to move the editor panel anywhere" to ":::",
                    "Collapse / Expand arrow — fold the panel to peek at the widget" to "⌄",
                    "Done — close the panel and lock the widget" to "✓",
                    "CROP — drag the cyan crop frame over the widget, pull corners to resize, Apply" to "Crop",
                    "TRANSFORM — zoom, Frame/Content scale, rotate, flip H/V & center align" to "Xfrm",
                    "LOOK — opacity, rounded corners, background & text/icon tint" to "Look",
                    "TEXT — caption text, size slider, color; drag caption on widget to move" to "Text",
                    "Bottom bar — Undo, Reset, Help, Refresh, Remove" to null,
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
    onDragActiveChange: (Boolean) -> Unit,
    onSelect: () -> Unit,
    onExitMask: () -> Unit,
    refreshNonce: Int = 0,
    cropPreview: Boolean = false,
    cropDraft: FloatArray? = null,
    onCropDraftChange: (FloatArray) -> Unit = {},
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
    // While the crop tool is open, show the full widget content fitted centered inside
    // the canvas so the crop frame can select any region of it. Applying the crop then
    // switches back to computeWidgetTransform (selected region fitted into the same canvas).
    val transform = if (cropPreview) {
        val fit = minOf(frameWidthDp / baseWidth.toFloat(), frameHeightDp / baseHeight.toFloat()).coerceAtLeast(0.01f)
        WidgetTransform(
            scaleX = fit,
            scaleY = fit,
            translationXDp = (frameWidthDp - baseWidth * fit) / 2f,
            translationYDp = (frameHeightDp - baseHeight * fit) / 2f
        )
    } else computeWidgetTransform(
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
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = if (widget.flipX) -1f else 1f
                    scaleY = if (widget.flipY) -1f else 1f
                },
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
        }

        if (editMode && !cropPreview) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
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
                                    // Baseline must ignore burn-in nudge; nudge is applied at render
                                    // time and must NOT be baked into persisted offsets (causes drift/jump).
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
                                    // Map rotated local drag back to screen/world coordinates so
                                    // moving a rotated widget always tracks the finger.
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
                                        // Commit the displayed position directly so prefs and
                                        // dragFrame match exactly (no post-release jump).
                                        latestOnDragFrameChange(floatArrayOf(nx, ny, s[2], s[3]))
                                        latestActions.onMove(nx, ny)
                                    } else {
                                        latestOnDragFrameChange(null)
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

        if (cropPreview && cropDraft != null) {
            CropToolFrame(
                canvasW = frameWidthDp,
                canvasH = frameHeightDp,
                contentW = baseWidth.toFloat(),
                contentH = baseHeight.toFloat(),
                draft = cropDraft!!,
                onDraftChange = onCropDraftChange
            )
        }
    }
}

/**
 * Interactive crop rectangle drawn inside the canvas (the mask frame) while the Crop
 * tool is active. Coordinates are canvas-local dp; the full widget content is rendered
 * underneath fitted and centered, so the crop frame can be dragged anywhere over it
 * and resized from its 4 corners. Draft is normalized [x, y, w, h] over widget content.
 */
@Composable
private fun BoxScope.CropToolFrame(
    canvasW: Float,
    canvasH: Float,
    contentW: Float,
    contentH: Float,
    draft: FloatArray,
    onDraftChange: (FloatArray) -> Unit
) {
    val density = LocalDensity.current
    val safeContentW = contentW.coerceAtLeast(1f)
    val safeContentH = contentH.coerceAtLeast(1f)
    val fit = minOf(canvasW / safeContentW, canvasH / safeContentH).coerceAtLeast(0.01f)
    val areaW = safeContentW * fit
    val areaH = safeContentH * fit
    val originX = (canvasW - areaW) / 2f
    val originY = (canvasH - areaH) / 2f
    val rectX = originX + draft[0] * areaW
    val rectY = originY + draft[1] * areaH
    val rectW = (draft[2] * areaW).coerceAtLeast(8f)
    val rectH = (draft[3] * areaH).coerceAtLeast(8f)
    val cyan = Color(0xFF00E5FF)
    val dim = Color.Black.copy(alpha = 0.62f)
    val minNorm = 0.05f

    // Dim everything outside the crop selection.
    Box(Modifier.offset(0f.dp, 0f.dp).size(canvasW.dp, (rectY.coerceAtLeast(0f)).dp).background(dim))
    Box(Modifier.offset(0f.dp, (rectY + rectH).coerceAtMost(canvasH).dp).size(canvasW.dp, (canvasH - rectY - rectH).coerceAtLeast(0f).dp).background(dim))
    Box(Modifier.offset(0f.dp, rectY.coerceAtLeast(0f).dp).size((rectX.coerceAtLeast(0f)).dp, rectH.dp).background(dim))
    Box(Modifier.offset((rectX + rectW).coerceAtMost(canvasW).dp, rectY.coerceAtLeast(0f).dp).size((canvasW - rectX - rectW).coerceAtLeast(0f).dp, rectH.dp).background(dim))

    // Draggable interior moves the entire crop frame over the widget.
    Box(
        modifier = Modifier
            .offset(rectX.dp, rectY.dp)
            .size(rectW.dp, rectH.dp)
            .border(2.dp, cyan, RoundedCornerShape(3.dp))
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
            .pointerInput(Unit) {
                var start: FloatArray? = null
                var accX = 0f
                var accY = 0f
                detectDragGestures(
                    onDragStart = {
                        start = draft.copyOf()
                        accX = 0f; accY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val s = start ?: return@detectDragGestures
                        accX += with(density) { dragAmount.x.toDp().value } / areaW
                        accY += with(density) { dragAmount.y.toDp().value } / areaH
                        onDraftChange(
                            floatArrayOf(
                                (s[0] + accX).coerceIn(0f, 1f - s[2]),
                                (s[1] + accY).coerceIn(0f, 1f - s[3]),
                                s[2], s[3]
                            )
                        )
                    },
                    onDragEnd = { start = null },
                    onDragCancel = { start = null }
                )
            }
    )

    // 4 corner resize handles; each pins the opposite corner in widget coordinates.
    val corners = listOf(
        0 to Offset(rectX, rectY),
        1 to Offset(rectX + rectW, rectY),
        2 to Offset(rectX, rectY + rectH),
        3 to Offset(rectX + rectW, rectY + rectH)
    )
    corners.forEach { (corner, pos) ->
        val signX = if (corner == 0 || corner == 2) -1f else 1f
        val signY = if (corner == 0 || corner == 1) -1f else 1f
        Box(
            modifier = Modifier
                .offset((pos.x - 22f).dp, (pos.y - 22f).dp)
                .size(44.dp)
                .pointerInput(corner) { detectTapGestures(onTap = {}) }
                .pointerInput(corner) {
                    var start: FloatArray? = null
                    var accX = 0f
                    var accY = 0f
                    detectDragGestures(
                        onDragStart = {
                            start = draft.copyOf()
                            accX = 0f; accY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val s = start ?: return@detectDragGestures
                            accX += with(density) { dragAmount.x.toDp().value } / areaW
                            accY += with(density) { dragAmount.y.toDp().value } / areaH
                            val right = (s[0] + s[2]).coerceIn(0f, 1f)
                            val bottom = (s[1] + s[3]).coerceIn(0f, 1f)
                            val left = s[0].coerceIn(0f, 1f)
                            val top = s[1].coerceIn(0f, 1f)
                            val nx = if (signX > 0) (right + accX).coerceIn(left + minNorm, 1f) else (left + accX).coerceIn(0f, right - minNorm)
                            val ny = if (signY > 0) (bottom + accY).coerceIn(top + minNorm, 1f) else (top + accY).coerceIn(0f, bottom - minNorm)
                            onDraftChange(
                                floatArrayOf(
                                    minOf(left, nx),
                                    minOf(top, ny),
                                    (maxOf(right, nx) - minOf(left, nx)).coerceAtLeast(minNorm),
                                    (maxOf(bottom, ny) - minOf(top, ny)).coerceAtLeast(minNorm)
                                )
                            )
                        },
                        onDragEnd = { start = null },
                        onDragCancel = { start = null }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.8f))
                    .border(2.dp, cyan, RoundedCornerShape(4.dp))
            )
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
        val bounds = displayFrameBounds(dragZoom)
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

    // While the crop tool is active, the crop rectangle owns all canvas touches, so
    // the frame border/corner handles are suppressed (the editor panel stays available).
    if (!cropActive) {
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
        corners.forEach { (id, pos) -> cornerHandle(id, pos) }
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
                    // CROP TAB — direct-manipulation crop frame on the canvas
                    0 -> {
                        Text(
                            "Drag the cyan frame over the widget to choose what stays; pull its corners to resize.",
                            color = subtleText,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            maxLines = 2
                        )
                        val d = if (cropActive) cropDraft ?: floatArrayOf(0.2f, 0.2f, 0.6f, 0.6f)
                        else floatArrayOf(widget.cropX, widget.cropY, widget.cropWidth, widget.cropHeight)
                        val contentAspect = contentSize.first / contentSize.second.coerceAtLeast(1f)
                        fun setDraft(next: FloatArray) {
                            if (!cropActive) onStartCrop()
                            onCropDraftChange(next)
                        }
                        fun setAspect(targetRatio: Float?) {
                            var cw = d[2]
                            var ch = if (targetRatio == null) 1f else (cw * contentAspect) / targetRatio
                            if (ch > 1f) {
                                ch = 1f
                                cw = if (targetRatio == null) 1f else (targetRatio * ch / contentAspect).coerceAtMost(1f)
                            }
                            val centerX = d[0] + d[2] / 2f
                            val centerY = d[1] + d[3] / 2f
                            setDraft(
                                floatArrayOf(
                                    (centerX - cw / 2f).coerceIn(0f, (1f - cw).coerceAtLeast(0f)),
                                    (centerY - ch / 2f).coerceIn(0f, (1f - ch).coerceAtLeast(0f)),
                                    cw.coerceIn(0.05f, 1f),
                                    ch.coerceIn(0.05f, 1f)
                                )
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                            ActionChip("Full", icon = Icons.Filled.CropFree, active = d[2] > 0.995f && d[3] > 0.995f) {
                                setDraft(floatArrayOf(0f, 0f, 1f, 1f))
                            }
                            ActionChip("1:1", icon = Icons.Filled.CropSquare) { setAspect(1f) }
                            ActionChip("16:9", icon = Icons.Filled.Crop169) { setAspect(16f / 9f) }
                            ActionChip("4:3", icon = Icons.Filled.CropLandscape) { setAspect(4f / 3f) }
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
                            ActionChip("Open crop frame", icon = Icons.Filled.Crop, active = true) { onStartCrop() }
                        }
                        Text(
                            "${if (cropActive) "Selection" else "Current crop"} ${(d[2] * 100).roundToInt()}% × ${(d[3] * 100).roundToInt()}% of widget",
                            color = activeGreen,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp
                        )
                    }

                    // TRANSFORM TAB (Zoom, Scale Mode, Rotate, Flip, Align)
                    1 -> {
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
                    }

                    // LOOK TAB (Opacity, Corners, Background, Tint)
                    2 -> {
                        EditorSlider(Icons.Filled.Opacity, "Opacity", widget.opacity, 0.1f..1f, "${(widget.opacity * 100).roundToInt()}%", actions.onBeginEdit) { v ->
                            actions.onUpdate { it.copy(opacity = v.coerceIn(0.1f, 1f)) }
                        }
                        EditorSlider(Icons.Filled.RoundedCorner, "Corners", widget.cornerRadiusDp, 0f..48f, "${widget.cornerRadiusDp.roundToInt()}dp", actions.onBeginEdit) { v ->
                            actions.onUpdate { it.copy(cornerRadiusDp = v.coerceIn(0f, 48f)) }
                        }
                        Text("Background", color = subtleText, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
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
                        Text("Text / icon tint", color = subtleText, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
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
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            ColorDot(0xFFFFFFFF.toInt(), selected = widget.overlayTextColorArgb == 0xFFFFFFFF.toInt(), label = "White") {
                                actions.onUpdate { it.copy(overlayTextColorArgb = 0xFFFFFFFF.toInt()) }
                            }
                            ColorDot(0xFF000000.toInt(), selected = widget.overlayTextColorArgb == 0xFF000000.toInt(), label = "Black") {
                                actions.onUpdate { it.copy(overlayTextColorArgb = 0xFF000000.toInt()) }
                            }
                            ColorDot(0xFF7CFFB2.toInt(), selected = widget.overlayTextColorArgb == 0xFF7CFFB2.toInt(), label = "Green") {
                                actions.onUpdate { it.copy(overlayTextColorArgb = 0xFF7CFFB2.toInt()) }
                            }
                            ColorDot(0xFF00E5FF.toInt(), selected = widget.overlayTextColorArgb == 0xFF00E5FF.toInt(), label = "Cyan") {
                                actions.onUpdate { it.copy(overlayTextColorArgb = 0xFF00E5FF.toInt()) }
                            }
                            ColorDot(0xFFFFC107.toInt(), selected = widget.overlayTextColorArgb == 0xFFFFC107.toInt(), label = "Amber") {
                                actions.onUpdate { it.copy(overlayTextColorArgb = 0xFFFFC107.toInt()) }
                            }
                            ColorDot(0xFFFF5252.toInt(), selected = widget.overlayTextColorArgb == 0xFFFF5252.toInt(), label = "Red") {
                                actions.onUpdate { it.copy(overlayTextColorArgb = 0xFFFF5252.toInt()) }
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
                        actions.onBeginEdit()
                        actions.onUpdate { w ->
                            w.copy(
                                cropX = 0f, cropY = 0f, cropWidth = 1f, cropHeight = 1f,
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
