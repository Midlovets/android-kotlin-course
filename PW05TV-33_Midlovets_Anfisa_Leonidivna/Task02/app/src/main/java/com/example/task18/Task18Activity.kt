package com.example.task18

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.Modifier
import com.example.task18.composables.AdvancedNotificationApp
import com.example.task18.sensors.SensorHub

class Task18Activity : ComponentActivity() {

    private lateinit var hub: SensorHub

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hub = SensorHub(applicationContext)
        NotificationHelper.createChannel(this)

        setContent {
            MaterialTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize().systemBarsPadding(),
                    topBar = {
                        TopAppBar(
                            title = { Text("Енергоаудит будівель") }
                        )
                    }
                ) { innerPadding ->
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AdvancedNotificationApp(hub)
                    }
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
