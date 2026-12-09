package com.example.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.desktop.DesktopWorkstationState
import com.example.desktop.hardware.WindowsHardwareBridge
import com.example.model.BatchFileResult
import com.example.model.BatchInputFile
import com.example.model.ChecksumManager
import com.example.model.ConnectedHardwareDevice
import com.example.model.DeviceConnectionType
import com.example.model.EcmTargetProfile
import com.example.model.EcuFamily
import com.example.model.MacroBatchEngine
import com.example.model.MacroScript
import com.example.model.SampleBinaries
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Desktop3DSurfaceCanvas(
  data: ByteArray,
  tableStartOffset: Int,
  selectedCellRow: Int,
  selectedCellCol: Int,
  modifier: Modifier = Modifier,
) {
  var yaw by remember { mutableFloatStateOf(0.65f) }
  var pitch by remember { mutableFloatStateOf(0.55f) }
  var zoom by remember { mutableFloatStateOf(1.0f) }

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.background)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
      .pointerInput(Unit) {
        detectDragGestures { change, drag ->
          change.consume()
          yaw += drag.x * 0.008f
          pitch = (pitch + drag.y * 0.006f).coerceIn(0.15f, 1.35f)
        }
      }
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val rows = 8
      val cols = 8
      val scale = minOf(size.width, size.height) * 0.34f * zoom
      val cx = size.width / 2f
      val cy = size.height * 0.62f

      fun project(r: Int, c: Int, v: Float): Offset {
        val nx = (c / (cols - 1f)) - 0.5f
        val nz = (r / (rows - 1f)) - 0.5f
        val ny = (v / 255f) * 0.85f
        val rx = nx * cos(yaw) - nz * sin(yaw)
        val rz = nx * sin(yaw) + nz * cos(yaw)
        val py = ny * cos(pitch) - rz * sin(pitch)
        return Offset(cx + rx * scale, cy - py * scale)
      }

      val pts = Array(rows) { r ->
        Array(cols) { c ->
          val off = tableStartOffset + r * cols + c
          val raw = if (off in data.indices) (data[off].toInt() and 0xFF).toFloat() else 0f
          project(r, c, raw)
        }
      }

      for (r in 0 until rows) {
        for (c in 0 until cols) {
          if (c + 1 < cols) {
            drawLine(DesktopColors.CyberCyan.copy(alpha = 0.75f), pts[r][c], pts[r][c + 1], strokeWidth = 2f)
          }
          if (r + 1 < rows) {
            drawLine(DesktopColors.NeonPurple.copy(alpha = 0.75f), pts[r][c], pts[r + 1][c], strokeWidth = 2f)
          }
        }
      }

      val sr = selectedCellRow.coerceIn(0, rows - 1)
      val sc = selectedCellCol.coerceIn(0, cols - 1)
      drawCircle(color = DesktopColors.NeonAmber, radius = 6f, center = pts[sr][sc])
    }

    Row(
      modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      OutlinedButton(onClick = { zoom = (zoom * 1.15f).coerceIn(0.6f, 2.0f) }) { Text("+", fontSize = 11.sp) }
      OutlinedButton(onClick = { zoom = (zoom * 0.85f).coerceIn(0.6f, 2.0f) }) { Text("-", fontSize = 11.sp) }
    }
  }
}

