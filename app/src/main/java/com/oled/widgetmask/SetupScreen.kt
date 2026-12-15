package com.oled.widgetmask

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.oled.widgetmask.overlay.MaskOverlayService
import com.oled.widgetmask.widget.MaskPrefs
import com.oled.widgetmask.widget.MaskPrefsRepo
import com.oled.widgetmask.widget.WidgetHostManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(activity: Activity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by MaskPrefsRepo.flow(context).collectAsState(initial = MaskPrefs())
    val hostManager = remember { WidgetHostManager(context) }

    var pendingWidgetId by remember { mutableIntStateOf(AppWidgetManager.INVALID_APPWIDGET_ID) }
    var status by remember { mutableStateOf("No widget selected") }

    // Lifecycle: start/stop widget host listening with the setup screen.
    DisposableEffect(Unit) {
        hostManager.startListening()
        onDispose { hostManager.stopListening() }
    }

    // Save a picked widget and show immediate feedback.
    fun finalizeWidget(appWidgetId: Int) {
        val info = hostManager.getInfo(appWidgetId)
        if (info == null) {
            status = "Widget not found. Please pick it again."
            Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            return
        }
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        scope.launch {
            MaskPrefsRepo.setWidgetId(context, appWidgetId)

            // Seed size from the widget's minimum size on first selection.
            val density = context.resources.displayMetrics.density
            val minWdp = ((info.minWidth / density).roundToInt()).coerceAtLeast(120)
            val minHdp = ((info.minHeight / density).roundToInt()).coerceAtLeast(80)
            if (prefs.widthDp == 240 && prefs.heightDp == 120) {
                MaskPrefsRepo.setSize(context, minWdp.coerceAtLeast(160), minHdp.coerceAtLeast(100))
            }

            val label = info.loadLabel(context.packageManager).toString()
            status = "Selected: $label"
            Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
        }
    }

    // Configure-widget launcher. Some widgets need a config activity before they render.
    val configureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val returnedId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val id = if (returnedId != AppWidgetManager.INVALID_APPWIDGET_ID) returnedId else pendingWidgetId

        if (returnedId != AppWidgetManager.INVALID_APPWIDGET_ID &&
            pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
            returnedId != pendingWidgetId
        ) {
            hostManager.deleteId(pendingWidgetId)
        }

        if (result.resultCode == Activity.RESULT_OK && id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            finalizeWidget(id)
        } else {
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) hostManager.deleteId(id)
            status = "Widget configuration cancelled."
        }
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    }

    fun maybeConfigureOrFinalize(appWidgetId: Int) {
        val info = hostManager.getInfo(appWidgetId)
        if (info?.configure != null) {
            pendingWidgetId = appWidgetId
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = info.configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            configureLauncher.launch(intent)
        } else {
            finalizeWidget(appWidgetId)
        }
    }

    // Pick-widget launcher.
    //
    // The system picker returns the allocated appWidgetId in its result Intent. It also binds
    // that id to the chosen provider. We must NOT run ACTION_APPWIDGET_BIND again here: on some
    // devices that second bind flow fails and makes the selection look like it never happened.
    val pickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val returnedId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val allocatedId = pendingWidgetId
        val appWidgetId = if (returnedId != AppWidgetManager.INVALID_APPWIDGET_ID) returnedId else allocatedId

        if (result.resultCode != Activity.RESULT_OK || appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            if (allocatedId != AppWidgetManager.INVALID_APPWIDGET_ID) hostManager.deleteId(allocatedId)
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            status = "Widget selection cancelled."
            return@rememberLauncherForActivityResult
        }

        // Clean up a stale id if a picker/ROM returned a different one.
        if (allocatedId != AppWidgetManager.INVALID_APPWIDGET_ID && allocatedId != appWidgetId) {
            hostManager.deleteId(allocatedId)
        }

        pendingWidgetId = appWidgetId
        status = "Widget selected; loading..."
        hostManager.startListening()

        if (hostManager.getInfo(appWidgetId) == null) {
            // Some providers need a moment to appear after the picker binds the id.
            scope.launch {
                delay(300)
                if (hostManager.getInfo(appWidgetId) == null) {
                    hostManager.deleteId(appWidgetId)
                    pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                    status = "Could not read widget info. Please pick it again."
                } else {
                    maybeConfigureOrFinalize(appWidgetId)
                }
            }
            return@rememberLauncherForActivityResult
        }

        maybeConfigureOrFinalize(appWidgetId)
    }

    fun launchPicker() {
        val newId = hostManager.allocateId()
        pendingWidgetId = newId
        val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, newId)
            // Some OEM picker implementations expect these extras to be present (even empty).
            putParcelableArrayListExtra(
                AppWidgetManager.EXTRA_CUSTOM_INFO,
                arrayListOf<android.appwidget.AppWidgetProviderInfo>()
            )
            putParcelableArrayListExtra(
                AppWidgetManager.EXTRA_CUSTOM_EXTRAS,
                arrayListOf<android.os.Bundle>()
            )
        }
        pickLauncher.launch(pickIntent)
    }

    val selectedInfo = remember(prefs.appWidgetId) {
        if (prefs.appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            hostManager.getInfo(prefs.appWidgetId)
        } else {
            null
        }
    }

    LaunchedEffect(selectedInfo?.provider) {
        status = if (selectedInfo != null) {
            "Selected: ${selectedInfo.loadLabel(context.packageManager)}"
        } else {
            "No widget selected"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("OLED Widget Mask") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black,
                    titleContentColor = Color(0xFFECEFF1)
                )
            )
        },
        containerColor = Color.Black
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Show a single widget on a pure black screen so OLED pixels actually turn off.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFB0BEC5)
            )

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121212))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Widgets, contentDescription = null, tint = Color(0xFF80CBC4))
                        Column(Modifier.weight(1f)) {
                            Text("Widget", fontWeight = FontWeight.SemiBold)
                            Text(status, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB0BEC5))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { launchPicker() }) { Text("Pick widget") }
                        if (prefs.appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            OutlinedButton(onClick = {
                                val old = prefs.appWidgetId
                                scope.launch { MaskPrefsRepo.clearWidget(context) }
                                hostManager.deleteId(old)
                                status = "Widget removed."
                            }) { Text("Remove") }
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121212))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Size & position", fontWeight = FontWeight.SemiBold)
                    Text("Width: ${prefs.widthDp} dp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = prefs.widthDp.toFloat(),
                        onValueChange = { v -> scope.launch { MaskPrefsRepo.setSize(context, v.roundToInt(), prefs.heightDp) } },
                        valueRange = 120f..500f
                    )
                    Text("Height: ${prefs.heightDp} dp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = prefs.heightDp.toFloat(),
                        onValueChange = { v -> scope.launch { MaskPrefsRepo.setSize(context, prefs.widthDp, v.roundToInt()) } },
                        valueRange = 80f..500f
                    )
                    Text("Horizontal offset: ${prefs.offsetXDp.roundToInt()} dp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = prefs.offsetXDp,
                        onValueChange = { v -> scope.launch { MaskPrefsRepo.setOffsets(context, v, prefs.offsetYDp) } },
                        valueRange = -200f..200f
                    )
                    Text("Vertical offset: ${prefs.offsetYDp.roundToInt()} dp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = prefs.offsetYDp,
                        onValueChange = { v -> scope.launch { MaskPrefsRepo.setOffsets(context, prefs.offsetXDp, v) } },
                        valueRange = -300f..300f
                    )
                    TextButton(onClick = { scope.launch { MaskPrefsRepo.setOffsets(context, 0f, 0f) } }) {
                        Text("Reset position")
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121212))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("OLED burn-in protection", fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Pixel shift", Modifier.weight(1f))
                        Switch(
                            checked = prefs.burnInEnabled,
                            onCheckedChange = { en ->
                                scope.launch { MaskPrefsRepo.setBurnIn(context, en, prefs.burnInIntervalSeconds, prefs.burnInShiftDp) }
                            }
                        )
                    }
                    Text("Interval: ${prefs.burnInIntervalSeconds}s (moves slightly every interval)", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = prefs.burnInIntervalSeconds.toFloat(),
                        onValueChange = { v ->
                            scope.launch { MaskPrefsRepo.setBurnIn(context, prefs.burnInEnabled, v.roundToInt(), prefs.burnInShiftDp) }
                        },
                        valueRange = 30f..300f
                    )
                    Text("Shift amount: ${prefs.burnInShiftDp} dp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = prefs.burnInShiftDp.toFloat(),
                        onValueChange = { v ->
                            scope.launch { MaskPrefsRepo.setBurnIn(context, prefs.burnInEnabled, prefs.burnInIntervalSeconds, v.roundToInt()) }
                        },
                        valueRange = 2f..20f
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Show exit hint on mask", Modifier.weight(1f))
                        Switch(checked = prefs.showHint, onCheckedChange = { scope.launch { MaskPrefsRepo.setShowHint(context, it) } })
                    }
                }
            }

            // Preview
            if (prefs.appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121212))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Preview (true black background)", fontWeight = FontWeight.SemiBold)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .background(Color.Black, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            WidgetPreview(hostManager = hostManager, prefs = prefs)
                        }
                        Text(
                            "Note: the widget's own background may not be black. For best OLED savings use a widget with a transparent/dark theme.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF90A4AE)
                        )
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121212))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Display mode", fontWeight = FontWeight.SemiBold)
                    Button(
                        onClick = {
                            if (prefs.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                                Toast.makeText(context, "Pick a widget first", Toast.LENGTH_SHORT).show()
                            } else {
                                context.startActivity(Intent(context, MaskActivity::class.java))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Open mask (fullscreen activity)") }

                    OutlinedButton(
                        onClick = {
                            if (prefs.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                                Toast.makeText(context, "Pick a widget first", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                                Toast.makeText(context, "Grant overlay permission, then tap again", Toast.LENGTH_LONG).show()
                            } else {
                                val svc = Intent(context, MaskOverlayService::class.java).apply {
                                    action = MaskOverlayService.ACTION_SHOW
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    context.startForegroundService(svc)
                                } else {
                                    context.startService(svc)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Show as overlay (over other apps)") }

                    Text(
                        "Fullscreen mode is the most reliable for true pixel-off (no status/nav bars). Overlay mode requires the \"Display over other apps\" permission and runs as a foreground service; Android may keep system bars visible depending on version.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF90A4AE)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "Exit the mask by long-pressing anywhere on the black screen (or use Back).",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF78909C)
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WidgetPreview(hostManager: WidgetHostManager, prefs: MaskPrefs) {
    val context = LocalContext.current
    val info = hostManager.getInfo(prefs.appWidgetId)
    if (info == null) {
        Text("Selected widget unavailable.", color = Color(0xFFEF9A9A))
        return
    }
    val density = context.resources.displayMetrics.density
    val widthPx = (prefs.widthDp * density).roundToInt()
    val heightPx = (prefs.heightDp * density).roundToInt()

    androidx.compose.runtime.key(prefs.appWidgetId) {
        AndroidView(
            factory = { ctx ->
                hostManager.createView(prefs.appWidgetId) ?: android.view.View(ctx).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                }
            },
            update = { view ->
                if (view is android.appwidget.AppWidgetHostView) {
                    hostManager.updateSize(view, prefs.widthDp, prefs.heightDp)
                    view.layoutParams = android.widget.FrameLayout.LayoutParams(widthPx, heightPx)
                    view.requestLayout()
                }
            },
            modifier = Modifier.size(
                width = (prefs.widthDp.coerceAtMost(320)).dp,
                height = (prefs.heightDp.coerceAtMost(180)).dp
            )
        )
    }
}
