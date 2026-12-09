package com.example.model

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

enum class ChecksumAlgorithm(val displayName: String, val byteSize: Int) {
  CRC32_LE("CRC-32 (Little-Endian)", 4),
  CRC32_BE("CRC-32 (Big-Endian)", 4),
  SUM32_LE("32-bit Additive Sum (LE)", 4),
  SUM32_TWOS_COMP_LE("32-bit Two's Complement (LE)", 4),
  SUM16_LE("16-bit Additive Sum (LE)", 2),
  SUM16_BE("16-bit Additive Sum (BE)", 2),
  XOR8("8-bit XOR Parity", 1),
}

data class ChecksumRule(
  val id: String,
  val name: String,
  val algorithm: ChecksumAlgorithm,
  val rangeStart: Int,
  val rangeEnd: Int, // inclusive
  val targetOffset: Int,
  val description: String = "",
)

data class ChecksumEvaluation(
  val rule: ChecksumRule,
  val currentStoredBytes: ByteArray,
  val calculatedBytes: ByteArray,
  val isMatch: Boolean,
  val storedHex: String,
  val calculatedHex: String,
)

object ChecksumFixer {

  fun autoDetectRules(data: ByteArray): List<ChecksumRule> {
    val rules = mutableListOf<ChecksumRule>()
    if (data.size < 32) return rules

    // 1. If Firmware Header "BIN\x01"
    if (data.size >= 48 &&
      data[0] == 'B'.code.toByte() && data[1] == 'I'.code.toByte() && data[2] == 'N'.code.toByte()
    ) {
      rules.add(
        ChecksumRule(
          id = "fw_payload_crc",
          name = "Firmware Payload CRC32",
          algorithm = ChecksumAlgorithm.CRC32_LE,
          rangeStart = 48,
          rangeEnd = minOf(data.size - 1, 127),
          targetOffset = 44,
          description = "Verifies executable opcode payload block"
        )
      )
    }

    // 2. If HPT Container "HPT\x01"
    if (data.size >= 64 &&
      data[0] == 'H'.code.toByte() && data[1] == 'P'.code.toByte() && data[2] == 'T'.code.toByte()
    ) {
      rules.add(
        ChecksumRule(
          id = "hpt_calibration_crc",
          name = "HPT Container Calibration CRC32",
          algorithm = ChecksumAlgorithm.CRC32_LE,
          rangeStart = 64,
          rangeEnd = data.size - 1,
          targetOffset = 16,
          description = "VCM Suite / HPT Calibration Flash Checksum"
        )
      )
    }

    // 3. Sensor Telemetry frame checksum
    if (data.size >= 16 && (data[0].toInt() and 0xFF) == 0xAA && (data[1].toInt() and 0xFF) == 0x55) {
      rules.add(
        ChecksumRule(
          id = "sensor_packet_sum16",
          name = "Telemetry Frame Checksum (CRC16/Sum)",
          algorithm = ChecksumAlgorithm.SUM16_LE,
          rangeStart = 2,
          rangeEnd = 11,
          targetOffset = 12,
          description = "Telemetry packet integrity check"
        )
      )
    }

    // 4. Global Fallback CRC32 (End of file or custom)
    if (rules.isEmpty() && data.size >= 16) {
      rules.add(
        ChecksumRule(
          id = "global_crc32",
          name = "Global Binary CRC32",
          algorithm = ChecksumAlgorithm.CRC32_LE,
          rangeStart = 0,
          rangeEnd = maxOf(0, data.size - 5),
          targetOffset = maxOf(0, data.size - 4),
          description = "Protects entire binary stream"
        )
      )
    }

    return rules
  }