@Composable
fun Desktop3DPopoutContent(
  state: DesktopWorkstationState,
  onUpdateCellByte: (Int, Byte) -> Unit,
  onSelectCell: (Int, Int) -> Unit,
) {
  val tableStart = (state.selectedOffset / 64) * 64
  val r = state.tableSelection.activeRow.coerceIn(0, 7)
  val c = state.tableSelection.activeCol.coerceIn(0, 7)
  val cellOffset = tableStart + r * 8 + c
  val curByte = if (cellOffset in state.data.indices) state.data[cellOffset].toInt() and 0xFF else 0
  var exactInput by remember(cellOffset, curByte) { mutableStateOf(curByte.toString()) }

  Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = "Pop-Out Real-Time 3D Calibration Surface @ 0x%04X (Drag to Rotate)".format(Locale.US, tableStart),
      fontWeight = FontWeight.Bold,
      color = DesktopColors.CyberCyan
    )
    Desktop3DSurfaceCanvas(
      data = state.data,
      tableStartOffset = tableStart,
      selectedCellRow = r,
      selectedCellCol = c,
      modifier = Modifier.fillMaxWidth().weight(1f)
    )
    DesktopHorizontalScrollRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      OutlinedTextField(
        value = exactInput,
        onValueChange = { exactInput = it },
        label = { Text("Cell [$r,$c] @ 0x%04X".format(Locale.US, cellOffset), fontSize = 11.sp) },
        singleLine = true,
        modifier = Modifier.width(180.dp)
      )
      Button(onClick = {
        exactInput.toIntOrNull()?.let { v -> onUpdateCellByte(cellOffset, v.coerceIn(0, 255).toByte()) }
      }) {
        Text("Set Cell")
      }
      OutlinedButton(onClick = { onUpdateCellByte(cellOffset, (curByte * 1.05).toInt().coerceIn(0, 255).toByte()) }) {
        Text("+5%")
      }
      OutlinedButton(onClick = { onUpdateCellByte(cellOffset, (curByte * 0.95).toInt().coerceIn(0, 255).toByte()) }) {
        Text("-5%")
      }
      OutlinedButton(onClick = { onSelectCell((r + 1) % 8, c) }) { Text("Next Row") }
      OutlinedButton(onClick = { onSelectCell(r, (c + 1) % 8) }) { Text("Next Col") }
    }
  }
}

