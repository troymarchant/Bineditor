package com.example.model

import java.util.Locale

enum class EcmOperationMode(val label: String) {
  READ_ECM("Read ECM"),
  WRITE_ECM("Write ECM"),
}

enum class EcmWriteScope(val label: String) {
  CALIBRATION_ONLY("Calibration Only"),
  FULL_ECM_FLASH("Full ECM Binary"),
}

enum class EcmTargetProfile(
  val label: String,
  val shortTag: String,
  val protocolCmd: String,
  val txHeader: String,
  val rxFilter: String,
  val defaultStartAddress: Int,
  val defaultReadLength: Int,
  val calStartAddress: Int,
  val calLength: Int,
  val description: String,
) {
  AUTO_UDS(
    label = "Auto-Detect UDS ECM",
    shortTag = "Auto UDS",
    protocolCmd = "ATSP0",
    txHeader = "7E0",
    rxFilter = "7E8",
    defaultStartAddress = 0x0000,
    defaultReadLength = 4096,
    calStartAddress = 0x0000,
    calLength = 4096,
    description = "Auto CAN ISO-15765 / VPW UDS memory read & write",
  ),
  GM_LS1_P01(
    label = "GM LS1 P01 (512 KB • VPW)",
    shortTag = "LS1 P01 (512KB)",
    protocolCmd = "ATSP2",
    txHeader = "6C10F1",
    rxFilter = "6CF110",
    defaultStartAddress = 0x000000,
    defaultReadLength = 524288,
    calStartAddress = 0x004000,
    calLength = 114688,
    description = "SAE J1850 VPW 4x • 512 KB Delco 0411 ECM",
  ),
  GM_P59_1MB(
    label = "GM P59 / E40 (1 MB)",
    shortTag = "P59/E40 (1MB)",
    protocolCmd = "ATSP2",
    txHeader = "6C10F1",
    rxFilter = "6CF110",
    defaultStartAddress = 0x000000,
    defaultReadLength = 1048576,
    calStartAddress = 0x008000,
    calLength = 196608,
    description = "1 MB Gen III/IV ECM • VPW / CAN",
  ),
  GM_E38_E67_E92(
    label = "GM E38 / E67 / E92 (2 MB • CAN)",
    shortTag = "E38/E67 (2MB)",
    protocolCmd = "ATSP6",
    txHeader = "7E0",
    rxFilter = "7E8",
    defaultStartAddress = 0x000000,
    defaultReadLength = 2097152,
    calStartAddress = 0x040000,
    calLength = 524288,
    description = "ISO 15765-4 CAN 500kbps • 2 MB Flash ECM",
  ),
  BOSCH_ME7_MED17(
    label = "Bosch ME7 / MED17 / EDC17",
    shortTag = "Bosch (1MB)",
    protocolCmd = "ATSP6",
    txHeader = "7E0",
    rxFilter = "7E8",
    defaultStartAddress = 0x000000,
    defaultReadLength = 1048576,
    calStartAddress = 0x010000,
    calLength = 262144,
    description = "UDS CAN 500kbps / KWP2000 • Bosch ECM",
  ),
  CUSTOM_RANGE(
    label = "Custom ECM Address & Size",
    shortTag = "Custom",
    protocolCmd = "ATSP0",
    txHeader = "7E0",
    rxFilter = "7E8",
    defaultStartAddress = 0x0000,
    defaultReadLength = 512,
    calStartAddress = 0x0000,
    calLength = 512,
    description = "User-defined ECM flash start address & length",
  ),
}

/**
 * Pure Kotlin UDS / ISO-15765 / GM Class-2 VPW framing engine for reading and writing ECM flash memory
 * over OBDX Pro VT, VXDIAG VCX Nano, ELM327, and J2534/COM serial adapters.
 */
object EcmFlashProtocol {

  private val negativeResponseCodes = mapOf(
    0x10 to "General Reject",
    0x11 to "Service Not Supported",
    0x12 to "Sub-Function Not Supported",
    0x13 to "Incorrect Message Length",
    0x22 to "Conditions Not Correct (Verify Ignition ON / Engine OFF)",
    0x24 to "Request Sequence Error",
    0x31 to "Request Out Of Range",
    0x33 to "Security Access Denied (ECM Locked)",
    0x35 to "Invalid Seed-Key",
    0x36 to "Exceeded Number Of Attempts",
    0x37 to "Required Time Delay Not Expired",
    0x70 to "Upload/Download Not Accepted",
    0x71 to "Transfer Data Suspended",
    0x72 to "General Programming Failure",
    0x73 to "Wrong Block Sequence Counter",
    0x78 to "Response Pending",
  )

