package com.example.model

import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Universal format exporter supporting:
 * - .bin (Raw binary bytes)
 * - .hpt (HP Tuners calibration container)
 * - .hex (Intel HEX records format)
 * - .xdf (TunerPro XML Definition)
 * - .s19 / .mot (Motorola S-Record format)
 * - .c / .h (C / C++ Array header)
 * - .csv (Comma-Separated Values byte matrix)
 * - .json (Full structured JSON including metadata and scalars)
 * - .txt (Hex & ASCII dump)
 * - .base64 (Base64 encoded string)
 */
enum class SaveFormat(
  val extension: String,
  val displayName: String,
  val mimeType: String,
  val description: String,
  val isTextBased: Boolean,
) {
  RAW_BIN("bin", "Raw Binary File (.bin)", "application/octet-stream", "Exact raw byte stream suitable for device flashing or chip programmers", false),
  HP_TUNERS("hpt", "HP Tuners Calibration (.hpt)", "application/octet-stream", "Encapsulated VCM calibration container compatible with HP Tuners VCM Suite", false),
  INTEL_HEX("hex", "Intel HEX Format (.hex)", "text/plain", "Standard ASCII text format encoding binary data into hex records with checksums", true),
  TUNERPRO_XDF("xdf", "TunerPro Definition (.xdf)", "text/xml", "XML parameter definition file describing scalars, tables, and flags for TunerPro", true),
  MOTOROLA_SREC("s19", "Motorola S-Record (.s19 / .mot)", "text/plain", "Embedded microcontroller firmware format with S0, S1/S2/S3, and S7/S9 records", true),
  C_ARRAY("c", "C / C++ Source Array (.c / .h)", "text/x-c", "Embedded C array declaration (const uint8_t binary_data[]) for microcontrollers", true),
  CSV_MATRIX("csv", "CSV Table / Hex Matrix (.csv)", "text/csv", "Comma-separated values spreadsheet format for Excel, Python pandas, and MATLAB", true),
  HUMAN_JSON("json", "Structured Human JSON (.json)", "application/json", "Human-readable JSON containing file hashes, entropy, scalars, and strings", true),
  TEXT_HEX_DUMP("txt", "Hex & ASCII Memory Dump (.txt)", "text/plain", "Side-by-side memory addresses, hex bytes, and printable ASCII characters", true),
  BASE64_STREAM("base64", "Base64 Encoded Stream (.base64)", "text/plain", "RFC 4648 Base64 text encoding suitable for email or web transmission", true),
}

data class ExportResult(
  val format: SaveFormat,
  val suggestedFileName: String,
  val byteData: ByteArray,
  val textPreview: String,
)

object UniversalExporter {

  /**
   * Generates formatted file content for any selected format.
   */
  fun export(
    format: SaveFormat,
    baseFileName: String,
    data: ByteArray,
    activeProfile: XdfProfile? = null,
    stats: BinaryStats? = null,
  ): ExportResult {
    val cleanBase = baseFileName.substringBeforeLast(".")
    val targetFileName = "$cleanBase.${format.extension}"

    val (bytes, preview) = when (format) {
      SaveFormat.RAW_BIN -> {
        val previewSnippet = "Raw binary: ${data.size} bytes (${data.take(16).joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }}...)"
        Pair(data, previewSnippet)
      }

      SaveFormat.HP_TUNERS -> {
        val hpt = HptConverter.convertBinToHpt(data, "GM_LS1_0411", "12212156", "1G1YY22G015100001")
        val previewSnippet = "HP Tuners Container (${hpt.convertedData.size} bytes)\nMagic: HPTUNERS_CALIBRATION_CONTAINER_V1\nPayload: ${data.size} bytes"
        Pair(hpt.convertedData, previewSnippet)
      }

      SaveFormat.INTEL_HEX -> {
        val hexStr = generateIntelHex(data)
        Pair(hexStr.toByteArray(Charsets.UTF_8), hexStr.take(1500))
      }

      SaveFormat.TUNERPRO_XDF -> {
        val profile = activeProfile ?: TunerProXdfEngine.builtInProfiles.first()
        val xdfXml = TunerProXdfEngine.generateXdfXml(profile)
        Pair(xdfXml.toByteArray(Charsets.UTF_8), xdfXml.take(1500))
      }

      SaveFormat.MOTOROLA_SREC -> {
        val srec = generateMotorolaSRecord(data, cleanBase)
        Pair(srec.toByteArray(Charsets.UTF_8), srec.take(1500))
      }

      SaveFormat.C_ARRAY -> {
        val cCode = generateCArray(data, cleanBase)
        Pair(cCode.toByteArray(Charsets.UTF_8), cCode.take(1500))
      }

      SaveFormat.CSV_MATRIX -> {
        val csv = generateCsv(data)
        Pair(csv.toByteArray(Charsets.UTF_8), csv.take(1500))
      }

      SaveFormat.HUMAN_JSON -> {
        val json = generateJson(data, baseFileName, activeProfile, stats)
        Pair(json.toByteArray(Charsets.UTF_8), json.take(1500))
      }

      SaveFormat.TEXT_HEX_DUMP -> {
        val dump = generateHexDump(data)
        Pair(dump.toByteArray(Charsets.UTF_8), dump.take(1500))
      }

      SaveFormat.BASE64_STREAM -> {
        @OptIn(ExperimentalEncodingApi::class)
        val b64 = Base64.Default.encode(data)
        Pair(b64.toByteArray(Charsets.UTF_8), b64.take(1500))
      }
    }

    return ExportResult(
      format = format,
      suggestedFileName = targetFileName,
      byteData = bytes,
      textPreview = preview
    )
  }

