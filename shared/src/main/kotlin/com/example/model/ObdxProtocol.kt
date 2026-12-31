package com.example.model

import java.util.Locale

/**
 * Shared real-hardware protocol helpers for OBDX Pro VT, ELM327, and UDS/ISO-TP ECU memory reading.
 * Enforces strict wire verification: never fabricates bytes or treats raw ASCII banners as flash data.
 */
object ObdxProtocol {

  private val errorMarkers = listOf(
    "NO DATA",
    "UNABLE TO CONNECT",
    "BUS INIT",
    "CAN ERROR",
    "DATA ERROR",
    "STOPPED",
    "BUFFER FULL",
    "ACT ALERT",
    "LV RESET",
    "FB ERROR",
    "RX ERROR",
  )

  fun isObdxProVtMatch(
    name: String,
    vendorId: Int? = null,
    productId: Int? = null,
    addressOrPath: String = "",
  ): Boolean {
    val upperName = "$name $addressOrPath".uppercase(Locale.US)
    if (
      upperName.contains("OBDX") ||
      upperName.contains("PRO VT") ||
      upperName.contains("PROVT") ||
      upperName.contains("OBX") ||
      upperName.contains("OBD-X")
    ) {
      return true
    }
    // OBDX Pro VT FT230X (0x0403:0x6015) / FT232R (0x0403:0x6001) / STM32 VCP when branded FTDI/OBD
    if (vendorId == 0x0403 && productId == 0x6015 && !upperName.contains("VCX") && !upperName.contains("VXDIAG")) {
      return true
    }
    if (vendorId == 0x04D8 && upperName.contains("OBD")) return true
    return false
  }

  /**
   * Matches VXDIAG VCX Nano / ALLScanner USB & J2534 PassThru interfaces by product/manufacturer name
   * or STM32 VCP / VCI USB VID:PID signatures (`0x0483:0x5740`, `0x0483:0x5741`, `0x0483:0xDF11`).
   */
  fun isVcxNanoMatch(
    name: String,
    vendorId: Int? = null,
    productId: Int? = null,
    addressOrPath: String = "",
  ): Boolean {
    val upperName = "$name $addressOrPath".uppercase(Locale.US)
    if (
      upperName.contains("VCX NANO") ||
      upperName.contains("VCX-NANO") ||
      upperName.contains("VCXNANO") ||
      upperName.contains("VXDIAG") ||
      upperName.contains("ALLSCANNER") ||
      upperName.contains("VCXPT") ||
      upperName.contains("VCX-SE") ||
      upperName.contains("VCX DOIP") ||
      (upperName.contains("VCX") && (
        upperName.contains("VCI") ||
          upperName.contains("J2534") ||
          upperName.contains("PASSTHRU") ||
          upperName.contains("DIAG") ||
          upperName.contains("USB") ||
          upperName.contains("COM")
        ))
    ) {
      return true
    }
    if (upperName.contains("OBDX") || upperName.contains("PRO VT")) return false
    // STMicroelectronics STM32 Virtual COM / Custom VCI / DFU used by VXDIAG VCX Nano
    if (vendorId == 0x0483 && productId in setOf(0x5740, 0x5741, 0xDF11)) return true
    if (vendorId == 0x0483 && (upperName.contains("VCX") || upperName.contains("STM32 VIRTUAL"))) return true
    return false
  }

  fun isKnownObdAdapterName(name: String): Boolean {
    val upper = name.uppercase(Locale.US)
    return isObdxProVtMatch(name) ||
      isVcxNanoMatch(name) ||
      upper.contains("OBD") ||
      upper.contains("ELM") ||
      upper.contains("STN") ||
      upper.contains("OBDLINK") ||
      upper.contains("VCX") ||
      upper.contains("VXDIAG") ||
      upper.contains("ALLSCANNER") ||
      upper.contains("J2534") ||
      upper.contains("FLASHSCAN") ||
      upper.contains("AUTOCAL") ||
      upper.contains("VCM") ||
      upper.contains("TACTRIX") ||
      upper.contains("OPENPORT") ||
      upper.contains("SCANTOOL") ||
      upper.contains("VGATE") ||
      upper.contains("VPW")
  }

