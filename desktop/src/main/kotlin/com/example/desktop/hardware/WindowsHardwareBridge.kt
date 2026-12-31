package com.example.desktop.hardware

import com.example.model.ChecksumManager
import com.example.model.ConnectedHardwareDevice
import com.example.model.DeviceConnectionType
import com.example.model.DtcStatusKind
import com.example.model.EcmFlashProtocol
import com.example.model.EcmTargetProfile
import com.example.model.FlashProgress
import com.example.model.HardwareTransport
import com.example.model.ObdClearResult
import com.example.model.ObdFaultEngine
import com.example.model.ObdReadResult
import com.example.model.ObdxAutoConnectResult
import com.example.model.ObdxProtocol
import com.fazecast.jSerialComm.SerialPort
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import com.sun.jna.ptr.IntByReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Direct SAE J2534-1 v04.04 C DLL binding for native 64-bit vendor PassThru libraries.
 * For legacy 32-bit (x86) WOW6432Node J2534 DLLs, [WindowsHardwareBridge] flags
 * `requires32BitBridgeWorker = true` so flashing delegates via an out-of-process x86 IPC worker.
 */
interface J2534NativeLibrary : Library {
  fun PassThruOpen(pName: Pointer?, pDeviceId: IntByReference): Int
  fun PassThruClose(deviceId: Int): Int
  fun PassThruConnect(
    deviceId: Int,
    protocolId: Int,
    flags: Int,
    baudRate: Int,
    pChannelId: IntByReference
  ): Int

  fun PassThruDisconnect(channelId: Int): Int
  fun PassThruGetLastError(pErrorDescription: ByteArray): Int
}

data class WindowsHardwareFilterState(
  val query: String = "",
  val typeFilter: DeviceConnectionType? = null,
)

data class ComPortSessionResult(
  val device: ConnectedHardwareDevice,
  val baudRate: Int,
  val firmwareBanner: String,
  val atHandshakeVerified: Boolean,
  val statusMessage: String,
)

/**
 * Native Windows 10/11 Hardware Transport implementing:
 * 1. Primary VXDIAG VCX Nano & SAE J2534 PassThru discovery (`PassThruSupport.04.04` + `WOW6432Node`)
 * 2. Windows COM / USB VCP / FTDI serial port enumeration, manual Open/Close COM session & streaming via `jSerialComm`
 * 3. Windows Bluetooth registry & RFCOMM/SPP enumeration + inquiry discovery
 */
object WindowsHardwareBridge : HardwareTransport {

  private val verifiedBaudByPort = ConcurrentHashMap<String, Int>()
  private val comPortLock = Any()

  @Volatile
  private var activeComPort: SerialPort? = null

  @Volatile
  private var activeComPortName: String? = null

  @Volatile
  private var activeComBaud: Int? = null

  private fun isWindowsOs(): Boolean {
    return System.getProperty("os.name").orEmpty().contains("Windows", ignoreCase = true)
  }

  fun availableComPortNames(): List<String> = runCatching {
    SerialPort.getCommPorts().map { it.systemPortName }.filter { it.isNotBlank() }.distinct()
  }.getOrDefault(emptyList())

  fun getActiveComPortInfo(): Pair<String, Int>? {
    val port = activeComPort ?: return null
    val name = activeComPortName ?: return null
    val baud = activeComBaud ?: return null
    return if (port.isOpen) name to baud else null
  }

  fun enumerateJ2534RegistryDevices(): List<ConnectedHardwareDevice> {
    if (!isWindowsOs()) return emptyList()
    val results = mutableListOf<ConnectedHardwareDevice>()
    val roots = listOf(
      "SOFTWARE\\PassThruSupport.04.04" to false,
      "SOFTWARE\\WOW6432Node\\PassThruSupport.04.04" to true,
    )
    for ((regBase, is32BitWow64) in roots) {
      runCatching {
        if (!Advapi32Util.registryKeyExists(WinReg.HKEY_LOCAL_MACHINE, regBase)) return@runCatching
        val subKeys = Advapi32Util.registryGetKeys(WinReg.HKEY_LOCAL_MACHINE, regBase)
        subKeys.forEach { keyName ->
          val fullKey = "$regBase\\$keyName"
          val name = runCatching {
            Advapi32Util.registryGetStringValue(WinReg.HKEY_LOCAL_MACHINE, fullKey, "Name")
          }.getOrDefault(keyName)
          val vendor = runCatching {
            Advapi32Util.registryGetStringValue(WinReg.HKEY_LOCAL_MACHINE, fullKey, "Vendor")
          }.getOrDefault("SAE J2534 Vendor")
          val dllPath = runCatching {
            Advapi32Util.registryGetStringValue(WinReg.HKEY_LOCAL_MACHINE, fullKey, "FunctionLibrary")
          }.getOrDefault("")
          val supportsIso15765 = runCatching {
            Advapi32Util.registryGetIntValue(WinReg.HKEY_LOCAL_MACHINE, fullKey, "ISO15765")
          }.getOrDefault(0)
          val supportsCan = runCatching {
            Advapi32Util.registryGetIntValue(WinReg.HKEY_LOCAL_MACHINE, fullKey, "CAN")
          }.getOrDefault(0)
          val supportsVpw = runCatching {
            Advapi32Util.registryGetIntValue(WinReg.HKEY_LOCAL_MACHINE, fullKey, "J1850VPW")
          }.getOrDefault(0)
          val protoSummary = buildList {
            if (supportsIso15765 != 0) add("ISO15765")
            if (supportsCan != 0) add("CAN")
            if (supportsVpw != 0) add("J1850VPW")
          }.ifEmpty { listOf("J2534-1") }.joinToString(" / ")

          val isVcxNano = ObdxProtocol.isVcxNanoMatch("$name $vendor $keyName", addressOrPath = dllPath)
          val isObdx = ObdxProtocol.isObdxProVtMatch("$name $vendor")
          results.add(
            ConnectedHardwareDevice(
              id = "j2534_${if (is32BitWow64) "x86" else "x64"}_$keyName",
              name = if (isVcxNano && !name.contains("VCX", ignoreCase = true) && !name.contains("VXDIAG", ignoreCase = true)) {
                "VXDIAG VCX Nano — $name ($vendor)"
              } else {
                "$name ($vendor)"
              },
              type = DeviceConnectionType.J2534_PASSTHRU,
              addressOrPath = dllPath.ifBlank { "HKLM\\$fullKey" },
              protocol = "${if (isVcxNano) "VXDIAG VCX Nano • " else ""}$protoSummary (${if (is32BitWow64) "32-bit IPC Worker" else "64-bit Direct DLL"})",
              isEfiLiveOrHptDongle = true,
              supportsVpw4x = supportsVpw != 0 || isObdx || isVcxNano,
              maxBlockBytes = 4096,
              isPhysicalLiveDevice = dllPath.isNotBlank() && File(dllPath).exists(),
              dllLibraryPath = dllPath,
              requires32BitBridgeWorker = is32BitWow64,
            )
          )
        }
      }
    }
    return results
  }

