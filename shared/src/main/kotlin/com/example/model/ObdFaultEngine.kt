package com.example.model

import java.util.Locale

enum class DtcStatusKind(val label: String, val modeHex: String) {
  STORED("Stored (Mode 03)", "03"),
  PENDING("Pending (Mode 07)", "07"),
  PERMANENT("Permanent (Mode 0A)", "0A"),
}

enum class ObdSubsystemSystem(val prefix: Char, val label: String) {
  POWERTRAIN('P', "Powertrain"),
  CHASSIS('C', "Chassis"),
  BODY('B', "Body"),
  NETWORK('U', "Network / CAN"),
}

data class ReadinessMonitorStatus(
  val name: String,
  val isSupported: Boolean,
  val isReady: Boolean,
  val category: String,
)

data class FreezeFrameSnapshot(
  val dtcCode: String? = null,
  val engineLoadPct: Int? = null,
  val coolantTempC: Int? = null,
  val shortTermFuelTrimPct: Double? = null,
  val mapKpa: Int? = null,
  val rpm: Int? = null,
  val speedKmh: Int? = null,
) {
  fun formatCompactSummary(): String {
    val parts = buildList {
      dtcCode?.let { add("DTC $it") }
      rpm?.let { add("$it RPM") }
      engineLoadPct?.let { add("Load $it%") }
      coolantTempC?.let { add("ECT ${it}°C") }
      mapKpa?.let { add("MAP $it kPa") }
      speedKmh?.let { add("$it km/h") }
      shortTermFuelTrimPct?.let { add("STFT %+.1f%%".format(Locale.US, it)) }
    }
    return if (parts.isEmpty()) "No freeze-frame telemetry captured" else parts.joinToString(" • ")
  }
}

data class ObdFaultCode(
  val code: String,
  val status: DtcStatusKind,
  val system: ObdSubsystemSystem,
  val description: String,
  val sourceEcu: String = "ECM (0x7E0)",
  val isMilIlluminated: Boolean = status == DtcStatusKind.STORED,
  val freezeFrameHint: String = "",
)

data class ObdReadResult(
  val faults: List<ObdFaultCode>,
  val milOn: Boolean,
  val rawFramesHex: List<String>,
  val protocolUsed: String,
  val statusSummary: String,
  val readinessMonitors: List<ReadinessMonitorStatus> = emptyList(),
  val freezeFrame: FreezeFrameSnapshot? = null,
  val isError: Boolean = false,
  val timestampMs: Long = System.currentTimeMillis(),
)

