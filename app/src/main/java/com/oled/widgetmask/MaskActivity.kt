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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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

class MaskActivity : ComponentActivity() {
    private lateinit var hostManager: WidgetHostManager
    @Volatile private var lockOnExitEnabled: Boolean = false
    @Volatile private var lockRequested: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the display awake while the mask is open (glanceable/prayer-time use case).
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        hostManager = WidgetHostManager(this)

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
        delay(900)
        if (refreshingWidgetId == id) refreshingWidgetId = null
    }

    // 1-minute widget data sync while the mask is open. Uses the exact same reload path
    // as the mask force-reload icon (provider update broadcast + fresh host view bound to
    // the latest RemoteViews), without background alarms that would drain battery all day.
    val autoSyncEnabled = p?.autoSyncEveryMinute ?: false
    LaunchedEffect(autoSyncEnabled, visibleWidgets.map { it.id to it.appWidgetId }) {
        if (!autoSyncEnabled || visibleWidgets.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(60_000L)
            visibleWidgets.forEach { w ->
                hostManager.reloadWidget(w.appWidgetId)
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
                                onSelect = {
                                    selectedId = widget.id
                                    editMode = true
                                },
                                onMove = { dx, dy ->
                                    scope.launch {
                                        MaskPrefsRepo.updateWidget(context, widget.id) {
                                            it.copy(offsetXDp = it.offsetXDp + dx, offsetYDp = it.offsetYDp + dy)
                                        }
                                    }
                                },
                                onResize = { nx, ny, nw, nh, zoomAtStart ->
                                    scope.launch {
                                        MaskPrefsRepo.updateWidget(context, widget.id) {
                                            it.copy(
                                                // nw/nh are displayed-frame dp at zoomAtStart; convert back to
                                                // settings size so maskZoom stays in sync and never jumps.
                                                widthDp = (nw / zoomAtStart).coerceIn(120f, 1200f).roundToInt(),
                                                heightDp = (nh / zoomAtStart).coerceIn(80f, 1200f).roundToInt(),
                                                offsetXDp = nx,
                                                offsetYDp = ny
                                            )
                                        }
                                    }
                                },
                                onRemove = { pendingRemoveId = widget.id },
                                onRefresh = {
                                    refreshingWidgetId = widget.id
                                    hostManager.reloadWidget(widget.appWidgetId)
                                    refreshNonces[widget.id] = (refreshNonces[widget.id] ?: 0) + 1
                                },
                                onToggleScaleContent = {
                                    scope.launch {
                                        MaskPrefsRepo.updateWidget(context, widget.id) {
                                            it.copy(scaleContent = !it.scaleContent)
                                        }
                                    }
                                },
                                onZoomChange = { factor ->
                                    scope.launch {
                                        MaskPrefsRepo.updateWidget(context, widget.id) {
                                            val next = (it.maskZoom * factor).coerceIn(0.5f, 3f)
                                            it.copy(maskZoom = next)
                                        }
                                    }
                                },
                                onZoomReset = {
                                    scope.launch {
                                        MaskPrefsRepo.updateWidget(context, widget.id) { it.copy(maskZoom = 1f) }
                                    }
                                },
                                onResetScaleMode = {
                                    scope.launch {
                                        MaskPrefsRepo.updateWidget(context, widget.id) { it.copy(scaleContent = true) }
                                    }
                                },
                                onToggleHelp = { showToolHelp = !showToolHelp },
                                onExitMask = exitMask,
                                refreshNonce = refreshNonces[widget.id] ?: 0,
                                isRefreshing = refreshingWidgetId == widget.id
                            )
                        }
                    }
                }

                // OLED power saver: black dither mask over the whole display.
                PixelSkipOverlay(percent = p?.pixelSkipPercent ?: 0)
            }
        }
        if (showToolHelp) MaskToolLegend(onDismiss = { showToolHelp = false })
    }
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
                    "ZOOM  (magnifier) — quick frame zoom" to null,
                    "  −  Zoom out frame" to "−",
                    "  +  Zoom in frame" to "+",
                    "  ↺  Reset zoom to the size set in Widget Control" to "↺",
                    "SCALE  (aspect ratio) — how the content reacts to resize" to null,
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
    onSelect: () -> Unit,
    onMove: (dxDp: Float, dyDp: Float) -> Unit,
    onResize: (xDp: Float, yDp: Float, widthDp: Float, heightDp: Float, zoomAtStart: Float) -> Unit,
    onRemove: () -> Unit,
    onRefresh: () -> Unit,
    onToggleScaleContent: () -> Unit,
    onZoomChange: (factor: Float) -> Unit,
    onZoomReset: () -> Unit,
    onResetScaleMode: () -> Unit,
    onToggleHelp: () -> Unit,
    onExitMask: () -> Unit,
    refreshNonce: Int = 0,
    isRefreshing: Boolean = false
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

    val zoom = widget.maskZoom.coerceIn(0.5f, 3f)
    val (prefFrameWidthDp, prefFrameHeightDp) = widget.displayFrameSize()
    // Live drag geometry keeps the frame glued to the finger even while DataStore writes
    // are in flight (fixes "widget scales but the frame sometimes does not move").
    var dragFrame by remember(widget.id) { mutableStateOf<FloatArray?>(null) }
    val activeX = dragFrame?.get(0) ?: widget.offsetXDp
    val activeY = dragFrame?.get(1) ?: widget.offsetYDp
    val frameWidthDp = dragFrame?.get(2) ?: prefFrameWidthDp
    val frameHeightDp = dragFrame?.get(3) ?: prefFrameHeightDp
    val xDp = activeX + nudgeX
    val yDp = activeY + nudgeY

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

    val handleSize = 26.dp
    val cropX = widget.cropX.coerceIn(0f, 1f)
    val cropY = widget.cropY.coerceIn(0f, 1f)
    val cropW = widget.cropWidth.coerceIn(0.05f, 1f)
    val cropH = widget.cropHeight.coerceIn(0.05f, 1f)

    // Frame, content and handles share exactly the same box, so the frame always follows
    // the widget when it moves or resizes. No extra padding is applied to the frame.
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset { IntOffset(xDp.dp.roundToPx(), yDp.dp.roundToPx()) }
            .size(frameWidthDp.dp, frameHeightDp.dp)
            .then(
                if (selected) Modifier.border(2.dp, Color(0xFF4A90E2), RoundedCornerShape(4.dp))
                else Modifier
            )
            .clipToBounds()
    ) {
        WidgetHostSurface(
            hostManager = hostManager,
            hostView = hostView,
            // Same uniform, exact-crop transform as Widget Control live preview and the
            // visual crop editor. No stretching or compacting of widget content.
            modifier = Modifier
                .size(baseWidth.dp, baseHeight.dp)
                .graphicsLayer {
                    val t = computeWidgetTransform(
                        baseW = baseWidth.toFloat(),
                        baseH = baseHeight.toFloat(),
                        frameW = frameWidthDp,
                        frameH = frameHeightDp,
                        scaleContent = widget.scaleContent,
                        cropX = cropX, cropY = cropY, cropW = cropW, cropH = cropH
                    )
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = t.scaleX
                    scaleY = t.scaleY
                    translationX = t.translationXDp * pxPerDp
                    translationY = t.translationYDp * pxPerDp
                },
            onUpdate = { view ->
                hostManager.applyWidgetStyle(view, widget.backgroundMode, widget.forceWhiteText)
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
                                    start = floatArrayOf(widget.offsetXDp, widget.offsetYDp, frameWidthDp, frameHeightDp)
                                    accDx = 0f; accDy = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    accDx += with(density) { dragAmount.x.toDp().value }
                                    accDy += with(density) { dragAmount.y.toDp().value }
                                    val s = start ?: return@detectDragGestures
                                    dragFrame = floatArrayOf(s[0] + accDx, s[1] + accDy, s[2], s[3])
                                },
                                onDragEnd = {
                                    if (accDx != 0f || accDy != 0f) onMove(accDx, accDy)
                                    dragFrame = null
                                    start = null
                                },
                                onDragCancel = { dragFrame = null; start = null }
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

    if (selected) {
        val handleSize = 26.dp
        var start: FloatArray? = null
        var dragZoom = zoom

        fun cornerGeometry(corner: Int, dx: Float, dy: Float): FloatArray {
            val s = start ?: return floatArrayOf(activeX, activeY, frameWidthDp, frameHeightDp)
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

        fun cornerHandle(corner: Int, alignment: Alignment): Modifier = Modifier
            .align(alignment)
            .size(handleSize)
            .background(Color(0xFF4A90E2), RoundedCornerShape(4.dp))
            .pointerInput(widget.id) {
                var accDx = 0f
                var accDy = 0f
                detectDragGestures(
                    onDragStart = {
                        // Capture the DISPLAYED frame (widthDp * maskZoom), never the raw
                        // settings width. Prevents the handle jumping back on the next touch.
                        dragZoom = zoom
                        start = floatArrayOf(widget.offsetXDp, widget.offsetYDp, frameWidthDp, frameHeightDp)
                        accDx = 0f; accDy = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accDx += with(density) { dragAmount.x.toDp().value }
                        accDy += with(density) { dragAmount.y.toDp().value }
                        dragFrame = cornerGeometry(corner, accDx, accDy)
                    },
                    onDragEnd = {
                        val g = cornerGeometry(corner, accDx, accDy)
                        if (accDx != 0f || accDy != 0f) {
                            onResize(g[0], g[1], g[2], g[3], dragZoom)
                        }
                        dragFrame = null
                        start = null
                    },
                    onDragCancel = { dragFrame = null; start = null }
                )
            }

        // Unclipped overlay: four corner handles + categorized photo-editor tool palette.
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(xDp.dp.roundToPx(), yDp.dp.roundToPx()) }
                .size(frameWidthDp.dp, frameHeightDp.dp)
        ) {
            Box(cornerHandle(1, Alignment.TopStart))
            Box(cornerHandle(2, Alignment.TopEnd))
            Box(cornerHandle(3, Alignment.BottomStart))
            Box(cornerHandle(4, Alignment.BottomEnd))

            MaskToolPalette(
                widget = widget,
                zoom = zoom,
                yDp = yDp,
                frameHeightDp = frameHeightDp,
                isRefreshing = isRefreshing,
                onZoomChange = onZoomChange,
                onZoomReset = onZoomReset,
                onToggleScaleContent = onToggleScaleContent,
                onResetScaleMode = onResetScaleMode,
                onRefresh = onRefresh,
                onRemove = onRemove,
                onToggleHelp = onToggleHelp
            )
        }
    }
}

