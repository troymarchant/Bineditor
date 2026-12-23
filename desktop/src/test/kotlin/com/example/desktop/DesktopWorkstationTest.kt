package com.example.desktop

import com.example.desktop.hardware.WindowsHardwareBridge
import com.example.model.ConnectedHardwareDevice
import com.example.model.DeviceConnectionType
import com.example.model.MacroStep
import com.example.model.SampleBinaries
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DesktopWorkstationTest {

  @Test
  fun `WindowsHardwareBridge filters J2534 COM and Bluetooth adapters accurately`() {
    val adapters = listOf(
      ConnectedHardwareDevice(
        id = "j2534_tactrix",
        name = "Tactrix OpenPort 2.0",
        type = DeviceConnectionType.J2534_PASSTHRU,
        addressOrPath = "C:\\Windows\\SysWOW64\\op20pt32.dll",
        protocol = "ISO15765 / CAN",
        isPhysicalLiveDevice = true,
        requires32BitBridgeWorker = true,
      ),
      ConnectedHardwareDevice(
        id = "com_obdx",
        name = "OBDX Pro VT",
        type = DeviceConnectionType.COM_SERIAL,
        addressOrPath = "COM3",
        protocol = "CAN / VPW 4x",
        isPhysicalLiveDevice = true,
      ),
      ConnectedHardwareDevice(
        id = "bt_elm",
        name = "OBDLink LX SPP",
        type = DeviceConnectionType.BLUETOOTH,
        addressOrPath = "00:1D:A5:68:98:8B",
        protocol = "Bluetooth SPP ELM327",
        isPhysicalLiveDevice = true,
      ),
    )

    val j2534Only = WindowsHardwareBridge.filterDevices(adapters, "Tactrix", DeviceConnectionType.J2534_PASSTHRU)
    assertEquals(1, j2534Only.size)
    assertTrue(j2534Only.first().requires32BitBridgeWorker)

    val btSearch = WindowsHardwareBridge.filterDevices(adapters, "SPP", DeviceConnectionType.BLUETOOTH)
    assertEquals(1, btSearch.size)

    val comSearch = WindowsHardwareBridge.filterDevices(adapters, "COM3", null)
    assertEquals(1, comSearch.size)

    val vcxNano = ConnectedHardwareDevice(
      id = "j2534_x86_vcx",
      name = "VXDIAG VCX Nano (ALLScanner)",
      type = DeviceConnectionType.J2534_PASSTHRU,
      addressOrPath = "C:\\Windows\\SysWOW64\\VCXPT32.dll",
      protocol = "VXDIAG VCX Nano • ISO15765 / CAN / J1850VPW (32-bit IPC Worker)",
      dllLibraryPath = "C:\\Windows\\SysWOW64\\VCXPT32.dll",
      requires32BitBridgeWorker = true,
      supportsVpw4x = true,
      isPhysicalLiveDevice = true,
    )
    val vcxFiltered = WindowsHardwareBridge.filterDevices(adapters + vcxNano, "VCX Nano", DeviceConnectionType.J2534_PASSTHRU)
    assertEquals(1, vcxFiltered.size)
    assertTrue(vcxFiltered.first().supportsVpw4x)
    val probeMissingDll = WindowsHardwareBridge.probeJ2534DllSession(vcxNano)
    assertTrue("Missing VCXPT32.dll on non-Windows/uninstalled host must fail cleanly", probeMissingDll.isFailure)
  }

  @Test
  fun `DesktopWorkstationController supports edits undo redo snapshots macros and checksum repair`() {
    val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val controller = DesktopWorkstationController(scope = testScope)
      val initialState = controller.state.value
      assertTrue("Desktop must load initial binary sample", initialState.data.isNotEmpty())
      assertFalse("Desktop default filename must not carry simulation markers", initialState.fileName.contains("Sim", ignoreCase = true))
      assertTrue("Desktop must index supported parameters", initialState.indexedParameters.isNotEmpty())

      // Select Bosch EDC16 reference so ChecksumManager validates Bosch blocks
      val bosch = SampleBinaries.list.first { it.name == "Bosch_EDC16_MED17_Ref.bin" }
      controller.loadSample(bosch)
      assertTrue(controller.state.value.checksumReport?.allValid == true)

      // Macro recording + byte update + save + replay
      controller.startMacroRecording()
      val origByte = controller.state.value.data[0x0134]
      val editedByte = ((origByte.toInt() and 0xFF) xor 0x2A).toByte()
      controller.updateByte(0x0134, editedByte)
      assertEquals(editedByte, controller.state.value.data[0x0134])
      assertTrue(controller.state.value.canUndo)

      controller.stopAndSaveMacroRecording("Desktop Test Trim")
      assertFalse(controller.state.value.isRecordingMacro)
      assertTrue(controller.state.value.savedMacroScripts.any {
        it.name == "Desktop Test Trim" && it.steps.any { step -> step is MacroStep.WriteBytes }
      })

      // Tamper broke checksum -> repairAllChecksums fixes it
      assertFalse(controller.state.value.checksumReport?.allValid ?: true)
      controller.createSnapshot("Before Checksum Fix")
      val snapId = controller.state.value.snapshots.first().id

      controller.repairAllChecksums()
      assertTrue("Checksums must be valid after repairAllChecksums", controller.state.value.checksumReport?.allValid == true)

      // Undo and restore snapshot verification
      controller.undo()
      assertTrue(controller.state.value.canRedo)
      controller.restoreSnapshot(snapId)
      assertEquals(editedByte, controller.state.value.data[0x0134])

      // Open and save temporary .bin file on JVM filesystem
      val tempFile = File.createTempFile("hexbin_desktop_test", ".bin")
      try {
        assertTrue(controller.saveToFile(tempFile))
        assertFalse(controller.state.value.isModified)
        assertNotNull(controller.state.value.filePath)
      } finally {
        tempFile.delete()
      }
    } finally {
      testScope.cancel()
    }
  }

  @Test
  fun `DesktopWorkstationController enforces live hardware for OBD reads and opens separate fullscreen window per tab`() = runBlocking {
    val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val controller = DesktopWorkstationController(scope = testScope)
      assertFalse(controller.state.value.isScanningObd)

      // 1. Live-only enforcement: rejecting offline/disconnected OBD adapter without bench fallback
      val offlineAdapter = ConnectedHardwareDevice(
        id = "offline_com",
        name = "Disconnected COM3",
        type = DeviceConnectionType.COM_SERIAL,
        addressOrPath = "COM3",
        isPhysicalLiveDevice = false,
      )
      val offlineObd = WindowsHardwareBridge.readAllObdFaults(offlineAdapter)
      assertTrue("Non-live adapter must return error instead of simulated faults", offlineObd.isError)
      assertTrue(offlineObd.faults.isEmpty())

      var readErrorSeen = false
      WindowsHardwareBridge.readBinaryStream(offlineAdapter, totalBytes = 64, startAddress = 0).collect { (prog, bytes) ->
        if (prog.isError && bytes == null) readErrorSeen = true
      }
      assertTrue("Offline ECU read must emit error without simulated bytes", readErrorSeen)

      controller.readAllObdFaults()
      assertNull("Controller must not populate obdReadResult when no physical adapter is connected", controller.state.value.obdReadResult)

      // 2. Clicking any tab opens its own dedicated fullscreen window and closes cleanly
      assertTrue(controller.state.value.openTabWindows.isEmpty())
      DesktopCenterTab.entries.forEach { tab ->
        controller.openTabWindow(tab)
        assertEquals(tab, controller.state.value.centerTab)
        assertTrue("${tab.name} must be tracked in openTabWindows", tab in controller.state.value.openTabWindows)
      }
      assertEquals(DesktopCenterTab.entries.size, controller.state.value.openTabWindows.size)

      controller.closeTabWindow(DesktopCenterTab.HEX_GRID)
      assertFalse(DesktopCenterTab.HEX_GRID in controller.state.value.openTabWindows)
      assertTrue(DesktopCenterTab.OVERVIEW in controller.state.value.openTabWindows)
    } finally {
      testScope.cancel()
    }
  }

  @Test
  fun `DesktopWorkstationController creates new bin extracts strings highlights range and exports universal formats`() {
    val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val controller = DesktopWorkstationController(scope = testScope)
      controller.createNewBinary("win11_probe", 256, 0x00)
      assertEquals("win11_probe.bin", controller.state.value.fileName)
      assertEquals(256, controller.state.value.data.size)

      // Inject printable ASCII tag and verify StructureDetector extracts it and selectByteRange highlights it
      val tag = "WIN11_ECU_V9".toByteArray(Charsets.US_ASCII)
      tag.forEachIndexed { idx, b -> controller.updateByte(0x0020 + idx, b) }

      val extracted = controller.state.value.extractedStrings.find { it.text.contains("WIN11_ECU_V9") }
      assertNotNull("Desktop controller must extract ASCII strings after edits", extracted)

      controller.selectByteRange(extracted!!.offset, extracted.length)
      assertEquals(extracted.offset, controller.state.value.selectedOffset)
      assertEquals(extracted.offset until (extracted.offset + extracted.length), controller.state.value.highlightedRange)

      val desktopTranslation = com.example.model.DataInspector.translateRange(
        data = controller.state.value.data,
        range = controller.state.value.highlightedRange,
        fallbackOffset = controller.state.value.selectedOffset
      )
      assertNotNull(desktopTranslation)
      assertEquals("WIN11_ECU_V9", desktopTranslation!!.asciiText)
      assertNotNull(desktopTranslation.int16LE)
      assertNotNull(desktopTranslation.int32LE)
      assertNotNull(desktopTranslation.float32LE)

      val ihex = controller.exportUniversalFormat(com.example.model.SaveFormat.INTEL_HEX)
      assertEquals("win11_probe.hex", ihex.suggestedFileName)
      assertTrue(ihex.textPreview.startsWith(":"))

      val json = controller.exportUniversalFormat(com.example.model.SaveFormat.HUMAN_JSON)
      assertEquals("win11_probe.json", json.suggestedFileName)
      assertTrue(json.textPreview.contains("\"fileName\": \"win11_probe.bin\""))

      // Live-only auto-connect check: must not fabricate OBDX Pro VT connection when offline
      runBlocking {
        val autoRes = WindowsHardwareBridge.findAndAutoConnectObdxProVt()
        assertFalse("Windows bridge must not fake live OBDX Pro VT connection when absent", autoRes.isLiveConnected)
        assertTrue(autoRes.isError)
        assertNull(autoRes.connectedDevice)

        controller.findAndAutoConnectObdxProVt()?.join()
        assertFalse(controller.state.value.obdxVerifiedConnected)

        controller.scanObdxDiagnostics()?.join()
        assertFalse(controller.state.value.obdxVerifiedConnected)
        assertTrue(controller.state.value.obdReadResult?.isError == true)
        assertTrue(controller.state.value.obdReadResult?.faults?.isEmpty() == true)

        // Manual Windows COM port validation & safe close behavior
        val invalidComRes = WindowsHardwareBridge.openComPortSession("NOT_A_PORT", 115200)
        assertTrue(invalidComRes.isFailure)
        assertTrue(invalidComRes.exceptionOrNull()?.message?.contains("Invalid Windows COM port") == true)

        val nonWinComRes = WindowsHardwareBridge.openComPortSession("com3", 115200)
        assertTrue("Non-Windows host must not fabricate an open COM port", nonWinComRes.isFailure)

        controller.openWindowsComPort("COM3", 115200)?.join()
        assertNull(controller.state.value.activeComPortName)
        assertTrue(controller.state.value.lastComAtResponse.isNotBlank())

        controller.closeWindowsComPort()
        assertNull(controller.state.value.activeComPortName)
        assertNull(controller.state.value.activeComPortBaud)
      }
    } finally {
      testScope.cancel()
    }
  }

  @Test
  fun `DesktopWorkstationController supports Hex and ASCII Find and Replace with Undo`() {
    val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val controller = DesktopWorkstationController(scope = testScope)
      controller.createNewBinary("desktop_find_replace.bin", 32, 0x00)
      val vin = "VIN_1234_TAG_1234".toByteArray(Charsets.US_ASCII)
      vin.forEachIndexed { idx, b -> controller.updateByte(idx, b) }

      val hexMatches = controller.findInBinary("31 32 ?? 34", com.example.model.BinarySearchKind.HEX_PATTERN)
      assertEquals(2, hexMatches.size)
      assertEquals(4, controller.state.value.selectedOffset)

      controller.replaceInBinary(
        searchQuery = "31 32 ?? 34",
        replaceQuery = "9876",
        searchKind = com.example.model.BinarySearchKind.HEX_PATTERN,
        replaceIsHex = false,
        replaceAll = true,
      )
      val afterReplace = controller.state.value.data.copyOfRange(0, vin.size).toString(Charsets.US_ASCII)
      assertEquals("VIN_9876_TAG_9876", afterReplace)

      controller.undo()
      val afterUndo = controller.state.value.data.copyOfRange(0, vin.size).toString(Charsets.US_ASCII)
      assertEquals("VIN_1234_TAG_1234", afterUndo)
    } finally {
      testScope.cancel()
    }
  }
}
