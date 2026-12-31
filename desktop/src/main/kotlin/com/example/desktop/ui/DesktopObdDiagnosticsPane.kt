package com.example.desktop.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.desktop.DesktopWorkstationState
import com.example.model.DtcStatusKind
import com.example.model.ObdSubsystemSystem
import com.example.model.ObdxProtocol
import com.example.model.ReadinessMonitorStatus
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopObdDiagnosticsPane(
  state: DesktopWorkstationState,
  onSelectAdapter: (String) -> Unit,
  onAutoConnectObdx: () -> Unit = {},
  onOpenComPort: (String, Int?) -> Unit = { _, _ -> },
  onCloseComPort: () -> Unit = {},
  onSendComAtCommand: (String) -> Unit = {},
  onRefreshAdapters: () -> Unit,
  onReadAllFaults: () -> Unit,
  onClearAllFaults: () -> Unit,
  onBuildReportText: () -> String,
  onStatusNotice: (String) -> Unit,
  onReadEcm: () -> Unit = {},
  onRunAtSequence: (label: String, commands: List<String>) -> Unit = { _, _ -> },
  onStopAtSequence: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val selectedDev = state.hardwareDevices.find { it.id == state.selectedHardwareId }
    ?: state.hardwareDevices.firstOrNull()
  val hasLive = selectedDev?.isPhysicalLiveDevice == true

  var statusFilter by remember { mutableStateOf<DtcStatusKind?>(null) }
  var systemFilter by remember { mutableStateOf<ObdSubsystemSystem?>(null) }
  var dtcSearchQuery by remember { mutableStateOf("") }
  var showClearConfirm by remember { mutableStateOf(false) }
  var showRawLog by remember { mutableStateOf(false) }

  DesktopVerticalScrollColumn(
    modifier = modifier
      .fillMaxSize()
      .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // 1. DEDICATED OBDX PRO VT WORKSPACE & ACTION HEADER
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      border = BorderStroke(
        width = 1.dp,
        color = if (state.obdxVerifiedConnected) DesktopColors.NeonEmerald.copy(alpha = 0.7f) else DesktopColors.CyberCyan.copy(alpha = 0.5f)
      ),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text(
              text = "VXDIAG VCX Nano Diagnostics Workspace",
              fontWeight = FontWeight.Black,
              fontSize = 15.sp,
              color = DesktopColors.CyberCyan
            )
            Text(
              text = "Primary VCX Nano • OBDX Pro VT Fallback • Modes 01/02/03/07/0A • Mode 04 + UDS 0x14 Reset",
              fontSize = 11.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          Surface(
            shape = RoundedCornerShape(6.dp),
            color = (if (state.obdxVerifiedConnected) DesktopColors.NeonEmerald else if (hasLive) DesktopColors.CyberCyan else DesktopColors.NeonAmber).copy(alpha = 0.2f),
            border = BorderStroke(1.dp, if (state.obdxVerifiedConnected) DesktopColors.NeonEmerald else if (hasLive) DesktopColors.CyberCyan else DesktopColors.NeonAmber)
          ) {
            Text(
              text = when {
                state.obdxVerifiedConnected -> if (selectedDev != null && ObdxProtocol.isVcxNanoMatch(selectedDev.name, selectedDev.vendorId, selectedDev.productId, selectedDev.addressOrPath)) "VCX NANO VERIFIED" else "ADAPTER VERIFIED"
                state.activeComPortName != null -> "COM OPEN: ${state.activeComPortName}"
                hasLive -> "CANDIDATE: ${selectedDev!!.type.name}"
                else -> "NO ADAPTER"
              },
              fontSize = 10.sp,
              fontWeight = FontWeight.Black,
              fontFamily = FontFamily.Monospace,
              color = if (state.obdxVerifiedConnected) DesktopColors.NeonEmerald else if (hasLive) DesktopColors.CyberCyan else DesktopColors.NeonAmber,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
        }

        if (state.obdxVerifiedConnected && state.obdxAutoConnectBanner.isNotBlank()) {
          Text(
            text = "Live Wire Handshake: ${state.obdxAutoConnectBanner}",
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = DesktopColors.NeonEmerald
          )
        }

        if (state.hardwareDevices.isEmpty()) {
          Text(
            text = "No live Windows VXDIAG VCX Nano, J2534, COM serial, or paired Bluetooth adapter detected.",
            fontSize = 11.sp,
            color = DesktopColors.NeonAmber
          )
        } else {
          DesktopHorizontalScrollRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            state.hardwareDevices.forEach { dev ->
              FilterChip(
                selected = dev.id == state.selectedHardwareId,
                onClick = { onSelectAdapter(dev.id) },
                label = { Text(dev.name.take(32), fontSize = 11.sp) }
              )
            }
          }
        }

        WindowsComPortPanel(
          state = state,
          onOpenComPort = onOpenComPort,
          onCloseComPort = onCloseComPort,
          onSendAtCommand = onSendComAtCommand,
        )

        DesktopHorizontalScrollRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = onAutoConnectObdx,
            enabled = !state.isAutoConnectingObdx && !state.isScanningObd,
            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonEmerald, contentColor = Color.Black),
            modifier = Modifier.height(48.dp)
          ) {
            Text(
              text = if (state.isAutoConnectingObdx) "Probing VCX Nano..." else "Find & Auto-Connect VCX Nano",
              fontWeight = FontWeight.Black
            )
          }

          Button(
            onClick = onReadAllFaults,
            enabled = !state.isScanningObd && !state.isAutoConnectingObdx,
            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.CyberCyan, contentColor = Color.Black),
            modifier = Modifier.height(48.dp)
          ) {
            Text(if (state.isScanningObd) "Scanning..." else "Scan DTCs", fontWeight = FontWeight.Black)
          }

          Button(
            onClick = { showClearConfirm = true },
            enabled = !state.isScanningObd && (hasLive || state.obdxVerifiedConnected),
            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonRose, contentColor = Color.White),
            modifier = Modifier.height(48.dp)
          ) {
            Text("Clear All DTCs", fontWeight = FontWeight.Black)
          }

          Button(
            onClick = onReadEcm,
            enabled = !state.isScanningObd && !state.isAutoConnectingObdx && !state.isRunningAtSequence,
            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.CyberCyan, contentColor = Color.Black),
            modifier = Modifier.height(48.dp)
          ) {
            Text("ECM Read", fontWeight = FontWeight.Black)
          }

          OutlinedButton(
            onClick = onRefreshAdapters,
            modifier = Modifier.height(48.dp)
          ) {
            Text("Refresh J2534/COM/BT")
          }

          OutlinedButton(
            onClick = {
              val report = onBuildReportText()
              runCatching {
                Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(report), null)
              }
              onStatusNotice("Copied OBD-II diagnostic report to Windows clipboard")
            },
            enabled = state.obdReadResult != null,
            modifier = Modifier.height(48.dp)
          ) {
            Text("Copy Report")
          }
        }

        // GM Class 2 VPW (J1850) AT Init, Mode 09 & Node 0x98 2CFE4A Sweep Controls
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
          border = BorderStroke(1.dp, DesktopColors.CyberCyan.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "GM Class 2 VPW (J1850) • AT D/AL/H1/S1/TP 2 • Mode 09 (02/04/06) • 2CFE4A 3701–3800",
              fontSize = 11.sp,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
              color = DesktopColors.CyberCyan
            )
            val comReady = state.activeComPortName != null
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              OutlinedButton(
                onClick = { onRunAtSequence("GM Class 2 Init (5 AT)", ObdxProtocol.buildGmClass2VpwInitCommands()) },
                enabled = comReady && !state.isRunningAtSequence,
                modifier = Modifier.height(40.dp)
              ) { Text("Init (5 AT)", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
              OutlinedButton(
                onClick = { onRunAtSequence("Mode 09 Info", ObdxProtocol.buildMode09InfoSequence()) },
                enabled = comReady && !state.isRunningAtSequence,
                modifier = Modifier.height(40.dp)
              ) { Text("Mode 09 Info", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
              OutlinedButton(
                onClick = { onRunAtSequence("Node 98 2CFE4A Sweep", ObdxProtocol.buildGmClass2DynamicReadRangeCommands()) },
                enabled = comReady && !state.isRunningAtSequence,
                modifier = Modifier.height(40.dp)
              ) { Text("2CFE4A 3701–3800", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
              Button(
                onClick = { onRunAtSequence("GM Class 2 Full (267)", ObdxProtocol.buildGmClass2VpwFullSequence()) },
                enabled = comReady && !state.isRunningAtSequence,
                colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonEmerald, contentColor = Color.Black),
                modifier = Modifier.height(40.dp)
              ) { Text("Run All (267)", fontSize = 11.sp, fontWeight = FontWeight.Black) }
              if (state.isRunningAtSequence) {
                Button(
                  onClick = onStopAtSequence,
                  colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonRose, contentColor = Color.White),
                  modifier = Modifier.height(40.dp)
                ) { Text("Stop", fontSize = 11.sp, fontWeight = FontWeight.Black) }
              }
            }
            if (state.isRunningAtSequence) {
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = DesktopColors.CyberCyan)
            }
            if (state.atSequenceProgressText.isNotBlank()) {
              Text(
                text = state.atSequenceProgressText,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = DesktopColors.NeonEmerald
              )
            }
            if (!comReady) {
              Text(
                text = "Open a Windows COM port above to transmit GM Class 2 VPW sequences over real hardware.",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }
    }

    if (state.isScanningObd || state.obdScanStageLabel.isNotBlank()) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (state.isScanningObd) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = DesktopColors.CyberCyan)
        }
        Text(
          text = state.obdScanStageLabel,
          fontFamily = FontFamily.Monospace,
          fontSize = 11.sp,
          color = DesktopColors.CyberCyan
        )
      }
    }

    state.obdClearResult?.let { clear ->
      Card(
        colors = CardDefaults.cardColors(
          containerColor = (if (clear.success) DesktopColors.NeonEmerald else DesktopColors.NeonRose).copy(alpha = 0.14f)
        ),
        border = BorderStroke(1.dp, if (clear.success) DesktopColors.NeonEmerald else DesktopColors.NeonRose),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = clear.message,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = if (clear.success) DesktopColors.NeonEmerald else DesktopColors.NeonRose
          )
          Text(
            text = clear.rawResponseHex,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
          )
        }
      }
    }

    val readResult = state.obdReadResult
    if (readResult == null) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Click \"Scan DTCs\" to Connect OBDX Pro VT & Scan ECU", fontWeight = FontWeight.Bold, fontSize = 14.sp)
          Text(
            text = "Auto-connects to OBDX Pro VT over COM serial, Bluetooth SPP, or J2534, then reads MIL & Readiness Monitors (Mode 01), Freeze-Frame Telemetry (Mode 02), and Stored/Pending/Permanent DTCs (Modes 03/07/0A). Zero simulation.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    } else if (readResult.isError) {
      Card(
        colors = CardDefaults.cardColors(containerColor = DesktopColors.NeonRose.copy(alpha = 0.14f)),
        border = BorderStroke(1.dp, DesktopColors.NeonRose),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(Icons.Default.Warning, contentDescription = "OBD Adapter Error", tint = DesktopColors.NeonRose)
          Column {
            Text("LIVE OBD CONNECTION FAILED", fontWeight = FontWeight.Black, color = DesktopColors.NeonRose)
            Text(readResult.statusSummary, fontSize = 12.sp)
          }
        }
      }
    } else {
      val milColor = if (readResult.milOn) DesktopColors.NeonRose else DesktopColors.NeonEmerald
      Card(
        colors = CardDefaults.cardColors(containerColor = milColor.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, milColor),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = if (readResult.milOn) Icons.Default.Warning else Icons.Default.CheckCircle,
              contentDescription = if (readResult.milOn) "MIL On" else "MIL Off",
              tint = milColor
            )
            Column {
              Text(
                text = if (readResult.milOn) "MIL ON • CHECK ENGINE ACTIVE" else "MIL OFF • SYSTEM CLEAR",
                fontWeight = FontWeight.Black,
                color = milColor
              )
              Text(readResult.protocolUsed, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
          }
          Text(
            text = "${readResult.faults.size} Total DTC(s)",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 15.sp,
            color = milColor
          )
        }
      }

      // READINESS MONITORS PROGRESS BAR & PASS/FAIL ICONS
      if (readResult.readinessMonitors.any { it.isSupported }) {
        DesktopReadinessVisualCard(readResult.readinessMonitors)
      }

      // FREEZE-FRAME STRIP
      readResult.freezeFrame?.let { ff ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          border = BorderStroke(1.dp, DesktopColors.CyberCyan.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Mode 02 Freeze-Frame Telemetry", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = DesktopColors.CyberCyan)
            Text(ff.formatCompactSummary(), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = DesktopColors.NeonAmber)
          }
        }
      }

      // SEARCH BAR & FILTER CHIPS
      OutlinedTextField(
        value = dtcSearchQuery,
        onValueChange = { dtcSearchQuery = it },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search DTCs") },
        trailingIcon = {
          if (dtcSearchQuery.isNotEmpty()) {
            IconButton(onClick = { dtcSearchQuery = "" }) {
              Icon(Icons.Default.Close, contentDescription = "Clear search")
            }
          }
        },
        placeholder = { Text("Search DTC code, description, or ECU source...", fontSize = 12.sp) },
        modifier = Modifier.fillMaxWidth()
      )

      DesktopHorizontalScrollRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        FilterChip(
          selected = statusFilter == null && systemFilter == null,
          onClick = { statusFilter = null; systemFilter = null },
          label = { Text("All (${readResult.faults.size})", fontSize = 11.sp) }
        )
        DtcStatusKind.entries.forEach { st ->
          val cnt = readResult.faults.count { it.status == st }
          FilterChip(
            selected = statusFilter == st,
            onClick = { statusFilter = if (statusFilter == st) null else st },
            label = { Text("${st.name.lowercase().replaceFirstChar { it.uppercase() }} ($cnt)", fontSize = 11.sp) }
          )
        }
        ObdSubsystemSystem.entries.forEach { sys ->
          FilterChip(
            selected = systemFilter == sys,
            onClick = { systemFilter = if (systemFilter == sys) null else sys },
            label = { Text("${sys.prefix} (${sys.label})", fontSize = 11.sp) }
          )
        }
      }

      val q = dtcSearchQuery.trim()
      val filtered = readResult.faults.filter { dtc ->
        (statusFilter == null || dtc.status == statusFilter) &&
          (systemFilter == null || dtc.system == systemFilter) &&
          (q.isEmpty() ||
            dtc.code.contains(q, ignoreCase = true) ||
            dtc.description.contains(q, ignoreCase = true) ||
            dtc.sourceEcu.contains(q, ignoreCase = true))
      }

      if (filtered.isEmpty()) {
        Card(
          colors = CardDefaults.cardColors(containerColor = DesktopColors.NeonEmerald.copy(alpha = 0.1f)),
          border = BorderStroke(1.dp, DesktopColors.NeonEmerald.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = DesktopColors.NeonEmerald)
            Text("0 Stored, Pending, or Permanent DTCs — MIL OFF", fontWeight = FontWeight.Bold, color = DesktopColors.NeonEmerald)
          }
        }
      } else {
        filtered.forEach { dtc ->
          val stColor = when (dtc.status) {
            DtcStatusKind.STORED -> DesktopColors.NeonRose
            DtcStatusKind.PENDING -> DesktopColors.NeonAmber
            DtcStatusKind.PERMANENT -> DesktopColors.NeonPurple
          }
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(1.dp, stColor.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                  Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(stColor))
                  Text(dtc.code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 14.sp, color = stColor)
                  Text(dtc.status.label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = stColor)
                }
                Text(dtc.sourceEcu, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = DesktopColors.CyberCyan)
              }
              Text(dtc.description, fontSize = 12.sp)
              if (dtc.freezeFrameHint.isNotBlank()) {
                Text("Freeze-Frame Hint: ${dtc.freezeFrameHint}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DesktopColors.NeonAmber)
              }
            }
          }
        }
      }

      // RAW HEX FRAMES TOGGLE
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth().clickable { showRawLog = !showRawLog }
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = if (showRawLog) "▼ Raw J2534 / ELM327 / CAN Frames (${readResult.rawFramesHex.size})" else "▶ Show Raw Bus Frame Log (${readResult.rawFramesHex.size})",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = DesktopColors.CyberCyan
          )
          if (showRawLog) {
            readResult.rawFramesHex.forEach { frame ->
              Text(frame, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = DesktopColors.NeonEmerald)
            }
          }
        }
      }
    }
  }

  if (showClearConfirm) {
    val dtcCount = state.obdReadResult?.faults?.size ?: 0
    var safetyAckChecked by remember(showClearConfirm) { mutableStateOf(false) }

    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      icon = { Icon(Icons.Default.Warning, contentDescription = "Clear DTCs Safety Warning", tint = DesktopColors.NeonRose) },
      title = { Text("Clear All Diagnostic Trouble Codes?", fontWeight = FontWeight.Black) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Dispatches SAE J1979 Mode 04 + UDS 0x14FFFFFF ClearDTC via ${selectedDev?.name ?: "OBDX Pro VT"}.\n\n" +
              "• Clears all Stored, Pending & Permanent DTCs ($dtcCount found)\n" +
              "• Resets MIL (Check Engine Light) OFF\n" +
              "• Clears Freeze-Frame telemetry & resets Emission Readiness Monitors to Incomplete",
            fontSize = 12.sp
          )
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = DesktopColors.NeonRose.copy(alpha = 0.1f),
            border = BorderStroke(1.dp, DesktopColors.NeonRose.copy(alpha = 0.45f)),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { safetyAckChecked = !safetyAckChecked }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Checkbox(
                checked = safetyAckChecked,
                onCheckedChange = { safetyAckChecked = it },
                colors = CheckboxDefaults.colors(checkedColor = DesktopColors.NeonRose, checkmarkColor = Color.White)
              )
              Text(
                text = "Ignition is ON, Engine is OFF — confirm Clear All DTCs & MIL Reset",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showClearConfirm = false
            onClearAllFaults()
          },
          enabled = safetyAckChecked,
          colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonRose, contentColor = Color.White)
        ) {
          Text("Reset MIL & Clear All", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
      }
    )
  }
}

