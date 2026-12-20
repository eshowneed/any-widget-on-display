package com.oled.widgetmask

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import com.oled.widgetmask.ui.theme.OledPalette
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.MaskWidget
import com.oled.widgetmask.widget.WidgetHostManager
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    hostManager: WidgetHostManager,
    onEnterMask: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by MaskPrefsRepo.flow(context).collectAsState(initial = null)

    var pendingWidgetId by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendingAppWidgetInfo by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var showCropDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var pendingRemoveId by remember { mutableStateOf<Long?>(null) }
    var providers by remember { mutableStateOf<List<AppWidgetProviderInfo>>(emptyList()) }
    var selectedWidgetId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) { MaskPrefsRepo.ensureMigrated(context) }

    fun clearPending() {
        pendingWidgetId = null
        pendingAppWidgetInfo = null
    }

    fun addBoundWidget(appWidgetId: Int, info: AppWidgetProviderInfo?) {
        val resolved = info ?: hostManager.getInfo(appWidgetId)
        if (resolved == null) {
            hostManager.deleteId(appWidgetId)
            Toast.makeText(context, "Could not load widget info. Please try again.", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            MaskPrefsRepo.addWidget(
                context = context,
                appWidgetId = appWidgetId,
                widthDp = resolved.minWidth.coerceAtLeast(120).dpToApproxDp(),
                heightDp = resolved.minHeight.coerceAtLeast(80).dpToApproxDp()
            )
        }
    }

    val configureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val returnedId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val appWidgetId = if (returnedId != AppWidgetManager.INVALID_APPWIDGET_ID) returnedId else pendingWidgetId
        val info = pendingAppWidgetInfo ?: appWidgetId?.let { hostManager.getInfo(it) }
        clearPending()

        if (appWidgetId == null || appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            Toast.makeText(context, "Widget setup was cancelled.", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }

        if (result.resultCode == Activity.RESULT_OK) {
            addBoundWidget(appWidgetId, info)
        } else {
            hostManager.deleteId(appWidgetId)
            Toast.makeText(context, "Widget setup was cancelled.", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchConfigure(appWidgetId: Int, info: AppWidgetProviderInfo) {
        val configure = info.configure
        if (configure == null) {
            addBoundWidget(appWidgetId, info)
            return
        }
        pendingWidgetId = appWidgetId
        pendingAppWidgetInfo = info
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configure
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        runCatching {
            configureLauncher.launch(intent)
        }.onFailure {
            clearPending()
            // Some widgets expose non-exported or incompatible configure activities;
            // keep the bound widget if valid instead of silently dropping it.
            if (hostManager.getInfo(appWidgetId) != null) {
                addBoundWidget(appWidgetId, info)
            } else {
                hostManager.deleteId(appWidgetId)
                Toast.makeText(context, "Could not open widget configuration.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val bindLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val returnedId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val appWidgetId = if (returnedId != AppWidgetManager.INVALID_APPWIDGET_ID) returnedId else pendingWidgetId
        val info = pendingAppWidgetInfo ?: appWidgetId?.let { hostManager.getInfo(it) }
        clearPending()

        if (appWidgetId == null || appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            Toast.makeText(context, "Widget permission was cancelled.", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }

        if (result.resultCode == Activity.RESULT_OK) {
            val resolvedInfo = hostManager.getInfo(appWidgetId) ?: info
            if (resolvedInfo == null) {
                hostManager.deleteId(appWidgetId)
                Toast.makeText(context, "Could not bind widget. Please try again.", Toast.LENGTH_SHORT).show()
            } else if (resolvedInfo.configure != null) {
                launchConfigure(appWidgetId, resolvedInfo)
            } else {
                addBoundWidget(appWidgetId, resolvedInfo)
            }
        } else {
            hostManager.deleteId(appWidgetId)
            Toast.makeText(context, "Widget permission was denied.", Toast.LENGTH_SHORT).show()
        }
    }

    fun bindAndMaybeConfigure(info: AppWidgetProviderInfo) {
        val appWidgetId = hostManager.allocateId()
        val bound = hostManager.canBind(appWidgetId, info.provider)
        if (!bound) {
            pendingWidgetId = appWidgetId
            pendingAppWidgetInfo = info
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
                }
            }
            runCatching {
                bindLauncher.launch(bindIntent)
            }.onFailure {
                clearPending()
                hostManager.deleteId(appWidgetId)
                Toast.makeText(context, "Could not request widget permission.", Toast.LENGTH_SHORT).show()
            }
            return
        }

        launchConfigure(appWidgetId, info)
    }

    fun refreshProviders() {
        providers = hostManager.installedProviders()
            .sortedBy { providerLabel(context, it).lowercase() }
    }

    fun openPicker() {
        refreshProviders()
        showPicker = true
    }

    val p = prefs
    val widgets = p?.widgets.orEmpty()
    val selected = widgets.firstOrNull { it.id == selectedWidgetId } ?: widgets.lastOrNull()
    val pendingRemove = widgets.firstOrNull { it.id == pendingRemoveId }

    val listState = rememberLazyListState()
    var restoredSetupScroll by remember { mutableStateOf(false) }
    LaunchedEffect(p?.setupScrollIndex, p?.setupScrollOffset) {
        val pref = p ?: return@LaunchedEffect
        if (!restoredSetupScroll) {
            if (pref.setupScrollIndex != 0 || pref.setupScrollOffset != 0) {
                listState.scrollToItem(pref.setupScrollIndex, pref.setupScrollOffset)
            }
            restoredSetupScroll = true
        }
    }
    LaunchedEffect(listState, restoredSetupScroll) {
        if (!restoredSetupScroll) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { (index, offset) -> MaskPrefsRepo.setSetupScroll(context, index, offset) }
    }

    if (showPicker) {
        WidgetPickerDialog(
            providers = providers,
            onDismiss = { showPicker = false },
            onRefresh = { refreshProviders() },
            onPick = { info ->
                showPicker = false
                bindAndMaybeConfigure(info)
            }
        )
    }

    if (showCropDialog && selected != null) {
        WidgetCropStylingDialog(
            widget = selected,
            hostManager = hostManager,
            onDismiss = { showCropDialog = false },
            onApply = { cx, cy, cw, ch, bgMode, whiteText ->
                scope.launch {
                    MaskPrefsRepo.updateWidget(context, selected.id) {
                        it.copy(
                            cropX = cx,
                            cropY = cy,
                            cropWidth = cw,
                            cropHeight = ch,
                            backgroundMode = bgMode,
                            forceWhiteText = whiteText
                        )
                    }
                }
                showCropDialog = false
            }
        )
    }

    if (showSettingsDialog && selected != null) {
        WidgetSettingsDialog(
            widget = selected,
            hostManager = hostManager,
            onDismiss = { showSettingsDialog = false },
            onOpenCrop = {
                showSettingsDialog = false
                showCropDialog = true
            },
            onApply = { wDp, hDp, xDp, yDp, cx, cy, cw, ch, bgMode, whiteText, scaleContent ->
                scope.launch {
                    MaskPrefsRepo.updateWidget(context, selected.id) {
                        it.copy(
                            widthDp = wDp.coerceIn(120, 720),
                            heightDp = hDp.coerceIn(80, 720),
                            offsetXDp = xDp,
                            offsetYDp = yDp,
                            cropX = cx,
                            cropY = cy,
                            cropWidth = cw,
                            cropHeight = ch,
                            backgroundMode = bgMode,
                            forceWhiteText = whiteText,
                            scaleContent = scaleContent
                        )
                    }
                }
                showSettingsDialog = false
            }
        )
    }

    if (pendingRemove != null) {
        val removeLabel = hostManager.getInfo(pendingRemove.appWidgetId)?.let { providerLabel(context, it) }
            ?: "Widget #${pendingRemove.appWidgetId}"
        AlertDialog(
            onDismissRequest = { pendingRemoveId = null },
            title = { Text("Remove widget?") },
            text = { Text("Remove \"$removeLabel\" from the mask? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    val target = pendingRemove ?: return@TextButton
                    pendingRemoveId = null
                    scope.launch {
                        MaskPrefsRepo.removeWidget(context, target.id)
                        hostManager.deleteId(target.appWidgetId)
                        if (selectedWidgetId == target.id) selectedWidgetId = null
                    }
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveId = null }) { Text("Cancel") }
            }
        )
    }

    val visibleCount = widgets.count { it.visible }
    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(OledPalette.Cyan)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "OLED // CONTROL DECK",
                            style = MaterialTheme.typography.titleSmall,
                            color = OledPalette.Cyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OledPalette.TextDim,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OledPalette.PanelDeep,
                    titleContentColor = OledPalette.Cyan
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF050A10), Color.Black, Color(0xFF080610))
                    )
                )
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(OledPalette.PanelElevated, Color(0xFF07131B))
                        )
                    )
                    .border(1.dp, OledPalette.Border, RoundedCornerShape(20.dp))
                    .padding(18.dp)
            ) {
                Column {
                    Text(
                        text = "ANY WIDGET. ON DISPLAY.",
                        style = MaterialTheme.typography.labelMedium,
                        color = OledPalette.Cyan,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Pure-black OLED stage",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Compose your widget array, tune each module, then enter the fullscreen mask.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OledPalette.TextDim
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusChip("$visibleCount VISIBLE", OledPalette.Green)
                        StatusChip("${widgets.size} MODULES", OledPalette.Violet)
                    }
                    Spacer(Modifier.height(14.dp))
                    val ctaEnabled = widgets.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (ctaEnabled) {
                                    Brush.horizontalGradient(
                                        listOf(OledPalette.Cyan, OledPalette.Blue)
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(OledPalette.Panel, OledPalette.Panel)
                                    )
                                }
                            )
                            .border(
                                1.dp,
                                if (ctaEnabled) OledPalette.Cyan else OledPalette.Border,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(enabled = ctaEnabled, onClick = onEnterMask),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (ctaEnabled) "ENTER DISPLAY MODE" else "ADD A WIDGET TO START",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (ctaEnabled) Color.Black else OledPalette.TextDim,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Build ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · scroll position is remembered",
                        style = MaterialTheme.typography.labelSmall,
                        color = OledPalette.TextDim
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("WIDGET ARRAY")
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = { openPicker() }) { Text("+ ADD WIDGET") }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Each card shows a live preview. Tap to focus, eye to hide, sliders to tune, trash to remove.",
                style = MaterialTheme.typography.bodySmall,
                color = OledPalette.TextDim
            )

            Spacer(Modifier.height(12.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(widgets, key = { _, item -> item.id }) { index, item ->
                    val info = hostManager.getInfo(item.appWidgetId)
                    WidgetRow(
                        index = index,
                        widget = item,
                        hostManager = hostManager,
                        label = info?.let { providerLabel(context, it) } ?: "Widget #${item.appWidgetId}",
                        selected = item.id == selected?.id,
                        onSelect = { selectedWidgetId = item.id },
                        onToggleVisible = {
                            val id = item.id
                            scope.launch { MaskPrefsRepo.updateWidget(context, id) { it.copy(visible = !it.visible) } }
                        },
                        onOpenSettings = {
                            selectedWidgetId = item.id
                            showSettingsDialog = true
                        },
                        onRemove = { pendingRemoveId = item.id }
                    )
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    SectionLabel("DISPLAY ENGINE")
                    Spacer(Modifier.height(8.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OledPalette.Panel),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Burn-in mitigation",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "Micro-shifts widgets on a timer to reduce static OLED wear.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OledPalette.TextDim
                                )
                            }
                            Switch(
                                checked = p?.burnInEnabled ?: true,
                                onCheckedChange = { checked -> scope.launch { MaskPrefsRepo.setBurnIn(context, checked) } }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Mask: long-press to edit, drag to move, blue handle to resize, red X to remove. Tap empty space to lock; double-tap to exit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OledPalette.TextDim
                    )
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun WidgetRow(
    index: Int,
    widget: MaskWidget,
    hostManager: WidgetHostManager,
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    onToggleVisible: () -> Unit,
    onOpenSettings: () -> Unit,
    onRemove: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (selected) 14.dp else 2.dp,
                shape = shape,
                ambientColor = OledPalette.Cyan.copy(alpha = 0.25f),
                spotColor = OledPalette.Cyan.copy(alpha = 0.25f)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) OledPalette.Cyan else OledPalette.Border,
                shape = shape
            )
            .clickable(onClick = onSelect),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) OledPalette.PanelElevated else OledPalette.Panel
        ),
        shape = shape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val previewWidth = 124.dp
            val previewHeight = (124f * widget.heightDp / widget.widthDp).coerceIn(70f, 132f).dp
            Box(
                modifier = Modifier
                    .size(previewWidth, previewHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .border(1.dp, OledPalette.Border, RoundedCornerShape(12.dp))
                    .alpha(if (widget.visible) 1f else 0.35f)
            ) {
                WidgetPreview(widget = widget, hostManager = hostManager, modifier = Modifier.fillMaxSize())
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${index + 1}. $label",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip(
                        text = if (widget.visible) "VISIBLE" else "HIDDEN",
                        color = if (widget.visible) OledPalette.Green else OledPalette.TextDim
                    )
                    StatusChip("${widget.widthDp}×${widget.heightDp}dp", OledPalette.Violet)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Position  X ${widget.offsetXDp.roundToInt()} · Y ${widget.offsetYDp.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Crop ${(widget.cropWidth * 100).roundToInt()}×${(widget.cropHeight * 100).roundToInt()}%" +
                        "  ·  ${backgroundModeLabel(widget.backgroundMode)}" +
                        "  ·  ${if (widget.scaleContent) "scaled" else "frame-only"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onToggleVisible) {
                    Icon(
                        imageVector = if (widget.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        contentDescription = if (widget.visible) "Hide on display" else "Show on display",
                        tint = if (widget.visible) OledPalette.Green else OledPalette.TextDim
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = "Widget settings",
                        tint = OledPalette.Cyan
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Remove widget",
                        tint = OledPalette.Danger
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetPreview(
    widget: MaskWidget,
    hostManager: WidgetHostManager,
    modifier: Modifier = Modifier,
    showCropOutline: Boolean = false
) {
    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
    BoxWithConstraints(modifier = modifier.clipToBounds().background(Color.Black)) {
        if (info == null || maxWidth < 40.dp || maxHeight < 32.dp) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "NO SIGNAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim
                )
            }
        } else {
            // Render at the provider's native size so text/icons keep their real proportions,
            // then fit the whole widget into the preview with one uniform scale. Crop never
            // changes this scale - it is only drawn as a thin outline when requested.
            val nativeW = info.minWidth.coerceIn(80, 800)
            val nativeH = info.minHeight.coerceIn(40, 600)
            val fit = minOf(maxWidth.value / nativeW, maxHeight.value / nativeH, 1.5f)
                .coerceAtLeast(0.05f)
            val viewW = (nativeW * fit).dp
            val viewH = (nativeH * fit).dp
            val hostView = remember(widget.appWidgetId, nativeW, nativeH) {
                hostManager.createHostView(info, widget.appWidgetId, nativeW, nativeH)
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AndroidView(
                    factory = { _ ->
                        (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                        hostView.apply {
                            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                            isClickable = false
                            isLongClickable = false
                            isFocusable = false
                            isFocusableInTouchMode = false
                        }
                    },
                    update = { view ->
                        // Keep this preview live even if a dialog created a newer host view.
                        hostManager.refreshHostView(view, widget.appWidgetId)
                        hostManager.updateSize(view, nativeW, nativeH)
                        hostManager.applyWidgetStyle(view, widget.backgroundMode, widget.forceWhiteText)
                        view.isClickable = false
                        view.isLongClickable = false
                        view.isFocusable = false
                        view.isFocusableInTouchMode = false
                    },
                    modifier = Modifier.size(viewW, viewH)
                )
                if (showCropOutline && (widget.cropX > 0f || widget.cropY > 0f ||
                        widget.cropWidth < 1f || widget.cropHeight < 1f)
                ) {
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (widget.cropX.coerceIn(0f, 1f) * viewW.value).dp.roundToPx(),
                                    (widget.cropY.coerceIn(0f, 1f) * viewH.value).dp.roundToPx()
                                )
                            }
                            .size(
                                (widget.cropWidth.coerceIn(0.05f, 1f) * viewW.value).dp,
                                (widget.cropHeight.coerceIn(0.05f, 1f) * viewH.value).dp
                            )
                            .border(1.dp, OledPalette.Cyan)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SectionLabel(text: String, accent: Color = OledPalette.Cyan) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = OledPalette.TextDim,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = OledPalette.Cyan,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange)
    }
}

@Composable
private fun WidgetPickerDialog(
    providers: List<AppWidgetProviderInfo>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onPick: (AppWidgetProviderInfo) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }

    // Search by widget label, app label, or component name.
    val filtered = remember(providers, query) {
        val q = query.trim()
        if (q.isEmpty()) providers
        else providers.filter { info ->
            providerLabel(context, info).contains(q, ignoreCase = true) ||
                providerAppLabel(context, info).contains(q, ignoreCase = true) ||
                info.provider.flattenToShortString().contains(q, ignoreCase = true)
        }
    }

    // Group by the owning app so a long provider list stays navigable.
    val groups = remember(filtered) {
        filtered
            .groupBy { providerAppLabel(context, it) }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
            .mapValues { entry -> entry.value.sortedBy { providerLabel(context, it).lowercase() } }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a widget") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Showing ${filtered.size} of ${providers.size} providers, grouped by app.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search widgets") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRefresh) { Text("Refresh") }
                }
                Spacer(Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Text(
                        if (providers.isEmpty()) {
                            "No widget providers found. Make sure the widget's app is installed and enabled."
                        } else {
                            "No widgets match \"$query\"."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(420.dp)) {
                        groups.forEach { (appLabel, infos) ->
                            item(key = "header:$appLabel") {
                                Text(
                                    text = appLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                                Divider()
                            }
                            items(infos, key = { it.provider.flattenToShortString() }) { info ->
                                WidgetProviderRow(info = info, onClick = { onPick(info) })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun WidgetProviderRow(
    info: AppWidgetProviderInfo,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val pm = context.packageManager
    val label = remember(info.provider) { providerLabel(context, info) }
    val description = remember(info.provider) { providerDescription(info) }
    val iconBitmap = remember(info.provider) {
        val drawable = info.loadIcon(context, android.util.DisplayMetrics.DENSITY_DEFAULT)
            ?: runCatching { pm.getApplicationIcon(info.provider.packageName) }.getOrNull()
        drawable?.toBitmap(width = 96, height = 96)?.asImageBitmap()
    }
    val previewBitmap = remember(info.provider) {
        val previewDrawable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            runCatching { info.loadPreviewImage(context, android.util.DisplayMetrics.DENSITY_DEFAULT) }.getOrNull()
        } else {
            null
        }
        previewDrawable?.toBitmap()?.asImageBitmap()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (previewBitmap != null) {
            Image(
                bitmap = previewBitmap,
                contentDescription = label,
                modifier = Modifier.size(width = 96.dp, height = 64.dp)
            )
        } else if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = label,
                modifier = Modifier.size(48.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .padding(4.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${info.minWidth}dp x ${info.minHeight}dp",
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun WidgetSettingsDialog(
    widget: MaskWidget,
    hostManager: WidgetHostManager,
    onDismiss: () -> Unit,
    onOpenCrop: () -> Unit,
    onApply: (
        widthDp: Int,
        heightDp: Int,
        offsetXDp: Float,
        offsetYDp: Float,
        cropX: Float,
        cropY: Float,
        cropWidth: Float,
        cropHeight: Float,
        backgroundMode: Int,
        whiteText: Boolean,
        scaleContent: Boolean
    ) -> Unit
) {
    val minCrop = 0.1f
    val maxPos = 1f - minCrop
    var tab by remember(widget.id) { mutableStateOf(0) }
    var widthDp by remember(widget.id) { mutableStateOf(widget.widthDp.toFloat()) }
    var heightDp by remember(widget.id) { mutableStateOf(widget.heightDp.toFloat()) }
    var offsetX by remember(widget.id) { mutableStateOf(widget.offsetXDp) }
    var offsetY by remember(widget.id) { mutableStateOf(widget.offsetYDp) }
    var cropX by remember(widget.id) { mutableStateOf(widget.cropX.coerceIn(0f, maxPos)) }
    var cropY by remember(widget.id) { mutableStateOf(widget.cropY.coerceIn(0f, maxPos)) }
    var cropW by remember(widget.id) { mutableStateOf(widget.cropWidth.coerceIn(minCrop, 1f - cropX)) }
    var cropH by remember(widget.id) { mutableStateOf(widget.cropHeight.coerceIn(minCrop, 1f - cropY)) }
    var bgMode by remember(widget.id) { mutableStateOf(widget.backgroundMode.coerceIn(0, 2)) }
    var whiteText by remember(widget.id) { mutableStateOf(widget.forceWhiteText) }
    var scaleContent by remember(widget.id) { mutableStateOf(widget.scaleContent) }

    val previewWidget = widget.copy(
        widthDp = widthDp.roundToInt().coerceIn(120, 720),
        heightDp = heightDp.roundToInt().coerceIn(80, 720),
        cropX = cropX, cropY = cropY, cropWidth = cropW, cropHeight = cropH,
        backgroundMode = bgMode, forceWhiteText = whiteText,
        scaleContent = scaleContent
    )
    val previewHeight = (220f * previewWidget.heightDp / previewWidget.widthDp).coerceIn(96f, 180f).dp

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("WIDGET CONTROL", color = OledPalette.Cyan, fontWeight = FontWeight.Bold)
                Text(
                    text = "Tune one module at a time",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                SectionLabel("LIVE PREVIEW", OledPalette.Green)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                        .border(1.dp, OledPalette.Border, RoundedCornerShape(14.dp))
                ) {
                    WidgetPreview(
                        widget = previewWidget,
                        hostManager = hostManager,
                        modifier = Modifier.fillMaxSize(),
                        showCropOutline = true
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val tabs = listOf("LAYOUT", "CROP", "STYLE")
                    tabs.forEachIndexed { index, label ->
                        val modifier = Modifier.weight(1f)
                        if (tab == index) {
                            Button(onClick = { tab = index }, modifier = modifier) { Text(label) }
                        } else {
                            OutlinedButton(onClick = { tab = index }, modifier = modifier) { Text(label) }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                when (tab) {
                    0 -> {
                        SectionLabel("SIZE")
                        Spacer(Modifier.height(8.dp))
                        LabeledSlider("Width", widthDp, "${widthDp.roundToInt()} dp", 120f..720f) { widthDp = it }
                        LabeledSlider("Height", heightDp, "${heightDp.roundToInt()} dp", 80f..720f) { heightDp = it }
                        Spacer(Modifier.height(8.dp))
                        Text("Quick sizes", style = MaterialTheme.typography.labelSmall, color = OledPalette.TextDim)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { widthDp = 160f; heightDp = 90f },
                                modifier = Modifier.weight(1f)
                            ) { Text("Compact") }
                            OutlinedButton(
                                onClick = { widthDp = 240f; heightDp = 120f },
                                modifier = Modifier.weight(1f)
                            ) { Text("Standard") }
                            OutlinedButton(
                                onClick = { widthDp = 360f; heightDp = 160f },
                                modifier = Modifier.weight(1f)
                            ) { Text("Wide") }
                        }

                        Spacer(Modifier.height(18.dp))
                        SectionLabel("RESIZE MODE", OledPalette.Green)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Choose what happens when you resize the frame in display mode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OledPalette.TextDim
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val frameModifier = Modifier.weight(1f)
                            if (!scaleContent) {
                                Button(onClick = { scaleContent = false }, modifier = frameModifier) {
                                    Icon(Icons.Filled.CropFree, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Frame only")
                                }
                            } else {
                                OutlinedButton(onClick = { scaleContent = false }, modifier = frameModifier) {
                                    Icon(Icons.Filled.CropFree, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Frame only")
                                }
                            }
                            val scaleModifier = Modifier.weight(1f)
                            if (scaleContent) {
                                Button(onClick = { scaleContent = true }, modifier = scaleModifier) {
                                    Icon(Icons.Filled.ZoomIn, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Scale content")
                                }
                            } else {
                                OutlinedButton(onClick = { scaleContent = true }, modifier = scaleModifier) {
                                    Icon(Icons.Filled.ZoomIn, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Scale content")
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (scaleContent) "Text and icons grow with the frame."
                            else "Text and icons keep their original size.",
                            style = MaterialTheme.typography.labelSmall,
                            color = OledPalette.Cyan
                        )

                        Spacer(Modifier.height(18.dp))
                        SectionLabel("POSITION", OledPalette.Violet)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Nudge the widget on the OLED canvas. Reset returns it to the origin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OledPalette.TextDim
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(onClick = { offsetY -= 10f }, modifier = Modifier.weight(1f)) { Text("↑") }
                            Spacer(Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { offsetX -= 10f }, modifier = Modifier.weight(1f)) { Text("←") }
                            OutlinedButton(onClick = { offsetX = 0f; offsetY = 0f }, modifier = Modifier.weight(1f)) { Text("Reset") }
                            OutlinedButton(onClick = { offsetX += 10f }, modifier = Modifier.weight(1f)) { Text("→") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(onClick = { offsetY += 10f }, modifier = Modifier.weight(1f)) { Text("↓") }
                            Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "X ${offsetX.roundToInt()} dp · Y ${offsetY.roundToInt()} dp",
                            style = MaterialTheme.typography.labelSmall,
                            color = OledPalette.Cyan
                        )
                    }

                    1 -> {
                        SectionLabel("CROP FRAME", OledPalette.Violet)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Crop only selects the visible window - it never resizes the widget text.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OledPalette.TextDim
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Visible: ${(cropW * 100).roundToInt()}% × ${(cropH * 100).roundToInt()}% " +
                                "from ${(cropX * 100).roundToInt()}%, ${(cropY * 100).roundToInt()}%.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OledPalette.TextDim
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = onOpenCrop, modifier = Modifier.fillMaxWidth()) {
                            Text("OPEN VISUAL CROP EDITOR")
                        }
                        Spacer(Modifier.height(14.dp))
                        LabeledSlider("Origin X", cropX, "${(cropX * 100).roundToInt()}%", 0f..maxPos) {
                            cropX = it.coerceIn(0f, 1f - cropW)
                        }
                        LabeledSlider("Origin Y", cropY, "${(cropY * 100).roundToInt()}%", 0f..maxPos) {
                            cropY = it.coerceIn(0f, 1f - cropH)
                        }
                        LabeledSlider("Visible width", cropW, "${(cropW * 100).roundToInt()}%", minCrop..1f) {
                            cropW = it.coerceIn(minCrop, 1f - cropX)
                        }
                        LabeledSlider("Visible height", cropH, "${(cropH * 100).roundToInt()}%", minCrop..1f) {
                            cropH = it.coerceIn(minCrop, 1f - cropY)
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { cropX = 0f; cropY = 0f; cropW = 1f; cropH = 1f },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("RESET TO FULL WIDGET") }
                    }

                    else -> {
                        SectionLabel("BACKGROUND", OledPalette.Green)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Original", "Transparent", "Black").forEachIndexed { index, label ->
                                val modifier = Modifier.weight(1f)
                                if (bgMode == index) {
                                    Button(onClick = { bgMode = index }, modifier = modifier) { Text(label) }
                                } else {
                                    OutlinedButton(onClick = { bgMode = index }, modifier = modifier) { Text(label) }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Current: ${backgroundModeLabel(bgMode)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = OledPalette.Cyan
                        )

                        Spacer(Modifier.height(18.dp))
                        SectionLabel("TEXT", OledPalette.Violet)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Force white text", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Best-effort readability on dark backgrounds.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OledPalette.TextDim
                                )
                            }
                            Switch(checked = whiteText, onCheckedChange = { whiteText = it })
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Some widgets repaint their own colors. Black background is the most reliable OLED option; transparent and white text may not work on every widget.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OledPalette.TextDim
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onApply(
                    widthDp.roundToInt().coerceIn(120, 720),
                    heightDp.roundToInt().coerceIn(80, 720),
                    offsetX, offsetY, cropX, cropY, cropW, cropH, bgMode, whiteText, scaleContent
                )
            }) { Text("APPLY") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } }
    )
}

@Composable
private fun WidgetCropStylingDialog(
    widget: MaskWidget,
    hostManager: WidgetHostManager,
    onDismiss: () -> Unit,
    onApply: (
        cropX: Float,
        cropY: Float,
        cropWidth: Float,
        cropHeight: Float,
        backgroundMode: Int,
        whiteText: Boolean
    ) -> Unit
) {
    val density = LocalDensity.current
    val minCrop = 0.1f
    val maxPos = 1f - minCrop

    var cropX by remember(widget.id) { mutableStateOf(widget.cropX.coerceIn(0f, maxPos)) }
    var cropY by remember(widget.id) { mutableStateOf(widget.cropY.coerceIn(0f, maxPos)) }
    var cropW by remember(widget.id) { mutableStateOf(widget.cropWidth.coerceIn(minCrop, 1f - cropX)) }
    var cropH by remember(widget.id) { mutableStateOf(widget.cropHeight.coerceIn(minCrop, 1f - cropY)) }
    var bgMode by remember(widget.id) { mutableStateOf(widget.backgroundMode.coerceIn(0, 2)) }
    var whiteText by remember(widget.id) { mutableStateOf(widget.forceWhiteText) }

    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }

    // Fit the whole widget in the editor so large widgets are never cut off.
    val previewMaxW = 248.dp
    val previewMaxH = 152.dp
    val widgetAspect = (widget.widthDp.toFloat() / widget.heightDp.coerceAtLeast(1))
        .coerceIn(0.35f, 4f)
    val displayWdp = minOf(previewMaxW, previewMaxH * widgetAspect)
    val displayHdp = displayWdp / widgetAspect
    val displayWpx = with(density) { displayWdp.toPx() }
    val displayHpx = with(density) { displayHdp.toPx() }
    val handleHitPx = with(density) { 30.dp.toPx() }

    val hostW = displayWdp.value.roundToInt().coerceAtLeast(40)
    val hostH = displayHdp.value.roundToInt().coerceAtLeast(32)
    val hostView = remember(widget.appWidgetId, info, hostW, hostH) {
        info?.let { hostManager.createHostView(it, widget.appWidgetId, hostW, hostH) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("VISUAL CROP EDITOR", color = OledPalette.Cyan, fontWeight = FontWeight.Bold)
                Text(
                    text = "4 corner handles · drag a corner or the frame",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                SectionLabel("CROP FRAME", OledPalette.Green)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Cyan squares on all four corners resize the frame. Drag inside the frame to move it. " +
                        "The preview keeps one fixed scale, so changing crop never changes text size.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OledPalette.TextDim
                )
                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewMaxH + 34.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        if (hostView == null) {
                            Text(
                                "NO SIGNAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = OledPalette.TextDim
                            )
                        } else {
                            // Crop interaction is handled in one gesture detector: LTR math
                            // regardless of system RTL, and no competing child gestures.
                            var dragMode = 0 // 0 move, 1 TL, 2 TR, 3 BL, 4 BR
                            Box(
                                modifier = Modifier
                                    .size(displayWdp, displayHdp)
                                    .pointerInput(widget.id) {
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val tlx = cropX * displayWpx
                                                val tly = cropY * displayHpx
                                                val trx = (cropX + cropW) * displayWpx
                                                val bly = (cropY + cropH) * displayHpx
                                                val corners = listOf(
                                                    1 to (tlx to tly),
                                                    2 to (trx to tly),
                                                    3 to (tlx to bly),
                                                    4 to (trx to bly)
                                                )
                                                val nearest = corners.minByOrNull { (_, p) ->
                                                    (p.first - start.x) * (p.first - start.x) +
                                                        (p.second - start.y) * (p.second - start.y)
                                                }
                                                dragMode = if (nearest != null &&
                                                    kotlin.math.hypot(
                                                        (nearest.second.first - start.x).toDouble(),
                                                        (nearest.second.second - start.y).toDouble()
                                                    ) <= handleHitPx
                                                ) nearest.first else 0
                                            },
                                            onDrag = { change, drag ->
                                                change.consume()
                                                val dx = drag.x / displayWpx
                                                val dy = drag.y / displayHpx
                                                when (dragMode) {
                                                    0 -> {
                                                        cropX = (cropX + dx).coerceIn(0f, 1f - cropW)
                                                        cropY = (cropY + dy).coerceIn(0f, 1f - cropH)
                                                    }
                                                    1 -> {
                                                        val nx = (cropX + dx).coerceIn(0f, cropX + cropW - minCrop)
                                                        val ny = (cropY + dy).coerceIn(0f, cropY + cropH - minCrop)
                                                        cropW = (cropW + cropX - nx).coerceIn(minCrop, 1f - nx)
                                                        cropH = (cropH + cropY - ny).coerceIn(minCrop, 1f - ny)
                                                        cropX = nx
                                                        cropY = ny
                                                    }
                                                    2 -> {
                                                        val ny = (cropY + dy).coerceIn(0f, cropY + cropH - minCrop)
                                                        cropW = (cropW + dx).coerceIn(minCrop, 1f - cropX)
                                                        cropH = (cropH + cropY - ny).coerceIn(minCrop, 1f - ny)
                                                        cropY = ny
                                                    }
                                                    3 -> {
                                                        val nx = (cropX + dx).coerceIn(0f, cropX + cropW - minCrop)
                                                        cropW = (cropW + cropX - nx).coerceIn(minCrop, 1f - nx)
                                                        cropH = (cropH + dy).coerceIn(minCrop, 1f - cropY)
                                                        cropX = nx
                                                    }
                                                    4 -> {
                                                        cropW = (cropW + dx).coerceIn(minCrop, 1f - cropX)
                                                        cropH = (cropH + dy).coerceIn(minCrop, 1f - cropY)
                                                    }
                                                }
                                            }
                                        )
                                    }
                            ) {
                                AndroidView(
                                    factory = { _ ->
                                        (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                                        hostView.apply {
                                            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                            isClickable = false
                                            isLongClickable = false
                                            isFocusable = false
                                            isFocusableInTouchMode = false
                                        }
                                    },
                                    update = { view ->
                                        hostManager.updateSize(view, hostW, hostH)
                                        hostManager.applyWidgetStyle(view, bgMode, whiteText)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Dim everything outside the crop rectangle.
                                val leftPx = cropX * displayWpx
                                val topPx = cropY * displayHpx
                                val rightPx = (cropX + cropW) * displayWpx
                                val bottomPx = (cropY + cropH) * displayHpx
                                val dim = Color.Black.copy(alpha = 0.62f)
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(0, 0) }
                                        .size(displayWdp, topPx.toInt().toDp(density))
                                        .background(dim)
                                )
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(0, bottomPx.roundToInt()) }
                                        .size(displayWdp, (displayHpx - bottomPx).toInt().toDp(density))
                                        .background(dim)
                                )
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(0, topPx.roundToInt()) }
                                        .size(leftPx.toInt().toDp(density), (bottomPx - topPx).toInt().toDp(density))
                                        .background(dim)
                                )
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(rightPx.roundToInt(), topPx.roundToInt()) }
                                        .size((displayWpx - rightPx).toInt().toDp(density), (bottomPx - topPx).toInt().toDp(density))
                                        .background(dim)
                                )

                                // Crop rectangle with four clearly visible corner handles.
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(leftPx.roundToInt(), topPx.roundToInt())
                                        }
                                        .size(
                                            (cropW * displayWpx).roundToInt().toDp(density),
                                            (cropH * displayHpx).roundToInt().toDp(density)
                                        )
                                        .border(2.dp, OledPalette.Cyan)
                                ) {
                                    val handleModifier = Modifier
                                        .size(26.dp)
                                        .shadow(4.dp, RoundedCornerShape(5.dp))
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(OledPalette.Cyan)
                                        .border(2.dp, Color.White, RoundedCornerShape(5.dp))
                                    Box(handleModifier.align(Alignment.TopStart))
                                    Box(handleModifier.align(Alignment.TopEnd))
                                    Box(handleModifier.align(Alignment.BottomStart))
                                    Box(handleModifier.align(Alignment.BottomEnd))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "Crop X ${(cropX * 100).roundToInt()}%  Y ${(cropY * 100).roundToInt()}%  " +
                        "W ${(cropW * 100).roundToInt()}%  H ${(cropH * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.Cyan
                )
                LabeledSlider("Origin X", cropX, "${(cropX * 100).roundToInt()}%", 0f..maxPos) {
                    cropX = it.coerceIn(0f, 1f - cropW)
                }
                LabeledSlider("Origin Y", cropY, "${(cropY * 100).roundToInt()}%", 0f..maxPos) {
                    cropY = it.coerceIn(0f, 1f - cropH)
                }
                LabeledSlider("Visible width", cropW, "${(cropW * 100).roundToInt()}%", minCrop..1f) {
                    cropW = it.coerceIn(minCrop, 1f - cropX)
                }
                LabeledSlider("Visible height", cropH, "${(cropH * 100).roundToInt()}%", minCrop..1f) {
                    cropH = it.coerceIn(minCrop, 1f - cropY)
                }
                OutlinedButton(
                    onClick = { cropX = 0f; cropY = 0f; cropW = 1f; cropH = 1f },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("RESET TO FULL WIDGET") }

                Spacer(Modifier.height(16.dp))
                SectionLabel("BACKGROUND", OledPalette.Green)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Original", "Transparent", "Black").forEachIndexed { index, label ->
                        val modifier = Modifier.weight(1f)
                        if (bgMode == index) {
                            Button(onClick = { bgMode = index }, modifier = modifier) { Text(label) }
                        } else {
                            OutlinedButton(onClick = { bgMode = index }, modifier = modifier) { Text(label) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SectionLabel("TEXT", OledPalette.Violet)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Force white text", modifier = Modifier.weight(1f))
                    Switch(checked = whiteText, onCheckedChange = { whiteText = it })
                }
                Text(
                    "Best effort: some widgets repaint their own background or text. Black background is the most reliable OLED option; transparent and white text may not work on every widget.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OledPalette.TextDim
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(cropX, cropY, cropW, cropH, bgMode, whiteText) }) {
                Text("APPLY")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}

private fun Int.toDp(density: androidx.compose.ui.unit.Density): androidx.compose.ui.unit.Dp =
    (this / density.density).dp


private fun providerAppLabel(context: android.content.Context, info: AppWidgetProviderInfo): String {
    val pm = context.packageManager
    return runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: info.provider.packageName
}

private fun providerLabel(context: android.content.Context, info: AppWidgetProviderInfo): String {
    val pm = context.packageManager
    val appLabel = providerAppLabel(context, info)
    val widgetLabel = runCatching { info.loadLabel(pm) }.getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: info.provider.shortClassName

    return if (!widgetLabel.contains(appLabel, ignoreCase = true)) {
        "$appLabel - $widgetLabel"
    } else {
        widgetLabel
    }
}

private fun providerDescription(info: AppWidgetProviderInfo): String {
    return info.provider.flattenToShortString()
}

private fun backgroundModeLabel(mode: Int): String = when (mode.coerceIn(0, 2)) {
    1 -> "transparent"
    2 -> "black"
    else -> "original"
}

private fun Int.dpToApproxDp(): Int {
    // AppWidgetProviderInfo min sizes are already in dp-ish units.
    return this.coerceIn(80, 800)
}


﻿package com.oled.widgetmask

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import com.oled.widgetmask.ui.theme.OledPalette
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.MaskWidget
import com.oled.widgetmask.widget.WidgetHostManager
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    hostManager: WidgetHostManager,
    onEnterMask: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by MaskPrefsRepo.flow(context).collectAsState(initial = null)

    var pendingWidgetId by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendingAppWidgetInfo by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var showCropDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var pendingRemoveId by remember { mutableStateOf<Long?>(null) }
    var providers by remember { mutableStateOf<List<AppWidgetProviderInfo>>(emptyList()) }
    var selectedWidgetId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) { MaskPrefsRepo.ensureMigrated(context) }

    fun clearPending() {
        pendingWidgetId = null
        pendingAppWidgetInfo = null
    }

    fun addBoundWidget(appWidgetId: Int, info: AppWidgetProviderInfo?) {
        val resolved = info ?: hostManager.getInfo(appWidgetId)
        if (resolved == null) {
            hostManager.deleteId(appWidgetId)
            Toast.makeText(context, "Could not load widget info. Please try again.", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            MaskPrefsRepo.addWidget(
                context = context,
                appWidgetId = appWidgetId,
                widthDp = resolved.minWidth.coerceAtLeast(120).dpToApproxDp(),
                heightDp = resolved.minHeight.coerceAtLeast(80).dpToApproxDp()
            )
        }
    }

    val configureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val returnedId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val appWidgetId = if (returnedId != AppWidgetManager.INVALID_APPWIDGET_ID) returnedId else pendingWidgetId
        val info = pendingAppWidgetInfo ?: appWidgetId?.let { hostManager.getInfo(it) }
        clearPending()

        if (appWidgetId == null || appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            Toast.makeText(context, "Widget setup was cancelled.", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }

        if (result.resultCode == Activity.RESULT_OK) {
            addBoundWidget(appWidgetId, info)
        } else {
            hostManager.deleteId(appWidgetId)
            Toast.makeText(context, "Widget setup was cancelled.", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchConfigure(appWidgetId: Int, info: AppWidgetProviderInfo) {
        val configure = info.configure
        if (configure == null) {
            addBoundWidget(appWidgetId, info)
            return
        }
        pendingWidgetId = appWidgetId
        pendingAppWidgetInfo = info
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configure
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        runCatching {
            configureLauncher.launch(intent)
        }.onFailure {
            clearPending()
            // Some widgets expose non-exported or incompatible configure activities;
            // keep the bound widget if valid instead of silently dropping it.
            if (hostManager.getInfo(appWidgetId) != null) {
                addBoundWidget(appWidgetId, info)
            } else {
                hostManager.deleteId(appWidgetId)
                Toast.makeText(context, "Could not open widget configuration.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val bindLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val returnedId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val appWidgetId = if (returnedId != AppWidgetManager.INVALID_APPWIDGET_ID) returnedId else pendingWidgetId
        val info = pendingAppWidgetInfo ?: appWidgetId?.let { hostManager.getInfo(it) }
        clearPending()

        if (appWidgetId == null || appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            Toast.makeText(context, "Widget permission was cancelled.", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }

        if (result.resultCode == Activity.RESULT_OK) {
            val resolvedInfo = hostManager.getInfo(appWidgetId) ?: info
            if (resolvedInfo == null) {
                hostManager.deleteId(appWidgetId)
                Toast.makeText(context, "Could not bind widget. Please try again.", Toast.LENGTH_SHORT).show()
            } else if (resolvedInfo.configure != null) {
                launchConfigure(appWidgetId, resolvedInfo)
            } else {
                addBoundWidget(appWidgetId, resolvedInfo)
            }
        } else {
            hostManager.deleteId(appWidgetId)
            Toast.makeText(context, "Widget permission was denied.", Toast.LENGTH_SHORT).show()
        }
    }

    fun bindAndMaybeConfigure(info: AppWidgetProviderInfo) {
        val appWidgetId = hostManager.allocateId()
        val bound = hostManager.canBind(appWidgetId, info.provider)
        if (!bound) {
            pendingWidgetId = appWidgetId
            pendingAppWidgetInfo = info
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
                }
            }
            runCatching {
                bindLauncher.launch(bindIntent)
            }.onFailure {
                clearPending()
                hostManager.deleteId(appWidgetId)
                Toast.makeText(context, "Could not request widget permission.", Toast.LENGTH_SHORT).show()
            }
            return
        }

        launchConfigure(appWidgetId, info)
    }

    fun refreshProviders() {
        providers = hostManager.installedProviders()
            .sortedBy { providerLabel(context, it).lowercase() }
    }

    fun openPicker() {
        refreshProviders()
        showPicker = true
    }

    val p = prefs
    val widgets = p?.widgets.orEmpty()
    val selected = widgets.firstOrNull { it.id == selectedWidgetId } ?: widgets.lastOrNull()
    val pendingRemove = widgets.firstOrNull { it.id == pendingRemoveId }

    val listState = rememberLazyListState()
    var restoredSetupScroll by remember { mutableStateOf(false) }
    LaunchedEffect(p?.setupScrollIndex, p?.setupScrollOffset) {
        val pref = p ?: return@LaunchedEffect
        if (!restoredSetupScroll) {
            if (pref.setupScrollIndex != 0 || pref.setupScrollOffset != 0) {
                listState.scrollToItem(pref.setupScrollIndex, pref.setupScrollOffset)
            }
            restoredSetupScroll = true
        }
    }
    LaunchedEffect(listState, restoredSetupScroll) {
        if (!restoredSetupScroll) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { (index, offset) -> MaskPrefsRepo.setSetupScroll(context, index, offset) }
    }

    if (showPicker) {
        WidgetPickerDialog(
            providers = providers,
            onDismiss = { showPicker = false },
            onRefresh = { refreshProviders() },
            onPick = { info ->
                showPicker = false
                bindAndMaybeConfigure(info)
            }
        )
    }

    if (showCropDialog && selected != null) {
        WidgetCropStylingDialog(
            widget = selected,
            hostManager = hostManager,
            onDismiss = { showCropDialog = false },
            onApply = { cx, cy, cw, ch, bgMode, whiteText ->
                scope.launch {
                    MaskPrefsRepo.updateWidget(context, selected.id) {
                        it.copy(
                            cropX = cx,
                            cropY = cy,
                            cropWidth = cw,
                            cropHeight = ch,
                            backgroundMode = bgMode,
                            forceWhiteText = whiteText
                        )
                    }
                }
                showCropDialog = false
            }
        )
    }

    if (showSettingsDialog && selected != null) {
        WidgetSettingsDialog(
            widget = selected,
            hostManager = hostManager,
            onDismiss = { showSettingsDialog = false },
            onOpenCrop = {
                showSettingsDialog = false
                showCropDialog = true
            },
            onApply = { wDp, hDp, xDp, yDp, cx, cy, cw, ch, bgMode, whiteText ->
                scope.launch {
                    MaskPrefsRepo.updateWidget(context, selected.id) {
                        it.copy(
                            widthDp = wDp.coerceIn(120, 720),
                            heightDp = hDp.coerceIn(80, 720),
                            offsetXDp = xDp,
                            offsetYDp = yDp,
                            cropX = cx,
                            cropY = cy,
                            cropWidth = cw,
                            cropHeight = ch,
                            backgroundMode = bgMode,
                            forceWhiteText = whiteText
                        )
                    }
                }
                showSettingsDialog = false
            }
        )
    }

    if (pendingRemove != null) {
        val removeLabel = hostManager.getInfo(pendingRemove.appWidgetId)?.let { providerLabel(context, it) }
            ?: "Widget #${pendingRemove.appWidgetId}"
        AlertDialog(
            onDismissRequest = { pendingRemoveId = null },
            title = { Text("Remove widget?") },
            text = { Text("Remove \"$removeLabel\" from the mask? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    val target = pendingRemove ?: return@TextButton
                    pendingRemoveId = null
                    scope.launch {
                        MaskPrefsRepo.removeWidget(context, target.id)
                        hostManager.deleteId(target.appWidgetId)
                        if (selectedWidgetId == target.id) selectedWidgetId = null
                    }
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveId = null }) { Text("Cancel") }
            }
        )
    }

    val visibleCount = widgets.count { it.visible }
    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(OledPalette.Cyan)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "OLED // CONTROL DECK",
                            style = MaterialTheme.typography.titleSmall,
                            color = OledPalette.Cyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OledPalette.TextDim,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OledPalette.PanelDeep,
                    titleContentColor = OledPalette.Cyan
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF050A10), Color.Black, Color(0xFF080610))
                    )
                )
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(OledPalette.PanelElevated, Color(0xFF07131B))
                        )
                    )
                    .border(1.dp, OledPalette.Border, RoundedCornerShape(20.dp))
                    .padding(18.dp)
            ) {
                Column {
                    Text(
                        text = "ANY WIDGET. ON DISPLAY.",
                        style = MaterialTheme.typography.labelMedium,
                        color = OledPalette.Cyan,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Pure-black OLED stage",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Compose your widget array, tune each module, then enter the fullscreen mask.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OledPalette.TextDim
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusChip("$visibleCount VISIBLE", OledPalette.Green)
                        StatusChip("${widgets.size} MODULES", OledPalette.Violet)
                    }
                    Spacer(Modifier.height(14.dp))
                    val ctaEnabled = widgets.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (ctaEnabled) {
                                    Brush.horizontalGradient(
                                        listOf(OledPalette.Cyan, OledPalette.Blue)
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(OledPalette.Panel, OledPalette.Panel)
                                    )
                                }
                            )
                            .border(
                                1.dp,
                                if (ctaEnabled) OledPalette.Cyan else OledPalette.Border,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(enabled = ctaEnabled, onClick = onEnterMask),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (ctaEnabled) "ENTER DISPLAY MODE" else "ADD A WIDGET TO START",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (ctaEnabled) Color.Black else OledPalette.TextDim,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Build ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · scroll position is remembered",
                        style = MaterialTheme.typography.labelSmall,
                        color = OledPalette.TextDim
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("WIDGET ARRAY")
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = { openPicker() }) { Text("+ ADD WIDGET") }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Each card shows a live preview. Tap to focus, eye to hide, sliders to tune, trash to remove.",
                style = MaterialTheme.typography.bodySmall,
                color = OledPalette.TextDim
            )

            Spacer(Modifier.height(12.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(widgets, key = { _, item -> item.id }) { index, item ->
                    val info = hostManager.getInfo(item.appWidgetId)
                    WidgetRow(
                        index = index,
                        widget = item,
                        hostManager = hostManager,
                        label = info?.let { providerLabel(context, it) } ?: "Widget #${item.appWidgetId}",
                        selected = item.id == selected?.id,
                        onSelect = { selectedWidgetId = item.id },
                        onToggleVisible = {
                            val id = item.id
                            scope.launch { MaskPrefsRepo.updateWidget(context, id) { it.copy(visible = !it.visible) } }
                        },
                        onOpenSettings = {
                            selectedWidgetId = item.id
                            showSettingsDialog = true
                        },
                        onRemove = { pendingRemoveId = item.id }
                    )
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    SectionLabel("DISPLAY ENGINE")
                    Spacer(Modifier.height(8.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OledPalette.Panel),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Burn-in mitigation",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "Micro-shifts widgets on a timer to reduce static OLED wear.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OledPalette.TextDim
                                )
                            }
                            Switch(
                                checked = p?.burnInEnabled ?: true,
                                onCheckedChange = { checked -> scope.launch { MaskPrefsRepo.setBurnIn(context, checked) } }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Mask: long-press to edit, drag to move, blue handle to resize, red X to remove. Tap empty space to lock; double-tap to exit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OledPalette.TextDim
                    )
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun WidgetRow(
    index: Int,
    widget: MaskWidget,
    hostManager: WidgetHostManager,
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    onToggleVisible: () -> Unit,
    onOpenSettings: () -> Unit,
    onRemove: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (selected) 14.dp else 2.dp,
                shape = shape,
                ambientColor = OledPalette.Cyan.copy(alpha = 0.25f),
                spotColor = OledPalette.Cyan.copy(alpha = 0.25f)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) OledPalette.Cyan else OledPalette.Border,
                shape = shape
            )
            .clickable(onClick = onSelect),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) OledPalette.PanelElevated else OledPalette.Panel
        ),
        shape = shape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val previewWidth = 124.dp
            val previewHeight = (124f * widget.heightDp / widget.widthDp).coerceIn(70f, 132f).dp
            Box(
                modifier = Modifier
                    .size(previewWidth, previewHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .border(1.dp, OledPalette.Border, RoundedCornerShape(12.dp))
                    .alpha(if (widget.visible) 1f else 0.35f)
            ) {
                WidgetPreview(widget = widget, hostManager = hostManager, modifier = Modifier.fillMaxSize())
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${index + 1}. $label",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip(
                        text = if (widget.visible) "VISIBLE" else "HIDDEN",
                        color = if (widget.visible) OledPalette.Green else OledPalette.TextDim
                    )
                    StatusChip("${widget.widthDp}×${widget.heightDp}dp", OledPalette.Violet)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "offset ${widget.offsetXDp.roundToInt()}, ${widget.offsetYDp.roundToInt()} · " +
                        "crop ${(widget.cropWidth * 100).roundToInt()}×${(widget.cropHeight * 100).roundToInt()}% · " +
                        backgroundModeLabel(widget.backgroundMode),
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onToggleVisible) {
                    Icon(
                        imageVector = if (widget.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        contentDescription = if (widget.visible) "Hide on display" else "Show on display",
                        tint = if (widget.visible) OledPalette.Green else OledPalette.TextDim
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = "Widget settings",
                        tint = OledPalette.Cyan
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Remove widget",
                        tint = OledPalette.Danger
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetPreview(
    widget: MaskWidget,
    hostManager: WidgetHostManager,
    modifier: Modifier = Modifier
) {
    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
    BoxWithConstraints(modifier = modifier.clipToBounds().background(Color.Black)) {
        val previewWdp = maxWidth.coerceIn(40.dp, 360.dp)
        val previewHdp = maxHeight.coerceIn(32.dp, 260.dp)
        if (info == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "NO SIGNAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim
                )
            }
        } else {
            val hostWidth = previewWdp.value.roundToInt().coerceAtLeast(40)
            val hostHeight = previewHdp.value.roundToInt().coerceAtLeast(32)
            val hostView = remember(widget.appWidgetId, info, hostWidth, hostHeight) {
                hostManager.createHostView(info, widget.appWidgetId, hostWidth, hostHeight)
            }
            val cropX = widget.cropX.coerceIn(0f, 0.95f)
            val cropY = widget.cropY.coerceIn(0f, 0.95f)
            val cropW = widget.cropWidth.coerceIn(0.05f, 1f)
            val cropH = widget.cropHeight.coerceIn(0.05f, 1f)
            AndroidView(
                factory = { _ ->
                    (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                    hostView.apply {
                        importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        isClickable = false
                        isLongClickable = false
                        isFocusable = false
                        isFocusableInTouchMode = false
                    }
                },
                update = { view ->
                    hostManager.updateSize(view, hostWidth, hostHeight)
                    hostManager.applyWidgetStyle(view, widget.backgroundMode, widget.forceWhiteText)
                },
                modifier = Modifier
                    .size(previewWdp, previewHdp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        val sx = 1f / cropW
                        val sy = 1f / cropH
                        scaleX = sx
                        scaleY = sy
                        translationX = -cropX * size.width * sx
                        translationY = -cropY * size.height * sy
                    }
            )
        }
    }
}

@Composable
private fun StatusChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SectionLabel(text: String, accent: Color = OledPalette.Cyan) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = OledPalette.TextDim,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = OledPalette.Cyan,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange)
    }
}

@Composable
private fun WidgetPickerDialog(
    providers: List<AppWidgetProviderInfo>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onPick: (AppWidgetProviderInfo) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }

    // Search by widget label, app label, or component name.
    val filtered = remember(providers, query) {
        val q = query.trim()
        if (q.isEmpty()) providers
        else providers.filter { info ->
            providerLabel(context, info).contains(q, ignoreCase = true) ||
                providerAppLabel(context, info).contains(q, ignoreCase = true) ||
                info.provider.flattenToShortString().contains(q, ignoreCase = true)
        }
    }

    // Group by the owning app so a long provider list stays navigable.
    val groups = remember(filtered) {
        filtered
            .groupBy { providerAppLabel(context, it) }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
            .mapValues { entry -> entry.value.sortedBy { providerLabel(context, it).lowercase() } }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a widget") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Showing ${filtered.size} of ${providers.size} providers, grouped by app.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search widgets") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRefresh) { Text("Refresh") }
                }
                Spacer(Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Text(
                        if (providers.isEmpty()) {
                            "No widget providers found. Make sure the widget's app is installed and enabled."
                        } else {
                            "No widgets match \"$query\"."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(420.dp)) {
                        groups.forEach { (appLabel, infos) ->
                            item(key = "header:$appLabel") {
                                Text(
                                    text = appLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                                Divider()
                            }
                            items(infos, key = { it.provider.flattenToShortString() }) { info ->
                                WidgetProviderRow(info = info, onClick = { onPick(info) })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun WidgetProviderRow(
    info: AppWidgetProviderInfo,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val pm = context.packageManager
    val label = remember(info.provider) { providerLabel(context, info) }
    val description = remember(info.provider) { providerDescription(info) }
    val iconBitmap = remember(info.provider) {
        val drawable = info.loadIcon(context, android.util.DisplayMetrics.DENSITY_DEFAULT)
            ?: runCatching { pm.getApplicationIcon(info.provider.packageName) }.getOrNull()
        drawable?.toBitmap(width = 96, height = 96)?.asImageBitmap()
    }
    val previewBitmap = remember(info.provider) {
        val previewDrawable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            runCatching { info.loadPreviewImage(context, android.util.DisplayMetrics.DENSITY_DEFAULT) }.getOrNull()
        } else {
            null
        }
        previewDrawable?.toBitmap()?.asImageBitmap()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (previewBitmap != null) {
            Image(
                bitmap = previewBitmap,
                contentDescription = label,
                modifier = Modifier.size(width = 96.dp, height = 64.dp)
            )
        } else if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = label,
                modifier = Modifier.size(48.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .padding(4.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${info.minWidth}dp x ${info.minHeight}dp",
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun WidgetSettingsDialog(
    widget: MaskWidget,
    hostManager: WidgetHostManager,
    onDismiss: () -> Unit,
    onOpenCrop: () -> Unit,
    onApply: (
        widthDp: Int,
        heightDp: Int,
        offsetXDp: Float,
        offsetYDp: Float,
        cropX: Float,
        cropY: Float,
        cropWidth: Float,
        cropHeight: Float,
        backgroundMode: Int,
        whiteText: Boolean
    ) -> Unit
) {
    val minCrop = 0.1f
    val maxPos = 1f - minCrop
    var tab by remember(widget.id) { mutableStateOf(0) }
    var widthDp by remember(widget.id) { mutableStateOf(widget.widthDp.toFloat()) }
    var heightDp by remember(widget.id) { mutableStateOf(widget.heightDp.toFloat()) }
    var offsetX by remember(widget.id) { mutableStateOf(widget.offsetXDp) }
    var offsetY by remember(widget.id) { mutableStateOf(widget.offsetYDp) }
    var cropX by remember(widget.id) { mutableStateOf(widget.cropX.coerceIn(0f, maxPos)) }
    var cropY by remember(widget.id) { mutableStateOf(widget.cropY.coerceIn(0f, maxPos)) }
    var cropW by remember(widget.id) { mutableStateOf(widget.cropWidth.coerceIn(minCrop, 1f - cropX)) }
    var cropH by remember(widget.id) { mutableStateOf(widget.cropHeight.coerceIn(minCrop, 1f - cropY)) }
    var bgMode by remember(widget.id) { mutableStateOf(widget.backgroundMode.coerceIn(0, 2)) }
    var whiteText by remember(widget.id) { mutableStateOf(widget.forceWhiteText) }

    val previewWidget = widget.copy(
        widthDp = widthDp.roundToInt().coerceIn(120, 720),
        heightDp = heightDp.roundToInt().coerceIn(80, 720),
        cropX = cropX, cropY = cropY, cropWidth = cropW, cropHeight = cropH,
        backgroundMode = bgMode, forceWhiteText = whiteText
    )
    val previewHeight = (220f * previewWidget.heightDp / previewWidget.widthDp).coerceIn(96f, 180f).dp

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("WIDGET CONTROL", color = OledPalette.Cyan, fontWeight = FontWeight.Bold)
                Text(
                    text = "Tune one module at a time",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                SectionLabel("LIVE PREVIEW", OledPalette.Green)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                        .border(1.dp, OledPalette.Border, RoundedCornerShape(14.dp))
                ) {
                    WidgetPreview(widget = previewWidget, hostManager = hostManager, modifier = Modifier.fillMaxSize())
                }

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val tabs = listOf("LAYOUT", "CROP", "STYLE")
                    tabs.forEachIndexed { index, label ->
                        val modifier = Modifier.weight(1f)
                        if (tab == index) {
                            Button(onClick = { tab = index }, modifier = modifier) { Text(label) }
                        } else {
                            OutlinedButton(onClick = { tab = index }, modifier = modifier) { Text(label) }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                when (tab) {
                    0 -> {
                        SectionLabel("SIZE")
                        Spacer(Modifier.height(8.dp))
                        LabeledSlider("Width", widthDp, "${widthDp.roundToInt()} dp", 120f..720f) { widthDp = it }
                        LabeledSlider("Height", heightDp, "${heightDp.roundToInt()} dp", 80f..720f) { heightDp = it }
                        Spacer(Modifier.height(8.dp))
                        Text("Quick sizes", style = MaterialTheme.typography.labelSmall, color = OledPalette.TextDim)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { widthDp = 160f; heightDp = 90f },
                                modifier = Modifier.weight(1f)
                            ) { Text("Compact") }
                            OutlinedButton(
                                onClick = { widthDp = 240f; heightDp = 120f },
                                modifier = Modifier.weight(1f)
                            ) { Text("Standard") }
                            OutlinedButton(
                                onClick = { widthDp = 360f; heightDp = 160f },
                                modifier = Modifier.weight(1f)
                            ) { Text("Wide") }
                        }

                        Spacer(Modifier.height(18.dp))
                        SectionLabel("POSITION", OledPalette.Violet)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Nudge the widget on the OLED canvas. Reset returns it to the origin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OledPalette.TextDim
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(onClick = { offsetY -= 10f }, modifier = Modifier.weight(1f)) { Text("↑") }
                            Spacer(Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { offsetX -= 10f }, modifier = Modifier.weight(1f)) { Text("←") }
                            OutlinedButton(onClick = { offsetX = 0f; offsetY = 0f }, modifier = Modifier.weight(1f)) { Text("Reset") }
                            OutlinedButton(onClick = { offsetX += 10f }, modifier = Modifier.weight(1f)) { Text("→") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(onClick = { offsetY += 10f }, modifier = Modifier.weight(1f)) { Text("↓") }
                            Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "X ${offsetX.roundToInt()} dp · Y ${offsetY.roundToInt()} dp",
                            style = MaterialTheme.typography.labelSmall,
                            color = OledPalette.Cyan
                        )
                    }

                    1 -> {
                        SectionLabel("CROP FRAME", OledPalette.Violet)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Visible: ${(cropW * 100).roundToInt()}% × ${(cropH * 100).roundToInt()}% " +
                                "from ${(cropX * 100).roundToInt()}%, ${(cropY * 100).roundToInt()}%.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OledPalette.TextDim
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = onOpenCrop, modifier = Modifier.fillMaxWidth()) {
                            Text("OPEN VISUAL CROP EDITOR")
                        }
                        Spacer(Modifier.height(14.dp))
                        LabeledSlider("Origin X", cropX, "${(cropX * 100).roundToInt()}%", 0f..maxPos) {
                            cropX = it.coerceIn(0f, 1f - cropW)
                        }
                        LabeledSlider("Origin Y", cropY, "${(cropY * 100).roundToInt()}%", 0f..maxPos) {
                            cropY = it.coerceIn(0f, 1f - cropH)
                        }
                        LabeledSlider("Visible width", cropW, "${(cropW * 100).roundToInt()}%", minCrop..1f) {
                            cropW = it.coerceIn(minCrop, 1f - cropX)
                        }
                        LabeledSlider("Visible height", cropH, "${(cropH * 100).roundToInt()}%", minCrop..1f) {
                            cropH = it.coerceIn(minCrop, 1f - cropY)
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { cropX = 0f; cropY = 0f; cropW = 1f; cropH = 1f },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("RESET TO FULL WIDGET") }
                    }

                    else -> {
                        SectionLabel("BACKGROUND", OledPalette.Green)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Original", "Transparent", "Black").forEachIndexed { index, label ->
                                val modifier = Modifier.weight(1f)
                                if (bgMode == index) {
                                    Button(onClick = { bgMode = index }, modifier = modifier) { Text(label) }
                                } else {
                                    OutlinedButton(onClick = { bgMode = index }, modifier = modifier) { Text(label) }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Current: ${backgroundModeLabel(bgMode)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = OledPalette.Cyan
                        )

                        Spacer(Modifier.height(18.dp))
                        SectionLabel("TEXT", OledPalette.Violet)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Force white text", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Best-effort readability on dark backgrounds.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OledPalette.TextDim
                                )
                            }
                            Switch(checked = whiteText, onCheckedChange = { whiteText = it })
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Some widgets repaint their own colors. Black background is the most reliable OLED option; transparent and white text may not work on every widget.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OledPalette.TextDim
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onApply(
                    widthDp.roundToInt().coerceIn(120, 720),
                    heightDp.roundToInt().coerceIn(80, 720),
                    offsetX, offsetY, cropX, cropY, cropW, cropH, bgMode, whiteText
                )
            }) { Text("APPLY") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } }
    )
}

@Composable
private fun WidgetCropStylingDialog(
    widget: MaskWidget,
    hostManager: WidgetHostManager,
    onDismiss: () -> Unit,
    onApply: (
        cropX: Float,
        cropY: Float,
        cropWidth: Float,
        cropHeight: Float,
        backgroundMode: Int,
        whiteText: Boolean
    ) -> Unit
) {
    val density = LocalDensity.current
    val minCrop = 0.1f
    val maxPos = 1f - minCrop

    var cropX by remember(widget.id) { mutableStateOf(widget.cropX.coerceIn(0f, maxPos)) }
    var cropY by remember(widget.id) { mutableStateOf(widget.cropY.coerceIn(0f, maxPos)) }
    var cropW by remember(widget.id) { mutableStateOf(widget.cropWidth.coerceIn(minCrop, 1f - cropX)) }
    var cropH by remember(widget.id) { mutableStateOf(widget.cropHeight.coerceIn(minCrop, 1f - cropY)) }
    var bgMode by remember(widget.id) { mutableStateOf(widget.backgroundMode.coerceIn(0, 2)) }
    var whiteText by remember(widget.id) { mutableStateOf(widget.forceWhiteText) }

    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }

    // Fit the whole widget in the editor so large widgets are never cut off.
    val previewMaxW = 248.dp
    val previewMaxH = 152.dp
    val widgetAspect = (widget.widthDp.toFloat() / widget.heightDp.coerceAtLeast(1))
        .coerceIn(0.35f, 4f)
    val displayWdp = minOf(previewMaxW, previewMaxH * widgetAspect)
    val displayHdp = displayWdp / widgetAspect
    val displayWpx = with(density) { displayWdp.toPx() }
    val displayHpx = with(density) { displayHdp.toPx() }
    val handleHitPx = with(density) { 30.dp.toPx() }

    val hostW = displayWdp.value.roundToInt().coerceAtLeast(40)
    val hostH = displayHdp.value.roundToInt().coerceAtLeast(32)
    val hostView = remember(widget.appWidgetId, info, hostW, hostH) {
        info?.let { hostManager.createHostView(it, widget.appWidgetId, hostW, hostH) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("VISUAL CROP EDITOR", color = OledPalette.Cyan, fontWeight = FontWeight.Bold)
                Text(
                    text = "4 corner handles · drag a corner or the frame",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                SectionLabel("CROP FRAME", OledPalette.Green)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Cyan squares on all four corners resize the frame. Drag inside the frame to move it. The widget preview stays fixed while these controls scroll.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OledPalette.TextDim
                )
                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewMaxH + 34.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        if (hostView == null) {
                            Text(
                                "NO SIGNAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = OledPalette.TextDim
                            )
                        } else {
                            // Crop interaction is handled in one gesture detector: LTR math
                            // regardless of system RTL, and no competing child gestures.
                            var dragMode = 0 // 0 move, 1 TL, 2 TR, 3 BL, 4 BR
                            Box(
                                modifier = Modifier
                                    .size(displayWdp, displayHdp)
                                    .pointerInput(widget.id) {
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val tlx = cropX * displayWpx
                                                val tly = cropY * displayHpx
                                                val trx = (cropX + cropW) * displayWpx
                                                val bly = (cropY + cropH) * displayHpx
                                                val corners = listOf(
                                                    1 to (tlx to tly),
                                                    2 to (trx to tly),
                                                    3 to (tlx to bly),
                                                    4 to (trx to bly)
                                                )
                                                val nearest = corners.minByOrNull { (_, p) ->
                                                    (p.first - start.x) * (p.first - start.x) +
                                                        (p.second - start.y) * (p.second - start.y)
                                                }
                                                dragMode = if (nearest != null &&
                                                    kotlin.math.hypot(
                                                        (nearest.second.first - start.x).toDouble(),
                                                        (nearest.second.second - start.y).toDouble()
                                                    ) <= handleHitPx
                                                ) nearest.first else 0
                                            },
                                            onDrag = { change, drag ->
                                                change.consume()
                                                val dx = drag.x / displayWpx
                                                val dy = drag.y / displayHpx
                                                when (dragMode) {
                                                    0 -> {
                                                        cropX = (cropX + dx).coerceIn(0f, 1f - cropW)
                                                        cropY = (cropY + dy).coerceIn(0f, 1f - cropH)
                                                    }
                                                    1 -> {
                                                        val nx = (cropX + dx).coerceIn(0f, cropX + cropW - minCrop)
                                                        val ny = (cropY + dy).coerceIn(0f, cropY + cropH - minCrop)
                                                        cropW = (cropW + cropX - nx).coerceIn(minCrop, 1f - nx)
                                                        cropH = (cropH + cropY - ny).coerceIn(minCrop, 1f - ny)
                                                        cropX = nx
                                                        cropY = ny
                                                    }
                                                    2 -> {
                                                        val ny = (cropY + dy).coerceIn(0f, cropY + cropH - minCrop)
                                                        cropW = (cropW + dx).coerceIn(minCrop, 1f - cropX)
                                                        cropH = (cropH + cropY - ny).coerceIn(minCrop, 1f - ny)
                                                        cropY = ny
                                                    }
                                                    3 -> {
                                                        val nx = (cropX + dx).coerceIn(0f, cropX + cropW - minCrop)
                                                        cropW = (cropW + cropX - nx).coerceIn(minCrop, 1f - nx)
                                                        cropH = (cropH + dy).coerceIn(minCrop, 1f - cropY)
                                                        cropX = nx
                                                    }
                                                    4 -> {
                                                        cropW = (cropW + dx).coerceIn(minCrop, 1f - cropX)
                                                        cropH = (cropH + dy).coerceIn(minCrop, 1f - cropY)
                                                    }
                                                }
                                            }
                                        )
                                    }
                            ) {
                                AndroidView(
                                    factory = { _ ->
                                        (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                                        hostView.apply {
                                            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                            isClickable = false
                                            isLongClickable = false
                                            isFocusable = false
                                            isFocusableInTouchMode = false
                                        }
                                    },
                                    update = { view ->
                                        hostManager.updateSize(view, hostW, hostH)
                                        hostManager.applyWidgetStyle(view, bgMode, whiteText)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Dim everything outside the crop rectangle.
                                val leftPx = cropX * displayWpx
                                val topPx = cropY * displayHpx
                                val rightPx = (cropX + cropW) * displayWpx
                                val bottomPx = (cropY + cropH) * displayHpx
                                val dim = Color.Black.copy(alpha = 0.62f)
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(0, 0) }
                                        .size(displayWdp, topPx.toInt().toDp(density))
                                        .background(dim)
                                )
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(0, bottomPx.roundToInt()) }
                                        .size(displayWdp, (displayHpx - bottomPx).toInt().toDp(density))
                                        .background(dim)
                                )
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(0, topPx.roundToInt()) }
                                        .size(leftPx.toInt().toDp(density), (bottomPx - topPx).toInt().toDp(density))
                                        .background(dim)
                                )
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(rightPx.roundToInt(), topPx.roundToInt()) }
                                        .size((displayWpx - rightPx).toInt().toDp(density), (bottomPx - topPx).toInt().toDp(density))
                                        .background(dim)
                                )

                                // Crop rectangle with four clearly visible corner handles.
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(leftPx.roundToInt(), topPx.roundToInt())
                                        }
                                        .size(
                                            (cropW * displayWpx).roundToInt().toDp(density),
                                            (cropH * displayHpx).roundToInt().toDp(density)
                                        )
                                        .border(2.dp, OledPalette.Cyan)
                                ) {
                                    val handleModifier = Modifier
                                        .size(26.dp)
                                        .shadow(4.dp, RoundedCornerShape(5.dp))
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(OledPalette.Cyan)
                                        .border(2.dp, Color.White, RoundedCornerShape(5.dp))
                                    Box(handleModifier.align(Alignment.TopStart))
                                    Box(handleModifier.align(Alignment.TopEnd))
                                    Box(handleModifier.align(Alignment.BottomStart))
                                    Box(handleModifier.align(Alignment.BottomEnd))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "Crop X ${(cropX * 100).roundToInt()}%  Y ${(cropY * 100).roundToInt()}%  " +
                        "W ${(cropW * 100).roundToInt()}%  H ${(cropH * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.Cyan
                )
                LabeledSlider("Origin X", cropX, "${(cropX * 100).roundToInt()}%", 0f..maxPos) {
                    cropX = it.coerceIn(0f, 1f - cropW)
                }
                LabeledSlider("Origin Y", cropY, "${(cropY * 100).roundToInt()}%", 0f..maxPos) {
                    cropY = it.coerceIn(0f, 1f - cropH)
                }
                LabeledSlider("Visible width", cropW, "${(cropW * 100).roundToInt()}%", minCrop..1f) {
                    cropW = it.coerceIn(minCrop, 1f - cropX)
                }
                LabeledSlider("Visible height", cropH, "${(cropH * 100).roundToInt()}%", minCrop..1f) {
                    cropH = it.coerceIn(minCrop, 1f - cropY)
                }
                OutlinedButton(
                    onClick = { cropX = 0f; cropY = 0f; cropW = 1f; cropH = 1f },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("RESET TO FULL WIDGET") }

                Spacer(Modifier.height(16.dp))
                SectionLabel("BACKGROUND", OledPalette.Green)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Original", "Transparent", "Black").forEachIndexed { index, label ->
                        val modifier = Modifier.weight(1f)
                        if (bgMode == index) {
                            Button(onClick = { bgMode = index }, modifier = modifier) { Text(label) }
                        } else {
                            OutlinedButton(onClick = { bgMode = index }, modifier = modifier) { Text(label) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SectionLabel("TEXT", OledPalette.Violet)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Force white text", modifier = Modifier.weight(1f))
                    Switch(checked = whiteText, onCheckedChange = { whiteText = it })
                }
                Text(
                    "Best effort: some widgets repaint their own background or text. Black background is the most reliable OLED option; transparent and white text may not work on every widget.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OledPalette.TextDim
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(cropX, cropY, cropW, cropH, bgMode, whiteText) }) {
                Text("APPLY")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}

private fun Int.toDp(density: androidx.compose.ui.unit.Density): androidx.compose.ui.unit.Dp =
    (this / density.density).dp


private fun providerAppLabel(context: android.content.Context, info: AppWidgetProviderInfo): String {
    val pm = context.packageManager
    return runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: info.provider.packageName
}

private fun providerLabel(context: android.content.Context, info: AppWidgetProviderInfo): String {
    val pm = context.packageManager
    val appLabel = providerAppLabel(context, info)
    val widgetLabel = runCatching { info.loadLabel(pm) }.getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: info.provider.shortClassName

    return if (!widgetLabel.contains(appLabel, ignoreCase = true)) {
        "$appLabel - $widgetLabel"
    } else {
        widgetLabel
    }
}

private fun providerDescription(info: AppWidgetProviderInfo): String {
    return info.provider.flattenToShortString()
}

private fun backgroundModeLabel(mode: Int): String = when (mode.coerceIn(0, 2)) {
    1 -> "transparent"
    2 -> "black"
    else -> "original"
}

private fun Int.dpToApproxDp(): Int {
    // AppWidgetProviderInfo min sizes are already in dp-ish units.
    return this.coerceIn(80, 800)
}


