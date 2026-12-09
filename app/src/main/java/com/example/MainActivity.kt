package com.example

import android.content.Intent
import android.graphics.Color
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.BoothViewModel
import com.example.ui.LensaBoothApp
import com.example.ui.theme.LensaBoothTheme

class MainActivity : ComponentActivity() {

    private val boothViewModel: BoothViewModel by viewModels {
        BoothViewModel.Factory(application as LensaBoothApplication)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            LensaBoothTheme {
                LensaBoothApp(viewModel = boothViewModel)
            }
        }
        if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            boothViewModel.onUsbIntentReceived()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            boothViewModel.onUsbIntentReceived()
        }
    }

    override fun onResume() {
        super.onResume()
        boothViewModel.onUsbIntentReceived()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP,
                KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_CAMERA -> {
                    if (boothViewModel.onHardwareShutterKey()) {
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
