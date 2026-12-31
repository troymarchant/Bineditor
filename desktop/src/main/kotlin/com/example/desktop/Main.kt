package com.example.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.key
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.desktop.storage.WindowsWorkspaceStorage
import com.example.desktop.ui.Desktop3DPopoutContent
import com.example.desktop.ui.DesktopBatchMacroDialog
import com.example.desktop.ui.DesktopCalibrationTablePane
import com.example.desktop.ui.DesktopColors
import com.example.desktop.ui.DesktopHardwareDialog
import com.example.desktop.ui.DesktopHexDiffPane
import com.example.desktop.ui.DesktopHorizontalScrollRow
import com.example.desktop.ui.DesktopLeftExplorerPane
import com.example.desktop.ui.DesktopObdDiagnosticsPane
import com.example.desktop.ui.DesktopOverviewCenterPane
import com.example.desktop.ui.DesktopRightInspectorPane
import com.example.desktop.ui.DesktopVerticalScrollColumn
import com.example.desktop.ui.DesktopWinOlsCurvePane
import com.example.desktop.ui.DesktopWorkstationTheme
import com.example.model.BatchInputFile
import com.example.model.MapTableIndexEngine
import com.example.model.SampleBinaries
import com.example.model.SaveFormat
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetDropEvent
import java.io.File
import java.util.Locale
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.filechooser.FileNameExtensionFilter

private fun reportWindowsCrash(threadName: String, throwable: Throwable) {
  val msg = buildString {
    appendLine("HexBin Windows Crash Report")
    appendLine("Thread: $threadName")
    appendLine("Error: ${throwable.javaClass.name}: ${throwable.message}")
    appendLine()
    appendLine(throwable.stackTraceToString())
  }
  val logPath = runCatching {
    val base = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }
      ?: System.getProperty("user.home").orEmpty()
    val dir = File(base, "HexBin").apply { mkdirs() }
    val file = File(dir, "crash.log")
    file.writeText(msg)
    file.absolutePath
  }.getOrNull()
  System.err.println(msg)
  runCatching {
    JOptionPane.showMessageDialog(
      null,
      "HexBin encountered an unexpected error:\n${throwable.javaClass.simpleName}: ${throwable.message}\n\n" +
        (if (logPath != null) "Crash log saved to:\n$logPath" else "See console stderr for details."),
      "HexBin Windows Startup Error",
      JOptionPane.ERROR_MESSAGE
    )
  }
}

private fun installWindowsCrashHandler() {
  Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
    reportWindowsCrash(thread.name, throwable)
  }
}