  fun generateIntelHex(data: ByteArray): String {
    val sb = StringBuilder()
    var currentUpper = -1

    for (addr in data.indices step 16) {
      val upper = (addr shr 16) and 0xFFFF
      if (upper != currentUpper) {
        currentUpper = upper
        // Type 04: Extended Linear Address Record
        val b1 = (upper shr 8) and 0xFF
        val b0 = upper and 0xFF
        val sum = 0x02 + 0x00 + 0x00 + 0x04 + b1 + b0
        val chk = ((sum.inv() + 1) and 0xFF)
        sb.append(":02000004%02X%02X%02X\n".format(b1, b0, chk))
      }

      val len = minOf(16, data.size - addr)
      val lowerAddr = addr and 0xFFFF
      val a1 = (lowerAddr shr 8) and 0xFF
      val a0 = lowerAddr and 0xFF

      var sum = len + a1 + a0 + 0x00
      sb.append(":%02X%02X%02X00".format(len, a1, a0))
      for (i in 0 until len) {
        val b = data[addr + i].toInt() and 0xFF
        sum += b
        sb.append("%02X".format(b))
      }
      val chk = ((sum.inv() + 1) and 0xFF)
      sb.append("%02X\n".format(chk))
    }

    // End of file record
    sb.append(":00000001FF\n")
    return sb.toString()
  }

  fun generateMotorolaSRecord(data: ByteArray, moduleName: String): String {
    val sb = StringBuilder()
    // S0 Header record
    val headerBytes = moduleName.take(10).toByteArray(Charsets.US_ASCII)
    val s0Count = headerBytes.size + 3
    var s0Sum = s0Count + 0x00 + 0x00
    sb.append("S0%02X0000".format(s0Count))
    for (b in headerBytes) {
      val u = b.toInt() and 0xFF
      s0Sum += u
      sb.append("%02X".format(u))
    }
    sb.append("%02X\n".format((s0Sum.inv()) and 0xFF))

    // S3 Records (32-bit address) or S1 (16-bit)
    for (addr in data.indices step 16) {
      val len = minOf(16, data.size - addr)
      val recordLen = len + 5 // 4 bytes address + 1 byte checksum
      var sum = recordLen
      val a3 = (addr shr 24) and 0xFF
      val a2 = (addr shr 16) and 0xFF
      val a1 = (addr shr 8) and 0xFF
      val a0 = addr and 0xFF
      sum += a3 + a2 + a1 + a0

      sb.append("S3%02X%02X%02X%02X%02X".format(recordLen, a3, a2, a1, a0))
      for (i in 0 until len) {
        val b = data[addr + i].toInt() and 0xFF
        sum += b
        sb.append("%02X".format(b))
      }
      sb.append("%02X\n".format((sum.inv()) and 0xFF))
    }

    // S7 Termination record (32-bit entry point at 0)
    sb.append("S70500000000FA\n")
    return sb.toString()
  }

