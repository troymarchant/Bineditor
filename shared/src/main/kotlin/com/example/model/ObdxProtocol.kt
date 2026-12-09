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
    if (isObdxProVtMatch(device.name, device.vendorId, device.productId, device.addressOrPath)) {
      score += 100
    }
    if (isVcxNanoMatch(device.name, device.vendorId, device.productId, device.addressOrPath)) {
      score += 95
    }
    if (upper.contains("OBDX PRO VT")) score += 10
    if (upper.contains("VCX NANO") || upper.contains("VXDIAG")) score += 5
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
    val lines = responses
      .flatMap { it.replace("\r", "\n").lines() }
      .map { it.replace(">", "").trim() }
      .filter { line ->
        line.isNotBlank() &&
          !line.equals("ATZ", ignoreCase = true) &&
          !line.equals("ATI", ignoreCase = true) &&
          !line.equals("ATE0", ignoreCase = true) &&
          !line.equals("STIX", ignoreCase = true) &&
          !line.equals("AT@1", ignoreCase = true) &&
          !line.equals("OK", ignoreCase = true) &&
          line != "?"
      }
      .distinct()
    return lines.joinToString(" • ").take(96).ifBlank {
      responses.firstOrNull { it.isNotBlank() }?.replace(">", "")?.trim()?.take(64) ?: "AT Handshake OK"
    }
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