data class ObdClearResult(
  val success: Boolean,
  val clearedCount: Int,
  val rawResponseHex: String,
  val message: String,
  val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Pure-Kotlin SAE J1979 (OBD-II) & ISO 15031-6 DTC Decoder, Readiness Monitor Parser,
 * Mode 02 Freeze-Frame Extractor, and Mode 04 / UDS 0x14 Clear Command Engine.
 * Shared identically by Android (`:app`) and Windows Desktop (`:desktop`).
 */
object ObdFaultEngine {

  private val dtcDictionary: Map<String, String> = mapOf(
    "P0101" to "Mass or Volume Air Flow (MAF) 'A' Circuit Range/Performance",
    "P0102" to "Mass or Volume Air Flow (MAF) 'A' Circuit Low Input",
    "P0106" to "Manifold Absolute Pressure (MAP) / Barometric Pressure Circuit Range/Performance",
    "P0107" to "Manifold Absolute Pressure (MAP) Sensor Circuit Low Input",
    "P0113" to "Intake Air Temperature (IAT) Sensor 1 Circuit High Input",
    "P0118" to "Engine Coolant Temperature (ECT) Sensor 1 Circuit High Input",
    "P0121" to "Throttle/Pedal Position Sensor 'A' Circuit Range/Performance",
    "P0131" to "O2 Sensor Circuit Low Voltage (Bank 1 Sensor 1)",
    "P0171" to "System Too Lean (Bank 1)",
    "P0172" to "System Too Rich (Bank 1)",
    "P0174" to "System Too Lean (Bank 2)",
    "P0175" to "System Too Rich (Bank 2)",
    "P0234" to "Turbocharger / Supercharger Overboost Condition",
    "P0299" to "Turbocharger / Supercharger Underboost Condition",
    "P0300" to "Random / Multiple Cylinder Misfire Detected",
    "P0301" to "Cylinder 1 Misfire Detected",
    "P0302" to "Cylinder 2 Misfire Detected",
    "P0325" to "Knock Sensor 1 Circuit (Bank 1)",
    "P0335" to "Crankshaft Position Sensor 'A' Circuit",
    "P0340" to "Camshaft Position Sensor 'A' Circuit (Bank 1)",
    "P0401" to "Exhaust Gas Recirculation (EGR) Flow Insufficient Detected",
    "P0420" to "Catalyst System Efficiency Below Threshold (Bank 1)",
    "P0442" to "Evaporative Emission System Leak Detected (Small Leak)",
    "P0507" to "Idle Air Control System RPM Higher Than Expected",
    "P0601" to "Internal Control Module Memory Check Sum Error",
    "P0606" to "Control Module Processor Fault",
    "P0700" to "Transmission Control System (MIL Request)",
    "P1516" to "Commanded vs Actual Throttle Actuator Position Performance (GM TAC)",
    "P1626" to "Theft Deterrent Fuel Enable Signal Lost (VATS / Immobilizer)",
    "P2002" to "Diesel Particulate Filter Efficiency Below Threshold (Bank 1)",
    "P2135" to "Throttle/Pedal Position Sensor/Switch 'A'/'B' Voltage Correlation",
    "C0035" to "Left Front Wheel Speed Sensor Circuit Malfunction",
    "C0550" to "Electronic Control Unit (ABS/EBCM) Performance",
    "B1001" to "Option Configuration / SDM Calibration Checksum Error",
    "U0100" to "Lost Communication With ECM/PCM 'A' on High-Speed CAN",
    "U0101" to "Lost Communication With TCM (Transmission Control Module)",
    "U0121" to "Lost Communication With Anti-Lock Brake System (ABS) Module",
  )

  fun describeCode(code: String): String {
    val clean = code.trim().uppercase(Locale.US)
    dtcDictionary[clean]?.let { return it }
    val sys = subsystemForPrefix(clean.firstOrNull() ?: 'P')
    val isGeneric = clean.getOrNull(1) == '0' || clean.getOrNull(1) == '2'
    val scope = if (isGeneric) "SAE/ISO Standard" else "Manufacturer-Specific"
    return "$scope ${sys.label} Diagnostic Trouble Code ($clean)"
  }

  fun subsystemForPrefix(prefix: Char): ObdSubsystemSystem {
    return when (prefix.uppercaseChar()) {
      'C' -> ObdSubsystemSystem.CHASSIS
      'B' -> ObdSubsystemSystem.BODY
      'U' -> ObdSubsystemSystem.NETWORK
      else -> ObdSubsystemSystem.POWERTRAIN
    }
  }

  /**
   * Decodes a standard 2-byte ISO 15031-6 DTC pair into a 5-character code like `P0300` or `U0100`.
   * Returns null for `0x00 0x00` padding bytes.
   */
  fun decodeDtcPair(highByte: Int, lowByte: Int): String? {
    val b1 = highByte and 0xFF
    val b2 = lowByte and 0xFF
    if (b1 == 0 && b2 == 0) return null

    val prefixChar = when ((b1 shr 6) and 0x03) {
      0 -> 'P'
      1 -> 'C'
      2 -> 'B'
      else -> 'U'
    }
    val d2 = (b1 shr 4) and 0x03
    val d3 = b1 and 0x0F
    val d4 = (b2 shr 4) and 0x0F
    val d5 = b2 and 0x0F
    return "%c%d%X%X%X".format(Locale.US, prefixChar, d2, d3, d4, d5)
  }

  /**
   * Decodes ELM327 / CAN / VPW SAE J1979 Mode 01 PID 01 (`41 01 AA BB CC DD`) response.
   * Returns Pair(milOn, storedDtcCount).
   */
  fun decodeMode01Pid01MilStatus(rawResponse: String): Pair<Boolean, Int> {
    val tokens = tokenizeHexLineBytes(rawResponse).flatten()
    val idx = findModePidIndex(tokens, 0x41, 0x01)
    if (idx >= 0 && idx + 2 < tokens.size) {
      val byteA = tokens[idx + 2]
      val milOn = (byteA and 0x80) != 0
      val count = byteA and 0x7F
      return milOn to count
    }
    return false to 0
  }

  /**
   * Decodes SAE J1979 Mode 01 PID 01 (`41 01 AA BB CC DD`) emission readiness monitors
   * from Byte B (continuous monitors + spark/compression bit), Byte C (supported bitmask),
   * and Byte D (incomplete bitmask where bit = 0 means Ready/Pass and bit = 1 means Incomplete/Fail).
   */
  fun parseMode01ReadinessMonitors(rawResponse: String): List<ReadinessMonitorStatus> {
    val tokens = tokenizeHexLineBytes(rawResponse).flatten()
    val idx = findModePidIndex(tokens, 0x41, 0x01)
    if (idx < 0 || idx + 5 >= tokens.size) return emptyList()

    val byteB = tokens[idx + 3]
    val byteC = tokens[idx + 4]
    val byteD = tokens[idx + 5]
    val isCompressionIgnition = (byteB and 0x08) != 0

    val monitors = mutableListOf<ReadinessMonitorStatus>()

    // Continuous Monitors (Byte B: support bits 0..2, incomplete bits 4..6)
    val continuousDefs = listOf(
      Triple("Misfire", 0x01, 0x10),
      Triple("Fuel System", 0x02, 0x20),
      Triple("Components", 0x04, 0x40),
    )
    continuousDefs.forEach { (name, supMask, incMask) ->
      val supported = (byteB and supMask) != 0
      val ready = supported && (byteB and incMask) == 0
      monitors.add(
        ReadinessMonitorStatus(
          name = name,
          isSupported = supported,
          isReady = ready,
          category = "Continuous",
        )
      )
    }

    // Non-Continuous Monitors (Byte C = Supported, Byte D = Incomplete)
    val nonContinuousDefs = if (isCompressionIgnition) {
      listOf(
        "NMHC Catalyst" to 0x01,
        "NOx / SCR Aftertreatment" to 0x02,
        "Boost Pressure" to 0x08,
        "Exhaust Gas Sensor" to 0x20,
        "PM Filter (DPF)" to 0x40,
        "EGR / VVT System" to 0x80,
      )
    } else {
      listOf(
        "Catalyst" to 0x01,
        "Heated Catalyst" to 0x02,
        "EVAP System" to 0x04,
        "Secondary Air" to 0x08,
        "O2 Sensor" to 0x20,
        "O2 Sensor Heater" to 0x40,
        "EGR / VVT System" to 0x80,
      )
    }

    nonContinuousDefs.forEach { (name, mask) ->
      val supported = (byteC and mask) != 0
      if (supported) {
        val ready = (byteD and mask) == 0
        monitors.add(
          ReadinessMonitorStatus(
            name = name,
            isSupported = true,
            isReady = ready,
            category = "Non-Continuous",
          )
        )
      }
    }

    return monitors
  }

  /**
   * Parses SAE J1979 Mode 02 Freeze-Frame responses (`42 <PID> [00] <data bytes...>`).
   */
  fun parseMode02FreezeFrame(rawResponse: String): FreezeFrameSnapshot {
    var dtcCode: String? = null
    var loadPct: Int? = null
    var coolantC: Int? = null
    var stftPct: Double? = null
    var mapKpa: Int? = null
    var rpm: Int? = null
    var speedKmh: Int? = null

    val lineByteLists = tokenizeHexLineBytes(rawResponse)
    for (bytes in lineByteLists) {
      val idx = bytes.indexOf(0x42)
      if (idx < 0 || idx + 1 >= bytes.size) continue
      val pid = bytes[idx + 1]
      // SAE J1979 CAN/ELM327 Mode 02 places frame byte `0x00` right after PID; tolerate direct payload too
      val hasFrameZero = (idx + 2 < bytes.size) && (bytes[idx + 2] == 0x00) && (
        when (pid) {
          0x02, 0x0C -> idx + 4 < bytes.size
          else -> idx + 3 < bytes.size
        }
        )
      val dataStart = idx + if (hasFrameZero) 3 else 2
      if (dataStart >= bytes.size) continue

      when (pid) {
        0x02 -> if (dataStart + 1 < bytes.size) {
          dtcCode = decodeDtcPair(bytes[dataStart], bytes[dataStart + 1]) ?: dtcCode
        }
        0x04 -> loadPct = (bytes[dataStart] * 100) / 255
        0x05 -> coolantC = bytes[dataStart] - 40
        0x06 -> stftPct = ((bytes[dataStart] - 128) * 100.0) / 128.0
        0x0B -> mapKpa = bytes[dataStart]
        0x0C -> if (dataStart + 1 < bytes.size) {
          rpm = ((bytes[dataStart] * 256) + bytes[dataStart + 1]) / 4
        }
        0x0D -> speedKmh = bytes[dataStart]
      }
    }

    return FreezeFrameSnapshot(
      dtcCode = dtcCode,
      engineLoadPct = loadPct,
      coolantTempC = coolantC,
      shortTermFuelTrimPct = stftPct,
      mapKpa = mapKpa,
      rpm = rpm,
      speedKmh = speedKmh,
    )
  }

  /**
   * Parses raw hex response text from SAE J1979 Mode 03 (`0x43`), Mode 07 (`0x47`), or Mode 0A (`0x4A`).
   * Supports both 11-bit CAN framed lines (e.g. `7E8 06 43 02 01 01 03 00`) and headerless ELM327 responses (`43 01 01 03 00`).
   */
  fun parseElmObdDtcResponse(
    rawResponse: String,
    expectedModeResponseByte: Int,
    status: DtcStatusKind,
  ): List<ObdFaultCode> {
    val lines = rawResponse.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val found = mutableListOf<ObdFaultCode>()
    val seen = mutableSetOf<String>()

    for (line in lines) {
      if (line.contains("NO DATA", ignoreCase = true) ||
        line.contains("ERROR", ignoreCase = true) ||
        line.contains("UNABLE", ignoreCase = true)
      ) {
        continue
      }
      val bytes = tokenizeSingleHexLine(line)
      if (bytes.isEmpty()) continue

      var sourceEcu = "ECM (0x7E0)"
      val startIdx = bytes.indexOf(expectedModeResponseByte)
      if (startIdx < 0) continue

      val firstWord = line.split(Regex("\\s+")).firstOrNull().orEmpty()
      if (firstWord.length == 3 && firstWord.all { it.isLetterOrDigit() }) {
        val headerVal = firstWord.toIntOrNull(16)
        if (headerVal != null && headerVal in 0x7E8..0x7EF) {
          sourceEcu = when (headerVal) {
            0x7E8 -> "ECM (0x7E0)"
            0x7E9 -> "TCM (0x7E1)"
            0x7EA -> "ABS / Chassis (0x7E2)"
            else -> "ECU (0x%03X)".format(Locale.US, headerVal - 8)
          }
        }
      }

      var payloadOffset = startIdx + 1
      val remainingAfterMode = bytes.size - payloadOffset
      // CAN ISO-TP standard sends DTC-count byte before N*2 DTC bytes (`remainingAfterMode % 2 == 1`)
      if (remainingAfterMode >= 3 && (remainingAfterMode % 2 == 1) && bytes[payloadOffset] <= 16) {
        payloadOffset += 1
      }

      var i = payloadOffset
      while (i + 1 < bytes.size) {
        val code = decodeDtcPair(bytes[i], bytes[i + 1])
        i += 2
        if (code != null) {
          val uniqueKey = "${status.name}_$code"
          if (seen.add(uniqueKey)) {
            val sys = subsystemForPrefix(code.first())
            found.add(
              ObdFaultCode(
                code = code,
                status = status,
                system = sys,
                description = describeCode(code),
                sourceEcu = sourceEcu,
                isMilIlluminated = status == DtcStatusKind.STORED,
              )
            )
          }
        }
      }
    }
    return found
  }

  /**
   * Verifies positive SAE J1979 Mode 04 clear response (`44`) or UDS Service `14` positive response (`54`).
   */
  fun isClearDtcPositiveResponse(rawResponse: String): Boolean {
    val clean = rawResponse.uppercase(Locale.US)
    if (clean.contains("OK") && !clean.contains("ERROR")) return true
    val bytes = tokenizeHexLineBytes(clean).flatten()
    return bytes.contains(0x44) || bytes.contains(0x54)
  }

  fun formatDiagnosticReport(result: ObdReadResult, deviceName: String): String {
    val supportedMonitors = result.readinessMonitors.filter { it.isSupported }
    val readyCount = supportedMonitors.count { it.isReady }
    return buildString {
      appendLine("HexBin OBD-II Diagnostic Fault Report")
      appendLine("Adapter: $deviceName")
      appendLine("Protocol: ${result.protocolUsed}")
      appendLine("MIL (Check Engine Light): ${if (result.milOn) "ON" else "OFF"}")
      appendLine("Total Faults Found: ${result.faults.size}")
      if (supportedMonitors.isNotEmpty()) {
        appendLine("Readiness Monitors: $readyCount / ${supportedMonitors.size} Passed")
        supportedMonitors.forEach { m ->
          appendLine("  - ${m.name} (${m.category}): ${if (m.isReady) "PASS / READY" else "FAIL / INCOMPLETE"}")
        }
      }
      result.freezeFrame?.let { ff ->
        appendLine("Freeze-Frame Telemetry: ${ff.formatCompactSummary()}")
      }
      appendLine("----------------------------------------")
      if (result.faults.isEmpty()) {
        appendLine("No Stored, Pending, or Permanent DTCs detected.")
      } else {
        result.faults.forEach { dtc ->
          appendLine("${dtc.code} [${dtc.status.label}] (${dtc.sourceEcu}) — ${dtc.description}")
          if (dtc.freezeFrameHint.isNotBlank()) {
            appendLine("    Freeze-Frame Hint: ${dtc.freezeFrameHint}")
          }
        }
      }
      if (result.rawFramesHex.isNotEmpty()) {
        appendLine("----------------------------------------")
        appendLine("Raw Frames:")
        result.rawFramesHex.forEach { appendLine("  $it") }
      }
    }
  }

  private fun findModePidIndex(tokens: List<Int>, modeRespByte: Int, pidByte: Int): Int {
    for (i in 0 until tokens.size - 1) {
      if (tokens[i] == modeRespByte && tokens[i + 1] == pidByte) {
        return i
      }
    }
    return -1
  }

  private fun tokenizeHexLineBytes(raw: String): List<List<Int>> {
    return raw.lines().map { tokenizeSingleHexLine(it) }.filter { it.isNotEmpty() }
  }

  private fun tokenizeSingleHexLine(line: String): List<Int> {
    val clean = line.replace(">", " ").trim()
    val tokens = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    val startIdx = if (tokens.firstOrNull()?.length == 3 && tokens.first().toIntOrNull(16) != null) 2 else 0
    return tokens.drop(startIdx).mapNotNull { tok ->
      if (tok.length == 2) tok.toIntOrNull(16) else null
    }
  }
}
