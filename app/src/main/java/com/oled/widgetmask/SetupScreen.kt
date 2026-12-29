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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Undo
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import com.oled.widgetmask.ui.theme.OledPalette
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.MaskWidget
import com.oled.widgetmask.widget.WidgetHostManager
import com.oled.widgetmask.widget.WidgetHostSurface
import com.oled.widgetmask.widget.fixedTopStartSize
import com.oled.widgetmask.widget.computeCropWindowNorm
import com.oled.widgetmask.widget.computeWidgetTransform
import com.oled.widgetmask.widget.visibleWidgetCrop
import com.oled.widgetmask.widget.displayFrameSize
import com.oled.widgetmask.widget.scaled
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    hostManager: WidgetHostManager,
    onEnterMask: (focusWidgetId: Long?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by MaskPrefsRepo.flow(context).collectAsState(initial = null)

    var pendingWidgetId by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendingAppWidgetInfo by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
    var showPicker by remember { mutableStateOf(false) }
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
                                cropModel = 2,
                                cropWinX = 0f,
                                cropWinY = 0f,
                                cropWinW = 1f,
                                cropWinH = 1f,
                                contentOffsetXDp = 0f,
                                contentOffsetYDp = 0f,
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
                            .clickable(enabled = ctaEnabled) { onEnterMask(null) },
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
                            text = "Build ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) ï¿½ Pure-black OLED mask. Scroll position remembered.",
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
                        onResetAll = {
                            selectedWidgetId = item.id
                            pendingResetId = item.id
                        },
                        onOpenMask = {
                            selectedWidgetId = item.id
                            onEnterMask(item.id)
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showMaskHelp = !showMaskHelp }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(OledPalette.Cyan.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.HelpOutline, contentDescription = null, tint = OledPalette.Cyan, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("Mask controls guide", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Icon(if (showMaskHelp) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = OledPalette.TextDim)
                        }
                        if (showMaskHelp) {
                            Spacer(Modifier.height(12.dp))
                            val helpSections = listOf(
                                "Canvas & Gestures" to listOf(
                                    Triple(Icons.Filled.OpenWith, "Select & Reposition", "Scroll to browse. Long-press a widget to edit. While selected (in any tab), drag inside the canvas to reposition the widget inside the frame."),
                                    Triple(Icons.Filled.DragIndicator, "Move Canvas Frame", "Drag the blue MOVE CANVAS pill above the top edge to move the whole frame anywhere on the mask."),
                                    Triple(Icons.Filled.CropFree, "Resize Frame", "Drag any blue corner handle (outside the Crop tab) to resize the outer canvas frame.")
                                ),
                                "Crop Window" to listOf(
                                    Triple(Icons.Filled.Crop, "Hide-Only Window", "Open the Crop tab: the cyan window hides outside area without zooming. Drag any of the 4 cyan corner knobs to resize, drag edges to move, or drag inside to slide the widget."),
                                    Triple(Icons.Filled.Check, "Apply / Cancel", "Apply keeps the exact selected pixels in place. Cancel or Back reverts the draft.")
                                ),
                                "Zoom, Style & Text" to listOf(
                                    Triple(Icons.Filled.ZoomIn, "Transform & Zoom", "Transform tab scales, rotates, flips, and aligns widget content inside the fixed canvas frame."),
                                    Triple(Icons.Filled.Palette, "Custom Color Picker", "Look tab controls opacity, rounded corners, background, and widget tint. Tap Pick to open the color picker with hex & RGBA sliders."),
                                    Triple(Icons.Filled.TextFields, "Caption Text", "Text tab adds a draggable caption with size, alignment, and full color picker.")
                                ),
                                "History & Exit" to listOf(
                                    Triple(Icons.Filled.Undo, "Undo History", "Undo restores previous edits even after tapping Done and reselecting (kept until the app closes)."),
                                    Triple(Icons.Filled.RestartAlt, "Reset All", "Reset restores size, crop, position, zoom, colors, opacity, rotation, and caption to defaults."),
                                    Triple(Icons.Filled.Check, "Lock & Exit", "Tap empty space to deselect and lock. Double-tap empty space or press Back to exit the mask.")
                                )
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                helpSections.forEach { (sectionTitle, items) ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF0A111A))
                                            .border(1.dp, OledPalette.Border.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = sectionTitle.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OledPalette.Cyan,
                                            fontWeight = FontWeight.Bold
                                        )
                                        items.forEach { (icon, title, body) ->
                                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(OledPalette.Cyan.copy(alpha = 0.14f))
                                                        .border(1.dp, OledPalette.Cyan.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(icon, contentDescription = null, tint = OledPalette.Cyan, modifier = Modifier.size(16.dp))
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(title, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.SemiBold)
                                                    Spacer(Modifier.height(1.dp))
                                                    Text(body, style = MaterialTheme.typography.bodySmall, color = OledPalette.TextDim)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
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
    onResetAll: () -> Unit,
    onOpenMask: () -> Unit,
    onRemove: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    var showOriginal by remember(widget.id) { mutableStateOf(false) }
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
            val cardInfo = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
            val (cardBw, cardBh) = hostManager.nativeSize(cardInfo)
            val cardVisCrop = run {
                val (cardFw, cardFh) = widget.displayFrameSize()
                val w = computeCropWindowNorm(widget, cardFw, cardFh, cardBw.toFloat(), cardBh.toFloat())
                val isFull = w[0] < 0.005f && w[1] < 0.005f && w[2] > 0.995f && w[3] > 0.995f
                if (isFull) null else w
            }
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
                        showAsMask = !showOriginal,
                        showCropOutline = false
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(1.dp, OledPalette.Border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (showOriginal) "WIDGET" else "MASK VIEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showOriginal) OledPalette.TextDim else OledPalette.Cyan,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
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
                    StatusChip("${widget.widthDp}×${widget.heightDp}dp", OledPalette.Violet)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Position  X ${widget.offsetXDp.roundToInt()} • Y ${widget.offsetYDp.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledPalette.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = (when {
                        cardVisCrop == null -> "Full widget"
                        else -> "Crop ${(cardVisCrop[2] * 100).roundToInt()}% x ${(cardVisCrop[3] * 100).roundToInt()}%"
                    }) + " | ${backgroundModeLabel(widget.backgroundMode)}" +
                        " | ${if (widget.scaleContent) "scaled" else "frame-only"}",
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
                IconButton(onClick = onOpenMask) {
                    Icon(
                        Icons.Filled.OpenInFull,
                        contentDescription = "Show this widget in mask",
                        tint = OledPalette.Cyan
                    )
                }
                IconButton(onClick = { showOriginal = !showOriginal }) {
                    Icon(
                        imageVector = if (showOriginal) Icons.Filled.Image else Icons.Filled.CropFree,
                        contentDescription = if (showOriginal) "Show mask preview" else "Show original widget",
                        tint = if (showOriginal) OledPalette.TextDim else OledPalette.Violet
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
    // When true, render using the same frame/zoom/crop/scale rules as MaskActivity so the
    // preview matches what the mask shows. When false, show the original full widget.
    showAsMask: Boolean = false
) {
    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
    val (baseW, baseH) = hostManager.nativeSize(info)
    // Single cached host view per appWidgetId at native size, shared with MaskActivity.
    val hostView = remember(widget.appWidgetId, info) {
        info?.let { hostManager.getHostView(it, widget.appWidgetId) }
    }
    // Some large providers declare a big minWidth/minHeight but inflate a smaller
    // wrap_content layout. Track the real drawn content bounds so previews center/fit
    // the visible widget instead of empty host padding.
    var contentBounds by remember(widget.appWidgetId) { mutableStateOf<android.graphics.RectF?>(null) }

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
            val cLeft = contentBounds?.left ?: 0f
            val cTop = contentBounds?.top ?: 0f
            val cW = (contentBounds?.width() ?: baseW.toFloat()).coerceAtLeast(1f)
            val cH = (contentBounds?.height() ?: baseH.toFloat()).coerceAtLeast(1f)
            val (frameW0, frameH0) = widget.displayFrameSize()
            val visCropRegion = if (applyCrop) {
                visibleWidgetCrop(widget, frameW0, frameH0, baseW.toFloat(), baseH.toFloat())
            } else null
            val styleHostView: (android.appwidget.AppWidgetHostView) -> Unit = { view ->
                if (showAsMask) {
                    hostManager.applyWidgetStyle(
                        view,
                        widget.backgroundMode,
                        widget.forceWhiteText,
                        widget.backgroundColorArgb,
                        widget.textColorArgb
                    )
                } else {
                    // Original (before edits): restore unstyled widget appearance.
                    hostManager.applyWidgetStyle(view, 0, false, null, null)
                }
                view.importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                view.isClickable = false
                view.isLongClickable = false
                view.isFocusable = false
                view.isFocusableInTouchMode = false
                // Post after Android layout so the inflated RemoteViews child has real bounds.
                view.post {
                    val b = hostManager.hostContentBoundsDp(view)
                    val old = contentBounds
                    val changed = when {
                        b == null && old != null -> true
                        b != null && old == null -> true
                        b != null && old != null ->
                            abs(b.left - old.left) > 1f || abs(b.top - old.top) > 1f ||
                                abs(b.width() - old.width()) > 1f || abs(b.height() - old.height()) > 1f
                        else -> false
                    }
                    if (changed) contentBounds = b
                }
            }

            if (showAsMask) {
                // Exact same model as MaskActivity: fixed canvas frame, widget placed inside
                // via computeWidgetTransform (base fit or native, * maskZoom, + pan), and pixels
                // outside the canvas crop window hidden by clipping (never zoom-to-fit).
                // Card framing only zooms/centers the preview BOX around the visible region;
                // widget and crop window share one uniform factor `fit` so they never diverge.
                val (frameW, frameH) = widget.displayFrameSize()
                val bwF = baseW.toFloat()
                val bhF = baseH.toFloat()
                val winOverride = if (applyCrop) null else floatArrayOf(0f, 0f, 1f, 1f)
                val win = computeCropWindowNorm(widget, frameW, frameH, bwF, bhF, winOverride)
                val winL = win[0] * frameW
                val winT = win[1] * frameH
                val winR = (win[0] + win[2]) * frameW
                val winB = (win[1] + win[3]) * frameH
                val rotDeg = widget.rotationDeg.coerceIn(-180f, 180f)
                val maskT = computeWidgetTransform(
                    baseW = bwF,
                    baseH = bhF,
                    frameW = frameW,
                    frameH = frameH,
                    scaleContent = widget.scaleContent,
                    maskZoom = widget.maskZoom.coerceIn(0.5f, 3f),
                    panXDp = widget.contentOffsetXDp,
                    panYDp = widget.contentOffsetYDp
                )
                // Visible region in frame coords = window ∩ rendered widget rect (fallback window).
                val wRight = maskT.translationXDp + bwF * maskT.scaleX
                val wBottom = maskT.translationYDp + bhF * maskT.scaleY
                val vL = maxOf(winL, maskT.translationXDp)
                val vT = maxOf(winT, maskT.translationYDp)
                val vR = minOf(winR, wRight)
                val vB = minOf(winB, wBottom)
                val hasVis = vR - vL >= 1f && vB - vT >= 1f
                val visLeft = if (hasVis) vL else winL
                val visTop = if (hasVis) vT else winT
                val visW = if (hasVis) (vR - vL) else (winR - winL).coerceAtLeast(1f)
                val visH = if (hasVis) (vB - vT) else (winB - winT).coerceAtLeast(1f)
                var fit = minOf(boxW / visW, boxH / visH).coerceAtLeast(0.01f)
                if (rotDeg != 0f) {
                    val rad = Math.toRadians(rotDeg.toDouble())
                    val c = abs(cos(rad)).toFloat()
                    val s = abs(sin(rad)).toFloat()
                    val rotW = visW * fit * c + visH * fit * s
                    val rotH = visW * fit * s + visH * fit * c
                    fit *= minOf(boxW / rotW.coerceAtLeast(1f), boxH / rotH.coerceAtLeast(1f)).coerceAtMost(1f)
                }
                val dispW = frameW * fit
                val dispH = frameH * fit
                val radCenter = Math.toRadians(rotDeg.toDouble())
                val cosCenter = cos(radCenter).toFloat()
                val sinCenter = sin(radCenter).toFloat()
                val visRelX = (visLeft + visW / 2f - frameW / 2f) * fit
                val visRelY = (visTop + visH / 2f - frameH / 2f) * fit
                val rotVisCx = visRelX * cosCenter - visRelY * sinCenter
                val rotVisCy = visRelX * sinCenter + visRelY * cosCenter
                val offX = boxW / 2f - dispW / 2f - rotVisCx
                val offY = boxH / 2f - dispH / 2f - rotVisCy
                val radiusDp = (widget.cornerRadiusDp.coerceIn(0f, 48f) * fit)
                Box(
                    modifier = Modifier
                        .offset(offX.dp, offY.dp)
                        .size(dispW.dp, dispH.dp)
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
                            .offset((winL * fit).dp, (winT * fit).dp)
                            .size(((winR - winL) * fit).coerceAtLeast(1f).dp, ((winB - winT) * fit).coerceAtLeast(1f).dp)
                            .clipToBounds(),
                        contentAlignment = Alignment.TopStart
                    ) {
                        val widgetLeftInWin = maskT.translationXDp - winL
                        val widgetTopInWin = maskT.translationYDp - winT
                        WidgetHostSurface(
                            hostManager = hostManager,
                            hostView = hostView,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .fixedTopStartSize(baseW.dp, baseH.dp)
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    scaleX = if (widget.flipX) -maskT.scaleX * fit else maskT.scaleX * fit
                                    scaleY = if (widget.flipY) -maskT.scaleY * fit else maskT.scaleY * fit
                                    val tx = if (widget.flipX) widgetLeftInWin + bwF * maskT.scaleX else widgetLeftInWin
                                    val ty = if (widget.flipY) widgetTopInWin + bhF * maskT.scaleY else widgetTopInWin
                                    translationX = tx * fit * pxPerDp
                                    translationY = ty * fit * pxPerDp
                                },
                            onUpdate = styleHostView
                        )
                    }
                }
                if (widget.overlayText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .offset(offX.dp, offY.dp)
                            .size(dispW.dp, dispH.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = widget.overlayText,
                            color = Color(widget.overlayTextColorArgb),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = (widget.overlayTextSizeSp.coerceIn(8, 96) * fit).sp
                            ),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.offset(
                                (widget.overlayTextOffsetX.coerceIn(-0.5f, 0.5f) * dispW).dp,
                                (widget.overlayTextOffsetY.coerceIn(-0.5f, 0.5f) * dispH).dp
                            )
                        )
                    }
                }
            } else {
                // Original widget: full unstyled widget, uniformly contained & centered in the
                // preview box regardless of how long or big the widget is.
                val scale = minOf(boxW / cW, boxH / cH).coerceAtLeast(0.01f)
                val offX = boxW / 2f - (cLeft + cW / 2f) * scale
                val offY = boxH / 2f - (cTop + cH / 2f) * scale
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
                    WidgetHostSurface(
                        hostManager = hostManager,
                        hostView = hostView,
                        modifier = Modifier
                            .fixedTopStartSize(baseW.dp, baseH.dp)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = scale
                                scaleY = scale
                                translationX = offX * pxPerDp
                                translationY = offY * pxPerDp
                            },
                        onUpdate = styleHostView
                    )
                    if (showCropOutline && visCropRegion != null) {
                        val nx = visCropRegion[0]
                        val ny = visCropRegion[1]
                        val nw = visCropRegion[2]
                        val nh = visCropRegion[3]
                        if (nw > 0.001f && nh > 0.001f) {
                            // Kept widget region in ORIGINAL card coordinates (host drawn at offX, offY).
                            val hl = offX + nx * baseW * scale
                            val ht = offY + ny * baseH * scale
                            val hw = (nw * baseW * scale).coerceAtLeast(1f)
                            val hh = (nh * baseH * scale).coerceAtLeast(1f)
                            val leftBound = offX
                            val topBound = offY
                            val rightBound = offX + baseW * scale
                            val bottomBound = offY + baseH * scale
                            val dim = Color.Black.copy(alpha = 0.62f)
                            Box(Modifier.offset(leftBound.dp, topBound.dp).size((rightBound - leftBound).coerceAtLeast(0f).dp, (ht - topBound).coerceAtLeast(0f).dp).background(dim))
                            Box(Modifier.offset(leftBound.dp, (ht + hh).coerceAtMost(bottomBound).dp).size((rightBound - leftBound).coerceAtLeast(0f).dp, (bottomBound - (ht + hh)).coerceAtLeast(0f).dp).background(dim))
                            Box(Modifier.offset(leftBound.dp, ht.dp).size((hl - leftBound).coerceAtLeast(0f).dp, hh.dp).background(dim))
                            Box(Modifier.offset((hl + hw).coerceAtMost(rightBound).dp, ht.dp).size((rightBound - (hl + hw)).coerceAtLeast(0f).dp, hh.dp).background(dim))
                            Box(
                                modifier = Modifier
                                    .offset(hl.dp, ht.dp)
                                    .size(hw.dp, hh.dp)
                                    .border(1.5.dp, OledPalette.Cyan, RoundedCornerShape(4.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .offset(offX.dp, offY.dp)
                                    .size((baseW * scale).dp, (baseH * scale).dp)
                                    .background(Color.Black.copy(alpha = 0.7f))
                                    .border(1.5.dp, OledPalette.Cyan, RoundedCornerShape(4.dp))
                            )
                        }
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
        title = { Text(if (activeApp == null) "Choose an app" else "Widgets ï¿½ $activeApp") },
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
                    previewLayoutId != 0 -> " • layout preview"
                    else -> " • no provider preview"
                },
                style = MaterialTheme.typography.labelSmall,
                color = OledPalette.TextDim
            )
        }
    }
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


