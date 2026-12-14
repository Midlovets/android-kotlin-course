package ua.kpi.pw06.task21

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import ua.kpi.pw06.task21.composables.AdvancedApp
import ua.kpi.pw06.task21.sensors.MotionHub
import ua.kpi.pw06.task21.viewmodel.AuditViewModel

class Task21Activity : ComponentActivity() {

    private val viewModel: AuditViewModel by viewModels()
    private lateinit var hub: MotionHub

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hub = MotionHub(this)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AdvancedApp(viewModel, hub)
                }
            }
        }
    }

    // Sensors run only while the screen is visible to save battery.
    override fun onStart() {
        super.onStart()
        hub.start()
    }

    override fun onStop() {
        hub.stop()
        super.onStop()
    }
}
