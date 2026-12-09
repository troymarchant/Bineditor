package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.screens.MainScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.BinEditorViewModel

class MainActivity : ComponentActivity() {

  private val viewModel: BinEditorViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    // Handle opening file from external intent (e.g. file manager, download, email attachment)
    intent?.data?.let { uri ->
      viewModel.loadFromUri(this, uri)
    }

    setContent {
      val uiState by viewModel.uiState.collectAsState()
      val isDarkTheme = uiState.settings.darkThemeEnabled

      SideEffect {
        enableEdgeToEdge(
          statusBarStyle = if (isDarkTheme) {
            SystemBarStyle.dark(Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
          },
          navigationBarStyle = if (isDarkTheme) {
            SystemBarStyle.dark(Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
          }
        )
      }

      MyApplicationTheme(darkTheme = isDarkTheme) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background
        ) {
          MainScreen(viewModel = viewModel)
        }
      }
    }
  }

  override fun onNewIntent(newIntent: Intent) {
    super.onNewIntent(newIntent)
    setIntent(newIntent)
    if (newIntent.action == android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED) {
      viewModel.refreshObdAdapters(this)
      viewModel.findAndAutoConnectObdxProVt(this, triggerBtDiscoveryIfUnfound = false)
      return
    }
    newIntent.data?.let { uri ->
      viewModel.loadFromUri(this, uri)
    }
  }

  override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
    val isCtrl = event.isCtrlPressed
    val isShift = event.isShiftPressed
    if (viewModel.onPhysicalKeyDown(keyCode, isCtrl, isShift)) {
      return true
    }
    return super.onKeyDown(keyCode, event)
  }
}

