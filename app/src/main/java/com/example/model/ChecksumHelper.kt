package com.example.model

import java.security.MessageDigest
import java.util.zip.CRC32
import kotlin.math.log2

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
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (javaClass != other?.javaClass) return false
    other as BinaryStats
    return totalBytes == other.totalBytes &&
        crc32Hex == other.crc32Hex &&
        md5Hex == other.md5Hex
  }

  override fun hashCode(): Int {
    return crc32Hex.hashCode()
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
    val crc32Hex = String.format("%08X", crc.value)

    // MD5
    val md5Digest = MessageDigest.getInstance("MD5")
    val md5Bytes = md5Digest.digest(data)
    val md5Hex = md5Bytes.joinToString("") { "%02x".format(it) }

    // SHA-256
    val sha256Digest = MessageDigest.getInstance("SHA-256")
    val sha256Bytes = sha256Digest.digest(data)
    val sha256Hex = sha256Bytes.joinToString("") { "%02x".format(it) }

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
    )
  }
}
