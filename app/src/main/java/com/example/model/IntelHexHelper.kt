package com.example.model

object IntelHexHelper {

  /**
   * Generates standard Intel HEX format (.hex) from a byte array.
   */
  fun toIntelHex(data: ByteArray, bytesPerRecord: Int = 16): String {
    val sb = StringBuilder()
    for (i in data.indices step bytesPerRecord) {
      val recordLen = minOf(bytesPerRecord, data.size - i)
      val address = i and 0xFFFF
      val recordType = 0x00 // Data record

      var sum = recordLen + ((address shr 8) and 0xFF) + (address and 0xFF) + recordType
      val recordDataHex = StringBuilder()
      for (j in 0 until recordLen) {
        val b = data[i + j].toInt() and 0xFF
        recordDataHex.append("%02X".format(b))
        sum += b
      }

      val checksum = (-(sum and 0xFF)) and 0xFF
      sb.append(":%02X%04X%02X%s%02X\n".format(recordLen, address, recordType, recordDataHex.toString(), checksum))
    }
    // End of File record
    sb.append(":00000001FF\n")
    return sb.toString()
  }

  /**
   * Parses an Intel HEX formatted text string into a ByteArray.
   */
  fun fromIntelHex(hexString: String): ByteArray? {
    try {
      val lines = hexString.lines()
      val output = mutableMapOf<Int, Byte>()
      var maxAddr = 0

      for (rawLine in lines) {
        val line = rawLine.trim()
        if (!line.startsWith(":") || line.length < 11) continue

        val byteCount = line.substring(1, 3).toInt(16)
        val address = line.substring(3, 7).toInt(16)
        val recordType = line.substring(7, 9).toInt(16)

        if (recordType == 0x01) {
          // EOF
          break
        }

        if (recordType == 0x00) {
          // Data Record
          for (i in 0 until byteCount) {
            val byteStr = line.substring(9 + i * 2, 9 + i * 2 + 2)
            val byteVal = byteStr.toInt(16).toByte()
            val targetAddr = address + i
            output[targetAddr] = byteVal
            if (targetAddr > maxAddr) maxAddr = targetAddr
          }
        }
      }

      if (output.isEmpty()) return null

      val result = ByteArray(maxAddr + 1)
      for ((addr, b) in output) {
        result[addr] = b
      }
      return result
    } catch (_: Exception) {
      return null
    }
  }

  /**
   * Exports byte array as CSV matrix (e.g. 16 columns per row) for spreadsheet / tuning table import.
   */
  fun toCsvMatrix(data: ByteArray, cols: Int = 16): String {
    val sb = StringBuilder()
    // Header
    sb.append("Offset,")
    for (c in 0 until cols) {
      sb.append("+%02X".format(c))
      if (c != cols - 1) sb.append(",")
    }
    sb.append("\n")

    for (i in data.indices step cols) {
      sb.append("0x%04X,".format(i))
      for (c in 0 until cols) {
        if (i + c < data.size) {
          sb.append(data[i + c].toInt() and 0xFF)
        }
        if (c != cols - 1) sb.append(",")
      }
      sb.append("\n")
    }
    return sb.toString()
  }
}
