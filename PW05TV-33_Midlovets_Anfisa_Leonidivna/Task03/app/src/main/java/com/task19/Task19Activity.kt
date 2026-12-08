package com.task19

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.task19.composables.AdvancedApp

/**
 * Практична робота №19. Варіант 14 — «Енергоаудит будівель».
 * Графіки й діаграми енергоспоживання, намальовані на Canvas (без бібліотек).
 */
class Task19Activity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    AdvancedApp(Modifier.fillMaxSize().systemBarsPadding())
                }
            }
        }
    }
}
