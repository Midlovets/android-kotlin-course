package ua.kpi.pw06.task26

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import ua.kpi.pw06.task26.components.MonitorTheme
import ua.kpi.pw06.task26.composables.AdvancedApp
import ua.kpi.pw06.task26.viewmodel.MonitorViewModel

class Task26Activity : ComponentActivity() {

    private val viewModel: MonitorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.state.collectAsState()
            MonitorTheme(state.theme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AdvancedApp(viewModel)
                }
            }
        }
    }

    // Sampling stops while the screen is not visible, which saves battery.
    override fun onStart() {
        super.onStart()
        viewModel.setActive(true)
    }

    override fun onStop() {
        viewModel.setActive(false)
        super.onStop()
    }
}
