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
import androidx.compose.ui.test.performTextInput
import com.example.model.ExtractedString
import com.example.model.StructureDetector
import com.example.ui.components.HexGridView
import com.example.ui.components.StructureFieldsView
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.BinEditorViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BinHexStringViewerTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `bin hex and string viewer switches interpretations and highlights extracted string spans`() {
    val sampleBytes = ("BIN\u0001" + "HEXBIN_ECU_HDR" + "\u0000\u0000" + "VIN:1G1YY22G965100001").toByteArray(Charsets.UTF_8)
    var jumpedRange: Pair<Int, Int>? = null
    val extracted = listOf(
      ExtractedString(offset = 4, text = "HEXBIN_ECU_HDR", length = 14),
      ExtractedString(offset = 20, text = "VIN:1G1YY22G965100001", length = 21),
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          HexGridView(
            data = sampleBytes,
            selectedOffset = 4,
            highlightedRange = 4 until 18,
            bytesPerRow = 16,
            pageStartOffset = 0,
            pageLength = sampleBytes.size,
            onByteClick = {},
            onByteDoubleTap = {}
          )
          StructureFieldsView(
            activeStructure = null,
            availableTemplates = StructureDetector.builtInTemplates,
            activeTemplate = null,
            detectedSignatures = emptyList(),
            extractedStrings = extracted,
            selectedFieldIndex = -1,
            onSelectField = {},
            onApplyTemplate = { _, _ -> },
            onUpdateFieldValue = { _, _ -> },
            onJumpToOffset = {},
            onAddCustomTemplate = { _, _, _ -> },
            onJumpToRange = { off, len -> jumpedRange = off to len }
          )
        }
      }
    }

    // Verify viewer mode bar & context bar are visible
    composeTestRule.onNodeWithTag("hex_viewer_mode_bar").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("hex_string_context_bar").performScrollTo().assertIsDisplayed()

    // Switch to String View and test encoding chips
    composeTestRule.onNodeWithTag("viewer_mode_string").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("decoded_string_stream_panel").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("string_encoding_utf8").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("string_encoding_utf16").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("string_encoding_ascii").performScrollTo().performClick()

    // Switch back to Hex + String Split view
    composeTestRule.onNodeWithTag("viewer_mode_split").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("ASCII").performScrollTo().assertIsDisplayed()

    // Scroll entire StructureFieldsView into viewport, open Extracted Strings tab, filter, and tap row
    composeTestRule.onNodeWithTag("structure_fields_view").performScrollTo()
    composeTestRule.onNodeWithTag("tab_extracted_strings").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("strings_filter_input").performScrollTo().performTextInput("VIN")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("extracted_string_row_20").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(20 to 21, jumpedRange)
  }

  @Test
  fun `viewModel selectByteRange highlights exact range for opened binary structure`() {
    val viewModel = BinEditorViewModel()
    viewModel.selectByteRange(startOffset = 4, length = 12)
    assertEquals(4, viewModel.uiState.value.selectedOffset)
    assertEquals(4 until 16, viewModel.uiState.value.highlightedRange)
  }

  @Test
  fun `byte range translator side panel translates selected range into integers float and ASCII`() {
    // Bytes 0..3 = IEEE 754 Float32 LE 42.5f (00 00 2A 42), followed by ASCII "ECU_OK"
    val buf = java.nio.ByteBuffer.allocate(16).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    buf.putFloat(42.5f)
    buf.put("ECU_OK".toByteArray(Charsets.US_ASCII))
    val sampleBytes = buf.array()

    var selectedSpan = -1
    var copiedPayload: Pair<String, String>? = null

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.components.ByteRangeTranslatorSidePanel(
          data = sampleBytes,
          selectedOffset = 0,
          highlightedRange = 0..3,
          onSelectRangeLength = { selectedSpan = it },
          onCopyValue = { v, label -> copiedPayload = v to label }
        )
      }
    }

    composeTestRule.onNodeWithTag("byte_range_translator_side_panel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("translator_range_summary").assertIsDisplayed()
    composeTestRule.onNodeWithText("42.5", substring = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("translator_value_int32_le").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("translator_value_int16_le").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("translator_value_ascii").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("translator_span_8b").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(8, selectedSpan)

    composeTestRule.onNodeWithTag("translator_copy_all").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("Byte Range Translation", copiedPayload?.second)
  }
}
