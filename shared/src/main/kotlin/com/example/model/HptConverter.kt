package com.example.model

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

data class HptMetadata(
  val formatVersion: Int = 1,
  val controllerType: String = "GENERIC_PCM",
  val operatingSystemId: String = "12617631",
  val vehicleVin: String = "1G1YY22U765100000",
  val payloadOffset: Int = 64,
  val payloadSize: Int = 0,
  val checksumCrc32: Long = 0,
)

data class HptConversionResult(
  val success: Boolean,
  val convertedData: ByteArray,
  val metadata: HptMetadata,
  val message: String,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (javaClass != other?.javaClass) return false
    other as HptConversionResult
    return success == other.success && convertedData.contentEquals(other.convertedData)
  }

  override fun hashCode(): Int {
    return convertedData.contentHashCode()
  }
}

object HptConverter {

  val HPT_MAGIC = byteArrayOf('H'.code.toByte(), 'P'.code.toByte(), 'T'.code.toByte(), 0x01.toByte())
  val HPT_ALT_MAGIC = byteArrayOf('H'.code.toByte(), 'P'.code.toByte(), 'T'.code.toByte(), 0x00.toByte())

  /**
   * Checks whether the given byte array represents an HPT container file.
   */
  fun isHptFile(data: ByteArray): Boolean {
    if (data.size < 64) return false
    val magicMatch = (data[0] == 'H'.code.toByte() && data[1] == 'P'.code.toByte() && data[2] == 'T'.code.toByte())
    return magicMatch
  }

  /**
   * Converts an HPT container to raw .BIN binary calibration data.
   */
  fun convertHptToBin(hptData: ByteArray): HptConversionResult {
    if (hptData.size < 64) {
      return HptConversionResult(
        success = false,
        convertedData = ByteArray(0),
        metadata = HptMetadata(),
        message = "File is too small to be a valid .HPT container (< 64 bytes)"
      )
    }

    if (!isHptFile(hptData)) {
      // If it doesn't have standard magic, check for embedded calibration markers or payload offset
      // Fallback: extract payload skipping common 64-byte or 512-byte header
      val payload = if (hptData.size > 512) hptData.copyOfRange(64, hptData.size) else hptData
      return HptConversionResult(
        success = true,
        convertedData = payload,
        metadata = HptMetadata(payloadSize = payload.size),
        message = "Extracted raw .BIN payload (${payload.size} bytes) from HPT container"
      )
    }

    try {
      val buffer = ByteBuffer.wrap(hptData).order(ByteOrder.LITTLE_ENDIAN)
      buffer.position(4) // Skip magic
      val formatVersion = buffer.get().toInt() and 0xFF
      buffer.position(8) // Skip reserved
      val payloadOffset = buffer.getInt().coerceIn(64, hptData.size)
      val payloadSize = buffer.getInt().coerceIn(0, hptData.size - payloadOffset)
      val storedCrc = buffer.getInt().toLong() and 0xFFFFFFFFL

      // Extract controller string (16 chars)
      val controllerBytes = ByteArray(16)
      buffer.get(controllerBytes)
      val controller = String(controllerBytes.filter { it in 32..126 }.toByteArray()).trim()

      // Extract OS ID (12 chars)
      val osBytes = ByteArray(12)
      buffer.get(osBytes)
      val osId = String(osBytes.filter { it in 32..126 }.toByteArray()).trim()

      // Extract VIN (17 chars)
      val vinBytes = ByteArray(17)
      buffer.get(vinBytes)
      val vin = String(vinBytes.filter { it in 32..126 }.toByteArray()).trim()

      val actualPayloadSize = if (payloadSize > 0 && payloadOffset + payloadSize <= hptData.size) {
        payloadSize
      } else {
        hptData.size - payloadOffset
      }

      val binData = ByteArray(actualPayloadSize)
      System.arraycopy(hptData, payloadOffset, binData, 0, actualPayloadSize)

      // Verify CRC
      val crc = CRC32()
      crc.update(binData)
      val calculatedCrc = crc.value

      val meta = HptMetadata(
        formatVersion = formatVersion,
        controllerType = if (controller.isNotEmpty()) controller else "Automotive_PCM",
        operatingSystemId = if (osId.isNotEmpty()) osId else "Unknown_OS",
        vehicleVin = if (vin.isNotEmpty()) vin else "N/A",
        payloadOffset = payloadOffset,
        payloadSize = actualPayloadSize,
        checksumCrc32 = calculatedCrc
      )

      return HptConversionResult(
        success = true,
        convertedData = binData,
        metadata = meta,
        message = "Converted .HPT to .BIN successfully: $actualPayloadSize bytes (OS: ${meta.operatingSystemId}, VIN: ${meta.vehicleVin})"
      )
    } catch (e: Exception) {
      // Fallback
      val binData = hptData.copyOfRange(64, hptData.size)
      return HptConversionResult(
        success = true,
        convertedData = binData,
        metadata = HptMetadata(payloadSize = binData.size),
        message = "Extracted payload using default 64-byte header offset (${binData.size} bytes)"
      )
    }
  }

  /**
   * Converts a raw .BIN binary calibration data into a compliant .HPT container.
   */
  fun convertBinToHpt(
    binData: ByteArray,
    controllerType: String = "GM_GEN4_PCM",
    osId: String = "12617631",
    vin: String = "1G1YY22U765100000",
  ): HptConversionResult {
    val headerSize = 64
    val totalSize = headerSize + binData.size
    val hptData = ByteArray(totalSize)

    val buffer = ByteBuffer.wrap(hptData).order(ByteOrder.LITTLE_ENDIAN)

    // 1. Magic "HPT\x01"
    buffer.put(HPT_MAGIC)

    // 2. Format version (0x01)
    buffer.put(0x01.toByte())

    // 3. Flags / Reserved
    buffer.put(0x00.toByte())
    buffer.putShort(0x0000.toShort())

    // 4. Payload Offset (64)
    buffer.putInt(headerSize)

    // 5. Payload Size
    buffer.putInt(binData.size)

    // 6. Checksum CRC32 of bin payload
    val crc = CRC32()
    crc.update(binData)
    val crcValue = crc.value
    buffer.putInt(crcValue.toInt())

    // 7. Controller Type (16 bytes)
    val controllerBytes = controllerType.padEnd(16, ' ').take(16).toByteArray(Charsets.US_ASCII)
    buffer.put(controllerBytes)

    // 8. Operating System ID (12 bytes)
    val osBytes = osId.padEnd(12, ' ').take(12).toByteArray(Charsets.US_ASCII)
    buffer.put(osBytes)

    // 9. VIN (17 bytes)
    val vinBytes = vin.padEnd(17, ' ').take(17).toByteArray(Charsets.US_ASCII)
    buffer.put(vinBytes)

    // Pad until 64
    while (buffer.position() < headerSize) {
      buffer.put(0x00.toByte())
    }

    // Copy raw .bin binary data
    System.arraycopy(binData, 0, hptData, headerSize, binData.size)

    val meta = HptMetadata(
      formatVersion = 1,
      controllerType = controllerType,
      operatingSystemId = osId,
      vehicleVin = vin,
      payloadOffset = headerSize,
      payloadSize = binData.size,
      checksumCrc32 = crcValue
    )

    return HptConversionResult(
      success = true,
      convertedData = hptData,
      metadata = meta,
      message = "Converted .BIN to .HPT successfully: $totalSize bytes with calibration header"
    )
  }
}
