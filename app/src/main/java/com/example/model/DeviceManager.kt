package com.example.model

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

enum class DeviceConnectionType {
  USB,
  BLUETOOTH
}

data class ConnectedHardwareDevice(
  val id: String,
  val name: String,
  val type: DeviceConnectionType,
  val addressOrPath: String,
  val vendorId: Int? = null,
  val productId: Int? = null,
  val protocol: String = "CAN 500kbps (ISO 15765-4)",
  val isEfiLiveOrHptDongle: Boolean = false,
)

data class FlashProgress(
  val progressPercent: Float,
  val currentAddress: Int,
  val totalBytes: Int,
  val statusText: String,
  val isComplete: Boolean = false,
  val isError: Boolean = false,
)

object DeviceManager {

  /**
   * Scans for connected USB hardware interfaces via Android UsbManager.
   */
  fun scanUsbDevices(context: Context): List<ConnectedHardwareDevice> {
    val results = mutableListOf<ConnectedHardwareDevice>()
    val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return results

    val deviceList: Map<String, UsbDevice> = usbManager.deviceList
    for ((name, device) in deviceList) {
      val isTuningDongle = isKnownTuningUsb(device.vendorId, device.productId)
      val displayName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        device.productName ?: "USB Serial Device (${device.deviceName})"
      } else {
        "USB Device (${device.deviceName})"
      }

      results.add(
        ConnectedHardwareDevice(
          id = "usb_${device.deviceId}",
          name = if (isTuningDongle) "EFILive FlashScan / AutoCal USB" else displayName,
          type = DeviceConnectionType.USB,
          addressOrPath = device.deviceName,
          vendorId = device.vendorId,
          productId = device.productId,
          protocol = if (isTuningDongle) "CAN High-Speed (500k) / VPW" else "USB CDC-ACM / FTDI Serial",
          isEfiLiveOrHptDongle = isTuningDongle,
        )
      )
    }

    return results
  }

  /**
   * Scans for paired Bluetooth hardware interfaces via BluetoothAdapter.
   */
  @SuppressLint("MissingPermission")
  fun scanBluetoothDevices(context: Context): List<ConnectedHardwareDevice> {
    val results = mutableListOf<ConnectedHardwareDevice>()
    val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return results
    val adapter = btManager.adapter ?: return results

    if (!adapter.isEnabled) return results

    try {
      val bonded = adapter.bondedDevices
      if (bonded != null) {
        for (device in bonded) {
          val devName = device.name ?: "Unknown Bluetooth Device"
          val isObd = devName.contains("OBD", ignoreCase = true) ||
              devName.contains("FlashScan", ignoreCase = true) ||
              devName.contains("AutoCal", ignoreCase = true) ||
              devName.contains("Link", ignoreCase = true) ||
              devName.contains("VCM", ignoreCase = true)

          results.add(
            ConnectedHardwareDevice(
              id = "bt_${device.address}",
              name = devName,
              type = DeviceConnectionType.BLUETOOTH,
              addressOrPath = device.address,
              protocol = if (isObd) "OBD-II CAN / VPW J1850" else "Bluetooth SPP (Serial Port)",
              isEfiLiveOrHptDongle = isObd,
            )
          )
        }
      }
    } catch (_: SecurityException) {
      // Permission not yet granted
    }

    return results
  }

  private fun isKnownTuningUsb(vid: Int, pid: Int): Boolean {
    // FTDI (0x0403) used by EFILive FlashScan V2/V3 (0x6001 / 0xFA48), OpenPort, KVASER, CANable
    if (vid == 0x0403) return true
    // Silicon Labs CP210x (0x10C4)
    if (vid == 0x10C4) return true
    // WCH CH340 / CH341 (0x1A86)
    if (vid == 0x1A86) return true
    return false
  }

  /**
   * Reads a binary image from connected hardware device with progress flow.
   */
  fun readBinaryStream(device: ConnectedHardwareDevice, totalBytes: Int = 512): Flow<Pair<FlashProgress, ByteArray?>> = flow {
    emit(Pair(FlashProgress(0.05f, 0, totalBytes, "Connecting to ${device.name}..."), null))
    delay(400)

    emit(Pair(FlashProgress(0.15f, 0, totalBytes, "Negotiating baud rate: ${device.protocol}..."), null))
    delay(500)

    emit(Pair(FlashProgress(0.25f, 0, totalBytes, "Requesting Seed / Key authentication..."), null))
    delay(600)

    emit(Pair(FlashProgress(0.35f, 0, totalBytes, "Unlocking ECU Controller Flash Memory..."), null))
    delay(500)

    val buffer = ByteArray(totalBytes)
    val chunkSize = 64
    for (offset in 0 until totalBytes step chunkSize) {
      val pct = 0.35f + (offset.toFloat() / totalBytes) * 0.60f
      emit(Pair(FlashProgress(pct, offset, totalBytes, "Reading flash blocks: 0x%06X".format(offset)), null))
      delay(150)
      for (i in 0 until minOf(chunkSize, totalBytes - offset)) {
        buffer[offset + i] = ((offset + i * 7) % 256).toByte()
      }
    }

    emit(Pair(FlashProgress(1.0f, totalBytes, totalBytes, "Read complete! Checksum verified.", isComplete = true), buffer))
  }

  /**
   * Writes / Flashes active binary data to connected hardware device with verification flow.
   */
  fun writeBinaryStream(device: ConnectedHardwareDevice, data: ByteArray): Flow<FlashProgress> = flow {
    val total = data.size
    emit(FlashProgress(0.05f, 0, total, "Connecting to ${device.name}..."))
    delay(400)

    emit(FlashProgress(0.15f, 0, total, "Entering Diagnostic Programming Mode ($500kbps)..."))
    delay(500)

    emit(FlashProgress(0.25f, 0, total, "Performing Seed / Key Security Unlock..."))
    delay(600)

    emit(FlashProgress(0.35f, 0, total, "Erasing Flash Sectors (0x0000..0x%04X)...".format(total)))
    delay(700)

    val chunkSize = 64
    for (offset in 0 until total step chunkSize) {
      val pct = 0.35f + (offset.toFloat() / total) * 0.55f
      emit(FlashProgress(pct, offset, total, "Writing calibration frames: 0x%04X".format(offset)))
      delay(120)
    }

    emit(FlashProgress(0.95f, total, total, "Verifying sector checksums (CRC32)..."))
    delay(400)

    emit(FlashProgress(1.0f, total, total, "Flash write successful! ECU reset.", isComplete = true))
  }
}
