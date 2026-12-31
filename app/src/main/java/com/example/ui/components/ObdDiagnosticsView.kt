package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.model.ConnectedHardwareDevice
import com.example.model.DeviceConnectionType
import com.example.model.DtcStatusKind
import com.example.model.ObdClearResult
import com.example.model.ObdFaultCode
import com.example.model.ObdReadResult
import com.example.model.ObdSubsystemSystem
import com.example.model.ReadinessMonitorStatus
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObdDiagnosticsView(
  adapters: List<ConnectedHardwareDevice>,
  selectedAdapterId: String,
  isScanningObd: Boolean,
  isDiscoveringBt: Boolean,
  isAutoConnectingObdx: Boolean = false,
  obdxVerifiedConnected: Boolean = false,
  obdxAutoConnectBanner: String = "",
  scanStageLabel: String,
  readResult: ObdReadResult?,
  clearResult: ObdClearResult?,
  onSelectAdapter: (String) -> Unit,
  onAutoConnectObdx: () -> Unit = {},
  onRefreshAdapters: () -> Unit,
  onScanNearbyBluetooth: () -> Unit,
  onReadAllFaults: () -> Unit,
  onClearAllFaults: () -> Unit,
  onCopyReport: () -> Unit,
  onReadEcm: () -> Unit = {},
  onWriteEcm: () -> Unit = {},
  isRunningGmClass2: Boolean = false,
  gmClass2ProgressText: String = "",
  gmClass2LogLines: List<String> = emptyList(),
  onRunGmClass2Sequence: (label: String, commands: List<String>) -> Unit = { _, _ -> },
  onStopGmClass2Sequence: () -> Unit = {},
  onCopyGmClass2Log: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val selectedAdapter = adapters.find { it.id == selectedAdapterId } ?: adapters.firstOrNull()

  var statusFilter by remember { mutableStateOf<DtcStatusKind?>(null) }
  var systemFilter by remember { mutableStateOf<ObdSubsystemSystem?>(null) }
  var dtcSearchQuery by remember { mutableStateOf("") }
  var expandedFaultKey by remember { mutableStateOf<String?>(null) }
  var showRawLog by remember { mutableStateOf(false) }
  var showClearConfirmDialog by remember { mutableStateOf(false) }

  val btPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions()
  ) { granted ->
    if (granted.values.any { it }) {
      onScanNearbyBluetooth()
    }
  }

  fun triggerBtScanWithPermissionCheck() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val hasScan = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
      val hasConn = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
      if (!hasScan || !hasConn) {
        btPermissionLauncher.launch(
          arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
          )
        )
        return
      }
    }
    onScanNearbyBluetooth()
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(6.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // 1. DEDICATED OBDX PRO VT WORKSPACE & HARDWARE CONNECTION HEADER
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(
        width = 1.dp,
        color = if (obdxVerifiedConnected) NeonEmerald.copy(alpha = 0.7f) else CyberCyan.copy(alpha = 0.55f)
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("obdx_workspace_header_card")
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Build, contentDescription = "VXDIAG VCX Nano Diagnostics Workspace", tint = if (obdxVerifiedConnected) NeonEmerald else CyberCyan)
            Column {
              Text(
                text = "VCX Nano / OBDX Diagnostics",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = CyberCyan)
              )
              Text(
                text = "Dedicated Live Bus • Modes 01/02/03/07/0A • Mode 04 + UDS 0x14 Reset",
                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
            }
          }

          val hasLive = selectedAdapter?.isPhysicalLiveDevice == true
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = (if (obdxVerifiedConnected) NeonEmerald else if (hasLive) CyberCyan else NeonAmber).copy(alpha = 0.2f),
            border = BorderStroke(1.dp, if (obdxVerifiedConnected) NeonEmerald else if (hasLive) CyberCyan else NeonAmber),
            modifier = Modifier.testTag("obdx_connection_badge")
          ) {
            Text(
              text = when {
                obdxVerifiedConnected -> if (selectedAdapter != null && com.example.model.ObdxProtocol.isVcxNanoMatch(selectedAdapter.name, selectedAdapter.vendorId, selectedAdapter.productId, selectedAdapter.addressOrPath)) "VCX NANO VERIFIED" else "ADAPTER VERIFIED"
                hasLive -> "CANDIDATE READY"
                else -> "OFFLINE"
              },
              fontSize = 10.sp,
              fontWeight = FontWeight.Black,
              fontFamily = FontFamily.Monospace,
              color = if (obdxVerifiedConnected) NeonEmerald else if (hasLive) CyberCyan else NeonAmber,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
        }

        if (obdxVerifiedConnected && obdxAutoConnectBanner.isNotBlank()) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = NeonEmerald.copy(alpha = 0.1f),
            border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Live Wire Handshake: $obdxAutoConnectBanner",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  color = NeonEmerald,
                  fontWeight = FontWeight.Bold
                )
              )
              selectedAdapter?.let { dev ->
                Text(
                  text = "Transport: ${dev.type.name} • ${dev.addressOrPath}${if (dev.supportsVpw4x) " • VPW 4x / CAN Ready" else ""}",
                  fontSize = 10.sp,
                  fontFamily = FontFamily.Monospace,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }

        if (adapters.isEmpty()) {
          Text(
            text = "No USB OTG (VXDIAG VCX Nano / OBDX Pro VT) or paired Bluetooth OBD interface detected. Plug in USB OTG or pair BT, then tap Auto-Connect.",
            style = MaterialTheme.typography.bodySmall,
            color = NeonAmber
          )
        } else {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            adapters.forEach { dev ->
              FilterChip(
                selected = dev.id == selectedAdapterId,
                onClick = { onSelectAdapter(dev.id) },
                label = {
                  Text(
                    text = dev.name.take(26),
                    fontSize = 11.sp,
                    fontWeight = if (dev.id == selectedAdapterId) FontWeight.Bold else FontWeight.Normal
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = if (dev.type == DeviceConnectionType.BLUETOOTH) Icons.Default.Bluetooth else Icons.Default.Usb,
                    contentDescription = null,
                    tint = if (dev.isPhysicalLiveDevice) NeonEmerald else CyberCyan,
                    modifier = Modifier.size(16.dp)
                  )
                },
                modifier = Modifier.testTag("obd_adapter_${dev.id}")
              )
            }
          }
        }

        Button(
          onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              val hasConn = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
              val hasScan = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
              if (!hasConn || !hasScan) {
                btPermissionLauncher.launch(
                  arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                  )
                )
              }
            }
            onAutoConnectObdx()
          },
          enabled = !isAutoConnectingObdx && !isScanningObd,
          colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_auto_connect_obdx")
        ) {
          if (isAutoConnectingObdx) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
          } else {
            Icon(Icons.Default.VerifiedUser, contentDescription = "Find and Auto-Connect OBDX Pro VT", modifier = Modifier.size(18.dp))
          }
          Spacer(Modifier.width(8.dp))
          Text(
            text = if (isAutoConnectingObdx) "Probing OBDX Pro VT..." else "Find & Auto-Connect OBDX Pro VT",
            fontWeight = FontWeight.Black,
            fontSize = 12.sp
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = onRefreshAdapters,
            modifier = Modifier.weight(1f).height(48.dp).testTag("btn_refresh_obd_adapters")
          ) {
            Icon(Icons.Default.Refresh, contentDescription = "Refresh Adapters", modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Refresh USB/BT", fontSize = 11.sp)
          }
          OutlinedButton(
            onClick = { triggerBtScanWithPermissionCheck() },
            enabled = !isDiscoveringBt,
            modifier = Modifier.weight(1f).height(48.dp).testTag("btn_scan_bt_obd")
          ) {
            Icon(Icons.AutoMirrored.Filled.BluetoothSearching, contentDescription = "Scan Nearby Bluetooth", modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isDiscoveringBt) "Scanning BT..." else "Scan Nearby BT", fontSize = 11.sp)
          }
        }
      }
    }

    // 2. PRIMARY SCAN DTCs & GUARDED CLEAR ALL ACTION BAR (48.dp+ touch targets)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Button(
        onClick = onReadAllFaults,
        enabled = !isScanningObd && !isAutoConnectingObdx,
        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
        modifier = Modifier
          .weight(1.25f)
          .height(50.dp)
          .testTag("btn_read_obd_faults")
      ) {
        Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
          text = if (isScanningObd) "Scanning..." else "Scan DTCs",
          fontWeight = FontWeight.Black,
          fontSize = 13.sp
        )
      }

      Button(
        onClick = { showClearConfirmDialog = true },
        enabled = !isScanningObd && (selectedAdapter?.isPhysicalLiveDevice == true || obdxVerifiedConnected),
        colors = ButtonDefaults.buttonColors(containerColor = NeonRose, contentColor = Color.White),
        modifier = Modifier
          .weight(1.25f)
          .height(50.dp)
          .testTag("btn_clear_obd_faults")
      ) {
        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Clear All DTCs", fontWeight = FontWeight.Black, fontSize = 13.sp)
      }

      OutlinedButton(
        onClick = onCopyReport,
        enabled = readResult != null,
        modifier = Modifier
          .height(50.dp)
          .testTag("btn_copy_obd_report")
      ) {
        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Diagnostic Report", modifier = Modifier.size(18.dp))
      }
    }

    // Read / Write ECM action bar (USB OTG OBDX Pro VT / VXDIAG VCX Nano / BT SPP)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Button(
        onClick = onReadEcm,
        enabled = !isScanningObd && !isAutoConnectingObdx && !isRunningGmClass2,
        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("btn_obd_read_ecm")
      ) {
        Icon(Icons.Default.Download, contentDescription = "Read ECM", modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("ECM Read", fontWeight = FontWeight.Black, fontSize = 13.sp)
      }
      OutlinedButton(
        onClick = onWriteEcm,
        enabled = !isScanningObd && !isAutoConnectingObdx && !isRunningGmClass2,
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("btn_obd_write_ecm")
      ) {
        Icon(Icons.Default.Upload, contentDescription = "Write ECM", tint = NeonAmber, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Write ECM", color = NeonAmber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
      }
    }

    // 2B. GM CLASS 2 (SAE J1850 VPW) AT INIT, MODE 09 & 2CFE4A DYNAMIC READ CONSOLE
    GmClass2VpwCard(
      isBusy = isScanningObd || isAutoConnectingObdx,
      isRunning = isRunningGmClass2,
      hasLiveAdapter = selectedAdapter?.isPhysicalLiveDevice == true || obdxVerifiedConnected,
      progressText = gmClass2ProgressText,
      logLines = gmClass2LogLines,
      onRunSequence = onRunGmClass2Sequence,
      onStopSequence = onStopGmClass2Sequence,
      onCopyLog = onCopyGmClass2Log,
      onReadEcm = onReadEcm,
    )

    if (isScanningObd || scanStageLabel.isNotBlank()) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (isScanningObd) {
            LinearProgressIndicator(
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
              color = CyberCyan,
            )
          }
          Text(
            text = scanStageLabel,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = CyberCyan
          )
        }
      }
    }

    clearResult?.let { clear ->
      Card(
        colors = CardDefaults.cardColors(
          containerColor = (if (clear.success) NeonEmerald else NeonRose).copy(alpha = 0.14f)
        ),
        border = BorderStroke(1.dp, if (clear.success) NeonEmerald else NeonRose),
        modifier = Modifier.fillMaxWidth().testTag("obd_clear_result_banner")
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = if (clear.success) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (clear.success) NeonEmerald else NeonRose
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = clear.message,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = if (clear.success) NeonEmerald else NeonRose
            )
            Text(
              text = clear.rawResponseHex,
              fontSize = 10.sp,
              fontFamily = FontFamily.Monospace,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }

    // 3. MIL TELEMETRY BANNER + READINESS MONITORS VISUAL PROGRESS & PASS/FAIL INDICATORS
    if (readResult == null) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.Speed,
            contentDescription = "Ready to scan OBD-II",
            tint = CyberCyan,
            modifier = Modifier.size(40.dp)
          )
          Text(
            text = "Tap \"Scan DTCs\" to Connect OBDX Pro VT & Scan ECU",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
          )
          Text(
            text = "Auto-connects to OBDX Pro VT over USB OTG or Bluetooth SPP, then reads Mode 01 Readiness Monitors, Mode 02 Freeze-Frame Telemetry, and Stored/Pending/Permanent DTCs (Modes 03/07/0A). Strictly zero simulation.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
          )
        }
      }
    } else if (readResult.isError) {
      Card(
        colors = CardDefaults.cardColors(containerColor = NeonRose.copy(alpha = 0.14f)),
        border = BorderStroke(1.dp, NeonRose),
        modifier = Modifier.fillMaxWidth().testTag("obd_error_banner")
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(Icons.Default.Warning, contentDescription = "OBD Adapter Error", tint = NeonRose)
          Column {
            Text(
              text = "LIVE OBD CONNECTION FAILED",
              fontWeight = FontWeight.Black,
              fontSize = 13.sp,
              color = NeonRose
            )
            Text(
              text = readResult.statusSummary,
              fontSize = 12.sp,
              color = MaterialTheme.colorScheme.onSurface
            )
          }
        }
      }
    } else {
      val storedCount = readResult.faults.count { it.status == DtcStatusKind.STORED }
      val pendingCount = readResult.faults.count { it.status == DtcStatusKind.PENDING }
      val permanentCount = readResult.faults.count { it.status == DtcStatusKind.PERMANENT }
      val milColor = if (readResult.milOn) NeonRose else NeonEmerald

      // MIL Status KPI Banner
      Card(
        colors = CardDefaults.cardColors(containerColor = milColor.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, milColor),
        modifier = Modifier.fillMaxWidth().testTag("obd_mil_banner")
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
              imageVector = if (readResult.milOn) Icons.Default.Warning else Icons.Default.VerifiedUser,
              contentDescription = if (readResult.milOn) "Check Engine Light On" else "Check Engine Light Off",
              tint = milColor,
              modifier = Modifier.size(28.dp)
            )
            Column {
              Text(
                text = if (readResult.milOn) "MIL ON • CHECK ENGINE ACTIVE" else "MIL OFF • SYSTEM CLEAR",
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                color = milColor
              )
              Text(
                text = readResult.protocolUsed,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = "${readResult.faults.size} DTC(s)",
              fontWeight = FontWeight.Black,
              fontFamily = FontFamily.Monospace,
              fontSize = 16.sp,
              color = milColor
            )
            Text(
              text = "S:$storedCount • P:$pendingCount • PM:$permanentCount",
              fontSize = 10.sp,
              fontFamily = FontFamily.Monospace,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      // READINESS MONITORS VISUAL PROGRESS & PASS/FAIL SECTION
      val supportedMonitors = readResult.readinessMonitors.filter { it.isSupported }
      if (supportedMonitors.isNotEmpty()) {
        ReadinessMonitorsVisualCard(
          monitors = readResult.readinessMonitors,
          modifier = Modifier.fillMaxWidth()
        )
      }

      // MODE 02 FREEZE-FRAME SNAPSHOT STRIP
      readResult.freezeFrame?.let { ff ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("freeze_frame_card")
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Mode 02 Freeze-Frame Snapshot",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = CyberCyan
              )
              ff.dtcCode?.let { dtc ->
                Surface(shape = RoundedCornerShape(4.dp), color = NeonAmber.copy(alpha = 0.2f)) {
                  Text(
                    text = "Triggered by $dtc",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = NeonAmber,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
              }
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              ff.rpm?.let { FreezeFramePill("RPM", "$it rpm") }
              ff.engineLoadPct?.let { FreezeFramePill("Engine Load", "$it%") }
              ff.coolantTempC?.let { FreezeFramePill("Coolant ECT", "$it°C") }
              ff.mapKpa?.let { FreezeFramePill("MAP", "$it kPa") }
              ff.speedKmh?.let { FreezeFramePill("Vehicle Speed", "$it km/h") }
              ff.shortTermFuelTrimPct?.let { FreezeFramePill("STFT B1", "%+.1f%%".format(Locale.US, it)) }
            }
          }
        }
      }

      // DTC SEARCH BAR & FILTER CHIPS (STATUS + SUBSYSTEM)
      OutlinedTextField(
        value = dtcSearchQuery,
        onValueChange = { dtcSearchQuery = it },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search DTCs") },
        trailingIcon = {
          if (dtcSearchQuery.isNotEmpty()) {
            IconButton(onClick = { dtcSearchQuery = "" }) {
              Icon(Icons.Default.Close, contentDescription = "Clear DTC search")
            }
          }
        },
        placeholder = { Text("Search DTC code (e.g. P0300), description, or ECU...", fontSize = 12.sp) },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("obd_dtc_search_input")
      )

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        FilterChip(
          selected = statusFilter == null && systemFilter == null,
          onClick = {
            statusFilter = null
            systemFilter = null
          },
          label = { Text("All (${readResult.faults.size})", fontSize = 11.sp) }
        )
        DtcStatusKind.entries.forEach { st ->
          val count = readResult.faults.count { it.status == st }
          FilterChip(
            selected = statusFilter == st,
            onClick = { statusFilter = if (statusFilter == st) null else st },
            label = { Text("${st.name.lowercase().replaceFirstChar { it.uppercase() }} ($count)", fontSize = 11.sp) }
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

      val normalizedQuery = dtcSearchQuery.trim()
      val filteredFaults = readResult.faults.filter { dtc ->
        (statusFilter == null || dtc.status == statusFilter) &&
          (systemFilter == null || dtc.system == systemFilter) &&
          (normalizedQuery.isEmpty() ||
            dtc.code.contains(normalizedQuery, ignoreCase = true) ||
            dtc.description.contains(normalizedQuery, ignoreCase = true) ||
            dtc.sourceEcu.contains(normalizedQuery, ignoreCase = true))
      }

      if (filteredFaults.isEmpty()) {
        Card(
          colors = CardDefaults.cardColors(containerColor = NeonEmerald.copy(alpha = 0.1f)),
          border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth().testTag("obd_empty_clean_card")
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(32.dp))
            Column {
              Text(
                text = "No Diagnostic Trouble Codes Present",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = NeonEmerald
              )
              Text(
                text = "MIL OFF • 0 matching Stored, Pending, or Permanent DTCs.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          filteredFaults.forEach { fault ->
            val key = "${fault.status.name}_${fault.code}_${fault.sourceEcu}"
            val isExpanded = expandedFaultKey == key
            ObdFaultCard(
              fault = fault,
              isExpanded = isExpanded,
              onToggleExpand = { expandedFaultKey = if (isExpanded) null else key }
            )
          }
        }
      }

      // EXPANDABLE RAW HEX FRAME BUS LOG
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(10.dp)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showRawLog = !showRawLog }
              .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Raw ELM327 / CAN Bus Frame Log (${readResult.rawFramesHex.size})",
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
              color = CyberCyan
            )
            Icon(
              imageVector = if (showRawLog) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
              contentDescription = "Toggle Raw Bus Log",
              tint = CyberCyan
            )
          }
          AnimatedVisibility(visible = showRawLog) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
              readResult.rawFramesHex.forEach { line ->
                Text(
                  text = line,
                  fontFamily = FontFamily.Monospace,
                  fontSize = 10.sp,
                  color = NeonEmerald
                )
              }
            }
          }
        }
      }
    }
  }

  // SAFETY CONFIRMATION DIALOG BEFORE CLEARING MIL & ALL DTCs
  if (showClearConfirmDialog) {
    val activeCount = readResult?.faults?.size ?: 0
    var safetyAckChecked by remember(showClearConfirmDialog) { mutableStateOf(false) }

    AlertDialog(
      onDismissRequest = { showClearConfirmDialog = false },
      icon = { Icon(Icons.Default.Warning, contentDescription = "Clear DTCs Safety Warning", tint = NeonRose) },
      title = { Text("Clear All Diagnostic Trouble Codes?", fontWeight = FontWeight.Black) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Adapter: ${selectedAdapter?.name ?: "OBDX Pro VT"} (${selectedAdapter?.protocol ?: "Live OBD"})",
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp
          )
          Text(
            text = "Transmits SAE J1979 Mode 04 + UDS 0x14FFFFFF ClearDiagnosticInformation to:",
            fontSize = 12.sp
          )
          Text(
            text = "• Erase all Stored, Pending & Permanent DTC records ($activeCount detected)\n" +
              "• Turn OFF the Check Engine Light (MIL)\n" +
              "• Clear Freeze-Frame telemetry & reset all Emission Readiness Monitors to Incomplete",
            fontSize = 12.sp,
            color = NeonAmber
          )
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = NeonRose.copy(alpha = 0.1f),
            border = BorderStroke(1.dp, NeonRose.copy(alpha = 0.45f)),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { safetyAckChecked = !safetyAckChecked }
              .testTag("checkbox_confirm_clear_obd_safety_row")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Checkbox(
                checked = safetyAckChecked,
                onCheckedChange = { safetyAckChecked = it },
                colors = CheckboxDefaults.colors(checkedColor = NeonRose, checkmarkColor = Color.White),
                modifier = Modifier.testTag("checkbox_confirm_clear_obd_safety")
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
            showClearConfirmDialog = false
            onClearAllFaults()
          },
          enabled = safetyAckChecked,
          colors = ButtonDefaults.buttonColors(containerColor = NeonRose, contentColor = Color.White),
          modifier = Modifier.testTag("btn_confirm_clear_obd")
        ) {
          Text("Reset MIL & Clear All", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showClearConfirmDialog = false },
          modifier = Modifier.testTag("btn_cancel_clear_obd")
        ) {
          Text("Cancel")
        }
      },
      modifier = Modifier.testTag("dialog_confirm_clear_obd")
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GmClass2VpwCard(
  isBusy: Boolean,
  isRunning: Boolean,
  hasLiveAdapter: Boolean,
  progressText: String,
  logLines: List<String>,
  onRunSequence: (label: String, commands: List<String>) -> Unit,
  onStopSequence: () -> Unit,
  onCopyLog: () -> Unit,
  onReadEcm: () -> Unit,
) {
  var showLog by remember { mutableStateOf(false) }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag("gm_class2_vpw_card")
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "GM Class 2 VPW (J1850) & Node 0x98 Sweep",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = CyberCyan)
          )
          Text(
            text = "AT D/AL/H1/S1/TP 2 • Mode 09 (02/04/06) • 2CFE4A 3701–3800",
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        if (logLines.isNotEmpty()) {
          IconButton(
            onClick = onCopyLog,
            modifier = Modifier.testTag("btn_copy_gm_class2_log")
          ) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy GM Class 2 TX/RX log", tint = CyberCyan, modifier = Modifier.size(18.dp))
          }
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        OutlinedButton(
          onClick = {
            onRunSequence(
              "GM Class 2 Init (5 AT)",
              com.example.model.ObdxProtocol.buildGmClass2VpwInitCommands()
            )
          },
          enabled = hasLiveAdapter && !isBusy && !isRunning,
          modifier = Modifier.height(48.dp).testTag("btn_gm_vpw_init_5at")
        ) {
          Text("Init (5 AT)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
          onClick = {
            onRunSequence(
              "Mode 09 Info",
              com.example.model.ObdxProtocol.buildMode09InfoSequence()
            )
          },
          enabled = hasLiveAdapter && !isBusy && !isRunning,
          modifier = Modifier.height(48.dp).testTag("btn_gm_mode09_info")
        ) {
          Text("Mode 09 Info", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
          onClick = {
            showLog = true
            onRunSequence(
              "Node 98 2CFE4A Sweep",
              com.example.model.ObdxProtocol.buildGmClass2DynamicReadRangeCommands()
            )
          },
          enabled = hasLiveAdapter && !isBusy && !isRunning,
          modifier = Modifier.height(48.dp).testTag("btn_gm_node98_sweep")
        ) {
          Text("2CFE4A 3701–3800", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        Button(
          onClick = {
            showLog = true
            onRunSequence(
              "GM Class 2 Full (267)",
              com.example.model.ObdxProtocol.buildGmClass2VpwFullSequence()
            )
          },
          enabled = hasLiveAdapter && !isBusy && !isRunning,
          colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
          modifier = Modifier.height(48.dp).testTag("btn_gm_vpw_run_all")
        ) {
          Text("Run All (267)", fontSize = 12.sp, fontWeight = FontWeight.Black)
        }

        Button(
          onClick = onReadEcm,
          enabled = !isBusy && !isRunning,
          colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
          modifier = Modifier.height(48.dp).testTag("btn_gm_card_ecm_read")
        ) {
          Icon(Icons.Default.Download, contentDescription = "ECM Read", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("ECM Read", fontSize = 12.sp, fontWeight = FontWeight.Black)
        }

        if (isRunning) {
          Button(
            onClick = onStopSequence,
            colors = ButtonDefaults.buttonColors(containerColor = NeonRose, contentColor = Color.White),
            modifier = Modifier.height(48.dp).testTag("btn_gm_vpw_stop")
          ) {
            Text("Stop", fontSize = 12.sp, fontWeight = FontWeight.Black)
          }
        }
      }

      if (isRunning) {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
          color = CyberCyan
        )
      }

      if (progressText.isNotBlank()) {
        Text(
          text = progressText,
          fontSize = 11.sp,
          fontFamily = FontFamily.Monospace,
          color = if (isRunning) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      if (logLines.isNotEmpty()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { showLog = !showLog }
            .padding(vertical = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Live TX/RX Log (${logLines.size})",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = CyberCyan
          )
          Icon(
            imageVector = if (showLog) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = "Toggle GM Class 2 log",
            tint = CyberCyan
          )
        }
        AnimatedVisibility(visible = showLog) {
          Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(8.dp)
          ) {
            logLines.takeLast(80).forEach { line ->
              Text(
                text = line,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = NeonEmerald
              )
            }
          }
        }
      }
    }
  }
}

private enum class ReadinessFilter(val label: String, val key: String) {
  ALL("All", "all"),
  PASS("Pass", "pass"),
  FAIL("Fail / Inc", "fail"),
  CONTINUOUS("Continuous", "continuous"),
  NON_CONTINUOUS("Non-Continuous", "non_continuous"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadinessMonitorsVisualCard(
  monitors: List<ReadinessMonitorStatus>,
  modifier: Modifier = Modifier,
) {
  var selectedFilter by remember { mutableStateOf(ReadinessFilter.ALL) }

  val supported = monitors.filter { it.isSupported }
  val readyCount = supported.count { it.isReady }
  val failCount = supported.size - readyCount
  val contSupported = supported.filter { it.category.equals("Continuous", ignoreCase = true) }
  val contReady = contSupported.count { it.isReady }
  val nonContSupported = supported.filter { !it.category.equals("Continuous", ignoreCase = true) }
  val nonContReady = nonContSupported.count { it.isReady }

  val ratio = if (supported.isEmpty()) 0f else readyCount.toFloat() / supported.size.toFloat()
  val animatedProgress by animateFloatAsState(
    targetValue = ratio,
    animationSpec = tween(durationMillis = 480),
    label = "readiness_progress_anim"
  )
  val overallColor = when {
    ratio >= 0.99f -> NeonEmerald
    ratio >= 0.5f -> NeonAmber
    else -> NeonRose
  }

  val filteredMonitors = remember(monitors, selectedFilter) {
    when (selectedFilter) {
      ReadinessFilter.ALL -> monitors
      ReadinessFilter.PASS -> monitors.filter { it.isSupported && it.isReady }
      ReadinessFilter.FAIL -> monitors.filter { it.isSupported && !it.isReady }
      ReadinessFilter.CONTINUOUS -> monitors.filter { it.category.equals("Continuous", ignoreCase = true) }
      ReadinessFilter.NON_CONTINUOUS -> monitors.filter { !it.category.equals("Continuous", ignoreCase = true) }
    }
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, overallColor.copy(alpha = 0.55f)),
    modifier = modifier.testTag("readiness_monitors_section")
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      // Visual Radial Dashboard Summary Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(78.dp)
        ) {
          CircularProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
              .fillMaxSize()
              .testTag("readiness_summary_ring"),
            color = overallColor,
            trackColor = overallColor.copy(alpha = 0.16f),
            strokeWidth = 7.dp,
            strokeCap = StrokeCap.Round,
          )
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "${(ratio * 100).toInt()}%",
              fontSize = 16.sp,
              fontWeight = FontWeight.Black,
              fontFamily = FontFamily.Monospace,
              color = overallColor
            )
            Text(
              text = "$readyCount/${supported.size}",
              fontSize = 10.sp,
              fontFamily = FontFamily.Monospace,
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
              text = "I/M Readiness Dashboard",
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
              color = CyberCyan
            )
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = overallColor.copy(alpha = 0.18f),
              border = BorderStroke(1.dp, overallColor)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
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
                  text = if (failCount == 0) "ALL PASS" else "$failCount INC",
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Black,
                  color = overallColor
                )
              }
            }
          }

          Text(
            text = "Mode 01 PID 01 • $readyCount Passed • $failCount Incomplete / Fail",
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = overallColor,
            fontWeight = FontWeight.SemiBold
          )

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Cont: $contReady/${contSupported.size}",
              fontSize = 10.sp,
              fontFamily = FontFamily.Monospace,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
              text = "Non-Cont: $nonContReady/${nonContSupported.size}",
              fontSize = 10.sp,
              fontFamily = FontFamily.Monospace,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp))
              .testTag("readiness_progress_bar"),
            color = overallColor,
            trackColor = overallColor.copy(alpha = 0.16f),
            strokeCap = StrokeCap.Round,
          )
        }
      }

      // Status & Category Filter Chips
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        ReadinessFilter.entries.forEach { filter ->
          val chipCount = when (filter) {
            ReadinessFilter.ALL -> monitors.size
            ReadinessFilter.PASS -> readyCount
            ReadinessFilter.FAIL -> failCount
            ReadinessFilter.CONTINUOUS -> monitors.count { it.category.equals("Continuous", ignoreCase = true) }
            ReadinessFilter.NON_CONTINUOUS -> monitors.count { !it.category.equals("Continuous", ignoreCase = true) }
          }
          val chipAccent = when (filter) {
            ReadinessFilter.PASS -> NeonEmerald
            ReadinessFilter.FAIL -> NeonRose
            else -> CyberCyan
          }
          FilterChip(
            selected = selectedFilter == filter,
            onClick = { selectedFilter = filter },
            label = {
              Text(
                text = "${filter.label} ($chipCount)",
                fontSize = 11.sp,
                fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Medium
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = chipAccent.copy(alpha = 0.18f),
              selectedLabelColor = chipAccent
            ),
            modifier = Modifier.testTag("readiness_filter_${filter.key}")
          )
        }
      }

      // Per-Monitor Circular Progress Indicator Grid
      if (filteredMonitors.isEmpty()) {
        Text(
          text = "No readiness monitors match the \"${selectedFilter.label}\" filter.",
          fontSize = 12.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 8.dp)
        )
      } else {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          filteredMonitors.forEach { monitor ->
            androidx.compose.runtime.key(monitor.name) {
            val slug = monitor.name.lowercase(Locale.US).replace(" ", "_")
            val itemColor = when {
              !monitor.isSupported -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
              monitor.isReady -> NeonEmerald
              else -> NeonRose
            }
            val targetItemProgress = when {
              !monitor.isSupported -> 0f
              monitor.isReady -> 1.0f
              else -> 0.32f
            }
            val animatedItemProgress by animateFloatAsState(
              targetValue = targetItemProgress,
              animationSpec = tween(durationMillis = 420),
              label = "readiness_item_ring_$slug"
            )
            val statusLabel = when {
              !monitor.isSupported -> "N/A"
              monitor.isReady -> "PASS"
              else -> "FAIL / INC"
            }
            val statusIcon = when {
              !monitor.isSupported -> Icons.Default.RemoveCircleOutline
              monitor.isReady -> Icons.Default.CheckCircle
              else -> Icons.Default.Cancel
            }

            Surface(
              shape = RoundedCornerShape(10.dp),
              color = itemColor.copy(alpha = 0.08f),
              border = BorderStroke(1.dp, itemColor.copy(alpha = 0.45f)),
              modifier = Modifier
                .widthIn(min = 142.dp, max = 168.dp)
                .testTag("readiness_item_$slug")
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.size(58.dp)
                ) {
                  CircularProgressIndicator(
                    progress = { animatedItemProgress },
                    modifier = Modifier
                      .fillMaxSize()
                      .testTag("readiness_ring_$slug"),
                    color = itemColor,
                    trackColor = itemColor.copy(alpha = 0.16f),
                    strokeWidth = 5.dp,
                    strokeCap = StrokeCap.Round,
                  )
                  Icon(
                    imageVector = statusIcon,
                    contentDescription = "${monitor.name} $statusLabel",
                    tint = itemColor,
                    modifier = Modifier.size(22.dp)
                  )
                }

                Text(
                  text = monitor.name,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                  maxLines = 2,
                  minLines = 2,
                  overflow = TextOverflow.Ellipsis
                )

                Text(
                  text = monitor.category,
                  fontSize = 9.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1
                )

                Surface(
                  shape = RoundedCornerShape(4.dp),
                  color = itemColor.copy(alpha = 0.16f),
                  border = BorderStroke(1.dp, itemColor.copy(alpha = 0.5f))
                ) {
                  Text(
                    text = statusLabel,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    color = itemColor,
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
}

@Composable
private fun FreezeFramePill(label: String, value: String) {
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f))
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = CyberCyan)
    }
  }
}

