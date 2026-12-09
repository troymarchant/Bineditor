package com.example.model

import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32
import kotlin.math.log2

enum class HashAlgorithm(val label: String, val hexLength: Int) {
  MD5("MD5", 32),
  SHA256("SHA-256", 64),
  SHA1("SHA-1", 40),
  CRC32("CRC32", 8)
}

data class HashVerificationResult(
  val isEmptyInput: Boolean,
  val isValidHexFormat: Boolean,
  val matches: Boolean,
  val matchedAlgorithm: HashAlgorithm?,
  val normalizedInput: String,
  val candidateActualValue: String?,
)

data class BinaryStats(
  val totalBytes: Int,
  val nullBytesCount: Int,
  val printableAsciiCount: Int,
  val highBytesCount: Int,
  val controlBytesCount: Int,
  val entropy: Double, // 0.0 to 8.0
  val crc32Hex: String,
  val md5Hex: String,
  val sha256Hex: String,
  val frequencyMap: IntArray, // 256 bins
  val sha1Hex: String = "",
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (javaClass != other?.javaClass) return false
    other as BinaryStats
    return totalBytes == other.totalBytes &&
        crc32Hex == other.crc32Hex &&
        md5Hex == other.md5Hex &&
        sha1Hex == other.sha1Hex &&
        sha256Hex == other.sha256Hex
  }

  override fun hashCode(): Int {
    var result = crc32Hex.hashCode()
    result = 31 * result + md5Hex.hashCode()
    result = 31 * result + sha256Hex.hashCode()
    return result
  }
}

object ChecksumHelper {

  fun calculateStats(data: ByteArray): BinaryStats {
    if (data.isEmpty()) {
      return BinaryStats(
        totalBytes = 0,
        nullBytesCount = 0,
        printableAsciiCount = 0,
        highBytesCount = 0,
        controlBytesCount = 0,
        entropy = 0.0,
        crc32Hex = "00000000",
        md5Hex = "d41d8cd98f00b204e9800998ecf8427e",
        sha256Hex = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        frequencyMap = IntArray(256),
        sha1Hex = "da39a3ee5e6b4b0d3255bfef95601890afd80709",
      )
    }

    val total = data.size
    var nullCount = 0
    var printableAscii = 0
    var highBytes = 0
    var controlCount = 0
    val freq = IntArray(256)

    for (b in data) {
      val u = b.toInt() and 0xFF
      freq[u]++
      when {
        u == 0 -> nullCount++
        u in 0x20..0x7E -> printableAscii++
        u >= 0x80 -> highBytes++
        else -> controlCount++
      }
    }

    // Shannon Entropy
    var entropy = 0.0
    val totalD = total.toDouble()
    for (count in freq) {
      if (count > 0) {
        val p = count / totalD
        entropy -= p * (log2(p))
      }
    }

    // CRC32
    val crc = CRC32()
    crc.update(data)
    val crc32Hex = String.format(Locale.US, "%08X", crc.value)

    // MD5
    val md5Hex = computeDigestHex("MD5", data)

    // SHA-1
    val sha1Hex = computeDigestHex("SHA-1", data)

    // SHA-256
    val sha256Hex = computeDigestHex("SHA-256", data)

    return BinaryStats(
      totalBytes = total,
      nullBytesCount = nullCount,
      printableAsciiCount = printableAscii,
      highBytesCount = highBytes,
      controlBytesCount = controlCount,
      entropy = entropy,
      crc32Hex = crc32Hex,
      md5Hex = md5Hex,
      sha256Hex = sha256Hex,
      frequencyMap = freq,
      sha1Hex = sha1Hex,
    )
  }

  private fun computeDigestHex(algorithm: String, data: ByteArray): String {
    val digest = MessageDigest.getInstance(algorithm)
    val bytes = digest.digest(data)
    return bytes.joinToString("") { "%02x".format(Locale.US, it) }
  }

  /**
   * Normalizes a user-supplied hash string (stripping prefixes like `sha256:`, `md5:`, `0x`,
   * whitespace, and dashes) and compares it against the computed CRC32, MD5, SHA-1, and SHA-256
   * digests of the currently loaded binary.
   */
  fun verifyHash(stats: BinaryStats, expectedInput: String): HashVerificationResult {
    val trimmed = expectedInput.trim()
    if (trimmed.isEmpty()) {
      return HashVerificationResult(
        isEmptyInput = true,
        isValidHexFormat = true,
        matches = false,
        matchedAlgorithm = null,
        normalizedInput = "",
        candidateActualValue = null,
      )
    }

    val strippedPrefix = trimmed
      .replace(Regex("^(sha-?256|sha-?1|md5|crc32)\\s*[:=]\\s*", RegexOption.IGNORE_CASE), "")
      .removePrefix("0x")
      .removePrefix("0X")
      .replace(Regex("[\\s\\-:]+"), "")
      .lowercase(Locale.US)

    val isHex = strippedPrefix.isNotEmpty() && strippedPrefix.all { it in '0'..'9' || it in 'a'..'f' }
    if (!isHex) {
      return HashVerificationResult(
        isEmptyInput = false,
        isValidHexFormat = false,
        matches = false,
        matchedAlgorithm = null,
        normalizedInput = strippedPrefix,
        candidateActualValue = null,
      )
    }

    val candidateAlgo = HashAlgorithm.values().firstOrNull { it.hexLength == strippedPrefix.length }
    val actualForCandidate = when (candidateAlgo) {
      HashAlgorithm.MD5 -> stats.md5Hex.lowercase(Locale.US)
      HashAlgorithm.SHA256 -> stats.sha256Hex.lowercase(Locale.US)
      HashAlgorithm.SHA1 -> stats.sha1Hex.lowercase(Locale.US)
      HashAlgorithm.CRC32 -> stats.crc32Hex.lowercase(Locale.US)
      null -> null
    }

    val isMatch = candidateAlgo != null && actualForCandidate == strippedPrefix
    return HashVerificationResult(
      isEmptyInput = false,
      isValidHexFormat = candidateAlgo != null,
      matches = isMatch,
      matchedAlgorithm = candidateAlgo,
      normalizedInput = strippedPrefix,
      candidateActualValue = actualForCandidate,
    )
  }

  fun formatIntegrityReport(
    fileName: String,
    stats: BinaryStats,
    baselineSha256: String? = null,
  ): String {
    val sb = StringBuilder()
    sb.append("HexBin Binary Integrity Report\n")
    sb.append("File: ").append(fileName).append('\n')
    sb.append("Size: ").append(stats.totalBytes).append(" bytes\n")
    if (!baselineSha256.isNullOrBlank()) {
      val status = if (baselineSha256.equals(stats.sha256Hex, ignoreCase = true)) {
        "INTACT (matches loaded baseline)"
      } else {
        "MODIFIED (differs from loaded baseline)"
      }
      sb.append("Status: ").append(status).append('\n')
    }
    sb.append("MD5:     ").append(stats.md5Hex).append('\n')
    sb.append("SHA-256: ").append(stats.sha256Hex).append('\n')
    if (stats.sha1Hex.isNotBlank()) {
      sb.append("SHA-1:   ").append(stats.sha1Hex).append('\n')
    }
    sb.append("CRC32:   0x").append(stats.crc32Hex).append('\n')
    return sb.toString()
  }
}