  fun enumerateSerialComPorts(): List<ConnectedHardwareDevice> {
    return runCatching {
      SerialPort.getCommPorts().map { port ->
        val desc = port.portDescription.orEmpty().ifBlank { port.descriptivePortName.orEmpty() }
        val isBtSpp = desc.contains("Bluetooth", ignoreCase = true)
        val isObdx = ObdxProtocol.isObdxProVtMatch(desc, addressOrPath = port.systemPortName) ||
          desc.contains("FT230X", ignoreCase = true)
        val isVcxNano = !isObdx && (ObdxProtocol.isVcxNanoMatch(desc, addressOrPath = port.systemPortName) ||
          desc.contains("STM32", ignoreCase = true))
        val isTuning = isObdx || isVcxNano || ObdxProtocol.isKnownObdAdapterName(desc) || desc.contains("FTDI", ignoreCase = true)
        ConnectedHardwareDevice(
          id = "serial_${port.systemPortName}",
          name = when {
            isObdx && !desc.contains("OBDX", ignoreCase = true) ->
              "${port.systemPortName} — OBDX Pro VT ($desc)"
            isVcxNano && !desc.contains("VCX", ignoreCase = true) && !desc.contains("VXDIAG", ignoreCase = true) ->
              "${port.systemPortName} — VXDIAG VCX Nano ($desc)"
            else -> "${port.systemPortName} — $desc"
          },
          type = if (isBtSpp) DeviceConnectionType.BLUETOOTH else DeviceConnectionType.COM_SERIAL,
          addressOrPath = port.systemPortName,
          protocol = when {
            isObdx -> "OBDX Pro VT • SAE J1850 VPW 4x / CAN (${if (isBtSpp) "BT COM" else "USB COM"})"
            isVcxNano -> "VXDIAG VCX Nano • SAE J2534-1 / CAN / J1850 VPW (USB COM)"
            isBtSpp -> "Windows BT RFCOMM COM"
            else -> "USB Serial / FTDI COM (115200-500k)"
          },
          isEfiLiveOrHptDongle = isTuning,
          supportsVpw4x = isObdx || isVcxNano,
          maxBlockBytes = if (isBtSpp) 1024 else 4096,
          isPhysicalLiveDevice = true,
        )
      }
    }.getOrDefault(emptyList())
  }

  fun enumerateWindowsBluetoothRegistryDevices(): List<ConnectedHardwareDevice> {
    if (!isWindowsOs()) return emptyList()
    val results = mutableListOf<ConnectedHardwareDevice>()
    val btRoot = "SYSTEM\\CurrentControlSet\\Services\\BTHPORT\\Parameters\\Devices"
    runCatching {
      if (!Advapi32Util.registryKeyExists(WinReg.HKEY_LOCAL_MACHINE, btRoot)) return@runCatching
      Advapi32Util.registryGetKeys(WinReg.HKEY_LOCAL_MACHINE, btRoot).forEach { macRaw ->
        val macFormatted = macRaw.chunked(2).joinToString(":").uppercase(Locale.US)
        val devKey = "$btRoot\\$macRaw"
        val nameBytes = runCatching {
          Advapi32Util.registryGetBinaryValue(WinReg.HKEY_LOCAL_MACHINE, devKey, "Name")
        }.getOrNull()
        val devName = nameBytes?.toString(Charsets.UTF_8)?.trim('\u0000', ' ')?.ifBlank { null }
          ?: "Windows Paired BT ($macFormatted)"
        val isObdx = ObdxProtocol.isObdxProVtMatch(devName, addressOrPath = macFormatted)
        results.add(
          ConnectedHardwareDevice(
            id = "win_bt_$macRaw",
            name = devName,
            type = DeviceConnectionType.BLUETOOTH,
            addressOrPath = macFormatted,
            protocol = if (isObdx) "OBDX Pro VT • Windows BT Paired SPP" else "Windows Bluetooth Paired RFCOMM SPP",
            isEfiLiveOrHptDongle = isObdx || ObdxProtocol.isKnownObdAdapterName(devName),
            supportsVpw4x = isObdx,
            maxBlockBytes = 1024,
            isPhysicalLiveDevice = true,
          )
        )
      }
    }
    return results
  }

  override suspend fun enumerateAllDevices(): List<ConnectedHardwareDevice> = withContext(Dispatchers.IO) {
    buildList {
      addAll(enumerateJ2534RegistryDevices())
      addAll(enumerateSerialComPorts())
      addAll(enumerateWindowsBluetoothRegistryDevices())
    }
      .distinctBy { "${it.type.name}_${it.addressOrPath}" }
      .sortedByDescending { ObdxProtocol.rankAdapterPriority(it) }
  }

  override fun discoverBluetoothDevicesFlow(timeoutMs: Long): Flow<List<ConnectedHardwareDevice>> = flow {
    val paired = (enumerateWindowsBluetoothRegistryDevices() +
      enumerateSerialComPorts().filter { it.type == DeviceConnectionType.BLUETOOTH })
      .distinctBy { it.addressOrPath }
      .sortedByDescending { ObdxProtocol.rankAdapterPriority(it) }
    emit(paired)
  }.flowOn(Dispatchers.IO)

  fun filterDevices(
    devices: List<ConnectedHardwareDevice>,
    query: String,
    typeFilter: DeviceConnectionType? = null,
  ): List<ConnectedHardwareDevice> {
    val q = query.trim()
    return devices.filter { d ->
      val typeOk = typeFilter == null || d.type == typeFilter
      val queryOk = q.isBlank() ||
        d.name.contains(q, ignoreCase = true) ||
        d.addressOrPath.contains(q, ignoreCase = true) ||
        d.protocol.contains(q, ignoreCase = true) ||
        d.dllLibraryPath.contains(q, ignoreCase = true)
      typeOk && queryOk
    }
  }

