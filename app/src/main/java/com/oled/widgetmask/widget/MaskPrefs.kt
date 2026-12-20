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
    // Normalized crop rectangle inside the widget's rendered content (0f..1f).
    // Defaults keep existing widgets unchanged (show the full widget).
    val cropX: Float = 0f,
    val cropY: Float = 0f,
    val cropWidth: Float = 1f,
    val cropHeight: Float = 1f,
    // Best-effort styling overrides applied to the widget's view tree.
    // 0 = keep widget's own background, 1 = transparent, 2 = force black (most reliable on OLED).
    val backgroundMode: Int = 0,
    val forceWhiteText: Boolean = false,
    // Hidden widgets stay in the list/config but are not rendered in the mask.
    val visible: Boolean = true,
    // true = text/icons scale with the resize frame; false = only the frame grows
    // and the widget keeps its native text size. Defaults to true for upgraded installs.
    val scaleContent: Boolean = true
)

data class MaskPrefs(
    val widgets: List<MaskWidget> = emptyList(),
    val burnInEnabled: Boolean = true,
    val burnInIntervalSeconds: Int = 90,
    val burnInShiftDp: Int = 6,
    val showHint: Boolean = true,
    val setupScrollIndex: Int = 0,
    val setupScrollOffset: Int = 0,
    val maskScrollY: Int = 0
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
            maskScrollY = p[KEY_MASK_SCROLL_Y] ?: 0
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
            val next = current + MaskWidget(
                id = System.currentTimeMillis(),
                appWidgetId = appWidgetId,
                widthDp = widthDp.coerceIn(80, 800),
                heightDp = heightDp.coerceIn(60, 800),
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
     * Fix layouts from earlier broken builds where widgets were center-aligned
     * and/or given tiny diagonal offsets, causing overlap.
     */
    private fun normalizeLayout(widgets: List<MaskWidget>): List<MaskWidget> {
        if (widgets.size <= 1) {
            return widgets.map {
                // Keep user-customized positions, but ensure non-negative.
                it.copy(offsetXDp = it.offsetXDp.coerceAtLeast(0f), offsetYDp = it.offsetYDp.coerceAtLeast(0f))
            }
        }
        val looksLikeBrokenStack = widgets.all { it.offsetXDp >= -40f && it.offsetXDp <= 120f && it.offsetYDp >= -40f && it.offsetYDp <= 120f } &&
            widgets.zipWithNext().all { (a, b) -> kotlin.math.abs(a.offsetXDp - b.offsetXDp) <= 24f && kotlin.math.abs(a.offsetYDp - b.offsetYDp) <= 24f }
        if (!looksLikeBrokenStack) {
            return widgets.map { it.copy(offsetXDp = it.offsetXDp.coerceAtLeast(0f), offsetYDp = it.offsetYDp.coerceAtLeast(0f)) }
        }
        var y = 0f
        return widgets.map { w ->
            val fixed = w.copy(offsetXDp = 0f, offsetYDp = y)
            y += w.heightDp + 16f
            fixed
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
                            widthDp = o.optInt("widthDp", 240).coerceIn(80, 800),
                            heightDp = o.optInt("heightDp", 120).coerceIn(60, 800),
                            offsetXDp = o.optDouble("offsetXDp", 0.0).toFloat(),
                            offsetYDp = o.optDouble("offsetYDp", 0.0).toFloat(),
                            cropX = o.optDouble("cropX", 0.0).toFloat().coerceIn(0f, 1f),
                            cropY = o.optDouble("cropY", 0.0).toFloat().coerceIn(0f, 1f),
                            cropWidth = o.optDouble("cropWidth", 1.0).toFloat().coerceIn(0.05f, 1f),
                            cropHeight = o.optDouble("cropHeight", 1.0).toFloat().coerceIn(0.05f, 1f),
                            backgroundMode = o.optInt("backgroundMode", 0).coerceIn(0, 2),
                            forceWhiteText = o.optBoolean("forceWhiteText", false),
                            visible = o.optBoolean("visible", true),
                            scaleContent = o.optBoolean("scaleContent", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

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
                    .put("backgroundMode", w.backgroundMode)
                    .put("forceWhiteText", w.forceWhiteText)
                    .put("visible", w.visible)
                    .put("scaleContent", w.scaleContent)
            )
        }
        return arr.toString()
    }
}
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
    // Normalized crop rectangle inside the widget's rendered content (0f..1f).
    // Defaults keep existing widgets unchanged (show the full widget).
    val cropX: Float = 0f,
    val cropY: Float = 0f,
    val cropWidth: Float = 1f,
    val cropHeight: Float = 1f,
    // Best-effort styling overrides applied to the widget's view tree.
    // 0 = keep widget's own background, 1 = transparent, 2 = force black (most reliable on OLED).
    val backgroundMode: Int = 0,
    val forceWhiteText: Boolean = false,
    // Hidden widgets stay in the list/config but are not rendered in the mask.
    val visible: Boolean = true
)