  fun calculate(data: ByteArray, algorithm: ChecksumAlgorithm, rangeStart: Int, rangeEnd: Int): ByteArray {
    if (data.isEmpty()) return ByteArray(algorithm.byteSize)
    val start = rangeStart.coerceIn(0, data.size - 1)
    val end = rangeEnd.coerceIn(start, data.size - 1)
    val slice = data.copyOfRange(start, end + 1)

    return when (algorithm) {
      ChecksumAlgorithm.CRC32_LE -> {
        val crc = CRC32()
        crc.update(slice)
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(crc.value.toInt()).array()
      }
      ChecksumAlgorithm.CRC32_BE -> {
        val crc = CRC32()
        crc.update(slice)
        ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(crc.value.toInt()).array()
      }
      ChecksumAlgorithm.SUM32_LE -> {
        var sum = 0L
        for (b in slice) {
          sum = (sum + (b.toInt() and 0xFF)) and 0xFFFFFFFFL
        }
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(sum.toInt()).array()
      }
      ChecksumAlgorithm.SUM32_TWOS_COMP_LE -> {
        var sum = 0L
        for (b in slice) {
          sum = (sum + (b.toInt() and 0xFF)) and 0xFFFFFFFFL
        }
        val comp = (-(sum.toInt()))
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(comp).array()
      }
      ChecksumAlgorithm.SUM16_LE -> {
        var sum = 0
        for (i in slice.indices step 2) {
          val b0 = slice[i].toInt() and 0xFF
          val b1 = if (i + 1 < slice.size) (slice[i + 1].toInt() and 0xFF) else 0
          val word = b0 or (b1 shl 8)
          sum = (sum + word) and 0xFFFF
        }
        ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(sum.toShort()).array()
      }
      ChecksumAlgorithm.SUM16_BE -> {
        var sum = 0
        for (i in slice.indices step 2) {
          val b0 = slice[i].toInt() and 0xFF
          val b1 = if (i + 1 < slice.size) (slice[i + 1].toInt() and 0xFF) else 0
          val word = (b0 shl 8) or b1
          sum = (sum + word) and 0xFFFF
        }
        ByteBuffer.allocate(2).order(ByteOrder.BIG_ENDIAN).putShort(sum.toShort()).array()
      }
      ChecksumAlgorithm.XOR8 -> {
        var xor = 0
        for (b in slice) {
          xor = xor xor (b.toInt() and 0xFF)
        }
        byteArrayOf(xor.toByte())
      }
    }
  }

  fun evaluate(data: ByteArray, rule: ChecksumRule): ChecksumEvaluation {
    val size = rule.algorithm.byteSize
    val storedBytes = ByteArray(size)
    if (rule.targetOffset + size <= data.size) {
      System.arraycopy(data, rule.targetOffset, storedBytes, 0, size)
    }

    val calculated = calculate(data, rule.algorithm, rule.rangeStart, rule.rangeEnd)
    val isMatch = storedBytes.contentEquals(calculated)

    val storedHex = storedBytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
    val calcHex = calculated.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    return ChecksumEvaluation(
      rule = rule,
      currentStoredBytes = storedBytes,
      calculatedBytes = calculated,
      isMatch = isMatch,
      storedHex = storedHex,
      calculatedHex = calcHex,
    )
  }

  fun fixChecksum(data: ByteArray, rule: ChecksumRule): ByteArray {
    val corrected = calculate(data, rule.algorithm, rule.rangeStart, rule.rangeEnd)
    val updated = data.clone()
    val size = minOf(corrected.size, data.size - rule.targetOffset)
    if (size > 0 && rule.targetOffset in updated.indices) {
      System.arraycopy(corrected, 0, updated, rule.targetOffset, size)
    }
    return updated
  }

