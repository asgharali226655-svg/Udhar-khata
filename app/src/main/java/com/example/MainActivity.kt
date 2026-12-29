package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.KhataViewModel
import com.example.ui.SmartKhataApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as SmartKhataApplication).container

        setContent {
            val khataViewModel: KhataViewModel = viewModel(
                factory = KhataViewModel.provideFactory(
                    repository = container.repository,
                    preferencesManager = container.preferencesManager
                )
            )
            SmartKhataApp(viewModel = khataViewModel)
        }
    }
}
