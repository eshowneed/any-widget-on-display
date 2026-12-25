package com.oled.widgetmask

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.oled.widgetmask.ui.theme.OledWidgetMaskTheme
import com.oled.widgetmask.widget.WidgetHostManager

class MainActivity : ComponentActivity() {
    private lateinit var hostManager: WidgetHostManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hostManager = (application as OledWidgetMaskApp).hostManager
        setContent {
            OledWidgetMaskTheme {
                SetupScreen(
                    hostManager = hostManager,
                    onEnterMask = { startActivity(Intent(this, MaskActivity::class.java)) }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        hostManager.startListening()
    }

    override fun onStop() {
        super.onStop()
        hostManager.stopListening()
    }
}
