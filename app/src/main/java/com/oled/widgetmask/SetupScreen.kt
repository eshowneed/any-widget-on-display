package com.oled.widgetmask

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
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
import com.oled.widgetmask.widget.WidgetHostSurface
import com.oled.widgetmask.widget.computeWidgetTransform
import com.oled.widgetmask.widget.displayFrameSize
import com.oled.widgetmask.widget.scaled
import kotlinx.coroutines.flow.debounce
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
    var pendingResetId by remember { mutableStateOf<Long?>(null) }
    var providers by remember { mutableStateOf<List<AppWidgetProviderInfo>>(emptyList()) }
    var selectedWidgetId by remember { mutableStateOf<Long?>(null) }
    var mainTab by rememberSaveable { mutableStateOf(0) }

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
    // No fallback to the last widget: that made the last card permanently "selected"
    // (taller preview + highlighted border) even when the user selected nothing.
    val selected = widgets.firstOrNull { it.id == selectedWidgetId }
    val pendingRemove = widgets.firstOrNull { it.id == pendingRemoveId }
    val pendingReset = widgets.firstOrNull { it.id == pendingResetId }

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

    if (pendingReset != null) {
        val label = hostManager.getInfo(pendingReset.appWidgetId)?.let { providerLabel(context, it) }
            ?: "Widget #${pendingReset.appWidgetId}"
        AlertDialog(
            onDismissRequest = { pendingResetId = null },
            title = { Text("Reset widget to defaults?") },
            text = {
                Text(
                    "Reset \"" + label + "\" to default settings? This resets size, position, crop, background/text style, " +
                        "scale mode, mask zoom, and preview zoom/pan. The widget binding is kept. This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = pendingReset
                    pendingResetId = null
                    scope.launch {
                        MaskPrefsRepo.updateWidget(context, target.id) { w ->
                            w.copy(
                                widthDp = 240,
                                heightDp = 120,
                                offsetXDp = 0f,
                                offsetYDp = 0f,
                                cropX = 0f,
                                cropY = 0f,
                                cropWidth = 1f,
                                cropHeight = 1f,
                                backgroundMode = 0,
                                forceWhiteText = false,
                                scaleContent = true,
                                previewZoom = 1f,
                                previewPanX = 0f,
                                previewPanY = 0f,
                                maskZoom = 1f
                            )
                        }
                    }
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { pendingResetId = null }) { Text("Cancel") }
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
            var showTopInfo by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(OledPalette.PanelElevated, Color(0xFF07131B))))
                    .border(1.dp, OledPalette.Border, RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ANY WIDGET ON DISPLAY",
                            style = MaterialTheme.typography.labelLarge,
                            color = OledPalette.Cyan,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        StatusChip("$visibleCount/${widgets.size}", OledPalette.Green)
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color.Black.copy(alpha = 0.35f))
                                .border(1.dp, OledPalette.Border, RoundedCornerShape(13.dp))
                                .clickable { showTopInfo = !showTopInfo },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("i", style = MaterialTheme.typography.labelSmall, color = OledPalette.TextDim)
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(if (mainTab == 1) OledPalette.Cyan.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.35f))
                                .border(1.dp, if (mainTab == 1) OledPalette.Cyan else OledPalette.Border, RoundedCornerShape(13.dp))
                                .clickable { mainTab = if (mainTab == 0) 1 else 0 },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = "Display and power settings",
                                tint = if (mainTab == 1) OledPalette.Cyan else OledPalette.TextDim,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val ctaEnabled = widgets.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (ctaEnabled) Brush.horizontalGradient(listOf(OledPalette.Cyan, OledPalette.Blue))
                                else Brush.horizontalGradient(listOf(OledPalette.Panel, OledPalette.Panel))
                            )
                            .border(1.dp, if (ctaEnabled) OledPalette.Cyan else OledPalette.Border, RoundedCornerShape(14.dp))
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
                    if (showTopInfo) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Build ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) � Pure-black OLED mask. Scroll position remembered.",
                            style = MaterialTheme.typography.labelSmall,
                            color = OledPalette.TextDim
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(OledPalette.Panel)
                    .border(1.dp, OledPalette.Border, RoundedCornerShape(12.dp))
            ) {
                listOf(0 to "WIDGET ARRAY", 1 to "DISPLAY & POWER").forEach { (tabIndex, tabTitle) ->
                    val active = mainTab == tabIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) OledPalette.Cyan.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { mainTab = tabIndex },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (tabIndex == 1) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = null,
                                    tint = if (active) OledPalette.Cyan else OledPalette.TextDim,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = tabTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) OledPalette.Cyan else OledPalette.TextDim,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (mainTab == 0) {
                var showArrayInfo by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("WIDGET ARRAY")
                    Spacer(Modifier.width(8.dp))
                    StatusChip("${widgets.size}", OledPalette.Violet)
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .border(1.dp, OledPalette.Border, RoundedCornerShape(12.dp))
                            .clickable { showArrayInfo = !showArrayInfo },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("?", style = MaterialTheme.typography.labelSmall, color = OledPalette.TextDim)
                    }
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = {
                            providers = hostManager.installedProviders()
                            showPicker = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
                if (showArrayInfo) {
                    Text(
                        text = "Tap a card to select. Use eye/settings/delete on each card.",
                        style = MaterialTheme.typography.labelSmall,
                        color = OledPalette.TextDim,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                    )
                }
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
                        onResetAll = {
                            selectedWidgetId = item.id
                            pendingResetId = item.id
                        },
                        onRemove = { pendingRemoveId = item.id }
                    )
                }
            }
            } else {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = OledPalette.Panel),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp))
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Burn-in mitigation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text("Micro-shifts widgets on a timer.", style = MaterialTheme.typography.bodySmall, color = OledPalette.TextDim)
                        }
                        Switch(
                            checked = p?.burnInEnabled ?: true,
                            onCheckedChange = { checked -> scope.launch { MaskPrefsRepo.setBurnIn(context, checked) } }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = OledPalette.Panel),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        var showPixelInfo by remember { mutableStateOf(false) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Pixel skip (OLED saver)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(Color.Black.copy(alpha = 0.35f)).border(1.dp, OledPalette.Border, RoundedCornerShape(11.dp)).clickable { showPixelInfo = !showPixelInfo },
                                contentAlignment = Alignment.Center
                            ) { Text("i", style = MaterialTheme.typography.labelSmall, color = OledPalette.TextDim) }
                        }
                        val skip = p?.pixelSkipPercent ?: 0
                        if (showPixelInfo) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Software black-dither overlay: turns off a % of pixels by drawing black mask pixels. On OLED, black pixels emit no light, so it can reduce power/heat at higher %. It is generally safe (less light = less wear), but it adds visible grain and is NOT the same as panel pixel-shift. Real savings depend on your OLED panel, brightness, and content.",
                                style = MaterialTheme.typography.labelSmall,
                                color = OledPalette.TextDim
                            )
                        }
                        LabeledSlider(
                            label = "Pixels skipped",
                            value = skip.toFloat(),
                            valueText = "%",
                            valueRange = 0f..75f,
                            onValueChange = { v -> scope.launch { MaskPrefsRepo.setPixelSkipPercent(context, v.roundToInt()) } }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0, 10, 25, 50).forEach { preset ->
                                val selectedPreset = skip == preset
                                Box(
                                    modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(8.dp))
                                        .background(if (selectedPreset) OledPalette.Cyan.copy(alpha = 0.18f) else Color.Transparent)
                                        .border(1.dp, if (selectedPreset) OledPalette.Cyan else OledPalette.Border, RoundedCornerShape(8.dp))
                                        .clickable { scope.launch { MaskPrefsRepo.setPixelSkipPercent(context, preset) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(if (preset == 0) "Off" else "$preset%", style = MaterialTheme.typography.labelMedium, color = if (selectedPreset) OledPalette.Cyan else OledPalette.TextDim)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Preview", style = MaterialTheme.typography.labelSmall, color = OledPalette.TextDim)
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF101820)).border(1.dp, OledPalette.Border, RoundedCornerShape(10.dp))
                        ) {
                            Row(modifier = Modifier.fillMaxSize().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)).background(OledPalette.Cyan))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Box(Modifier.width(120.dp).height(9.dp).background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(3.dp)))
                                    Spacer(Modifier.height(7.dp))
                                    Box(Modifier.width(84.dp).height(7.dp).background(Color.White.copy(alpha = 0.55f), RoundedCornerShape(3.dp)))
                                }
                                Spacer(Modifier.weight(1f))
                                Text("12:45", color = OledPalette.Green, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            com.oled.widgetmask.ui.PixelSkipOverlay(percent = skip)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = OledPalette.Panel),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp))
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Lock screen on mask exit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text("Locks when leaving mask (needs device admin).", style = MaterialTheme.typography.bodySmall, color = OledPalette.TextDim)
                        }
                        Switch(
                            checked = p?.lockScreenOnMaskExit ?: false,
                            onCheckedChange = { checked ->
                                scope.launch { MaskPrefsRepo.setLockScreenOnMaskExit(context, checked) }
                                if (checked) {
                                    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? android.app.admin.DevicePolicyManager
                                    val admin = android.content.ComponentName(context, LockAdminReceiver::class.java)
                                    if (dpm?.isAdminActive(admin) != true) {
                                        Toast.makeText(context, "Allow Any Widget on Display device admin to lock the screen on exit.", Toast.LENGTH_LONG).show()
                                        val intent = android.content.Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                                            .putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                                            .putExtra(
                                                android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                                "Allow Any Widget on Display to lock the screen when you exit the mask."
                                            )
                                        runCatching { context.startActivity(intent) }
                                    }
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = OledPalette.Panel),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp))
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-sync widgets every minute", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text("Off by default. When on, runs the force-reload path each minute only while the mask is open (never in background). Uses extra battery.", style = MaterialTheme.typography.bodySmall, color = OledPalette.TextDim)
                        }
                        Switch(
                            checked = p?.autoSyncEveryMinute ?: false,
                            onCheckedChange = { checked -> scope.launch { MaskPrefsRepo.setAutoSyncEveryMinute(context, checked) } }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = OledPalette.Panel),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("Debug / support log", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("Local-only record of reload/mask events (helps diagnose stale widgets). No network. Not enabled in background.", style = MaterialTheme.typography.bodySmall, color = OledPalette.TextDim)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                val text = com.oled.widgetmask.util.DebugLog.dump()
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("AnyWidgetOnDisplay debug log", text))
                                android.widget.Toast.makeText(context, "Debug log copied", android.widget.Toast.LENGTH_SHORT).show()
                            }) { Text("Copy log") }
                            OutlinedButton(onClick = {
                                com.oled.widgetmask.util.DebugLog.clear()
                                android.widget.Toast.makeText(context, "Debug log cleared", android.widget.Toast.LENGTH_SHORT).show()
                            }) { Text("Clear") }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // Mask controls guide sits at the bottom of Display & Power, not between options.
                var showMaskHelp by remember { mutableStateOf(false) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = OledPalette.Panel),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { showMaskHelp = !showMaskHelp },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(20.dp).clip(RoundedCornerShape(10.dp)).background(OledPalette.Cyan.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                                Text("i", style = MaterialTheme.typography.labelSmall, color = OledPalette.Cyan)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("Mask controls guide", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(if (showMaskHelp) "^" else "v", style = MaterialTheme.typography.labelSmall, color = OledPalette.TextDim)
                        }
                        if (showMaskHelp) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "View: scroll; long-press a widget to edit. Edit: drag inside frame to move; drag any of the 4 corner squares to resize. Tool panel above/below the selected frame: Zoom (+ / - / Reset), Scale (Frame only / Scale content / Reset), Reload, Info (tap for a full icon guide), and red X to remove. Double-tap empty space to exit.",
                                style = MaterialTheme.typography.labelSmall,
                                color = OledPalette.TextDim
                            )
                        }
                    }
                }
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
    onResetAll: () -> Unit,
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
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (selected) 180.dp else 110.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .border(1.dp, if (selected) OledPalette.Cyan.copy(alpha = 0.6f) else OledPalette.Border, RoundedCornerShape(12.dp))
                        .alpha(if (widget.visible) 1f else 0.35f)
                ) {
                    WidgetPreview(
                        widget = widget,
                        hostManager = hostManager,
                        modifier = Modifier.fillMaxSize(),
                        interactive = selected
                    )
                }

                Spacer(Modifier.height(10.dp))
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
                    StatusChip("${widget.widthDp}�${widget.heightDp}dp", OledPalette.Violet)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Position  X ${widget.offsetXDp.roundToInt()} � Y ${widget.offsetYDp.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Crop ${(widget.cropWidth * 100).roundToInt()}�${(widget.cropHeight * 100).roundToInt()}%" +
                        "  �  ${backgroundModeLabel(widget.backgroundMode)}" +
                        "  �  ${if (widget.scaleContent) "scaled" else "frame-only"}",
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
                IconButton(onClick = onResetAll) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Reset widget to defaults",
                        tint = OledPalette.Violet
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
    showCropOutline: Boolean = false,
    applyCrop: Boolean = true,
    interactive: Boolean = false
) {
    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
    val (baseW, baseH) = hostManager.nativeSize(info)
    // Single cached host view per appWidgetId at native size, shared with MaskActivity.
    val hostView = remember(widget.appWidgetId, info) {
        info?.let { hostManager.getHostView(it, widget.appWidgetId) }
    }
    // Key on persisted preview transform too, so "Reset widget to defaults" actually resets
    // the local interactive preview state (otherwise remember(widget.id) keeps stale zoom/pan).
    var userZoom by remember(widget.id, widget.previewZoom) { mutableStateOf(widget.previewZoom.coerceIn(0.5f, 4f)) }
    var panX by remember(widget.id, widget.previewPanX) { mutableStateOf(widget.previewPanX) }
    var panY by remember(widget.id, widget.previewPanY) { mutableStateOf(widget.previewPanY) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    BoxWithConstraints(modifier = modifier.clipToBounds().background(Color.Black)) {
        val pxPerDp = LocalDensity.current.density
        if (hostView == null || maxWidth < 40.dp || maxHeight < 32.dp) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "NO SIGNAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim
                )
            }
        } else {
            val boxW = maxWidth.value
            val boxH = maxHeight.value
            val cropX = widget.cropX.coerceIn(0f, 1f)
            val cropY = widget.cropY.coerceIn(0f, 1f)
            val cropW = widget.cropWidth.coerceIn(0.02f, 1f)
            val cropH = widget.cropHeight.coerceIn(0.02f, 1f)
            val useCrop = applyCrop && (cropX > 0f || cropY > 0f || cropW < 1f || cropH < 1f)
            val effCropX = if (useCrop) cropX else 0f
            val effCropY = if (useCrop) cropY else 0f
            val effCropW = if (useCrop) cropW else 1f
            val effCropH = if (useCrop) cropH else 1f
            // Default preview: show the whole widget (or selected crop) centered and as large
            // as the preview box allows, so it's readable and consistent. (No Frame-only
            // native-size cap here; the mask handles Frame/Content semantics.)
            val t = computeWidgetTransform(
                baseW = baseW.toFloat(),
                baseH = baseH.toFloat(),
                frameW = boxW,
                frameH = boxH,
                scaleContent = true,
                cropX = effCropX, cropY = effCropY, cropW = effCropW, cropH = effCropH,
                nativeSizeOnly = false
            )

            val maxPanX = (boxW * (userZoom - 1f)).coerceAtLeast(0f) / 2f * pxPerDp
            val maxPanY = (boxH * (userZoom - 1f)).coerceAtLeast(0f) / 2f * pxPerDp
            val clampedPanX = panX.coerceIn(-maxPanX, maxPanX)
            val clampedPanY = panY.coerceIn(-maxPanY, maxPanY)
            // Zoom/pan around the center of the preview box.
            val txDp = (t.translationXDp - boxW / 2f) * userZoom + boxW / 2f + clampedPanX / pxPerDp
            val tyDp = (t.translationYDp - boxH / 2f) * userZoom + boxH / 2f + clampedPanY / pxPerDp

            val gestureModifier = if (interactive) {
                Modifier.pointerInput(widget.id, maxWidth, maxHeight) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        userZoom = (userZoom * zoom).coerceIn(0.5f, 4f)
                        val limitX = (boxW * (userZoom - 1f)).coerceAtLeast(0f) / 2f * pxPerDp
                        val limitY = (boxH * (userZoom - 1f)).coerceAtLeast(0f) / 2f * pxPerDp
                        panX = (panX + pan.x).coerceIn(-limitX, limitX)
                        panY = (panY + pan.y).coerceIn(-limitY, limitY)
                    }
                }.pointerInput(widget.id) {
                    detectTapGestures(onDoubleTap = {
                        userZoom = 1f; panX = 0f; panY = 0f
                    })
                }
            } else Modifier

            var showHelp by remember(widget.id) { mutableStateOf(false) }
            Box(Modifier.fillMaxSize().then(gestureModifier), contentAlignment = Alignment.TopStart) {
                WidgetHostSurface(
                    hostManager = hostManager,
                    hostView = hostView,
                    // requiredSize ignores the smaller parent constraints, so the host
                    // view always lays out at its true native size (no double shrink).
                    modifier = Modifier
                        .requiredSize(baseW.dp, baseH.dp)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = t.scaleX * userZoom
                            scaleY = t.scaleY * userZoom
                            translationX = txDp * pxPerDp
                            translationY = tyDp * pxPerDp
                        },
                    onUpdate = { view ->
                        hostManager.applyWidgetStyle(
                            view,
                            widget.backgroundMode,
                            widget.forceWhiteText,
                            widget.backgroundColorArgb,
                            widget.textColorArgb
                        )
                        view.importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        view.isClickable = false
                        view.isLongClickable = false
                        view.isFocusable = false
                        view.isFocusableInTouchMode = false
                    }
                )
                if (showCropOutline && !applyCrop && (cropX > 0f || cropY > 0f || cropW < 1f || cropH < 1f)) {
                    val tFull = computeWidgetTransform(
                        baseW = baseW.toFloat(), baseH = baseH.toFloat(),
                        frameW = boxW, frameH = boxH,
                        scaleContent = true,
                        cropX = 0f, cropY = 0f, cropW = 1f, cropH = 1f,
                        nativeSizeOnly = !widget.scaleContent
                    )
                    val oxRaw = tFull.translationXDp + cropX * baseW * tFull.scaleX
                    val oyRaw = tFull.translationYDp + cropY * baseH * tFull.scaleY
                    val ox = (oxRaw - boxW / 2f) * userZoom + boxW / 2f + clampedPanX / pxPerDp
                    val oy = (oyRaw - boxH / 2f) * userZoom + boxH / 2f + clampedPanY / pxPerDp
                    Box(
                        modifier = Modifier
                            .offset(ox.dp, oy.dp)
                            .size(
                                (cropW * baseW * tFull.scaleX * userZoom).dp,
                                (cropH * baseH * tFull.scaleY * userZoom).dp
                            )
                            .border(1.dp, OledPalette.Cyan)
                    )
                }
                if (interactive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(1.dp, OledPalette.Border, RoundedCornerShape(12.dp))
                            .clickable { showHelp = !showHelp },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("i", style = MaterialTheme.typography.labelSmall, color = OledPalette.TextDim)
                    }
                    if (showHelp) {
                        Text(
                            text = "Pinch to zoom in/out � drag to move � double-tap to reset",
                            style = MaterialTheme.typography.labelSmall,
                            color = OledPalette.TextDim,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(6.dp)
                                .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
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
private fun ResizeModeChip(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val bg = if (selected) OledPalette.Cyan.copy(alpha = 0.18f) else Color.Transparent
    val border = if (selected) OledPalette.Cyan else OledPalette.Border
    val content = if (selected) OledPalette.Cyan else OledPalette.TextDim
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
                color = content,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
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
    var selectedApp by remember { mutableStateOf<String?>(null) }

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

    // Group by the owning app: first level is app icons only, second level its widgets.
    val groups = remember(filtered) {
        filtered
            .groupBy { providerAppLabel(context, it) }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
            .mapValues { entry -> entry.value.sortedBy { providerLabel(context, it).lowercase() } }
    }
    val activeApp = selectedApp?.takeIf { groups.containsKey(it) }
    val appLabels = remember(groups) { groups.keys.toList() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (activeApp == null) "Choose an app" else "Widgets � $activeApp") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.isNotBlank()) selectedApp = null
                    },
                    label = { Text("Search apps or widgets") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (activeApp != null) {
                        OutlinedButton(onClick = { selectedApp = null }) { Text("? Apps") }
                    }
                    OutlinedButton(onClick = onRefresh) { Text("Refresh") }
                }
                Spacer(Modifier.height(8.dp))
                if (groups.isEmpty()) {
                    Text(
                        if (providers.isEmpty()) {
                            "No widget providers found. Make sure the widget's app is installed and enabled."
                        } else {
                            "No apps or widgets match \"$query\"."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (activeApp == null) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                        contentPadding = PaddingValues(4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(count = appLabels.size, key = { appLabels[it] }) { index ->
                            val label = appLabels[index]
                            val firstInfo = groups[label]?.firstOrNull()
                            if (firstInfo != null) {
                                AppIconTile(
                                    label = label,
                                    packageName = firstInfo.provider.packageName,
                                    fallbackIcon = firstInfo
                                ) { selectedApp = label }
                            }
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(420.dp)) {
                        items(groups[activeApp].orEmpty(), key = { it.provider.flattenToShortString() }) { info ->
                            WidgetProviderRow(info = info, onClick = { onPick(info) })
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
private fun AppIconTile(
    label: String,
    packageName: String,
    fallbackIcon: AppWidgetProviderInfo,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val iconBitmap = remember(packageName) {
        val pm = context.packageManager
        val drawable = runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
            ?: runCatching { fallbackIcon.loadIcon(context, android.util.DisplayMetrics.DENSITY_HIGH) }.getOrNull()
        runCatching { drawable?.toBitmap(width = 128, height = 128)?.asImageBitmap() }.getOrNull()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(OledPalette.PanelElevated)
                .border(1.dp, OledPalette.Border, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = label,
                    modifier = Modifier.size(52.dp)
                )
            } else {
                Text(label.take(1).uppercase(), color = OledPalette.Cyan, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = OledPalette.TextDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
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
        val drawable = runCatching { info.loadIcon(context, android.util.DisplayMetrics.DENSITY_HIGH) }.getOrNull()
            ?: runCatching { pm.getApplicationIcon(info.provider.packageName) }.getOrNull()
        drawable?.toBitmap(width = 128, height = 128)?.asImageBitmap()
    }
    val previewBitmap = remember(info.provider) {
        val densities = listOf(
            android.util.DisplayMetrics.DENSITY_HIGH,
            android.util.DisplayMetrics.DENSITY_XHIGH,
            android.util.DisplayMetrics.DENSITY_XXHIGH,
            0
        )
        val previewDrawable = densities.firstNotNullOfOrNull { d ->
            runCatching { info.loadPreviewImage(context, d) }.getOrNull()
        } ?: runCatching {
            @Suppress("DEPRECATION")
            if (info.previewImage != 0) pm.getDrawable(info.provider.packageName, info.previewImage, null) else null
        }.getOrNull()
        previewDrawable?.toBitmap()?.asImageBitmap()
    }
    val previewLayoutId = remember(info.provider) {
        if (android.os.Build.VERSION.SDK_INT >= 31) runCatching { info.previewLayout }.getOrDefault(0) else 0
    }

    val aspect = remember(info.minWidth, info.minHeight) {
        (info.minWidth.coerceAtLeast(1).toFloat() / info.minHeight.coerceAtLeast(1).toFloat()).coerceIn(0.6f, 2.2f)
    }
    val previewW = 112.dp
    val previewH = (112f / aspect).coerceIn(56f, 96f).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(previewW, previewH)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
                .border(1.dp, OledPalette.Border, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            when {
                previewBitmap != null -> {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = label,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                previewLayoutId != 0 && android.os.Build.VERSION.SDK_INT >= 31 -> {
                    AndroidView(
                        factory = { ctx ->
                            val frame = android.widget.FrameLayout(ctx)
                            runCatching {
                                val rv = android.widget.RemoteViews(info.provider.packageName, previewLayoutId)
                                val v = rv.apply(ctx, frame)
                                frame.addView(v)
                            }
                            frame
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                iconBitmap != null -> {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = label,
                        modifier = Modifier.size(48.dp)
                    )
                }
                else -> {
                    Text("?", color = OledPalette.TextDim)
                }
            }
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
                text = "${info.minWidth}dp x ${info.minHeight}dp" + when {
                    previewBitmap != null -> ""
                    previewLayoutId != 0 -> " � layout preview"
                    else -> " � no provider preview"
                },
                style = MaterialTheme.typography.labelSmall,
                color = OledPalette.TextDim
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
    val minCrop = 0.02f
    val maxPos = 1f - minCrop
    var tab by remember(widget.id) { mutableStateOf(0) }
    var widthDp by remember(widget.id) { mutableStateOf(widget.widthDp.toFloat()) }
    var heightDp by remember(widget.id) { mutableStateOf(widget.heightDp.toFloat()) }
    var offsetX by remember(widget.id) { mutableStateOf(widget.offsetXDp) }
    var offsetY by remember(widget.id) { mutableStateOf(widget.offsetYDp) }
    var cropX by remember(widget.id) { mutableStateOf(widget.cropX.coerceIn(0f, maxPos)) }
    var cropY by remember(widget.id) { mutableStateOf(widget.cropY.coerceIn(0f, maxPos)) }
    var cropW by remember(widget.id) { mutableStateOf(widget.cropWidth.coerceIn(minCrop, (1f - cropX).coerceAtLeast(minCrop))) }
    var cropH by remember(widget.id) { mutableStateOf(widget.cropHeight.coerceIn(minCrop, (1f - cropY).coerceAtLeast(minCrop))) }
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
                        showCropOutline = true,
                        applyCrop = tab != 1,
                        interactive = true
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Layout", "Crop", "Style").forEachIndexed { index, label ->
                        val selected = tab == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) OledPalette.Cyan else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (selected) OledPalette.Cyan else OledPalette.Border,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { tab = index },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.Black else OledPalette.TextDim,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ResizeModeChip(
                                selected = !scaleContent,
                                icon = Icons.Filled.CropFree,
                                label = "Frame only",
                                modifier = Modifier.weight(1f),
                                onClick = { scaleContent = false }
                            )
                            ResizeModeChip(
                                selected = scaleContent,
                                icon = Icons.Filled.ZoomIn,
                                label = "Scale content",
                                modifier = Modifier.weight(1f),
                                onClick = { scaleContent = true }
                            )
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
                            OutlinedButton(onClick = { offsetY -= 10f }, modifier = Modifier.weight(1f)) { Text("?") }
                            Spacer(Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { offsetX -= 10f }, modifier = Modifier.weight(1f)) { Text("?") }
                            OutlinedButton(onClick = { offsetX = 0f; offsetY = 0f }, modifier = Modifier.weight(1f)) { Text("Reset") }
                            OutlinedButton(onClick = { offsetX += 10f }, modifier = Modifier.weight(1f)) { Text("?") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(onClick = { offsetY += 10f }, modifier = Modifier.weight(1f)) { Text("?") }
                            Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "X ${offsetX.roundToInt()} dp � Y ${offsetY.roundToInt()} dp",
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
                            "Visible: ${(cropW * 100).roundToInt()}% � ${(cropH * 100).roundToInt()}% " +
                                "from ${(cropX * 100).roundToInt()}%, ${(cropY * 100).roundToInt()}%.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OledPalette.TextDim
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = onOpenCrop, modifier = Modifier.fillMaxWidth()) {
                            Text("OPEN VISUAL CROP EDITOR")
                        }
                        Spacer(Modifier.height(14.dp))
                        LabeledSlider("Origin X", cropX, "${(cropX * 100).roundToInt()}%", 0f..(1f - cropW).coerceAtLeast(0f)) {
                            cropX = it.coerceIn(0f, (1f - cropW).coerceAtLeast(0f))
                        }
                        LabeledSlider("Origin Y", cropY, "${(cropY * 100).roundToInt()}%", 0f..(1f - cropH).coerceAtLeast(0f)) {
                            cropY = it.coerceIn(0f, (1f - cropH).coerceAtLeast(0f))
                        }
                        LabeledSlider("Visible width", cropW, "${(cropW * 100).roundToInt()}%", minCrop..1f) {
                            val nw = it.coerceIn(minCrop, 1f)
                            val center = cropX + cropW / 2f
                            cropW = nw
                            cropX = (center - nw / 2f).coerceIn(0f, (1f - nw).coerceAtLeast(0f))
                        }
                        LabeledSlider("Visible height", cropH, "${(cropH * 100).roundToInt()}%", minCrop..1f) {
                            val nh = it.coerceIn(minCrop, 1f)
                            val center = cropY + cropH / 2f
                            cropH = nh
                            cropY = (center - nh / 2f).coerceIn(0f, (1f - nh).coerceAtLeast(0f))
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
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = {
                    // Reset form fields to defaults (user still taps Apply to persist).
                    widthDp = 240f
                    heightDp = 120f
                    offsetX = 0f
                    offsetY = 0f
                    cropX = 0f
                    cropY = 0f
                    cropW = 1f
                    cropH = 1f
                    bgMode = 0
                    whiteText = false
                    scaleContent = true
                }) { Text("Reset form") }
                TextButton(onClick = {
                    onApply(
                        widthDp.roundToInt().coerceIn(120, 720),
                        heightDp.roundToInt().coerceIn(80, 720),
                        offsetX, offsetY, cropX, cropY, cropW, cropH, bgMode, whiteText, scaleContent
                    )
                }) { Text("Apply") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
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
    val minCrop = 0.02f
    val maxPos = 1f - minCrop

    var cropX by remember(widget.id) { mutableStateOf(widget.cropX.coerceIn(0f, maxPos)) }
    var cropY by remember(widget.id) { mutableStateOf(widget.cropY.coerceIn(0f, maxPos)) }
    var cropW by remember(widget.id) { mutableStateOf(widget.cropWidth.coerceIn(minCrop, (1f - cropX).coerceAtLeast(minCrop))) }
    var cropH by remember(widget.id) { mutableStateOf(widget.cropHeight.coerceIn(minCrop, (1f - cropY).coerceAtLeast(minCrop))) }
    var bgMode by remember(widget.id) { mutableStateOf(widget.backgroundMode.coerceIn(0, 2)) }
    var whiteText by remember(widget.id) { mutableStateOf(widget.forceWhiteText) }

    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }

    // The whole widget fills the editor area uniformly, centered, so the crop
    // rectangle can be moved and resized across the entire widget display.
    val (baseW, baseH) = hostManager.nativeSize(info)
    val hostView = remember(widget.appWidgetId, info) {
        info?.let { hostManager.getHostView(it, widget.appWidgetId) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("VISUAL CROP EDITOR", color = OledPalette.Cyan, fontWeight = FontWeight.Bold)
                Text(
                    text = "4 corner handles - drag a corner or the frame",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                SectionLabel("CROP FRAME", OledPalette.Green)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Drag inside the cyan frame to move it. Drag a corner square to resize. " +
                        "The whole widget is shown centered; the frame can move across the full widget.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OledPalette.TextDim
                )
                Spacer(Modifier.height(8.dp))

                // Editor is outside the scrollable settings below so drag gestures are not stolen.
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .border(1.dp, OledPalette.Border, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val availW = (maxWidth.value - 8f).coerceAtLeast(80f)
                    // Fit whole widget to width (big/readable), cap height so dialog stays usable.
                    val fitW = availW / baseW.toFloat().coerceAtLeast(1f)
                    val fitH = 320f / baseH.toFloat().coerceAtLeast(1f)
                    val fit = minOf(fitW, fitH).coerceAtLeast(0.05f)
                    val displayWdp = (baseW * fit).dp
                    val displayHdp = (baseH * fit).dp
                    // Size the editor to the actual widget display (no dead space).
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((displayHdp.value + 8f).dp),
                        contentAlignment = Alignment.Center
                    ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        val displayWpx = with(density) { displayWdp.toPx() }
                        val displayHpx = with(density) { displayHdp.toPx() }
                        val handleHitPx = with(density) { 30.dp.toPx() }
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
                                                        cropW = (cropW + cropX - nx).coerceIn(minCrop, (1f - nx).coerceAtLeast(minCrop))
                                                        cropH = (cropH + cropY - ny).coerceIn(minCrop, (1f - ny).coerceAtLeast(minCrop))
                                                        cropX = nx
                                                        cropY = ny
                                                    }
                                                    2 -> {
                                                        val ny = (cropY + dy).coerceIn(0f, cropY + cropH - minCrop)
                                                        cropW = (cropW + dx).coerceIn(minCrop, (1f - cropX).coerceAtLeast(minCrop))
                                                        cropH = (cropH + cropY - ny).coerceIn(minCrop, (1f - ny).coerceAtLeast(minCrop))
                                                        cropY = ny
                                                    }
                                                    3 -> {
                                                        val nx = (cropX + dx).coerceIn(0f, cropX + cropW - minCrop)
                                                        cropW = (cropW + cropX - nx).coerceIn(minCrop, (1f - nx).coerceAtLeast(minCrop))
                                                        cropH = (cropH + dy).coerceIn(minCrop, (1f - cropY).coerceAtLeast(minCrop))
                                                        cropX = nx
                                                    }
                                                    4 -> {
                                                        cropW = (cropW + dx).coerceIn(minCrop, (1f - cropX).coerceAtLeast(minCrop))
                                                        cropH = (cropH + dy).coerceIn(minCrop, (1f - cropY).coerceAtLeast(minCrop))
                                                    }
                                                }
                                            }
                                        )
                                    }
                            ) {
                                WidgetHostSurface(
                                    hostManager = hostManager,
                                    hostView = hostView,
                                    // requiredSize keeps the host at native size even when
                                    // the editor display box is smaller than baseW x baseH.
                                    modifier = Modifier
                                        .requiredSize(baseW.dp, baseH.dp)
                                        .graphicsLayer {
                                            transformOrigin = TransformOrigin(0f, 0f)
                                            scaleX = fit
                                            scaleY = fit
                                        },
                                    onUpdate = { view ->
                                        hostManager.applyWidgetStyle(view, bgMode, whiteText)
                                        view.importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                        view.isClickable = false
                                        view.isLongClickable = false
                                        view.isFocusable = false
                                        view.isFocusableInTouchMode = false
                                    }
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
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "Crop X ${(cropX * 100).roundToInt()}%  Y ${(cropY * 100).roundToInt()}%  " +
                        "W ${(cropW * 100).roundToInt()}%  H ${(cropH * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.Cyan
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                LabeledSlider("Origin X", cropX, "${(cropX * 100).roundToInt()}%", 0f..(1f - cropW).coerceAtLeast(0f)) {
                    cropX = it.coerceIn(0f, (1f - cropW).coerceAtLeast(0f))
                }
                LabeledSlider("Origin Y", cropY, "${(cropY * 100).roundToInt()}%", 0f..(1f - cropH).coerceAtLeast(0f)) {
                    cropY = it.coerceIn(0f, (1f - cropH).coerceAtLeast(0f))
                }
                LabeledSlider("Visible width", cropW, "${(cropW * 100).roundToInt()}%", minCrop..1f) {
                    val nw = it.coerceIn(minCrop, 1f)
                    val center = cropX + cropW / 2f
                    cropW = nw
                    cropX = (center - nw / 2f).coerceIn(0f, (1f - nw).coerceAtLeast(0f))
                }
                LabeledSlider("Visible height", cropH, "${(cropH * 100).roundToInt()}%", minCrop..1f) {
                    val nh = it.coerceIn(minCrop, 1f)
                    val center = cropY + cropH / 2f
                    cropH = nh
                    cropY = (center - nh / 2f).coerceIn(0f, (1f - nh).coerceAtLeast(0f))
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


