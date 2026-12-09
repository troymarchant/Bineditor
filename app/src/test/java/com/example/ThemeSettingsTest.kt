package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DarkBg
import com.example.ui.theme.LightBg
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.BinEditorViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeSettingsTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `settings dark theme toggle switches entire app theme between dark and light`() {
    val viewModel = BinEditorViewModel()
    var observedBgColor: Color = Color.Unspecified

    composeTestRule.setContent {
      val uiState by viewModel.uiState.collectAsState()
      MyApplicationTheme(darkTheme = uiState.settings.darkThemeEnabled) {
        observedBgColor = MaterialTheme.colorScheme.background
        SettingsScreen(
          settings = uiState.settings,
          cloudUserEmail = null,
          isCloudSyncing = false,
          onSetDisplayDensity = { viewModel.setDisplayDensity(it) },
          onSetBytesPerRow = { viewModel.setBytesPerRow(it) },
          onSetShowAsciiColumn = { viewModel.setShowAsciiColumn(it) },
          onSetByteFormat = { viewModel.setByteFormat(it) },
          onSetAddressFormat = { viewModel.setAddressFormat(it) },
          onSetDefaultEndianness = { viewModel.setDefaultEndianness(it) },
          onSetCloudSyncEnabled = { viewModel.setCloudSyncEnabled(it) },
          onSetAutoSyncOnSave = { viewModel.setAutoSyncOnSave(it) },
          onSetSyncBookmarksToCloud = { viewModel.setSyncBookmarksToCloud(it) },
          onSetSyncXdfProfilesToCloud = { viewModel.setSyncXdfProfilesToCloud(it) },
          onSignInWithGoogle = {},
          onSignOutCloud = {},
          onSyncNow = {},
          onResetDefaults = { viewModel.resetSettingsToDefaults() },
          onNavigateBack = {},
          onSetDarkThemeEnabled = { viewModel.setDarkThemeEnabled(it) },
        )
      }
    }

    // Default theme is Dark
    assertTrue(viewModel.uiState.value.settings.darkThemeEnabled)
    assertEquals(DarkBg, observedBgColor)
    composeTestRule.onNodeWithTag("settings_switch_dark_theme").performScrollTo().assertIsDisplayed().assertIsOn()

    // Toggle switch off -> switches to Light theme
    composeTestRule.onNodeWithTag("settings_switch_dark_theme").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertFalse(viewModel.uiState.value.settings.darkThemeEnabled)
    assertEquals(LightBg, observedBgColor)
    composeTestRule.onNodeWithTag("settings_switch_dark_theme").assertIsOff()

    // Tap Dark Theme card -> switches back to Dark theme
    composeTestRule.onNodeWithTag("settings_theme_dark").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(viewModel.uiState.value.settings.darkThemeEnabled)
    assertEquals(DarkBg, observedBgColor)
    composeTestRule.onNodeWithTag("settings_switch_dark_theme").performScrollTo().assertIsOn()

    // Tap Light Theme card -> switches to Light theme
    composeTestRule.onNodeWithTag("settings_theme_light").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertFalse(viewModel.uiState.value.settings.darkThemeEnabled)
    assertEquals(LightBg, observedBgColor)
    composeTestRule.onNodeWithTag("settings_switch_dark_theme").performScrollTo().assertIsOff()
  }
}
