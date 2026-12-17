package com.oled.widgetmask

import android.appwidget.AppWidgetHostView
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.oled.widgetmask.ui.theme.OledWidgetMaskTheme
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.MaskWidget
import com.oled.widgetmask.widget.WidgetHostManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

class MaskActivity : ComponentActivity() {
    private lateinit var hostManager: WidgetHostManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hostManager = WidgetHostManager(this)

        setContent {
            OledWidgetMaskTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    MaskScreen(
                        hostManager = hostManager,
                        onExit = { finish() },
                        onOpenSetup = {
                            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                            finish()
                        }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        hostManager.startListening()
    }

    override fun onStop() {
        super.onStop()
        hostManager.stopListening()
    }
}

@Composable
private fun MaskScreen(
    hostManager: WidgetHostManager,
    onExit: () -> Unit,
    onOpenSetup: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by MaskPrefsRepo.flow(context).collectAsState(initial = null)

    LaunchedEffect(Unit) { MaskPrefsRepo.ensureMigrated(context) }

    // Burn-in: horizontal only, tiny vertical (global).
    var nudgeIndex by remember { mutableLongStateOf(0L) }
    val p = prefs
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

    BackHandler { onExit() }

    val widgets = p?.widgets.orEmpty()
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var editMode by remember { mutableStateOf(false) }
    val density = LocalDensity.current

    LaunchedEffect(widgets.map { it.id }) {
        if (selectedId != null && widgets.none { it.id == selectedId }) selectedId = null
        if (widgets.isEmpty()) editMode = false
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
    LaunchedEffect(p?.maskScrollY) {
        val target = p?.maskScrollY ?: 0
        if (!restoredScroll) {
            scrollState.scrollTo(target)
            restoredScroll = true
        }
    }
    LaunchedEffect(scrollState) {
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
        val contentBottomDp = widgets.maxOfOrNull { w -> w.offsetYDp + w.heightDp + 260f } ?: 0f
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
                    .then(
                        if (editMode) {
                            Modifier.pointerInput(editMode, widgets, p?.burnInEnabled, nudgeIndex) {
                                detectTapGestures(
                                    onTap = { offset ->
                                        val x = with(density) { offset.x.toDp().value }
                                        val y = with(density) { offset.y.toDp().value }
                                        val hit = widgets.lastOrNull { w ->
                                            val nx = if (p?.burnInEnabled == true) horizontalNudgeDp else 0
                                            val ny = if (p?.burnInEnabled == true) verticalNudgeDp else 0
                                            val left = w.offsetXDp + nx
                                            val top = w.offsetYDp + ny
                                            x >= left && x <= left + w.widthDp && y >= top && y <= top + w.heightDp
                                        }
                                        selectedId = hit?.id
                                        if (hit == null) editMode = false
                                    },
                                    onLongPress = { offset ->
                                        val x = with(density) { offset.x.toDp().value }
                                        val y = with(density) { offset.y.toDp().value }
                                        val hit = widgets.lastOrNull { w ->
                                            val nx = if (p?.burnInEnabled == true) horizontalNudgeDp else 0
                                            val ny = if (p?.burnInEnabled == true) verticalNudgeDp else 0
                                            val left = w.offsetXDp + nx
                                            val top = w.offsetYDp + ny
                                            x >= left && x <= left + w.widthDp && y >= top && y <= top + w.heightDp
                                        }
                                        if (hit != null) {
                                            selectedId = hit.id
                                            editMode = true
                                        }
                                    },
                                    onDoubleTap = { onExit() }
                                )
                            }
                        } else {
                            // In view mode don't steal scroll; double-tap exit is on top bar / back.
                            Modifier
                        }
                    )
            ) {
                widgets.forEach { widget ->
                    key(widget.id, widget.appWidgetId) {
                        MaskWidgetItem(
                            hostManager = hostManager,
                            widget = widget,
                            selected = editMode && widget.id == selectedId,
                            nudgeX = if (p?.burnInEnabled == true) horizontalNudgeDp else 0,
                            nudgeY = if (p?.burnInEnabled == true) verticalNudgeDp else 0,
                            onMove = { dx, dy ->
                                scope.launch {
                                    MaskPrefsRepo.updateWidget(context, widget.id) {
                                        it.copy(offsetXDp = it.offsetXDp + dx, offsetYDp = it.offsetYDp + dy)
                                    }
                                }
                            },
                            onResize = { dw, dh ->
                                scope.launch {
                                    MaskPrefsRepo.updateWidget(context, widget.id) {
                                        it.copy(
                                            widthDp = (it.widthDp + dw.roundToInt()).coerceIn(120, 1200),
                                            heightDp = (it.heightDp + dh.roundToInt()).coerceIn(80, 1200)
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        if (p?.showHint == true) {
            Text(
                text = if (editMode) "Drag to move. Bottom-right handle to resize. Tap empty: lock. Double-tap: exit."
                else "Scroll to view. Tap Edit to move/resize. Double-tap top bar: exit.",
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                color = Color(0xFF222222),
                style = MaterialTheme.typography.labelSmall
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .background(Color(0xAA000000), RoundedCornerShape(8.dp)),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (editMode) {
                val selected = widgets.firstOrNull { it.id == selectedId }
                MaskAction("Add") { onOpenSetup() }
                MaskAction("Delete") {
                    val target = selected ?: return@MaskAction
                    scope.launch {
                        MaskPrefsRepo.removeWidget(context, target.id)
                        hostManager.deleteId(target.appWidgetId)
                        selectedId = null
                        editMode = widgets.size > 1
                    }
                }
                MaskAction("Done") {
                    selectedId = null
                    editMode = false
                }
            } else {
                MaskAction("Edit") { editMode = true }
                MaskAction("Add") { onOpenSetup() }
                MaskAction("Exit") { onExit() }
            }
        }
    }
}

@Composable
private fun BoxScope.MaskWidgetItem(
    hostManager: WidgetHostManager,
    widget: MaskWidget,
    selected: Boolean,
    nudgeX: Int,
    nudgeY: Int,
    onMove: (dxDp: Float, dyDp: Float) -> Unit,
    onResize: (dwDp: Float, dhDp: Float) -> Unit
) {
    val density = LocalDensity.current
    val hostView = remember(widget.appWidgetId) {
        val info = hostManager.getInfo(widget.appWidgetId)
        if (info != null) hostManager.createHostView(info, widget.appWidgetId, widget.widthDp, widget.heightDp) else null
    }

    DisposableEffect(hostView, widget.widthDp, widget.heightDp) {
        if (hostView != null) hostManager.updateSize(hostView, widget.widthDp, widget.heightDp)
        onDispose { }
    }

    if (hostView == null) {
        Text(
            text = "Missing widget #${widget.appWidgetId}. Open setup to re-add.",
            modifier = Modifier
                .align(Alignment.Center)
                .offset { IntOffset(widget.offsetXDp.dp.roundToPx(), widget.offsetYDp.dp.roundToPx()) }
                .padding(24.dp),
            color = Color(0xFF444444),
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }

    val xDp = widget.offsetXDp + nudgeX
    val yDp = widget.offsetYDp + nudgeY
    val framePadding = 10.dp
    val handleSize = 22.dp

    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset { IntOffset(xDp.dp.roundToPx(), yDp.dp.roundToPx()) }
    ) {
        Box(
            modifier = Modifier
                .then(if (selected) Modifier.padding(framePadding) else Modifier)
                .size(widget.widthDp.dp, widget.heightDp.dp)
                .then(
                    if (selected) Modifier.border(1.dp, Color(0xFF4A90E2), RoundedCornerShape(6.dp))
                    else Modifier
                )
        ) {
            AndroidView(
                factory = { ctx ->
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
                    hostManager.updateSize(view, widget.widthDp, widget.heightDp)
                    view.isClickable = false
                    view.isLongClickable = false
                    view.isFocusable = false
                    view.isFocusableInTouchMode = false
                },
                modifier = Modifier.fillMaxSize()
            )

            if (selected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                        .pointerInput(widget.id) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val dxDp = with(density) { dragAmount.x.toDp().value }
                                val dyDp = with(density) { dragAmount.y.toDp().value }
                                onMove(dxDp, dyDp)
                            }
                        }
                )
            }
        }

        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(handleSize)
                    .background(Color(0xFF4A90E2), RoundedCornerShape(4.dp))
                    .pointerInput(widget.id) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val dwDp = with(density) { dragAmount.x.toDp().value }
                            val dhDp = with(density) { dragAmount.y.toDp().value }
                            onResize(dwDp, dhDp)
                        }
                    }
            )
        }
    }
}

@Composable
private fun MaskAction(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(label, color = Color(0xFF4A90E2), style = MaterialTheme.typography.labelSmall)
    }
}


