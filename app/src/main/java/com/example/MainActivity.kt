package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.BoothViewModel
import com.example.ui.LensaBoothApp
import com.example.ui.theme.LensaBoothTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val app = application as LensaBoothApplication
        setContent {
            LensaBoothTheme {
                val boothViewModel: BoothViewModel = viewModel(
                    factory = BoothViewModel.Factory(app)
                )
                LensaBoothApp(viewModel = boothViewModel)
            }
        }
    }
}
