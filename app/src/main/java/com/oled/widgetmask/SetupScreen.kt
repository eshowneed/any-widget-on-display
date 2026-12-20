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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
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

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Any widget, on display",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Pick any Android widget and show it fullscreen on a pure-black OLED display.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onEnterMask,
                        enabled = widgets.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Text("Show on display")
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (widgets.isEmpty()) "Add a widget below to enable the display."
                        else "Opens the fullscreen black mask with your widgets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${widgets.size} widget${if (widgets.size == 1) "" else "s"} on display",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Widgets", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { openPicker() }) { Text("Add widget") }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tap a widget to select it. Use the eye to hide/show on display, settings to edit, and trash to remove. The list remembers its scroll position.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(widgets, key = { _, item -> item.id }) { index, item ->
                    val info = hostManager.getInfo(item.appWidgetId)
                    WidgetRow(
                        index = index,
                        widget = item,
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
                    Spacer(Modifier.height(8.dp))
                    Divider()
                    Spacer(Modifier.height(12.dp))
                    Text("Selected widget", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))

                    if (selected == null) {
                        Text("No widget selected. Add a widget to configure it.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val selectedLabel = hostManager.getInfo(selected.appWidgetId)?.let { providerLabel(context, it) }
                            ?: "Widget #${selected.appWidgetId}"
                        Text(selectedLabel, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = (if (selected.visible) "Visible on display" else "Hidden from display") +
                                " · ${selected.widthDp}x${selected.heightDp}dp · offset ${selected.offsetXDp.roundToInt()}, ${selected.offsetYDp.roundToInt()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Crop ${(selected.cropWidth * 100).roundToInt()}% x ${(selected.cropHeight * 100).roundToInt()}% " +
                                "at ${(selected.cropX * 100).roundToInt()}%, ${(selected.cropY * 100).roundToInt()}%. " +
                                "Background: ${backgroundModeLabel(selected.backgroundMode)}${if (selected.forceWhiteText) ", white text" else ""}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showSettingsDialog = true }) { Text("Settings") }
                            OutlinedButton(onClick = { showCropDialog = true }) { Text("Crop & styling") }
                        }
                    }
                    Text("OLED protection", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Burn-in mitigation")
                            Text(
                                "Shifts widgets by a few pixels on a timer (horizontal, tiny vertical).",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = p?.burnInEnabled ?: true,
                            onCheckedChange = { checked -> scope.launch { MaskPrefsRepo.setBurnIn(context, checked) } }
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Tip: In mask, long-press empty space or a widget to edit. Drag to move, drag the blue corner handle to resize, tap the red X to remove. Tap empty space to lock; double-tap to exit. In setup, use the eye/settings/trash icons per widget; Settings holds size/offset and crop/styling.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun WidgetRow(
    index: Int,
    widget: MaskWidget,
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    onToggleVisible: () -> Unit,
    onOpenSettings: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                Text("${index + 1}. $label", maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    (if (widget.visible) "Visible" else "Hidden") +
                        " · ${widget.widthDp}x${widget.heightDp}dp · x=${widget.offsetXDp.roundToInt()} y=${widget.offsetYDp.roundToInt()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onToggleVisible) {
                Icon(
                    imageVector = if (widget.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = if (widget.visible) "Hide on display" else "Show on display"
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Widget settings")
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Delete, contentDescription = "Remove widget")
            }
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
    var widthDp by remember(widget.id) { mutableStateOf(widget.widthDp.toFloat()) }
    var heightDp by remember(widget.id) { mutableStateOf(widget.heightDp.toFloat()) }
    var offsetX by remember(widget.id) { mutableStateOf(widget.offsetXDp) }
    var offsetY by remember(widget.id) { mutableStateOf(widget.offsetYDp) }
    var cropX by remember(widget.id) { mutableStateOf(widget.cropX.coerceIn(0f, 1f - minCrop)) }
    var cropY by remember(widget.id) { mutableStateOf(widget.cropY.coerceIn(0f, 1f - minCrop)) }
    var cropW by remember(widget.id) { mutableStateOf(widget.cropWidth.coerceIn(minCrop, 1f - cropX)) }
    var cropH by remember(widget.id) { mutableStateOf(widget.cropHeight.coerceIn(minCrop, 1f - cropY)) }
    var bgMode by remember(widget.id) { mutableStateOf(widget.backgroundMode.coerceIn(0, 2)) }
    var whiteText by remember(widget.id) { mutableStateOf(widget.forceWhiteText) }

    val previewWidget = widget.copy(
        widthDp = widthDp.roundToInt(),
        heightDp = heightDp.roundToInt(),
        cropX = cropX, cropY = cropY, cropWidth = cropW, cropHeight = cropH,
        backgroundMode = bgMode, forceWhiteText = whiteText
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Widget settings") },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
                if (info != null) {
                    val hostView = remember(widget.appWidgetId) {
                        hostManager.createHostView(info, widget.appWidgetId, previewWidget.widthDp, previewWidget.heightDp)
                    }
                    val pw = 220.dp
                    val ph = (220f * previewWidget.heightDp / previewWidget.widthDp).coerceIn(90f, 180f).dp
                    Text("Preview", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Box(modifier = Modifier.size(pw, ph).clipToBounds().background(Color.Black).border(1.dp, MaterialTheme.colorScheme.outline)) {
                        AndroidView(
                            factory = {
                                (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                                hostView.apply {
                                    importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                    isClickable = false; isLongClickable = false
                                    isFocusable = false; isFocusableInTouchMode = false
                                }
                            },
                            update = { v ->
                                hostManager.updateSize(v, previewWidget.widthDp, previewWidget.heightDp)
                                hostManager.applyWidgetStyle(v, bgMode, whiteText)
                            },
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                                val sx = 1f / cropW; val sy = 1f / cropH
                                scaleX = sx; scaleY = sy
                                translationX = -cropX * size.width * sx
                                translationY = -cropY * size.height * sy
                            }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                Text("Width: ${widthDp.roundToInt()} dp", style = MaterialTheme.typography.bodySmall)
                Slider(value = widthDp, onValueChange = { widthDp = it }, valueRange = 120f..720f)
                Text("Height: ${heightDp.roundToInt()} dp", style = MaterialTheme.typography.bodySmall)
                Slider(value = heightDp, onValueChange = { heightDp = it }, valueRange = 80f..720f)

                Text("Position offset", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { offsetX -= 10f }, modifier = Modifier.weight(1f)) { Text("Left") }
                    OutlinedButton(onClick = { offsetX += 10f }, modifier = Modifier.weight(1f)) { Text("Right") }
                    OutlinedButton(onClick = { offsetY -= 10f }, modifier = Modifier.weight(1f)) { Text("Up") }
                    OutlinedButton(onClick = { offsetY += 10f }, modifier = Modifier.weight(1f)) { Text("Down") }
                }
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = { offsetX = 0f; offsetY = 0f }) { Text("Reset offset") }

                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Crop & styling", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(onClick = onOpenCrop) { Text("Open editor") }
                }
                Text(
                    "Visible: ${(cropW * 100).roundToInt()}% x ${(cropH * 100).roundToInt()}% at ${(cropX * 100).roundToInt()}%, ${(cropY * 100).roundToInt()}%. " +
                        "Background: ${backgroundModeLabel(bgMode)}${if (whiteText) ", white text" else ""}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onApply(widthDp.roundToInt(), heightDp.roundToInt(), offsetX, offsetY, cropX, cropY, cropW, cropH, bgMode, whiteText)
            }) { Text("Apply") }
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
    val minCrop = 0.1f
    val maxPos = 1f - minCrop

    var cropX by remember(widget.id) { mutableStateOf(widget.cropX.coerceIn(0f, maxPos)) }
    var cropY by remember(widget.id) { mutableStateOf(widget.cropY.coerceIn(0f, maxPos)) }
    var cropW by remember(widget.id) { mutableStateOf(widget.cropWidth.coerceIn(minCrop, 1f - cropX)) }
    var cropH by remember(widget.id) { mutableStateOf(widget.cropHeight.coerceIn(minCrop, 1f - cropY)) }
    var bgMode by remember(widget.id) { mutableStateOf(widget.backgroundMode.coerceIn(0, 2)) }
    var whiteText by remember(widget.id) { mutableStateOf(widget.forceWhiteText) }

    val info = remember(widget.appWidgetId) { hostManager.getInfo(widget.appWidgetId) }
    val previewW = 280.dp
    val previewH = (280f * widget.heightDp / widget.widthDp).coerceIn(120f, 260f).dp
    val previewWpx = with(density) { previewW.toPx() }
    val previewHpx = with(density) { previewH.toPx() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crop & styling") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Drag the blue rectangle over the widget to pick the exact visible spot. Drag its bottom-right corner to resize.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))

                if (info == null) {
                    Box(
                        modifier = Modifier
                            .size(previewW, previewH)
                            .background(Color.Black)
                    )
                    Text(
                        "Live preview unavailable for this widget; sliders still work.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    val hostView = remember(widget.appWidgetId) {
                        hostManager.createHostView(info, widget.appWidgetId, widget.widthDp, widget.heightDp)
                    }
                    Box(
                        modifier = Modifier
                            .size(previewW, previewH)
                            .clipToBounds()
                            .background(Color.Black)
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
                                hostManager.updateSize(view, widget.widthDp, widget.heightDp)
                                hostManager.applyWidgetStyle(view, bgMode, whiteText)
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (cropX * previewWpx).roundToInt(),
                                        (cropY * previewHpx).roundToInt()
                                    )
                                }
                                .size((cropW * previewW.value).dp, (cropH * previewH.value).dp)
                                .border(2.dp, Color(0xFF4A90E2))
                                .pointerInput(widget.id) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        cropX = (cropX + drag.x / previewWpx).coerceIn(0f, 1f - cropW)
                                        cropY = (cropY + drag.y / previewHpx).coerceIn(0f, 1f - cropH)
                                    }
                                }
                        ) {
                            val handle = Modifier.size(24.dp).background(Color(0xFF4A90E2))
                            // Top-left: moves origin, adjusts size inversely.
                            Box(
                                modifier = handle.align(Alignment.TopStart).pointerInput(widget.id) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        val dx = drag.x / previewWpx
                                        val dy = drag.y / previewHpx
                                        val newX = (cropX + dx).coerceIn(0f, cropX + cropW - minCrop)
                                        val newY = (cropY + dy).coerceIn(0f, cropY + cropH - minCrop)
                                        cropW = (cropW + (cropX - newX)).coerceIn(minCrop, 1f - newX)
                                        cropH = (cropH + (cropY - newY)).coerceIn(minCrop, 1f - newY)
                                        cropX = newX; cropY = newY
                                    }
                                }
                            )
                            // Top-right
                            Box(
                                modifier = handle.align(Alignment.TopEnd).pointerInput(widget.id) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        val dx = drag.x / previewWpx
                                        val dy = drag.y / previewHpx
                                        val newY = (cropY + dy).coerceIn(0f, cropY + cropH - minCrop)
                                        cropW = (cropW + dx).coerceIn(minCrop, 1f - cropX)
                                        cropH = (cropH + (cropY - newY)).coerceIn(minCrop, 1f - newY)
                                        cropY = newY
                                    }
                                }
                            )
                            // Bottom-left
                            Box(
                                modifier = handle.align(Alignment.BottomStart).pointerInput(widget.id) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        val dx = drag.x / previewWpx
                                        val dy = drag.y / previewHpx
                                        val newX = (cropX + dx).coerceIn(0f, cropX + cropW - minCrop)
                                        cropW = (cropW + (cropX - newX)).coerceIn(minCrop, 1f - newX)
                                        cropH = (cropH + dy).coerceIn(minCrop, 1f - cropY)
                                        cropX = newX
                                    }
                                }
                            )
                            // Bottom-right
                            Box(
                                modifier = handle.align(Alignment.BottomEnd).pointerInput(widget.id) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        cropW = (cropW + drag.x / previewWpx).coerceIn(minCrop, 1f - cropX)
                                        cropH = (cropH + drag.y / previewHpx).coerceIn(minCrop, 1f - cropY)
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    "Crop X ${(cropX * 100).roundToInt()}%  Y ${(cropY * 100).roundToInt()}%  " +
                        "W ${(cropW * 100).roundToInt()}%  H ${(cropH * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall
                )
                Text("Horizontal position", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = cropX,
                    onValueChange = { cropX = it.coerceIn(0f, 1f - cropW) },
                    valueRange = 0f..maxPos
                )
                Text("Vertical position", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = cropY,
                    onValueChange = { cropY = it.coerceIn(0f, 1f - cropH) },
                    valueRange = 0f..maxPos
                )
                Text("Visible width", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = cropW,
                    onValueChange = { cropW = it.coerceIn(minCrop, 1f - cropX) },
                    valueRange = minCrop..1f
                )
                Text("Visible height", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = cropH,
                    onValueChange = { cropH = it.coerceIn(minCrop, 1f - cropY) },
                    valueRange = minCrop..1f
                )
                OutlinedButton(onClick = { cropX = 0f; cropY = 0f; cropW = 1f; cropH = 1f }) {
                    Text("Reset crop to full widget")
                }

                Spacer(Modifier.height(12.dp))
                Text("Background", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Original", "Transparent", "Black").forEachIndexed { index, label ->
                        val rowModifier = Modifier.weight(1f)
                        if (bgMode == index) {
                            Button(onClick = { bgMode = index }, modifier = rowModifier) { Text(label) }
                        } else {
                            OutlinedButton(onClick = { bgMode = index }, modifier = rowModifier) { Text(label) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Force white text", modifier = Modifier.weight(1f))
                    Switch(checked = whiteText, onCheckedChange = { whiteText = it })
                }
                Text(
                    "Best effort: some widgets repaint their own background or text. Black background is the most reliable OLED option; transparent and white text may not work on every widget.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(cropX, cropY, cropW, cropH, bgMode, whiteText) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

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