private enum class DesktopReadinessFilter(val label: String) {
  ALL("All"),
  PASS("Pass"),
  FAIL("Fail / Inc"),
  CONTINUOUS("Continuous"),
  NON_CONTINUOUS("Non-Continuous"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopReadinessVisualCard(
  monitors: List<ReadinessMonitorStatus>,
) {
  var selectedFilter by remember { mutableStateOf(DesktopReadinessFilter.ALL) }

  val supported = monitors.filter { it.isSupported }
  val readyCount = supported.count { it.isReady }
  val failCount = supported.size - readyCount
  val contSupported = supported.filter { it.category.equals("Continuous", ignoreCase = true) }
  val contReady = contSupported.count { it.isReady }
  val nonContSupported = supported.filter { !it.category.equals("Continuous", ignoreCase = true) }
  val nonContReady = nonContSupported.count { it.isReady }

  val ratio = if (supported.isEmpty()) 0f else readyCount.toFloat() / supported.size.toFloat()
  val animated by animateFloatAsState(targetValue = ratio, animationSpec = tween(420))
  val overallColor = when {
    ratio >= 0.99f -> DesktopColors.NeonEmerald
    ratio >= 0.5f -> DesktopColors.NeonAmber
    else -> DesktopColors.NeonRose
  }

  val filteredMonitors = remember(monitors, selectedFilter) {
    when (selectedFilter) {
      DesktopReadinessFilter.ALL -> monitors
      DesktopReadinessFilter.PASS -> monitors.filter { it.isSupported && it.isReady }
      DesktopReadinessFilter.FAIL -> monitors.filter { it.isSupported && !it.isReady }
      DesktopReadinessFilter.CONTINUOUS -> monitors.filter { it.category.equals("Continuous", ignoreCase = true) }
      DesktopReadinessFilter.NON_CONTINUOUS -> monitors.filter { !it.category.equals("Continuous", ignoreCase = true) }
    }
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    border = BorderStroke(1.dp, overallColor.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(76.dp)
        ) {
          CircularProgressIndicator(
            progress = { animated },
            modifier = Modifier.fillMaxSize(),
            color = overallColor,
            trackColor = overallColor.copy(alpha = 0.16f),
            strokeWidth = 7.dp,
            strokeCap = StrokeCap.Round,
          )
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "${(ratio * 100).toInt()}%",
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Black,
              fontSize = 15.sp,
              color = overallColor
            )
            Text(
              text = "$readyCount/${supported.size}",
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "I/M Readiness Dashboard (Mode 01 PID 01)",
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
              color = DesktopColors.CyberCyan
            )
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = overallColor.copy(alpha = 0.18f),
              border = BorderStroke(1.dp, overallColor)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  imageVector = if (failCount == 0) Icons.Default.CheckCircle else Icons.Default.Warning,
                  contentDescription = if (failCount == 0) "All Readiness Monitors Pass" else "Some Readiness Monitors Incomplete or Failed",
                  tint = overallColor,
                  modifier = Modifier.size(13.dp)
                )
                Text(
                  text = if (failCount == 0) "ALL PASS" else "$failCount INCOMPLETE",
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Black,
                  fontSize = 10.sp,
                  color = overallColor
                )
              }
            }
          }

          Text(
            text = "$readyCount Passed • $failCount Incomplete / Fail • Continuous $contReady/${contSupported.size} • Non-Continuous $nonContReady/${nonContSupported.size}",
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = overallColor
          )

          LinearProgressIndicator(
            progress = { animated },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
            color = overallColor,
            trackColor = overallColor.copy(alpha = 0.16f),
            strokeCap = StrokeCap.Round,
          )
        }
      }

      DesktopHorizontalScrollRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        DesktopReadinessFilter.entries.forEach { filter ->
          val count = when (filter) {
            DesktopReadinessFilter.ALL -> monitors.size
            DesktopReadinessFilter.PASS -> readyCount
            DesktopReadinessFilter.FAIL -> failCount
            DesktopReadinessFilter.CONTINUOUS -> monitors.count { it.category.equals("Continuous", ignoreCase = true) }
            DesktopReadinessFilter.NON_CONTINUOUS -> monitors.count { !it.category.equals("Continuous", ignoreCase = true) }
          }
          val accent = when (filter) {
            DesktopReadinessFilter.PASS -> DesktopColors.NeonEmerald
            DesktopReadinessFilter.FAIL -> DesktopColors.NeonRose
            else -> DesktopColors.CyberCyan
          }
          FilterChip(
            selected = selectedFilter == filter,
            onClick = { selectedFilter = filter },
            label = {
              Text(
                text = "${filter.label} ($count)",
                fontSize = 11.sp,
                fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Medium
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = accent.copy(alpha = 0.18f),
              selectedLabelColor = accent
            )
          )
        }
      }

      if (filteredMonitors.isEmpty()) {
        Text(
          text = "No readiness monitors match the \"${selectedFilter.label}\" filter.",
          fontSize = 12.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 8.dp)
        )
      } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          filteredMonitors.forEach { m ->
            val col = when {
              !m.isSupported -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
              m.isReady -> DesktopColors.NeonEmerald
              else -> DesktopColors.NeonRose
            }
            val icon = when {
              !m.isSupported -> Icons.Default.RemoveCircleOutline
              m.isReady -> Icons.Default.CheckCircle
              else -> Icons.Default.Cancel
            }
            val statusStr = when {
              !m.isSupported -> "N/A"
              m.isReady -> "PASS"
              else -> "FAIL / INC"
            }
            val targetProgress = when {
              !m.isSupported -> 0f
              m.isReady -> 1.0f
              else -> 0.32f
            }
            val animatedItem by animateFloatAsState(targetValue = targetProgress, animationSpec = tween(380))

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = col.copy(alpha = 0.10f),
              border = BorderStroke(1.dp, col.copy(alpha = 0.45f)),
              modifier = Modifier.widthIn(min = 148.dp, max = 180.dp)
            ) {
              Column(
                modifier = Modifier.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.size(60.dp)
                ) {
                  CircularProgressIndicator(
                    progress = { animatedItem },
                    modifier = Modifier.fillMaxSize(),
                    color = col,
                    trackColor = col.copy(alpha = 0.16f),
                    strokeWidth = 5.dp,
                    strokeCap = StrokeCap.Round,
                  )
                  Icon(icon, contentDescription = "${m.name} $statusStr", tint = col, modifier = Modifier.size(22.dp))
                }

                Text(
                  text = m.name,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                  maxLines = 2,
                  minLines = 2,
                  overflow = TextOverflow.Ellipsis
                )

                Text(
                  text = m.category,
                  fontSize = 9.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1
                )

                Surface(
                  shape = RoundedCornerShape(4.dp),
                  color = col.copy(alpha = 0.16f),
                  border = BorderStroke(1.dp, col.copy(alpha = 0.5f))
                ) {
                  Text(
                    text = statusStr,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = col,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
