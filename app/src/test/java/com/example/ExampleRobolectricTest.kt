package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.ChecksumAlgorithm
import com.example.model.ChecksumFixer
import com.example.model.DataInspector
import com.example.model.HptConverter
import com.example.model.IntelHexHelper
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("HexBin", appName)
  }

  @Test
  fun `test HPT to BIN and BIN to HPT conversion`() {
    val rawBinary = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x55, 0xAA.toByte())
    val hptResult = HptConverter.convertBinToHpt(
      binData = rawBinary,
      controllerType = "GM_E38",
      osId = "12617631",
      vin = "1G1YY22U765100000"
    )

    assertTrue("HPT packaging must succeed", hptResult.success)
    assertTrue("HPT file size must be at least 64 bytes", hptResult.convertedData.size >= 64)
    assertTrue("HPT magic must be recognized", HptConverter.isHptFile(hptResult.convertedData))

    // Convert back to BIN
    val binResult = HptConverter.convertHptToBin(hptResult.convertedData)
    assertTrue("HPT to BIN must succeed", binResult.success)
    assertArrayEquals("Extracted binary must match original input bytes", rawBinary, binResult.convertedData)
  }

  @Test
  fun `test Intel HEX conversion`() {
    val data = byteArrayOf(0x48, 0x65, 0x6C, 0x6C, 0x6F) // "Hello"
    val intelHex = IntelHexHelper.toIntelHex(data)
    assertTrue("Intel HEX must start with colon", intelHex.startsWith(":"))

    val parsedBack = IntelHexHelper.fromIntelHex(intelHex)
    assertNotNull("Parsed Intel HEX must not be null", parsedBack)
    assertArrayEquals(data, parsedBack)
  }

  @Test
  fun `test DataInspector primitive decoding`() {
    val data = byteArrayOf(0x48, 0x65, 0x6C, 0x6C)
    val decoded = DataInspector.inspect(data, 0)
    assertNotNull(decoded)
    assertEquals(0x48, decoded!!.uint8)
    assertEquals("0x48", decoded.hexValue)
    assertEquals("H", decoded.asciiChar)
  }

  @Test
  fun `test ChecksumFixer auto calculation`() {
    val data = byteArrayOf(0x10, 0x20, 0x30, 0x40)
    val calculated = ChecksumFixer.calculate(data, ChecksumAlgorithm.CRC32_LE, 0, 3)
    assertEquals(4, calculated.size)
  }

  @Test
  fun `test physical keyboard shortcuts and navigation for Windows and desktop`() {
    val viewModel = com.example.viewmodel.BinEditorViewModel()
    viewModel.createNewFile("test.bin", 64, com.example.viewmodel.NewFileFillMode.ZEROES)

    // Test Arrow navigation
    assertEquals(0, viewModel.uiState.value.selectedOffset)
    val handledRight = viewModel.onPhysicalKeyDown(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, isCtrl = false, isShift = false)
    assertTrue(handledRight)
    assertEquals(1, viewModel.uiState.value.selectedOffset)

    val handledDown = viewModel.onPhysicalKeyDown(android.view.KeyEvent.KEYCODE_DPAD_DOWN, isCtrl = false, isShift = false)
    assertTrue(handledDown)
    assertEquals(1 + viewModel.uiState.value.bytesPerRow, viewModel.uiState.value.selectedOffset)

    // Test Ctrl+S shortcut trigger
    val handledSave = viewModel.onPhysicalKeyDown(android.view.KeyEvent.KEYCODE_S, isCtrl = true, isShift = false)
    assertTrue(handledSave)
  }

  @Test
  fun `test hex pattern search with wildcards and ASCII search`() {
    val viewModel = com.example.viewmodel.BinEditorViewModel()
    // Data: "BIN\x01Hello World"
    val testBytes = byteArrayOf(
      0x42, 0x49, 0x4E, 0x01, // "BIN\x01"
      0x48, 0x65, 0x6C, 0x6C, 0x6F, // "Hello"
      0x20, // ' '
      0x57, 0x6F, 0x72, 0x6C, 0x64 // "World"
    )
    viewModel.createNewFile("search_test.bin", testBytes.size, com.example.viewmodel.NewFileFillMode.ZEROES)
    for (i in testBytes.indices) {
      viewModel.updateByte(i, testBytes[i])
    }

    // 1. Wildcard Hex Pattern: "42 ?? 4E" (matches 'B', any byte, 'N')
    viewModel.search("42 ?? 4E", com.example.viewmodel.SearchMode.HEX_PATTERN)
    val hexMatches = viewModel.uiState.value.searchState.matches
    assertEquals("Must find 1 wildcard match", 1, hexMatches.size)
    assertEquals("Match offset must be 0", 0, hexMatches[0].offset)
    assertEquals("Match length must be 3", 3, hexMatches[0].length)

    // 2. Case-insensitive ASCII search: "hello" should match "Hello" at offset 4
    viewModel.search("hello", com.example.viewmodel.SearchMode.ASCII_CASE_INSENSITIVE)
    val asciiMatches = viewModel.uiState.value.searchState.matches
    assertEquals("Must find 1 ASCII match", 1, asciiMatches.size)
    assertEquals("Offset must be 4", 4, asciiMatches[0].offset)
    assertEquals("Match length must be 5", 5, asciiMatches[0].length)
  }

  @Test
  fun `test binary to human conversions`() {
    val viewModel = com.example.viewmodel.BinEditorViewModel()
    val summary = viewModel.convertBinaryToHumanSummary()
    assertNotNull("Summary should not be null", summary)
    assertTrue("Summary should contain file summary header", summary.contains("FILE SUMMARY"))

    val json = viewModel.convertBinaryToHumanJson()
    assertNotNull("JSON should not be null", json)
    assertTrue("JSON should have fileName property", json.contains("\"fileName\""))
    assertTrue("JSON should have fields array", json.contains("\"fields\""))
  }
}