  /**
   * Generates and evaluates ECU-family-specific multi-block checksum rules
   * for Bosch EDC15/EDC16/ME7/MED9/MED17, GM LS1/E38/E67, and Siemens/Continental/Delphi.
   */
  fun evaluateEcuSuite(data: ByteArray, family: EcuFamily): List<ChecksumEvaluation> {
    if (data.size < 32) return emptyList()
    val rules = mutableListOf<ChecksumRule>()
    rules.addAll(autoDetectRules(data).filter { it.id != "global_crc32" })

    when (family) {
      EcuFamily.BOSCH_EDC15, EcuFamily.BOSCH_EDC16, EcuFamily.BOSCH_ME7, EcuFamily.BOSCH_MED9_17 -> {
        val mid = (data.size / 2).coerceAtLeast(32)
        val trailerA = (data.size - 16).coerceAtLeast(16)
        val trailerB = (data.size - 8).coerceAtLeast(24)
        rules.add(
          ChecksumRule(
            id = "bosch_cal_block_crc",
            name = "${family.shortLabel} Calibration Block CRC32",
            algorithm = ChecksumAlgorithm.CRC32_LE,
            rangeStart = 0x40.coerceAtMost(mid - 1),
            rangeEnd = (mid - 1).coerceAtLeast(0x40.coerceAtMost(data.size - 1)),
            targetOffset = trailerA,
            description = "Bosch primary calibration data block (32-bit CRC LE)"
          )
        )
        rules.add(
          ChecksumRule(
            id = "bosch_twos_comp",
            name = "${family.shortLabel} Data Region 2's Complement",
            algorithm = if (family == EcuFamily.BOSCH_ME7) ChecksumAlgorithm.SUM16_BE else ChecksumAlgorithm.SUM32_TWOS_COMP_LE,
            rangeStart = mid.coerceAtMost(trailerA - 1),
            rangeEnd = (trailerA - 1).coerceAtLeast(mid),
            targetOffset = trailerB,
            description = "Bosch Flash / Boot verification sum"
          )
        )
      }

      EcuFamily.GM_DELCO_LS1_E38 -> {
        val isHptHeader = data.size >= 64 && data[0] == 'H'.code.toByte() && data[1] == 'P'.code.toByte() && data[2] == 'T'.code.toByte()
        val segStart = if (isHptHeader) 0x40 else 0
        val calStart = 0x0180.coerceAtMost(data.size - 16).coerceAtLeast(segStart + 4)
        val trailer = (data.size - 8).coerceAtLeast(16)
        rules.add(
          ChecksumRule(
            id = "gm_os_cal_crc32",
            name = "GM OS & Calibration Segment CRC32",
            algorithm = ChecksumAlgorithm.CRC32_LE,
            rangeStart = calStart,
            rangeEnd = (trailer - 1).coerceAtLeast(calStart),
            targetOffset = trailer,
            description = "Delco / GM LS1-E38 calibration table integrity"
          )
        )
        rules.add(
          ChecksumRule(
            id = "gm_spark_sum16_be",
            name = "GM Segment 16-bit Big-Endian Sum",
            algorithm = ChecksumAlgorithm.SUM16_BE,
            rangeStart = segStart,
            rangeEnd = (calStart - 1).coerceAtLeast(segStart + 1),
            targetOffset = (data.size - 4).coerceAtLeast(4),
            description = "Motorola 68K / PowerPC segment word sum"
          )
        )
      }

      EcuFamily.SIEMENS_CONTINENTAL, EcuFamily.DELPHI -> {
        val trailerA = (data.size - 12).coerceAtLeast(16)
        val trailerB = (data.size - 4).coerceAtLeast(20)
        rules.add(
          ChecksumRule(
            id = "siemens_cal_sum16_le",
            name = "${family.shortLabel} Calibration 16-bit Sum (LE)",
            algorithm = ChecksumAlgorithm.SUM16_LE,
            rangeStart = 0x20.coerceAtMost(trailerA - 1),
            rangeEnd = (trailerA - 1).coerceAtLeast(0x20.coerceAtMost(data.size - 1)),
            targetOffset = trailerA,
            description = "Siemens / Continental / Delphi C167/TriCore block sum"
          )
        )
        rules.add(
          ChecksumRule(
            id = "siemens_crc32_le",
            name = "${family.shortLabel} Global RSA/Flash CRC32",
            algorithm = ChecksumAlgorithm.CRC32_LE,
            rangeStart = 0,
            rangeEnd = (trailerB - 1).coerceAtLeast(1),
            targetOffset = trailerB,
            description = "Full flash verification trailer"
          )
        )
      }

      EcuFamily.GENERIC -> {
        if (rules.isEmpty()) {
          rules.add(
            ChecksumRule(
              id = "generic_crc32_le",
              name = "Generic Calibration CRC32 (LE)",
              algorithm = ChecksumAlgorithm.CRC32_LE,
              rangeStart = 0,
              rangeEnd = maxOf(0, data.size - 5),
              targetOffset = maxOf(0, data.size - 4),
              description = "Standard binary flash trailer CRC32"
            )
          )
        }
      }
    }

    return rules.distinctBy { it.id }.map { evaluate(data, it) }
  }

  fun fixAllChecksums(data: ByteArray, rules: List<ChecksumRule>): ByteArray {
    var working = data.clone()
    val ordered = rules.sortedBy { rule ->
      when (rule.id) {
        "hpt_calibration_crc", "siemens_crc32_le", "fw_payload_crc", "generic_crc32_le" -> 1
        else -> 0
      }
    }
    ordered.forEach { rule ->
      working = fixChecksum(working, rule)
    }
    return working
  }
}

