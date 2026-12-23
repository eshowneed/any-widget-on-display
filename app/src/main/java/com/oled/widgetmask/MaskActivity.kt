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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.oled.widgetmask.ui.theme.OledWidgetMaskTheme
import com.oled.widgetmask.ui.PixelSkipOverlay
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.MaskWidget
import com.oled.widgetmask.widget.WidgetHostManager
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

    LaunchedEffect(Unit) { MaskPrefsRepo.ensureMigrated(context); com.oled.widgetmask.util.DebugLog.log("mask", "open widgets=${p?.widgets?.size ?: 0}") }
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
    var pendingRemoveId by remember { mutableStateOf<Long?>(null) }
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
        val contentBottomDp = visibleWidgets.maxOfOrNull { w -> w.offsetYDp + w.heightDp + 260f } ?: 0f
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
                                onResize = { nx, ny, nw, nh ->
                                    scope.launch {
                                        MaskPrefsRepo.updateWidget(context, widget.id) {
                                            it.copy(
                                                widthDp = nw.coerceIn(120, 1200),
                                                heightDp = nh.coerceIn(80, 1200),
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
    onResize: (xDp: Float, yDp: Float, widthDp: Int, heightDp: Int) -> Unit,
    onRemove: () -> Unit,
    onRefresh: () -> Unit,
    onToggleScaleContent: () -> Unit,
    onZoomChange: (factor: Float) -> Unit,
    onZoomReset: () -> Unit,
    onExitMask: () -> Unit,
    refreshNonce: Int = 0,
    isRefreshing: Boolean = false
) {
    val density = LocalDensity.current
    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
    // The host renders at the provider's native size; the resize handle changes only the
    // visual scale. This makes widget text and icons grow/shrink with the frame instead of
    // staying at their original sp size inside a bigger empty box.
    val baseWidth = info?.minWidth?.coerceAtLeast(120) ?: widget.widthDp
    val baseHeight = info?.minHeight?.coerceAtLeast(80) ?: widget.heightDp
    val hostView = remember(widget.appWidgetId, baseWidth, baseHeight, refreshNonce) {
        info?.let { hostManager.createHostView(it, widget.appWidgetId, baseWidth, baseHeight) }
    }

    DisposableEffect(hostView, baseWidth, baseHeight) {
        if (hostView != null) hostManager.updateSize(hostView, baseWidth, baseHeight)
        onDispose { }
    }

    val zoom = widget.maskZoom.coerceIn(0.5f, 3f)
    val frameWidthDp = (widget.widthDp * zoom).coerceIn(80f, 1400f)
    val frameHeightDp = (widget.heightDp * zoom).coerceIn(60f, 1400f)
    val xDp = widget.offsetXDp + nudgeX
    val yDp = widget.offsetYDp + nudgeY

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
        AndroidView(
            factory = { _ ->
                (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                hostView.apply {
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    // Prevent widget PendingIntent clicks from leaving the mask.
                    isClickable = false
                    isLongClickable = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                }
            },
            update = { view ->
                hostManager.updateSize(view, baseWidth, baseHeight)
                hostManager.applyWidgetStyle(view, widget.backgroundMode, widget.forceWhiteText)
                view.isClickable = false
                view.isLongClickable = false
                view.isFocusable = false
                view.isFocusableInTouchMode = false
            },
            // Crop changes only the visible window. scaleContent decides whether the
            // resize handle also grows/shrinks text and icons.
            modifier = Modifier
                .size(baseWidth.dp, baseHeight.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    val contentScaleX = if (widget.scaleContent) frameWidthDp / baseWidth else 1f
                    val contentScaleY = if (widget.scaleContent) frameHeightDp / baseHeight else 1f
                    val sx = contentScaleX / cropW
                    val sy = contentScaleY / cropH
                    scaleX = sx
                    scaleY = sy
                    translationX = -cropX * size.width * sx
                    translationY = -cropY * size.height * sy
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
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val dxDp = with(density) { dragAmount.x.toDp().value }
                                val dyDp = with(density) { dragAmount.y.toDp().value }
                                onMove(dxDp, dyDp)
                            }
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
        // Geometry is captured once per drag so async prefs writes during the drag
        // cannot skew the rectangle we are computing from.
        var start by remember(widget.id) { mutableStateOf<FloatArray?>(null) }
        var accDx by remember(widget.id) { mutableStateOf(0f) }
        var accDy by remember(widget.id) { mutableStateOf(0f) }

        fun commitCorner(corner: Int) {
            val s = start ?: return
            val sx = s[0]; val sy = s[1]; val sw = s[2]; val sh = s[3]
            val dx = accDx; val dy = accDy
            var nx = sx; var ny = sy; var nw = sw; var nh = sh
            when (corner) {
                1 -> { // top-left: right/bottom edges stay pinned
                    nw = (sw - dx).coerceIn(120f, 1200f)
                    nh = (sh - dy).coerceIn(80f, 1200f)
                    nx = sx + sw - nw
                    ny = sy + sh - nh
                }
                2 -> { // top-right: left/bottom edges stay pinned
                    nw = (sw + dx).coerceIn(120f, 1200f)
                    nh = (sh - dy).coerceIn(80f, 1200f)
                    ny = sy + sh - nh
                }
                3 -> { // bottom-left: right/top edges stay pinned
                    nw = (sw - dx).coerceIn(120f, 1200f)
                    nh = (sh + dy).coerceIn(80f, 1200f)
                    nx = sx + sw - nw
                }
                else -> { // bottom-right: left/top edges stay pinned
                    nw = (sw + dx).coerceIn(120f, 1200f)
                    nh = (sh + dy).coerceIn(80f, 1200f)
                }
            }
            onResize(nx, ny, nw.roundToInt(), nh.roundToInt())
        }

        fun cornerHandle(corner: Int, alignment: Alignment): Modifier = Modifier
            .align(alignment)
            .size(handleSize)
            .background(Color(0xFF4A90E2), RoundedCornerShape(4.dp))
            .pointerInput(widget.id) {
                detectDragGestures(
                    onDragStart = {
                        start = floatArrayOf(
                            widget.offsetXDp, widget.offsetYDp,
                            widget.widthDp.toFloat(), widget.heightDp.toFloat()
                        )
                        accDx = 0f
                        accDy = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accDx += with(density) { dragAmount.x.toDp().value }
                        accDy += with(density) { dragAmount.y.toDp().value }
                        commitCorner(corner)
                    },
                    onDragEnd = { start = null }
                )
            }

        // Unclipped overlay: four distinct corner handles plus the remove button.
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
            // Small action icons on the resize frame (beside the delete X).
            // Positioned outside the widget box so they don't cover content.
            val actionTop = if (yDp.dp >= 40.dp) (-36).dp else frameHeightDp.dp + 6.dp
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, actionTop.roundToPx()) },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Quick frame zoom (selected widget). Default/reset = size set in settings.
                Box(
                    modifier = Modifier
                        .size(handleSize)
                        .background(Color(0xCC101018), RoundedCornerShape(6.dp))
                        .border(1.dp, Color(0xFF4A90E2), RoundedCornerShape(6.dp))
                        .pointerInput(widget.id) { detectTapGestures(onTap = { onZoomChange(1f / 1.1f) }) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out frame", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Box(
                    modifier = Modifier
                        .size(handleSize)
                        .background(Color(0xCC101018), RoundedCornerShape(6.dp))
                        .border(1.dp, Color(0xFF4A90E2), RoundedCornerShape(6.dp))
                        .pointerInput(widget.id) { detectTapGestures(onTap = { onZoomChange(1.1f) }) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in frame", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Box(
                    modifier = Modifier
                        .size(handleSize)
                        .background(if (kotlin.math.abs(zoom - 1f) < 0.01f) Color(0x334A90E2) else Color(0xCC101018), RoundedCornerShape(6.dp))
                        .border(1.dp, Color(0xFF4A90E2), RoundedCornerShape(6.dp))
                        .pointerInput(widget.id) { detectTapGestures(onTap = { onZoomReset() }) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = "Reset to default size", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                // Scale type: frame only (keep native text/icon size).
                Box(
                    modifier = Modifier
                        .size(handleSize)
                        .background(
                            if (!widget.scaleContent) Color(0xFF4A90E2) else Color(0xCC101018),
                            RoundedCornerShape(6.dp)
                        )
                        .border(1.dp, Color(0xFF4A90E2), RoundedCornerShape(6.dp))
                        .pointerInput(widget.id, widget.scaleContent) {
                            detectTapGestures(onTap = { if (widget.scaleContent) onToggleScaleContent() })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CropFree,
                        contentDescription = "Frame only",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                // Scale type: scale content with frame.
                Box(
                    modifier = Modifier
                        .size(handleSize)
                        .background(
                            if (widget.scaleContent) Color(0xFF4A90E2) else Color(0xCC101018),
                            RoundedCornerShape(6.dp)
                        )
                        .border(1.dp, Color(0xFF4A90E2), RoundedCornerShape(6.dp))
                        .pointerInput(widget.id, widget.scaleContent) {
                            detectTapGestures(onTap = { if (!widget.scaleContent) onToggleScaleContent() })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ZoomIn,
                        contentDescription = "Scale content",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                // Manual refresh (best-effort; provider must handle ACTION_APPWIDGET_UPDATE).
                Box(
                    modifier = Modifier
                        .size(handleSize)
                        .background(Color(0xCC101018), RoundedCornerShape(6.dp))
                        .border(1.dp, if (isRefreshing) Color(0xFF7CFFB2) else Color(0xFF4A90E2), RoundedCornerShape(6.dp))
                        .pointerInput(widget.id, isRefreshing) {
                            detectTapGestures(onTap = { if (!isRefreshing) onRefresh() })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isRefreshing) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = Color(0xFF7CFFB2),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Force reload",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(handleSize)
                        .background(Color(0xFFE53935), RoundedCornerShape(6.dp))
                        .pointerInput(widget.id) {
                            detectTapGestures(onTap = { onRemove() })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "X", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
