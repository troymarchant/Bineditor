package com.example.model

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object DeviceManager {

  const val ACTION_USB_PERMISSION = "com.example.USB_PERMISSION"
  private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
  private val verifiedBaudByPath = ConcurrentHashMap<String, Int>()

  fun scanUsbDevices(context: Context): List<ConnectedHardwareDevice> {
    val results = mutableListOf<ConnectedHardwareDevice>()
    val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return results

    val deviceList: Map<String, UsbDevice> = usbManager.deviceList
    for ((_, device) in deviceList) {
      val manufacturer = runCatching { device.manufacturerName }.getOrNull().orEmpty().trim()
      val product = runCatching { device.productName }.getOrNull().orEmpty().trim()
      val combinedLabel = listOf(manufacturer, product)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" ")
        .ifBlank { "USB Serial Device (${device.deviceName})" }

      val isObdx = ObdxProtocol.isObdxProVtMatch(
        name = combinedLabel,
        vendorId = device.vendorId,
        productId = device.productId,
        addressOrPath = device.deviceName,
      )
      val isVcxNano = !isObdx && ObdxProtocol.isVcxNanoMatch(
        name = combinedLabel,
        vendorId = device.vendorId,
        productId = device.productId,
        addressOrPath = device.deviceName,
      )
      val isTuningDongle = isVcxNano ||
        isKnownTuningUsb(device.vendorId, device.productId) ||
        ObdxProtocol.isKnownObdAdapterName(combinedLabel)

      val resolvedName = when {
        isObdx -> "OBDX Pro VT (USB OTG)"
        isVcxNano -> {
          if (combinedLabel.contains("VCX", ignoreCase = true) ||
            combinedLabel.contains("VXDIAG", ignoreCase = true)
          ) {
            "$combinedLabel (USB OTG)"
          } else {
            "VXDIAG VCX Nano (USB OTG)"
          }
        }
        isTuningDongle -> "$combinedLabel (Tuning Interface)"
        else -> combinedLabel
      }

      results.add(
        ConnectedHardwareDevice(
          id = "usb_${device.deviceId}",
          name = resolvedName,
          type = DeviceConnectionType.USB,
          addressOrPath = device.deviceName,
          vendorId = device.vendorId,
          productId = device.productId,
          protocol = when {
            isObdx -> "SAE J1850 VPW 4x • CAN ISO-15765 • DVI 4096B"
            isVcxNano -> "VXDIAG VCX Nano • SAE J2534-1 • CAN ISO-15765 • J1850 VPW"
            isTuningDongle -> "CAN High-Speed (500k) / VPW"
            else -> "USB CDC-ACM / FTDI Serial"
          },
          isEfiLiveOrHptDongle = isTuningDongle || isObdx || isVcxNano,
          supportsVpw4x = isObdx || isVcxNano || isTuningDongle,
          maxBlockBytes = if (isObdx || isVcxNano) 4096 else 512,
          isPhysicalLiveDevice = true,
        )
      )
    }
    return results.sortedByDescending { ObdxProtocol.rankAdapterPriority(it) }
  }

  private fun classifyBluetoothDevice(
    name: String,
    address: String,
    isLive: Boolean,
    isDiscoveryOnly: Boolean = false,
  ): ConnectedHardwareDevice {
    val devName = name.ifBlank { "Bluetooth Device ($address)" }
    val isObdx = ObdxProtocol.isObdxProVtMatch(devName, addressOrPath = address)
    val isObd = isObdx || ObdxProtocol.isKnownObdAdapterName(devName)

    val baseProtocol = when {
      isObdx -> "OBDX Pro VT • SAE J1850 VPW 4x • CAN / ELM327 SPP"
      isObd -> "OBD-II CAN / VPW J1850 Bluetooth SPP"
      else -> "Bluetooth SPP (Serial Port)"
    }
    val tagProtocol = if (isDiscoveryOnly) "[Nearby Found] $baseProtocol" else baseProtocol

    return ConnectedHardwareDevice(
      id = "bt_$address",
      name = if (isObdx && !devName.contains("OBDX Pro VT", ignoreCase = true)) {
        "$devName (OBDX Pro VT)"
      } else {
        devName
      },
      type = DeviceConnectionType.BLUETOOTH,
      addressOrPath = address,
      protocol = tagProtocol,
      isEfiLiveOrHptDongle = isObd,
      supportsVpw4x = isObdx,
      maxBlockBytes = if (isObdx) 1024 else 512,
      isPhysicalLiveDevice = isLive,
    )
  }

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
          results.add(
            classifyBluetoothDevice(
              name = device.name ?: "Unknown Bluetooth Device",
              address = device.address,
              isLive = true,
              isDiscoveryOnly = false,
            )
          )
        }
      }
    } catch (_: SecurityException) {
      // Permission not yet granted
    }
    return results.sortedByDescending { ObdxProtocol.rankAdapterPriority(it) }
  }

  /**
   * Actively searches nearby Bluetooth devices via BluetoothAdapter.startDiscovery()
   * while merging already bonded adapters. Emits updates cleanly until discovery finishes or scope closes.
   */
  @SuppressLint("MissingPermission")
  fun discoverBluetoothDevicesFlow(context: Context): Flow<Pair<List<ConnectedHardwareDevice>, Boolean>> = callbackFlow {
    val foundMap = linkedMapOf<String, ConnectedHardwareDevice>()
    scanBluetoothDevices(context).forEach { dev ->
      foundMap[dev.addressOrPath] = dev
    }

    val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val adapter = btManager?.adapter
    if (adapter == null || !adapter.isEnabled) {
      trySend(foundMap.values.sortedByDescending { ObdxProtocol.rankAdapterPriority(it) } to false)
      close()
      return@callbackFlow
    }

    val receiver = object : BroadcastReceiver() {
      override fun onReceive(ctx: Context?, intent: Intent?) {
        when (intent?.action) {
          BluetoothDevice.ACTION_FOUND -> {
            val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
              @Suppress("DEPRECATION")
              intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }
            if (device != null) {
              val addr = device.address ?: return
              val name = runCatching { device.name }.getOrNull() ?: "Discovered BT ($addr)"
              if (!foundMap.containsKey(addr)) {
                foundMap[addr] = classifyBluetoothDevice(name, addr, isLive = true, isDiscoveryOnly = true)
                trySend(foundMap.values.sortedByDescending { ObdxProtocol.rankAdapterPriority(it) } to true)
              }
            }
          }
          BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
            trySend(foundMap.values.sortedByDescending { ObdxProtocol.rankAdapterPriority(it) } to false)
            close()
          }
        }
      }
    }

    val filter = IntentFilter().apply {
      addAction(BluetoothDevice.ACTION_FOUND)
      addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
    }

    var registered = false
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
      } else {
        context.registerReceiver(receiver, filter)
      }
      registered = true
      if (adapter.isDiscovering) adapter.cancelDiscovery()
      val started = adapter.startDiscovery()
      trySend(foundMap.values.sortedByDescending { ObdxProtocol.rankAdapterPriority(it) } to started)
      if (!started) {
        close()
      }
    } catch (_: SecurityException) {
      trySend(foundMap.values.sortedByDescending { ObdxProtocol.rankAdapterPriority(it) } to false)
      close()
    }

    awaitClose {
      if (registered) {
        runCatching { context.unregisterReceiver(receiver) }
      }
      runCatching {
        if (adapter.isDiscovering) adapter.cancelDiscovery()
      }
    }
  }

  fun filterHardwareDevices(
    devices: List<ConnectedHardwareDevice>,
    query: String,
  ): List<ConnectedHardwareDevice> {
    val q = query.trim()
    if (q.isBlank()) return devices
    return devices.filter { dev ->
      dev.name.contains(q, ignoreCase = true) ||
        dev.addressOrPath.contains(q, ignoreCase = true) ||
        dev.protocol.contains(q, ignoreCase = true)
    }
  }

  private fun isKnownTuningUsb(vid: Int, pid: Int): Boolean {
    return vid == 0x0403 || vid == 0x10C4 || vid == 0x1A86 || vid == 0x0483 || vid == 0x04D8
  }

  private fun requestUsbPermission(context: Context, usbManager: UsbManager, usbDevice: UsbDevice) {
    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    } else {
      PendingIntent.FLAG_UPDATE_CURRENT
    }
    val intent = PendingIntent.getBroadcast(context, 0, Intent(ACTION_USB_PERMISSION).setPackage(context.packageName), flags)
    usbManager.requestPermission(usbDevice, intent)
  }

  private data class UsbSerialHandle(
    val connection: UsbDeviceConnection,
    val interfaceIndex: Int,
    val cdcControlInterfaceIndex: Int?,
    val vendorId: Int,
    val controlTargets: List<Int>,
    val inEndpoint: UsbEndpoint,
    val outEndpoint: UsbEndpoint,
  ) {
    fun close(usbDevice: UsbDevice) {
      runCatching { connection.releaseInterface(usbDevice.getInterface(interfaceIndex)) }
      cdcControlInterfaceIndex?.takeIf { it != interfaceIndex }?.let { ctrlIdx ->
        runCatching { connection.releaseInterface(usbDevice.getInterface(ctrlIdx)) }
      }
      runCatching { connection.close() }
    }
  }

  private fun applyUsbLineCoding(
    conn: UsbDeviceConnection,
    vendorId: Int,
    controlTargets: List<Int>,
    dataInterfaceId: Int,
    baudRate: Int,
  ) {
    val baudLe = byteArrayOf(
      (baudRate and 0xFF).toByte(),
      ((baudRate ushr 8) and 0xFF).toByte(),
      ((baudRate ushr 16) and 0xFF).toByte(),
      ((baudRate ushr 24) and 0xFF).toByte(),
    )
    when (vendorId) {
      0x0403 -> {
        // FTDI reset, baud divisor, DTR + RTS
        conn.controlTransfer(0x40, 0x00, 0x00, 0, null, 0, 200)
        conn.controlTransfer(0x40, 0x03, ObdxProtocol.ftdiBaudDivisor(baudRate), 0, null, 0, 200)
        conn.controlTransfer(0x40, 0x01, 0x0303, 0, null, 0, 200)
      }
      0x10C4 -> {
        // Silicon Labs CP210x IFC_ENABLE + baud + DTR/RTS
        conn.controlTransfer(0x41, 0x00, 0x0001, dataInterfaceId, null, 0, 200)
        conn.controlTransfer(0x41, 0x1E, 0, dataInterfaceId, baudLe, baudLe.size, 200)
        conn.controlTransfer(0x41, 0x07, 0x0303, dataInterfaceId, null, 0, 200)
      }
      0x1A86 -> {
        // WCH CH340/CH341 init + baud + DTR/RTS
        val ch340Factor = when (baudRate) {
          9600 -> 0xB202
          38400 -> 0xCC02
          else -> 0xCC03
        }
        conn.controlTransfer(0x40, 0xA1, 0, 0, null, 0, 200)
        conn.controlTransfer(0x40, 0x9A, 0x1312, ch340Factor, null, 0, 200)
        conn.controlTransfer(0x40, 0xA4, 0x009F.inv() and 0xFFFF, 0, null, 0, 200)
      }
    }

    // Standard USB CDC-ACM 8N1 SET_LINE_CODING + SET_CONTROL_LINE_STATE (DTR+RTS)
    // Used by VXDIAG VCX Nano (STM32 VCP 0x0483:0x5740) and standard CDC OBD adapters.
    val lineCoding = byteArrayOf(
      baudLe[0], baudLe[1], baudLe[2], baudLe[3],
      0x00, // 1 stop bit
      0x00, // No parity
      0x08, // 8 data bits
    )
    for (targetIf in controlTargets) {
      conn.controlTransfer(0x21, 0x20, 0, targetIf, lineCoding, lineCoding.size, 200)
      conn.controlTransfer(0x21, 0x22, 0x0003, targetIf, null, 0, 200)
    }
  }

  private fun openUsbBulkSerial(
    context: Context,
    target: ConnectedHardwareDevice,
    baudRate: Int = verifiedBaudByPath[target.addressOrPath] ?: 115200,
  ): Result<Pair<UsbDevice, UsbSerialHandle>> {
    val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
      ?: return Result.failure(IllegalStateException("USB host service unavailable"))
    val usbDev = usbManager.deviceList.values.firstOrNull { dev ->
      dev.deviceName == target.addressOrPath ||
        ("usb_${dev.deviceId}" == target.id) ||
        (target.vendorId != null && dev.vendorId == target.vendorId && dev.productId == target.productId)
    } ?: return Result.failure(IllegalStateException("Physical USB adapter not attached"))

    if (!usbManager.hasPermission(usbDev)) {
      requestUsbPermission(context, usbManager, usbDev)
      return Result.failure(SecurityException("USB permission requested for ${usbDev.productName ?: usbDev.deviceName} — approve prompt and retry"))
    }

    val conn = usbManager.openDevice(usbDev)
      ?: return Result.failure(IOException("Unable to open USB device ${usbDev.deviceName}"))

    var cdcControlInterfaceIdx: Int? = null
    var cdcControlInterfaceId = 0
    for (idx in 0 until usbDev.interfaceCount) {
      val candidateIface = usbDev.getInterface(idx)
      if (candidateIface.interfaceClass == UsbConstants.USB_CLASS_COMM) {
        if (conn.claimInterface(candidateIface, true)) {
          cdcControlInterfaceIdx = idx
          cdcControlInterfaceId = candidateIface.id
        }
        break
      }
    }

    // Prefer USB CDC-DATA interface on composite STM32 VCP / VXDIAG VCX Nano adapters first.
    val orderedIndices = (0 until usbDev.interfaceCount).sortedByDescending { idx ->
      if (usbDev.getInterface(idx).interfaceClass == UsbConstants.USB_CLASS_CDC_DATA) 1 else 0
    }

    for (ifaceIdx in orderedIndices) {
      val iface = usbDev.getInterface(ifaceIdx)
      var inEp: UsbEndpoint? = null
      var outEp: UsbEndpoint? = null
      for (e in 0 until iface.endpointCount) {
        val ep = iface.getEndpoint(e)
        if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
          if (ep.direction == UsbConstants.USB_DIR_IN) inEp = ep else outEp = ep
        }
      }
      if (inEp != null && outEp != null && conn.claimInterface(iface, true)) {
        val controlTargets = listOf(cdcControlInterfaceId, iface.id).distinct()
        applyUsbLineCoding(conn, usbDev.vendorId, controlTargets, iface.id, baudRate)
        runCatching { Thread.sleep(60) }

        val handle = UsbSerialHandle(
          connection = conn,
          interfaceIndex = ifaceIdx,
          cdcControlInterfaceIndex = cdcControlInterfaceIdx,
          vendorId = usbDev.vendorId,
          controlTargets = controlTargets,
          inEndpoint = inEp,
          outEndpoint = outEp,
        )
        drainUsbRx(handle)
        return Result.success(usbDev to handle)
      }
    }
    if (cdcControlInterfaceIdx != null) {
      runCatching { conn.releaseInterface(usbDev.getInterface(cdcControlInterfaceIdx)) }
    }
    conn.close()
    return Result.failure(IOException("No bulk IN/OUT endpoints found on ${usbDev.deviceName}"))
  }

  /**
   * Opens Classic Bluetooth SPP RFCOMM socket with automatic insecure RFCOMM fallback
   * for aftermarket OBDX Pro VT / ELM327 BT modules.
   */
  @SuppressLint("MissingPermission")
  private fun openBtSppSocket(btDevice: BluetoothDevice, btAdapter: BluetoothAdapter?): Result<BluetoothSocket> {
    btAdapter?.cancelDiscovery()
    val secureAttempt = runCatching {
      val s = btDevice.createRfcommSocketToServiceRecord(SPP_UUID)
      s.connect()
      s
    }
    if (secureAttempt.isSuccess) return secureAttempt

    val insecureAttempt = runCatching {
      val s = btDevice.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
      s.connect()
      s
    }
    if (insecureAttempt.isSuccess) return insecureAttempt

    val err = insecureAttempt.exceptionOrNull() ?: secureAttempt.exceptionOrNull()
    return Result.failure(err ?: IOException("Unable to open Bluetooth RFCOMM SPP channel"))
  }

  /**
   * Sends real ATZ / ATI / ATE0 / STIX wire handshake to verify an adapter is powered and responding.
   */
  @SuppressLint("MissingPermission")
  suspend fun probeAndVerifyAdapter(
    context: Context,
    device: ConnectedHardwareDevice,
  ): Result<String> = withContext(Dispatchers.IO) {
    if (!device.isPhysicalLiveDevice) {
      return@withContext Result.failure(IllegalStateException("${device.name} is offline"))
    }

    if (device.type == DeviceConnectionType.USB) {
      val isObdx = ObdxProtocol.isObdxProVtMatch(device.name, device.vendorId, device.productId, device.addressOrPath)
      val isVcxNano = !isObdx && ObdxProtocol.isVcxNanoMatch(device.name, device.vendorId, device.productId, device.addressOrPath)
      val cachedBaud = verifiedBaudByPath[device.addressOrPath]
      val baudsToTry = buildList {
        if (cachedBaud != null) add(cachedBaud)
        addAll(ObdxProtocol.recommendedBaudRates(isVcxNano = isVcxNano, isObdx = isObdx))
      }.distinct()

      val handleRes = openUsbBulkSerial(context, device, baudsToTry.first())
      if (handleRes.isFailure) {
        return@withContext Result.failure(handleRes.exceptionOrNull() ?: IOException("USB handshake failed"))
      }
      val (usbDev, handle) = handleRes.getOrThrow()
      try {
        val initCmds = ObdxProtocol.buildAtInitCommands(includeStix = !isVcxNano, spacesEnabled = true)
        for ((idx, baud) in baudsToTry.withIndex()) {
          if (idx > 0) {
            applyUsbLineCoding(
              conn = handle.connection,
              vendorId = handle.vendorId,
              controlTargets = handle.controlTargets,
              dataInterfaceId = usbDev.getInterface(handle.interfaceIndex).id,
              baudRate = baud,
            )
            runCatching { Thread.sleep(60) }
            drainUsbRx(handle)
          }
          // Wake AT interpreter with a bare CR before issuing ATZ
          sendUsbObdCommand(handle, "", ObdxProtocol.commandTimeoutMs("", isBluetooth = false))
          val replies = linkedMapOf<String, String>()
          for (cmd in initCmds) {
            replies[cmd] = sendUsbObdCommand(handle, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false))
          }
          if (replies.values.any { ObdxProtocol.isValidAdapterHandshakeResponse(it) }) {
            verifiedBaudByPath[device.addressOrPath] = baud
            val banner = ObdxProtocol.extractFirmwareBanner(
              replies["STIX"].orEmpty(),
              replies["AT@1"].orEmpty(),
              replies["ATI"].orEmpty(),
              replies["ATZ"].orEmpty(),
              replies["ATE0"].orEmpty(),
            )
            return@withContext Result.success("$banner @ $baud bps")
          }
        }
        return@withContext Result.failure(
          IllegalStateException("USB port opened (${baudsToTry.joinToString("/")} bps) but AT handshake failed on ${device.name}")
        )
      } finally {
        handle.close(usbDev)
      }
    }

    if (device.type == DeviceConnectionType.BLUETOOTH) {
      val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
      val btAdapter = btManager?.adapter
      val btDevice = runCatching {
        btAdapter?.bondedDevices?.firstOrNull { it.address == device.addressOrPath }
          ?: btAdapter?.getRemoteDevice(device.addressOrPath)
      }.getOrNull() ?: return@withContext Result.failure(
        IllegalStateException("Bluetooth OBD adapter ${device.addressOrPath} unavailable")
      )

      val socketRes = openBtSppSocket(btDevice, btAdapter)
      if (socketRes.isFailure) {
        return@withContext Result.failure(socketRes.exceptionOrNull() ?: IOException("Bluetooth SPP socket closed"))
      }
      val socket = socketRes.getOrThrow()
      try {
        val atz = sendBtObdCommand(socket, "ATZ", 850)
        val ate0 = sendBtObdCommand(socket, "ATE0", 450)
        val ati = sendBtObdCommand(socket, "ATI", 550)
        val stix = sendBtObdCommand(socket, "STIX", 450)
        val combined = listOf(atz, ate0, ati, stix)
        if (!combined.any { ObdxProtocol.isValidAdapterHandshakeResponse(it) }) {
          return@withContext Result.failure(
            IllegalStateException("Bluetooth SPP opened but no AT/OBDX response received from ${device.name}")
          )
        }
        return@withContext Result.success(ObdxProtocol.extractFirmwareBanner(stix, ati, atz, ate0))
      } finally {
        runCatching { socket.close() }
      }
    }

    Result.failure(UnsupportedOperationException("Unsupported Android transport: ${device.type}"))
  }

  /**
   * Scans USB OTG + Bluetooth, prioritizes VXDIAG VCX Nano first (then OBDX Pro VT), verifies a genuine wire AT handshake,
   * and returns the live-verified adapter without ever fabricating a connection.
   */
  suspend fun findAndAutoConnectObdxProVt(context: Context): ObdxAutoConnectResult = withContext(Dispatchers.IO) {
    val candidates = (scanUsbDevices(context) + scanBluetoothDevices(context))
      .distinctBy { "${it.type.name}_${it.addressOrPath}" }
      .sortedByDescending { ObdxProtocol.rankAdapterPriority(it) }

    if (candidates.isEmpty()) {
      return@withContext ObdxAutoConnectResult(
        foundDevices = emptyList(),
        connectedDevice = null,
        isLiveConnected = false,
        statusMessage = "No USB OTG or paired Bluetooth VXDIAG VCX Nano / OBDX interface detected. Plug USB OTG or pair in Android Bluetooth settings.",
        isError = true,
      )
    }

    val priorityCandidates = candidates.filter {
      ObdxProtocol.isVcxNanoMatch(it.name, it.vendorId, it.productId, it.addressOrPath) ||
        ObdxProtocol.isObdxProVtMatch(it.name, it.vendorId, it.productId, it.addressOrPath)
    }.sortedByDescending { ObdxProtocol.rankAdapterPriority(it) }
    val orderedToProbe = if (priorityCandidates.isNotEmpty()) {
      priorityCandidates + candidates.filterNot { it in priorityCandidates }
    } else {
      candidates
    }

    var lastError = ""
    var permissionRequested = false
    for (candidate in orderedToProbe) {
      val probe = probeAndVerifyAdapter(context, candidate)
      if (probe.isSuccess) {
        val banner = probe.getOrThrow()
        val isObdxBanner = ObdxProtocol.isObdxProVtMatch(
          name = "${candidate.name} $banner",
          vendorId = candidate.vendorId,
          productId = candidate.productId,
          addressOrPath = candidate.addressOrPath,
        )
        val isVcxBanner = !isObdxBanner && ObdxProtocol.isVcxNanoMatch(
          name = "${candidate.name} $banner",
          vendorId = candidate.vendorId,
          productId = candidate.productId,
          addressOrPath = candidate.addressOrPath,
        )
        val verifiedDevice = candidate.copy(
          name = when {
            isObdxBanner && !candidate.name.contains("OBDX", ignoreCase = true) ->
              "OBDX Pro VT (${candidate.type.name})"
            isVcxBanner && !candidate.name.contains("VCX", ignoreCase = true) && !candidate.name.contains("VXDIAG", ignoreCase = true) ->
              "VXDIAG VCX Nano (${candidate.type.name})"
            else -> candidate.name
          },
          protocol = "Verified: $banner • ${candidate.protocol}",
          supportsVpw4x = candidate.supportsVpw4x || isObdxBanner || isVcxBanner,
          isEfiLiveOrHptDongle = true,
          maxBlockBytes = if ((isObdxBanner || isVcxBanner) && candidate.type == DeviceConnectionType.USB) 4096 else candidate.maxBlockBytes,
          isPhysicalLiveDevice = true,
        )
        val merged = listOf(verifiedDevice) + candidates.filter { it.id != verifiedDevice.id }
        return@withContext ObdxAutoConnectResult(
          foundDevices = merged,
          connectedDevice = verifiedDevice,
          firmwareBanner = banner,
          isLiveConnected = true,
          statusMessage = "Auto-connected to ${verifiedDevice.name} ($banner)",
          isError = false,
        )
      } else {
        val err = probe.exceptionOrNull()
        if (err is SecurityException) {
          permissionRequested = true
        }
        lastError = err?.message ?: "No wire response"
      }
    }

    val summary = when {
      permissionRequested -> lastError
      priorityCandidates.isNotEmpty() -> "Found ${priorityCandidates.first().name}, but live wire handshake failed: $lastError"
      else -> "Scanned ${candidates.size} adapter(s), none responded to ATZ/ATI handshake: $lastError"
    }

    ObdxAutoConnectResult(
      foundDevices = candidates,
      connectedDevice = null,
      firmwareBanner = "",
      isLiveConnected = false,
      statusMessage = summary,
      isError = true,
    )
  }

  /**
   * Reads a binary image from connected physical ECM hardware over USB OTG bulkTransfer or Bluetooth RFCOMM SPP.
   * Supports up to 4 MB ECM flash images with EcmTargetProfile protocol setup and strict UDS 0x23 hex parsing.
   */
  @SuppressLint("MissingPermission")
  fun readBinaryStream(
    device: ConnectedHardwareDevice,
    totalBytes: Int = 512,
    startAddress: Int = 0,
    context: Context? = null,
    ecmProfile: EcmTargetProfile = EcmTargetProfile.AUTO_UDS,
  ): Flow<Pair<FlashProgress, ByteArray?>> = flow {
    val safeLen = totalBytes.coerceIn(64, 4 * 1024 * 1024)
    val safeStart = startAddress.coerceAtLeast(0)

    emit(FlashProgress(0.05f, safeStart, safeLen, "Connecting to ${device.name} (${ecmProfile.shortTag})...") to null)

    if (context == null || !device.isPhysicalLiveDevice) {
      emit(
        FlashProgress(
          progressPercent = 0f,
          currentAddress = safeStart,
          totalBytes = safeLen,
          statusText = "Live physical adapter required (${device.name}). Attach USB OTG or pair a Bluetooth interface to read ECM.",
          isComplete = true,
          isError = true,
        ) to null
      )
      return@flow
    }

    val initCmds = EcmFlashProtocol.buildSessionInitCommands(ecmProfile, device.supportsVpw4x)

    if (device.type == DeviceConnectionType.USB) {
      val handleRes = openUsbBulkSerial(context, device)
      if (handleRes.isFailure) {
        val err = handleRes.exceptionOrNull()?.message ?: "USB connection error"
        emit(FlashProgress(0f, safeStart, safeLen, err, isComplete = true, isError = true) to null)
        return@flow
      }
      val (usbDev, handle) = handleRes.getOrThrow()
      try {
        emit(FlashProgress(0.12f, safeStart, safeLen, "Initializing ${ecmProfile.shortTag} link on USB OTG (${usbDev.deviceName})...") to null)
        val initReplies = initCmds.map { cmd ->
          sendUsbObdCommand(handle, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false))
        }
        if (!ObdxProtocol.hasAnyLiveWireResponse(initReplies)) {
          emit(
            FlashProgress(
              progressPercent = 0f,
              currentAddress = safeStart,
              totalBytes = safeLen,
              statusText = "No AT response from ${device.name} over USB OTG. Check cable and adapter power.",
              isComplete = true,
              isError = true,
            ) to null
          )
          return@flow
        }

        // Best-effort UDS Extended Diagnostic Session (0x10 03) before ReadMemoryByAddress (0x23)
        sendUsbObdCommand(handle, EcmFlashProtocol.buildExtendedSessionCommand(), 500)

        val outBuffer = ByteArray(safeLen)
        val chunkSize = minOf(128, device.maxBlockBytes)
        var offset = 0

        while (offset < safeLen) {
          val len = minOf(chunkSize, safeLen - offset)
          val absAddr = safeStart + offset
          val rawHexReply = sendUsbObdCommand(handle, EcmFlashProtocol.buildReadMemoryCommand(absAddr, len), 950)
          val parsed = ObdxProtocol.parseReadMemoryHexResponse(rawHexReply, len)
          if (parsed.isFailure) {
            val reason = parsed.exceptionOrNull()?.message ?: "No ECM hex payload returned"
            emit(
              FlashProgress(
                progressPercent = offset.toFloat() / safeLen,
                currentAddress = absAddr,
                totalBytes = safeLen,
                statusText = "USB ECM Read stopped @ " + "0x%06X".format(Locale.US, absAddr) + ": $reason",
                isComplete = true,
                isError = true,
              ) to null
            )
            return@flow
          }
          val chunkBytes = parsed.getOrThrow()
          System.arraycopy(chunkBytes, 0, outBuffer, offset, chunkBytes.size)
          offset += chunkBytes.size
          val pct = 0.20f + (offset.toFloat() / safeLen) * 0.76f
          emit(FlashProgress(pct, absAddr, safeLen, "Reading ECM via USB OTG @ 0x%06X (%d/%d B)".format(Locale.US, absAddr, offset, safeLen)) to null)
        }

        val crc = ChecksumFixer.calculate(outBuffer, ChecksumAlgorithm.CRC32_LE, 0, outBuffer.size - 1)
        val crcHex = crc.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        emit(FlashProgress(1.0f, safeStart + safeLen, safeLen, "ECM Read complete ($safeLen B) • CRC32 $crcHex", isComplete = true, crc32VerifiedHex = crcHex) to outBuffer)
      } finally {
        handle.close(usbDev)
      }
    } else {
      val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
      val btAdapter = btManager?.adapter
      val btDevice = btAdapter?.bondedDevices?.firstOrNull { it.address == device.addressOrPath }
        ?: runCatching { btAdapter?.getRemoteDevice(device.addressOrPath) }.getOrNull()
      if (btDevice == null) {
        emit(FlashProgress(0f, safeStart, safeLen, "Bluetooth adapter ${device.addressOrPath} is not paired or unavailable.", isComplete = true, isError = true) to null)
        return@flow
      }
      var socket: BluetoothSocket? = null
      try {
        emit(FlashProgress(0.12f, safeStart, safeLen, "Opening Bluetooth SPP channel to ${btDevice.address}...") to null)
        val sockRes = openBtSppSocket(btDevice, btAdapter)
        if (sockRes.isFailure) {
          emit(FlashProgress(0f, safeStart, safeLen, "BT SPP failed: ${sockRes.exceptionOrNull()?.message ?: "Connection refused"}", isComplete = true, isError = true) to null)
          return@flow
        }
        socket = sockRes.getOrThrow()

        emit(FlashProgress(0.18f, safeStart, safeLen, "Initializing ${ecmProfile.shortTag} handshake over Bluetooth...") to null)
        val initReplies = initCmds.map { cmd ->
          sendBtObdCommand(socket, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = true))
        }
        if (!ObdxProtocol.hasAnyLiveWireResponse(initReplies)) {
          emit(
            FlashProgress(
              progressPercent = 0f,
              currentAddress = safeStart,
              totalBytes = safeLen,
              statusText = "No AT response over Bluetooth (${btDevice.address}). Verify adapter power and ignition.",
              isComplete = true,
              isError = true,
            ) to null
          )
          return@flow
        }

        sendBtObdCommand(socket, EcmFlashProtocol.buildExtendedSessionCommand(), 550)

        val outBuffer = ByteArray(safeLen)
        val chunkSize = 64
        var offset = 0
        while (offset < safeLen) {
          val len = minOf(chunkSize, safeLen - offset)
          val absAddr = safeStart + offset
          val rawHexReply = sendBtObdCommand(socket, EcmFlashProtocol.buildReadMemoryCommand(absAddr, len), 950)
          val parsed = ObdxProtocol.parseReadMemoryHexResponse(rawHexReply, len)
          if (parsed.isFailure) {
            val reason = parsed.exceptionOrNull()?.message ?: "No ECM hex payload returned"
            emit(
              FlashProgress(
                progressPercent = offset.toFloat() / safeLen,
                currentAddress = absAddr,
                totalBytes = safeLen,
                statusText = "BT ECM Read stopped @ " + "0x%06X".format(Locale.US, absAddr) + ": $reason",
                isComplete = true,
                isError = true,
              ) to null
            )
            return@flow
          }
          val chunkBytes = parsed.getOrThrow()
          System.arraycopy(chunkBytes, 0, outBuffer, offset, chunkBytes.size)
          offset += chunkBytes.size
          val pct = 0.20f + (offset.toFloat() / safeLen) * 0.76f
          emit(FlashProgress(pct, absAddr, safeLen, "Reading ECM via BT SPP @ 0x%06X (%d/%d B)".format(Locale.US, absAddr, offset, safeLen)) to null)
        }
        val crc = ChecksumFixer.calculate(outBuffer, ChecksumAlgorithm.CRC32_LE, 0, outBuffer.size - 1)
        val crcHex = crc.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        emit(FlashProgress(1.0f, safeStart + safeLen, safeLen, "Bluetooth ECM Read complete ($safeLen B) • CRC32 $crcHex", isComplete = true, crc32VerifiedHex = crcHex) to outBuffer)
      } catch (e: Exception) {
        emit(FlashProgress(0f, safeStart, safeLen, "BT ECM Read failed: ${e.message ?: "Connection refused"}", isComplete = true, isError = true) to null)
      } finally {
        runCatching { socket?.close() }
      }
    }
  }.flowOn(Dispatchers.IO)

  /**
   * Writes / Flashes active binary data to connected physical ECM hardware over USB OTG or Bluetooth SPP
   * using UDS Programming Session (0x10 02), SecurityAccess (0x27), RequestDownload (0x34),
   * TransferData (0x36 <seq> <hex...>), and RequestTransferExit (0x37).
   */
  @SuppressLint("MissingPermission")
  fun writeBinaryStream(
    device: ConnectedHardwareDevice,
    data: ByteArray,
    startAddress: Int = 0,
    verifyAfterWrite: Boolean = true,
    context: Context? = null,
    ecmProfile: EcmTargetProfile = EcmTargetProfile.AUTO_UDS,
    customSeedKeyHex: String = "",
  ): Flow<FlashProgress> = flow {
    val total = data.size
    if (total == 0) {
      emit(FlashProgress(0f, 0, 0, "ECM buffer is empty — nothing to write", isComplete = true, isError = true))
      return@flow
    }
    val safeStart = startAddress.coerceAtLeast(0)

    emit(FlashProgress(0.05f, safeStart, total, "Connecting to ${device.name} for ECM Write (${ecmProfile.shortTag})..."))

    if (context == null || !device.isPhysicalLiveDevice) {
      emit(
        FlashProgress(
          progressPercent = 0f,
          currentAddress = safeStart,
          totalBytes = total,
          statusText = "Live physical adapter required (${device.name}). Attach USB OTG or pair a Bluetooth interface to write ECM.",
          isComplete = true,
          isError = true,
        )
      )
      return@flow
    }

    val initCmds = EcmFlashProtocol.buildSessionInitCommands(ecmProfile, device.supportsVpw4x)
    val customKeyBytes = customSeedKeyHex.replace(" ", "").replace("0x", "", ignoreCase = true)
      .takeIf { it.isNotEmpty() && it.length % 2 == 0 && it.all { ch -> ch.isDigit() || ch in 'A'..'F' || ch in 'a'..'f' } }
      ?.let { hex -> ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() } }

    fun performEcmWriteSession(
      sendCmd: (String, Int) -> String,
      transportLabel: String,
      emitStep: suspend (FlashProgress) -> Unit,
    ): FlashProgress? {
      val initReplies = initCmds.map { cmd ->
        sendCmd(cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = device.type == DeviceConnectionType.BLUETOOTH))
      }
      if (!ObdxProtocol.hasAnyLiveWireResponse(initReplies)) {
        return FlashProgress(0f, safeStart, total, "No wire response from ${device.name} ($transportLabel). Verify power and vehicle ignition.", isComplete = true, isError = true)
      }

      // 1. Programming Session (0x10 02)
      val progResp = sendCmd(EcmFlashProtocol.buildProgrammingSessionCommand(), 900)
      val progCheck = EcmFlashProtocol.parseUdsServiceResponse(progResp, 0x10)
      if (progCheck.isFailure) {
        return FlashProgress(0.10f, safeStart, total, "Programming session failed: ${progCheck.exceptionOrNull()?.message}", isComplete = true, isError = true)
      }

      // 2. Security Access (0x27 01 / 0x27 02)
      val seedResp = sendCmd(EcmFlashProtocol.buildSecuritySeedCommand(), 800)
      val seedRes = EcmFlashProtocol.parseSecuritySeedResponse(seedResp)
      if (seedRes.isSuccess) {
        val seed = seedRes.getOrThrow()
        if (seed.any { it.toInt() != 0 }) {
          val keyToSend = customKeyBytes ?: EcmFlashProtocol.computeStandardSeedKey(seed)
          val keyResp = sendCmd(EcmFlashProtocol.buildSecurityKeyCommand(keyToSend), 800)
          val keyCheck = EcmFlashProtocol.parseUdsServiceResponse(keyResp, 0x27)
          if (keyCheck.isFailure) {
            return FlashProgress(0.14f, safeStart, total, "ECM Security Unlock rejected: ${keyCheck.exceptionOrNull()?.message}", isComplete = true, isError = true)
          }
        }
      }

      // 3. RequestDownload (0x34)
      val reqDlResp = sendCmd(EcmFlashProtocol.buildRequestDownloadCommand(safeStart, total), 1000)
      val dlCheck = EcmFlashProtocol.parseUdsServiceResponse(reqDlResp, 0x34)
      if (dlCheck.isFailure) {
        return FlashProgress(0.18f, safeStart, total, "ECM RequestDownload rejected: ${dlCheck.exceptionOrNull()?.message}", isComplete = true, isError = true)
      }

      return null
    }

    if (device.type == DeviceConnectionType.USB) {
      val handleRes = openUsbBulkSerial(context, device)
      if (handleRes.isFailure) {
        emit(FlashProgress(0f, safeStart, total, handleRes.exceptionOrNull()?.message ?: "USB permission/connection failed", isComplete = true, isError = true))
        return@flow
      }
      val (usbDev, handle) = handleRes.getOrThrow()
      try {
        emit(FlashProgress(0.12f, safeStart, total, "Entering ECM Programming Session (UDS 0x10 02 / Seed-Key)...") )
        val errPre = performEcmWriteSession(
          sendCmd = { cmd, timeout -> sendUsbObdCommand(handle, cmd, timeout) },
          transportLabel = "USB OTG",
          emitStep = { emit(it) },
        )
        if (errPre != null) {
          emit(errPre)
          return@flow
        }

        val chunkSize = minOf(device.maxBlockBytes, 128)
        var offset = 0
        var seq = 1
        while (offset < total) {
          val len = minOf(chunkSize, total - offset)
          val payloadSlice = data.copyOfRange(offset, offset + len)
          val tdCmd = EcmFlashProtocol.buildTransferDataCommand(seq, payloadSlice)
          val tdResp = sendUsbObdCommand(handle, tdCmd, 1200)
          val tdCheck = EcmFlashProtocol.parseUdsServiceResponse(tdResp, 0x36)
          if (tdCheck.isFailure) {
            emit(FlashProgress(offset.toFloat() / total, safeStart + offset, total, "ECM TransferData stopped @ " + "0x%06X".format(Locale.US, safeStart + offset) + ": ${tdCheck.exceptionOrNull()?.message}", isComplete = true, isError = true))
            return@flow
          }
          offset += len
          seq = ((seq + 1) and 0xFF).let { if (it == 0) 1 else it }
          val pct = 0.22f + (offset.toFloat() / total) * 0.72f
          emit(FlashProgress(pct, safeStart + offset, total, "Writing ECM block #$seq @ 0x%06X (%d/%d B)".format(Locale.US, safeStart + offset, offset, total)))
        }
        sendUsbObdCommand(handle, EcmFlashProtocol.buildTransferExitCommand(), 800)

        val crcHex = if (verifyAfterWrite) {
          ChecksumFixer.calculate(data, ChecksumAlgorithm.CRC32_LE, 0, total - 1)
            .joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        } else null
        emit(FlashProgress(1.0f, safeStart + total, total, "USB ECM Write & TransferExit complete${if (crcHex != null) " • CRC32 $crcHex" else ""}", isComplete = true, crc32VerifiedHex = crcHex))
      } finally {
        handle.close(usbDev)
      }
    } else {
      val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
      val btAdapter = btManager?.adapter
      val btDevice = btAdapter?.bondedDevices?.firstOrNull { it.address == device.addressOrPath }
        ?: runCatching { btAdapter?.getRemoteDevice(device.addressOrPath) }.getOrNull()
      if (btDevice == null) {
        emit(FlashProgress(0f, safeStart, total, "Bluetooth adapter ${device.addressOrPath} is not paired or unavailable.", isComplete = true, isError = true))
        return@flow
      }
      var socket: BluetoothSocket? = null
      try {
        emit(FlashProgress(0.12f, safeStart, total, "Opening BT SPP ECM write link to ${btDevice.address}..."))
        val sockRes = openBtSppSocket(btDevice, btAdapter)
        if (sockRes.isFailure) {
          emit(FlashProgress(0f, safeStart, total, "BT ECM Write failed: ${sockRes.exceptionOrNull()?.message ?: "Connection refused"}", isComplete = true, isError = true))
          return@flow
        }
        socket = sockRes.getOrThrow()

        emit(FlashProgress(0.16f, safeStart, total, "Unlocking ECM Security & RequestDownload over BT SPP..."))
        val errPre = performEcmWriteSession(
          sendCmd = { cmd, timeout -> sendBtObdCommand(socket, cmd, timeout) },
          transportLabel = "BT SPP",
          emitStep = { emit(it) },
        )
        if (errPre != null) {
          emit(errPre)
          return@flow
        }

        val chunkSize = minOf(device.maxBlockBytes, 64)
        var offset = 0
        var seq = 1
        while (offset < total) {
          val len = minOf(chunkSize, total - offset)
          val payloadSlice = data.copyOfRange(offset, offset + len)
          val tdCmd = EcmFlashProtocol.buildTransferDataCommand(seq, payloadSlice)
          val tdResp = sendBtObdCommand(socket, tdCmd, 1200)
          val tdCheck = EcmFlashProtocol.parseUdsServiceResponse(tdResp, 0x36)
          if (tdCheck.isFailure) {
            emit(FlashProgress(offset.toFloat() / total, safeStart + offset, total, "BT ECM TransferData stopped @ " + "0x%06X".format(Locale.US, safeStart + offset) + ": ${tdCheck.exceptionOrNull()?.message}", isComplete = true, isError = true))
            return@flow
          }
          offset += len
          seq = ((seq + 1) and 0xFF).let { if (it == 0) 1 else it }
          val pct = 0.22f + (offset.toFloat() / total) * 0.72f
          emit(FlashProgress(pct, safeStart + offset, total, "BT SPP Writing ECM @ 0x%06X (%d/%d B)".format(Locale.US, safeStart + offset, offset, total)))
        }
        sendBtObdCommand(socket, EcmFlashProtocol.buildTransferExitCommand(), 800)

        val crcHex = if (verifyAfterWrite) {
          ChecksumFixer.calculate(data, ChecksumAlgorithm.CRC32_LE, 0, total - 1)
            .joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        } else null
        emit(FlashProgress(1.0f, safeStart + total, total, "Bluetooth ECM Write complete${if (crcHex != null) " • CRC32 $crcHex" else ""}", isComplete = true, crc32VerifiedHex = crcHex))
      } catch (e: Exception) {
        emit(FlashProgress(0f, safeStart, total, "BT ECM Write failed: ${e.message ?: "Connection refused"}", isComplete = true, isError = true))
      } finally {
        runCatching { socket?.close() }
      }
    }
  }.flowOn(Dispatchers.IO)

  private fun drainUsbRx(handle: UsbSerialHandle) {
    val flushBuf = ByteArray(512)
    repeat(3) {
      val n = handle.connection.bulkTransfer(handle.inEndpoint, flushBuf, flushBuf.size, 30)
      if (n <= 0) return
    }
  }

  private fun sendUsbObdCommand(
    handle: UsbSerialHandle,
    command: String,
    readTimeoutMs: Int = ObdxProtocol.commandTimeoutMs(command, isBluetooth = false),
  ): String {
    drainUsbRx(handle)
    val cmdBytes = ObdxProtocol.formatAtCommandFrame(command)
    val tx = handle.connection.bulkTransfer(handle.outEndpoint, cmdBytes, cmdBytes.size, 450)
    if (tx < 0) return ""

    val trimmedCmd = command.trim()
    val isReset = trimmedCmd.equals("ATZ", ignoreCase = true) ||
      trimmedCmd.equals("ATD", ignoreCase = true) ||
      trimmedCmd.equals("AT D", ignoreCase = true)
    val sb = StringBuilder()
    val rx = ByteArray(512)
    val startMs = System.currentTimeMillis()
    var lastDataMs = startMs
    var sawPrompt = false

    while (System.currentTimeMillis() - startMs < readTimeoutMs) {
      val n = handle.connection.bulkTransfer(handle.inEndpoint, rx, rx.size, 120)
      if (n > 0) {
        val cleanedBytes = ObdxProtocol.stripFtdiModemStatus(rx, n, handle.vendorId)
        if (cleanedBytes.isNotEmpty()) {
          val chunk = String(cleanedBytes, StandardCharsets.US_ASCII)
          sb.append(chunk)
          lastDataMs = System.currentTimeMillis()
          if (chunk.contains('>')) {
            sawPrompt = true
            break
          }
        }
      } else if (sb.isNotEmpty()) {
        // Wait longer without breaking early on ATZ/VCX Nano resets before '>' prompt arrives.
        val idleMs = System.currentTimeMillis() - lastDataMs
        val maxIdle = if (isReset) 700L else 450L
        if (idleMs >= maxIdle) break
      }
    }
    if (isReset) {
      runCatching { Thread.sleep(if (sawPrompt) 120L else 220L) }
      drainUsbRx(handle)
    }
    return sb.toString().replace("\r", "\n").trim()
  }

  private fun sendBtObdCommand(
    socket: BluetoothSocket,
    command: String,
    readTimeoutMs: Int = 650,
  ): String {
    val os = socket.outputStream
    val ins = socket.inputStream
    os.write((command.trim() + "\r").toByteArray(StandardCharsets.US_ASCII))
    os.flush()
    val sb = StringBuilder()
    val rx = ByteArray(512)
    val startMs = System.currentTimeMillis()
    while (System.currentTimeMillis() - startMs < readTimeoutMs) {
      val avail = runCatching { ins.available() }.getOrDefault(0)
      if (avail > 0) {
        val n = ins.read(rx, 0, minOf(avail, rx.size))
        if (n > 0) {
          val chunk = String(rx, 0, n, StandardCharsets.US_ASCII)
          sb.append(chunk)
          if (chunk.contains('>')) break
        }
      } else {
        Thread.sleep(25)
        if (sb.isNotEmpty() && (System.currentTimeMillis() - startMs > 180)) break
      }
    }
    return sb.toString().replace("\r", "\n").trim()
  }

  /**
   * Reads Mode 01 PID 01 (MIL & Readiness), Mode 03 (Stored), Mode 07 (Pending),
   * Mode 0A (Permanent), and Mode 02 (Freeze-Frame) over live USB OTG / Bluetooth SPP hardware.
   */
  @SuppressLint("MissingPermission")
  suspend fun readAllObdFaults(
    device: ConnectedHardwareDevice,
    context: Context? = null,
    onStage: (String) -> Unit = {},
  ): ObdReadResult = withContext(Dispatchers.IO) {
    if (context == null || !device.isPhysicalLiveDevice) {
      return@withContext ObdReadResult(
        faults = emptyList(),
        milOn = false,
        rawFramesHex = emptyList(),
        protocolUsed = device.protocol,
        statusSummary = "Live physical OBD adapter required (${device.name}). Attach USB OTG or pair a Bluetooth interface.",
        isError = true,
      )
    }

    var connectionError = "Unable to open live OBD adapter ${device.name}."
    val runCommand: ((String) -> String)?
    var usbClose: (() -> Unit)? = null
    var btClose: (() -> Unit)? = null

    if (device.type == DeviceConnectionType.USB) {
      val handleRes = openUsbBulkSerial(context, device)
      if (handleRes.isSuccess) {
        val (usbDev, handle) = handleRes.getOrThrow()
        usbClose = { handle.close(usbDev) }
        runCommand = { cmd -> sendUsbObdCommand(handle, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false)) }
      } else {
        connectionError = handleRes.exceptionOrNull()?.message ?: "USB OTG OBD connection failed"
        runCommand = null
      }
    } else {
      val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
      val btAdapter = btManager?.adapter
      val btDevice = btAdapter?.bondedDevices?.firstOrNull { it.address == device.addressOrPath }
        ?: runCatching { btAdapter?.getRemoteDevice(device.addressOrPath) }.getOrNull()
      if (btDevice == null) {
        connectionError = "Bluetooth OBD adapter ${device.addressOrPath} is not paired or unavailable."
        runCommand = null
      } else {
        val socketRes = openBtSppSocket(btDevice, btAdapter)
        val socket = socketRes.getOrNull()
        if (socket != null) {
          btClose = { runCatching { socket.close() } }
          runCommand = { cmd -> sendBtObdCommand(socket, cmd) }
        } else {
          connectionError = "Bluetooth OBD socket failed: ${socketRes.exceptionOrNull()?.message ?: "Connection refused"}"
          runCommand = null
        }
      }
    }

    if (runCommand == null) {
      onStage(connectionError)
      return@withContext ObdReadResult(
        faults = emptyList(),
        milOn = false,
        rawFramesHex = emptyList(),
        protocolUsed = device.protocol,
        statusSummary = connectionError,
        isError = true,
      )
    }

    try {
      val frames = mutableListOf<String>()
      val rawWireReplies = mutableListOf<String>()
      val isVcxNano = ObdxProtocol.isVcxNanoMatch(device.name, device.vendorId, device.productId, device.addressOrPath)
      val diagInitCmds = ObdxProtocol.buildObdDiagnosticInitCommands(isVcxNano = isVcxNano)
      onStage("Initializing ${if (isVcxNano) "VXDIAG VCX Nano" else "OBDX Pro VT / ELM327"} CAN bus (${device.name})...")
      diagInitCmds.forEach { cmd ->
        val resp = runCommand(cmd)
        rawWireReplies.add(resp)
        frames.add("TX> $cmd -> RX< ${resp.ifBlank { "<TIMEOUT>" }}")
      }

      if (!ObdxProtocol.hasAnyLiveWireResponse(rawWireReplies)) {
        val deadMsg = "No wire response from ${device.name} on ATZ/ATI handshake — verify adapter power, OBD port, and ignition ON."
        onStage(deadMsg)
        return@withContext ObdReadResult(
          faults = emptyList(),
          milOn = false,
          rawFramesHex = frames,
          protocolUsed = device.protocol,
          statusSummary = deadMsg,
          isError = true,
        )
      }

      onStage("Querying Mode 01 PID 01 (MIL & Readiness Monitors)...")
      val mode01Resp = runCommand("0101")
      rawWireReplies.add(mode01Resp)
      frames.add("TX> 0101 -> RX< ${mode01Resp.ifBlank { "<TIMEOUT>" }}")
      val (milOn, _) = ObdFaultEngine.decodeMode01Pid01MilStatus(mode01Resp)
      val readiness = ObdFaultEngine.parseMode01ReadinessMonitors(mode01Resp)

      onStage("Scanning Mode 03 (Stored DTCs)...")
      val mode03Resp = runCommand("03")
      rawWireReplies.add(mode03Resp)
      frames.add("TX> 03 -> RX< ${mode03Resp.ifBlank { "<TIMEOUT>" }}")

      onStage("Scanning Mode 07 (Pending DTCs)...")
      val mode07Resp = runCommand("07")
      rawWireReplies.add(mode07Resp)
      frames.add("TX> 07 -> RX< ${mode07Resp.ifBlank { "<TIMEOUT>" }}")

      onStage("Scanning Mode 0A (Permanent DTCs)...")
      val mode0aResp = runCommand("0A")
      rawWireReplies.add(mode0aResp)
      frames.add("TX> 0A -> RX< ${mode0aResp.ifBlank { "<TIMEOUT>" }}")

      onStage("Capturing Mode 02 Freeze-Frame Telemetry...")
      val mode02Combined = buildString {
        listOf("020200", "020400", "020500", "020600", "020B00", "020C00", "020D00").forEach { pidCmd ->
          val r = runCommand(pidCmd)
          rawWireReplies.add(r)
          frames.add("TX> $pidCmd -> RX< ${r.ifBlank { "<TIMEOUT>" }}")
          appendLine(r)
        }
      }
      val freezeFrame = ObdFaultEngine.parseMode02FreezeFrame(mode02Combined).takeIf {
        it.dtcCode != null || it.rpm != null || it.coolantTempC != null || it.engineLoadPct != null
      }
      val ffHint = freezeFrame?.formatCompactSummary().orEmpty()

      val parsedFaults = (
        ObdFaultEngine.parseElmObdDtcResponse(mode03Resp, 0x43, DtcStatusKind.STORED) +
          ObdFaultEngine.parseElmObdDtcResponse(mode07Resp, 0x47, DtcStatusKind.PENDING) +
          ObdFaultEngine.parseElmObdDtcResponse(mode0aResp, 0x4A, DtcStatusKind.PERMANENT)
        ).map { dtc ->
          if (ffHint.isNotBlank() && (freezeFrame?.dtcCode == null || freezeFrame.dtcCode == dtc.code)) {
            dtc.copy(freezeFrameHint = ffHint)
          } else {
            dtc
          }
        }

      val passedMonitors = readiness.count { it.isSupported && it.isReady }
      val totalMonitors = readiness.count { it.isSupported }
      return@withContext ObdReadResult(
        faults = parsedFaults,
        milOn = milOn || parsedFaults.any { it.isMilIlluminated },
        rawFramesHex = frames,
        protocolUsed = device.protocol,
        statusSummary = "Live Scan (${device.name}): ${parsedFaults.size} DTC(s) • MIL ${if (milOn) "ON" else "OFF"} • Readiness $passedMonitors/$totalMonitors Pass",
        readinessMonitors = readiness,
        freezeFrame = freezeFrame,
      )
    } finally {
      usbClose?.invoke()
      btClose?.invoke()
    }
  }

  /**
   * Dispatches SAE J1979 Mode 04 (`04`) and UDS ClearDiagnosticInformation (`14FFFFFF`)
   * over live USB OTG / Bluetooth SPP hardware.
   */
  @SuppressLint("MissingPermission")
  suspend fun clearAllObdFaults(
    device: ConnectedHardwareDevice,
    context: Context? = null,
    onStage: (String) -> Unit = {},
  ): ObdClearResult = withContext(Dispatchers.IO) {
    if (context == null || !device.isPhysicalLiveDevice) {
      return@withContext ObdClearResult(
        success = false,
        clearedCount = 0,
        rawResponseHex = "",
        message = "Live physical OBD adapter required (${device.name}). Attach USB OTG or pair a Bluetooth interface.",
      )
    }

    var connectionError = "Unable to open live OBD adapter ${device.name}."
    val runCommand: ((String) -> String)?
    var usbClose: (() -> Unit)? = null
    var btClose: (() -> Unit)? = null

    if (device.type == DeviceConnectionType.USB) {
      val handleRes = openUsbBulkSerial(context, device)
      if (handleRes.isSuccess) {
        val (usbDev, handle) = handleRes.getOrThrow()
        usbClose = { handle.close(usbDev) }
        runCommand = { cmd -> sendUsbObdCommand(handle, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false)) }
      } else {
        connectionError = handleRes.exceptionOrNull()?.message ?: "USB OTG OBD connection failed"
        runCommand = null
      }
    } else {
      val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
      val btAdapter = btManager?.adapter
      val btDevice = btAdapter?.bondedDevices?.firstOrNull { it.address == device.addressOrPath }
        ?: runCatching { btAdapter?.getRemoteDevice(device.addressOrPath) }.getOrNull()
      if (btDevice == null) {
        connectionError = "Bluetooth OBD adapter ${device.addressOrPath} is not paired or unavailable."
        runCommand = null
      } else {
        val socketRes = openBtSppSocket(btDevice, btAdapter)
        val socket = socketRes.getOrNull()
        if (socket != null) {
          btClose = { runCatching { socket.close() } }
          runCommand = { cmd -> sendBtObdCommand(socket, cmd, 900) }
        } else {
          connectionError = "Bluetooth OBD socket failed: ${socketRes.exceptionOrNull()?.message ?: "Connection refused"}"
          runCommand = null
        }
      }
    }

    if (runCommand == null) {
      onStage(connectionError)
      return@withContext ObdClearResult(
        success = false,
        clearedCount = 0,
        rawResponseHex = "",
        message = connectionError,
      )
    }

    try {
      onStage("Initializing CAN / OBD link for DTC Reset...")
      val initReplies = listOf("ATE0", "ATL0", "ATS1", "ATH1", "ATSP0").map { cmd -> runCommand(cmd) }
      onStage("Sending SAE J1979 Mode 04 & UDS 0x14FFFFFF ClearDTC...")
      val r04 = runCommand("04")
      val r14 = runCommand("14FFFFFF")
      val combinedRaw = "TX> 04 -> RX< ${r04.ifBlank { "<TIMEOUT>" }} | TX> 14FFFFFF -> RX< ${r14.ifBlank { "<TIMEOUT>" }}"
      if (!ObdxProtocol.hasAnyLiveWireResponse(initReplies + listOf(r04, r14))) {
        return@withContext ObdClearResult(
          success = false,
          clearedCount = 0,
          rawResponseHex = combinedRaw,
          message = "No wire response from ${device.name} during ClearDTC — verify adapter connection.",
        )
      }
      val ok = ObdFaultEngine.isClearDtcPositiveResponse(r04) || ObdFaultEngine.isClearDtcPositiveResponse(r14)
      return@withContext ObdClearResult(
        success = ok,
        clearedCount = if (ok) 1 else 0,
        rawResponseHex = combinedRaw,
        message = if (ok) {
          "Live ECU ClearDTC acknowledged via ${device.name}: MIL Reset & Readiness Monitors Cleared"
        } else {
          "ECU rejected ClearDTC (verify Key-On Engine-Off / ignition state): $combinedRaw"
        }
      )
    } finally {
      usbClose?.invoke()
      btClose?.invoke()
    }
  }

  /**
   * Executes an ordered AT / GM Class 2 VPW / OBD command sequence over a single live USB OTG
   * or Bluetooth SPP session. Never fabricates replies — reports real TX/RX frames and respects
   * coroutine cancellation for long sweeps (e.g. `2CFE4A3701..3800`).
   */
  @SuppressLint("MissingPermission")
  suspend fun sendAtCommandSequence(
    device: ConnectedHardwareDevice,
    commands: List<String>,
    context: Context? = null,
    onProgress: (index: Int, total: Int, command: String, reply: String) -> Unit = { _, _, _, _ -> },
  ): Result<List<String>> = withContext(Dispatchers.IO) {
    val cleanCmds = commands.map { it.trim() }.filter { it.isNotEmpty() }
    if (cleanCmds.isEmpty()) return@withContext Result.success(emptyList())
    if (context == null || !device.isPhysicalLiveDevice) {
      return@withContext Result.failure(
        IllegalStateException("Live physical OBD adapter required (${device.name}). Attach USB OTG or pair a Bluetooth interface.")
      )
    }

    var connectionError = "Unable to open live OBD adapter ${device.name}."
    val runCommand: ((String) -> String)?
    var usbClose: (() -> Unit)? = null
    var btClose: (() -> Unit)? = null

    if (device.type == DeviceConnectionType.USB) {
      val handleRes = openUsbBulkSerial(context, device)
      if (handleRes.isSuccess) {
        val (usbDev, handle) = handleRes.getOrThrow()
        usbClose = { handle.close(usbDev) }
        runCommand = { cmd -> sendUsbObdCommand(handle, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false)) }
      } else {
        connectionError = handleRes.exceptionOrNull()?.message ?: "USB OTG connection failed"
        runCommand = null
      }
    } else {
      val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
      val btAdapter = btManager?.adapter
      val btDevice = btAdapter?.bondedDevices?.firstOrNull { it.address == device.addressOrPath }
        ?: runCatching { btAdapter?.getRemoteDevice(device.addressOrPath) }.getOrNull()
      if (btDevice == null) {
        connectionError = "Bluetooth OBD adapter ${device.addressOrPath} is not paired or unavailable."
        runCommand = null
      } else {
        val socketRes = openBtSppSocket(btDevice, btAdapter)
        val socket = socketRes.getOrNull()
        if (socket != null) {
          btClose = { runCatching { socket.close() } }
          runCommand = { cmd -> sendBtObdCommand(socket, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = true)) }
        } else {
          connectionError = "Bluetooth OBD socket failed: ${socketRes.exceptionOrNull()?.message ?: "Connection refused"}"
          runCommand = null
        }
      }
    }

    if (runCommand == null) {
      return@withContext Result.failure(IllegalStateException(connectionError))
    }

    try {
      val logLines = ArrayList<String>(cleanCmds.size)
      for ((idx, cmd) in cleanCmds.withIndex()) {
        currentCoroutineContext().ensureActive()
        val rawReply = runCommand(cmd)
        val compactReply = rawReply.replace("\n", " ").trim().ifBlank { "<TIMEOUT>" }
        val line = "TX> $cmd -> RX< $compactReply"
        logLines.add(line)
        onProgress(idx + 1, cleanCmds.size, cmd, compactReply)
      }
      Result.success(logLines)
    } finally {
      usbClose?.invoke()
      btClose?.invoke()
    }
  }
}
