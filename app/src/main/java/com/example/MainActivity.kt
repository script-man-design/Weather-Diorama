package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.WeatherVisualizerScreen
import com.example.ui.theme.WeatherDioramaTheme
import com.example.ui.viewmodel.WeatherVisualizerViewModel
import com.example.util.configureAppCheck

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory App Check configuration with intent extras before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            WeatherDioramaTheme {
                val viewModel: WeatherVisualizerViewModel = viewModel()
                WeatherVisualizerScreen(viewModel = viewModel)
            }
        }
    }
}
