package com.shkvorch.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import com.shkvorch.app.data.AppViewModel
import com.shkvorch.app.ui.ShkvorchApp
import com.shkvorch.app.ui.ShkvorchTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ShkvorchTheme {
                ShkvorchApp(vm = viewModel)
            }
        }

        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = true
    }

    override fun onResume() {
        super.onResume()
        viewModel.ensureToday()
    }
}