@Composable
private fun BoxScope.MaskToolPalette(
    widget: MaskWidget,
    zoom: Float,
    yDp: Float,
    frameHeightDp: Float,
    isRefreshing: Boolean,
    onZoomChange: (Float) -> Unit,
    onZoomReset: () -> Unit,
    onToggleScaleContent: () -> Unit,
    onResetScaleMode: () -> Unit,
    onRefresh: () -> Unit,
    onRemove: () -> Unit,
    onToggleHelp: () -> Unit
) {
    var openCategory by remember(widget.id) { mutableStateOf(0) } // 0 none, 1 zoom, 2 scale
    val placeAbove = yDp >= 150f
    val subPanel: (@Composable () -> Unit)? = when (openCategory) {
        1 -> {
            {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xEE080C12))
                        .border(1.dp, Color(0xFF4A90E2), RoundedCornerShape(10.dp))
                        .padding(6.dp)
                ) {
                    MaskToolButton(Icons.Filled.Remove, "Zoom out frame", label = "Out", onClick = { onZoomChange(1f / 1.1f) })
                    MaskToolButton(Icons.Filled.Add, "Zoom in frame", label = "In", onClick = { onZoomChange(1.1f) })
                    MaskToolButton(
                        Icons.Filled.RestartAlt,
                        "Reset zoom to settings size",
                        label = "Reset",
                        active = kotlin.math.abs(zoom - 1f) < 0.01f,
                        onClick = onZoomReset
                    )
                }
            }
        }
        2 -> {
            {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xEE080C12))
                        .border(1.dp, Color(0xFF4A90E2), RoundedCornerShape(10.dp))
                        .padding(6.dp)
                ) {
                    MaskToolButton(
                        Icons.Filled.CropFree,
                        "Frame only: keep native text size",
                        label = "Frame",
                        active = !widget.scaleContent,
                        onClick = { if (widget.scaleContent) onToggleScaleContent() }
                    )
                    MaskToolButton(
                        Icons.Filled.PhotoSizeSelectLarge,
                        "Scale content: text grows with frame",
                        label = "Content",
                        active = widget.scaleContent,
                        onClick = { if (!widget.scaleContent) onToggleScaleContent() }
                    )
                    MaskToolButton(
                        icon = null,
                        contentDescription = "Reset scale mode to Scale content",
                        label = "Reset",
                        active = widget.scaleContent,
                        onClick = onResetScaleMode
                    )
                }
            }
        }
        else -> null
    }

    val topOffset = if (placeAbove) {
        if (subPanel == null) (-50).dp else (-106).dp
    } else {
        frameHeightDp.dp + 6.dp
    }
    Column(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .offset { IntOffset(0, topOffset.roundToPx()) },
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (placeAbove) subPanel?.invoke()
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            MaskToolButton(
                Icons.Filled.ZoomIn, "Zoom tools (expand)",
                active = openCategory == 1,
                onClick = { openCategory = if (openCategory == 1) 0 else 1 }
            )
            MaskToolButton(
                Icons.Filled.AspectRatio, "Scale tools (expand)",
                active = openCategory == 2,
                onClick = { openCategory = if (openCategory == 2) 0 else 2 }
            )
            MaskToolButton(
                Icons.Filled.Refresh, "Force reload widget",
                active = isRefreshing,
                enabled = !isRefreshing,
                onClick = onRefresh
            )
            MaskToolButton(Icons.Filled.Info, "Show tools guide", onClick = onToggleHelp)
            MaskToolButton(Icons.Filled.Close, "Remove widget", danger = true, onClick = onRemove)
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
        if (icon != null) {
            Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
        }
    }
}
