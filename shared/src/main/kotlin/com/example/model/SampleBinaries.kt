package com.example.model

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class SampleBinaryItem(
  val id: String,
  val name: String,
  val description: String,
  val data: ByteArray,
)

object SampleBinaries {

  val list: List<SampleBinaryItem> by lazy {
    listOf(
      createFirmwareHeaderSample(),
      createHptCalibrationSample(),
      createLs1CalibrationSample(),
      createBoschEdcSample(),
      createSiemensSample(),
      createNesSpriteSample(),
      createSensorTelemetrySample(),
      createColorPaletteSample(),
      createBlankSample(),
    )
  }

  private fun createHptCalibrationSample(): SampleBinaryItem {
    // 192 bytes calibration payload packaged in HPT container
    val rawCal = ByteArray(128) { i ->
      when {
        i < 16 -> (i * 16).toByte()
        i in 16..31 -> "V8_SPARK_TIMING\u0000".toByteArray()[i - 16]
        i in 32..63 -> ((i * 7) % 256).toByte()
        else -> ((i * 3) % 256).toByte()
      }
    }
    val hptResult = HptConverter.convertBinToHpt(
      binData = rawCal,
      controllerType = "GM_E38_ECU",
      osId = "12617631",
      vin = "1G1YY22U765100999"
    )
    return SampleBinaryItem(
      id = "hpt_calibration",
      name = "Corvette_E38.hpt",
      description = "Automotive ECU tuning calibration container with VIN, OS ID, and spark timing tables (${hptResult.convertedData.size} bytes)",
      data = hptResult.convertedData
    )
  }

  private fun createFirmwareHeaderSample(): SampleBinaryItem {
    // 128-byte MCU bootloader header reference binary
    val buffer = ByteBuffer.allocate(128).order(ByteOrder.LITTLE_ENDIAN)
    // Magic: "BIN\x01"
    buffer.put('B'.code.toByte())
    buffer.put('I'.code.toByte())
    buffer.put('N'.code.toByte())
    buffer.put(0x01.toByte())
    // Version: Major 2, Minor 4, Patch 1, Build 99
    buffer.put(0x02.toByte())
    buffer.put(0x04.toByte())
    buffer.put(0x01.toByte())
    buffer.put(0x63.toByte())
    // Timestamp (epoch seconds)
    buffer.putInt(1741700000)
    // Target arch: 0x0001 (ARM Cortex-M4)
    buffer.putShort(0x0001.toShort())
    // Flags
    buffer.putShort(0x8023.toShort())
    // Firmware Name (null-terminated string)
    val nameBytes = "HEXBIN_OS_V2".toByteArray(Charsets.US_ASCII)
    buffer.put(nameBytes)
    while (buffer.position() < 32) {
      buffer.put(0x00.toByte())
    }
    // Entry point address: 0x08004000
    buffer.putInt(0x08004000.toInt())
    // Code size: 96 bytes payload
    buffer.putInt(96)
    // Trailer CRC slot
    buffer.putInt(0xDEADBEEF.toInt())
    // Vector table / instruction opcodes
    val codeOpcodes = byteArrayOf(
      0x48.toByte(), 0x01.toByte(), 0x49.toByte(), 0x02.toByte(),
      0x00.toByte(), 0x20.toByte(), 0x47.toByte(), 0x70.toByte(),
      0x72.toByte(), 0x65.toByte(), 0x61.toByte(), 0x64.toByte(), // "read"
      0x77.toByte(), 0x72.toByte(), 0x69.toByte(), 0x74.toByte(), // "writ"
      0x65.toByte(), 0x2E.toByte(), 0x62.toByte(), 0x69.toByte(), // "e.bi"
      0x6E.toByte(), 0x00.toByte(), 0xAA.toByte(), 0x55.toByte(),
    )
    buffer.put(codeOpcodes)
    // Fill remainder with alternating pattern and zeroes
    while (buffer.hasRemaining()) {
      val pos = buffer.position()
      if (pos >= 120) {
        buffer.put((pos xor 0xFF).toByte())
      } else {
        buffer.put((pos % 16).toByte())
      }
    }
    return SampleBinaryItem(
      id = "firmware",
      name = "Firmware_Header.bin",
      description = "Microcontroller boot header with magic bytes, vector table, and string tags (128 bytes)",
      data = buffer.array(),
    )
  }

