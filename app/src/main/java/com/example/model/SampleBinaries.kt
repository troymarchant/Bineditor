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
    // 128 bytes simulated MCU bootloader firmware binary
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
    // Checksum placeholder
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

  private fun createBlankSample(): SampleBinaryItem {
    return SampleBinaryItem(
      id = "blank",
      name = "New_Empty_256.bin",
      description = "Clean blank binary initialized with 0x00 bytes (256 bytes)",
      data = ByteArray(256),
    )
  }
}