  fun buildSessionInitCommands(
    profile: EcmTargetProfile,
    enableVpw4x: Boolean = true,
  ): List<String> {
    val cmds = mutableListOf(
      "ATZ",
      "ATE0",
      "ATL0",
      "ATS0",
      "ATH1",
      "ATAT1",
      profile.protocolCmd,
    )
    if (profile.txHeader.isNotBlank()) {
      cmds.add("ATSH ${profile.txHeader}")
    }
    if (profile.rxFilter.isNotBlank() && profile.protocolCmd == "ATSP6") {
      cmds.add("ATCRA ${profile.rxFilter}")
    }
    if (enableVpw4x && profile.protocolCmd == "ATSP2") {
      cmds.add("ATIFR0")
    }
    return cmds
  }

  fun buildExtendedSessionCommand(): String = "1003"

  fun buildProgrammingSessionCommand(): String = "1002"

  fun buildSecuritySeedCommand(): String = "2701"

  fun buildSecurityKeyCommand(keyBytes: ByteArray): String {
    val hex = keyBytes.joinToString("") { "%02X".format(Locale.US, it.toInt() and 0xFF) }
    return "2702$hex"
  }

  /**
   * Standard GM Class-2 / GMLAN 2-byte XOR+complement seed-key fallback transform when a custom key is not supplied.
   */
  fun computeStandardSeedKey(seedBytes: ByteArray): ByteArray {
    if (seedBytes.isEmpty()) return ByteArray(0)
    return ByteArray(seedBytes.size) { idx ->
      val v = seedBytes[idx].toInt() and 0xFF
      ((v.inv() + 0x5A + idx) and 0xFF).toByte()
    }
  }

  fun buildReadMemoryCommand(address: Int, length: Int): String {
    val safeAddr = address.coerceAtLeast(0)
    val safeLen = length.coerceIn(1, 255)
    return "2314%08X%02X".format(Locale.US, safeAddr, safeLen)
  }

  fun buildRequestDownloadCommand(startAddress: Int, totalLength: Int): String {
    val safeAddr = startAddress.coerceAtLeast(0)
    val safeLen = totalLength.coerceAtLeast(1)
    return "340044%08X%08X".format(Locale.US, safeAddr, safeLen)
  }

  fun buildTransferDataCommand(blockSequence: Int, payloadSlice: ByteArray): String {
    val seq = blockSequence and 0xFF
    val hex = payloadSlice.joinToString("") { "%02X".format(Locale.US, it.toInt() and 0xFF) }
    return "36%02X%s".format(Locale.US, seq, hex)
  }

  fun buildTransferExitCommand(): String = "37"

  fun buildTesterPresentCommand(): String = "3E00"

  /**
   * Extracts raw bytes from an OBD/UDS hex reply line (ignoring optional CAN 3-char header and ISO-TP PCI byte).
   */
  fun extractHexBytes(rawResponse: String): List<Int> {
    val clean = rawResponse.replace(">", " ").trim()
    if (clean.isEmpty()) return emptyList()
    val out = mutableListOf<Int>()
    for (line in clean.lines()) {
      val trimmed = line.trim()
      if (trimmed.isEmpty()) continue
      val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
      if (tokens.isEmpty()) continue
      val startIdx = if (tokens[0].length == 3 && tokens[0].toIntOrNull(16) != null) 1 else 0
      val lineBytes = mutableListOf<Int>()
      var allPairs = startIdx < tokens.size
      for (i in startIdx until tokens.size) {
        val t = tokens[i]
        if (t.length == 2 && t.toIntOrNull(16) != null) {
          lineBytes.add(t.toInt(16))
        } else {
          allPairs = false
          break
        }
      }
      if (!allPairs || lineBytes.isEmpty()) {
        val compact = trimmed.replace(" ", "")
        if (compact.length >= 4 && compact.length % 2 == 0 &&
          compact.all { it.isDigit() || it in 'A'..'F' || it in 'a'..'f' }
        ) {
          lineBytes.clear()
          for (i in compact.indices step 2) {
            lineBytes.add(compact.substring(i, i + 2).toInt(16))
          }
        }
      }
      out.addAll(lineBytes)
    }
    return out
  }