  private fun createNesSpriteSample(): SampleBinaryItem {
    // 64 bytes (4 8x8 2bpp NES tile sprites)
    val data = ByteArray(64) { index ->
      when (index % 16) {
        0 -> 0x3C.toByte() // 00111100
        1 -> 0x7E.toByte() // 01111110
        2 -> 0xFF.toByte() // 11111111
        3 -> 0xDB.toByte() // 11011011 (eyes)
        4 -> 0xFF.toByte() // 11111111
        5 -> 0x24.toByte() // 00100100
        6 -> 0x5A.toByte() // 01011010
        7 -> 0xA5.toByte() // 10100101
        8 -> 0x00.toByte()
        9 -> 0x18.toByte()
        10 -> 0x3C.toByte()
        11 -> 0x3C.toByte()
        12 -> 0x18.toByte()
        13 -> 0x18.toByte()
        14 -> 0x00.toByte()
        else -> 0x00.toByte()
      }
    }
    return SampleBinaryItem(
      id = "nes_sprite",
      name = "Character_Sprite.bin",
      description = "Retro 8-bit tile bitmap bitplanes for gaming and ROM exploration (64 bytes)",
      data = data,
    )
  }

  private fun createSensorTelemetrySample(): SampleBinaryItem {
    // 80 bytes containing 5 telemetry packet frames
    val buffer = ByteBuffer.allocate(80).order(ByteOrder.LITTLE_ENDIAN)
    for (i in 0 until 5) {
      buffer.put(0xAA.toByte()) // Sync byte
      buffer.put(0x55.toByte())
      buffer.putInt(1000 + i * 10) // Timestamp ms
      buffer.putFloat(24.5f + i * 0.8f) // Temperature C
      buffer.putShort((1013 + i * 2).toShort()) // Pressure hPa
      buffer.put((98 - i).toByte()) // Battery %
      buffer.putShort((0x1234 + i).toShort()) // CRC16
      buffer.put(0x0A.toByte()) // End frame
    }
    return SampleBinaryItem(
      id = "sensor",
      name = "Sensor_Telemetry.bin",
      description = "Packed binary telemetry frames: floats, shorts, battery byte, and sync markers (80 bytes)",
      data = buffer.array(),
    )
  }

  private fun createColorPaletteSample(): SampleBinaryItem {
    // 32-color 24-bit RGB palette (96 bytes)
    val data = ByteArray(96)
    var idx = 0
    for (i in 0 until 32) {
      val r = ((i * 37) % 256).toByte()
      val g = ((i * 83) % 256).toByte()
      val b = ((i * 127) % 256).toByte()
      data[idx++] = r
      data[idx++] = g
      data[idx++] = b
    }
    return SampleBinaryItem(
      id = "palette",
      name = "Color_Palette_RGB.bin",
      description = "Raw 24-bit RGB binary color palette array (96 bytes)",
      data = data,
    )
  }

  private fun createLs1CalibrationSample(): SampleBinaryItem {
    // 1024 bytes LS1 PCM binary with realistic 8x8 spark maps at 0x0200/0x0240 and 12x12 VE at 0x0280
    val data = ByteArray(1024)
    val magic = "GM_LS1_0411_12212156".toByteArray(Charsets.US_ASCII)
    System.arraycopy(magic, 0, data, 0, magic.size)

    // Rev limiter (0x0180 = 6600 RPM -> raw 26400 BE), VATS flag (0x01A0 = 0x03)
    data[0x0180] = ((26400 shr 8) and 0xFF).toByte()
    data[0x0181] = (26400 and 0xFF).toByte()
    data[0x01A0] = 0x03.toByte()

    // 8x8 High Octane Spark Advance at 0x0200
    for (r in 0 until 8) {
      val rn = r / 7.0
      for (c in 0 until 8) {
        val cn = c / 7.0
        val deg = 12.0 + kotlin.math.sqrt(rn) * 26.0 - (cn * cn * 14.0) + kotlin.math.sin(rn * 3.14) * 3.0
        val raw = ((deg + 10.0) / 0.351562).toInt().coerceIn(0, 255)
        data[0x0200 + r * 8 + c] = raw.toByte()
      }
    }

    // 8x8 Low Octane Spark Advance at 0x0240
    for (r in 0 until 8) {
      val rn = r / 7.0
      for (c in 0 until 8) {
        val cn = c / 7.0
        val deg = 8.0 + kotlin.math.sqrt(rn) * 22.0 - (cn * cn * 13.0)
        val raw = ((deg + 10.0) / 0.351562).toInt().coerceIn(0, 255)
        data[0x0240 + r * 8 + c] = raw.toByte()
      }
    }

    // 12x12 Primary VE Table at 0x0280 (raw = VE / 0.5)
    for (r in 0 until 12) {
      val rn = r / 11.0
      for (c in 0 until 12) {
        val cn = c / 11.0
        val ve = 42.0 + kotlin.math.sin(rn * Math.PI * 0.85) * 42.0 * (0.45 + 0.55 * cn) + (cn * 38.0 * 0.35)
        val raw = (ve / 0.5).toInt().coerceIn(0, 255)
        data[0x0280 + r * 12 + c] = raw.toByte()
      }
    }

    return SampleBinaryItem(
      id = "ls1_cal",
      name = "LS1_0411_VE_Spark.bin",
      description = "GM LS1 0411 ECU sample with live 8×8 Spark Timing (0x0200) and 12×12 VE 3D map (0x0280) (1024 bytes)",
      data = data
    )
  }

