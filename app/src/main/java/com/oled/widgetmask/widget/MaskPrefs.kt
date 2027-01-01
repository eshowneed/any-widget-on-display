package com.oled.widgetmask.widget

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.oled.widgetmask.util.DebugLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

private val Context.dataStore by preferencesDataStore(name = "mask_prefs")

data class MaskWidget(
    val id: Long = System.currentTimeMillis(),
    val appWidgetId: Int = -1,
    val widthDp: Int = 240,
    val heightDp: Int = 120,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    // Widget-picture-space crop rectangle (normalized over the widget's base size).
    // Used by cropModel == 3 (hiding follows widget pan/zoom) and legacy cropModel < 2.
    // For cropModel == 2 these stay full (0,0,1,1); rendering uses cropWin* instead.
    val cropX: Float = 0f,
    val cropY: Float = 0f,
    val cropWidth: Float = 1f,
    val cropHeight: Float = 1f,
    // Window-crop model (cropModel == 2): clipping window on the canvas frame in
    // normalized canvas coordinates (0..1). Everything outside is hidden (never zoom-to-fit).
    val cropWinX: Float = 0f,
    val cropWinY: Float = 0f,
    val cropWinW: Float = 1f,
    val cropWinH: Float = 1f,
    // Widget center offset from the canvas center, in canvas dp (applied after zoom).
    // 0,0 = centered inside the canvas frame at base placement.
    val contentOffsetXDp: Float = 0f,
    val contentOffsetYDp: Float = 0f,
    // 0 = legacy cropX/cropY/cropWidth/cropHeight (converted to hide-only window at render);
    // 2 = canvas-space cropWin* window model;
    // 3 = widget-picture-space cropX/Y/Width/Height model (window follows widget pan/zoom).
    // New in-memory instances default to 2; parseWidgets explicitly uses 0 when the JSON key is absent (old saves).
    val cropModel: Int = 2,
    // Best-effort styling overrides applied to the widget's view tree.
    // 0 = keep widget's own background, 1 = transparent, 2 = force black (most reliable on OLED).
    val backgroundMode: Int = 0,
    val forceWhiteText: Boolean = false,
    // Hidden widgets stay in the list/config but are not rendered in the mask.
    val visible: Boolean = true,
    // true = text/icons scale with the resize frame; false = only the frame grows
    // and the widget keeps its native text size. Defaults to true for upgraded installs.
    val scaleContent: Boolean = true,
    // Remembered pinch-zoom/pan of this widget's preview card on the setup screen.
    val previewZoom: Float = 1f,
    val previewPanX: Float = 0f,
    val previewPanY: Float = 0f,
    // Quick zoom on the mask (selected frame). 1.0 = default size set in settings.
    val maskZoom: Float = 1f,
    // Optional custom colors (ARGB). When non-null they override backgroundMode/forceWhiteText.
    val backgroundColorArgb: Int? = null,
    val textColorArgb: Int? = null,
    // Simple user text overlay rendered on top of the widget frame in the mask.
    val overlayText: String = "",
    val overlayTextColorArgb: Int = 0xFFFFFFFF.toInt(),
    val overlayTextSizeSp: Int = 20,
    // Normalized offset (-0.5..0.5) of the overlay text from the frame center.
    val overlayTextOffsetX: Float = 0f,
    val overlayTextOffsetY: Float = 0f,
    // Photo-editor look/transform controls (defaults keep existing widgets unchanged).
    val opacity: Float = 1f,
    val rotationDeg: Float = 0f,
    val flipX: Boolean = false,
    val flipY: Boolean = false,
    val cornerRadiusDp: Float = 0f
)

