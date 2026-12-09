package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.model.ObdFaultEngine
import com.example.ui.components.ReadinessMonitorsVisualCard
import com.example.ui.theme.MyApplicationTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ObdReadinessDashboardTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `readiness visual dashboard renders summary and per-monitor circular indicators and filters`() {
    // Parse standard Mode 01 PID 01 payload with mixed Ready (Pass) and Incomplete (Fail) monitors
    val monitors = ObdFaultEngine.parseMode01ReadinessMonitors(
      "41 01 82 07 E5 01"
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          ReadinessMonitorsVisualCard(monitors = monitors)
        }
      }
    }

    // Verify outer dashboard section, summary circular ring, and overall progress bar
    composeTestRule.onNodeWithTag("readiness_monitors_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("readiness_summary_ring").assertIsDisplayed()
    composeTestRule.onNodeWithTag("readiness_progress_bar").assertIsDisplayed()

    // Verify individual monitor cards & circular progress rings are rendered
    composeTestRule.onNodeWithTag("readiness_item_misfire").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("readiness_ring_misfire").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("readiness_item_catalyst").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("readiness_ring_catalyst").performScrollTo().assertIsDisplayed()

    // Verify filtering to Fail / Inc hides passing monitors and keeps incomplete ones
    composeTestRule.onNodeWithTag("readiness_summary_ring").performScrollTo()
    composeTestRule.onNodeWithTag("readiness_filter_fail").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("readiness_item_misfire").assertDoesNotExist()
    composeTestRule.onNodeWithTag("readiness_item_catalyst").performScrollTo().assertIsDisplayed()

    // Verify filtering back to All restores passing monitors
    composeTestRule.onNodeWithTag("readiness_summary_ring").performScrollTo()
    composeTestRule.onNodeWithTag("readiness_filter_all").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("readiness_item_misfire").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("I/M Readiness Dashboard").performScrollTo().assertIsDisplayed()
  }
}