  private fun createBoschEdcSample(): SampleBinaryItem {
    // 2048-byte Bosch EDC16/MED17 calibration reference binary with 16-bit LoHi descriptors + valid block checksums
    val data = ByteArray(2048)
    val magic = "BOSCH_EDC16_MED17_CAL_REF_0281012345".toByteArray(Charsets.US_ASCII)
    System.arraycopy(magic, 0, data, 0, magic.size)

    fun putU16LE(off: Int, value: Int) {
      data[off] = (value and 0xFF).toByte()
      data[off + 1] = ((value shr 8) and 0xFF).toByte()
    }

    // Bosch II Descriptor Map #1 @ 0x0100: 12x12 Driver Wish / Torque Limit (16-bit LoHi)
    // Header: cols=12, rows=12, 12 X-axis breakpoints (RPM), 12 Y-axis breakpoints (Pedal %), 144 Z-values
    val d1 = 0x0100
    putU16LE(d1, 12)
    putU16LE(d1 + 2, 12)
    for (c in 0 until 12) putU16LE(d1 + 4 + c * 2, 800 + c * 350)
    for (r in 0 until 12) putU16LE(d1 + 28 + r * 2, 50 + r * 85)
    val z1 = d1 + 52 // 0x0134
    for (r in 0 until 12) {
      for (c in 0 until 12) {
        val rn = r / 11.0
        val cn = c / 11.0
        val nm = (800.0 + 3600.0 * rn * (0.35 + 0.65 * kotlin.math.sin(cn * Math.PI * 0.85))).toInt()
        putU16LE(z1 + (r * 12 + c) * 2, nm)
      }
    }

    // Bosch II Descriptor Map #2 @ 0x0380: 10x10 Turbo Boost Target (16-bit LoHi)
    val d2 = 0x0380
    putU16LE(d2, 10)
    putU16LE(d2 + 2, 10)
    for (c in 0 until 10) putU16LE(d2 + 4 + c * 2, 1000 + c * 400)
    for (r in 0 until 10) putU16LE(d2 + 24 + r * 2, 100 + r * 70)
    val z2 = d2 + 44 // 0x03AC
    for (r in 0 until 10) {
      for (c in 0 until 10) {
        val rn = r / 9.0
        val cn = c / 9.0
        val mbar = (1050.0 + 1450.0 * rn * kotlin.math.sin(cn * Math.PI * 0.9)).toInt()
        putU16LE(z2 + (r * 10 + c) * 2, mbar)
      }
    }

    // Populate matching Bosch EDC16 block checksums so initial state shows VERIFIED OK
    val rules = ChecksumFixer.evaluateEcuSuite(data, EcuFamily.BOSCH_EDC16).map { it.rule }
    val fixed = ChecksumFixer.fixAllChecksums(data, rules)

    return SampleBinaryItem(
      id = "bosch_edc16_ref",
      name = "Bosch_EDC16_MED17_Ref.bin",
      description = "Bosch EDC16/MED17 WinOLS reference with 16-bit LoHi descriptor maps (0x0134, 0x03AC) & block checksums (2048 B)",
      data = fixed,
    )
  }

  private fun createSiemensSample(): SampleBinaryItem {
    // 1024-byte Siemens / Continental SID calibration binary with 8-bit smooth surfaces & valid checksums
    val data = ByteArray(1024)
    val magic = "SIEMENS_CONTINENTAL_SID807_SIMOS".toByteArray(Charsets.US_ASCII)
    System.arraycopy(magic, 0, data, 0, magic.size)

    // 8x8 Lambda / Fuel trim surface @ 0x0100
    for (r in 0 until 8) {
      for (c in 0 until 8) {
        val v = (96 + r * 9 + kotlin.math.sin(c * 0.45) * 22).toInt().coerceIn(0, 255)
        data[0x0100 + r * 8 + c] = v.toByte()
      }
    }
    // 12x12 Rail Pressure / Torque surface @ 0x0200
    for (r in 0 until 12) {
      for (c in 0 until 12) {
        val v = (45 + r * 11 + c * 6).coerceIn(0, 255)
        data[0x0200 + r * 12 + c] = v.toByte()
      }
    }

    val rules = ChecksumFixer.evaluateEcuSuite(data, EcuFamily.SIEMENS_CONTINENTAL).map { it.rule }
    val fixed = ChecksumFixer.fixAllChecksums(data, rules)

    return SampleBinaryItem(
      id = "siemens_sid_ref",
      name = "Siemens_SID807_Ref.bin",
      description = "Siemens / Continental ECU reference with smooth 8-bit calibration blocks & block checksums (1024 B)",
      data = fixed,
    )
  }

  private fun createBlankSample(): SampleBinaryItem {
    return SampleBinaryItem(
      id = "blank",
      name = "New_Empty_256.bin",
      description = "Clean blank binary initialized with 0x00 bytes (256 bytes)",
      data = ByteArray(256),
    )
  }
}
