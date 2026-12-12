package com.goldbook.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.goldbook.ui.GoldBookApp
import com.goldbook.ui.GoldBookState

class MainActivity : ComponentActivity() {
    private val state = GoldBookState()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Live screen – keep the display on while the app is open.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { GoldBookApp(remember { state }) }
    }

    override fun onStart() { super.onStart(); state.inBackground = false }
    override fun onStop() { state.inBackground = true; super.onStop() }
}
