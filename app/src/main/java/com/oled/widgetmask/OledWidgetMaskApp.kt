package com.oled.widgetmask

import android.app.Application
import com.oled.widgetmask.util.DebugLog
import com.oled.widgetmask.widget.WidgetHostManager

class OledWidgetMaskApp : Application() {
    // Single shared AppWidgetHost wrapper across MainActivity, MaskActivity, and MaskOverlayService.
    val hostManager: WidgetHostManager by lazy { WidgetHostManager(this) }

    override fun onCreate() {
        super.onCreate()
        DebugLog.init(this)
        DebugLog.log("app", "start v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) sdk=${android.os.Build.VERSION.SDK_INT} device=${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
    }
}