  /**
   * Parses SecurityAccess (0x27 01 -> 0x67 01 <seed...>) reply.
   * Returns empty ByteArray if ECM reports unlocked seed (all 0x00).
   */
  fun parseSecuritySeedResponse(rawResponse: String): Result<ByteArray> {
    val check = parseUdsServiceResponse(rawResponse, 0x27)
    if (check.isFailure) return Result.failure(check.exceptionOrNull()!!)
    val bytes = extractHexBytes(rawResponse)
    val posIdx = bytes.indexOf(0x67)
    if (posIdx < 0 || posIdx + 2 > bytes.size) {
      return Result.failure(IllegalStateException("Missing UDS 0x67 seed payload: ${rawResponse.take(48)}"))
    }
    val seedSlice = bytes.drop(posIdx + 2)
    return Result.success(ByteArray(seedSlice.size) { i -> seedSlice[i].toByte() })
  }

  /**
   * Validates positive UDS service reply (requestSid + 0x40) or decodes UDS 0x7F negative response code.
   */
  fun parseUdsServiceResponse(rawResponse: String, requestSid: Int): Result<Unit> {
    val clean = rawResponse.replace(">", " ").trim()
    if (clean.isEmpty()) {
      return Result.failure(IllegalStateException("ECM timed out waiting for UDS 0x%02X reply".format(Locale.US, requestSid)))
    }
    val upper = clean.uppercase(Locale.US)
    for (errMarker in listOf("NO DATA", "UNABLE TO CONNECT", "CAN ERROR", "BUS INIT", "STOPPED", "DATA ERROR")) {
      if (upper.contains(errMarker)) {
        return Result.failure(IllegalStateException("ECM bus error: $errMarker"))
      }
    }
    val bytes = extractHexBytes(clean)
    if (bytes.isEmpty()) {
      if (upper.contains("OK") && requestSid == 0x37) return Result.success(Unit)
      return Result.failure(IllegalStateException("Unparsed ECM reply for " + "0x%02X".format(Locale.US, requestSid) + ": ${clean.take(48)}"))
    }
    val nrIdx = bytes.indexOf(0x7F)
    if (nrIdx >= 0 && nrIdx + 2 < bytes.size && bytes[nrIdx + 1] == (requestSid and 0xFF)) {
      val nrc = bytes[nrIdx + 2]
      if (nrc == 0x78) {
        return Result.success(Unit) // ResponsePending
      }
      val label = negativeResponseCodes[nrc] ?: "Unknown NRC"
      return Result.failure(
        IllegalStateException("ECM rejected UDS " + "0x%02X: NRC 0x%02X".format(Locale.US, requestSid, nrc) + " ($label)")
      )
    }
    val positiveSid = (requestSid + 0x40) and 0xFF
    if (bytes.contains(positiveSid)) {
      return Result.success(Unit)
    }
    return Result.failure(
      IllegalStateException("Expected UDS +" + "0x%02X".format(Locale.US, positiveSid) + " response, got: ${clean.take(48)}")
    )
  }

  fun suggestEcmProfile(ecuFamily: EcuFamily, fileSize: Int): EcmTargetProfile = when {
    fileSize >= 1_800_000 -> EcmTargetProfile.GM_E38_E67_E92
    ecuFamily == EcuFamily.GM_DELCO_LS1_E38 && fileSize in 900_000..1_200_000 -> EcmTargetProfile.GM_P59_1MB
    ecuFamily == EcuFamily.GM_DELCO_LS1_E38 || fileSize in 450_000..600_000 -> EcmTargetProfile.GM_LS1_P01
    ecuFamily == EcuFamily.BOSCH_ME7 || ecuFamily == EcuFamily.BOSCH_MED9_17 || ecuFamily == EcuFamily.BOSCH_EDC15 || ecuFamily == EcuFamily.BOSCH_EDC16 -> EcmTargetProfile.BOSCH_ME7_MED17
    else -> EcmTargetProfile.AUTO_UDS
  }
}