  fun generateCArray(data: ByteArray, name: String): String {
    val cleanName = name.replace(Regex("[^a-zA-Z0-9_]"), "_")
    val sb = StringBuilder()
    sb.append("/**\n")
    sb.append(" * Embedded binary asset exported by HexBin Android.\n")
    sb.append(" * Size: ${data.size} bytes\n")
    sb.append(" */\n\n")
    sb.append("#include <stdint.h>\n")
    sb.append("#include <stddef.h>\n\n")
    sb.append("#define ${cleanName.uppercase(Locale.US)}_SIZE ${data.size}\n\n")
    sb.append("const uint8_t ${cleanName}_bytes[${data.size}] = {\n  ")
    for (i in data.indices) {
      sb.append("0x%02X".format(data[i].toInt() and 0xFF))
      if (i != data.size - 1) {
        sb.append(", ")
        if ((i + 1) % 12 == 0) sb.append("\n  ")
      }
    }
    sb.append("\n};\n")
    return sb.toString()
  }

  fun generateCsv(data: ByteArray): String {
    val sb = StringBuilder()
    sb.append("Offset,B0,B1,B2,B3,B4,B5,B6,B7,B8,B9,BA,BB,BC,BD,BE,BF,ASCII\n")
    for (i in data.indices step 16) {
      sb.append("0x%06X,".format(i))
      val ascii = StringBuilder()
      for (j in 0 until 16) {
        if (i + j < data.size) {
          val u = data[i + j].toInt() and 0xFF
          sb.append("%02X,".format(u))
          ascii.append(if (u in 32..126 && u != 34 && u != 44) u.toChar() else '.')
        } else {
          sb.append(",")
        }
      }
      sb.append("\"").append(ascii).append("\"\n")
    }
    return sb.toString()
  }

  fun generateJson(
    data: ByteArray,
    fileName: String,
    profile: XdfProfile?,
    stats: BinaryStats?,
  ): String {
    val sb = StringBuilder()
    sb.append("{\n")
    sb.append("  \"fileName\": \"$fileName\",\n")
    sb.append("  \"fileSizeBytes\": ${data.size},\n")
    if (stats != null) {
      sb.append("  \"crc32\": \"${stats.crc32Hex}\",\n")
      sb.append("  \"sha256\": \"${stats.sha256Hex}\",\n")
      sb.append("  \"entropy\": %.3f,\n".format(stats.entropy))
    }
    if (profile != null) {
      sb.append("  \"profile\": {\n")
      sb.append("    \"name\": \"${profile.name}\",\n")
      sb.append("    \"ecmFamily\": \"${profile.ecmFamily}\",\n")
      sb.append("    \"scalars\": [\n")
      profile.scalars.forEachIndexed { i, sc ->
        sb.append("      {\n")
        sb.append("        \"title\": \"${sc.title}\",\n")
        sb.append("        \"category\": \"${sc.category}\",\n")
        sb.append("        \"address\": \"0x%04X\",\n".format(sc.address))
        sb.append("        \"humanValue\": ${sc.humanValue},\n")
        sb.append("        \"units\": \"${sc.units}\",\n")
        sb.append("        \"formatted\": \"${sc.formattedString}\"\n")
        sb.append("      }${if (i < profile.scalars.size - 1) "," else ""}\n")
      }
      sb.append("    ],\n")
      sb.append("    \"flags\": [\n")
      profile.flags.forEachIndexed { i, fl ->
        sb.append("      {\n")
        sb.append("        \"title\": \"${fl.title}\",\n")
        sb.append("        \"address\": \"0x%04X\",\n".format(fl.address))
        sb.append("        \"isEnabled\": ${fl.isEnabled}\n")
        sb.append("      }${if (i < profile.flags.size - 1) "," else ""}\n")
      }
      sb.append("    ]\n")
      sb.append("  }\n")
    } else {
      sb.append("  \"profile\": null\n")
    }
    sb.append("}\n")
    return sb.toString()
  }

  fun generateHexDump(data: ByteArray): String {
    val sb = StringBuilder()
    sb.append("OFFSET    00 01 02 03 04 05 06 07  08 09 0A 0B 0C 0D 0E 0F  |ASCII           |\n")
    sb.append("-----------------------------------------------------------------------------\n")
    for (i in data.indices step 16) {
      sb.append("%08X  ".format(i))
      for (j in 0 until 16) {
        if (i + j < data.size) {
          sb.append("%02X ".format(data[i + j].toInt() and 0xFF))
        } else {
          sb.append("   ")
        }
        if (j == 7) sb.append(" ")
      }
      sb.append(" |")
      for (j in 0 until 16) {
        if (i + j < data.size) {
          val u = data[i + j].toInt() and 0xFF
          sb.append(if (u in 32..126) u.toChar() else '.')
        }
      }
      sb.append("|\n")
    }
    return sb.toString()
  }
}