@Composable
fun DesktopBatchMacroDialog(
  state: DesktopWorkstationState,
  onPickMultipleFiles: ((List<BatchInputFile>) -> Unit) -> Unit,
  onExportBatchZip: (ByteArray) -> Unit,
  onStartRecord: () -> Unit,
  onStopSaveRecord: (String) -> Unit,
  onRunMacro: (MacroScript) -> Unit,
  onDismiss: () -> Unit,
) {
  var queue by remember { mutableStateOf<List<BatchInputFile>>(emptyList()) }
  var results by remember { mutableStateOf<List<BatchFileResult>>(emptyList()) }
  var selectedScriptId by remember { mutableStateOf(state.savedMacroScripts.firstOrNull()?.id) }
  var macroName by remember { mutableStateOf("Windows Shop Macro") }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.width(740.dp).height(580.dp)
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Windows Batch Checksum Utility & Macro Recorder", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = DesktopColors.CyberCyan)
          TextButton(onClick = onDismiss) { Text("Close") }
        }
        DesktopHorizontalScrollRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          Button(onClick = { onPickMultipleFiles { added -> queue = queue + added } }) {
            Text("Browse Multiple .BIN...")
          }
          OutlinedButton(onClick = {
            queue = SampleBinaries.list.map { BatchInputFile("s_${it.name}", it.name, it.data.clone()) }
          }) {
            Text("Load Built-In ECU References")
          }
          Button(
            onClick = {
              val script = state.savedMacroScripts.find { it.id == selectedScriptId }
              results = MacroBatchEngine.runBatch(queue, script, enforceChecksumRepair = true)
            },
            enabled = queue.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonEmerald, contentColor = Color.Black)
          ) {
            Text("Run Verify & Fix (${queue.size})", fontWeight = FontWeight.Bold)
          }
          Button(
            onClick = { onExportBatchZip(MacroBatchEngine.buildBatchZipBytes(results)) },
            enabled = results.isNotEmpty()
          ) {
            Text("Save Batch ZIP")
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = macroName,
            onValueChange = { macroName = it },
            label = { Text("Macro Script Name", fontSize = 10.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          if (!state.isRecordingMacro) {
            OutlinedButton(onClick = onStartRecord) { Text("Record Macro", color = DesktopColors.NeonRose) }
          } else {
            Button(onClick = { onStopSaveRecord(macroName) }) {
              Text("Save Macro (${state.recordedMacroSteps.size})")
            }
          }
          state.savedMacroScripts.firstOrNull { it.id == selectedScriptId }?.let { sc ->
            OutlinedButton(onClick = { onRunMacro(sc) }) { Text("Run on Active") }
          }
        }

        DesktopHorizontalScrollRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
          state.savedMacroScripts.forEach { sc ->
            FilterChip(
              selected = selectedScriptId == sc.id,
              onClick = { selectedScriptId = sc.id },
              label = { Text(sc.name, fontSize = 10.sp) }
            )
          }
        }

        DesktopLazyColumnWithScrollbar(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          items(results) { res ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
              Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                Text("${res.fileName} (${res.detectedEcu.label})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("CRC32: ${res.beforeCrc32} -> ${res.afterCrc32} | ${res.statusMessage}", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun DesktopHardwareDialog(
  state: DesktopWorkstationState,
  onSelectDevice: (String) -> Unit,
  onSelectEcmProfile: (EcmTargetProfile) -> Unit = {},
  onAutoConnectObdx: () -> Unit = {},
  onRefreshAll: () -> Unit,
  onScanBluetooth: () -> Unit,
  onReadFromDevice: (EcmTargetProfile, Int, Int) -> Unit,
  onRepairChecksums: () -> Unit,
  onConfirmFlash: (EcmTargetProfile, Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var typeFilter by remember { mutableStateOf<DeviceConnectionType?>(null) }
  var startAddressHex by remember(state.selectedEcmProfile) {
    mutableStateOf("0x%04X".format(state.selectedEcmProfile.defaultStartAddress))
  }
  var readLengthBytes by remember(state.selectedEcmProfile) {
    mutableStateOf(state.selectedEcmProfile.defaultReadLength)
  }
  var pendingWriteTarget by remember { mutableStateOf<ConnectedHardwareDevice?>(null) }

  fun parsedStartAddr(): Int {
    val clean = startAddressHex.trim().removePrefix("0x").removePrefix("0X")
    return clean.toIntOrNull(16) ?: 0
  }

  val filteredDevices = remember(state.hardwareDevices, searchQuery, typeFilter) {
    WindowsHardwareBridge.filterDevices(state.hardwareDevices, searchQuery, typeFilter)
  }
  val selectedDevice = filteredDevices.find { it.id == state.selectedHardwareId }
    ?: state.hardwareDevices.find { it.id == state.selectedHardwareId }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.width(780.dp).height(640.dp)
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Windows Read / Write ECM (SAE J2534 • USB COM • Bluetooth)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = DesktopColors.CyberCyan)
          TextButton(onClick = onDismiss) { Text("Close") }
        }

        // ECM Controller Profile & Address / Read Size Selector
        DesktopHorizontalScrollRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
          EcmTargetProfile.entries.forEach { profile ->
            FilterChip(
              selected = state.selectedEcmProfile == profile,
              onClick = { onSelectEcmProfile(profile) },
              label = { Text(profile.shortTag, fontSize = 11.sp) }
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = startAddressHex,
            onValueChange = { startAddressHex = it },
            label = { Text("Start Addr (Hex)", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.width(150.dp)
          )
          DesktopHorizontalScrollRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            listOf(512, 4096, 65536, 524288, 1048576, 2097152).forEach { sz ->
              val label = when {
                sz >= 1048576 -> "${sz / 1048576}MB"
                sz >= 1024 -> "${sz / 1024}KB"
                else -> "${sz}B"
              }
              FilterChip(
                selected = readLengthBytes == sz,
                onClick = { readLengthBytes = sz },
                label = { Text(label, fontSize = 10.sp) }
              )
            }
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search J2534 DLL, COM Port, or Bluetooth Adapter...", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          Button(
            onClick = onAutoConnectObdx,
            enabled = !state.isAutoConnectingObdx,
            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonEmerald, contentColor = Color.Black)
          ) {
            Text(if (state.isAutoConnectingObdx) "Probing OBDX..." else "Auto-Connect OBDX Pro VT", fontWeight = FontWeight.Black)
          }
          OutlinedButton(onClick = onRefreshAll) { Text("Rescan J2534 & COM") }
          OutlinedButton(onClick = onScanBluetooth) { Text("Scan Bluetooth") }
        }

        if (state.obdxVerifiedConnected && state.obdxAutoConnectBanner.isNotBlank()) {
          Text(
            text = "Verified OBDX Pro VT Wire Handshake: ${state.obdxAutoConnectBanner}",
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = DesktopColors.NeonEmerald
          )
        }

        DesktopHorizontalScrollRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
          FilterChip(selected = typeFilter == null, onClick = { typeFilter = null }, label = { Text("All") })
          DeviceConnectionType.entries.forEach { kind ->
            FilterChip(
              selected = typeFilter == kind,
              onClick = { typeFilter = if (typeFilter == kind) null else kind },
              label = { Text(kind.name) }
            )
          }
        }

        DesktopLazyColumnWithScrollbar(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          items(filteredDevices, key = { it.id }) { dev ->
            val isSel = dev.id == state.selectedHardwareId
            Card(
              colors = CardDefaults.cardColors(
                containerColor = if (isSel) DesktopColors.CyberCyan.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
              ),
              border = BorderStroke(1.dp, if (isSel) DesktopColors.CyberCyan else MaterialTheme.colorScheme.outline),
              modifier = Modifier.fillMaxWidth().clickable { onSelectDevice(dev.id) }
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Text("${dev.name} [${dev.type.name}]", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("${dev.addressOrPath} • ${dev.protocol}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DesktopColors.CyberCyan)
              }
            }
          }
          if (filteredDevices.isEmpty()) {
            item {
              Text(
                text = "No live Windows J2534, COM serial, or paired Bluetooth adapters detected. Connect hardware and click Rescan.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
              )
            }
          }
        }

        state.flashProgress?.let { prog ->
          LinearProgressIndicator(progress = { prog.progressPercent.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
          Text(prog.statusText, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = { onReadFromDevice(state.selectedEcmProfile, parsedStartAddr(), readLengthBytes) },
            enabled = selectedDevice != null,
            modifier = Modifier.weight(1f)
          ) {
            Text("Read ECM Binary")
          }
          Button(
            onClick = { pendingWriteTarget = selectedDevice },
            enabled = selectedDevice != null && state.data.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonRose, contentColor = Color.White),
            modifier = Modifier.weight(1f)
          ) {
            Text("Write / Flash ECM...")
          }
        }
      }
    }
  }

  pendingWriteTarget?.let { target ->
    val report = ChecksumManager.shared.verifyBinary(state.data, state.ecuFamily)
    var ack by remember(report.allValid) { mutableStateOf(report.allValid) }
    AlertDialog(
      onDismissRequest = { pendingWriteTarget = null },
      title = { Text("Confirm ECM Write • ${target.name}", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Target: ${state.selectedEcmProfile.label} @ 0x%04X".format(parsedStartAddr()),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = DesktopColors.CyberCyan
          )
          Text(ChecksumManager.shared.formatIntegritySummary(report), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
          if (!report.allValid) {
            Button(
              onClick = onRepairChecksums,
              colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonAmber, contentColor = Color.Black)
            ) {
              Text("Auto-Fix ECU Checksums First", fontWeight = FontWeight.Bold)
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { ack = !ack }) {
            Checkbox(checked = ack, onCheckedChange = { ack = it })
            Text("Confirm ECM flash transmission (${state.data.size} bytes)", fontSize = 12.sp)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            pendingWriteTarget = null
            onConfirmFlash(state.selectedEcmProfile, parsedStartAddr())
          },
          enabled = ack,
          colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonRose, contentColor = Color.White)
        ) {
          Text("Verify & Write ECM")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingWriteTarget = null }) { Text("Cancel") }
      }
    )
  }
}
