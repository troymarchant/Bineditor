package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ConnectedHardwareDevice
import com.example.model.DeviceConnectionType
import com.example.model.DeviceManager
import com.example.model.EcmFlashProtocol
import com.example.model.EcmOperationMode
import com.example.model.EcmTargetProfile
import com.example.model.EcmWriteScope
import com.example.model.EcuFamily
import com.example.model.FlashProgress
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun DevicesDialog(
  currentBinaryData: ByteArray,
  ecuFamily: EcuFamily = EcuFamily.GENERIC,
  obdxVpw4xEnabled: Boolean = true,
  obdxMaxBlockBytes: Int = 4096,
  confirmBeforeFlashWrite: Boolean = true,
  initialOperationMode: EcmOperationMode = EcmOperationMode.READ_ECM,
  onAutoFixChecksums: () -> Unit = {},
  onBinaryReadFromDevice: (ByteArray, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var operationMode by remember(initialOperationMode) { mutableStateOf(initialOperationMode) }
  var selectedProfile by remember(ecuFamily, currentBinaryData.size) {
    mutableStateOf(EcmFlashProtocol.suggestEcmProfile(ecuFamily, currentBinaryData.size))
  }
  var writeScope by remember { mutableStateOf(EcmWriteScope.CALIBRATION_ONLY) }
  var customSeedKeyHex by remember { mutableStateOf("") }

  var activeTab by remember { mutableIntStateOf(0) } // 0: USB, 1: Bluetooth
  var usbDevices by remember { mutableStateOf<List<ConnectedHardwareDevice>>(emptyList()) }
  var btDevices by remember { mutableStateOf<List<ConnectedHardwareDevice>>(emptyList()) }
  var selectedDevice by remember { mutableStateOf<ConnectedHardwareDevice?>(null) }
  var deviceSearchQuery by remember { mutableStateOf("") }
  var isDiscoveringBt by remember { mutableStateOf(false) }
  var isAutoConnectingObdx by remember { mutableStateOf(false) }
  var obdxBannerText by remember { mutableStateOf<String?>(null) }
  var obdxStatusIsError by remember { mutableStateOf(false) }
  var btDiscoveryJob by remember { mutableStateOf<Job?>(null) }

  var startAddressHex by remember { mutableStateOf("0x000000") }
  var readLengthBytes by remember { mutableIntStateOf(4096) }
  var verifyAfterWrite by remember { mutableStateOf(true) }

  var flashProgress by remember { mutableStateOf<FlashProgress?>(null) }
  var isFlashingOrReading by remember { mutableStateOf(false) }
  var awaitingFlashConfirm by remember { mutableStateOf(false) }

  fun refreshDevices() {
    usbDevices = DeviceManager.scanUsbDevices(context)
    btDevices = DeviceManager.scanBluetoothDevices(context)
  }

  fun runAutoConnectObdx() {
    if (isAutoConnectingObdx) return
    isAutoConnectingObdx = true
    coroutineScope.launch {
      val autoRes = DeviceManager.findAndAutoConnectObdxProVt(context)
      usbDevices = autoRes.foundDevices.filter { it.type == DeviceConnectionType.USB }
      btDevices = autoRes.foundDevices.filter { it.type == DeviceConnectionType.BLUETOOTH }
      autoRes.connectedDevice?.let { liveDev ->
        selectedDevice = liveDev
        activeTab = if (liveDev.type == DeviceConnectionType.BLUETOOTH) 1 else 0
      }
      obdxBannerText = autoRes.statusMessage
      obdxStatusIsError = autoRes.isError
      isAutoConnectingObdx = false
    }
  }

  val btPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions()
  ) { _ ->
    refreshDevices()
    runAutoConnectObdx()
  }

  LaunchedEffect(Unit) {
    refreshDevices()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      btPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.BLUETOOTH_CONNECT,
          Manifest.permission.BLUETOOTH_SCAN
        )
      )
    } else {
      runAutoConnectObdx()
    }
  }

  fun startBluetoothSearch() {
    btDiscoveryJob?.cancel()
    isDiscoveringBt = true
    btDiscoveryJob = coroutineScope.launch {
      DeviceManager.discoverBluetoothDevicesFlow(context).collect { (discovered, scanning) ->
        btDevices = discovered
        isDiscoveringBt = scanning
      }
    }
  }

  val displayUsbList = DeviceManager.filterHardwareDevices(usbDevices, deviceSearchQuery)
  val displayBtList = DeviceManager.filterHardwareDevices(btDevices, deviceSearchQuery)
  val parsedStartAddr = startAddressHex.trim().removePrefix("0x").removePrefix("0X").toIntOrNull(16) ?: 0

  val writePayloadSlice: ByteArray = remember(currentBinaryData, writeScope, selectedProfile) {
    if (writeScope == EcmWriteScope.CALIBRATION_ONLY &&
      selectedProfile.calStartAddress > 0 &&
      selectedProfile.calStartAddress + selectedProfile.calLength <= currentBinaryData.size
    ) {
      currentBinaryData.copyOfRange(
        selectedProfile.calStartAddress,
        selectedProfile.calStartAddress + selectedProfile.calLength
      )
    } else {
      currentBinaryData
    }
  }
  val effectiveWriteStartAddr = if (
    writeScope == EcmWriteScope.CALIBRATION_ONLY &&
    selectedProfile.calStartAddress > 0 &&
    selectedProfile.calStartAddress + selectedProfile.calLength <= currentBinaryData.size
  ) {
    selectedProfile.calStartAddress
  } else {
    parsedStartAddr
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      tonalElevation = 6.dp,
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .widthIn(max = 600.dp)
        .padding(12.dp)
        .testTag("devices_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        // Title Bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Tune, contentDescription = null, tint = CyberCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "Read / Write ECM",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "VXDIAG VCX Nano (Primary) • OBDX Pro VT • J2534",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  color = CyberCyan
                )
              )
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { refreshDevices() },
              modifier = Modifier.minimumInteractiveComponentSize()
            ) {
              Icon(Icons.Default.Refresh, contentDescription = "Scan for ECM adapters")
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.minimumInteractiveComponentSize()
            ) {
              Icon(Icons.Default.Close, contentDescription = "Close Read / Write ECM")
            }
          }
        }

        // Operation Mode Selector: Read ECM vs Write ECM
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          FilterChip(
            selected = operationMode == EcmOperationMode.READ_ECM,
            onClick = { operationMode = EcmOperationMode.READ_ECM },
            label = { Text("Read ECM", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.height(16.dp)) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan.copy(alpha = 0.25f)),
            modifier = Modifier.weight(1f).testTag("ecm_mode_read")
          )
          FilterChip(
            selected = operationMode == EcmOperationMode.WRITE_ECM,
            onClick = { operationMode = EcmOperationMode.WRITE_ECM },
            label = { Text("Write ECM", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.height(16.dp)) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonEmerald.copy(alpha = 0.25f)),
            modifier = Modifier.weight(1f).testTag("ecm_mode_write")
          )
        }

        // Target ECM Profile Chips
        Text(
          text = "ECM CONTROLLER PROFILE",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = CyberCyan)
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          EcmTargetProfile.entries.forEach { profile ->
            FilterChip(
              selected = selectedProfile == profile,
              onClick = {
                selectedProfile = profile
                startAddressHex = "0x%06X".format(Locale.US, profile.defaultStartAddress)
                readLengthBytes = profile.defaultReadLength
              },
              label = { Text(profile.shortTag, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
              modifier = Modifier.testTag("ecm_profile_${profile.name.lowercase(Locale.US)}")
            )
          }
        }
        Text(
          text = "${selectedProfile.label} • Header ${selectedProfile.txHeader} -> ${selectedProfile.rxFilter} • ${selectedProfile.description}",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        )

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(CyberCyan.copy(alpha = 0.1f))
            .border(1.dp, CyberCyan.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
          Text(
            text = "VPW 4x: ${if (obdxVpw4xEnabled) "ON" else "OFF"} • Frame Cap: ${obdxMaxBlockBytes}B • Live Adapters: ${usbDevices.size} USB / ${btDevices.size} BT",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              color = CyberCyan,
              fontSize = 10.sp
            )
          )
        }

        Button(
          onClick = { runAutoConnectObdx() },
          enabled = !isAutoConnectingObdx && !isFlashingOrReading,
          colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_devices_auto_connect_obdx")
        ) {
          if (isAutoConnectingObdx) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(16.dp).width(16.dp), color = Color.Black)
          } else {
            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.height(16.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (isAutoConnectingObdx) "Probing VCX Nano / Adapter..." else "Find & Auto-Connect VCX Nano / OBDX",
            fontWeight = FontWeight.Black,
            fontSize = 11.sp
          )
        }

        obdxBannerText?.let { banner ->
          Text(
            text = banner,
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = if (obdxStatusIsError) NeonAmber else NeonEmerald
            ),
            maxLines = 2
          )
        }

        // Transport Tabs
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          FilterChip(
            selected = activeTab == 0,
            onClick = { activeTab = 0 },
            label = { Text("USB OTG (${displayUsbList.size})", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.height(14.dp)) },
            modifier = Modifier.weight(1f)
          )
          FilterChip(
            selected = activeTab == 1,
            onClick = { activeTab = 1 },
            label = { Text("Bluetooth (${displayBtList.size})", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.height(14.dp)) },
            modifier = Modifier.weight(1f)
          )
        }

        // Search & Filter Hardware / Bluetooth Devices
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = deviceSearchQuery,
            onValueChange = { deviceSearchQuery = it },
            placeholder = { Text("Search adapters, MAC or protocol...", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan) },
            trailingIcon = {
              if (deviceSearchQuery.isNotEmpty()) {
                IconButton(onClick = { deviceSearchQuery = "" }) {
                  Icon(Icons.Default.Close, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("device_search_input")
          )
          if (activeTab == 1) {
            FilledTonalButton(
              onClick = { startBluetoothSearch() },
              colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.2f)),
              modifier = Modifier.heightIn(min = 48.dp).testTag("btn_bt_discover_nearby")
            ) {
              if (isDiscoveringBt) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(16.dp).width(16.dp), color = CyberCyan)
              } else {
                Icon(Icons.Default.BluetoothSearching, contentDescription = "Search Nearby Bluetooth", tint = CyberCyan)
              }
              Spacer(modifier = Modifier.width(4.dp))
              Text(if (isDiscoveringBt) "Scanning" else "Scan BT", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
            }
          }
        }

        val currentList = if (activeTab == 0) displayUsbList else displayBtList
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(135.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          items(currentList) { dev ->
            val isSelected = selectedDevice?.id == dev.id
            DeviceItemCard(
              device = dev,
              isSelected = isSelected,
              onClick = {
                selectedDevice = dev
                awaitingFlashConfirm = false
              }
            )
          }
          if (currentList.isEmpty()) {
            item {
              Text(
                text = if (deviceSearchQuery.isBlank()) {
                  "No live ${if (activeTab == 0) "USB OTG" else "Bluetooth"} hardware detected. Plug in USB OTG (VCX Nano / OBDX Pro VT) or pair Bluetooth, then tap Refresh."
                } else {
                  "No matching hardware adapters for '$deviceSearchQuery'."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp)
              )
            }
          }
        }

        // Address, ECM Read Size, and Write Scope Controls
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          OutlinedTextField(
            value = startAddressHex,
            onValueChange = { startAddressHex = it },
            label = { Text("Start Addr") },
            singleLine = true,
            modifier = Modifier.width(116.dp).testTag("device_start_addr_input")
          )
          if (operationMode == EcmOperationMode.READ_ECM) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())
            ) {
              listOf(
                512 to "512B",
                4096 to "4KB",
                65536 to "64KB",
                524288 to "512KB",
                1048576 to "1MB",
                2097152 to "2MB",
              ).forEach { (sz, label) ->
                FilterChip(
                  selected = readLengthBytes == sz,
                  onClick = { readLengthBytes = sz },
                  label = { Text(label, fontSize = 10.sp) }
                )
              }
            }
          } else {
            Row(
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())
            ) {
              EcmWriteScope.entries.forEach { scope ->
                FilterChip(
                  selected = writeScope == scope,
                  onClick = { writeScope = scope },
                  label = { Text(scope.label, fontSize = 10.sp) },
                  modifier = Modifier.testTag("ecm_write_scope_${scope.name.lowercase(Locale.US)}")
                )
              }
            }
          }
        }

        if (operationMode == EcmOperationMode.WRITE_ECM) {
          OutlinedTextField(
            value = customSeedKeyHex,
            onValueChange = { customSeedKeyHex = it },
            label = { Text("Optional Security Seed-Key Override (Hex, blank = Auto)") },
            placeholder = { Text("e.g. A4 B2 (leave blank for standard transform)", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ecm_seed_key_input")
          )
          Text(
            text = "Ready to write ECM: ${writePayloadSlice.size} B (${writeScope.label}) @ 0x%06X".format(
              Locale.US,
              effectiveWriteStartAddr
            ),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              color = NeonEmerald
            )
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = verifyAfterWrite, onCheckedChange = { verifyAfterWrite = it })
          Text("Verify CRC32 readback after ECM write", style = MaterialTheme.typography.bodySmall)
        }

        // Progress Card
        if (flashProgress != null && (isFlashingOrReading || flashProgress!!.isComplete)) {
          val fp = flashProgress!!
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text(
                  text = fp.statusText,
                  style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (fp.isError) NeonRose else CyberCyan
                  ),
                  modifier = Modifier.weight(1f),
                  maxLines = 2
                )
                Text(
                  text = "%.0f%%".format(Locale.US, fp.progressPercent * 100),
                  style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                )
              }
              Spacer(modifier = Modifier.height(6.dp))
              LinearProgressIndicator(
                progress = { fp.progressPercent.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = when {
                  fp.isError -> NeonRose
                  fp.isComplete -> NeonEmerald
                  else -> CyberCyan
                }
              )
            }
          }
        }

        val activeDevice = selectedDevice
        val configuredDevice = activeDevice?.let { dev ->
          dev.copy(
            supportsVpw4x = dev.supportsVpw4x && obdxVpw4xEnabled,
            maxBlockBytes = minOf(dev.maxBlockBytes, obdxMaxBlockBytes)
          )
        }

        fun launchWriteEcm() {
          val dev = configuredDevice ?: return
          awaitingFlashConfirm = false
          isFlashingOrReading = true
          coroutineScope.launch {
            DeviceManager.writeBinaryStream(
              device = dev,
              data = writePayloadSlice,
              startAddress = effectiveWriteStartAddr,
              verifyAfterWrite = verifyAfterWrite,
              context = context,
              ecmProfile = selectedProfile,
              customSeedKeyHex = customSeedKeyHex,
            ).collect { prog ->
              flashProgress = prog
              if (prog.isComplete || prog.isError) {
                isFlashingOrReading = false
              }
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          FilledTonalButton(
            onClick = {
              val dev = configuredDevice ?: return@FilledTonalButton
              operationMode = EcmOperationMode.READ_ECM
              isFlashingOrReading = true
              coroutineScope.launch {
                DeviceManager.readBinaryStream(
                  device = dev,
                  totalBytes = readLengthBytes,
                  startAddress = parsedStartAddr,
                  context = context,
                  ecmProfile = selectedProfile,
                ).collect { (prog, bytes) ->
                  flashProgress = prog
                  if (prog.isComplete || prog.isError) {
                    isFlashingOrReading = false
                    if (!prog.isError && bytes != null) {
                      onBinaryReadFromDevice(
                        bytes,
                        "ECM_${selectedProfile.shortTag.replace(Regex("[^A-Za-z0-9]+"), "_")}.bin"
                      )
                      onDismiss()
                    }
                  }
                }
              }
            },
            enabled = configuredDevice != null && !isFlashingOrReading,
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (operationMode == EcmOperationMode.READ_ECM) CyberCyan else MaterialTheme.colorScheme.surfaceVariant,
              contentColor = if (operationMode == EcmOperationMode.READ_ECM) Color.Black else MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("button_read_from_device")
          ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.height(16.dp).padding(end = 4.dp))
            Text("Read ECM", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }

          Button(
            onClick = {
              operationMode = EcmOperationMode.WRITE_ECM
              if (confirmBeforeFlashWrite) {
                awaitingFlashConfirm = true
              } else {
                launchWriteEcm()
              }
            },
            enabled = configuredDevice != null && writePayloadSlice.isNotEmpty() && !isFlashingOrReading,
            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("button_write_to_device")
          ) {
            Icon(Icons.Default.Upload, contentDescription = null, tint = Color.Black, modifier = Modifier.height(16.dp).padding(end = 4.dp))
            Text("Write ECM", fontSize = 12.sp, color = Color.Black, fontWeight = FontWeight.Bold)
          }
        }

        if (configuredDevice == null) {
          Text(
            text = "Select a connected USB OTG or Bluetooth adapter above to Read or Write ECM.",
            style = MaterialTheme.typography.labelSmall.copy(color = NeonAmber)
          )
        }

        if (awaitingFlashConfirm && configuredDevice != null && !isFlashingOrReading) {
          WriteConfirmationDialog(
            targetDevice = configuredDevice,
            binaryData = writePayloadSlice,
            startAddress = effectiveWriteStartAddr,
            ecuFamily = ecuFamily,
            onAutoFixChecksums = onAutoFixChecksums,
            onConfirmFlash = { launchWriteEcm() },
            onDismiss = { awaitingFlashConfirm = false }
          )
        }
      }
    }
  }
}

