package com.oled.widgetmask.widget

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
    // Legacy normalized crop rectangle inside widget content (used when cropModel < 2).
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
    // 2 = canvas-space cropWin* window model. New in-memory instances default to 2;
    // parseWidgets explicitly uses 0 when the JSON key is absent (old saves).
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
        val legacyId = p[KEY_WIDGET_ID] ?: -1
        val widgets = parseWidgets(p[KEY_WIDGETS_JSON]).ifEmpty {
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
            p[KEY_WIDGETS_JSON] = encodeWidgets(next)
        }
    }

    suspend fun updateWidget(context: Context, id: Long, transform: (MaskWidget) -> MaskWidget) {
        context.dataStore.edit { p ->
            val current = currentWidgets(p)
            val next = current.map { if (it.id == id) transform(it) else it }
            p[KEY_WIDGETS_JSON] = encodeWidgets(next)
        }
    }

    suspend fun removeWidget(context: Context, id: Long) {
        context.dataStore.edit { p ->
            val current = currentWidgets(p)
            p[KEY_WIDGETS_JSON] = encodeWidgets(current.filterNot { it.id == id })
        }
    }

    suspend fun removeWidgetByAppWidgetId(context: Context, appWidgetId: Int) {
        context.dataStore.edit { p ->
            val current = currentWidgets(p)
            p[KEY_WIDGETS_JSON] = encodeWidgets(current.filterNot { it.appWidgetId == appWidgetId })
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

    private fun currentWidgets(p: androidx.datastore.preferences.core.Preferences): List<MaskWidget> {
        val parsed = parseWidgets(p[KEY_WIDGETS_JSON])
        if (parsed.isNotEmpty()) return normalizeLayout(parsed)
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

    private fun parseWidgets(raw: String?): List<MaskWidget> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val appWidgetId = o.optInt("appWidgetId", -1)
                    if (appWidgetId == -1) continue
                    add(
                        MaskWidget(
                            id = o.optLong("id", appWidgetId.toLong()),
                            appWidgetId = appWidgetId,
                            widthDp = o.optInt("widthDp", 240).coerceIn(80, 1200),
                            heightDp = o.optInt("heightDp", 120).coerceIn(60, 1200),
                            offsetXDp = o.optDouble("offsetXDp", 0.0).toFloat(),
                            offsetYDp = o.optDouble("offsetYDp", 0.0).toFloat(),
                            cropX = o.optDouble("cropX", 0.0).toFloat().coerceIn(0f, 1f),
                            cropY = o.optDouble("cropY", 0.0).toFloat().coerceIn(0f, 1f),
                            cropWidth = o.optDouble("cropWidth", 1.0).toFloat().coerceIn(0.02f, 1f),
                            cropHeight = o.optDouble("cropHeight", 1.0).toFloat().coerceIn(0.02f, 1f),
                            cropWinX = o.optDouble("cropWinX", 0.0).toFloat().coerceIn(0f, 1f),
                            cropWinY = o.optDouble("cropWinY", 0.0).toFloat().coerceIn(0f, 1f),
                            cropWinW = o.optDouble("cropWinW", 1.0).toFloat().coerceIn(0.01f, 1f),
                            cropWinH = o.optDouble("cropWinH", 1.0).toFloat().coerceIn(0.01f, 1f),
                            contentOffsetXDp = o.optDouble("contentOffsetXDp", 0.0).toFloat().coerceIn(-2000f, 2000f),
                            contentOffsetYDp = o.optDouble("contentOffsetYDp", 0.0).toFloat().coerceIn(-2000f, 2000f),
                            cropModel = o.optInt("cropModel", 0),
                            backgroundMode = o.optInt("backgroundMode", 0).coerceIn(0, 2),
                            forceWhiteText = o.optBoolean("forceWhiteText", false),
                            visible = o.optBoolean("visible", true),
                            scaleContent = o.optBoolean("scaleContent", true),
                            previewZoom = o.optDouble("previewZoom", 1.0).toFloat().coerceIn(0.5f, 4f),
                            previewPanX = o.optDouble("previewPanX", 0.0).toFloat(),
                            previewPanY = o.optDouble("previewPanY", 0.0).toFloat(),
                            maskZoom = o.optDouble("maskZoom", 1.0).toFloat().coerceIn(0.5f, 3f),
                            backgroundColorArgb = if (o.has("backgroundColorArgb") && !o.isNull("backgroundColorArgb")) o.optLong("backgroundColorArgb").toInt() else null,
                            textColorArgb = if (o.has("textColorArgb") && !o.isNull("textColorArgb")) o.optLong("textColorArgb").toInt() else null,
                            overlayText = o.optString("overlayText", ""),
                            overlayTextColorArgb = o.optLong("overlayTextColorArgb", 0xFFFFFFFF).toInt(),
                            overlayTextSizeSp = o.optInt("overlayTextSizeSp", 20).coerceIn(8, 96),
                            overlayTextOffsetX = o.optDouble("overlayTextOffsetX", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                            overlayTextOffsetY = o.optDouble("overlayTextOffsetY", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                            opacity = o.optDouble("opacity", 1.0).toFloat().coerceIn(0.1f, 1f),
                            rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat().coerceIn(-180f, 180f),
                            flipX = o.optBoolean("flipX", false),
                            flipY = o.optBoolean("flipY", false),
                            cornerRadiusDp = o.optDouble("cornerRadiusDp", 0.0).toFloat().coerceIn(0f, 48f)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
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
