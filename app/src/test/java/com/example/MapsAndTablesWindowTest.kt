package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.model.EcuFamily
import com.example.model.GraphSliceAxis
import com.example.model.IndexedMapTableEntry
import com.example.model.MapTableIndexEngine
import com.example.model.SampleBinaries
import com.example.model.TableSelectionRange
import com.example.model.TunerProXdfEngine
import com.example.model.WinOlsEngine
import com.example.ui.components.MapTableWindowDialog
import com.example.ui.components.MapsAndTablesIndexView
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MapsAndTablesWindowTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private fun buildFixture(): Triple<ByteArray, com.example.model.XdfProfile, List<IndexedMapTableEntry>> {
    val sample = SampleBinaries.list.first { it.name == "LS1_0411_VE_Spark.bin" }
    val profile = TunerProXdfEngine.populateProfile(TunerProXdfEngine.builtInProfiles.first(), sample.data)
    val projMaps = WinOlsEngine.buildDefaultProjectMaps(profile, EcuFamily.GM_DELCO_LS1_E38, sample.data, sample.data)
    val potMaps = WinOlsEngine.scanPotentialMaps(sample.data, sample.data)
    val indexed = MapTableIndexEngine.buildIndex(
      data = sample.data,
      activeXdfProfile = profile,
      availableXdfProfiles = TunerProXdfEngine.builtInProfiles,
      projectMaps = projMaps,
      potentialMaps = potMaps,
      includeSuiteCatalog = true,
    )
    return Triple(sample.data, profile, indexed)
  }

  @Test
  fun `MapsAndTablesIndexView displays numbered entries, filters by index query, and opens item in window`() {
    val (_, _, indexed) = buildFixture()
    val first = indexed.first()
    var openedEntry: IndexedMapTableEntry? = null

    composeTestRule.setContent {
      MyApplicationTheme {
        MapsAndTablesIndexView(
          fileName = "LS1_0411_VE_Spark.bin",
          entries = indexed,
          openWindows = listOf(first),
          activeWindowId = first.id,
          isScanningPotentialMaps = false,
          onScanPotentialMaps = {},
          onOpenInWindow = { openedEntry = it },
          onCloseOpenWindow = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("view_maps_tables_index").assertIsDisplayed()
    composeTestRule.onNodeWithTag("maps_index_list").assertIsDisplayed()
    composeTestRule.onNodeWithText("#01").assertIsDisplayed()

    composeTestRule.onNodeWithTag("maps_index_search_input").performTextReplacement("#01")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("maps_index_open_btn_${first.id}").performClick()
    composeTestRule.waitForIdle()

    assertEquals(first.id, openedEntry?.id)
  }

  @Test
  fun `MapTableWindowDialog switches view modes, steps Next and Prev, shows open tabs, and closes`() {
    val (data, profile, indexed) = buildFixture()
    assertTrue("Fixture must contain at least 2 indexed maps", indexed.size >= 2)
    val first = indexed[0]
    val second = indexed[1]
    var closed = false

    composeTestRule.setContent {
      var active by remember { mutableStateOf(first) }
      var selection by remember { mutableStateOf(TableSelectionRange(0, 0, 0, 0)) }
      var sliceAxis by remember { mutableStateOf(GraphSliceAxis.ROWS) }
      MyApplicationTheme {
        MapTableWindowDialog(
          activeEntry = active,
          openWindows = listOf(first, second),
          allIndexedEntries = indexed,
          data = data,
          baselineData = data,
          activeXdfProfile = profile,
          availableXdfProfiles = TunerProXdfEngine.builtInProfiles,
          decimalPrecision = 1,
          selection = selection,
          sliceAxis = sliceAxis,
          hoverHighlightEnabled = true,
          onSelectWindowTab = { active = it },
          onCloseWindowTab = {},
          onSelectionChange = { selection = it },
          onSliceAxisChange = { sliceAxis = it },
          onUpdateTableCell = { _, _, _, _, _ -> },
          onApplyTableOp = { _, _, _, _, _ -> },
          onJumpToHex = {},
          onOpenFullWorkspace = {},
          onExportTableCsv = { _, _ -> },
          onDismiss = { closed = true },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dialog_map_table_window").assertIsDisplayed()
    composeTestRule.onNodeWithTag("map_window_tabs_bar").assertIsDisplayed()

    composeTestRule.onNodeWithTag("map_window_mode_2d").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("map_window_mode_3d").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("map_window_mode_table").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("map_window_next_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("#02 ${second.sourceKind.shortBadge}").assertIsDisplayed()

    composeTestRule.onNodeWithTag("map_window_prev_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("#01 ${first.sourceKind.shortBadge}").assertIsDisplayed()

    composeTestRule.onNodeWithTag("map_window_close_btn").performClick()
    composeTestRule.waitForIdle()
    assertTrue("Closing dialog window should invoke onDismiss", closed)
  }
}
