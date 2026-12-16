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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

  @Test
  fun `test settings state toggles for display density, data format, and cloud sync`() {
    val viewModel = com.example.viewmodel.BinEditorViewModel()

    // Defaults
    val initial = viewModel.uiState.value.settings
    assertEquals(com.example.model.DisplayDensity.STANDARD, initial.displayDensity)
    assertEquals(com.example.model.NumberFormatRadix.HEX, initial.byteFormat)
    assertEquals(com.example.model.NumberFormatRadix.HEX, initial.addressFormat)
    assertEquals(false, initial.cloudSyncEnabled)
    assertEquals(false, initial.autoSyncOnSave)

    // Update Display Density & Row Width
    viewModel.setDisplayDensity(com.example.model.DisplayDensity.COMPACT)
    viewModel.setBytesPerRow(16)
    viewModel.setShowAsciiColumn(false)

    // Update Data Format (Hex -> Decimal) & Endianness
    viewModel.setByteFormat(com.example.model.NumberFormatRadix.DECIMAL)
    viewModel.setAddressFormat(com.example.model.NumberFormatRadix.DECIMAL)
    viewModel.setDefaultEndianness(com.example.model.EndiannessPreference.BIG_ENDIAN)

    // Update Cloud Sync Toggles
    viewModel.setAutoSyncOnSave(true)
    viewModel.setSyncBookmarksToCloud(false)
    viewModel.setSyncXdfProfilesToCloud(false)

    val updated = viewModel.uiState.value.settings
    assertEquals(com.example.model.DisplayDensity.COMPACT, updated.displayDensity)
    assertEquals(16, updated.bytesPerRow)
    assertEquals(16, viewModel.uiState.value.bytesPerRow)
    assertEquals(false, updated.showAsciiColumn)
    assertEquals(com.example.model.NumberFormatRadix.DECIMAL, updated.byteFormat)
    assertEquals(com.example.model.NumberFormatRadix.DECIMAL, updated.addressFormat)
    assertEquals(com.example.model.EndiannessPreference.BIG_ENDIAN, updated.defaultEndianness)
    assertEquals(true, updated.cloudSyncEnabled)
    assertEquals(true, updated.autoSyncOnSave)
    assertEquals(false, updated.syncBookmarksToCloud)
    assertEquals(false, updated.syncXdfProfilesToCloud)

    // Reset back to defaults
    viewModel.resetSettingsToDefaults()
    val reset = viewModel.uiState.value.settings
    assertEquals(com.example.model.DisplayDensity.STANDARD, reset.displayDensity)
    assertEquals(com.example.model.NumberFormatRadix.HEX, reset.byteFormat)
    assertEquals(8, reset.bytesPerRow)
    assertEquals(false, reset.cloudSyncEnabled)
    assertEquals(2, reset.xdfDecimalPrecision)
    assertEquals(true, reset.autoDetectXdfOnLoad)
    assertEquals(true, reset.obdxVpw4xEnabled)
    assertEquals(4096, reset.obdxMaxBlockBytes)
    assertEquals(true, reset.confirmBeforeFlashWrite)
    assertEquals(true, reset.desktopHoverHighlightEnabled)
  }

  @Test
  fun `test extended OBDX XDF desktop settings and new keyboard shortcuts`() {
    val viewModel = com.example.viewmodel.BinEditorViewModel()

    viewModel.setXdfDecimalPrecision(3)
    viewModel.setAutoDetectXdfOnLoad(false)
    viewModel.setObdxVpw4xEnabled(false)
    viewModel.setObdxMaxBlockBytes(1024)
    viewModel.setConfirmBeforeFlashWrite(false)
    viewModel.setDesktopHoverHighlightEnabled(false)

    val updated = viewModel.uiState.value.settings
    assertEquals(3, updated.xdfDecimalPrecision)
    assertEquals(false, updated.autoDetectXdfOnLoad)
    assertEquals(false, updated.obdxVpw4xEnabled)
    assertEquals(1024, updated.obdxMaxBlockBytes)
    assertEquals(false, updated.confirmBeforeFlashWrite)
    assertEquals(false, updated.desktopHoverHighlightEnabled)

    // Test new desktop shortcuts: Ctrl+G, Ctrl+Shift+I, Ctrl+,
    assertTrue(viewModel.onPhysicalKeyDown(android.view.KeyEvent.KEYCODE_G, isCtrl = true, isShift = false))
    assertTrue(viewModel.onPhysicalKeyDown(android.view.KeyEvent.KEYCODE_I, isCtrl = true, isShift = true))
    assertTrue(viewModel.onPhysicalKeyDown(android.view.KeyEvent.KEYCODE_COMMA, isCtrl = true, isShift = false))
  }

  @Test
  fun `test TableMathEngine interpolation smoothing and ViewModel atomic undo`() {
    // 4x4 table (16 bytes)
    val raw = ByteArray(16) { 0 }
    // Top row: [10, 0, 0, 40] -> Linear Horizontal should fill [10, 20, 30, 40]
    raw[0] = 10.toByte()
    raw[3] = 40.toByte()

    val row0Sel = com.example.model.TableSelectionRange(0, 0, 0, 3)
    val lerpH = com.example.model.TableMathEngine.applyOperation(
      data = raw,
      tableStartOffset = 0,
      rows = 4,
      cols = 4,
      selection = row0Sel,
      mode = com.example.model.InterpolationMode.LINEAR_HORIZONTAL
    )
    assertEquals(10, lerpH[0].toInt() and 0xFF)
    assertEquals(20, lerpH[1].toInt() and 0xFF)
    assertEquals(30, lerpH[2].toInt() and 0xFF)
    assertEquals(40, lerpH[3].toInt() and 0xFF)

    // Left col: r0=10, r3=70 -> Linear Vertical should fill [10, 30, 50, 70]
    raw[12] = 70.toByte()
    val col0Sel = com.example.model.TableSelectionRange(0, 0, 3, 0)
    val lerpV = com.example.model.TableMathEngine.applyOperation(
      data = raw,
      tableStartOffset = 0,
      rows = 4,
      cols = 4,
      selection = col0Sel,
      mode = com.example.model.InterpolationMode.LINEAR_VERTICAL
    )
    assertEquals(10, lerpV[0].toInt() and 0xFF)
    assertEquals(30, lerpV[4].toInt() and 0xFF)
    assertEquals(50, lerpV[8].toInt() and 0xFF)
    assertEquals(70, lerpV[12].toInt() and 0xFF)

    // Bilinear 2D on 3x3 (corners 0, 20, 20, 40)
    val grid3 = ByteArray(9) { 0 }
    grid3[0] = 0.toByte()
    grid3[2] = 20.toByte()
    grid3[6] = 20.toByte()
    grid3[8] = 40.toByte()
    val bilinear = com.example.model.TableMathEngine.applyOperation(
      data = grid3,
      tableStartOffset = 0,
      rows = 3,
      cols = 3,
      selection = com.example.model.TableSelectionRange(0, 0, 2, 2),
      mode = com.example.model.InterpolationMode.BILINEAR_CORNERS
    )
    assertEquals(20, bilinear[4].toInt() and 0xFF) // center
    assertEquals(10, bilinear[1].toInt() and 0xFF) // top-mid
    assertEquals(30, bilinear[7].toInt() and 0xFF) // bottom-mid

    // Scale +50% on 1 cell with value 20 -> 30, Add +10 -> 40
    val scaled = com.example.model.TableMathEngine.applyOperation(
      data = bilinear,
      tableStartOffset = 0,
      rows = 3,
      cols = 3,
      selection = com.example.model.TableSelectionRange(1, 1, 1, 1),
      mode = com.example.model.InterpolationMode.SCALE_PERCENT,
      operand = 50.0
    )
    assertEquals(30, scaled[4].toInt() and 0xFF)

    // ViewModel atomic applyTableOperation + undo
    val viewModel = com.example.viewmodel.BinEditorViewModel()
    viewModel.createNewFile("table_test.bin", 64, com.example.viewmodel.NewFileFillMode.ZEROES)
    viewModel.updateByte(0, 10)
    viewModel.updateByte(3, 40)
    viewModel.applyTableOperation(
      tableStartOffset = 0,
      rows = 8,
      cols = 8,
      selection = com.example.model.TableSelectionRange(0, 0, 0, 3),
      mode = com.example.model.InterpolationMode.LINEAR_HORIZONTAL
    )
    assertEquals(20, viewModel.uiState.value.document.data[1].toInt() and 0xFF)
    assertEquals(30, viewModel.uiState.value.document.data[2].toInt() and 0xFF)

    // Single undo reverts entire multi-cell interpolation operation
    viewModel.undo()
    assertEquals(0, viewModel.uiState.value.document.data[1].toInt() and 0xFF)
    assertEquals(0, viewModel.uiState.value.document.data[2].toInt() and 0xFF)
  }

  @Test
  fun `test version 25 build config and 3D LS1 VE XDF table selection`() {
    assertTrue("VERSION_NAME must be non-blank", BuildConfig.VERSION_NAME.isNotBlank())
    assertTrue("VERSION_CODE must be at least 25", BuildConfig.VERSION_CODE >= 25)

    val ls1Sample = com.example.model.SampleBinaries.list.firstOrNull {
      it.name == "LS1_0411_VE_Spark.bin"
    }
    assertNotNull("LS1_0411_VE_Spark.bin sample must exist", ls1Sample)
    assertEquals(1024, ls1Sample!!.data.size)

    val viewModel = com.example.viewmodel.BinEditorViewModel()
    viewModel.loadSample(ls1Sample)

    val ls1Profile = viewModel.uiState.value.availableXdfProfiles.firstOrNull {
      it.id == "gm_ls1_0411"
    }
    assertNotNull("gm_ls1_0411 profile must exist", ls1Profile)
    viewModel.selectXdfProfile(ls1Profile!!)

    val activeProfile = viewModel.uiState.value.activeXdfProfile
    assertNotNull(activeProfile)
    val veTable = activeProfile!!.tables.firstOrNull { it.id == "ls1_ve_main" }
    assertNotNull("ls1_ve_main 3D VE table must exist", veTable)
    assertEquals(12, veTable!!.rows)
    assertEquals(12, veTable.cols)

    viewModel.selectXdfTable("ls1_ve_main")
    assertEquals("ls1_ve_main", viewModel.uiState.value.selectedXdfTableId)
  }

  @Test
  fun `test 3D calibration table formatted CSV export and filename sanitization`() {
    val matrix = listOf(
      listOf(42.5, 48.25, 55.0),
      listOf(60.125, 68.75, 74.9)
    )
    val csv = com.example.model.TableMathEngine.formatCalibrationTableCsv(
      tableTitle = "Main VE, Bank 1 \"High\"",
      matrix = matrix,
      rowLabels = listOf("800", "1600"),
      colLabels = listOf("20", "40", "60"),
      rowAxisTitle = "RPM",
      colAxisTitle = "MAP kPa",
      unitLabel = "% VE",
      baseAddress = 0x0280,
      decimalPrecision = 2,
      includeMetadata = true,
    )

    assertTrue(csv.contains("Table,\"Main VE, Bank 1 \"\"High\"\"\""))
    assertTrue(csv.contains("Units,% VE"))
    assertTrue(csv.contains("Address,0x0280"))
    assertTrue(csv.contains("Dimensions,2x3"))
    assertTrue(csv.contains("RPM / MAP kPa (% VE),20,40,60"))
    assertTrue(csv.contains("800,42.50,48.25,55.00"))
    assertTrue(csv.contains("1600,60.13,68.75,74.90"))

    val safeName = com.example.model.TableMathEngine.sanitizeCsvFileName("Primary Volumetric Efficiency (VE)")
    assertEquals("primary_volumetric_efficiency_ve_3d_surface.csv", safeName)
  }

  @Test
  fun `test custom corner bilinear and axis weighted linear interpolation preview and commit`() {
    // Non-linear X axis breakpoints: [20, 30, 100] -> index 1 is 12.5% of span [20..100], not 50%!
    val matrix = listOf(
      listOf(10.0, 0.0, 90.0),
      listOf(30.0, 0.0, 110.0)
    )
    val corners = com.example.model.InterpolationCorners(
      topLeft = 10.0,
      topRight = 90.0,
      bottomLeft = 30.0,
      bottomRight = 110.0
    )

    // Uniform index linear horizontal on row 0: [10, 50, 90]
    val uniformPreview = com.example.model.TableMathEngine.computeInterpolationPreview(
      matrix = matrix,
      selection = com.example.model.TableSelectionRange(0, 0, 0, 2),
      mode = com.example.model.InterpolationMode.LINEAR_HORIZONTAL,
      customCorners = corners,
      colAxisValues = listOf(20.0, 30.0, 100.0),
      useAxisWeighting = false
    )
    assertEquals(50.0, uniformPreview.afterValues[0][1], 0.01)

    // Axis-weighted linear horizontal on row 0: 10 + (90-10) * ((30-20)/(100-20)) = 20.0
    val weightedPreview = com.example.model.TableMathEngine.computeInterpolationPreview(
      matrix = matrix,
      selection = com.example.model.TableSelectionRange(0, 0, 0, 2),
      mode = com.example.model.InterpolationMode.LINEAR_HORIZONTAL,
      customCorners = corners,
      colAxisValues = listOf(20.0, 30.0, 100.0),
      useAxisWeighting = true
    )
    assertEquals(20.0, weightedPreview.afterValues[0][1], 0.01)

    // Bilinear 2D across 2x3 with custom corners on BinEditorViewModel + atomic undo
    val viewModel = com.example.viewmodel.BinEditorViewModel()
    viewModel.createNewFile("interp_test.bin", 64, com.example.viewmodel.NewFileFillMode.ZEROES)
    val sel = com.example.model.TableSelectionRange(0, 0, 1, 2)
    viewModel.applyCustomInterpolation(
      tableStartOffset = 0,
      rows = 8,
      cols = 8,
      selection = sel,
      mode = com.example.model.InterpolationMode.BILINEAR_CORNERS,
      customCorners = corners,
      useAxisWeighting = false
    )

    // Row 0: [10, 50, 90], Row 1: [30, 70, 110]
    val data = viewModel.uiState.value.document.data
    assertEquals(10, data[0].toInt() and 0xFF)
    assertEquals(50, data[1].toInt() and 0xFF)
    assertEquals(90, data[2].toInt() and 0xFF)
    assertEquals(30, data[8].toInt() and 0xFF)
    assertEquals(70, data[9].toInt() and 0xFF)
    assertEquals(110, data[10].toInt() and 0xFF)

    // Single undo reverts all interpolated cells cleanly
    viewModel.undo()
    assertEquals(0, viewModel.uiState.value.document.data[1].toInt() and 0xFF)
    assertEquals(0, viewModel.uiState.value.document.data[9].toInt() and 0xFF)
  }

  @Test
  fun `test MD5 and SHA256 calculation, hash verification, and baseline integrity tracking`() {
    val payload = "HexBin ECU Calibration".toByteArray(Charsets.UTF_8)
    val stats = com.example.model.ChecksumHelper.calculateStats(payload)

    assertEquals(32, stats.md5Hex.length)
    assertEquals(64, stats.sha256Hex.length)
    assertEquals(40, stats.sha1Hex.length)
    assertEquals(8, stats.crc32Hex.length)

    // Verify exact MD5 match regardless of uppercase or prefix
    val md5Ok = com.example.model.ChecksumHelper.verifyHash(stats, "MD5: ${stats.md5Hex.uppercase()}")
    assertTrue("Expected MD5 to verify", md5Ok.matches)
    assertEquals(com.example.model.HashAlgorithm.MD5, md5Ok.matchedAlgorithm)

    // Verify exact SHA-256 match
    val shaOk = com.example.model.ChecksumHelper.verifyHash(stats, "sha256=${stats.sha256Hex}")
    assertTrue("Expected SHA-256 to verify", shaOk.matches)
    assertEquals(com.example.model.HashAlgorithm.SHA256, shaOk.matchedAlgorithm)

    // Verify SHA-256 mismatch detection
    val badSha = "0".repeat(64)
    val shaMismatch = com.example.model.ChecksumHelper.verifyHash(stats, badSha)
    assertTrue(shaMismatch.isValidHexFormat)
    assertEquals(false, shaMismatch.matches)
    assertEquals(com.example.model.HashAlgorithm.SHA256, shaMismatch.matchedAlgorithm)

    // ViewModel baseline tracking detects edit then snapshot
    val viewModel = com.example.viewmodel.BinEditorViewModel()
    viewModel.createNewFile("integrity.bin", 32, com.example.viewmodel.NewFileFillMode.ZEROES)
    val origSha = viewModel.uiState.value.baselineSha256Hex
    assertNotNull(origSha)
    assertEquals(origSha, viewModel.uiState.value.stats?.sha256Hex)

    viewModel.updateByte(0, 0x7F)
    val modifiedSha = viewModel.uiState.value.stats?.sha256Hex
    assertNotNull(modifiedSha)
    assertTrue("SHA-256 must change after byte edit", origSha != modifiedSha)

    viewModel.snapshotBaselineHashes()
    assertEquals(modifiedSha, viewModel.uiState.value.baselineSha256Hex)

    val report = com.example.model.ChecksumHelper.formatIntegrityReport(
      fileName = "integrity.bin",
      stats = viewModel.uiState.value.stats!!,
      baselineSha256 = viewModel.uiState.value.baselineSha256Hex
    )
    assertTrue(report.contains("MD5:"))
    assertTrue(report.contains("SHA-256:"))
    assertTrue(report.contains("INTACT"))
  }

  @Test
  fun `test WinOLS potential maps scan, baseline diff navigation, checksum repair, and mappack roundtrip`() {
    val boschSample = com.example.model.SampleBinaries.list.firstOrNull {
      it.name == "Bosch_EDC16_MED17_Ref.bin"
    }
    assertNotNull("Bosch_EDC16_MED17_Ref.bin must exist", boschSample)

    val viewModel = com.example.viewmodel.BinEditorViewModel()
    viewModel.loadSample(boschSample!!)

    // Auto ECU family detection & initial Potential Maps scan
    assertEquals(com.example.model.EcuFamily.BOSCH_EDC16, viewModel.uiState.value.detectedEcuFamily)
    val potential = viewModel.uiState.value.winOlsPotentialMaps
    assertTrue("Expected at least 2 Bosch II descriptor maps", potential.size >= 2)
    assertTrue("Expected 12x12 Bosch map @ 0x0134", potential.any { it.address == 0x0134 && it.rows == 12 && it.cols == 12 })
    assertTrue("Expected 10x10 Bosch map @ 0x03AC", potential.any { it.address == 0x03AC && it.rows == 10 && it.cols == 10 })

    // Initial ECU checksums must be valid
    val initialChecks = viewModel.uiState.value.winOlsEcuChecksums
    assertTrue("Initial ECU checksum rules must exist", initialChecks.isNotEmpty())
    assertTrue("All initial Bosch ECU checksums must match", initialChecks.all { it.isMatch })

    // Column width shortcuts M / W
    val startCols = viewModel.uiState.value.winOlsColumnsPerRow
    assertTrue(viewModel.onPhysicalKeyDown(android.view.KeyEvent.KEYCODE_W, isCtrl = false, isShift = false))
    assertEquals(startCols + 1, viewModel.uiState.value.winOlsColumnsPerRow)
    assertTrue(viewModel.onPhysicalKeyDown(android.view.KeyEvent.KEYCODE_M, isCtrl = false, isShift = false))
    assertEquals(startCols, viewModel.uiState.value.winOlsColumnsPerRow)

    // Modify a 16-bit word inside first Bosch map -> breaks checksum & marks map modified
    val targetMap = potential.first { it.address == 0x0134 }
    viewModel.setWinOlsWordFormat(com.example.model.WinOlsWordFormat.UWORD_LE)
    viewModel.updateWinOlsWordAtOffset(0x0134, 4200.0)

    val updatedPotential = viewModel.uiState.value.winOlsPotentialMaps.first { it.id == targetMap.id }
    assertTrue("Modified flag must activate", updatedPotential.isModifiedFromBaseline)
    assertTrue("Checksum mismatch should be flagged after edit", viewModel.uiState.value.winOlsEcuChecksums.any { !it.isMatch })

    // Next-diff navigation jumps right to 0x0134
    viewModel.selectOffset(0)
    viewModel.jumpToNextWinOlsDiff()
    assertEquals(0x0134, viewModel.uiState.value.selectedOffset)

    // Promote candidate to Project Maps & export/import MapPack CSV
    viewModel.promotePotentialMap(targetMap.id, "Torque Maps")
    assertTrue(viewModel.uiState.value.winOlsProjectMaps.any { it.address == 0x0134 && it.folder == "Torque Maps" })

    val (_, csv) = viewModel.exportWinOlsMapPackCsv()
    val parsedPack = com.example.model.WinOlsEngine.parseMapPackFile("export.csv", csv.toByteArray(Charsets.UTF_8), com.example.model.EcuFamily.BOSCH_EDC16)
    assertTrue("MapPack CSV roundtrip must parse maps", parsedPack.maps.isNotEmpty())

    // Proprietary .ols notice check
    val olsNotice = com.example.model.WinOlsEngine.parseMapPackFile("tune.ols", "EVC WinOLS".toByteArray(), com.example.model.EcuFamily.BOSCH_EDC16)
    assertNotNull(olsNotice.importNotice)
    assertTrue(olsNotice.importNotice!!.contains("proprietary", ignoreCase = true))

    // Repair all broken checksums
    val brokenRules = viewModel.uiState.value.winOlsEcuChecksums.filter { !it.isMatch }.map { it.rule }
    viewModel.applyWinOlsEcuChecksumFix(brokenRules)
    assertTrue("All Bosch ECU checksums must pass after fix", viewModel.uiState.value.winOlsEcuChecksums.all { it.isMatch })
  }

  @Test
  fun `test WindowsProgramExporter produces valid Windows ZIP and standalone BAT installer`() {
    val boschSample = com.example.model.SampleBinaries.list.first { it.name == "Bosch_EDC16_MED17_Ref.bin" }
    val stats = com.example.model.ChecksumHelper.calculateStats(boschSample.data)
    val maps = com.example.model.WinOlsEngine.scanPotentialMaps(boschSample.data)

    val zipArtifact = com.example.model.WindowsPackageExporter.buildWindowsProgramZip(
      activeFileName = boschSample.name,
      activeBinaryData = boschSample.data,
      maps = maps,
      stats = stats
    )
    assertEquals("HexBin_v21_Windows_Program.zip", zipArtifact.fileName)
    assertTrue("ZIP must start with PK signature", zipArtifact.bytes.size > 500 && zipArtifact.bytes[0] == 'P'.code.toByte() && zipArtifact.bytes[1] == 'K'.code.toByte())

    val entryNames = mutableListOf<String>()
    java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(zipArtifact.bytes)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        entryNames.add(entry.name)
        entry = zis.nextEntry
      }
    }
    assertTrue(entryNames.contains("Launch_HexBin_Windows.bat"))
    assertTrue(entryNames.contains("HexBin_WinOLS_Desktop.ps1"))
    assertTrue(entryNames.contains("Create_Desktop_Shortcut.bat"))
    assertTrue(entryNames.contains("Install_WSA_Android_App.bat"))
    assertTrue(entryNames.contains("README_WINDOWS.txt"))
    assertTrue(entryNames.contains("Bosch_EDC16_MED17_Ref.bin"))
    assertTrue(entryNames.contains("Bosch_EDC16_MED17_Ref_mappack.csv"))

    val batArtifact = com.example.model.WindowsPackageExporter.buildSingleFileWindowsInstallerBat(boschSample.name)
    assertEquals("HexBin_v21_Windows_Installer.bat", batArtifact.fileName)
    val batText = String(batArtifact.bytes, Charsets.UTF_8)
    assertTrue(batText.contains("powershell"))
    assertTrue(batText.contains("HexBin_WinOLS_Desktop.ps1"))
    assertTrue(batText.contains("HexBin_v21"))
  }

  @Test
  fun `test random-access block read write, range extract, expand, and hardware stream verification`() = kotlinx.coroutines.test.runTest {
    val viewModel = com.example.viewmodel.BinEditorViewModel()
    viewModel.createNewFile("rw_test.bin", 32, com.example.viewmodel.NewFileFillMode.ZEROES)

    // Write 4 bytes at offset 0x0004 and verify atomic undo
    viewModel.writeBytesAtOffset(4, byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte()))
    val extracted = viewModel.extractRangeBytes(4, 7)
    assertArrayEquals(byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte()), extracted)

    viewModel.undo()
    assertArrayEquals(byteArrayOf(0, 0, 0, 0), viewModel.extractRangeBytes(4, 7))

    // Write extending past EOF with expandIfNeeded = true
    viewModel.writeBytesAtOffset(30, byteArrayOf(0x11, 0x22, 0x33, 0x44), expandIfNeeded = true)
    assertEquals(34, viewModel.uiState.value.document.data.size)
    assertArrayEquals(byteArrayOf(0x11, 0x22, 0x33, 0x44), viewModel.extractRangeBytes(30, 33))

    // Hardware stream read & write refuse disconnected/non-live adapters cleanly (no bench simulation)
    val offlineDev = com.example.model.ConnectedHardwareDevice(
      id = "offline_usb",
      name = "Disconnected USB Adapter",
      type = com.example.model.DeviceConnectionType.USB,
      addressOrPath = "USB-NONE",
      isPhysicalLiveDevice = false
    )
    var readFailed = false
    var readBytes: ByteArray? = null
    com.example.model.DeviceManager.readBinaryStream(offlineDev, totalBytes = 128, startAddress = 0x100).collect { (prog, bytes) ->
      if (prog.isError) readFailed = true
      if (bytes != null) readBytes = bytes
    }
    assertTrue("Offline device must emit isError=true without simulated ECU read", readFailed)
    assertNull("Offline device must not emit fabricated binary payload", readBytes)

    var writeFailed = false
    com.example.model.DeviceManager.writeBinaryStream(offlineDev, byteArrayOf(0x01, 0x02), startAddress = 0x100).collect { prog ->
      if (prog.isError) writeFailed = true
    }
    assertTrue("Offline device must emit isError=true on flash attempt", writeFailed)
  }

  @Test
  fun `test CalibrationTableEditor search bar, full EFILive HPT indexing, snapshots and macro recorder`() {
    val viewModel = com.example.viewmodel.BinEditorViewModel()
    val bosch = com.example.model.SampleBinaries.list.first { it.name == "Bosch_EDC16_MED17_Ref.bin" }
    viewModel.loadSample(bosch)

    // 1. Parameter indexing across EFILive, HP Tuners, XDF, Potential Maps
    viewModel.indexAllSupportedParameters()
    val index = viewModel.uiState.value.indexedParameters
    assertTrue("Indexed parameters must include EFILive", index.any { it.sourceKind == com.example.model.ParameterSourceKind.EFILIVE_PID })
    assertTrue("Indexed parameters must include HP Tuners", index.any { it.sourceKind == com.example.model.ParameterSourceKind.HPTUNERS_PARAM })
    assertTrue("Indexed parameters must include Potential Maps", index.any { it.sourceKind == com.example.model.ParameterSourceKind.WINOLS_POTENTIAL })

    // 2. Table search by hex address & numeric range ("80..120", ">=100")
    val grid = Array(4) { r -> IntArray(4) { c -> 70 + (r * 4 + c) * 10 } }
    val hexHits = com.example.ui.components.findMatchingTableCells(
      query = "0x0045",
      rows = 4,
      cols = 4,
      addressForCell = { r, c -> 0x0040 + r * 4 + c },
      rawByteForCell = { r, c -> grid[r][c] },
      displayValueForCell = { r, c -> grid[r][c].toDouble() }
    )
    assertEquals(listOf(1 to 1), hexHits)

    val rangeHits = com.example.ui.components.findMatchingTableCells(
      query = "80..110",
      rows = 4,
      cols = 4,
      addressForCell = { r, c -> 0x0040 + r * 4 + c },
      rawByteForCell = { r, c -> grid[r][c] },
      displayValueForCell = { r, c -> grid[r][c].toDouble() }
    )
    assertEquals(4, rangeHits.size) // 80, 90, 100, 110

    // 3. Macro recording, snapshot creation/restore & automated checksum repair
    viewModel.startMacroRecording("Unit Test Tune")
    val beforeByte = viewModel.uiState.value.document.data[0x0134]
    val newByte = ((beforeByte.toInt() and 0xFF) xor 0x1F).toByte()
    viewModel.updateByte(0x0134, newByte)
    viewModel.stopAndSaveMacroRecording()
    assertTrue(viewModel.uiState.value.savedMacroScripts.any { it.name == "Unit Test Tune" })

    viewModel.createCalibrationSnapshot("Mid-Tune Snapshot")
    val snapId = viewModel.uiState.value.calibrationSnapshots.first { it.note == "Mid-Tune Snapshot" }.id

    viewModel.repairAllCurrentChecksums()
    assertTrue(viewModel.uiState.value.winOlsEcuChecksums.all { it.isMatch })

    viewModel.restoreCalibrationSnapshot(snapId)
    assertEquals(newByte, viewModel.uiState.value.document.data[0x0134])
  }

  @Test
  fun `test Android OBD enforces live physical adapter and formats parsed DTC report`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val offlineUsb = com.example.model.ConnectedHardwareDevice(
      id = "usb_offline_test",
      name = "Unplugged USB Interface",
      type = com.example.model.DeviceConnectionType.USB,
      addressOrPath = "USB0",
      isPhysicalLiveDevice = false,
    )

    // 1. Disconnected DeviceManager OBD read/clear must fail safely with 0 fake faults
    val readRes = kotlinx.coroutines.runBlocking { com.example.model.DeviceManager.readAllObdFaults(offlineUsb, context) }
    assertTrue("Disconnected USB OBD read must set isError = true", readRes.isError)
    assertTrue("Must not fabricate bench DTCs", readRes.faults.isEmpty())

    val clearRes = kotlinx.coroutines.runBlocking { com.example.model.DeviceManager.clearAllObdFaults(offlineUsb, context) }
    assertFalse("Disconnected ClearDTC must return success = false", clearRes.success)

    // 2. ViewModel starts with empty live adapter list and blocks simulated read
    val vm = com.example.viewmodel.BinEditorViewModel()
    assertTrue(vm.uiState.value.obdAdapters.isEmpty())
    vm.readAllObdFaults(context)
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertNull("ViewModel must not run OBD read without a live adapter", vm.uiState.value.obdReadResult)
    assertTrue(vm.uiState.value.uiMessage?.isError == true)

    // 3. Report formatting from real parsed CAN frames
    val parsedFaults = com.example.model.ObdFaultEngine.parseElmObdDtcResponse("7E8 04 43 01 03 00", 0x43, com.example.model.DtcStatusKind.STORED)
    val parsedMonitors = com.example.model.ObdFaultEngine.parseMode01ReadinessMonitors("7E8 06 41 01 81 57 E5 01")
    val report = com.example.model.ObdFaultEngine.formatDiagnosticReport(
      com.example.model.ObdReadResult(
        faults = parsedFaults,
        milOn = true,
        rawFramesHex = listOf("7E8 04 43 01 03 00"),
        protocolUsed = "ISO 15765-4 CAN (500 kbps)",
        statusSummary = "Read 1 stored fault",
        readinessMonitors = parsedMonitors,
      ),
      "Live Test Adapter"
    )
    assertTrue(report.contains("Readiness Monitors:"))
    assertTrue(report.contains("P0300"))

    // 4. OBDX Pro VT Auto-Connect & Workspace scan report real offline failure without simulated connection
    val autoConnectRes = kotlinx.coroutines.runBlocking { com.example.model.DeviceManager.findAndAutoConnectObdxProVt(context) }
    assertFalse("Auto-connect must not fake live connection without physical hardware", autoConnectRes.isLiveConnected)
    assertTrue(autoConnectRes.isError)
    assertNull(autoConnectRes.connectedDevice)

    val scanJob = vm.scanObdxDiagnostics(context)
    val deadlineMs = System.currentTimeMillis() + 5_000L
    while (scanJob?.isActive == true && System.currentTimeMillis() < deadlineMs) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      Thread.sleep(20)
    }
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertFalse(vm.uiState.value.obdxVerifiedConnected)
    assertTrue(vm.uiState.value.obdReadResult?.isError == true)
    assertTrue(vm.uiState.value.obdReadResult?.faults?.isEmpty() == true)

    // 5. Android USB Host device_filter.xml must include VXDIAG VCX Nano STM32 (1155 / 22336) & FTDI
    val xmlAttrs = mutableListOf<Pair<String?, String?>>()
    context.resources.getXml(R.xml.device_filter).use { parser ->
      var event = parser.eventType
      while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
        if (event == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "usb-device") {
          val vid = parser.getAttributeValue(null, "vendor-id")
          val pid = parser.getAttributeValue(null, "product-id")
          xmlAttrs.add(vid to pid)
        }
        event = parser.next()
      }
    }
    assertTrue("device_filter.xml must include VXDIAG VCX Nano STM32 VID 1155 PID 22336", xmlAttrs.contains("1155" to "22336"))
    assertTrue("device_filter.xml must include OBDX Pro VT FTDI VID 1027 PID 24597", xmlAttrs.contains("1027" to "24597"))
  }
}