data class MaskPrefs(
    val widgets: List<MaskWidget> = emptyList(),
    val burnInEnabled: Boolean = true,
    val burnInIntervalSeconds: Int = 90,
    val burnInShiftDp: Int = 6,
    val showHint: Boolean = true,
    val setupScrollIndex: Int = 0,
    val setupScrollOffset: Int = 0,
    val maskScrollY: Int = 0,
    val lockScreenOnMaskExit: Boolean = false,
    // 0 = off. Percentage of pixels masked by a black dither pattern to save OLED power.
    val pixelSkipPercent: Int = 0,
    // Refresh widgets with the force-reload path once a minute while the mask is open.
    val autoSyncEveryMinute: Boolean = false
) {
    val primaryWidgetId: Int get() = widgets.firstOrNull()?.appWidgetId ?: -1
}

object MaskPrefsRepo {
    private val KEY_WIDGETS_JSON = stringPreferencesKey("widgets_json")
    private val KEY_WIDGETS_BACKUP = stringPreferencesKey("widgets_json_backup")

    // Legacy keys (migration only)
    private val KEY_WIDGET_ID = intPreferencesKey("app_widget_id")
    private val KEY_WIDTH_DP = intPreferencesKey("width_dp")
    private val KEY_HEIGHT_DP = intPreferencesKey("height_dp")
    private val KEY_OFFSET_X = floatPreferencesKey("offset_x_dp")
    private val KEY_OFFSET_Y = floatPreferencesKey("offset_y_dp")

    private val KEY_BURN_IN = booleanPreferencesKey("burn_in_enabled")
    private val KEY_BURN_IN_INTERVAL = intPreferencesKey("burn_in_interval_seconds")
    private val KEY_BURN_IN_SHIFT = intPreferencesKey("burn_in_shift_dp")
    private val KEY_SHOW_HINT = booleanPreferencesKey("show_hint")
    private val KEY_SETUP_SCROLL_INDEX = intPreferencesKey("setup_scroll_index")
    private val KEY_SETUP_SCROLL_OFFSET = intPreferencesKey("setup_scroll_offset")
    private val KEY_MASK_SCROLL_Y = intPreferencesKey("mask_scroll_y")
    private val KEY_LOCK_ON_MASK_EXIT = booleanPreferencesKey("lock_screen_on_mask_exit")
    private val KEY_PIXEL_SKIP_PERCENT = intPreferencesKey("pixel_skip_percent")
    private val KEY_AUTO_SYNC_MINUTE = booleanPreferencesKey("auto_sync_every_minute")

    fun flow(context: Context): Flow<MaskPrefs> = context.dataStore.data.map { p ->
        val raw = p[KEY_WIDGETS_JSON]
        val legacyId = p[KEY_WIDGET_ID] ?: -1
        val widgets = when {
            isCorruptWidgetsJson(raw) -> {
                // NEVER replace unreadable widgets_json with a default legacy widget. Serve last
                // known-good backup in memory only, and leave raw bytes untouched for recovery.
                val backup = parseWidgets(p[KEY_WIDGETS_BACKUP])
                DebugLog.log("prefs", "widgets_json unreadable (len=${raw?.length}); in-memory backup count=${backup.size}, raw preserved")
                backup
            }
            raw == null -> {
                if (legacyId != -1) {
                    listOf(
                        MaskWidget(
                            id = legacyId.toLong(),
                            appWidgetId = legacyId,
                            widthDp = p[KEY_WIDTH_DP] ?: 240,
                            heightDp = p[KEY_HEIGHT_DP] ?: 120,
                            offsetXDp = p[KEY_OFFSET_X] ?: 0f,
                            offsetYDp = p[KEY_OFFSET_Y] ?: 0f
                        )
                    )
                } else emptyList()
            }
            else -> parseWidgets(raw)
        }
        MaskPrefs(
            widgets = widgets,
            burnInEnabled = p[KEY_BURN_IN] ?: true,
            burnInIntervalSeconds = p[KEY_BURN_IN_INTERVAL] ?: 90,
            burnInShiftDp = p[KEY_BURN_IN_SHIFT] ?: 6,
            showHint = p[KEY_SHOW_HINT] ?: true,
            setupScrollIndex = p[KEY_SETUP_SCROLL_INDEX] ?: 0,
            setupScrollOffset = p[KEY_SETUP_SCROLL_OFFSET] ?: 0,
            maskScrollY = p[KEY_MASK_SCROLL_Y] ?: 0,
            lockScreenOnMaskExit = p[KEY_LOCK_ON_MASK_EXIT] ?: false,
            pixelSkipPercent = (p[KEY_PIXEL_SKIP_PERCENT] ?: 0).coerceIn(0, 75),
            autoSyncEveryMinute = p[KEY_AUTO_SYNC_MINUTE] ?: false
        )
    }

