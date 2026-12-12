package com.goldbook.mac

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import com.goldbook.ui.GoldBookApp
import com.goldbook.ui.GoldBookState
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

fun main() = application {
    val state = remember { GoldBookState() }
    Window(
        onCloseRequest = ::exitApplication,
        title = "GoldBook",
        state = remember { WindowState(size = DpSize(1280.dp, 820.dp)) },
    ) {
        LaunchedEffect(Unit) {
            window.minimumSize = java.awt.Dimension(420, 600)
            // Stop polling Bybit while the window is minimised.
            window.addWindowListener(object : WindowAdapter() {
                override fun windowIconified(e: WindowEvent?) { state.inBackground = true }
                override fun windowDeiconified(e: WindowEvent?) { state.inBackground = false }
            })
        }
        GoldBookApp(state)
    }
}