  fun rankAdapterPriority(device: ConnectedHardwareDevice): Int {
    val upper = "${device.name} ${device.protocol} ${device.addressOrPath}".uppercase(Locale.US)
    var score = 0
    if (isVcxNanoMatch(device.name, device.vendorId, device.productId, device.addressOrPath)) {
      score += 120
    }
    if (isObdxProVtMatch(device.name, device.vendorId, device.productId, device.addressOrPath)) {
      score += 95
    }
    if (upper.contains("VCX NANO") || upper.contains("VXDIAG")) score += 5
    if (upper.contains("OBDX PRO VT")) score += 3
    if (device.type == DeviceConnectionType.USB || device.type == DeviceConnectionType.COM_SERIAL) score += 30
    if (device.type == DeviceConnectionType.J2534_PASSTHRU) score += 20
    if (isKnownObdAdapterName(device.name) ||
      isVcxNanoMatch(device.name, device.vendorId, device.productId, device.addressOrPath) ||
      isObdxProVtMatch(device.name, device.vendorId, device.productId, device.addressOrPath)
    ) {
      score += 10
    }
    if (device.isPhysicalLiveDevice) score += 5
    return score
  }

  /**
   * Normalizes a user-entered Windows COM port identifier (e.g. `"com3"`, `"3"`, `"\\\\.\\COM12"`)
   * into canonical `"COM<N>"` form for `jSerialComm`, or returns `null` if invalid.
   */
  fun normalizeWindowsComPortName(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val cleaned = trimmed
      .removePrefix("\\\\.\\")
      .uppercase(Locale.US)
      .let { if (it.all(Char::isDigit)) "COM$it" else it }
    val match = Regex("^COM(\\d{1,3})$").matchEntire(cleaned) ?: return null
    val portNum = match.groupValues[1].toIntOrNull() ?: return null
    if (portNum !in 1..256) return null
    return "COM$portNum"
  }

  fun isValidAdapterHandshakeResponse(rawResponse: String): Boolean {
    val trimmed = rawResponse.trim()
    if (trimmed.isEmpty()) return false
    val upper = trimmed.uppercase(Locale.US)
    // Pure error without OK/ID cannot verify hardware identity
    if (upper.contains("ERROR") && !upper.contains("OK") && !upper.contains("ELM") && !upper.contains("OBDX") && !upper.contains("VCX")) {
      return false
    }
    return upper.contains("OBDX") ||
      upper.contains("PRO VT") ||
      upper.contains("VCX") ||
      upper.contains("VXDIAG") ||
      upper.contains("ALLSCANNER") ||
      upper.contains("J2534") ||
      upper.contains("ELM327") ||
      upper.contains("STN") ||
      upper.contains("OK") ||
      upper.contains("V1.") ||
      upper.contains("V2.") ||
      upper.contains("V3.") ||
      upper.contains(">")
  }

  fun hasAnyLiveWireResponse(responses: List<String>): Boolean {
    return responses.any { resp ->
      val t = resp.trim()
      t.isNotEmpty() && !t.equals("<TIMEOUT>", ignoreCase = true)
    }
  }

  fun extractFirmwareBanner(vararg responses: String): String {
    val ignoredEchoes = setOf(
      "AT",
      "ATD",
      "AT D",
      "AT AL",
      "ATAL",
      "ATZ",
      "ATI",
      "ATE0",
      "ATE1",
      "ATL0",
      "ATL1",
      "ATS0",
      "ATS1",
      "AT S1",
      "ATH0",
      "ATH1",
      "AT H1",
      "AT TP 2",
      "ATTP2",
      "ATAT0",
      "ATAT1",
      "ATAT2",
      "ATSP0",
      "ATDP",
      "ATDPN",
      "ATRV",
      "AT@1",
      "STIX",
      "OK",
      "?",
    )
    val lines = responses
      .flatMap { it.replace("\r", "\n").lines() }
      .map { it.replace(">", "").trim() }
      .filter { line ->
        line.isNotBlank() && line.uppercase(Locale.US) !in ignoredEchoes
      }
      .distinct()
    return lines.joinToString(" • ").take(96).ifBlank {
      responses.firstOrNull { it.isNotBlank() }?.replace(">", "")?.trim()?.take(64) ?: "AT Handshake OK"
    }
  }

