package com.example.model

import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32

/**
 * Automated integrity & checksum verification manager supporting CRC32, MD5, SHA-256,
 * and proprietary ECU block checksums (Bosch ME7, Bosch EDC16, Bosch MED9/17, GM E38/LS1, Siemens, Delphi).
 */
data class BinaryIntegrityReport(
  val ecuFamily: EcuFamily,
  val byteCount: Int,
  val crc32Hex: String,
  val md5Hex: String,
  val sha256ShortHex: String,
  val ecuEvaluations: List<ChecksumEvaluation>,
  val verifiedBlockCount: Int,
  val mismatchedBlockCount: Int,
  val timestampMs: Long = System.currentTimeMillis(),
) {
  val allValid: Boolean
    get() = mismatchedBlockCount == 0
}

class ChecksumManager {

  fun computeCrc32Hex(data: ByteArray): String {
    if (data.isEmpty()) return "00000000"
    val crc = CRC32()
    crc.update(data)
    return "%08X".format(Locale.US, crc.value and 0xFFFFFFFFL)
  }

  fun computeMd5Hex(data: ByteArray): String {
    if (data.isEmpty()) return ""
    val digest = MessageDigest.getInstance("MD5").digest(data)
    return digest.joinToString("") { "%02x".format(Locale.US, it.toInt() and 0xFF) }
  }

  fun computeSha256Hex(data: ByteArray): String {
    if (data.isEmpty()) return ""
    val digest = MessageDigest.getInstance("SHA-256").digest(data)
    return digest.joinToString("") { "%02x".format(Locale.US, it.toInt() and 0xFF) }
  }

  /**
   * Evaluates full binary integrity (CRC32 + MD5 + SHA-256) along with proprietary ECU checksum blocks
   * for common ECU controllers (Bosch ME7, EDC16, MED9/17, GM E38/LS1, Siemens, Delphi).
   */
  fun verifyBinary(
    data: ByteArray,
    ecuFamily: EcuFamily = WinOlsEngine.detectEcuFamily(data),
  ): BinaryIntegrityReport {
    val crc32 = computeCrc32Hex(data)
    val md5 = computeMd5Hex(data)
    val sha = computeSha256Hex(data).take(16).uppercase(Locale.US)
    val ecuEvals = if (data.size >= 32) {
      ChecksumFixer.evaluateEcuSuite(data, ecuFamily)
    } else {
      emptyList()
    }
    val verified = ecuEvals.count { it.isMatch }
    val mismatched = ecuEvals.count { !it.isMatch }

    return BinaryIntegrityReport(
      ecuFamily = ecuFamily,
      byteCount = data.size,
      crc32Hex = crc32,
      md5Hex = md5,
      sha256ShortHex = sha,
      ecuEvaluations = ecuEvals,
      verifiedBlockCount = verified,
      mismatchedBlockCount = mismatched,
    )
  }

  /**
   * Automatically repairs all invalid/mismatched checksum blocks for the resolved or overridden ECU family
   * and returns the corrected binary plus its refreshed integrity report.
   */
  fun verifyAndRepairBinary(
    data: ByteArray,
    ecuFamilyOverride: EcuFamily? = null,
    fileName: String = "",
  ): Pair<ByteArray, BinaryIntegrityReport> {
    val detectedFamily = ecuFamilyOverride ?: WinOlsEngine.detectEcuFamily(data, fileName)
    var working = data.clone()
    repeat(2) {
      val passReport = verifyBinary(working, detectedFamily)
      val rulesToFix = passReport.ecuEvaluations
        .filter { !it.isMatch }
        .map { it.rule }
      if (rulesToFix.isEmpty()) return working to passReport
      working = ChecksumFixer.fixAllChecksums(working, rulesToFix)
    }
    val postReport = verifyBinary(working, detectedFamily)
    return working to postReport
  }

  /**
   * Returns a concise multi-line cryptographic & ECU checksum summary suitable for Write Confirmation UI.
   */
  fun formatIntegritySummary(report: BinaryIntegrityReport): String {
    return buildString {
      appendLine("Controller: ${report.ecuFamily.label}")
      appendLine("Size: ${report.byteCount} bytes")
      appendLine("CRC32: 0x${report.crc32Hex}")
      appendLine("MD5: ${report.md5Hex}")
      append("ECU Blocks: ${report.verifiedBlockCount} verified / ${report.mismatchedBlockCount} mismatched")
    }
  }

  companion object {
    val shared: ChecksumManager = ChecksumManager()
  }
}
