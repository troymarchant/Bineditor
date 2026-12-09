package com.example

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.ui.components.HexSearchBar
import com.example.ui.components.SearchReplaceDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.BinEditorViewModel
import com.example.viewmodel.NewFileFillMode
import com.example.viewmodel.SearchMode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FindReplaceTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `viewModel supports hex wildcard find, cross-format ASCII replace, replace all, and undo`() {
    val viewModel = BinEditorViewModel()
    val original = "ECU_VIN_0001_END_VIN_0002".toByteArray(Charsets.US_ASCII)
    viewModel.createNewFile("cal.bin", original.size, NewFileFillMode.ZEROES)
    viewModel.writeBytesAtOffset(0, original, expandIfNeeded = false)

    // 1. Find exact ASCII "VIN" and replace first occurrence with Hex "49 44 58" ("IDX")
    viewModel.search("VIN", SearchMode.ASCII_EXACT)
    assertEquals(2, viewModel.uiState.value.searchState.matches.size)
    assertEquals(4, viewModel.uiState.value.searchState.matches[0].offset)

    viewModel.replace(
      searchQuery = "VIN",
      replaceQuery = "49 44 58",
      searchMode = SearchMode.ASCII_EXACT,
      replaceIsHex = true,
      replaceAll = false,
    )
    assertEquals(
      "ECU_IDX_0001_END_VIN_0002",
      viewModel.uiState.value.document.data.toString(Charsets.US_ASCII),
    )
    assertEquals(1, viewModel.uiState.value.searchState.matches.size)
    assertTrue(viewModel.uiState.value.uiMessage?.text?.contains("Replaced match at 0x0004") == true)

    // 2. Wildcard hex search "30 ?? 30" ("0_0") and Replace All with ASCII "999"
    viewModel.search("30 ?? 30", SearchMode.HEX_PATTERN)
    assertEquals(2, viewModel.uiState.value.searchState.matches.size)
    viewModel.replace(
      searchQuery = "30 ?? 30",
      replaceQuery = "999",
      searchMode = SearchMode.HEX_PATTERN,
      replaceIsHex = false,
      replaceAll = true,
    )
    assertEquals(
      "ECU_IDX_9991_END_VIN_9992",
      viewModel.uiState.value.document.data.toString(Charsets.US_ASCII),
    )

    // 3. Undo restores prior bytes
    viewModel.undo()
    assertEquals(
      "ECU_IDX_0001_END_VIN_0002",
      viewModel.uiState.value.document.data.toString(Charsets.US_ASCII),
    )
    viewModel.undo()
    assertArrayEquals(original, viewModel.uiState.value.document.data)
  }

  @Test
  fun `HexSearchBar inline replace replaces bytes in hex and ASCII modes`() {
    val viewModel = BinEditorViewModel()
    val initial = "HELLO_BIN_HELLO".toByteArray(Charsets.US_ASCII)
    viewModel.createNewFile("inline_test.bin", initial.size, NewFileFillMode.ZEROES)
    viewModel.writeBytesAtOffset(0, initial, expandIfNeeded = false)
    viewModel.openFindReplaceBar(withReplace = true)

    composeTestRule.setContent {
      MyApplicationTheme {
        val ui by viewModel.uiState.collectAsState()
        HexSearchBar(
          searchState = ui.searchState,
          onSearch = { q, mode -> viewModel.search(q, mode) },
          onNextMatch = { viewModel.nextMatch() },
          onPrevMatch = { viewModel.prevMatch() },
          onSelectMatch = { idx -> viewModel.selectMatchIndex(idx) },
          onToggleMatchList = { viewModel.toggleMatchListVisible() },
          onOpenAdvancedDialog = {},
          onClose = { viewModel.setDockedSearchBarVisible(false) },
          onToggleInlineReplace = { viewModel.toggleInlineReplaceBar() },
          onReplace = { s, r, mode, repHex, all -> viewModel.replace(s, r, mode, repHex, all) },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hex_search_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("inline_replace_input").assertIsDisplayed()

    // Switch Find to ASCII (A=a), type "hello" -> 2 matches
    composeTestRule.onNodeWithTag("search_chip_ascii_nocase").performClick()
    composeTestRule.onNodeWithTag("hex_search_input").performTextReplacement("hello")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hex_search_match_count").assertIsDisplayed()

    // Set Replace format to ASCII and replace all with "WORLD"
    composeTestRule.onNodeWithTag("inline_replace_mode_ascii").performClick()
    composeTestRule.onNodeWithTag("inline_replace_input").performTextReplacement("WORLD")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("inline_btn_replace_all").performClick()
    composeTestRule.waitForIdle()

    assertEquals(
      "WORLD_BIN_WORLD",
      viewModel.uiState.value.document.data.toString(Charsets.US_ASCII),
    )
  }

  @Test
  fun `SearchReplaceDialog supports hex and ASCII search with single replace and size badge`() {
    val viewModel = BinEditorViewModel()
    val initial = byteArrayOf(0x41, 0x42, 0x43, 0x00, 0x41, 0x42, 0x43) // "ABC\0ABC"
    viewModel.createNewFile("dialog_test.bin", initial.size, NewFileFillMode.ZEROES)
    viewModel.writeBytesAtOffset(0, initial, expandIfNeeded = false)

    composeTestRule.setContent {
      MyApplicationTheme {
        val ui by viewModel.uiState.collectAsState()
        SearchReplaceDialog(
          searchState = ui.searchState,
          fileName = ui.document.fileName,
          totalBytes = ui.document.data.size,
          onSearch = { q, mode -> viewModel.search(q, mode) },
          onNextMatch = { viewModel.nextMatch() },
          onPrevMatch = { viewModel.prevMatch() },
          onSelectMatch = { idx -> viewModel.selectMatchIndex(idx) },
          onReplace = { s, r, mode, repHex, all -> viewModel.replace(s, r, mode, repHex, all) },
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_replace_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_mode_hex").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("search_query_input").performScrollTo().performTextReplacement("41 42 43")
    composeTestRule.onNodeWithTag("replace_mode_hex").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("replace_query_input").performScrollTo().performTextReplacement("58 59 5A")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("replace_length_badge").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("dialog_match_status_text").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Match 1 of 2").assertIsDisplayed()

    composeTestRule.onNodeWithTag("button_replace_one").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(
      "XYZ\u0000ABC",
      viewModel.uiState.value.document.data.toString(Charsets.US_ASCII),
    )
    composeTestRule.onNodeWithTag("dialog_match_status_text").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Match 1 of 1").assertIsDisplayed()
  }
}