  /**
   * Formats an AT or OBD command with strict single CR (`\r`) termination.
   * Avoids `\r\n`, which causes some STM32 VCP / VXDIAG VCX Nano and ELM327 firmwares
   * to repeat the previous command on the trailing LF byte.
   */
  fun formatAtCommandFrame(command: String): ByteArray {
    val clean = command.replace("\r", "").replace("\n", "").trim()
    return "$clean\r".toByteArray(Charsets.US_ASCII)
  }

  /**
   * Recommended serial baud search order for USB/COM OBD adapters.
   */
  fun recommendedBaudRates(isVcxNano: Boolean, isObdx: Boolean): List<Int> = when {
    isObdx -> listOf(115200, 500000, 38400)
    isVcxNano -> listOf(115200, 38400, 9600, 500000)
    else -> listOf(115200, 38400, 9600)
  }

  /**
   * Returns an appropriate wire timeout for the given AT / OBD / UDS command.
   * `ATZ` hardware resets on STM32 VCP / VCX Nano adapters routinely take 800-1500 ms.
   */
  fun commandTimeoutMs(command: String, isBluetooth: Boolean = false): Int {
    val upper = command.trim().uppercase(Locale.US)
    val btBonus = if (isBluetooth) 200 else 0
    return when {
      upper.isEmpty() -> 300 + btBonus
      upper == "ATZ" || upper == "ATD" || upper == "AT D" -> 1500 + btBonus
      upper.startsWith("ATSP") || upper.startsWith("ATTP") || upper.startsWith("AT TP") -> 1000 + btBonus
      upper.startsWith("ATSH") || upper.startsWith("AT SH") -> 600 + btBonus
      upper == "ATI" || upper == "AT@1" -> 700 + btBonus
      upper.startsWith("AT") -> 600 + btBonus
      upper == "04" || upper.startsWith("14") -> 1200 + btBonus
      upper.startsWith("09") || upper.startsWith("2C") -> 1200 + btBonus
      upper.startsWith("23") || upper.startsWith("36") -> 1200 + btBonus
      else -> 1100 + btBonus
    }
  }

  /**
   * Handshake AT sequence tailored for USB CDC-ACM adapters.
   * Skips STN-only `STIX` on VXDIAG VCX Nano so the firmware doesn't reply `?`.
   */
  fun buildAtInitCommands(includeStix: Boolean, spacesEnabled: Boolean = true): List<String> = buildList {
    add("ATZ")
    add("ATE0")
    add("ATL0")
    add(if (spacesEnabled) "ATS1" else "ATS0")
    add("ATI")
    add("AT@1")
    if (includeStix) add("STIX")
  }

  /**
   * Diagnostic session initialization sequence compatible with VCX Nano, OBDX Pro VT, and ELM327.
   * Uses `ATS1` (spaces on) so multi-ECU CAN headers stay cleanly separated for DTC parsing.
   */
  fun buildObdDiagnosticInitCommands(isVcxNano: Boolean = false): List<String> = buildList {
    add("ATZ")
    add("ATE0")
    add("ATL0")
    add("ATS1")
    add("ATH1")
    add("ATAT1")
    add("ATSP0")
    add("ATI")
    if (isVcxNano) add("AT@1")
  }

  /**
   * The 5-command GM Class 2 (SAE J1850 VPW) adapter initialization sequence:
   * defaults, allow long messages, headers on, spaces on, try protocol 2 (VPW).
   */
  fun buildGmClass2VpwInitCommands(): List<String> = listOf(
    "AT D",
    "AT AL",
    "AT H1",
    "AT S1",
    "AT TP 2",
  )

  /**
   * OBD-II Mode 09 vehicle information header & queries (VIN, Calibration ID, CVN).
   */
  fun buildMode09InfoSequence(): List<String> = listOf(
    "AT SH 68 6A F1",
    "09 02",
    "09 04",
    "09 06",
  )

