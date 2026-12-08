package com.task20

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.task20.composables.AdvancedApp
import com.task20.sensors.MotionHub

/**
 * Практична робота №20. Варіант 14 — «Енергоаудит будівель».
 * Користувацькі Compose-компоненти для акселерометра та гіроскопа.
 */
class Task20Activity : ComponentActivity() {

    private lateinit var hub: MotionHub

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hub = MotionHub(applicationContext)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    AdvancedApp(hub, Modifier.fillMaxSize().systemBarsPadding())
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        hub.start()
    }

    override fun onStop() {
        hub.stop()
        super.onStop()
    }
}