@Composable
private fun ObdFaultCard(
  fault: ObdFaultCode,
  isExpanded: Boolean,
  onToggleExpand: () -> Unit,
) {
  val statusColor = when (fault.status) {
    DtcStatusKind.STORED -> NeonRose
    DtcStatusKind.PENDING -> NeonAmber
    DtcStatusKind.PERMANENT -> Color(0xFFA855F7)
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onToggleExpand)
      .testTag("obd_fault_card_${fault.code}")
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(statusColor)
          )
          Text(
            text = fault.code,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 16.sp,
            color = statusColor
          )
          Surface(
            shape = RoundedCornerShape(4.dp),
            color = statusColor.copy(alpha = 0.18f)
          ) {
            Text(
              text = fault.status.label,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = statusColor,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
          }
        }
        Text(
          text = fault.sourceEcu,
          fontSize = 10.sp,
          fontFamily = FontFamily.Monospace,
          color = CyberCyan
        )
      }

      Text(
        text = fault.description,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
      )

      if (fault.freezeFrameHint.isNotBlank()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = if (isExpanded) "Freeze-Frame Context:" else "Tap for Freeze-Frame Hint",
            fontSize = 10.sp,
            color = CyberCyan,
            fontWeight = FontWeight.SemiBold
          )
          Icon(
            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = "Expand Freeze-Frame Hint",
            tint = CyberCyan,
            modifier = Modifier.size(16.dp)
          )
        }
        AnimatedVisibility(visible = isExpanded) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = fault.freezeFrameHint,
              fontSize = 11.sp,
              fontFamily = FontFamily.Monospace,
              color = NeonAmber,
              modifier = Modifier.padding(8.dp)
            )
          }
        }
      }
    }
  }
}