    suspend fun ensureMigrated(context: Context) {
        context.dataStore.edit { p ->
            if (p[KEY_WIDGETS_JSON] != null) return@edit
            val legacyId = p[KEY_WIDGET_ID] ?: -1
            if (legacyId != -1) {
                val migrated = listOf(
                    MaskWidget(
                        id = legacyId.toLong(),
                        appWidgetId = legacyId,
                        widthDp = p[KEY_WIDTH_DP] ?: 240,
                        heightDp = p[KEY_HEIGHT_DP] ?: 120,
                        offsetXDp = p[KEY_OFFSET_X] ?: 0f,
                        offsetYDp = p[KEY_OFFSET_Y] ?: 0f
                    )
                )
                p[KEY_WIDGETS_JSON] = encodeWidgets(migrated)
            }
        }
    }

    suspend fun addWidget(context: Context, appWidgetId: Int, widthDp: Int, heightDp: Int) {
        context.dataStore.edit { p ->
            if (blockUnsafeWidgetWrite(p, "addWidget")) return@edit
            val current = currentWidgets(p)
            if (current.any { it.appWidgetId == appWidgetId }) return@edit
            val nextY = current.maxOfOrNull { it.offsetYDp + it.heightDp + 16f } ?: 0f
            val nextId = max(System.currentTimeMillis(), (current.maxOfOrNull { it.id } ?: 0L) + 1L)
            val next = current + MaskWidget(
                id = nextId,
                appWidgetId = appWidgetId,
                widthDp = widthDp.coerceIn(80, 1200),
                heightDp = heightDp.coerceIn(60, 1200),
                offsetXDp = 0f,
                offsetYDp = nextY
            )
            writeWidgetsList(p, next)
        }
    }

    suspend fun updateWidget(context: Context, id: Long, transform: (MaskWidget) -> MaskWidget) {
        context.dataStore.edit { p ->
            if (blockUnsafeWidgetWrite(p, "updateWidget id=$id")) return@edit
            val current = currentWidgets(p)
            if (current.none { it.id == id }) return@edit
            val next = runCatching { current.map { if (it.id == id) transform(it) else it } }.getOrElse { e ->
                DebugLog.log("prefs", "updateWidget transform failed id=$id: ${e.message}; old data kept")
                return@edit
            }
            writeWidgetsList(p, next)
        }
    }

    suspend fun removeWidget(context: Context, id: Long) {
        context.dataStore.edit { p ->
            if (blockUnsafeWidgetWrite(p, "removeWidget id=$id")) return@edit
            val current = currentWidgets(p)
            writeWidgetsList(p, current.filterNot { it.id == id })
        }
    }

    suspend fun removeWidgetByAppWidgetId(context: Context, appWidgetId: Int) {
        context.dataStore.edit { p ->
            if (blockUnsafeWidgetWrite(p, "removeWidgetByAppWidgetId id=$appWidgetId")) return@edit
            val current = currentWidgets(p)
            writeWidgetsList(p, current.filterNot { it.appWidgetId == appWidgetId })
        }
    }

    suspend fun setBurnIn(context: Context, enabled: Boolean) {
        context.dataStore.edit { it[KEY_BURN_IN] = enabled }
    }