@Composable
private fun DeviceItemCard(
  device: ConnectedHardwareDevice,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  val borderColor = if (isSelected) CyberCyan else MaterialTheme.colorScheme.outline
  val bgColor = if (isSelected) CyberCyan.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface

  ElevatedCard(
    shape = RoundedCornerShape(8.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = bgColor),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, borderColor, RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
      .testTag("device_item_${device.id}")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Icon(
          when (device.type) {
            DeviceConnectionType.USB, DeviceConnectionType.COM_SERIAL -> Icons.Default.Usb
            DeviceConnectionType.J2534_PASSTHRU -> Icons.Default.Tune
            DeviceConnectionType.BLUETOOTH -> Icons.Default.Bluetooth
          },
          contentDescription = null,
          tint = if (isSelected) CyberCyan else MaterialTheme.colorScheme.primary,
          modifier = Modifier.height(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = device.name,
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
              maxLines = 1,
              modifier = Modifier.weight(1f, fill = false)
            )
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (device.isPhysicalLiveDevice) NeonEmerald.copy(alpha = 0.2f) else NeonAmber.copy(alpha = 0.2f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
              Text(
                text = if (device.isPhysicalLiveDevice) "LIVE" else "OFFLINE",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold,
                  color = if (device.isPhysicalLiveDevice) NeonEmerald else NeonAmber,
                  fontSize = 8.sp
                )
              )
            }
          }
          Text(
            text = "${device.protocol} | ${device.addressOrPath}",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 9.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            maxLines = 1
          )
        }
      }
      if (isSelected) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(16.dp))
      }
    }
  }
}
