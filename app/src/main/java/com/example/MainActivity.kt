package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firebase.configureAppCheck
import com.example.ui.MainViewModel
import com.example.ui.screens.ApurboApp
import com.example.ui.theme.ApurboTheme

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModel, or Firebase usage.
        configureAppCheck(this, intent)

        // STEP 2: Enable full edge-to-edge layout and render Apurbo Compose UI.
        enableEdgeToEdge()
        setContent {
            val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
            ApurboTheme(
                themeMode = preferences.themeMode,
                accentTheme = preferences.accentTheme
            ) {
                ApurboApp(viewModel = mainViewModel)
            }
        }
    }
}