    suspend fun setShowHint(context: Context, show: Boolean) {
        context.dataStore.edit { it[KEY_SHOW_HINT] = show }
    }

    suspend fun setSetupScroll(context: Context, index: Int, offset: Int) {
        context.dataStore.edit {
            it[KEY_SETUP_SCROLL_INDEX] = max(0, index)
            it[KEY_SETUP_SCROLL_OFFSET] = max(0, offset)
        }
    }

    suspend fun setMaskScrollY(context: Context, y: Int) {
        context.dataStore.edit { it[KEY_MASK_SCROLL_Y] = max(0, y) }
    }

    suspend fun setLockScreenOnMaskExit(context: Context, enabled: Boolean) {
        context.dataStore.edit { it[KEY_LOCK_ON_MASK_EXIT] = enabled }
    }

    suspend fun setPixelSkipPercent(context: Context, percent: Int) {
        context.dataStore.edit { it[KEY_PIXEL_SKIP_PERCENT] = percent.coerceIn(0, 75) }
    }

    suspend fun setAutoSyncEveryMinute(context: Context, enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_SYNC_MINUTE] = enabled }
    }

    private fun isCorruptWidgetsJson(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return runCatching { JSONArray(raw); false }.getOrDefault(true)
    }

    /**
     * Never overwrite a non-blank widgets_json that we could not parse (or whose non-empty
     * array yielded zero valid widgets). Writing a fallback/empty list over it would wipe
     * every saved widget and all of its edits permanently.
     */
    private fun blockUnsafeWidgetWrite(
        p: androidx.datastore.preferences.core.Preferences,
        op: String
    ): Boolean {
        val raw = p[KEY_WIDGETS_JSON] ?: return false
        if (isCorruptWidgetsJson(raw)) {
            DebugLog.log("prefs", "BLOCKED $op: widgets_json is not valid JSON (len=${raw.length}); preserving raw data")
            return true
        }
        val arrLen = runCatching { JSONArray(raw).length() }.getOrDefault(0)
        if (arrLen > 0 && parseWidgets(raw).isEmpty()) {
            DebugLog.log("prefs", "BLOCKED $op: widgets_json array len=$arrLen parsed to 0 widgets; preserving raw data")
            return true
        }
        return false
    }

    private fun writeWidgetsList(
        p: androidx.datastore.preferences.core.MutablePreferences,
        next: List<MaskWidget>
    ) {
        val encoded = runCatching { encodeWidgets(next) }.getOrElse { e ->
            DebugLog.log("prefs", "encodeWidgets failed (${e.message}); aborting write, old data kept")
            return
        }
        p[KEY_WIDGETS_JSON] = encoded
        if (next.isNotEmpty()) {
            p[KEY_WIDGETS_BACKUP] = encoded
        }
    }

    private fun currentWidgets(p: androidx.datastore.preferences.core.Preferences): List<MaskWidget> {
        val raw = p[KEY_WIDGETS_JSON]
        if (raw != null) return normalizeLayout(parseWidgets(raw))
        val legacyId = p[KEY_WIDGET_ID] ?: -1
        return if (legacyId != -1) {
            listOf(
                MaskWidget(
                    id = legacyId.toLong(),
                    appWidgetId = legacyId,
                    widthDp = p[KEY_WIDTH_DP] ?: 240,
                    heightDp = p[KEY_HEIGHT_DP] ?: 120,
                    offsetXDp = 0f,
                    offsetYDp = 0f
                )
            )
        } else emptyList()
    }

    /**
     * Keep offsets within generous canvas bounds so widgets can bleed past screen edges
     * without ever rewriting intentionally close user placements.
     */
    private fun normalizeLayout(widgets: List<MaskWidget>): List<MaskWidget> {
        return widgets.map {
            it.copy(
                offsetXDp = it.offsetXDp.coerceIn(-2000f, 4000f),
                offsetYDp = it.offsetYDp.coerceIn(-2000f, 4000f),
                contentOffsetXDp = it.contentOffsetXDp.coerceIn(-2000f, 2000f),
                contentOffsetYDp = it.contentOffsetYDp.coerceIn(-2000f, 2000f)
            )
        }
    }

    private fun finiteFloat(o: JSONObject, key: String, default: Float): Float {
        val d = o.optDouble(key, default.toDouble())
        val f = if (d.isFinite()) d.toFloat() else default
        return if (f.isFinite()) f else default
    }

    private fun parseWidgets(raw: String?): List<MaskWidget> {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrElse { e ->
            DebugLog.log("prefs", "parseWidgets JSONArray failed: ${e.message}")
            return emptyList()
        }
        return buildList {
            for (i in 0 until arr.length()) {
                runCatching<Unit> {
                    val o = arr.optJSONObject(i) ?: return@runCatching
                    val appWidgetId = o.optInt("appWidgetId", -1)
                    if (appWidgetId == -1) return@runCatching
                    add(
                        MaskWidget(
                            id = o.optLong("id", appWidgetId.toLong()),
                            appWidgetId = appWidgetId,
                            widthDp = o.optInt("widthDp", 240).coerceIn(80, 1200),
                            heightDp = o.optInt("heightDp", 120).coerceIn(60, 1200),
                            offsetXDp = finiteFloat(o, "offsetXDp", 0f).coerceIn(-2000f, 4000f),
                            offsetYDp = finiteFloat(o, "offsetYDp", 0f).coerceIn(-2000f, 4000f),
                            cropX = finiteFloat(o, "cropX", 0f).coerceIn(0f, 1f),
                            cropY = finiteFloat(o, "cropY", 0f).coerceIn(0f, 1f),
                            cropWidth = finiteFloat(o, "cropWidth", 1f).coerceIn(0.02f, 1f),
                            cropHeight = finiteFloat(o, "cropHeight", 1f).coerceIn(0.02f, 1f),
                            cropWinX = finiteFloat(o, "cropWinX", 0f).coerceIn(0f, 1f),
                            cropWinY = finiteFloat(o, "cropWinY", 0f).coerceIn(0f, 1f),
                            cropWinW = finiteFloat(o, "cropWinW", 1f).coerceIn(0.01f, 1f),
                            cropWinH = finiteFloat(o, "cropWinH", 1f).coerceIn(0.01f, 1f),
                            contentOffsetXDp = finiteFloat(o, "contentOffsetXDp", 0f).coerceIn(-2000f, 2000f),
                            contentOffsetYDp = finiteFloat(o, "contentOffsetYDp", 0f).coerceIn(-2000f, 2000f),
                            cropModel = o.optInt("cropModel", 0),
                            backgroundMode = o.optInt("backgroundMode", 0).coerceIn(0, 2),
                            forceWhiteText = o.optBoolean("forceWhiteText", false),
                            visible = o.optBoolean("visible", true),
                            scaleContent = o.optBoolean("scaleContent", true),
                            previewZoom = finiteFloat(o, "previewZoom", 1f).coerceIn(0.5f, 4f),
                            previewPanX = finiteFloat(o, "previewPanX", 0f),
                            previewPanY = finiteFloat(o, "previewPanY", 0f),
                            maskZoom = finiteFloat(o, "maskZoom", 1f).coerceIn(0.5f, 3f),
                            backgroundColorArgb = if (o.has("backgroundColorArgb") && !o.isNull("backgroundColorArgb")) o.optLong("backgroundColorArgb").toInt() else null,
                            textColorArgb = if (o.has("textColorArgb") && !o.isNull("textColorArgb")) o.optLong("textColorArgb").toInt() else null,
                            overlayText = o.optString("overlayText", ""),
                            overlayTextColorArgb = o.optLong("overlayTextColorArgb", 0xFFFFFFFF).toInt(),
                            overlayTextSizeSp = o.optInt("overlayTextSizeSp", 20).coerceIn(8, 96),
                            overlayTextOffsetX = finiteFloat(o, "overlayTextOffsetX", 0f).coerceIn(-0.5f, 0.5f),
                            overlayTextOffsetY = finiteFloat(o, "overlayTextOffsetY", 0f).coerceIn(-0.5f, 0.5f),
                            opacity = finiteFloat(o, "opacity", 1f).coerceIn(0.1f, 1f),
                            rotationDeg = finiteFloat(o, "rotationDeg", 0f).coerceIn(-180f, 180f),
                            flipX = o.optBoolean("flipX", false),
                            flipY = o.optBoolean("flipY", false),
                            cornerRadiusDp = finiteFloat(o, "cornerRadiusDp", 0f).coerceIn(0f, 48f)
                        )
                    )
                }.onFailure { e ->
                    DebugLog.log("prefs", "parseWidgets item $i skipped: ${e.message}")
                }
            }
        }
    }

    /** Public JSON helpers for persisted per-widget undo history (same schema as widgets_json). */
    fun encodeWidgetList(widgets: List<MaskWidget>): String = encodeWidgets(widgets)

    fun decodeWidgetList(raw: String?): List<MaskWidget> = parseWidgets(raw)

    private fun encodeWidgets(widgets: List<MaskWidget>): String {
        val arr = JSONArray()
        widgets.forEach { w ->
            arr.put(
                JSONObject()
                    .put("id", w.id)
                    .put("appWidgetId", w.appWidgetId)
                    .put("widthDp", w.widthDp)
                    .put("heightDp", w.heightDp)
                    .put("offsetXDp", w.offsetXDp.toDouble())
                    .put("offsetYDp", w.offsetYDp.toDouble())
                    .put("cropX", w.cropX.toDouble())
                    .put("cropY", w.cropY.toDouble())
                    .put("cropWidth", w.cropWidth.toDouble())
                    .put("cropHeight", w.cropHeight.toDouble())
                    .put("cropWinX", w.cropWinX.toDouble())
                    .put("cropWinY", w.cropWinY.toDouble())
                    .put("cropWinW", w.cropWinW.toDouble())
                    .put("cropWinH", w.cropWinH.toDouble())
                    .put("contentOffsetXDp", w.contentOffsetXDp.toDouble())
                    .put("contentOffsetYDp", w.contentOffsetYDp.toDouble())
                    .put("cropModel", w.cropModel)
                    .put("backgroundMode", w.backgroundMode)
                    .put("forceWhiteText", w.forceWhiteText)
                    .put("visible", w.visible)
                    .put("scaleContent", w.scaleContent)
                    .put("previewZoom", w.previewZoom.toDouble())
                    .put("previewPanX", w.previewPanX.toDouble())
                    .put("previewPanY", w.previewPanY.toDouble())
                    .put("maskZoom", w.maskZoom.toDouble())
                    .put("backgroundColorArgb", w.backgroundColorArgb)
                    .put("textColorArgb", w.textColorArgb)
                    .put("overlayText", w.overlayText)
                    .put("overlayTextColorArgb", w.overlayTextColorArgb.toLong())
                    .put("overlayTextSizeSp", w.overlayTextSizeSp)
                    .put("overlayTextOffsetX", w.overlayTextOffsetX.toDouble())
                    .put("overlayTextOffsetY", w.overlayTextOffsetY.toDouble())
                    .put("opacity", w.opacity.toDouble())
                    .put("rotationDeg", w.rotationDeg.toDouble())
                    .put("flipX", w.flipX)
                    .put("flipY", w.flipY)
                    .put("cornerRadiusDp", w.cornerRadiusDp.toDouble())
            )
        }
        return arr.toString()
    }
}
