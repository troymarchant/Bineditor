package com.example.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class SharedEnginesTest {

  @Test
  fun `ChecksumManager detects tampering and repairs Bosch EDC16 and CRC32 blocks`() {
    assertFalse(
      "Reference binary names must not contain simulation markers",
      SampleBinaries.list.any { it.name.contains("_Sim", ignoreCase = true) || it.description.contains("simulated", ignoreCase = true) }
    )
    val boschSample = SampleBinaries.list.first { it.name == "Bosch_EDC16_MED17_Ref.bin" }
    val initialReport = ChecksumManager.shared.verifyBinary(boschSample.data, EcuFamily.BOSCH_EDC16)
    assertTrue("Sample EDC16 binary should verify cleanly initially", initialReport.allValid)
    assertTrue("Expected at least 1 verified ECU block", initialReport.verifiedBlockCount > 0)

    val modified = boschSample.data.clone()
    modified[0x0134] = ((modified[0x0134].toInt() and 0xFF) xor 0x3F).toByte()

    val brokenReport = ChecksumManager.shared.verifyBinary(modified, EcuFamily.BOSCH_EDC16)
    assertFalse("Modified binary must fail checksum verification", brokenReport.allValid)
    assertTrue("Mismatched block count must be > 0", brokenReport.mismatchedBlockCount > 0)

    val (repaired, repairedReport) = ChecksumManager.shared.verifyAndRepairBinary(
      data = modified,
      ecuFamilyOverride = EcuFamily.BOSCH_EDC16,
      fileName = boschSample.name
    )
    assertTrue("Repaired binary must pass all ECU checksums", repairedReport.allValid)
    assertEquals(0, repairedReport.mismatchedBlockCount)
    assertTrue(repaired.contentEquals(modified).not())
  }

  @Test
  fun `CalibrationLogicEngine transforms linear and logarithmic automotive curves roundtrip`() {
    // Timing Advance (Linear: 0.5 * raw - 20.0) -> raw 80 = +20.0 deg BTDC
    val sparkDeg = CalibrationLogicEngine.rawToPhysical(80.0, PhysicalUnitMode.TIMING_ADVANCE_DEG)
    assertEquals(20.0, sparkDeg, 0.001)
    assertEquals(80, CalibrationLogicEngine.physicalToRawByte(20.0, PhysicalUnitMode.TIMING_ADVANCE_DEG).toInt() and 0xFF)

    // EGT Temp (Logarithmic: 185 * ln(raw + 1) + 120)
    val rawVal = 120.0
    val egtC = CalibrationLogicEngine.rawToPhysical(rawVal, PhysicalUnitMode.EGT_CELSIUS)
    assertTrue("EGT temp should be > 800 C at raw 120", egtC > 800.0)
    val inverseByte = CalibrationLogicEngine.physicalToRawByte(egtC, PhysicalUnitMode.EGT_CELSIUS).toInt() and 0xFF
    assertTrue("Inverse EGT raw byte should closely match 120 ($inverseByte)", kotlin.math.abs(inverseByte - 120) <= 1)

    // Boost pressure & AFR sanity checks
    assertEquals(100.0, CalibrationLogicEngine.rawToPhysical(0.0, PhysicalUnitMode.BOOST_KPA), 0.01)
    val afrMid = CalibrationLogicEngine.rawToPhysical(128.0, PhysicalUnitMode.AFR)
    assertTrue("Mid-scale AFR should lie between 12.0 and 16.0", afrMid in 12.0..16.0)
  }

  @Test
  fun `ParameterIndexEngine loads EFILive HP Tuners XDF and WinOLS maps with hex range filter`() {
    val ls1Sample = SampleBinaries.list.first { it.name == "LS1_0411_VE_Spark.bin" }
    val potentialMaps = WinOlsEngine.scanPotentialMaps(ls1Sample.data, ls1Sample.data)
    assertTrue("Potential maps scanner must identify candidate tables", potentialMaps.isNotEmpty())
    assertTrue("Identified maps must have descriptive automotive names", potentialMaps.all { it.name.isNotBlank() })

    val allIndexed = ParameterIndexEngine.buildFullParameterIndex(
      data = ls1Sample.data,
      activeXdfProfile = TunerProXdfEngine.builtInProfiles.first(),
      availableXdfProfiles = TunerProXdfEngine.builtInProfiles,
      projectMaps = emptyList(),
      potentialMaps = potentialMaps,
      activeStructure = null,
      extractedStrings = emptyList(),
    )

    assertTrue("Index must include EFILive parameters", allIndexed.any { it.sourceKind == ParameterSourceKind.EFILIVE_PID })
    assertTrue("Index must include HP Tuners parameters", allIndexed.any { it.sourceKind == ParameterSourceKind.HPTUNERS_PARAM })
    assertTrue("Index must include XDF tables", allIndexed.any { it.sourceKind == ParameterSourceKind.XDF_TABLE })
    assertTrue("Index must include Potential Maps", allIndexed.any { it.sourceKind == ParameterSourceKind.WINOLS_POTENTIAL })

    val minAddr = ParameterIndexEngine.parseHexAddressOrNull("0x0040")
    val maxAddr = ParameterIndexEngine.parseHexAddressOrNull("0x0200")
    assertNotNull(minAddr)
    assertNotNull(maxAddr)
    val ranged = ParameterIndexEngine.filterParameters(allIndexed, minAddress = minAddr, maxAddress = maxAddr)
    assertTrue(ranged.isNotEmpty())
    assertTrue(ranged.all { it.address in 0x0040..0x0200 })
  }

  @Test
  fun `MacroBatchEngine batch verifies repairs multiple files and builds ZIP`() {
    val files = SampleBinaries.list.take(3).mapIndexed { idx, sample ->
      val tweaked = sample.data.clone()
      if (tweaked.size > 0x0050) {
        tweaked[0x0048] = ((tweaked[0x0048].toInt() and 0xFF) xor 0x11).toByte()
      }
      BatchInputFile("b_$idx", sample.name, tweaked)
    }

    val customMacro = MacroScript(
      id = "test_macro",
      name = "Write Header Flag + Repair Checksums",
      description = "Sets test calibration marker and repairs ECU checksums",
      steps = listOf(
        MacroStep.WriteBytes(offset = 0x0040, bytesHex = "55 AA"),
        MacroStep.FixEcuChecksums(ecuFamily = null)
      )
    )

    val results = MacroBatchEngine.runBatch(files, customMacro, enforceChecksumRepair = true)
    assertEquals(3, results.size)
    assertTrue("All batch files should verify cleanly after repair", results.all { it.isCleanVerified })
    assertTrue("Macro byte write should reflect at 0x0040", results.all { it.processedData[0x0040] == 0x55.toByte() })

    val zipBytes = MacroBatchEngine.buildBatchZipBytes(results)
    val entryNames = mutableListOf<String>()
    ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        entryNames.add(entry.name)
        entry = zis.nextEntry
      }
    }
    assertTrue(entryNames.contains("BATCH_INTEGRITY_REPORT.txt"))
    files.forEach { assertTrue("ZIP should contain ${it.fileName}", entryNames.contains(it.fileName)) }
  }

  @Test
  fun `ObdFaultEngine decodes ISO DTCs, Mode 01 readiness monitors, Mode 02 freeze frame, and Mode 04 clear`() {
    // 1. ISO 15031-6 2-byte pair decoding across P/C/B/U & padding
    assertEquals("P0300", ObdFaultEngine.decodeDtcPair(0x03, 0x00))
    assertEquals("C0035", ObdFaultEngine.decodeDtcPair(0x40, 0x35))
    assertEquals("B1001", ObdFaultEngine.decodeDtcPair(0x90, 0x01))
    assertEquals("U0100", ObdFaultEngine.decodeDtcPair(0xC1, 0x00))
    assertEquals(null, ObdFaultEngine.decodeDtcPair(0x00, 0x00))

    // 2. CAN 11-bit multi-ECU response parsing (7E8 ECM Stored + 7E9 TCM Pending + Mode 0A Permanent)
    val rawMode03 = "7E8 06 43 02 01 01 03 00\n7E9 04 43 01 07 00"
    val stored = ObdFaultEngine.parseElmObdDtcResponse(rawMode03, 0x43, DtcStatusKind.STORED)
    assertEquals(3, stored.size)
    assertTrue(stored.any { it.code == "P0101" && it.sourceEcu.contains("7E0") })
    assertTrue(stored.any { it.code == "P0300" })
    assertTrue(stored.any { it.code == "P0700" && it.sourceEcu.contains("7E1") })

    val perm = ObdFaultEngine.parseElmObdDtcResponse("7E8 04 4A 01 04 20", 0x4A, DtcStatusKind.PERMANENT)
    assertEquals(1, perm.size)
    assertEquals("P0420", perm.first().code)

    // 3. Mode 01 PID 01 MIL + Readiness Monitors (spark ignition: ByteB=0x57 -> Misfire/Comp incomplete, Fuel ready; ByteC=0xE5; ByteD=0x01 -> Catalyst incomplete, others ready)
    val mode01Hex = "7E8 06 41 01 82 57 E5 01"
    val (milOn, dtcCnt) = ObdFaultEngine.decodeMode01Pid01MilStatus(mode01Hex)
    assertTrue(milOn)
    assertEquals(2, dtcCnt)

    val monitors = ObdFaultEngine.parseMode01ReadinessMonitors(mode01Hex)
    assertTrue(monitors.isNotEmpty())
    assertFalse("Misfire should be incomplete/fail", monitors.first { it.name == "Misfire" }.isReady)
    assertTrue("Fuel System should pass/ready", monitors.first { it.name == "Fuel System" }.isReady)
    assertFalse("Catalyst should be incomplete/fail", monitors.first { it.name == "Catalyst" }.isReady)
    assertTrue("O2 Sensor should pass/ready", monitors.first { it.name == "O2 Sensor" }.isReady)

    // 4. Mode 02 Freeze-Frame telemetry parsing
    val mode02Hex = """
      7E8 05 42 02 00 03 00
      7E8 04 42 04 00 BF
      7E8 04 42 05 00 84
      7E8 04 42 0B 00 60
      7E8 05 42 0C 00 2C 88
      7E8 04 42 0D 00 44
    """.trimIndent()
    val ff = ObdFaultEngine.parseMode02FreezeFrame(mode02Hex)
    assertEquals("P0300", ff.dtcCode)
    assertEquals(92, ff.coolantTempC)
    assertEquals(2850, ff.rpm)
    assertEquals(96, ff.mapKpa)
    assertEquals(68, ff.speedKmh)

    // 5. Mode 04 / UDS 0x14 clear positive response verification
    assertTrue(ObdFaultEngine.isClearDtcPositiveResponse("7E8 01 44"))
    assertTrue(ObdFaultEngine.isClearDtcPositiveResponse("7E8 01 54"))
    assertFalse(ObdFaultEngine.isClearDtcPositiveResponse("7E8 03 7F 14 22"))

    // 6. Diagnostic report formatting from live parsed frames (no bench simulation tag)
    val reportResult = ObdReadResult(
      faults = stored + perm,
      milOn = milOn,
      rawFramesHex = listOf(mode01Hex, rawMode03),
      protocolUsed = "ISO 15765-4 CAN (500 kbps)",
      statusSummary = "Read 4 fault(s)",
      readinessMonitors = monitors,
      freezeFrame = ff,
    )
    val reportText = ObdFaultEngine.formatDiagnosticReport(reportResult, "OBDX Pro VT")
    assertTrue(reportText.contains("Readiness Monitors:"))
    assertTrue(reportText.contains("P0300"))
    assertTrue(reportText.contains("2850 RPM"))
    assertFalse("Report must not include removed bench simulation marker", reportText.contains("Bench Simulation"))
  }

  @Test
  fun `DataInspector translateRange decodes 16-bit 32-bit 64-bit integers IEEE 754 floats and ASCII with range scoping`() {
    val buf = java.nio.ByteBuffer.allocate(32).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    // 0..3: IEEE 754 Float32 = 42.5f (bytes 00 00 2A 42 -> Int32 LE 1110048768, Int16 LE = 0, BE Int16 = 42)
    buf.putFloat(42.5f)
    // 4..7: Int32 LE = -123456
    buf.putInt(-123456)
    // 8..15: Float64 LE = -250.75
    buf.putDouble(-250.75)
    // 16..23: ASCII "LS1_E38!"
    buf.put("LS1_E38!".toByteArray(Charsets.US_ASCII))
    val data = buf.array()

    // 1. 4-byte range at 0..3 -> Float32 & Int32 decoded; 8-byte Int64/Float64 scoped out to null
    val floatRange = DataInspector.translateRange(data, 0..3)!!
    assertEquals(4, floatRange.byteCount)
    assertEquals("00 00 2A 42", floatRange.hexBytes)
    assertEquals(42.5f, floatRange.float32LE!!, 0.0001f)
    assertEquals(0.toShort(), floatRange.int16LE)
    assertEquals(0.toShort(), floatRange.int16BE)
    assertEquals(1110048768, floatRange.int32LE)
    assertEquals(null, floatRange.int64LE)
    assertEquals(null, floatRange.float64LE)
    assertEquals("42.5", DataInspector.formatFloat(floatRange.float32LE))

    // 2. 2-byte range at 4..5 (-123456 LE -> C0 1D FE FF) -> 16-bit LE/BE decoded; 32-bit scoped out
    val shortRange = DataInspector.translateRange(data, 4..5)!!
    assertEquals(2, shortRange.byteCount)
    assertEquals(7616.toShort(), shortRange.int16LE)
    assertEquals((-16355).toShort(), shortRange.int16BE)
    assertEquals(49181, shortRange.uint16BE)
    assertEquals(null, shortRange.int32LE)
    assertEquals(null, shortRange.float32LE)

    // 3. Signed Int32 LE over 4..7 and Float64 LE over 8..15
    val intRange = DataInspector.translateRange(data, 4..7)!!
    assertEquals(-123456, intRange.int32LE)

    val doubleRange = DataInspector.translateRange(data, 8..15)!!
    assertEquals(-250.75, doubleRange.float64LE!!, 0.0001)
    assertNotNull(doubleRange.int64LE)

    // 4. ASCII & UTF-8 over 16..23
    val textRange = DataInspector.translateRange(data, 16..23)!!
    assertEquals(8, textRange.byteCount)
    assertEquals("LS1_E38!", textRange.asciiText)
    assertEquals("LS1_E38!", textRange.utf8Text)
  }

  @Test
  fun `ObdxProtocol ranks OBDX Pro VT first, verifies AT handshake, and parses only real UDS 0x63 memory hex payloads`() {
    val genericBt = ConnectedHardwareDevice(
      id = "bt_1",
      name = "Generic BT Headset",
      type = DeviceConnectionType.BLUETOOTH,
      addressOrPath = "11:22:33:44:55:66",
      isPhysicalLiveDevice = true,
    )
    val obdxUsb = ConnectedHardwareDevice(
      id = "usb_obdx",
      name = "FT230X Basic UART",
      type = DeviceConnectionType.USB,
      addressOrPath = "/dev/bus/usb/001/002",
      vendorId = 0x0403,
      productId = 0x6015,
      isPhysicalLiveDevice = true,
    )
    val obdxBt = ConnectedHardwareDevice(
      id = "bt_obdx",
      name = "OBDX Pro VT",
      type = DeviceConnectionType.BLUETOOTH,
      addressOrPath = "00:1D:A5:11:22:33",
      isPhysicalLiveDevice = true,
    )

    assertTrue(ObdxProtocol.isObdxProVtMatch(obdxUsb.name, obdxUsb.vendorId, obdxUsb.productId))
    assertTrue(ObdxProtocol.isObdxProVtMatch(obdxBt.name))
    assertFalse(ObdxProtocol.isObdxProVtMatch(genericBt.name))

    val ranked = listOf(genericBt, obdxBt, obdxUsb).sortedByDescending { ObdxProtocol.rankAdapterPriority(it) }
    assertEquals("usb_obdx", ranked[0].id)
    assertEquals("bt_obdx", ranked[1].id)
    assertEquals("bt_1", ranked[2].id)

    // Handshake validation & banner extraction
    assertTrue(ObdxProtocol.isValidAdapterHandshakeResponse("ELM327 v2.1\nOBDX Pro VT v3.4\n>"))
    assertFalse(ObdxProtocol.isValidAdapterHandshakeResponse("ERROR"))
    assertFalse(ObdxProtocol.isValidAdapterHandshakeResponse(""))
    assertEquals("OBDX Pro VT v3.4", ObdxProtocol.extractFirmwareBanner("ATI", "OBDX Pro VT v3.4", "OK"))

    // Valid ISO-TP multi-frame UDS 0x23 positive response (63 ...)
    val multiFrameHex = """
      7E8 10 09 63 DE AD BE EF
      7E8 21 CA FE BA BE 42
    """.trimIndent()
    val parsedOk = ObdxProtocol.parseReadMemoryHexResponse(multiFrameHex, 9)
    assertTrue("Valid UDS 0x63 ISO-TP payload must parse cleanly", parsedOk.isSuccess)
    assertArrayEquals(
      byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte(), 0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte(), 0x42.toByte()),
      parsedOk.getOrThrow()
    )

    // Must REJECT raw AT banner / NO DATA / UDS negative 7F 23 (never copy ASCII into binary!)
    assertTrue(ObdxProtocol.parseReadMemoryHexResponse("NO DATA\n>", 8).isFailure)
    assertTrue(ObdxProtocol.parseReadMemoryHexResponse("ATZ\nELM327 v1.5\n>", 8).isFailure)
    assertTrue(ObdxProtocol.parseReadMemoryHexResponse("7E8 03 7F 23 31", 8).isFailure)
    assertFalse(ObdxProtocol.hasAnyLiveWireResponse(listOf("", "   ", "<TIMEOUT>")))
  }

  @Test
  fun `ObdxProtocol and WindowsPackageExporter support VXDIAG VCX Nano USB and J2534 devices`() {
    val vcxStm32Usb = ConnectedHardwareDevice(
      id = "usb_vcx_stm32",
      name = "STM32 Virtual ComPort",
      type = DeviceConnectionType.USB,
      addressOrPath = "/dev/bus/usb/001/005",
      vendorId = 0x0483,
      productId = 0x5740,
      isPhysicalLiveDevice = true,
    )
    val vcxNamedJ2534 = ConnectedHardwareDevice(
      id = "j2534_vcx",
      name = "VXDIAG - VCX Nano GM (ALLScanner)",
      type = DeviceConnectionType.J2534_PASSTHRU,
      addressOrPath = "C:\\Windows\\SysWOW64\\VCXPT32.dll",
      dllLibraryPath = "C:\\Windows\\SysWOW64\\VCXPT32.dll",
      requires32BitBridgeWorker = true,
      isPhysicalLiveDevice = true,
    )
    val genericUsb = ConnectedHardwareDevice(
      id = "usb_generic",
      name = "USB Serial Dongle",
      type = DeviceConnectionType.USB,
      addressOrPath = "/dev/bus/usb/001/009",
      isPhysicalLiveDevice = true,
    )

    assertTrue(ObdxProtocol.isVcxNanoMatch(vcxStm32Usb.name, vcxStm32Usb.vendorId, vcxStm32Usb.productId, vcxStm32Usb.addressOrPath))
    assertFalse(ObdxProtocol.isObdxProVtMatch(vcxStm32Usb.name, vcxStm32Usb.vendorId, vcxStm32Usb.productId))
    assertTrue(ObdxProtocol.isVcxNanoMatch(vcxNamedJ2534.name))
    assertTrue(ObdxProtocol.isKnownObdAdapterName("VXDIAG VCX Nano"))
    assertFalse(ObdxProtocol.isVcxNanoMatch(genericUsb.name))

    val ranked = listOf(genericUsb, vcxNamedJ2534, vcxStm32Usb).sortedByDescending { ObdxProtocol.rankAdapterPriority(it) }
    assertEquals("usb_vcx_stm32", ranked[0].id)
    assertEquals("j2534_vcx", ranked[1].id)
    assertEquals("usb_generic", ranked[2].id)

    // VCX Nano must rank strictly higher than OBDX Pro VT on the same transport
    val obdxUsb = ConnectedHardwareDevice(
      id = "usb_obdx_cmp",
      name = "OBDX Pro VT",
      type = DeviceConnectionType.USB,
      addressOrPath = "/dev/bus/usb/001/006",
      vendorId = 0x0403,
      productId = 0x6015,
      isPhysicalLiveDevice = true,
    )
    assertTrue(
      "VCX Nano must rank as primary device above OBDX Pro VT on USB",
      ObdxProtocol.rankAdapterPriority(vcxStm32Usb) > ObdxProtocol.rankAdapterPriority(obdxUsb)
    )

    // Windows COM port normalization
    assertEquals("COM3", ObdxProtocol.normalizeWindowsComPortName("com3"))
    assertEquals("COM12", ObdxProtocol.normalizeWindowsComPortName("  12  "))
    assertEquals("COM10", ObdxProtocol.normalizeWindowsComPortName("\\\\.\\com10"))
    assertEquals(null, ObdxProtocol.normalizeWindowsComPortName(""))
    assertEquals(null, ObdxProtocol.normalizeWindowsComPortName("USB0"))
    assertEquals(null, ObdxProtocol.normalizeWindowsComPortName("COM0"))
    assertEquals(null, ObdxProtocol.normalizeWindowsComPortName("COM999"))

    assertTrue(ObdxProtocol.isValidAdapterHandshakeResponse("VXDIAG VCX Nano V1.9.4\nOK\n>"))

    val ps1 = WindowsPackageExporter.buildStandalonePowerShellArtifact("Test.bin").bytes.toString(Charsets.UTF_8)
    assertTrue(ps1.contains("VCX|VXDIAG|ALLSCANNER|STM32"))
    assertTrue(ps1.contains("PassThruSupport.04.04"))
    assertTrue(ps1.contains("ps_crash.log"))
    assertTrue(ps1.contains("\$ErrorActionPreference = \"Stop\""))
    assertTrue(ps1.contains("\$script:IsRefreshing"))
    assertTrue(ps1.contains("[bool]\$IncludeHardwareProbe = \$false"))
    assertTrue(ps1.contains("if (\$entry.Key -eq \"obdx\" -and -not \$IncludeHardwareProbe)"))
    assertTrue(ps1.contains("[Console]::Error.WriteLine(\$errText)"))
    assertFalse(ps1.contains("Write-Error \$errText"))
    assertTrue(ps1.contains("if (\$oldImg -ne \$null) { \$oldImg.Dispose() }"))

    val batLauncher = WindowsPackageExporter.buildWindowsBatLauncher()
    assertTrue(batLauncher.contains("-STA"))
    assertTrue(batLauncher.contains("pause"))
    assertTrue(batLauncher.contains("exit /b 0"))
    val launcherTitle = batLauncher.lineSequence().first { it.startsWith("title ") }
    assertFalse("Launcher title must not contain unescaped &", launcherTitle.contains("&"))

    val shortcutBat = WindowsPackageExporter.buildDesktopShortcutCreatorBat()
    assertTrue(shortcutBat.contains("HEXBIN_DIR"))
    assertTrue(shortcutBat.contains("exit /b 0"))

    val installerBat = WindowsPackageExporter.buildSingleFileWindowsInstallerBat("Test.bin")
      .bytes.toString(Charsets.UTF_8)
    val installerLines = installerBat.split("\r\n")
    val installerTitle = installerLines.first { it.startsWith("title ") }
    assertFalse("Installer title must not contain unescaped &", installerTitle.contains("&"))
    assertTrue("Installer must terminate before payload marker with exit /b 0", installerLines.contains("exit /b 0"))
    assertFalse("Installer must not rely solely on goto :eof before raw Base64", installerLines.contains("goto :eof"))
    val markerIdx = installerLines.indexOf(":: ===HEXBIN_PAYLOAD_BEGIN===")
    assertTrue("Installer must contain payload marker", markerIdx > 0)
    assertTrue("Installer launch must pass -STA", installerLines.any { it.startsWith("start \"\"") && it.contains("-STA") })
    assertTrue("Installer shortcut must pass -STA", installerBat.contains("-NoProfile -STA -ExecutionPolicy Bypass"))
    val decodedPs1 = java.util.Base64.getDecoder().decode(
      installerLines.drop(markerIdx + 1).joinToString("")
    ).toString(Charsets.UTF_8)
    assertEquals(ps1, decodedPs1)
  }

  @Test
  fun `BinaryFindReplaceEngine supports hex wildcards, ASCII, and non-overlapping replace`() {
    val payload = byteArrayOf(
      0x00, 0x00, 0x00, 0x00, // 4 zeroes -> overlapping matches for "00 00"
      0x47, 0x4D, 0x31, 0x32, // "GM12"
      0x47, 0x6D, 0x33, 0x34, // "Gm34"
      0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte()
    )

    // Overlapping hex matches: "00 00" finds offsets 0, 1, 2; non-overlapping filters to 0, 2
    val zeroMatches = BinaryFindReplaceEngine.findMatches(payload, "00 00", BinarySearchKind.HEX_PATTERN)
    assertEquals(3, zeroMatches.size)
    val repZeros = BinaryFindReplaceEngine.replaceAll(
      data = payload,
      matches = zeroMatches,
      replacementBytes = byteArrayOf(0xAA.toByte(), 0xBB.toByte()),
    )
    assertEquals(2, repZeros.replacedCount)
    assertEquals(payload.size, repZeros.updatedData.size)
    assertEquals(0xAA.toByte(), repZeros.updatedData[0])
    assertEquals(0xBB.toByte(), repZeros.updatedData[1])
    assertEquals(0xAA.toByte(), repZeros.updatedData[2])
    assertEquals(0xBB.toByte(), repZeros.updatedData[3])

    // Wildcard hex match: "47 ?? 31"
    val wildcardMatches = BinaryFindReplaceEngine.findMatches(payload, "47 ?? 31", BinarySearchKind.HEX_PATTERN)
    assertEquals(1, wildcardMatches.size)
    assertEquals(4, wildcardMatches[0].offset)

    // Case-insensitive vs exact ASCII
    val ciMatches = BinaryFindReplaceEngine.findMatches(payload, "gm", BinarySearchKind.ASCII_CASE_INSENSITIVE)
    assertEquals(2, ciMatches.size)
    val exactMatches = BinaryFindReplaceEngine.findMatches(payload, "gm", BinarySearchKind.ASCII_EXACT)
    assertEquals(0, exactMatches.size)

    // Live previews reject wildcards when disallowing wildcards for replacement
    val replaceBad = BinaryFindReplaceEngine.previewInput("4E ?? 50", BinarySearchKind.HEX_PATTERN, allowWildcards = false)
    assertFalse(replaceBad.isValid)
    val replaceOk = BinaryFindReplaceEngine.previewInput("0x4E, 0x4F, 0x50", BinarySearchKind.HEX_PATTERN, allowWildcards = false)
    assertTrue(replaceOk.isValid)
    assertEquals(3, replaceOk.byteCount)
    assertEquals("NOP", replaceOk.asciiPreview)
  }

  @Test
  fun `EcmFlashProtocol formats UDS commands, decodes NRC errors, and suggests profiles`() {
    val ls1Init = EcmFlashProtocol.buildSessionInitCommands(EcmTargetProfile.GM_LS1_P01, enableVpw4x = true)
    assertTrue(ls1Init.contains("ATSP2"))
    assertTrue(ls1Init.contains("ATSH 6C10F1"))
    assertTrue(ls1Init.contains("ATIFR0"))

    val readCmd = EcmFlashProtocol.buildReadMemoryCommand(0x00004000, 128)
    assertEquals("23140000400080", readCmd)

    val reqDlCmd = EcmFlashProtocol.buildRequestDownloadCommand(0x00004000, 0x0001C000)
    assertEquals("340044000040000001C000", reqDlCmd)

    val transferCmd = EcmFlashProtocol.buildTransferDataCommand(1, byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte()))
    assertEquals("3601DEADBEEF", transferCmd)

    val seedRes = EcmFlashProtocol.parseSecuritySeedResponse("67 01 AA BB\r\n>")
    assertTrue(seedRes.isSuccess)
    assertArrayEquals(byteArrayOf(0xAA.toByte(), 0xBB.toByte()), seedRes.getOrThrow())

    val computedKey = EcmFlashProtocol.computeStandardSeedKey(byteArrayOf(0x12, 0x34))
    assertEquals(2, computedKey.size)

    val positiveReply = EcmFlashProtocol.parseUdsServiceResponse("74 20 01 00", 0x34)
    assertTrue(positiveReply.isSuccess)

    val nrcReply = EcmFlashProtocol.parseUdsServiceResponse("7F 34 33", 0x34)
    assertTrue(nrcReply.isFailure)
    assertTrue(nrcReply.exceptionOrNull()?.message?.contains("Security Access Denied") == true)

    assertEquals(EcmTargetProfile.GM_LS1_P01, EcmFlashProtocol.suggestEcmProfile(EcuFamily.GM_DELCO_LS1_E38, 524288))
    assertEquals(EcmTargetProfile.GM_E38_E67_E92, EcmFlashProtocol.suggestEcmProfile(EcuFamily.GM_DELCO_LS1_E38, 2097152))
    assertEquals(EcmTargetProfile.BOSCH_ME7_MED17, EcmFlashProtocol.suggestEcmProfile(EcuFamily.BOSCH_EDC16, 1048576))
  }

  @Test
  fun `MapTableIndexEngine builds numbered deduplicated index, filters by index or hex, sorts, and resolves live tables`() {
    val sample = SampleBinaries.list.first { it.name == "LS1_0411_VE_Spark.bin" }
    val activeProfile = TunerProXdfEngine.populateProfile(TunerProXdfEngine.builtInProfiles.first(), sample.data)
    val projectMaps = WinOlsEngine.buildDefaultProjectMaps(activeProfile, EcuFamily.GM_DELCO_LS1_E38, sample.data, sample.data)
    val potentialMaps = WinOlsEngine.scanPotentialMaps(sample.data, sample.data)

    val indexed = MapTableIndexEngine.buildIndex(
      data = sample.data,
      activeXdfProfile = activeProfile,
      availableXdfProfiles = TunerProXdfEngine.builtInProfiles,
      projectMaps = projectMaps + projectMaps.take(1), // duplicate should be deduplicated
      potentialMaps = potentialMaps,
      includeSuiteCatalog = true,
    )

    assertTrue("Indexed list should contain multiple maps and tables", indexed.size >= 4)
    assertEquals(1, indexed.first().index)
    assertEquals("#01", indexed.first().formattedIndex)
    assertEquals(indexed.size, indexed.last().index)
    assertTrue("Should include XDF tables", indexed.any { it.sourceKind == MapTableSourceKind.XDF_TABLE })
    assertTrue("Should include WinOLS project maps", indexed.any { it.sourceKind == MapTableSourceKind.WINOLS_PROJECT })
    assertTrue("Should include deduplicated unique IDs", indexed.map { it.id }.distinct().size == indexed.size)

    // Filter by #01 and bare index number
    val byHash = MapTableIndexEngine.filterAndSort(indexed, query = "#01")
    assertTrue(byHash.any { it.index == 1 })

    val firstEntry = indexed.first()
    val byAddr = MapTableIndexEngine.filterAndSort(indexed, query = firstEntry.hexAddress)
    assertTrue(byAddr.any { it.id == firstEntry.id })

    // Sort by name
    val byName = MapTableIndexEngine.filterAndSort(indexed, sortOrder = MapTableSortOrder.NAME)
    assertTrue(byName.first().title.lowercase() <= byName.last().title.lowercase())

    // Resolve live populated table for any entry
    val (_, resolvedTable) = MapTableIndexEngine.resolvePopulatedTable(
      entry = firstEntry,
      data = sample.data,
      activeProfile = activeProfile,
      availableProfiles = TunerProXdfEngine.builtInProfiles,
    )
    assertTrue("Resolved table rows must be >= 1", resolvedTable.rows >= 1)
    assertTrue("Resolved table cols must be >= 1", resolvedTable.cols >= 1)
  }

  @Test
  fun `ObdxProtocol USB VCX Nano AT framing, init sequences, timeouts, echo filter, and FTDI stripping work accurately`() {
    // Strict single CR termination (strips \r and \n to avoid double-execution on STM32 VCP)
    assertArrayEquals("ATZ\r".toByteArray(Charsets.US_ASCII), ObdxProtocol.formatAtCommandFrame("ATZ\r\n"))
    assertArrayEquals("ATI\r".toByteArray(Charsets.US_ASCII), ObdxProtocol.formatAtCommandFrame("  ATI\n"))
    assertArrayEquals("\r".toByteArray(Charsets.US_ASCII), ObdxProtocol.formatAtCommandFrame(""))

    // Baud search order for VCX Nano vs OBDX vs generic
    assertEquals(listOf(115200, 38400, 9600, 500000), ObdxProtocol.recommendedBaudRates(isVcxNano = true, isObdx = false))
    assertEquals(listOf(115200, 500000, 38400), ObdxProtocol.recommendedBaudRates(isVcxNano = false, isObdx = true))
    assertEquals(listOf(115200, 38400, 9600), ObdxProtocol.recommendedBaudRates(isVcxNano = false, isObdx = false))

    // Timeouts allow STM32 VCP / VCX Nano resets to complete
    assertTrue(ObdxProtocol.commandTimeoutMs("ATZ", isBluetooth = false) >= 1500)
    assertTrue(ObdxProtocol.commandTimeoutMs("ATZ", isBluetooth = true) > ObdxProtocol.commandTimeoutMs("ATZ", isBluetooth = false))
    assertTrue(ObdxProtocol.commandTimeoutMs("ATSP0") >= 900)
    assertTrue(ObdxProtocol.commandTimeoutMs("04") >= 1200)

    // VCX Nano AT init omits STN-only STIX
    val vcxInit = ObdxProtocol.buildAtInitCommands(includeStix = false, spacesEnabled = true)
    assertEquals(listOf("ATZ", "ATE0", "ATL0", "ATS1", "ATI", "AT@1"), vcxInit)
    assertFalse(vcxInit.contains("STIX"))

    val obdxInit = ObdxProtocol.buildAtInitCommands(includeStix = true, spacesEnabled = false)
    assertTrue(obdxInit.contains("ATS0"))
    assertTrue(obdxInit.contains("STIX"))

    // Diagnostic init sequence keeps ATS1/ATH1/ATAT1/ATSP0 and includes AT@1 for VCX Nano
    val vcxDiagInit = ObdxProtocol.buildObdDiagnosticInitCommands(isVcxNano = true)
    assertTrue(vcxDiagInit.containsAll(listOf("ATZ", "ATE0", "ATL0", "ATS1", "ATH1", "ATAT1", "ATSP0", "ATI", "AT@1")))
    val genericDiagInit = ObdxProtocol.buildObdDiagnosticInitCommands(isVcxNano = false)
    assertFalse(genericDiagInit.contains("AT@1"))

    // Firmware banner strips AT command echoes cleanly
    val banner = ObdxProtocol.extractFirmwareBanner("ATL0", "ATS1", "ATH1", "ATAT1", "ATSP0", "ELM327 v2.1", "OK", "?", ">")
    assertEquals("ELM327 v2.1", banner)

    // EcmFlashProtocol includes ATL0 and ATAT1
    val ecmInit = EcmFlashProtocol.buildSessionInitCommands(EcmTargetProfile.AUTO_UDS, enableVpw4x = false)
    assertTrue(ecmInit.contains("ATL0"))
    assertTrue(ecmInit.contains("ATAT1"))

    // FTDI modem status header stripping (only for 0x0403, leaves STM32 VCP 0x0483 untouched)
    val ftdiPacket = ByteArray(68)
    ftdiPacket[0] = 0x31
    ftdiPacket[1] = 0x60
    ftdiPacket[2] = 'O'.code.toByte()
    ftdiPacket[3] = 'K'.code.toByte()
    // Byte 64..65 = second packet's 2-byte status header
    ftdiPacket[64] = 0x31
    ftdiPacket[65] = 0x60
    ftdiPacket[66] = '\r'.code.toByte()
    ftdiPacket[67] = '>'.code.toByte()
    val strippedFtdi = ObdxProtocol.stripFtdiModemStatus(ftdiPacket, ftdiPacket.size, vendorId = 0x0403)
    assertEquals(64, strippedFtdi.size)
    assertEquals('O'.code.toByte(), strippedFtdi[0])
    assertEquals('K'.code.toByte(), strippedFtdi[1])
    assertEquals('\r'.code.toByte(), strippedFtdi[62])
    assertEquals('>'.code.toByte(), strippedFtdi[63])
    assertEquals(0, ObdxProtocol.stripFtdiModemStatus(byteArrayOf(0x31, 0x60), 2, vendorId = 0x0403).size)

    val stm32Raw = "OK\r>".toByteArray(Charsets.US_ASCII)
    assertArrayEquals(stm32Raw, ObdxProtocol.stripFtdiModemStatus(stm32Raw, stm32Raw.size, vendorId = 0x0483))
  }

  @Test
  fun `ObdxProtocol builds exact GM Class 2 VPW init, Mode 09 info, and 2CFE4A 3701 to 3800 sweep`() {
    val init5 = ObdxProtocol.buildGmClass2VpwInitCommands()
    assertEquals(listOf("AT D", "AT AL", "AT H1", "AT S1", "AT TP 2"), init5)

    val mode09 = ObdxProtocol.buildMode09InfoSequence()
    assertEquals(listOf("AT SH 68 6A F1", "09 02", "09 04", "09 06"), mode09)

    val node98Sweep = ObdxProtocol.buildGmClass2DynamicReadRangeCommands()
    assertEquals(2 + 256, node98Sweep.size)
    assertEquals("AT SH 6C 98 F1", node98Sweep[0])
    assertEquals("20", node98Sweep[1])
    assertEquals("2CFE4A37013701", node98Sweep[2])
    assertEquals("2CFE4A37FF37FF", node98Sweep[256])
    assertEquals("2CFE4A38003800", node98Sweep[257])

    val full = ObdxProtocol.buildGmClass2VpwFullSequence()
    assertEquals(5 + 4 + 2 + 256, full.size)
    assertEquals("AT D", full.first())
    assertEquals("2CFE4A38003800", full.last())

    // Spaced AT and GM Class 2 timeouts
    assertTrue(ObdxProtocol.commandTimeoutMs("AT D") >= 1500)
    assertTrue(ObdxProtocol.commandTimeoutMs("AT TP 2") >= 1000)
    assertTrue(ObdxProtocol.commandTimeoutMs("09 02") >= 1200)
    assertTrue(ObdxProtocol.commandTimeoutMs("2CFE4A37013701") >= 1200)

    // Echo filter ignores spaced GM Class 2 init commands
    val banner = ObdxProtocol.extractFirmwareBanner("AT D", "AT AL", "AT H1", "AT S1", "AT TP 2", "OBDX Pro VT", "OK")
    assertEquals("OBDX Pro VT", banner)
  }

  @Test
  fun `EcmFlashProtocol handles literal percent characters without FormatFlagsConversionMismatchException`() {
    val unparsed = EcmFlashProtocol.parseUdsServiceResponse("ERR 85% conf %c", 0x36)
    assertTrue(unparsed.isFailure)
    assertTrue(unparsed.exceptionOrNull()!!.message!!.contains("85% conf %c"))
  }
}