fun main(args: Array<String>) {
  installWindowsCrashHandler()
  try {
    application {
  val controller = remember { DesktopWorkstationController() }
  val state by controller.state.collectAsState()

  LaunchedEffect(args) {
    args.firstOrNull()?.let { path ->
      val f = File(path)
      if (f.exists() && f.isFile) {
        controller.openFile(f)
      }
    }
  }

  var showBatchModal by remember { mutableStateOf(false) }
  var showHardwareModal by remember { mutableStateOf(false) }
  var showNewBinaryModal by remember { mutableStateOf(false) }

  fun openSingleFileChooser() {
    val chooser = JFileChooser().apply {
      dialogTitle = "Open ECU Binary / XDF / WinOLS MapPack"
      fileFilter = FileNameExtensionFilter("Calibration Files (*.bin, *.hpt, *.ori, *.xdf, *.kp, *.csv)", "bin", "hpt", "ori", "xdf", "kp", "csv")
    }
    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
      chooser.selectedFile?.let { controller.openFile(it) }
    }
  }

  fun saveAsFileChooser() {
    val chooser = JFileChooser().apply {
      dialogTitle = "Save Binary As..."
      selectedFile = File(state.fileName)
    }
    if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
      chooser.selectedFile?.let { controller.saveToFile(it) }
    }
  }

  fun exportUniversalChooser(format: SaveFormat) {
    val exported = controller.exportUniversalFormat(format)
    val chooser = JFileChooser().apply {
      dialogTitle = "Export as ${format.displayName}"
      selectedFile = File(exported.suggestedFileName)
    }
    if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
      runCatching {
        chooser.selectedFile?.writeBytes(exported.byteData)
        controller.setStatus("Exported ${format.displayName} to ${chooser.selectedFile.absolutePath}")
      }.onFailure { err ->
        controller.setStatus("Export failed: ${err.message}")
      }
    }
  }

  fun openMultipleBatchChooser(onPicked: (List<BatchInputFile>) -> Unit) {
    val chooser = JFileChooser().apply {
      dialogTitle = "Select Multiple .BIN Files for Batch Checksum Repair"
      isMultiSelectionEnabled = true
    }
    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
      val files = chooser.selectedFiles.mapIndexed { idx, file ->
        BatchInputFile(id = "win_${System.currentTimeMillis()}_$idx", fileName = file.name, data = file.readBytes())
      }
      onPicked(files)
    }
  }

  fun exportZipChooser(bytes: ByteArray) {
    val chooser = JFileChooser().apply {
      dialogTitle = "Save Batch Repaired ZIP Archive"
      selectedFile = File("hexbin_batch_repaired.zip")
    }
    if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
      chooser.selectedFile?.writeBytes(bytes)
      controller.setStatus("Exported Batch ZIP (${bytes.size} B) to ${chooser.selectedFile.absolutePath}")
    }
  }

  val initialPrefs = remember { WindowsWorkspaceStorage.loadPreferences() }
  val mainWindowState = rememberWindowState(
    width = initialPrefs.windowWidthDp.dp,
    height = initialPrefs.windowHeightDp.dp,
  )

  fun exitAndSaveWorkspace() {
    controller.saveWindowDimensions(
      mainWindowState.size.width.value.toInt(),
      mainWindowState.size.height.value.toInt(),
    )
    exitApplication()
  }

  Window(
    onCloseRequest = ::exitAndSaveWorkspace,
    state = mainWindowState,
    title = "HexBin v42.0 Windows 10/11 Workstation — ${state.fileName}${if (state.isModified) "*" else ""}",
    onPreviewKeyEvent = { event ->
      if (event.type != KeyEventType.KeyDown) return@Window false
      val ctrl = event.isCtrlPressed
      val shift = event.isShiftPressed
      when {
        ctrl && event.key == Key.N -> { showNewBinaryModal = true; true }
        ctrl && event.key == Key.O -> { openSingleFileChooser(); true }
        ctrl && event.key == Key.S -> { if (!controller.saveToFile()) saveAsFileChooser(); true }
        ctrl && shift && event.key == Key.Z -> { controller.redo(); true }
        ctrl && event.key == Key.Z -> { controller.undo(); true }
        ctrl && event.key == Key.K -> { controller.repairAllChecksums(); true }
        ctrl && shift && event.key == Key.D -> { controller.jumpToNextDiff(); true }
        ctrl && event.key == Key.D -> { showHardwareModal = true; true }
        !ctrl && event.key == Key.M -> { controller.adjustWinOlsColumns(-1); true }
        !ctrl && event.key == Key.W -> { controller.adjustWinOlsColumns(1); true }
        !ctrl && event.key == Key.DirectionLeft -> { controller.selectOffset(state.selectedOffset - 1); true }
        !ctrl && event.key == Key.DirectionRight -> { controller.selectOffset(state.selectedOffset + 1); true }
        !ctrl && event.key == Key.DirectionUp -> { controller.selectOffset(state.selectedOffset - 16); true }
        !ctrl && event.key == Key.DirectionDown -> { controller.selectOffset(state.selectedOffset + 16); true }
        else -> false
      }
    }
  ) {
    // Enable Drag-and-Drop .BIN / .XDF / .KP / .CSV directly onto Windows frame
    LaunchedEffect(window) {
      window.dropTarget = object : DropTarget() {
        @Synchronized
        override fun drop(evt: DropTargetDropEvent) {
          runCatching {
            evt.acceptDrop(DnDConstants.ACTION_COPY)
            val files = evt.transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
            files?.filterIsInstance<File>()?.firstOrNull()?.let { controller.openFile(it) }
          }
        }
      }
    }

    MenuBar {
      Menu("File") {
        Item("New Empty .BIN... (Ctrl+N)", onClick = { showNewBinaryModal = true })
        Item("Open Binary / XDF / MapPack... (Ctrl+O)", onClick = { openSingleFileChooser() })
        Item("Save (Ctrl+S)", onClick = { if (!controller.saveToFile()) saveAsFileChooser() })
        Item("Save As...", onClick = { saveAsFileChooser() })
        if (state.recentFiles.isNotEmpty()) {
          Menu("Recent Files") {
            state.recentFiles.forEach { recentPath ->
              val f = File(recentPath)
              Item(f.name, onClick = { if (f.exists()) controller.openFile(f) })
            }
          }
        }
        Menu("Export As") {
          listOf(
            SaveFormat.INTEL_HEX,
            SaveFormat.MOTOROLA_SREC,
            SaveFormat.HUMAN_JSON,
            SaveFormat.CSV_MATRIX,
            SaveFormat.C_ARRAY,
            SaveFormat.TEXT_HEX_DUMP,
          ).forEach { fmt ->
            Item(fmt.displayName, onClick = { exportUniversalChooser(fmt) })
          }
        }
        Separator()
        SampleBinaries.list.forEach { sample ->
          Item("Load Reference: ${sample.name}", onClick = { controller.loadSample(sample) })
        }
        Separator()
        Item("Exit", onClick = ::exitAndSaveWorkspace)
      }
      Menu("Edit") {
        Item("Undo (Ctrl+Z)", enabled = state.canUndo, onClick = { controller.undo() })
        Item("Redo (Ctrl+Shift+Z)", enabled = state.canRedo, onClick = { controller.redo() })
        Item("Snapshot Current Revision", onClick = { controller.createSnapshot("Manual Revision") })
      }
      Menu("Calibrate & WinOLS") {
        Item("Identify All Potential Maps", onClick = { controller.scanPotentialMaps() })
        Item("Load & Index All Parameters", onClick = { controller.indexAllSupportedParameters() })
        Item("Repair All ECU Checksums (Ctrl+K)", onClick = { controller.repairAllChecksums() })
        Item("Next Baseline Difference (Ctrl+Shift+D)", onClick = { controller.jumpToNextDiff() })
      }
      Menu("Batch & Hardware") {
        Item("Batch Checksum & Macro Utility...", onClick = { showBatchModal = true })
        Item("Read / Write ECM (J2534 / COM / Bluetooth)...", onClick = { showHardwareModal = true })
      }
      Menu("View & Windows") {
        DesktopCenterTab.entries.forEach { tab ->
          Item("Open Fullscreen: ${tab.label}", onClick = { controller.openTabWindow(tab) })
        }
        Separator()
        Item("Close All Fullscreen Tab Windows", enabled = state.openTabWindows.isNotEmpty(), onClick = {
          state.openTabWindows.toList().forEach { controller.closeTabWindow(it) }
        })
        Item("Close All Floating Map Windows", enabled = state.openMapTableWindows.isNotEmpty(), onClick = {
          state.openMapTableWindows.toList().forEach { controller.closeMapTableWindow(it.id) }
        })
        Separator()
        Item("Pop-Out First Indexed Map/Table Window", enabled = state.indexedMapsAndTables.isNotEmpty(), onClick = {
          state.indexedMapsAndTables.firstOrNull()?.let { controller.openMapTableWindow(it) }
        })
        Item("Pop-Out Live 3D Surface Window", onClick = { controller.setPopout3DOpen(true) })
        Item("Pop-Out Dependency Flowchart", onClick = { controller.setPopoutFlowchartOpen(true) })
        Item(if (state.isDarkTheme) "Switch to Daylight Theme" else "Switch to Cyber Dark Theme", onClick = { controller.toggleDarkTheme() })
      }
    }

    DesktopWorkstationTheme(darkTheme = state.isDarkTheme) {
      Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          // Top Action Strip with Visible Horizontal Scrollbar
          DesktopHorizontalScrollRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(DesktopColors.CyberCyan)
                .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
              Text("HEXBIN v30.0 WIN64", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 11.sp)
            }
            OutlinedButton(onClick = { showNewBinaryModal = true }) { Text("New .BIN", fontSize = 11.sp) }
            OutlinedButton(onClick = { openSingleFileChooser() }) { Text("Open", fontSize = 11.sp) }
            OutlinedButton(onClick = { if (!controller.saveToFile()) saveAsFileChooser() }) { Text("Save", fontSize = 11.sp) }
            OutlinedButton(onClick = { controller.undo() }, enabled = state.canUndo) { Text("Undo", fontSize = 11.sp) }
            OutlinedButton(onClick = { controller.repairAllChecksums() }) { Text("Fix Checksums", fontSize = 11.sp, color = DesktopColors.NeonEmerald) }
            OutlinedButton(onClick = { showBatchModal = true }) { Text("Batch & Macros", fontSize = 11.sp, color = DesktopColors.NeonPurple) }
            Button(
              onClick = { showHardwareModal = true },
              colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.CyberCyan, contentColor = Color.Black),
            ) { Text("ECM Read", fontSize = 11.sp, fontWeight = FontWeight.Black) }
            OutlinedButton(onClick = { showHardwareModal = true }) { Text("Read/Write ECM", fontSize = 11.sp, color = DesktopColors.NeonAmber) }
            OutlinedButton(onClick = { controller.toggleDarkTheme() }) {
              Text(if (state.isDarkTheme) "Light Theme" else "Dark Theme", fontSize = 11.sp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            DesktopCenterTab.entries.forEach { tab ->
              val isWindowOpen = tab in state.openTabWindows
              val labelText = buildString {
                append(tab.label)
                if (tab == DesktopCenterTab.OBD_DIAGNOSTICS && (state.obdReadResult?.faults?.isNotEmpty() == true)) {
                  append(" (${state.obdReadResult?.faults?.size})")
                }
                if (isWindowOpen) append(" [FS]")
              }
              FilterChip(
                selected = state.centerTab == tab || isWindowOpen,
                onClick = { controller.openTabWindow(tab) },
                label = { Text(labelText, fontSize = 11.sp) }
              )
            }
          }

          // Three-Column Workstation Grid
          Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DesktopLeftExplorerPane(
              state = state,
              onSelectParameter = { offset, mapId ->
                if (mapId != null) controller.selectWinOlsMap(mapId) else controller.selectOffset(offset)
              },
              onOpenMapTableWindow = { entry -> controller.openMapTableWindow(entry) },
              onScanPotentialMaps = { controller.scanPotentialMaps() },
              onIndexAllParams = { controller.indexAllSupportedParameters() },
              modifier = Modifier.width(340.dp)
            )

            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surface,
              border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.weight(1f).fillMaxHeight()
            ) {
              DesktopCenterTabContent(
                tab = state.centerTab,
                state = state,
                controller = controller,
                onOpenBatchModal = { showBatchModal = true },
                onOpenHardwareModal = { showHardwareModal = true }
              )
            }

            DesktopRightInspectorPane(
              state = state,
              onPopout3D = { controller.setPopout3DOpen(true) },
              onPopoutFlowchart = { controller.setPopoutFlowchartOpen(true) },
              onSelectRangeLength = { len ->
                val anchor = state.highlightedRange?.first ?: state.selectedOffset
                controller.selectByteRange(anchor, len)
              },
              onCopyNotice = { msg -> controller.setStatus(msg) },
              modifier = Modifier.width(340.dp)
            )
          }

          // Status Bar Footer
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.surface)
              .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(state.statusMessage, fontSize = 11.sp, color = DesktopColors.CyberCyan)
            Text(
              text = "Cursor: 0x%04X | CRC32: 0x${state.checksumReport?.crc32Hex ?: "--------"} | Params: ${state.indexedParameters.size}".format(Locale.US, state.selectedOffset),
              fontSize = 11.sp,
              fontFamily = FontFamily.Monospace,
              color = DesktopColors.NeonEmerald
            )
          }
        }
      }

      if (showBatchModal) {
        DesktopBatchMacroDialog(
          state = state,
          onPickMultipleFiles = ::openMultipleBatchChooser,
          onExportBatchZip = ::exportZipChooser,
          onStartRecord = { controller.startMacroRecording() },
          onStopSaveRecord = { controller.stopAndSaveMacroRecording(it) },
          onRunMacro = { controller.runMacroOnCurrent(it) },
          onDismiss = { showBatchModal = false }
        )
      }

      if (showHardwareModal) {
        DesktopHardwareDialog(
          state = state,
          onSelectDevice = { controller.selectHardwareDevice(it) },
          onSelectEcmProfile = { controller.selectEcmProfile(it) },
          onAutoConnectObdx = { controller.findAndAutoConnectObdxProVt() },
          onOpenComPort = { port, baud -> controller.openWindowsComPort(port, baud) },
          onCloseComPort = { controller.closeWindowsComPort() },
          onSendComAtCommand = { cmd -> controller.sendComAtCommand(cmd) },
          onRefreshAll = { controller.refreshHardwareDevices() },
          onScanBluetooth = { controller.startBluetoothDiscoveryScan() },
          onReadFromDevice = { profile, startAddr, totalBytes ->
            controller.setEcmRange(startAddr, totalBytes)
            controller.readFromSelectedHardware(profile, startAddr, totalBytes)
          },
          onRepairChecksums = { controller.repairAllChecksums() },
          onConfirmFlash = { profile, startAddr ->
            controller.flashToSelectedHardware(profile, startAddr)
          },
          onDismiss = { showHardwareModal = false }
        )
      }

      if (showNewBinaryModal) {
        DesktopNewBinaryDialog(
          onCreate = { name, sizeBytes, fillByte ->
            controller.createNewBinary(name, sizeBytes, fillByte)
            controller.setCenterTab(DesktopCenterTab.HEX_GRID)
            showNewBinaryModal = false
          },
          onDismiss = { showNewBinaryModal = false }
        )
      }
    }
  }

  if (state.isPopout3DOpen) {
    Window(
      onCloseRequest = { controller.setPopout3DOpen(false) },
      state = rememberWindowState(width = 860.dp, height = 680.dp),
      title = "HexBin 3D Calibration Surface — ${state.fileName}"
    ) {
      DesktopWorkstationTheme(darkTheme = state.isDarkTheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          Desktop3DPopoutContent(
            state = state,
            onUpdateCellByte = { off, b -> controller.updateByte(off, b) },
            onSelectCell = { r, c ->
              controller.setTableSelection(com.example.model.TableSelectionRange(r, c, r, c))
            }
          )
        }
      }
    }
  }

  if (state.isPopoutFlowchartOpen) {
    Window(
      onCloseRequest = { controller.setPopoutFlowchartOpen(false) },
      state = rememberWindowState(width = 820.dp, height = 560.dp),
      title = "HexBin v30.0 Parameter Dependency Flowchart — ${state.fileName}"
    ) {
      DesktopWorkstationTheme(darkTheme = state.isDarkTheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          DesktopVerticalScrollColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text("Multi-Monitor Parameter Dependency Graph", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = DesktopColors.CyberCyan)
            listOf(
              Triple("RPM/MAP Axis (0x00D0)", "Main VE (0x0040)", "Volumetric efficiency airmass lookup"),
              Triple("Main VE (0x0040)", "Target AFR / Lambda (0x0110)", "Stoichiometric & Power Enrichment demand"),
              Triple("Boost Target (0x0430)", "High-Octane Spark (0x01A0)", "Load timing retard / knock margin"),
              Triple("EGT Temp (0x0384)", "Target AFR / Lambda (0x0110)", "Component thermal protection enrichment"),
              Triple("High-Octane Spark (0x01A0)", "Delivered Torque (0x0470)", "MBT torque model & shift pressure"),
            ).forEach { (src, dst, desc) ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant)
                  .clickable {
                    controller.selectOffset(src.substringAfter("0x").substringBefore(")").toIntOrNull(16) ?: 0)
                  }
                  .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text("$src  ->  $dst", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = DesktopColors.CyberCyan)
                Text(desc, fontSize = 11.sp, color = DesktopColors.NeonEmerald)
              }
            }
          }
        }
      }
    }
  }

  // Separate Fullscreen Window for Every Tab Clicked
  state.openTabWindows.forEach { tab ->
    key(tab) {
      val tabWindowState = rememberWindowState(placement = WindowPlacement.Fullscreen)
      Window(
        onCloseRequest = { controller.closeTabWindow(tab) },
        state = tabWindowState,
        title = "HexBin v30.0 Fullscreen — ${tab.label} (${state.fileName})",
        onPreviewKeyEvent = { event ->
          if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
            controller.closeTabWindow(tab)
            true
          } else {
            false
          }
        }
      ) {
        DesktopWorkstationTheme(darkTheme = state.isDarkTheme) {
          Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .background(MaterialTheme.colorScheme.surface)
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .background(DesktopColors.CyberCyan)
                      .padding(horizontal = 8.dp, vertical = 4.dp)
                  ) {
                    Text("FULLSCREEN TAB", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 11.sp)
                  }
                  Text(
                    text = "${tab.label} — ${state.fileName}${if (state.isModified) "*" else ""}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = DesktopColors.CyberCyan
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    text = "Cursor: 0x%04X | CRC32: 0x${state.checksumReport?.crc32Hex ?: "--------"}".format(Locale.US, state.selectedOffset),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = DesktopColors.NeonEmerald
                  )
                  OutlinedButton(onClick = { controller.toggleDarkTheme() }) {
                    Text(if (state.isDarkTheme) "Light Theme" else "Dark Theme", fontSize = 11.sp)
                  }
                  Button(
                    onClick = { controller.closeTabWindow(tab) },
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonAmber, contentColor = Color.Black)
                  ) {
                    Text("Close Fullscreen (Esc)", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                  }
                }
              }

              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.weight(1f).fillMaxWidth()
              ) {
                DesktopCenterTabContent(
                  tab = tab,
                  state = state,
                  controller = controller,
                  onOpenBatchModal = { showBatchModal = true },
                  onOpenHardwareModal = { showHardwareModal = true }
                )
              }
            }
          }
        }
      }
    }
  }

  // Separate Always-On-Top Floating Window for Each Opened Map/Table from the Indexed List
  state.openMapTableWindows.forEach { entry ->
    key(entry.id) {
      val mapWinState = rememberWindowState(width = 760.dp, height = 560.dp)
      val (_, populatedTable) = remember(entry.id, state.data, state.activeXdfProfile, state.availableXdfProfiles) {
        MapTableIndexEngine.resolvePopulatedTable(
          entry = entry,
          data = state.data,
          activeProfile = state.activeXdfProfile,
          availableProfiles = state.availableXdfProfiles,
        )
      }
      Window(
        onCloseRequest = { controller.closeMapTableWindow(entry.id) },
        state = mapWinState,
        alwaysOnTop = true,
        title = "${entry.formattedIndex} ${entry.title} (${entry.hexAddress} • ${entry.dimensionsLabel}) — HexBin v30.0",
        onPreviewKeyEvent = { event ->
          if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
            controller.closeMapTableWindow(entry.id)
            true
          } else {
            false
          }
        }
      ) {
        DesktopWorkstationTheme(darkTheme = state.isDarkTheme) {
          Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .background(MaterialTheme.colorScheme.surface)
                  .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.weight(1f)
                ) {
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .background(DesktopColors.CyberCyan)
                      .padding(horizontal = 8.dp, vertical = 4.dp)
                  ) {
                    Text(entry.formattedIndex, color = Color.Black, fontWeight = FontWeight.Black, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                  }
                  Column {
                    Text(entry.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = DesktopColors.CyberCyan)
                    Text(
                      "${entry.hexAddress} • ${entry.dimensionsLabel} • ${entry.sourceKind.label}${if (entry.units.isNotBlank()) " • ${entry.units}" else ""}",
                      fontFamily = FontFamily.Monospace,
                      fontSize = 11.sp,
                      color = DesktopColors.NeonEmerald
                    )
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  OutlinedButton(onClick = { controller.stepMapTableWindow(entry.id, -1) }) {
                    Text("Prev", fontSize = 11.sp)
                  }
                  OutlinedButton(onClick = { controller.stepMapTableWindow(entry.id, 1) }) {
                    Text("Next", fontSize = 11.sp)
                  }
                  OutlinedButton(onClick = {
                    controller.selectOffset(entry.address)
                    controller.setCenterTab(DesktopCenterTab.HEX_GRID)
                  }) {
                    Text("Jump Hex", fontSize = 11.sp)
                  }
                  Button(
                    onClick = { controller.closeMapTableWindow(entry.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonAmber, contentColor = Color.Black)
                  ) {
                    Text("Close (Esc)", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                  }
                }
              }

              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.weight(1f).fillMaxWidth()
              ) {
                Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  if (entry.description.isNotBlank()) {
                    Text(entry.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  DesktopVerticalScrollColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                  ) {
                    val values = populatedTable.cellValues
                    if (values.isEmpty()) {
                      Text("No live bytes within binary bounds for ${entry.hexAddress}.", fontSize = 12.sp, color = DesktopColors.NeonRose)
                    } else {
                      values.forEachIndexed { rIdx, rowVals ->
                        DesktopHorizontalScrollRow(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                          Box(
                            modifier = Modifier
                              .width(42.dp)
                              .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                          ) {
                            Text("R%02d".format(Locale.US, rIdx + 1), fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = DesktopColors.CyberCyan)
                          }
                          rowVals.forEach { cellVal ->
                            Box(
                              modifier = Modifier
                                .width(60.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                              contentAlignment = Alignment.Center
                            ) {
                              Text(
                                text = "%.1f".format(Locale.US, cellVal),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface
                              )
                            }
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
    }
  }
  } catch (t: Throwable) {
    reportWindowsCrash(Thread.currentThread().name, t)
  }
}

@Composable
private fun DesktopCenterTabContent(
  tab: DesktopCenterTab,
  state: DesktopWorkstationState,
  controller: DesktopWorkstationController,
  onOpenBatchModal: () -> Unit,
  onOpenHardwareModal: () -> Unit,
) {
  when (tab) {
    DesktopCenterTab.OVERVIEW -> DesktopOverviewCenterPane(
      state = state,
      onRepairChecksums = { controller.repairAllChecksums() },
      onOpenBatchDialog = onOpenBatchModal,
      onOpenHardwareDialog = onOpenHardwareModal,
      onPopout3D = { controller.setPopout3DOpen(true) }
    )
    DesktopCenterTab.HEX_GRID -> DesktopHexDiffPane(
      state = state,
      onSelectOffset = { controller.selectOffset(it) },
      onUpdateByte = { off, b -> controller.updateByte(off, b) },
      onSelectByteRange = { off, len -> controller.selectByteRange(off, len) },
      onFindInBinary = { q, kind -> controller.findInBinary(q, kind) },
      onNextSearchMatch = { controller.nextSearchMatch() },
      onPrevSearchMatch = { controller.prevSearchMatch() },
      onReplaceInBinary = { s, r, kind, repHex, all -> controller.replaceInBinary(s, r, kind, repHex, all) }
    )
    DesktopCenterTab.TABLE_2D -> DesktopCalibrationTablePane(
      state = state,
      onSetUnitMode = { controller.setTableUnitMode(it) },
      onSetSelection = { controller.setTableSelection(it) },
      onApplyTableOp = { start, r, c, sel, mode, op ->
        controller.applyTableOperation(start, r, c, sel, mode, op)
      },
      onPopout3D = { controller.setPopout3DOpen(true) }
    )
    DesktopCenterTab.WINOLS_CURVE -> DesktopWinOlsCurvePane(
      state = state,
      onAdjustColumns = { controller.adjustWinOlsColumns(it) },
      onJumpNextDiff = { controller.jumpToNextDiff() }
    )
    DesktopCenterTab.DEPENDENCY_GRAPH -> DesktopVerticalScrollColumn(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("ECU Parameter Dependency Graph", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = DesktopColors.CyberCyan)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { controller.setPopoutFlowchartOpen(true) }) {
            Text("Pop-Out Flowchart", fontSize = 11.sp)
          }
          Button(onClick = { controller.openTabWindow(DesktopCenterTab.TABLE_2D) }) {
            Text("Edit Linked Tables", fontSize = 11.sp)
          }
        }
      }
      listOf(
        Triple("RPM / MAP Load Axis (0x00D0)", "Main VE Table (0x0040)", "Volumetric efficiency airflow demand calculation"),
        Triple("Main VE Table (0x0040)", "Target AFR / Lambda (0x0110)", "Fueling target lookup & power enrichment"),
        Triple("Boost Target (0x0430)", "High-Octane Spark (0x01A0)", "Load timing advance & knock margin"),
        Triple("EGT Temp Threshold (0x0384)", "Target AFR / Lambda (0x0110)", "Exhaust thermal protection enrichment"),
        Triple("High-Octane Spark (0x01A0)", "Delivered Torque Model (0x0470)", "MBT torque estimate & TCU shift line pressure"),
      ).forEach { (src, dst, desc) ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier
            .fillMaxWidth()
            .clickable {
              val targetAddr = src.substringAfter("0x").substringBefore(")").toIntOrNull(16) ?: 0
              controller.selectOffset(targetAddr)
            }
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("$src  ->  $dst", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = DesktopColors.CyberCyan)
              Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Inspect Offset", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = DesktopColors.NeonEmerald)
          }
        }
      }
    }
    DesktopCenterTab.OBD_DIAGNOSTICS -> DesktopObdDiagnosticsPane(
      state = state,
      onSelectAdapter = { controller.selectHardwareDevice(it) },
      onAutoConnectObdx = { controller.findAndAutoConnectObdxProVt() },
      onOpenComPort = { port, baud -> controller.openWindowsComPort(port, baud) },
      onCloseComPort = { controller.closeWindowsComPort() },
      onSendComAtCommand = { cmd -> controller.sendComAtCommand(cmd) },
      onRefreshAdapters = { controller.refreshHardwareDevices() },
      onReadAllFaults = { controller.scanObdxDiagnostics() },
      onClearAllFaults = { controller.clearAllObdFaults() },
      onBuildReportText = { controller.buildObdReportText() },
      onStatusNotice = { controller.setStatus(it) },
      onReadEcm = onOpenHardwareModal,
      onRunAtSequence = { label, commands -> controller.runAtCommandSequence(label, commands) },
      onStopAtSequence = { controller.stopAtCommandSequence() }
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopNewBinaryDialog(
  onCreate: (fileName: String, sizeBytes: Int, fillByte: Byte) -> Unit,
  onDismiss: () -> Unit,
) {
  var fileName by remember { mutableStateOf("custom_ecu_tune.bin") }
  var selectedSize by remember { mutableStateOf(4096) }
  var fillHex by remember { mutableStateOf("FF") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Create New Empty .BIN Binary", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = fileName,
          onValueChange = { fileName = it },
          label = { Text("Binary File Name (.bin)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Text("Buffer Size Preset", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(
            256 to "256 B",
            4096 to "4 KB",
            65536 to "64 KB",
            524288 to "512 KB",
          ).forEach { (bytes, label) ->
            FilterChip(
              selected = selectedSize == bytes,
              onClick = { selectedSize = bytes },
              label = { Text(label, fontSize = 11.sp) }
            )
          }
        }
        Text("Initial Fill Byte", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("00" to "Zero Fill (0x00)", "FF" to "Erased Flash (0xFF)").forEach { (hex, label) ->
            FilterChip(
              selected = fillHex == hex,
              onClick = { fillHex = hex },
              label = { Text(label, fontSize = 11.sp) }
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val byteVal = (fillHex.toIntOrNull(16) ?: 0xFF).toByte()
          onCreate(fileName.trim().ifBlank { "custom_ecu_tune.bin" }, selectedSize, byteVal)
        }
      ) {
        Text("Create & Open in Hex/String Viewer")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    }
  )
}
