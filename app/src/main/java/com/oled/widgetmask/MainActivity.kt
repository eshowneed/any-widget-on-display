package com.oled.widgetmask

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.oled.widgetmask.ui.theme.OledWidgetMaskTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OledWidgetMaskTheme {
                SetupScreen(activity = this)
            }
        }
    }
}