data class MaskPrefs(
    val widgets: List<MaskWidget> = emptyList(),
    val burnInEnabled: Boolean = true,
    val burnInIntervalSeconds: Int = 90,
    val burnInShiftDp: Int = 6,
    val showHint: Boolean = true,
    val setupScrollIndex: Int = 0,
    val setupScrollOffset: Int = 0,
    val maskScrollY: Int = 0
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
            maskScrollY = p[KEY_MASK_SCROLL_Y] ?: 0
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
            val next = current + MaskWidget(
                id = System.currentTimeMillis(),
                appWidgetId = appWidgetId,
                widthDp = widthDp.coerceIn(80, 800),
                heightDp = heightDp.coerceIn(60, 800),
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
     * Fix layouts from earlier broken builds where widgets were center-aligned
     * and/or given tiny diagonal offsets, causing overlap.
     */
    private fun normalizeLayout(widgets: List<MaskWidget>): List<MaskWidget> {
        if (widgets.size <= 1) {
            return widgets.map {
                // Keep user-customized positions, but ensure non-negative.
                it.copy(offsetXDp = it.offsetXDp.coerceAtLeast(0f), offsetYDp = it.offsetYDp.coerceAtLeast(0f))
            }
        }
        val looksLikeBrokenStack = widgets.all { it.offsetXDp >= -40f && it.offsetXDp <= 120f && it.offsetYDp >= -40f && it.offsetYDp <= 120f } &&
            widgets.zipWithNext().all { (a, b) -> kotlin.math.abs(a.offsetXDp - b.offsetXDp) <= 24f && kotlin.math.abs(a.offsetYDp - b.offsetYDp) <= 24f }
        if (!looksLikeBrokenStack) {
            return widgets.map { it.copy(offsetXDp = it.offsetXDp.coerceAtLeast(0f), offsetYDp = it.offsetYDp.coerceAtLeast(0f)) }
        }
        var y = 0f
        return widgets.map { w ->
            val fixed = w.copy(offsetXDp = 0f, offsetYDp = y)
            y += w.heightDp + 16f
            fixed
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
                            widthDp = o.optInt("widthDp", 240).coerceIn(80, 800),
                            heightDp = o.optInt("heightDp", 120).coerceIn(60, 800),
                            offsetXDp = o.optDouble("offsetXDp", 0.0).toFloat(),
                            offsetYDp = o.optDouble("offsetYDp", 0.0).toFloat(),
                            cropX = o.optDouble("cropX", 0.0).toFloat().coerceIn(0f, 1f),
                            cropY = o.optDouble("cropY", 0.0).toFloat().coerceIn(0f, 1f),
                            cropWidth = o.optDouble("cropWidth", 1.0).toFloat().coerceIn(0.05f, 1f),
                            cropHeight = o.optDouble("cropHeight", 1.0).toFloat().coerceIn(0.05f, 1f),
                            backgroundMode = o.optInt("backgroundMode", 0).coerceIn(0, 2),
                            forceWhiteText = o.optBoolean("forceWhiteText", false),
                            visible = o.optBoolean("visible", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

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
                    .put("backgroundMode", w.backgroundMode)
                    .put("forceWhiteText", w.forceWhiteText)
                    .put("visible", w.visible)
            )
        }
        return arr.toString()
    }
}
