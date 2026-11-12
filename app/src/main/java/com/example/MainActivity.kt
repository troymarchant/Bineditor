package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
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
      MyApplicationTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
          MainScreen(viewModel = viewModel)
        }
      }
    }
  }

  override fun onNewIntent(newIntent: Intent) {
    super.onNewIntent(newIntent)
    setIntent(newIntent)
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

