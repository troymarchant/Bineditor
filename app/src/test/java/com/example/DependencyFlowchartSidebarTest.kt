package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.model.FlowchartFoundMap
import com.example.model.FlowchartTabTarget
import com.example.model.FoundMapSource
import com.example.model.TunerProXdfEngine
import com.example.model.WinOlsMapEntry
import com.example.model.WinOlsWordFormat
import com.example.ui.components.DependencyFlowchartView
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DependencyFlowchartSidebarTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  @Config(qualifiers = "w1024dp-h800dp")
  fun `wide screen sidebar lists all found maps, filters search, applies delta, and opens map into tab`() {
    val sampleData = ByteArray(2048) { idx -> ((idx * 7) and 0xFF).toByte() }
    val projectMaps = listOf(
      WinOlsMapEntry(
        id = "prj_ve_main",
        name = "Primary VE Map",
        folder = "Fuel & Airflow",
        address = 0x0240,
        rows = 12,
        cols = 12,
        wordFormat = WinOlsWordFormat.UWORD_LE,
        units = "VE%",
      )
    )
    val potentialMaps = listOf(
      WinOlsMapEntry(
        id = "pot_boost_ctrl",
        name = "Wastegate Boost Limit",
        folder = "Potential Maps",
        address = 0x0510,
        rows = 8,
        cols = 8,
        isPotentialMap = true,
        confidencePercent = 91,
        units = "kPa",
      )
    )
    val xdfProfile = TunerProXdfEngine.builtInProfiles.first()

    var openedPair: Pair<FlowchartFoundMap, FlowchartTabTarget>? = null
    var appliedOffset: Int? = null

    composeTestRule.setContent {
      MyApplicationTheme {
        Box(modifier = Modifier.width(960.dp).height(760.dp)) {
          DependencyFlowchartView(
            data = sampleData,
            onJumpToOffset = {},
            onApplyDelta = { off, _, _ -> appliedOffset = off },
            projectMaps = projectMaps,
            potentialMaps = potentialMaps,
            xdfProfile = xdfProfile,
            onOpenFoundMapInTab = { map, target -> openedPair = map to target },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("flowchart_sidebar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("flowchart_map_item_winols_prj_ve_main").assertIsDisplayed()
    composeTestRule.onNodeWithTag("flowchart_map_item_winols_pot_boost_ctrl").assertIsDisplayed()

    // Filter to Potential maps via source filter chip and search box
    composeTestRule.onNodeWithTag("flowchart_filter_potential").performClick()
    composeTestRule.onNodeWithTag("flowchart_sidebar_search").performTextInput("Wastegate")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("flowchart_map_item_winols_pot_boost_ctrl").assertIsDisplayed()

    // Open the discovered potential map directly into its target tab
    composeTestRule.onNodeWithTag("flowchart_open_tab_winols_pot_boost_ctrl").performClick()
    composeTestRule.waitForIdle()

    assertNotNull("Clicking Open on a found map should trigger onOpenFoundMapInTab", openedPair)
    assertEquals(FoundMapSource.POTENTIAL, openedPair!!.first.source)
    assertEquals(0x0510, openedPair!!.first.address)
    assertEquals(FlowchartTabTarget.WINOLS, openedPair!!.second)

    // Step ripple +5% and apply delta to verify fixed telemetry formatting & binary callback
    composeTestRule.onNodeWithTag("btn_ripple_plus5").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Apply +5% to Binary").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("btn_commit_ripple_delta").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(0x0510, appliedOffset)
  }

  @Test
  fun `compact portrait screen opens drawer sidebar and switches directly to XDF table tab`() {
    val sampleData = ByteArray(1024) { 0x64.toByte() }
    val xdfProfile = TunerProXdfEngine.builtInProfiles.first()
    val firstXdfTable = xdfProfile.tables.first()
    var openedTarget: FlowchartTabTarget? = null
    var openedXdfTableId: String? = null

    composeTestRule.setContent {
      MyApplicationTheme {
        Box(modifier = Modifier.width(380.dp).height(760.dp)) {
          DependencyFlowchartView(
            data = sampleData,
            onJumpToOffset = {},
            onApplyDelta = { _, _, _ -> },
            xdfProfile = xdfProfile,
            onOpenFoundMapInTab = { map, target ->
              openedXdfTableId = map.xdfTableId
              openedTarget = target
            },
          )
        }
      }
    }

    // Open compact drawer via 48dp toggle pill
    composeTestRule.onNodeWithTag("flowchart_toggle_sidebar_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("flowchart_sidebar").assertIsDisplayed()

    val itemTag = "flowchart_open_tab_xdf_${firstXdfTable.id}"
    composeTestRule.onNodeWithTag(itemTag).performClick()
    composeTestRule.waitForIdle()

    assertTrue("Expected XDF table ID to be passed when opening from sidebar", openedXdfTableId == firstXdfTable.id)
    assertEquals(FlowchartTabTarget.XDF, openedTarget)
  }
}