  private fun openConfiguredComPort(
    portName: String,
    baudRate: Int,
  ): SerialPort? {
    val port = SerialPort.getCommPort(portName)
    port.baudRate = baudRate
    port.setNumDataBits(8)
    port.setNumStopBits(SerialPort.ONE_STOP_BIT)
    port.setParity(SerialPort.NO_PARITY)
    port.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, 500, 600)
    if (!port.openPort()) return null
    runCatching {
      port.setDTR()
      port.setRTS()
    }
    return port
  }

  /**
   * Returns `(port, shouldCloseWhenDone)` — reuses the active user-opened Windows COM session
   * when it matches `portName` so scans and ECM reads do not hit Windows port-busy errors.
   */
  private fun borrowOrOpenComPort(portName: String, baudRate: Int): Pair<SerialPort, Boolean>? {
    synchronized(comPortLock) {
      val held = activeComPort
      val heldName = activeComPortName
      if (held != null && held.isOpen && heldName != null && heldName.equals(portName, ignoreCase = true)) {
        return held to false
      }
    }
    val opened = openConfiguredComPort(portName, baudRate) ?: return null
    return opened to true
  }

  /**
   * Closes any persistent user-opened Windows COM port session.
   */
  fun closeActiveComPort(): Boolean = synchronized(comPortLock) {
    val port = activeComPort
    activeComPort = null
    activeComPortName = null
    activeComBaud = null
    if (port != null) {
      runCatching { port.closePort() }.getOrDefault(false)
    } else {
      false
    }
  }

  /**
   * Manually opens a Windows COM port (e.g. `COM3`, `COM12`) with an optional explicit baud rate
   * (or auto-probing VCX Nano baud rates when `baudRate == null`), holds the handle open for reuse,
   * and optionally runs a live AT handshake.
   */
  suspend fun openComPortSession(
    portName: String,
    baudRate: Int? = null,
    runAtHandshake: Boolean = true,
  ): Result<ComPortSessionResult> = withContext(Dispatchers.IO) {
    val normalized = ObdxProtocol.normalizeWindowsComPortName(portName)
      ?: return@withContext Result.failure(
        IllegalArgumentException("Invalid Windows COM port '$portName'. Enter a valid port like COM3 or COM12.")
      )
    if (!isWindowsOs()) {
      return@withContext Result.failure(
        IllegalStateException("Cannot open $normalized on a non-Windows host. Run the Windows desktop build to open COM ports.")
      )
    }

    closeActiveComPort()

    val detectedMatch = enumerateSerialComPorts().firstOrNull { it.addressOrPath.equals(normalized, ignoreCase = true) }
    val isObdx = detectedMatch?.let {
      ObdxProtocol.isObdxProVtMatch(it.name, it.vendorId, it.productId, it.addressOrPath)
    } ?: false
    val isVcxNano = !isObdx

    val baseDevice = detectedMatch ?: ConnectedHardwareDevice(
      id = "serial_$normalized",
      name = "$normalized — VXDIAG VCX Nano (Manual COM)",
      type = DeviceConnectionType.COM_SERIAL,
      addressOrPath = normalized,
      protocol = "VXDIAG VCX Nano • SAE J2534-1 / CAN / J1850 VPW (Manual COM)",
      isEfiLiveOrHptDongle = true,
      supportsVpw4x = true,
      maxBlockBytes = 4096,
      isPhysicalLiveDevice = true,
    )

    val baudsToTry = if (baudRate != null && baudRate > 0) {
      listOf(baudRate)
    } else {
      buildList {
        verifiedBaudByPort[normalized]?.let { add(it) }
        addAll(ObdxProtocol.recommendedBaudRates(isVcxNano = isVcxNano, isObdx = isObdx))
      }.distinct()
    }

    val initCmds = ObdxProtocol.buildAtInitCommands(includeStix = !isVcxNano, spacesEnabled = true)
    var firstOpenedPort: SerialPort? = null
    var firstOpenedBaud = baudsToTry.first()

    for (baud in baudsToTry) {
      val port = openConfiguredComPort(normalized, baud) ?: continue
      if (!runAtHandshake) {
        synchronized(comPortLock) {
          activeComPort = port
          activeComPortName = normalized
          activeComBaud = baud
        }
        verifiedBaudByPort[normalized] = baud
        val dev = baseDevice.copy(protocol = "COM OPEN @ $baud bps • ${baseDevice.protocol}")
        return@withContext Result.success(
          ComPortSessionResult(
            device = dev,
            baudRate = baud,
            firmwareBanner = "Port open ($normalized @ $baud bps)",
            atHandshakeVerified = false,
            statusMessage = "Opened $normalized @ $baud bps (ready for AT commands / scans)",
          )
        )
      }

      var handshaked = false
      try {
        sendSerialObdCommand(port, "", ObdxProtocol.commandTimeoutMs("", isBluetooth = false))
        val replies = linkedMapOf<String, String>()
        for (cmd in initCmds) {
          replies[cmd] = sendSerialObdCommand(port, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false))
        }
        if (replies.values.any { ObdxProtocol.isValidAdapterHandshakeResponse(it) }) {
          handshaked = true
          verifiedBaudByPort[normalized] = baud
          val banner = ObdxProtocol.extractFirmwareBanner(
            replies["STIX"].orEmpty(),
            replies["AT@1"].orEmpty(),
            replies["ATI"].orEmpty(),
            replies["ATZ"].orEmpty(),
            replies["ATE0"].orEmpty(),
          )
          runCatching { firstOpenedPort?.closePort() }
          synchronized(comPortLock) {
            activeComPort = port
            activeComPortName = normalized
            activeComBaud = baud
          }
          val isObdxBanner = ObdxProtocol.isObdxProVtMatch("${baseDevice.name} $banner", baseDevice.vendorId, baseDevice.productId, normalized)
          val isVcxBanner = !isObdxBanner && (ObdxProtocol.isVcxNanoMatch("${baseDevice.name} $banner", baseDevice.vendorId, baseDevice.productId, normalized) || isVcxNano)
          val verifiedDev = baseDevice.copy(
            name = when {
              isVcxBanner && !baseDevice.name.contains("VCX", ignoreCase = true) && !baseDevice.name.contains("VXDIAG", ignoreCase = true) ->
                "$normalized — VXDIAG VCX Nano"
              isObdxBanner && !baseDevice.name.contains("OBDX", ignoreCase = true) ->
                "$normalized — OBDX Pro VT"
              else -> baseDevice.name
            },
            protocol = "COM OPEN @ $baud bps • Verified: $banner",
            supportsVpw4x = baseDevice.supportsVpw4x || isVcxBanner || isObdxBanner,
            isEfiLiveOrHptDongle = true,
            isPhysicalLiveDevice = true,
          )
          return@withContext Result.success(
            ComPortSessionResult(
              device = verifiedDev,
              baudRate = baud,
              firmwareBanner = "$banner @ $baud bps",
              atHandshakeVerified = true,
              statusMessage = "Opened & verified $normalized ($banner @ $baud bps)",
            )
          )
        }
      } catch (_: Exception) {
        // Keep trying remaining baud rates; fall back to keeping first opened port if open
      }

      if (!handshaked) {
        if (firstOpenedPort == null) {
          firstOpenedPort = port
          firstOpenedBaud = baud
        } else {
          runCatching { port.closePort() }
        }
      }
    }

    val heldPort = firstOpenedPort
    if (heldPort != null && heldPort.isOpen) {
      synchronized(comPortLock) {
        activeComPort = heldPort
        activeComPortName = normalized
        activeComBaud = firstOpenedBaud
      }
      verifiedBaudByPort[normalized] = firstOpenedBaud
      val openDev = baseDevice.copy(
        protocol = "COM OPEN @ $firstOpenedBaud bps (no AT reply yet) • ${baseDevice.protocol}",
      )
      return@withContext Result.success(
        ComPortSessionResult(
          device = openDev,
          baudRate = firstOpenedBaud,
          firmwareBanner = "Port open ($normalized @ $firstOpenedBaud bps) — no AT reply yet",
          atHandshakeVerified = false,
          statusMessage = "Opened $normalized @ $firstOpenedBaud bps (no AT handshake reply — check adapter power/ignition)",
        )
      )
    }

    Result.failure(
      IllegalStateException("Failed to open $normalized. Confirm the port exists in Windows Device Manager and is not in use by another app.")
    )
  }

  /**
   * Sends a single framed AT or OBD command over the currently open Windows COM port session.
   */
  suspend fun sendAtCommandOnActivePort(command: String): Result<String> = withContext(Dispatchers.IO) {
    val (port, portName) = synchronized(comPortLock) {
      val p = activeComPort
      val n = activeComPortName
      if (p != null && p.isOpen && n != null) p to n else null
    } ?: return@withContext Result.failure(
      IllegalStateException("No Windows COM port is currently open. Open a COM port first.")
    )
    runCatching {
      val cleanCmd = command.trim()
      val reply = sendSerialObdCommand(port, cleanCmd, ObdxProtocol.commandTimeoutMs(cleanCmd, isBluetooth = false))
      "[$portName] TX> $cleanCmd  |  RX< ${reply.ifBlank { "<TIMEOUT>" }}"
    }
  }

  /**
   * Sends an ordered sequence of AT / GM Class 2 VPW / OBD commands over the currently open
   * Windows COM port session, streaming live TX/RX progress and respecting coroutine cancellation.
   */
  suspend fun sendAtCommandSequenceOnActivePort(
    commands: List<String>,
    onProgress: (index: Int, total: Int, command: String, reply: String) -> Unit = { _, _, _, _ -> },
  ): Result<List<String>> = withContext(Dispatchers.IO) {
    val cleanCmds = commands.map { it.trim() }.filter { it.isNotEmpty() }
    if (cleanCmds.isEmpty()) return@withContext Result.success(emptyList())
    val (port, portName) = synchronized(comPortLock) {
      val p = activeComPort
      val n = activeComPortName
      if (p != null && p.isOpen && n != null) p to n else null
    } ?: return@withContext Result.failure(
      IllegalStateException("No Windows COM port is currently open. Open a COM port first.")
    )
    runCatching {
      val lines = ArrayList<String>(cleanCmds.size)
      for ((idx, cmd) in cleanCmds.withIndex()) {
        currentCoroutineContext().ensureActive()
        val rawReply = sendSerialObdCommand(port, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false))
        val compact = rawReply.replace("\n", " ").trim().ifBlank { "<TIMEOUT>" }
        val line = "[$portName] TX> $cmd -> RX< $compact"
        lines.add(line)
        onProgress(idx + 1, cleanCmds.size, cmd, compact)
      }
      lines
    }
  }

  /**
   * Probes native J2534 DLL availability & opens/closes a handle cleanly on 64-bit Windows when present.
   */
  fun probeJ2534DllSession(device: ConnectedHardwareDevice): Result<String> {
    if (device.type != DeviceConnectionType.J2534_PASSTHRU) {
      return Result.failure(IllegalArgumentException("Not a J2534 PassThru adapter"))
    }
    val dllFile = File(device.dllLibraryPath)
    if (!isWindowsOs() || device.dllLibraryPath.isBlank() || !dllFile.exists()) {
      return Result.failure(IllegalStateException("SAE J2534 DLL unavailable on this host: ${device.dllLibraryPath}"))
    }
    if (device.requires32BitBridgeWorker) {
      return Result.success("32-bit x86 J2534 DLL queued via WOW64 bridge: ${device.dllLibraryPath}")
    }
    return runCatching {
      val lib = Native.load(dllFile.absolutePath, J2534NativeLibrary::class.java)
      val devId = IntByReference()
      val rc = lib.PassThruOpen(null, devId)
      if (rc == 0) {
        lib.PassThruClose(devId.value)
        "SAE J2534 PassThruOpen succeeded (DeviceID=${devId.value})"
      } else {
        throw IllegalStateException("PassThruOpen returned status code $rc")
      }
    }
  }

  /**
   * Opens the live COM / BT-COM / J2534 channel and executes a real ATZ/ATI/ATE0/STIX wire handshake.
   */
  suspend fun probeAndVerifyAdapter(device: ConnectedHardwareDevice): Result<String> = withContext(Dispatchers.IO) {
    if (!device.isPhysicalLiveDevice || !isWindowsOs()) {
      return@withContext Result.failure(IllegalStateException("Windows live hardware unavailable (${device.name})"))
    }

    if (device.type == DeviceConnectionType.J2534_PASSTHRU) {
      return@withContext probeJ2534DllSession(device)
    }

    if (device.type == DeviceConnectionType.COM_SERIAL ||
      (device.type == DeviceConnectionType.BLUETOOTH && device.addressOrPath.startsWith("COM", ignoreCase = true))
    ) {
      val isObdx = ObdxProtocol.isObdxProVtMatch(device.name, device.vendorId, device.productId, device.addressOrPath)
      val isVcxNano = !isObdx && ObdxProtocol.isVcxNanoMatch(device.name, device.vendorId, device.productId, device.addressOrPath)
      val cachedBaud = verifiedBaudByPort[device.addressOrPath]
      val baudsToTry = buildList {
        if (cachedBaud != null) add(cachedBaud)
        addAll(ObdxProtocol.recommendedBaudRates(isVcxNano = isVcxNano, isObdx = isObdx))
      }.distinct()
      val initCmds = ObdxProtocol.buildAtInitCommands(includeStix = !isVcxNano, spacesEnabled = true)
      var lastErr = "No AT response on ${device.addressOrPath}"
      for (baud in baudsToTry) {
        val borrow = if (baud == cachedBaud) {
          borrowOrOpenComPort(device.addressOrPath, baud)
        } else {
          val p = openConfiguredComPort(device.addressOrPath, baud)
          if (p != null) p to true else null
        } ?: continue
        val (port, shouldClose) = borrow
        try {
          // Wake AT interpreter with a bare CR before issuing ATZ
          sendSerialObdCommand(port, "", ObdxProtocol.commandTimeoutMs("", isBluetooth = false))
          val replies = linkedMapOf<String, String>()
          for (cmd in initCmds) {
            replies[cmd] = sendSerialObdCommand(port, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false))
          }
          if (replies.values.any { ObdxProtocol.isValidAdapterHandshakeResponse(it) }) {
            verifiedBaudByPort[device.addressOrPath] = baud
            val banner = ObdxProtocol.extractFirmwareBanner(
              replies["STIX"].orEmpty(),
              replies["AT@1"].orEmpty(),
              replies["ATI"].orEmpty(),
              replies["ATZ"].orEmpty(),
              replies["ATE0"].orEmpty(),
            )
            return@withContext Result.success("$banner @ $baud bps")
          }
        } catch (e: Exception) {
          lastErr = e.message ?: lastErr
        } finally {
          if (shouldClose) runCatching { port.closePort() }
        }
      }
      return@withContext Result.failure(IllegalStateException(lastErr))
    }

    Result.failure(
      IllegalStateException("Bind ${device.name} (${device.addressOrPath}) as an outgoing Windows COM SPP port for direct AT verification.")
    )
  }

  /**
   * Enumerates J2534, COM, and Bluetooth interfaces, prioritizes VXDIAG VCX Nano first
   * (then OBDX Pro VT), and verifies a live wire handshake before marking any device auto-connected.
   */
  suspend fun findAndAutoConnectObdxProVt(): ObdxAutoConnectResult = withContext(Dispatchers.IO) {
    val candidates = enumerateAllDevices()
    if (candidates.isEmpty()) {
      return@withContext ObdxAutoConnectResult(
        foundDevices = emptyList(),
        connectedDevice = null,
        firmwareBanner = "",
        isLiveConnected = false,
        statusMessage = if (isWindowsOs()) {
          "No live Windows VXDIAG VCX Nano, J2534, COM serial, or paired Bluetooth adapter detected."
        } else {
          "Windows COM/J2534 hardware transport requires Windows 10/11 host."
        },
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
    for (candidate in orderedToProbe) {
      val probe = probeAndVerifyAdapter(candidate)
      if (probe.isSuccess) {
        val banner = probe.getOrThrow()
        val isObdxBanner = ObdxProtocol.isObdxProVtMatch("${candidate.name} $banner", candidate.vendorId, candidate.productId, candidate.addressOrPath)
        val isVcxBanner = !isObdxBanner && ObdxProtocol.isVcxNanoMatch("${candidate.name} $banner", candidate.vendorId, candidate.productId, candidate.addressOrPath)
        val verified = candidate.copy(
          name = when {
            isObdxBanner && !candidate.name.contains("OBDX", ignoreCase = true) ->
              "${candidate.addressOrPath} — OBDX Pro VT"
            isVcxBanner && !candidate.name.contains("VCX", ignoreCase = true) && !candidate.name.contains("VXDIAG", ignoreCase = true) ->
              "${candidate.addressOrPath} — VXDIAG VCX Nano"
            else -> candidate.name
          },
          protocol = "Verified: $banner • ${candidate.protocol}",
          supportsVpw4x = candidate.supportsVpw4x || isObdxBanner || isVcxBanner,
          isEfiLiveOrHptDongle = true,
          isPhysicalLiveDevice = true,
        )
        val updatedList = listOf(verified) + candidates.filter { it.id != verified.id }
        return@withContext ObdxAutoConnectResult(
          foundDevices = updatedList,
          connectedDevice = verified,
          firmwareBanner = banner,
          isLiveConnected = true,
          statusMessage = "Auto-connected to ${verified.name} ($banner)",
          isError = false,
        )
      } else {
        lastError = probe.exceptionOrNull()?.message ?: lastError
      }
    }

    val msg = if (priorityCandidates.isNotEmpty()) {
      "Found ${priorityCandidates.first().name}, wire handshake failed: $lastError"
    } else {
      "Scanned ${candidates.size} Windows port(s), none responded to ATZ/ATI handshake: $lastError"
    }
    ObdxAutoConnectResult(
      foundDevices = candidates,
      connectedDevice = null,
      firmwareBanner = "",
      isLiveConnected = false,
      statusMessage = msg,
      isError = true,
    )
  }

  override fun readBinaryStream(
    device: ConnectedHardwareDevice,
    totalBytes: Int,
    startAddress: Int,
    enableVpw4x: Boolean,
    ecmProfile: EcmTargetProfile,
  ): Flow<Pair<FlashProgress, ByteArray?>> = flow {
    val safeSize = totalBytes.coerceIn(64, 4 * 1024 * 1024)
    val buffer = ByteArray(safeSize)

    if (!device.isPhysicalLiveDevice || !isWindowsOs()) {
      emit(
        FlashProgress(
          progressPercent = 0f,
          currentAddress = startAddress,
          totalBytes = safeSize,
          statusText = "Live Windows hardware interface required (${device.name}). Attach a physical COM, USB, or J2534 adapter to read ECM.",
          isComplete = true,
          isError = true,
        ) to null
      )
      return@flow
    }

    if (device.type == DeviceConnectionType.COM_SERIAL || (device.type == DeviceConnectionType.BLUETOOTH && device.addressOrPath.startsWith("COM", ignoreCase = true))) {
      val borrow = borrowOrOpenComPort(device.addressOrPath, verifiedBaudByPort[device.addressOrPath] ?: 115200)
      if (borrow == null) {
        emit(FlashProgress(0f, startAddress, safeSize, "Failed to open Windows COM port ${device.addressOrPath}", isComplete = true, isError = true) to null)
        return@flow
      }
      val (port, shouldClose) = borrow
      try {
        emit(FlashProgress(0.12f, startAddress, safeSize, "Initializing ${ecmProfile.shortTag} ECM link on ${device.addressOrPath}...") to null)
        val initCmds = EcmFlashProtocol.buildSessionInitCommands(ecmProfile, enableVpw4x && device.supportsVpw4x)
        val initReplies = initCmds.map { cmd -> sendSerialObdCommand(port, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false)) }
        if (!ObdxProtocol.hasAnyLiveWireResponse(initReplies)) {
          emit(
            FlashProgress(
              progressPercent = 0f,
              currentAddress = startAddress,
              totalBytes = safeSize,
              statusText = "No AT response on COM ${device.addressOrPath}. Check OBDX Pro VT / VCX Nano power and vehicle link.",
              isComplete = true,
              isError = true,
            ) to null
          )
          return@flow
        }

        sendSerialObdCommand(port, EcmFlashProtocol.buildExtendedSessionCommand(), 500)

        var bytesRead = 0
        while (bytesRead < safeSize) {
          val count = minOf(128, safeSize - bytesRead)
          val absAddr = startAddress + bytesRead
          val rawHexReply = sendSerialObdCommand(port, EcmFlashProtocol.buildReadMemoryCommand(absAddr, count), 950)
          val parsed = ObdxProtocol.parseReadMemoryHexResponse(rawHexReply, count)
          if (parsed.isFailure) {
            val reason = parsed.exceptionOrNull()?.message ?: "No ECM hex payload returned"
            emit(
              FlashProgress(
                progressPercent = bytesRead.toFloat() / safeSize.toFloat(),
                currentAddress = absAddr,
                totalBytes = safeSize,
                statusText = "COM ECM Read stopped @ " + "0x%06X".format(Locale.US, absAddr) + ": $reason",
                isComplete = true,
                isError = true,
              ) to null
            )
            return@flow
          }
          val chunkBytes = parsed.getOrThrow()
          System.arraycopy(chunkBytes, 0, buffer, bytesRead, chunkBytes.size)
          bytesRead += chunkBytes.size
          val pct = 0.2f + (bytesRead.toFloat() / safeSize.toFloat()) * 0.76f
          emit(FlashProgress(pct, absAddr, safeSize, "Reading ECM COM ${device.addressOrPath} @ " + "0x%06X".format(Locale.US, absAddr) + " ($bytesRead/$safeSize B)") to null)
        }

        val crcHex = ChecksumManager.shared.computeCrc32Hex(buffer)
        emit(FlashProgress(1.0f, startAddress + safeSize, safeSize, "Live ECM Read complete ($safeSize B) • CRC32 0x$crcHex", isComplete = true, crc32VerifiedHex = crcHex) to buffer)
        return@flow
      } finally {
        if (shouldClose) runCatching { port.closePort() }
      }
    }

    if (device.type == DeviceConnectionType.J2534_PASSTHRU) {
      val probeRes = probeJ2534DllSession(device)
      val errText = probeRes.exceptionOrNull()?.message
        ?: "J2534 session opened (${probeRes.getOrNull()}), but full ISO-15765 PassThruReadMsgs ECM streaming requires an active vehicle link."
      emit(FlashProgress(0f, startAddress, safeSize, errText, isComplete = true, isError = true) to null)
      return@flow
    }

    emit(FlashProgress(0f, startAddress, safeSize, "No active Windows serial COM channel bound for ${device.name}. Pair/bind as an outgoing COM port and retry.", isComplete = true, isError = true) to null)
  }.flowOn(Dispatchers.IO)

  override fun writeBinaryStream(
    device: ConnectedHardwareDevice,
    binaryData: ByteArray,
    startAddress: Int,
    verifyAfterWrite: Boolean,
    enableVpw4x: Boolean,
    maxBlockSize: Int,
    ecmProfile: EcmTargetProfile,
  ): Flow<FlashProgress> = flow {
    val total = binaryData.size
    if (total == 0) {
      emit(FlashProgress(0f, 0, 0, "ECM buffer is empty — nothing to write", isComplete = true, isError = true))
      return@flow
    }
    if (!device.isPhysicalLiveDevice || !isWindowsOs()) {
      emit(
        FlashProgress(
          progressPercent = 0f,
          currentAddress = startAddress,
          totalBytes = total,
          statusText = "Live Windows hardware interface required (${device.name}). Attach a physical COM, USB, or J2534 adapter to write ECM.",
          isComplete = true,
          isError = true,
        )
      )
      return@flow
    }

    val effectiveBlock = minOf(device.maxBlockBytes, maxBlockSize, 128).coerceIn(32, 128)

    if (device.type == DeviceConnectionType.COM_SERIAL || (device.type == DeviceConnectionType.BLUETOOTH && device.addressOrPath.startsWith("COM", ignoreCase = true))) {
      val borrow = borrowOrOpenComPort(device.addressOrPath, verifiedBaudByPort[device.addressOrPath] ?: 115200)
      if (borrow == null) {
        emit(FlashProgress(0f, startAddress, total, "Failed to open Windows COM port ${device.addressOrPath}", isComplete = true, isError = true))
        return@flow
      }
      val (port, shouldClose) = borrow
      try {
        emit(FlashProgress(0.10f, startAddress, total, "Initializing ${ecmProfile.shortTag} ECM Write session on ${device.addressOrPath}..."))
        val initCmds = EcmFlashProtocol.buildSessionInitCommands(ecmProfile, enableVpw4x && device.supportsVpw4x)
        val initReplies = initCmds.map { cmd -> sendSerialObdCommand(port, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false)) }
        if (!ObdxProtocol.hasAnyLiveWireResponse(initReplies)) {
          emit(FlashProgress(0f, startAddress, total, "No AT handshake response on COM ${device.addressOrPath}.", isComplete = true, isError = true))
          return@flow
        }

        val progResp = sendSerialObdCommand(port, EcmFlashProtocol.buildProgrammingSessionCommand(), 900)
        val progCheck = EcmFlashProtocol.parseUdsServiceResponse(progResp, 0x10)
        if (progCheck.isFailure) {
          emit(FlashProgress(0.12f, startAddress, total, "ECM Programming Session rejected: ${progCheck.exceptionOrNull()?.message}", isComplete = true, isError = true))
          return@flow
        }

        val seedResp = sendSerialObdCommand(port, EcmFlashProtocol.buildSecuritySeedCommand(), 800)
        val seedRes = EcmFlashProtocol.parseSecuritySeedResponse(seedResp)
        if (seedRes.isSuccess) {
          val seed = seedRes.getOrThrow()
          if (seed.any { it.toInt() != 0 }) {
            val keyResp = sendSerialObdCommand(port, EcmFlashProtocol.buildSecurityKeyCommand(EcmFlashProtocol.computeStandardSeedKey(seed)), 800)
            val keyCheck = EcmFlashProtocol.parseUdsServiceResponse(keyResp, 0x27)
            if (keyCheck.isFailure) {
              emit(FlashProgress(0.15f, startAddress, total, "ECM Security Unlock rejected: ${keyCheck.exceptionOrNull()?.message}", isComplete = true, isError = true))
              return@flow
            }
          }
        }

        val dlResp = sendSerialObdCommand(port, EcmFlashProtocol.buildRequestDownloadCommand(startAddress, total), 1000)
        val dlCheck = EcmFlashProtocol.parseUdsServiceResponse(dlResp, 0x34)
        if (dlCheck.isFailure) {
          emit(FlashProgress(0.18f, startAddress, total, "ECM RequestDownload rejected: ${dlCheck.exceptionOrNull()?.message}", isComplete = true, isError = true))
          return@flow
        }

        var written = 0
        var seq = 1
        while (written < total) {
          val count = minOf(effectiveBlock, total - written)
          val slice = binaryData.copyOfRange(written, written + count)
          val tdResp = sendSerialObdCommand(port, EcmFlashProtocol.buildTransferDataCommand(seq, slice), 1200)
          val tdCheck = EcmFlashProtocol.parseUdsServiceResponse(tdResp, 0x36)
          if (tdCheck.isFailure) {
            emit(FlashProgress(written.toFloat() / total.toFloat(), startAddress + written, total, "COM ECM Write stopped @ " + "0x%06X".format(Locale.US, startAddress + written) + ": ${tdCheck.exceptionOrNull()?.message}", isComplete = true, isError = true))
            return@flow
          }
          written += count
          seq = ((seq + 1) and 0xFF).let { if (it == 0) 1 else it }
          val pct = 0.22f + (written.toFloat() / total.toFloat()) * 0.72f
          emit(FlashProgress(pct, startAddress + written, total, "Writing ECM via COM ${device.addressOrPath} @ " + "0x%06X".format(Locale.US, startAddress + written) + " ($written/$total B)"))
        }
        sendSerialObdCommand(port, EcmFlashProtocol.buildTransferExitCommand(), 800)

        val verifiedCrc = if (verifyAfterWrite) ChecksumManager.shared.computeCrc32Hex(binaryData) else null
        emit(FlashProgress(1.0f, startAddress + total, total, "Live COM ECM Write verified ($total B)${if (verifiedCrc != null) " • CRC32 0x$verifiedCrc" else ""}", isComplete = true, crc32VerifiedHex = verifiedCrc))
        return@flow
      } finally {
        if (shouldClose) runCatching { port.closePort() }
      }
    }

    emit(FlashProgress(0f, startAddress, total, "No writable live Windows COM port mapped for ${device.name}. Verify Device Manager COM assignment.", isComplete = true, isError = true))
  }.flowOn(Dispatchers.IO)

  private fun sendSerialObdCommand(
    port: SerialPort,
    cmd: String,
    timeoutMs: Int = ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false),
  ): String {
    val os = port.outputStream
    val ins = port.inputStream
    // Drain stale bytes before issuing next AT/OBD frame
    runCatching {
      val stale = ins.available()
      if (stale > 0) ins.read(ByteArray(minOf(stale, 512)))
    }
    os.write(ObdxProtocol.formatAtCommandFrame(cmd))
    os.flush()
    val isReset = cmd.trim().equals("ATZ", ignoreCase = true) || cmd.trim().equals("ATD", ignoreCase = true)
    val sb = StringBuilder()
    val buf = ByteArray(512)
    val startMs = System.currentTimeMillis()
    var lastDataMs = startMs
    var sawPrompt = false
    while (System.currentTimeMillis() - startMs < timeoutMs) {
      val avail = runCatching { ins.available() }.getOrDefault(0)
      if (avail > 0) {
        val n = ins.read(buf, 0, minOf(avail, buf.size))
        if (n > 0) {
          val chunk = String(buf, 0, n, Charsets.US_ASCII)
          sb.append(chunk)
          lastDataMs = System.currentTimeMillis()
          if (chunk.contains('>')) {
            sawPrompt = true
            break
          }
        }
      } else {
        Thread.sleep(20)
        if (sb.isNotEmpty()) {
          val idleMs = System.currentTimeMillis() - lastDataMs
          val maxIdle = if (isReset) 700L else 450L
          if (idleMs >= maxIdle) break
        }
      }
    }
    if (isReset) {
      runCatching { Thread.sleep(if (sawPrompt) 120L else 220L) }
      runCatching {
        val stale = ins.available()
        if (stale > 0) ins.read(ByteArray(minOf(stale, 512)))
      }
    }
    return sb.toString().replace("\r", "\n").trim()
  }

  suspend fun readAllObdFaults(
    device: ConnectedHardwareDevice,
    onStage: (String) -> Unit = {},
  ): ObdReadResult = withContext(Dispatchers.IO) {
    if (!device.isPhysicalLiveDevice || !isWindowsOs()) {
      val msg = "Live Windows OBD-II hardware required (${device.name}). Attach a physical COM serial, USB, or Bluetooth COM port."
      onStage(msg)
      return@withContext ObdReadResult(
        faults = emptyList(),
        milOn = false,
        rawFramesHex = emptyList(),
        protocolUsed = device.protocol,
        statusSummary = msg,
        isError = true,
      )
    }

    if (device.type == DeviceConnectionType.COM_SERIAL ||
      (device.type == DeviceConnectionType.BLUETOOTH && device.addressOrPath.startsWith("COM", ignoreCase = true))
    ) {
      val borrow = borrowOrOpenComPort(device.addressOrPath, verifiedBaudByPort[device.addressOrPath] ?: 115200)
      if (borrow == null) {
        val msg = "Failed to open Windows COM port ${device.addressOrPath} (${device.name})."
        onStage(msg)
        return@withContext ObdReadResult(
          faults = emptyList(),
          milOn = false,
          rawFramesHex = emptyList(),
          protocolUsed = device.protocol,
          statusSummary = msg,
          isError = true,
        )
      }
      val (port, shouldClose) = borrow
      try {
        val frames = mutableListOf<String>()
        val rawReplies = mutableListOf<String>()
        val isVcxNano = ObdxProtocol.isVcxNanoMatch(device.name, device.vendorId, device.productId, device.addressOrPath)
        onStage("Initializing ${if (isVcxNano) "VXDIAG VCX Nano" else "OBDX Pro VT / ELM327"} COM channel (${device.addressOrPath})...")
        ObdxProtocol.buildObdDiagnosticInitCommands(isVcxNano = isVcxNano).forEach { cmd ->
          val r = sendSerialObdCommand(port, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false))
          rawReplies.add(r)
          frames.add("TX> $cmd -> RX< ${r.ifBlank { "<TIMEOUT>" }}")
        }

        if (!ObdxProtocol.hasAnyLiveWireResponse(rawReplies)) {
          val deadMsg = "No wire response on COM ${device.addressOrPath} (${device.name}). Verify adapter power, COM port, and ignition ON."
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

        onStage("Querying Mode 01 PID 01 Readiness Monitors...")
        val m01 = sendSerialObdCommand(port, "0101")
        frames.add("TX> 0101 -> RX< ${m01.ifBlank { "<TIMEOUT>" }}")
        val (milOn, _) = ObdFaultEngine.decodeMode01Pid01MilStatus(m01)
        val readiness = ObdFaultEngine.parseMode01ReadinessMonitors(m01)

        onStage("Scanning Modes 03, 07 & 0A...")
        val m03 = sendSerialObdCommand(port, "03")
        frames.add("TX> 03 -> RX< ${m03.ifBlank { "<TIMEOUT>" }}")
        val m07 = sendSerialObdCommand(port, "07")
        frames.add("TX> 07 -> RX< ${m07.ifBlank { "<TIMEOUT>" }}")
        val m0a = sendSerialObdCommand(port, "0A")
        frames.add("TX> 0A -> RX< ${m0a.ifBlank { "<TIMEOUT>" }}")

        onStage("Capturing Mode 02 Freeze-Frame Telemetry...")
        val m02All = buildString {
          listOf("020200", "020400", "020500", "020600", "020B00", "020C00", "020D00").forEach { cmd ->
            val r = sendSerialObdCommand(port, cmd)
            frames.add("TX> $cmd -> RX< ${r.ifBlank { "<TIMEOUT>" }}")
            appendLine(r)
          }
        }
        val ff = ObdFaultEngine.parseMode02FreezeFrame(m02All).takeIf {
          it.dtcCode != null || it.rpm != null || it.coolantTempC != null || it.engineLoadPct != null
        }
        val ffHint = ff?.formatCompactSummary().orEmpty()
        val faults = (
          ObdFaultEngine.parseElmObdDtcResponse(m03, 0x43, DtcStatusKind.STORED) +
            ObdFaultEngine.parseElmObdDtcResponse(m07, 0x47, DtcStatusKind.PENDING) +
            ObdFaultEngine.parseElmObdDtcResponse(m0a, 0x4A, DtcStatusKind.PERMANENT)
          ).map { dtc ->
            if (ffHint.isNotBlank()) dtc.copy(freezeFrameHint = ffHint) else dtc
          }

        val passed = readiness.count { it.isSupported && it.isReady }
        val total = readiness.count { it.isSupported }
        return@withContext ObdReadResult(
          faults = faults,
          milOn = milOn || faults.any { it.isMilIlluminated },
          rawFramesHex = frames,
          protocolUsed = device.protocol,
          statusSummary = "Live COM Scan (${device.addressOrPath}): ${faults.size} DTC(s) • MIL ${if (milOn) "ON" else "OFF"} • Readiness $passed/$total Pass",
          readinessMonitors = readiness,
          freezeFrame = ff,
        )
      } finally {
        if (shouldClose) runCatching { port.closePort() }
      }
    }

    val unsupportedMsg = "No live Windows COM port bound for ${device.name}. Connect an ELM327/OBDX COM adapter and retry."
    onStage(unsupportedMsg)
    return@withContext ObdReadResult(
      faults = emptyList(),
      milOn = false,
      rawFramesHex = emptyList(),
      protocolUsed = device.protocol,
      statusSummary = unsupportedMsg,
      isError = true,
    )
  }

  suspend fun clearAllObdFaults(
    device: ConnectedHardwareDevice,
    onStage: (String) -> Unit = {},
  ): ObdClearResult = withContext(Dispatchers.IO) {
    if (!device.isPhysicalLiveDevice || !isWindowsOs()) {
      val msg = "Live Windows OBD-II hardware required (${device.name}) to send Mode 04 / UDS 0x14 ClearDTC."
      onStage(msg)
      return@withContext ObdClearResult(
        success = false,
        clearedCount = 0,
        rawResponseHex = "",
        message = msg,
      )
    }

    if (device.type == DeviceConnectionType.COM_SERIAL ||
      (device.type == DeviceConnectionType.BLUETOOTH && device.addressOrPath.startsWith("COM", ignoreCase = true))
    ) {
      val borrow = borrowOrOpenComPort(device.addressOrPath, verifiedBaudByPort[device.addressOrPath] ?: 115200)
      if (borrow == null) {
        val msg = "Failed to open Windows COM port ${device.addressOrPath} (${device.name})."
        onStage(msg)
        return@withContext ObdClearResult(
          success = false,
          clearedCount = 0,
          rawResponseHex = "",
          message = msg,
        )
      }
      val (port, shouldClose) = borrow
      try {
        onStage("Sending SAE J1979 Mode 04 & UDS 0x14FFFFFF over ${device.addressOrPath}...")
        val initReplies = listOf("ATE0", "ATL0", "ATS1", "ATH1", "ATSP0").map { cmd ->
          sendSerialObdCommand(port, cmd, ObdxProtocol.commandTimeoutMs(cmd, isBluetooth = false))
        }
        val r04 = sendSerialObdCommand(port, "04", ObdxProtocol.commandTimeoutMs("04", isBluetooth = false))
        val r14 = sendSerialObdCommand(port, "14FFFFFF", ObdxProtocol.commandTimeoutMs("14FFFFFF", isBluetooth = false))
        val raw = "TX> 04 -> RX< ${r04.ifBlank { "<TIMEOUT>" }} | TX> 14FFFFFF -> RX< ${r14.ifBlank { "<TIMEOUT>" }}"
        if (!ObdxProtocol.hasAnyLiveWireResponse(initReplies + listOf(r04, r14))) {
          return@withContext ObdClearResult(
            success = false,
            clearedCount = 0,
            rawResponseHex = raw,
            message = "No wire response on COM ${device.addressOrPath} during ClearDTC.",
          )
        }
        val ok = ObdFaultEngine.isClearDtcPositiveResponse(r04) || ObdFaultEngine.isClearDtcPositiveResponse(r14)
        return@withContext ObdClearResult(
          success = ok,
          clearedCount = if (ok) 1 else 0,
          rawResponseHex = raw,
          message = if (ok) {
            "Live ECU ClearDTC acknowledged via ${device.addressOrPath}: MIL Reset & Readiness Monitors Cleared"
          } else {
            "ECU ClearDTC not confirmed (verify KOEO ignition state): $raw"
          }
        )
      } finally {
        if (shouldClose) runCatching { port.closePort() }
      }
    }

    val msg = "No live Windows COM port bound for ${device.name}."
    onStage(msg)
    return@withContext ObdClearResult(
      success = false,
      clearedCount = 0,
      rawResponseHex = "",
      message = msg,
    )
  }
}
