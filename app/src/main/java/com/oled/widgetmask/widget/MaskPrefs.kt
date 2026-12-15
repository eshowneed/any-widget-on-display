package com.oled.widgetmask.widget

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "mask_prefs")

data class MaskPrefs(
    val appWidgetId: Int = -1,
    val widthDp: Int = 240,
    val heightDp: Int = 120,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val burnInEnabled: Boolean = true,
    val burnInIntervalSeconds: Int = 90,
    val burnInShiftDp: Int = 6,
    val showHint: Boolean = true
)

object MaskPrefsRepo {
    private val KEY_WIDGET_ID = intPreferencesKey("app_widget_id")
    private val KEY_WIDTH_DP = intPreferencesKey("width_dp")
    private val KEY_HEIGHT_DP = intPreferencesKey("height_dp")
    private val KEY_OFFSET_X = floatPreferencesKey("offset_x_dp")
    private val KEY_OFFSET_Y = floatPreferencesKey("offset_y_dp")
    private val KEY_BURN_IN_ENABLED = booleanPreferencesKey("burn_in_enabled")
    private val KEY_BURN_IN_INTERVAL = intPreferencesKey("burn_in_interval_sec")
    private val KEY_BURN_IN_SHIFT = intPreferencesKey("burn_in_shift_dp")
    private val KEY_SHOW_HINT = booleanPreferencesKey("show_hint")

    fun flow(context: Context): Flow<MaskPrefs> = context.dataStore.data.map { p ->
        MaskPrefs(
            appWidgetId = p[KEY_WIDGET_ID] ?: -1,
            widthDp = p[KEY_WIDTH_DP] ?: 240,
            heightDp = p[KEY_HEIGHT_DP] ?: 120,
            offsetXDp = p[KEY_OFFSET_X] ?: 0f,
            offsetYDp = p[KEY_OFFSET_Y] ?: 0f,
            burnInEnabled = p[KEY_BURN_IN_ENABLED] ?: true,
            burnInIntervalSeconds = p[KEY_BURN_IN_INTERVAL] ?: 90,
            burnInShiftDp = p[KEY_BURN_IN_SHIFT] ?: 6,
            showHint = p[KEY_SHOW_HINT] ?: true
        )
    }

    suspend fun setWidgetId(context: Context, id: Int) {
        context.dataStore.edit { it[KEY_WIDGET_ID] = id }
    }

    suspend fun clearWidget(context: Context) {
        context.dataStore.edit { it.remove(KEY_WIDGET_ID) }
    }

    suspend fun setSize(context: Context, widthDp: Int, heightDp: Int) {
        context.dataStore.edit {
            it[KEY_WIDTH_DP] = widthDp.coerceIn(80, 800)
            it[KEY_HEIGHT_DP] = heightDp.coerceIn(60, 800)
        }
    }

    suspend fun setOffsets(context: Context, xDp: Float, yDp: Float) {
        context.dataStore.edit {
            it[KEY_OFFSET_X] = xDp
            it[KEY_OFFSET_Y] = yDp
        }
    }

    suspend fun setBurnIn(context: Context, enabled: Boolean, intervalSec: Int, shiftDp: Int) {
        context.dataStore.edit {
            it[KEY_BURN_IN_ENABLED] = enabled
            it[KEY_BURN_IN_INTERVAL] = intervalSec.coerceIn(30, 600)
            it[KEY_BURN_IN_SHIFT] = shiftDp.coerceIn(2, 24)
        }
    }

    suspend fun setShowHint(context: Context, show: Boolean) {
        context.dataStore.edit { it[KEY_SHOW_HINT] = show }
    }
}
