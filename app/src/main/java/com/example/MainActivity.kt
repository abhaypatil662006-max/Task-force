package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.LivePinApp
import com.example.ui.LivePinViewModel
import com.example.ui.theme.LivePinTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as LivePinApplication
        val factory = LivePinViewModel.Factory(app.taskRepository)

        setContent {
            LivePinTheme {
                val livePinViewModel: LivePinViewModel = viewModel(factory = factory)
                LivePinApp(viewModel = livePinViewModel)
            }
        }
    }
}
