package com.oled.widgetmask

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

    var pendingWidgetId by remember { mutableStateOf<Int?>(null) }
    var pendingAppWidgetInfo by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var providers by remember { mutableStateOf<List<AppWidgetProviderInfo>>(emptyList()) }
    var selectedWidgetId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) { MaskPrefsRepo.ensureMigrated(context) }

    val configureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val appWidgetId = pendingWidgetId
        val info = pendingAppWidgetInfo
        if (result.resultCode == Activity.RESULT_OK && appWidgetId != null && info != null) {
            scope.launch {
                MaskPrefsRepo.addWidget(
                    context = context,
                    appWidgetId = appWidgetId,
                    widthDp = info.minWidth.coerceAtLeast(120).dpToApproxDp(),
                    heightDp = info.minHeight.coerceAtLeast(80).dpToApproxDp()
                )
            }
        } else if (appWidgetId != null) {
            hostManager.deleteId(appWidgetId)
        }
        pendingWidgetId = null
        pendingAppWidgetInfo = null
    }

    fun bindAndMaybeConfigure(info: AppWidgetProviderInfo) {
        val appWidgetId = hostManager.allocateId()
        val bound = hostManager.canBind(appWidgetId, info.provider)
        if (!bound) {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            }
            context.startActivity(bindIntent)
            hostManager.deleteId(appWidgetId)
            return
        }

        val configure = info.configure
        if (configure != null) {
            pendingWidgetId = appWidgetId
            pendingAppWidgetInfo = info
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            configureLauncher.launch(intent)
        } else {
            scope.launch {
                MaskPrefsRepo.addWidget(
                    context = context,
                    appWidgetId = appWidgetId,
                    widthDp = info.minWidth.coerceAtLeast(120).dpToApproxDp(),
                    heightDp = info.minHeight.coerceAtLeast(80).dpToApproxDp()
                )
            }
        }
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

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text("1) Pick widgets", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { openPicker() }) { Text("Add widget") }
                OutlinedButton(onClick = onEnterMask, enabled = widgets.isNotEmpty()) { Text("Enter mask") }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Widgets on mask: ${widgets.size}. Tap one to adjust. List remembers scroll position.",
                style = MaterialTheme.typography.bodySmall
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
                        onRemove = {
                            scope.launch {
                                val id = item.appWidgetId
                                MaskPrefsRepo.removeWidget(context, item.id)
                                hostManager.deleteId(id)
                            }
                        }
                    )
                }

                item {
                    Spacer(Modifier.height(8.dp))
                    Divider()
                    Spacer(Modifier.height(12.dp))
                    Text("2) Selected widget size", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))

                    if (selected == null) {
                        Text("No widget selected. Add a widget to configure it.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Width: ${selected.widthDp} dp")
                        Slider(
                            value = selected.widthDp.toFloat(),
                            onValueChange = { v ->
                                val id = selected.id
                                scope.launch { MaskPrefsRepo.updateWidget(context, id) { it.copy(widthDp = v.roundToInt()) } }
                            },
                            valueRange = 120f..720f
                        )
                        Text("Height: ${selected.heightDp} dp")
                        Slider(
                            value = selected.heightDp.toFloat(),
                            onValueChange = { v ->
                                val id = selected.id
                                scope.launch { MaskPrefsRepo.updateWidget(context, id) { it.copy(heightDp = v.roundToInt()) } }
                            },
                            valueRange = 80f..720f
                        )

                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = {
                                val id = selected.id
                                scope.launch { MaskPrefsRepo.updateWidget(context, id) { it.copy(offsetXDp = it.offsetXDp - 10f) } }
                            }) { Text("Left") }
                            OutlinedButton(onClick = {
                                val id = selected.id
                                scope.launch { MaskPrefsRepo.updateWidget(context, id) { it.copy(offsetXDp = it.offsetXDp + 10f) } }
                            }) { Text("Right") }
                            OutlinedButton(onClick = {
                                val id = selected.id
                                scope.launch { MaskPrefsRepo.updateWidget(context, id) { it.copy(offsetYDp = it.offsetYDp - 10f) } }
                            }) { Text("Up") }
                            OutlinedButton(onClick = {
                                val id = selected.id
                                scope.launch { MaskPrefsRepo.updateWidget(context, id) { it.copy(offsetYDp = it.offsetYDp + 10f) } }
                            }) { Text("Down") }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = {
                            val id = selected.id
                            scope.launch { MaskPrefsRepo.updateWidget(context, id) { it.copy(offsetXDp = 0f, offsetYDp = 0f) } }
                        }) { Text("Reset offset") }
                    }

                    Spacer(Modifier.height(16.dp))
                    Divider()
                    Spacer(Modifier.height(16.dp))

                    Text("3) OLED safety (global)", style = MaterialTheme.typography.titleMedium)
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

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show mask hint")
                            Text("Tiny hint text in the mask (bottom-left).", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = p?.showHint ?: true,
                            onCheckedChange = { checked -> scope.launch { MaskPrefsRepo.setShowHint(context, checked) } }
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Tip: In mask, long-press a widget to move/resize it. Tap empty space to lock. Double-tap empty space to exit. Use 'Add widget' to place more widgets.",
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
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${index + 1}. $label", maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "id=${widget.appWidgetId}  ${widget.widthDp}x${widget.heightDp}dp  x=${widget.offsetXDp.roundToInt()} y=${widget.offsetYDp.roundToInt()}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            TextButton(onClick = onRemove) { Text("Remove") }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a widget") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Showing ${providers.size} widget providers installed on this device.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRefresh) { Text("Refresh") }
                }
                Spacer(Modifier.height(8.dp))
                if (providers.isEmpty()) {
                    Text(
                        "No widget providers found. Make sure the widget's app is installed and enabled.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(420.dp)) {
                        itemsIndexed(providers) { index, info ->
                            WidgetProviderRow(info = info, onClick = { onPick(info) })
                            if (index < providers.lastIndex) {
                                Divider()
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

private fun providerLabel(context: android.content.Context, info: AppWidgetProviderInfo): String {
    val pm = context.packageManager
    val appLabel = runCatching {
        val appInfo = pm.getApplicationInfo(info.provider.packageName, 0)
        pm.getApplicationLabel(appInfo).toString()
    }.getOrNull()

    val widgetLabel = runCatching { info.loadLabel(pm) }.getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: info.provider.shortClassName

    return if (!appLabel.isNullOrBlank() && !widgetLabel.contains(appLabel, ignoreCase = true)) {
        "$appLabel - $widgetLabel"
    } else {
        widgetLabel
    }
}

private fun providerDescription(info: AppWidgetProviderInfo): String {
    return info.provider.flattenToShortString()
}

private fun Int.dpToApproxDp(): Int {
    // AppWidgetProviderInfo min sizes are already in dp-ish units.
    return this.coerceIn(80, 800)
}


