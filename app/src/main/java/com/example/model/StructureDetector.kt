package com.example.model

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StructureDetector {

  val builtInTemplates: List<StructTemplate> by lazy {
    listOf(
      createFirmwareHeaderTemplate(),
      createSensorTelemetryTemplate(),
      createBmpHeaderTemplate(),
      createWavHeaderTemplate(),
      createNesHeaderTemplate(),
      createElfHeaderTemplate(),
    )
  }

  fun detectSignatures(data: ByteArray): List<DetectedSignature> {
    val results = mutableListOf<DetectedSignature>()
    if (data.isEmpty()) return results

    // 1. Check for Firmware Header ("BIN\x01")
    if (data.size >= 4 && data[0] == 'B'.code.toByte() && data[1] == 'I'.code.toByte() && data[2] == 'N'.code.toByte() && data[3] == 0x01.toByte()) {
      results.add(
        DetectedSignature(
          name = "HexBin MCU Firmware Header",
          category = "Firmware",
          description = "Microcontroller bootloader header with version, architecture, and entrypoint",
          matchedOffset = 0,
          associatedTemplate = builtInTemplates.find { it.id == "firmware_header" }
        )
      )
    }

    // 2. Check for Sensor Telemetry (Sync 0xAA 0x55)
    for (i in 0 until minOf(data.size - 14, 64)) {
      if ((data[i].toInt() and 0xFF) == 0xAA && (data[i + 1].toInt() and 0xFF) == 0x55) {
        results.add(
          DetectedSignature(
            name = "Sensor Telemetry Frame",
            category = "Telemetry",
            description = "Telemetry packet with timestamp, temperature float, pressure short, and battery level",
            matchedOffset = i,
            associatedTemplate = builtInTemplates.find { it.id == "sensor_telemetry" }
          )
        )
        break
      }
    }

    // 3. Check for BMP Header ("BM")
    if (data.size >= 14 && data[0] == 'B'.code.toByte() && data[1] == 'M'.code.toByte()) {
      results.add(
        DetectedSignature(
          name = "BMP Image File Header",
          category = "Image",
          description = "Windows Bitmap structure with file size, pixel offset, width, height, and bit depth",
          matchedOffset = 0,
          associatedTemplate = builtInTemplates.find { it.id == "bmp_header" }
        )
      )
    }

    // 4. Check for WAV Audio Header ("RIFF" ... "WAVE")
    if (data.size >= 12 &&
      data[0] == 'R'.code.toByte() && data[1] == 'I'.code.toByte() && data[2] == 'F'.code.toByte() && data[3] == 'F'.code.toByte() &&
      data[8] == 'W'.code.toByte() && data[9] == 'A'.code.toByte() && data[10] == 'V'.code.toByte() && data[11] == 'E'.code.toByte()
    ) {
      results.add(
        DetectedSignature(
          name = "RIFF / WAV Audio Header",
          category = "Audio",
          description = "WAV container with sample rate, channel count, and audio format",
          matchedOffset = 0,
          associatedTemplate = builtInTemplates.find { it.id == "wav_header" }
        )
      )
    }

    // 5. Check for NES ROM Header ("NES\x1A")
    if (data.size >= 16 &&
      data[0] == 'N'.code.toByte() && data[1] == 'E'.code.toByte() && data[2] == 'S'.code.toByte() && data[3] == 0x1A.toByte()
    ) {
      results.add(
        DetectedSignature(
          name = "iNES Retro ROM Header",
          category = "Gaming / ROM",
          description = "Nintendo Entertainment System ROM header: PRG/CHR bank sizes and mapper flags",
          matchedOffset = 0,
          associatedTemplate = builtInTemplates.find { it.id == "nes_header" }
        )
      )
    }

    // 6. Check for ELF Executable Header ("\x7FELF")
    if (data.size >= 16 &&
      data[0] == 0x7F.toByte() && data[1] == 'E'.code.toByte() && data[2] == 'L'.code.toByte() && data[3] == 'F'.code.toByte()
    ) {
      results.add(
        DetectedSignature(
          name = "ELF Executable / Shared Object",
          category = "Executable",
          description = "Executable and Linkable Format binary header with architecture and entrypoint",
          matchedOffset = 0,
          associatedTemplate = builtInTemplates.find { it.id == "elf_header" }
        )
      )
    }

    return results
  }

  fun parseStructure(data: ByteArray, template: StructTemplate, startOffset: Int): ParsedStructure {
    val parsedFields = mutableListOf<ParsedStructField>()
    var currentOffset = startOffset

    for (fieldDef in template.fields) {
      if (currentOffset >= data.size) break

      val fieldLength = when (fieldDef.type) {
        StructFieldType.STRING_NULL_TERM -> {
          // Find null terminator
          var len = 0
          while (currentOffset + len < data.size && data[currentOffset + len] != 0.toByte()) {
            len++
          }
          if (currentOffset + len < data.size) len + 1 else len
        }
        StructFieldType.STRING_FIXED, StructFieldType.HEX_BYTES -> {
          fieldDef.customLength.coerceAtLeast(1)
        }
        else -> fieldDef.type.defaultSize
      }

      val actualLength = minOf(fieldLength, data.size - currentOffset)
      if (actualLength <= 0) break

      val rawBytes = ByteArray(actualLength)
      System.arraycopy(data, currentOffset, rawBytes, 0, actualLength)
      val rawHex = rawBytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
      val humanValue = formatHumanValue(rawBytes, fieldDef.type)

      parsedFields.add(
        ParsedStructField(
          definition = fieldDef,
          offset = currentOffset,
          length = actualLength,
          rawBytes = rawBytes,
          rawHex = rawHex,
          humanReadableValue = humanValue,
        )
      )

      currentOffset += actualLength
    }

    return ParsedStructure(
      templateName = template.name,
      startOffset = startOffset,
      totalLength = currentOffset - startOffset,
      fields = parsedFields,
    )
  }

  fun formatHumanValue(rawBytes: ByteArray, type: StructFieldType): String {
    if (rawBytes.isEmpty()) return "(empty)"
    return try {
      when (type) {
        StructFieldType.UINT8 -> {
          val u = rawBytes[0].toInt() and 0xFF
          "$u (0x%02X)".format(u)
        }
        StructFieldType.INT8 -> {
          rawBytes[0].toString()
        }
        StructFieldType.UINT16_LE -> {
          if (rawBytes.size < 2) return "(truncated)"
          val u = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
          "$u (0x%04X)".format(u)
        }
        StructFieldType.UINT16_BE -> {
          if (rawBytes.size < 2) return "(truncated)"
          val u = ByteBuffer.wrap(rawBytes).order(ByteOrder.BIG_ENDIAN).short.toInt() and 0xFFFF
          "$u (0x%04X)".format(u)
        }
        StructFieldType.INT16_LE -> {
          if (rawBytes.size < 2) return "(truncated)"
          ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).short.toString()
        }
        StructFieldType.INT16_BE -> {
          if (rawBytes.size < 2) return "(truncated)"
          ByteBuffer.wrap(rawBytes).order(ByteOrder.BIG_ENDIAN).short.toString()
        }
        StructFieldType.UINT32_LE -> {
          if (rawBytes.size < 4) return "(truncated)"
          val u = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
          "$u (0x%08X)".format(u)
        }
        StructFieldType.UINT32_BE -> {
          if (rawBytes.size < 4) return "(truncated)"
          val u = ByteBuffer.wrap(rawBytes).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
          "$u (0x%08X)".format(u)
        }
        StructFieldType.INT32_LE -> {
          if (rawBytes.size < 4) return "(truncated)"
          ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).int.toString()
        }
        StructFieldType.INT32_BE -> {
          if (rawBytes.size < 4) return "(truncated)"
          ByteBuffer.wrap(rawBytes).order(ByteOrder.BIG_ENDIAN).int.toString()
        }
        StructFieldType.FLOAT32_LE -> {
          if (rawBytes.size < 4) return "(truncated)"
          val f = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).float
          "%.4f".format(f)
        }
        StructFieldType.FLOAT32_BE -> {
          if (rawBytes.size < 4) return "(truncated)"
          val f = ByteBuffer.wrap(rawBytes).order(ByteOrder.BIG_ENDIAN).float
          "%.4f".format(f)
        }
        StructFieldType.FLOAT64_LE -> {
          if (rawBytes.size < 8) return "(truncated)"
          val d = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).double
          "%.6f".format(d)
        }
        StructFieldType.TIMESTAMP_EPOCH_LE -> {
          if (rawBytes.size < 4) return "(truncated)"
          val epochSec = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
          val date = Date(epochSec * 1000L)
          val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
          "${sdf.format(date)} ($epochSec)"
        }
        StructFieldType.STRING_FIXED, StructFieldType.STRING_NULL_TERM -> {
          val clean = rawBytes.filter { it.toInt() in 32..126 }.toByteArray()
          "\"${String(clean, Charsets.US_ASCII)}\""
        }
        StructFieldType.HEX_BYTES -> {
          rawBytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
        }
        StructFieldType.BITFIELD_8 -> {
          val u = rawBytes[0].toInt() and 0xFF
          val binary = (7 downTo 0).map { (u shr it) and 1 }.joinToString("")
          "0b$binary (0x%02X)".format(u)
        }
      }
    } catch (_: Exception) {
      rawBytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
    }
  }

  fun encodeValue(type: StructFieldType, customLength: Int, input: String): ByteArray? {
    val trimmed = input.trim()
    return try {
      when (type) {
        StructFieldType.UINT8 -> {
          val num = if (trimmed.startsWith("0x", true)) trimmed.substring(2).toInt(16) else trimmed.toInt()
          byteArrayOf((num and 0xFF).toByte())
        }
        StructFieldType.INT8 -> {
          byteArrayOf(trimmed.toByte())
        }
        StructFieldType.UINT16_LE -> {
          val num = if (trimmed.startsWith("0x", true)) trimmed.substring(2).toInt(16) else trimmed.toInt()
          ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(num.toShort()).array()
        }
        StructFieldType.UINT16_BE -> {
          val num = if (trimmed.startsWith("0x", true)) trimmed.substring(2).toInt(16) else trimmed.toInt()
          ByteBuffer.allocate(2).order(ByteOrder.BIG_ENDIAN).putShort(num.toShort()).array()
        }
        StructFieldType.INT16_LE -> {
          ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(trimmed.toShort()).array()
        }
        StructFieldType.INT16_BE -> {
          ByteBuffer.allocate(2).order(ByteOrder.BIG_ENDIAN).putShort(trimmed.toShort()).array()
        }
        StructFieldType.UINT32_LE -> {
          val num = if (trimmed.startsWith("0x", true)) trimmed.substring(2).toLong(16) else trimmed.toLong()
          ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(num.toInt()).array()
        }
        StructFieldType.UINT32_BE -> {
          val num = if (trimmed.startsWith("0x", true)) trimmed.substring(2).toLong(16) else trimmed.toLong()
          ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(num.toInt()).array()
        }
        StructFieldType.INT32_LE -> {
          ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(trimmed.toInt()).array()
        }
        StructFieldType.INT32_BE -> {
          ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(trimmed.toInt()).array()
        }
        StructFieldType.FLOAT32_LE -> {
          ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(trimmed.toFloat()).array()
        }
        StructFieldType.FLOAT32_BE -> {
          ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putFloat(trimmed.toFloat()).array()
        }
        StructFieldType.FLOAT64_LE -> {
          ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putDouble(trimmed.toDouble()).array()
        }
        StructFieldType.TIMESTAMP_EPOCH_LE -> {
          val epoch = trimmed.toLongOrNull() ?: (System.currentTimeMillis() / 1000L)
          ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(epoch.toInt()).array()
        }
        StructFieldType.STRING_FIXED -> {
          val text = trimmed.removeSurrounding("\"")
          val bytes = ByteArray(customLength)
          val ascii = text.toByteArray(Charsets.US_ASCII)
          System.arraycopy(ascii, 0, bytes, 0, minOf(ascii.size, customLength))
          bytes
        }
        StructFieldType.STRING_NULL_TERM -> {
          val text = trimmed.removeSurrounding("\"")
          val ascii = text.toByteArray(Charsets.US_ASCII)
          ascii + byteArrayOf(0)
        }
        StructFieldType.HEX_BYTES -> {
          val clean = trimmed.replace(" ", "").replace("0x", "")
          val bytes = ByteArray(clean.length / 2)
          for (i in bytes.indices) {
            bytes[i] = clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
          }
          bytes
        }
        StructFieldType.BITFIELD_8 -> {
          val num = if (trimmed.startsWith("0b", true)) trimmed.substring(2).toInt(2)
          else if (trimmed.startsWith("0x", true)) trimmed.substring(2).toInt(16)
          else trimmed.toInt()
          byteArrayOf((num and 0xFF).toByte())
        }
      }
    } catch (_: Exception) {
      null
    }
  }

  fun extractStrings(data: ByteArray, minLength: Int = 4): List<ExtractedString> {
    val results = mutableListOf<ExtractedString>()
    var currentStart = -1
    val sb = StringBuilder()

    for (i in data.indices) {
      val u = data[i].toInt() and 0xFF
      if (u in 32..126) {
        if (currentStart == -1) currentStart = i
        sb.append(u.toChar())
      } else {
        if (sb.length >= minLength) {
          results.add(ExtractedString(offset = currentStart, length = sb.length, text = sb.toString()))
        }
        currentStart = -1
        sb.setLength(0)
      }
    }
    if (sb.length >= minLength) {
      results.add(ExtractedString(offset = currentStart, length = sb.length, text = sb.toString()))
    }
    return results
  }

  // Built-in Templates
  private fun createFirmwareHeaderTemplate(): StructTemplate {
    return StructTemplate(
      id = "firmware_header",
      name = "Firmware Header (MCU)",
      description = "Microcontroller boot header with magic ID, version, timestamp, target arch, and entrypoint",
      fields = listOf(
        StructFieldDefinition("Magic Signature", StructFieldType.STRING_FIXED, 4, "File format identifier 'BIN\\1'"),
        StructFieldDefinition("Major Version", StructFieldType.UINT8, 1, "Major release number"),
        StructFieldDefinition("Minor Version", StructFieldType.UINT8, 1, "Minor release number"),
        StructFieldDefinition("Patch Version", StructFieldType.UINT8, 1, "Patch level"),
        StructFieldDefinition("Build Number", StructFieldType.UINT8, 1, "Incremental build count"),
        StructFieldDefinition("Build Timestamp", StructFieldType.TIMESTAMP_EPOCH_LE, 4, "Compilation epoch seconds"),
        StructFieldDefinition("Target Architecture", StructFieldType.UINT16_LE, 2, "CPU core ID (e.g. 0x0001 = Cortex-M4)"),
        StructFieldDefinition("Header Flags", StructFieldType.BITFIELD_8, 1, "Hardware & boot flags"),
        StructFieldDefinition("Reserved", StructFieldType.UINT8, 1, "Reserved padding"),
        StructFieldDefinition("Firmware Name", StructFieldType.STRING_FIXED, 12, "Embedded image label"),
        StructFieldDefinition("Padding", StructFieldType.HEX_BYTES, 4, "Alignment bytes"),
        StructFieldDefinition("Entrypoint Address", StructFieldType.UINT32_LE, 4, "Reset vector execution target"),
        StructFieldDefinition("Payload Size (bytes)", StructFieldType.UINT32_LE, 4, "Executable code byte count"),
        StructFieldDefinition("Payload CRC32", StructFieldType.UINT32_LE, 4, "Integrity verification hash"),
      )
    )
  }

  private fun createSensorTelemetryTemplate(): StructTemplate {
    return StructTemplate(
      id = "sensor_telemetry",
      name = "Sensor Telemetry Packet",
      description = "Binary packed telemetry: sync preamble, timestamp, floating-point temp, and short pressure",
      fields = listOf(
        StructFieldDefinition("Sync Byte 1", StructFieldType.UINT8, 1, "Frame preamble 0xAA"),
        StructFieldDefinition("Sync Byte 2", StructFieldType.UINT8, 1, "Frame preamble 0x55"),
        StructFieldDefinition("Timestamp (ms)", StructFieldType.UINT32_LE, 4, "Sensor uptime in milliseconds"),
        StructFieldDefinition("Temperature (°C)", StructFieldType.FLOAT32_LE, 4, "Calibrated ambient temperature in Celsius"),
        StructFieldDefinition("Pressure (hPa)", StructFieldType.INT16_LE, 2, "Atmospheric barometric pressure"),
        StructFieldDefinition("Battery Level (%)", StructFieldType.UINT8, 1, "Battery capacity remaining"),
        StructFieldDefinition("Packet CRC16", StructFieldType.UINT16_LE, 2, "CRC16 error detection checksum"),
        StructFieldDefinition("End Frame", StructFieldType.UINT8, 1, "Delimiter 0x0A (LF)"),
      )
    )
  }

  private fun createBmpHeaderTemplate(): StructTemplate {
    return StructTemplate(
      id = "bmp_header",
      name = "BMP Image Header",
      description = "Bitmap 14-byte file header followed by 40-byte DIB information header",
      fields = listOf(
        StructFieldDefinition("Magic ID", StructFieldType.STRING_FIXED, 2, "'BM' marker"),
        StructFieldDefinition("Total File Size", StructFieldType.UINT32_LE, 4, "Total file length in bytes"),
        StructFieldDefinition("Reserved 1", StructFieldType.UINT16_LE, 2, "Reserved for creator application"),
        StructFieldDefinition("Reserved 2", StructFieldType.UINT16_LE, 2, "Reserved for creator application"),
        StructFieldDefinition("Pixel Array Offset", StructFieldType.UINT32_LE, 4, "Offset where image bitmap starts"),
        StructFieldDefinition("DIB Header Size", StructFieldType.UINT32_LE, 4, "Typically 40 bytes (BITMAPINFOHEADER)"),
        StructFieldDefinition("Image Width (px)", StructFieldType.INT32_LE, 4, "Bitmap pixel width"),
        StructFieldDefinition("Image Height (px)", StructFieldType.INT32_LE, 4, "Bitmap pixel height"),
        StructFieldDefinition("Color Planes", StructFieldType.UINT16_LE, 2, "Must be 1"),
        StructFieldDefinition("Bits Per Pixel", StructFieldType.UINT16_LE, 2, "Color depth (1, 4, 8, 16, 24, 32)"),
        StructFieldDefinition("Compression", StructFieldType.UINT32_LE, 4, "0 = Uncompressed RGB"),
      )
    )
  }

  private fun createWavHeaderTemplate(): StructTemplate {
    return StructTemplate(
      id = "wav_header",
      name = "RIFF / WAV Audio Header",
      description = "Resource Interchange File Format (RIFF) header for uncompressed PCM audio",
      fields = listOf(
        StructFieldDefinition("Chunk ID", StructFieldType.STRING_FIXED, 4, "Must be 'RIFF'"),
        StructFieldDefinition("Chunk Size", StructFieldType.UINT32_LE, 4, "File size minus 8 bytes"),
        StructFieldDefinition("Format", StructFieldType.STRING_FIXED, 4, "Must be 'WAVE'"),
        StructFieldDefinition("Subchunk 1 ID", StructFieldType.STRING_FIXED, 4, "Must be 'fmt '"),
        StructFieldDefinition("Subchunk 1 Size", StructFieldType.UINT32_LE, 4, "16 for standard PCM"),
        StructFieldDefinition("Audio Format", StructFieldType.UINT16_LE, 2, "1 = PCM linear quantization"),
        StructFieldDefinition("Num Channels", StructFieldType.UINT16_LE, 2, "1 = Mono, 2 = Stereo"),
        StructFieldDefinition("Sample Rate (Hz)", StructFieldType.UINT32_LE, 4, "e.g. 44100, 48000 Hz"),
        StructFieldDefinition("Byte Rate", StructFieldType.UINT32_LE, 4, "SampleRate * NumChannels * BitsPerSample/8"),
        StructFieldDefinition("Block Align", StructFieldType.UINT16_LE, 2, "NumChannels * BitsPerSample/8"),
        StructFieldDefinition("Bits Per Sample", StructFieldType.UINT16_LE, 2, "8, 16, 24, or 32 bits"),
      )
    )
  }

  private fun createNesHeaderTemplate(): StructTemplate {
    return StructTemplate(
      id = "nes_header",
      name = "iNES Retro Game Header",
      description = "16-byte header used by NES / Famicom ROM emulators",
      fields = listOf(
        StructFieldDefinition("Magic ID", StructFieldType.STRING_FIXED, 4, "Must be 'NES\\x1A'"),
        StructFieldDefinition("PRG ROM Units (16KB)", StructFieldType.UINT8, 1, "Size of program code in 16KB units"),
        StructFieldDefinition("CHR ROM Units (8KB)", StructFieldType.UINT8, 1, "Size of graphics character data in 8KB units"),
        StructFieldDefinition("Control Byte 1 (Flags 6)", StructFieldType.BITFIELD_8, 1, "Mirroring, Battery RAM, Trainer"),
        StructFieldDefinition("Control Byte 2 (Flags 7)", StructFieldType.BITFIELD_8, 1, "VS Unisystem, PlayChoice-10"),
        StructFieldDefinition("PRG RAM Size (8KB)", StructFieldType.UINT8, 1, "Size of PRG RAM in 8KB units"),
        StructFieldDefinition("TV System (Flags 9)", StructFieldType.UINT8, 1, "0 = NTSC, 1 = PAL"),
        StructFieldDefinition("Reserved Padding", StructFieldType.HEX_BYTES, 6, "Must be zeroes"),
      )
    )
  }

  private fun createElfHeaderTemplate(): StructTemplate {
    return StructTemplate(
      id = "elf_header",
      name = "ELF Executable Header",
      description = "Standard binary header for Linux / Android native libraries and executables",
      fields = listOf(
        StructFieldDefinition("Magic", StructFieldType.HEX_BYTES, 4, "0x7F 'E' 'L' 'F'"),
        StructFieldDefinition("Class", StructFieldType.UINT8, 1, "1 = 32-bit, 2 = 64-bit"),
        StructFieldDefinition("Data Endianness", StructFieldType.UINT8, 1, "1 = Little Endian, 2 = Big Endian"),
        StructFieldDefinition("Header Version", StructFieldType.UINT8, 1, "Current ELF version (1)"),
        StructFieldDefinition("OS / ABI", StructFieldType.UINT8, 1, "0 = System V, 3 = Linux"),
        StructFieldDefinition("ABI Version", StructFieldType.UINT8, 1, "ABI specification revision"),
        StructFieldDefinition("Padding", StructFieldType.HEX_BYTES, 7, "Reserved alignment padding"),
        StructFieldDefinition("Object File Type", StructFieldType.UINT16_LE, 2, "1 = Relocatable, 2 = Executable, 3 = Shared (.so)"),
        StructFieldDefinition("Machine Architecture", StructFieldType.UINT16_LE, 2, "0x28 = ARM, 0x3E = x86_64, 0xB7 = AArch64"),
        StructFieldDefinition("ELF Version", StructFieldType.UINT32_LE, 4, "Must be 1"),
        StructFieldDefinition("Entrypoint Virtual Address", StructFieldType.UINT32_LE, 4, "Program execution entrypoint"),
      )
    )
  }
}
