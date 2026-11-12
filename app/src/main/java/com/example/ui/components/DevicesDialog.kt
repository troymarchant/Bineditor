package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.model.ConnectedHardwareDevice
import com.example.model.DeviceConnectionType
import com.example.model.DeviceManager
import com.example.model.FlashProgress
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import kotlinx.coroutines.launch

@Composable
fun DevicesDialog(
  currentBinaryData: ByteArray,
  onBinaryReadFromDevice: (ByteArray, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var activeTab by remember { mutableIntStateOf(0) } // 0: USB, 1: Bluetooth
  var usbDevices by remember { mutableStateOf<List<ConnectedHardwareDevice>>(emptyList()) }
  var btDevices by remember { mutableStateOf<List<ConnectedHardwareDevice>>(emptyList()) }
  var selectedDevice by remember { mutableStateOf<ConnectedHardwareDevice?>(null) }

  var flashProgress by remember { mutableStateOf<FlashProgress?>(null) }
  var isFlashingOrReading by remember { mutableStateOf(false) }

  // Bluetooth permission launcher
  val btPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions()
  ) { perms ->
    btDevices = DeviceManager.scanBluetoothDevices(context)
  }

  fun refreshDevices() {
    usbDevices = DeviceManager.scanUsbDevices(context)
    btDevices = DeviceManager.scanBluetoothDevices(context)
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
    }
  }

  // Pre-seed default device if physical hardware is unattached in emulator
  val demoUsbDevice = remember {
    ConnectedHardwareDevice(
      id = "usb_demo_flashscan",
      name = "EFILive FlashScan V3 (USB OTG)",
      type = DeviceConnectionType.USB,
      addressOrPath = "/dev/bus/usb/001/002",
      vendorId = 0x0403,
      productId = 0xFA48,
      protocol = "CAN 500kbps (ISO 15765-4)",
      isEfiLiveOrHptDongle = true
    )
  }

  val demoBtDevice = remember {
    ConnectedHardwareDevice(
      id = "bt_demo_autocal",
      name = "AutoCal V3 / OBDLink MX+ (Bluetooth)",
      type = DeviceConnectionType.BLUETOOTH,
      addressOrPath = "00:1E:C0:AB:89:42",
      protocol = "VPW J1850 / CAN 11-bit",
      isEfiLiveOrHptDongle = true
    )
  }

  val displayUsbList = if (usbDevices.isNotEmpty()) usbDevices else listOf(demoUsbDevice)
  val displayBtList = if (btDevices.isNotEmpty()) btDevices else listOf(demoBtDevice)

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("devices_dialog"),
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Tune, contentDescription = null, tint = CyberCyan)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Hardware Interfaces")
        }
        IconButton(onClick = { refreshDevices() }) {
          Icon(Icons.Default.Refresh, contentDescription = "Scan for hardware")
        }
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Connect via USB OTG or Bluetooth to read or write binary calibration images directly from vehicle ECUs or embedded controllers.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        // USB / Bluetooth Tabs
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

        Spacer(modifier = Modifier.height(10.dp))

        // Device List
        val currentList = if (activeTab == 0) displayUsbList else displayBtList
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(160.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          items(currentList) { dev ->
            val isSelected = selectedDevice?.id == dev.id
            DeviceItemCard(
              device = dev,
              isSelected = isSelected,
              onClick = { selectedDevice = dev }
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Flashing or Reading Progress
        if (isFlashingOrReading && flashProgress != null) {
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
                  text = flashProgress!!.statusText,
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = CyberCyan),
                  maxLines = 1
                )
                Text(
                  text = "%.0f%%".format(flashProgress!!.progressPercent * 100),
                  style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                )
              }
              Spacer(modifier = Modifier.height(6.dp))
              LinearProgressIndicator(
                progress = { flashProgress!!.progressPercent.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = if (flashProgress!!.isComplete) NeonEmerald else CyberCyan
              )
            }
          }
        }

        // Action Buttons: Read & Write
        selectedDevice?.let { dev ->
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            FilledTonalButton(
              onClick = {
                isFlashingOrReading = true
                coroutineScope.launch {
                  DeviceManager.readBinaryStream(dev, 512).collect { (prog, bytes) ->
                    flashProgress = prog
                    if (prog.isComplete && bytes != null) {
                      isFlashingOrReading = false
                      onBinaryReadFromDevice(bytes, "ECU_Dump_${dev.name.replace(" ", "_")}.bin")
                      onDismiss()
                    }
                  }
                }
              },
              enabled = !isFlashingOrReading,
              modifier = Modifier.weight(1f).testTag("button_read_from_device")
            ) {
              Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.height(16.dp).padding(end = 4.dp))
              Text("Read Flash", fontSize = 11.sp)
            }

            Button(
              onClick = {
                isFlashingOrReading = true
                coroutineScope.launch {
                  DeviceManager.writeBinaryStream(dev, currentBinaryData).collect { prog ->
                    flashProgress = prog
                    if (prog.isComplete) {
                      isFlashingOrReading = false
                    }
                  }
                }
              },
              enabled = !isFlashingOrReading,
              colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
              modifier = Modifier.weight(1f).testTag("button_write_to_device")
            ) {
              Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.height(16.dp).padding(end = 4.dp))
              Text("Write Flash", fontSize = 11.sp, color = Color.Black)
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close")
      }
    }
  )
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
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Icon(
          if (device.type == DeviceConnectionType.USB) Icons.Default.Usb else Icons.Default.Bluetooth,
          contentDescription = null,
          tint = if (isSelected) CyberCyan else MaterialTheme.colorScheme.primary,
          modifier = Modifier.height(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
          Text(
            text = device.name,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1
          )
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