  /**
   * Builds GM Class 2 node header, optional session byte `20`, and `2CFE4A<addr><addr>` sweep
   * commands from `startWord`..`endWord` inclusive (default `0x3701..0x3800`, 256 frames).
   */
  fun buildGmClass2DynamicReadRangeCommands(
    targetNodeHex: String = "98",
    startWord: Int = 0x3701,
    endWord: Int = 0x3800,
    includeSessionByte20: Boolean = true,
  ): List<String> {
    val cleanNode = targetNodeHex.trim().uppercase(Locale.US).padStart(2, '0').take(2)
    val start = startWord.coerceIn(0x0000, 0xFFFF)
    val end = endWord.coerceIn(start, 0xFFFF)
    return buildList((end - start + 1) + 2) {
      add("AT SH 6C $cleanNode F1")
      if (includeSessionByte20) add("20")
      for (word in start..end) {
        add("2CFE4A%04X%04X".format(Locale.US, word, word))
      }
    }
  }

  /**
   * Combined GM Class 2 VPW sequence: 5 AT init + 4 Mode 09 info + header/session + 256 `2CFE4A` frames.
   */
  fun buildGmClass2VpwFullSequence(
    targetNodeHex: String = "98",
    startWord: Int = 0x3701,
    endWord: Int = 0x3800,
    includeSessionByte20: Boolean = true,
  ): List<String> = buildList {
    addAll(buildGmClass2VpwInitCommands())
    addAll(buildMode09InfoSequence())
    addAll(
      buildGmClass2DynamicReadRangeCommands(
        targetNodeHex = targetNodeHex,
        startWord = startWord,
        endWord = endWord,
        includeSessionByte20 = includeSessionByte20,
      )
    )
  }

  /**
   * Computes the FTDI baud divisor (`wValue`) for standard FT232R/FT230X SIO_SET_BAUD_RATE control transfers.
   */
  fun ftdiBaudDivisor(baudRate: Int): Int = when (baudRate) {
    500000 -> 0x0006
    115200 -> 0x001A
    38400 -> 0x004E
    9600 -> 0x4138
    else -> 0x001A
  }

  /**
   * Strips the 2-byte FTDI modem-status header from every 64-byte bulk IN packet when `vendorId == 0x0403`.
   * Leaves STM32 VCP / VXDIAG VCX Nano CDC-ACM (`0x0483`) and other vendors completely untouched.
   */
  fun stripFtdiModemStatus(rawBytes: ByteArray, length: Int, vendorId: Int?): ByteArray {
    val safeLen = length.coerceIn(0, rawBytes.size)
    if (safeLen == 0) return ByteArray(0)
    if (vendorId != 0x0403) return rawBytes.copyOfRange(0, safeLen)
    if (safeLen <= 2) return ByteArray(0)
    val packetSize = 64
    val out = ArrayList<Byte>(safeLen)
    var offset = 0
    while (offset < safeLen) {
      val chunkEnd = minOf(offset + packetSize, safeLen)
      if (chunkEnd - offset > 2) {
        for (i in (offset + 2) until chunkEnd) {
          out.add(rawBytes[i])
        }
      }
      offset = chunkEnd
    }
    return out.toByteArray()
  }

  /**
   * Parses real ASCII-hex UDS Service 0x23 (`63 ...`) or ISO-TP multi-frame (`7E8 10 LL 63 ...`, `7E8 21 ...`)
   * responses into raw binary bytes. Rejects `NO DATA`, UDS `7F 23 NRC`, `ERROR`, `?`, or non-hex AT banners
   * rather than writing corrupted ASCII text into the ECU buffer.
   */
  fun parseReadMemoryHexResponse(rawResponse: String, requestedLength: Int): Result<ByteArray> {
    val cleanRaw = rawResponse.replace(">", " ").trim()
    if (cleanRaw.isEmpty()) {
      return Result.failure(IllegalStateException("Empty wire response from adapter (timeout)"))
    }

    val upper = cleanRaw.uppercase(Locale.US)
    for (marker in errorMarkers) {
      if (upper.contains(marker)) {
        return Result.failure(IllegalStateException("ECU/Adapter returned $marker"))
      }
    }

    val payloadBytes = mutableListOf<Int>()
    var foundPositive63 = false
    val lines = cleanRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }

    for (line in lines) {
      val tokens = line.split(Regex("\\s+")).filter { it.isNotBlank() }
      if (tokens.isEmpty()) continue

      // Strip optional 3-char CAN arbitration ID (e.g. 7E8) if present
      var idx = if (tokens[0].length == 3 && tokens[0].toIntOrNull(16) != null) 1 else 0
      val hexBytes = mutableListOf<Int>()
      var allRemainingValidHex = idx < tokens.size
      while (idx < tokens.size) {
        val tok = tokens[idx]
        if (tok.length == 2) {
          val parsed = tok.toIntOrNull(16)
          if (parsed != null) {
            hexBytes.add(parsed)
          } else {
            allRemainingValidHex = false
            break
          }
        } else {
          allRemainingValidHex = false
          break
        }
        idx++
      }

      if (!allRemainingValidHex || hexBytes.isEmpty()) {
        // Fallback: tightly packed hex line (from ATS0 space-suppressed mode)
        val compact = line.replace(" ", "")
        if (compact.length >= 4 && compact.length % 2 == 0 && compact.all { it.isDigit() || it in 'A'..'F' || it in 'a'..'f' }) {
          hexBytes.clear()
          for (i in compact.indices step 2) {
            hexBytes.add(compact.substring(i, i + 2).toInt(16))
          }
        } else {
          continue
        }
      }

      // Check for UDS Negative Response (7F 23 <NRC>)
      val nrIdx = hexBytes.indexOf(0x7F)
      if (nrIdx >= 0 && nrIdx + 2 < hexBytes.size && hexBytes[nrIdx + 1] == 0x23) {
        val nrc = hexBytes[nrIdx + 2]
        return Result.failure(
          IllegalStateException("ECU UDS 0x23 negative response (NRC 0x%02X)".format(Locale.US, nrc))
        )
      }

      // Strip CAN 11-bit with explicit header vs unframed ATS0 ISO-TP PCI byte
      val dataSlice = if (foundPositive63) {
        // Consecutive ISO-TP frame 21..2F -> drop sequence byte if high nibble is 2
        if ((hexBytes[0] and 0xF0) == 0x20 && hexBytes.size > 1) {
          hexBytes.drop(1)
        } else {
          hexBytes
        }
      } else {
        when {
          // Single-frame ISO-TP: [0L, 63, ...]
          (hexBytes[0] and 0xF0) == 0x00 && hexBytes.size > 2 && hexBytes[1] == 0x63 -> {
            foundPositive63 = true
            hexBytes.drop(2)
          }
          // First-frame ISO-TP multi-frame: [10..1F, LL, 63, ...]
          (hexBytes[0] and 0xF0) == 0x10 && hexBytes.size > 3 && hexBytes[2] == 0x63 -> {
            foundPositive63 = true
            hexBytes.drop(3)
          }
          // Raw OBD/DVI/ATS0 response starting with 0x63
          hexBytes[0] == 0x63 && hexBytes.size > 1 -> {
            foundPositive63 = true
            hexBytes.drop(1)
          }
          // Raw hex response without 63 header when already requested
          hexBytes.contains(0x63) -> {
            val pos = hexBytes.indexOf(0x63)
            foundPositive63 = true
            hexBytes.drop(pos + 1)
          }
          else -> emptyList()
        }
      }

      payloadBytes.addAll(dataSlice)
    }

    if (!foundPositive63 || payloadBytes.isEmpty()) {
      return Result.failure(
        IllegalStateException("Adapter returned unparsed non-memory frame: ${cleanRaw.take(64)}")
      )
    }

    val limit = minOf(requestedLength.coerceAtLeast(1), payloadBytes.size)
    val result = ByteArray(limit) { i -> payloadBytes[i].toByte() }
    return Result.success(result)
  }
}
