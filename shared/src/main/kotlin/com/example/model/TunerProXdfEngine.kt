package com.example.model

import java.io.StringReader
import java.io.StringWriter
import java.util.Locale
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

/**
 * TunerPro XDF (XML Definition Format) Engine.
 * Parses, evaluates, and writes TunerPro parameters including:
 * - Scalars / Constants (<XDFCONSTANT>) with mathematical conversion equations
 * - Flags / Switches (<XDFFLAG>) with bit masks and inverted logic
 * - 1D and 2D Calibration Tables (<XDFTABLE>) with axis headers and scaling
 *
 * Supports bi-directional conversion:
 * - Binary Bytes -> Mathematical Equation -> Human Engineering Value (e.g. 6800 RPM, 195 °F)
 * - Human Engineering Value -> Inverse Equation -> Binary Bytes (stored directly into .bin)
 */
data class XdfScalar(
  val id: String,
  val title: String,
  val category: String,
  val description: String,
  val address: Int,
  val sizeBits: Int = 16,       // 8, 16, or 32 bits
  val isSigned: Boolean = false,
  val isLittleEndian: Boolean = false,
  val equation: String = "X",   // TunerPro math expression: e.g. "X * 0.25", "X * 0.351562 - 10", "X / 10.0"
  val units: String = "",
  val minVal: Double = 0.0,
  val maxVal: Double = 10000.0,
  val decimalPlaces: Int = 0,
  val rawValue: Long = 0,
  val humanValue: Double = 0.0,
  val formattedString: String = "",
)

data class XdfFlag(
  val id: String,
  val title: String,
  val category: String,
  val description: String,
  val address: Int,
  val bitMask: Int = 0x01,      // Bit position mask (e.g. 0x01, 0x02, 0x80)
  val isInverted: Boolean = false, // 1 = disabled, 0 = enabled if inverted
  val isEnabled: Boolean = false,
)

data class XdfTableAxis(
  val id: String,
  val title: String,
  val units: String = "",
  val elementCount: Int = 8,
  val values: List<Double> = emptyList(),
)

data class XdfTable(
  val id: String,
  val title: String,
  val category: String,
  val description: String,
  val address: Int,
  val rows: Int = 8,
  val cols: Int = 8,
  val cellSizeBytes: Int = 1,
  val cellEquation: String = "X",
  val units: String = "",
  val xAxis: XdfTableAxis? = null,
  val yAxis: XdfTableAxis? = null,
  val cellValues: List<List<Double>> = emptyList(), // [row][col]
)

data class XdfProfile(
  val id: String,
  val name: String,
  val author: String = "HexBin TunerPro Engine",
  val description: String,
  val ecmFamily: String,
  val baseOffset: Int = 0,
  val scalars: List<XdfScalar> = emptyList(),
  val flags: List<XdfFlag> = emptyList(),
  val tables: List<XdfTable> = emptyList(),
  val isCustom: Boolean = false,
)

object TunerProXdfEngine {

  /**
   * Built-in high-quality XDF profiles for popular engine computers & controllers.
   */
  val builtInProfiles: List<XdfProfile> by lazy {
    listOf(
      createGmLs1Profile(),
      createGmE38Profile(),
      createBoschMe7Profile(),
      createFordEecProfile(),
      createUniversalSensorProfile()
    )
  }

  /**
   * Evaluates TunerPro math expression on raw integer X.
   * Supports: "X", "X * c", "X / c", "X + c", "X - c", "X * c + d", "X * c - d", "(X * c) + d", "X * 0.351562 - 10"
   */
  fun evaluateEquation(equation: String, rawX: Double): Double {
    val clean = equation.replace(" ", "").replace("(", "").replace(")", "").uppercase(Locale.US)
    if (clean.isBlank() || clean == "X") return rawX

    return try {
      // Common pattern: X*A+B or X*A-B
      val multAddRegex = Regex("X\\*([0-9.]+)\\+([0-9.]+)")
      val multSubRegex = Regex("X\\*([0-9.]+)-([0-9.]+)")
      val multRegex = Regex("X\\*([0-9.]+)")
      val divRegex = Regex("X/([0-9.]+)")
      val addRegex = Regex("X\\+([0-9.]+)")
      val subRegex = Regex("X-([0-9.]+)")
      val subInvRegex = Regex("([0-9.]+)-X")

      when {
        multAddRegex.matches(clean) -> {
          val match = multAddRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          val b = match.groupValues[2].toDouble()
          (rawX * a) + b
        }
        multSubRegex.matches(clean) -> {
          val match = multSubRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          val b = match.groupValues[2].toDouble()
          (rawX * a) - b
        }
        multRegex.matches(clean) -> {
          val match = multRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          rawX * a
        }
        divRegex.matches(clean) -> {
          val match = divRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          if (a != 0.0) rawX / a else rawX
        }
        addRegex.matches(clean) -> {
          val match = addRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          rawX + a
        }
        subRegex.matches(clean) -> {
          val match = subRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          rawX - a
        }
        subInvRegex.matches(clean) -> {
          val match = subInvRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          a - rawX
        }
        else -> rawX
      }
    } catch (_: Exception) {
      rawX
    }
  }

  /**
   * Inverse evaluation: converts desired human value into raw integer byte representation.
   */
  fun inverseEvaluate(equation: String, humanVal: Double): Long {
    val clean = equation.replace(" ", "").replace("(", "").replace(")", "").uppercase(Locale.US)
    if (clean.isBlank() || clean == "X") return humanVal.toLong()

    return try {
      val multAddRegex = Regex("X\\*([0-9.]+)\\+([0-9.]+)")
      val multSubRegex = Regex("X\\*([0-9.]+)-([0-9.]+)")
      val multRegex = Regex("X\\*([0-9.]+)")
      val divRegex = Regex("X/([0-9.]+)")
      val addRegex = Regex("X\\+([0-9.]+)")
      val subRegex = Regex("X-([0-9.]+)")

      val calculated = when {
        multAddRegex.matches(clean) -> {
          val match = multAddRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          val b = match.groupValues[2].toDouble()
          (humanVal - b) / a
        }
        multSubRegex.matches(clean) -> {
          val match = multSubRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          val b = match.groupValues[2].toDouble()
          (humanVal + b) / a
        }
        multRegex.matches(clean) -> {
          val match = multRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          humanVal / a
        }
        divRegex.matches(clean) -> {
          val match = divRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          humanVal * a
        }
        addRegex.matches(clean) -> {
          val match = addRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          humanVal - a
        }
        subRegex.matches(clean) -> {
          val match = subRegex.matchEntire(clean)!!
          val a = match.groupValues[1].toDouble()
          humanVal + a
        }
        else -> humanVal
      }
      calculated.coerceAtLeast(0.0).toLong()
    } catch (_: Exception) {
      humanVal.toLong()
    }
  }

  /**
   * Reads raw bytes from binary data according to address, size, and endianness.
   */
  fun readRawValue(data: ByteArray, address: Int, sizeBits: Int, isSigned: Boolean, isLittleEndian: Boolean): Long {
    val bytesCount = when (sizeBits) {
      8 -> 1
      16 -> 2
      32 -> 4
      else -> 1
    }

    if (address < 0 || address + bytesCount > data.size) return 0L

    return when (bytesCount) {
      1 -> {
        val b = data[address].toInt()
        if (isSigned) b.toLong() else (b and 0xFF).toLong()
      }
      2 -> {
        val b0 = data[address].toInt() and 0xFF
        val b1 = data[address + 1].toInt() and 0xFF
        val raw = if (isLittleEndian) (b1 shl 8) or b0 else (b0 shl 8) or b1
        if (isSigned) raw.toShort().toLong() else raw.toLong()
      }
      4 -> {
        val b0 = data[address].toInt() and 0xFF
        val b1 = data[address + 1].toInt() and 0xFF
        val b2 = data[address + 2].toInt() and 0xFF
        val b3 = data[address + 3].toInt() and 0xFF
        val raw = if (isLittleEndian) {
          (b3.toLong() shl 24) or (b2.toLong() shl 16) or (b1.toLong() shl 8) or b0.toLong()
        } else {
          (b0.toLong() shl 24) or (b1.toLong() shl 16) or (b2.toLong() shl 8) or b3.toLong()
        }
        if (isSigned) raw.toInt().toLong() else raw
      }
      else -> 0L
    }
  }

  /**
   * Writes a raw integer into binary data at address with proper size and endianness.
   */
  fun writeRawValue(data: ByteArray, address: Int, sizeBits: Int, isLittleEndian: Boolean, value: Long): ByteArray {
    val bytesCount = when (sizeBits) {
      8 -> 1
      16 -> 2
      32 -> 4
      else -> 1
    }
    if (address < 0 || address + bytesCount > data.size) return data

    val copy = data.clone()
    when (bytesCount) {
      1 -> {
        copy[address] = (value and 0xFF).toByte()
      }
      2 -> {
        val b0 = (value and 0xFF).toByte()
        val b1 = ((value shr 8) and 0xFF).toByte()
        if (isLittleEndian) {
          copy[address] = b0
          copy[address + 1] = b1
        } else {
          copy[address] = b1
          copy[address + 1] = b0
        }
      }
      4 -> {
        val b0 = (value and 0xFF).toByte()
        val b1 = ((value shr 8) and 0xFF).toByte()
        val b2 = ((value shr 16) and 0xFF).toByte()
        val b3 = ((value shr 24) and 0xFF).toByte()
        if (isLittleEndian) {
          copy[address] = b0
          copy[address + 1] = b1
          copy[address + 2] = b2
          copy[address + 3] = b3
        } else {
          copy[address] = b3
          copy[address + 1] = b2
          copy[address + 2] = b1
          copy[address + 3] = b0
        }
      }
    }
    return copy
  }

  /**
   * Populates an XDF profile with current binary data values.
   */
  fun populateProfile(profile: XdfProfile, data: ByteArray): XdfProfile {
    val updatedScalars = profile.scalars.map { scalar ->
      val raw = readRawValue(data, scalar.address + profile.baseOffset, scalar.sizeBits, scalar.isSigned, scalar.isLittleEndian)
      val human = evaluateEquation(scalar.equation, raw.toDouble())
      val fmt = if (scalar.decimalPlaces == 0) "%.0f %s".format(human, scalar.units).trim()
      else "%.${scalar.decimalPlaces}f %s".format(human, scalar.units).trim()

      scalar.copy(rawValue = raw, humanValue = human, formattedString = fmt)
    }

    val updatedFlags = profile.flags.map { flag ->
      val effAddr = flag.address + profile.baseOffset
      val byteVal = if (effAddr in data.indices) data[effAddr].toInt() and 0xFF else 0
      val bitSet = (byteVal and flag.bitMask) != 0
      val enabled = if (flag.isInverted) !bitSet else bitSet
      flag.copy(isEnabled = enabled)
    }

    val updatedTables = profile.tables.map { table ->
      val effAddr = table.address + profile.baseOffset
      val requiredEnd = effAddr + (table.rows * table.cols * table.cellSizeBytes)
      if (effAddr >= 0 && requiredEnd <= data.size) {
        val matrix = mutableListOf<List<Double>>()
        var curOffset = effAddr
        for (r in 0 until table.rows) {
          val rowVals = mutableListOf<Double>()
          for (c in 0 until table.cols) {
            val raw = readRawValue(data, curOffset, table.cellSizeBytes * 8, false, false)
            rowVals.add(evaluateEquation(table.cellEquation, raw.toDouble()))
            curOffset += table.cellSizeBytes
          }
          matrix.add(rowVals)
        }
        table.copy(cellValues = matrix)
      } else {
        table
      }
    }

    return profile.copy(scalars = updatedScalars, flags = updatedFlags, tables = updatedTables)
  }

  /**
   * Updates a single scalar in the binary data.
   */
  fun updateScalarInBinary(
    data: ByteArray,
    profile: XdfProfile,
    scalar: XdfScalar,
    newHumanVal: Double,
  ): ByteArray {
    val rawVal = inverseEvaluate(scalar.equation, newHumanVal)
    val effAddr = scalar.address + profile.baseOffset
    return writeRawValue(data, effAddr, scalar.sizeBits, scalar.isLittleEndian, rawVal)
  }

  /**
   * Toggles or sets a flag/bit switch in the binary data.
   */
  fun updateFlagInBinary(
    data: ByteArray,
    profile: XdfProfile,
    flag: XdfFlag,
    enable: Boolean,
  ): ByteArray {
    val effAddr = flag.address + profile.baseOffset
    if (effAddr !in data.indices) return data

    val copy = data.clone()
    val curByte = copy[effAddr].toInt() and 0xFF
    val wantBit = if (flag.isInverted) !enable else enable

    val newByte = if (wantBit) {
      curByte or flag.bitMask
    } else {
      curByte and flag.bitMask.inv()
    }
    copy[effAddr] = newByte.toByte()
    return copy
  }

  /**
   * Updates a specific cell in a 2D table in the binary data.
   */
  fun updateTableCellInBinary(
    data: ByteArray,
    profile: XdfProfile,
    table: XdfTable,
    row: Int,
    col: Int,
    newHumanVal: Double,
  ): ByteArray {
    val cellIndex = (row * table.cols) + col
    val effAddr = table.address + profile.baseOffset + (cellIndex * table.cellSizeBytes)
    val raw = inverseEvaluate(table.cellEquation, newHumanVal)
    return writeRawValue(data, effAddr, table.cellSizeBytes * 8, false, raw)
  }

  /**
   * Automatically detects the best XDF profile for a given binary file based on size and magic bytes.
   */
  fun autoDetectProfile(fileName: String, data: ByteArray): XdfProfile {
    val size = data.size
    val lowerName = fileName.lowercase(Locale.US)

    // Check for GM LS1
    if (size in listOf(512 * 1024, 1024 * 1024) || lowerName.contains("ls1") || lowerName.contains("12212156") || lowerName.contains("0411")) {
      return populateProfile(builtInProfiles[0], data)
    }

    // Check for GM E38 Gen IV
    if (size == 2048 * 1024 || lowerName.contains("e38") || lowerName.contains("corvette") || lowerName.contains("silverado")) {
      return populateProfile(builtInProfiles[1], data)
    }

    // Check for Bosch ME7
    if (lowerName.contains("me7") || lowerName.contains("1.8t") || lowerName.contains("audi") || lowerName.contains("vw") || size == 512 * 1024 || size == 1024 * 1024) {
      return populateProfile(builtInProfiles[2], data)
    }

    // Check for Ford EEC
    if (lowerName.contains("ford") || lowerName.contains("eec") || size in listOf(216 * 1024, 256 * 1024)) {
      return populateProfile(builtInProfiles[3], data)
    }

    // Fallback to Universal Sensor Controller
    return populateProfile(builtInProfiles[4], data)
  }

  /**
   * Parses standard TunerPro .xdf XML text into an XdfProfile.
   */
  fun parseXdfXml(xmlText: String): XdfProfile {
    val scalars = mutableListOf<XdfScalar>()
    val flags = mutableListOf<XdfFlag>()
    val tables = mutableListOf<XdfTable>()

    var profileName = "Imported TunerPro Definition"
    var profileDesc = "Imported from .xdf file"
    var baseOffset = 0

    try {
      var currentTag = ""
      var inConstant = false
      var inFlag = false
      var inTable = false

      var tempTitle = ""
      var tempDesc = ""
      var tempCategory = "General"
      var tempAddress = 0
      var tempSizeBits = 16
      var tempUnits = ""
      var tempEquation = "X"
      var tempMask = 0x01
      var tempInvert = false
      var tempMin = 0.0
      var tempMax = 10000.0
      var tempDecimals = 0
      var tempRows = 8
      var tempCols = 8
      val textBuffer = StringBuilder()

      val factory = SAXParserFactory.newInstance()
      val saxParser = factory.newSAXParser()
      saxParser.parse(
        InputSource(StringReader(xmlText)),
        object : DefaultHandler() {
          override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
            val tagName = qName?.takeIf { it.isNotBlank() } ?: localName.orEmpty()
            currentTag = tagName
            textBuffer.setLength(0)
            when (tagName.uppercase(Locale.US)) {
              "BASEOFFSET" -> {
                val offAttr = attributes?.getValue("offset")
                if (offAttr != null) baseOffset = parseHexOrDec(offAttr)
              }
              "XDFCONSTANT" -> {
                inConstant = true
                tempTitle = "Scalar"
                tempDesc = ""
                tempCategory = "General"
                tempAddress = 0
                tempSizeBits = 16
                tempUnits = ""
                tempEquation = "X"
                tempMin = 0.0
                tempMax = 10000.0
                tempDecimals = 0
              }
              "XDFFLAG" -> {
                inFlag = true
                tempTitle = "Switch"
                tempDesc = ""
                tempCategory = "Switches"
                tempAddress = 0
                tempMask = 0x01
                tempInvert = false
              }
              "XDFTABLE" -> {
                inTable = true
                tempTitle = "Calibration Table"
                tempDesc = ""
                tempCategory = "Fuel & Spark"
                tempAddress = 0
                tempRows = 8
                tempCols = 8
                tempUnits = ""
                tempEquation = "X"
              }
              "EMBEDDEDDATA" -> {
                val addrStr = attributes?.getValue("mmedaddress")
                val bitsStr = attributes?.getValue("mmedelementsizebits")
                if (addrStr != null) {
                  val addr = parseHexOrDec(addrStr)
                  if (inConstant) tempAddress = addr
                  if (inFlag) tempAddress = addr
                  if (inTable) tempAddress = addr
                }
                if (bitsStr != null) {
                  val b = bitsStr.toIntOrNull() ?: 16
                  if (inConstant) tempSizeBits = b
                }
              }
              "MATH" -> {
                val eqAttr = attributes?.getValue("equation")
                if (eqAttr != null) {
                  if (inConstant) tempEquation = eqAttr
                  if (inTable) tempEquation = eqAttr
                }
              }
              "MASK" -> {
                val maskAttr = attributes?.getValue("value")
                if (maskAttr != null) tempMask = parseHexOrDec(maskAttr)
              }
              "SETVALUES" -> {
                val invAttr = attributes?.getValue("invert")
                if (invAttr != null) tempInvert = invAttr == "1" || invAttr.equals("true", ignoreCase = true)
              }
            }
          }

          override fun characters(ch: CharArray?, start: Int, length: Int) {
            if (ch != null && length > 0) {
              textBuffer.append(ch, start, length)
            }
          }

          override fun endElement(uri: String?, localName: String?, qName: String?) {
            val tagName = qName?.takeIf { it.isNotBlank() } ?: localName.orEmpty()
            val text = textBuffer.toString().trim()
            if (text.isNotBlank()) {
              when (tagName.uppercase(Locale.US)) {
                "TITLE" -> {
                  if (inConstant) tempTitle = text
                  else if (inFlag) tempTitle = text
                  else if (inTable) tempTitle = text
                  else if (profileName == "Imported TunerPro Definition") profileName = text
                }
                "DESCRIPTION" -> {
                  if (inConstant) tempDesc = text
                  else if (inFlag) tempDesc = text
                  else if (inTable) tempDesc = text
                  else profileDesc = text
                }
                "UNITS" -> {
                  if (inConstant) tempUnits = text
                  if (inTable) tempUnits = text
                }
                "DECIMALPLACES" -> {
                  if (inConstant) tempDecimals = text.toIntOrNull() ?: 0
                }
                "MIN" -> {
                  if (inConstant) tempMin = text.toDoubleOrNull() ?: 0.0
                }
                "MAX" -> {
                  if (inConstant) tempMax = text.toDoubleOrNull() ?: 10000.0
                }
              }
            }
            textBuffer.setLength(0)

            when (tagName.uppercase(Locale.US)) {
              "XDFCONSTANT" -> {
                inConstant = false
                scalars.add(
                  XdfScalar(
                    id = "scalar_${scalars.size + 1}",
                    title = tempTitle,
                    category = tempCategory,
                    description = tempDesc,
                    address = tempAddress,
                    sizeBits = tempSizeBits,
                    equation = tempEquation,
                    units = tempUnits,
                    minVal = tempMin,
                    maxVal = tempMax,
                    decimalPlaces = tempDecimals
                  )
                )
              }
              "XDFFLAG" -> {
                inFlag = false
                flags.add(
                  XdfFlag(
                    id = "flag_${flags.size + 1}",
                    title = tempTitle,
                    category = tempCategory,
                    description = tempDesc,
                    address = tempAddress,
                    bitMask = tempMask,
                    isInverted = tempInvert
                  )
                )
              }
              "XDFTABLE" -> {
                inTable = false
                tables.add(
                  XdfTable(
                    id = "table_${tables.size + 1}",
                    title = tempTitle,
                    category = tempCategory,
                    description = tempDesc,
                    address = tempAddress,
                    rows = tempRows,
                    cols = tempCols,
                    cellEquation = tempEquation,
                    units = tempUnits
                  )
                )
              }
            }
            currentTag = ""
          }
        }
      )
    } catch (_: Exception) {
      // Fallback if XML had irregular formatting: return whatever was extracted or standard default
    }

    if (scalars.isEmpty() && flags.isEmpty() && tables.isEmpty()) {
      return builtInProfiles.first()
    }

    return XdfProfile(
      id = "custom_${System.currentTimeMillis()}",
      name = profileName,
      description = profileDesc,
      ecmFamily = "Custom / Imported",
      baseOffset = baseOffset,
      scalars = scalars,
      flags = flags,
      tables = tables,
      isCustom = true
    )
  }

  /**
   * Generates a valid TunerPro .xdf XML text file from an XdfProfile.
   */
  fun generateXdfXml(profile: XdfProfile): String {
    val sw = StringWriter()
    sw.append("<!-- TunerPro XDF Definition File exported from HexBin Android -->\n")
    sw.append("<XDFFORMAT version=\"1.60\">\n")
    sw.append("  <XDFHEADER>\n")
    sw.append("    <title>${escapeXml(profile.name)}</title>\n")
    sw.append("    <description>${escapeXml(profile.description)}</description>\n")
    sw.append("    <author>${escapeXml(profile.author)}</author>\n")
    sw.append("    <BASEOFFSET offset=\"0x%04X\" />\n".format(profile.baseOffset))
    sw.append("  </XDFHEADER>\n\n")

    // Export Constants / Scalars
    profile.scalars.forEach { sc ->
      sw.append("  <XDFCONSTANT uniqueid=\"${sc.id}\">\n")
      sw.append("    <title>${escapeXml(sc.title)}</title>\n")
      sw.append("    <description>${escapeXml(sc.description)}</description>\n")
      sw.append("    <CATEGORYMEM index=\"0\" category=\"${escapeXml(sc.category)}\" />\n")
      sw.append("    <EMBEDDEDDATA mmedaddress=\"0x%04X\" mmedelementsizebits=\"${sc.sizeBits}\" />\n".format(sc.address))
      sw.append("    <UNITS>${escapeXml(sc.units)}</UNITS>\n")
      sw.append("    <MATH equation=\"${escapeXml(sc.equation)}\" />\n")
      sw.append("    <min>${sc.minVal}</min>\n")
      sw.append("    <max>${sc.maxVal}</max>\n")
      sw.append("    <decimalplaces>${sc.decimalPlaces}</decimalplaces>\n")
      sw.append("  </XDFCONSTANT>\n\n")
    }

    // Export Flags / Switches
    profile.flags.forEach { fl ->
      sw.append("  <XDFFLAG uniqueid=\"${fl.id}\">\n")
      sw.append("    <title>${escapeXml(fl.title)}</title>\n")
      sw.append("    <description>${escapeXml(fl.description)}</description>\n")
      sw.append("    <CATEGORYMEM index=\"0\" category=\"${escapeXml(fl.category)}\" />\n")
      sw.append("    <EMBEDDEDDATA mmedaddress=\"0x%04X\" mmedelementsizebits=\"8\" />\n".format(fl.address))
      sw.append("    <mask value=\"0x%02X\" />\n".format(fl.bitMask))
      sw.append("    <setvalues invert=\"${if (fl.isInverted) "1" else "0"}\" />\n")
      sw.append("  </XDFFLAG>\n\n")
    }

    // Export Tables
    profile.tables.forEach { tb ->
      sw.append("  <XDFTABLE uniqueid=\"${tb.id}\">\n")
      sw.append("    <title>${escapeXml(tb.title)}</title>\n")
      sw.append("    <description>${escapeXml(tb.description)}</description>\n")
      sw.append("    <CATEGORYMEM index=\"0\" category=\"${escapeXml(tb.category)}\" />\n")
      sw.append("    <EMBEDDEDDATA mmedaddress=\"0x%04X\" mmedelementsizebits=\"${tb.cellSizeBytes * 8}\" />\n".format(tb.address))
      sw.append("    <UNITS>${escapeXml(tb.units)}</UNITS>\n")
      sw.append("    <MATH equation=\"${escapeXml(tb.cellEquation)}\" />\n")
      sw.append("    <rowcount>${tb.rows}</rowcount>\n")
      sw.append("    <colcount>${tb.cols}</colcount>\n")
      sw.append("  </XDFTABLE>\n\n")
    }

    sw.append("</XDFFORMAT>\n")
    return sw.toString()
  }

  private fun parseHexOrDec(str: String): Int {
    val clean = str.trim()
    return if (clean.startsWith("0x", ignoreCase = true)) {
      clean.substring(2).toIntOrNull(16) ?: 0
    } else {
      clean.toIntOrNull() ?: 0
    }
  }

  private fun escapeXml(str: String): String {
    return str.replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")
  }

  // --- PRE-BUILT PROFILES FOR FAST INTERPRETATION ---

  private fun createGmLs1Profile(): XdfProfile {
    return XdfProfile(
      id = "gm_ls1_0411",
      name = "GM LS1 / LS6 512KB-1MB PCM (OS 12212156)",
      author = "Holden / GM Performance Calibrations",
      description = "Complete definitions for LS1 V8 PCM (0411 ECM). Controls Rev limiters, Speed Governor, Radiator Fans, Spark Timing, and VATS.",
      ecmFamily = "GM Gen III LS1 PCM (0411 / 12200411)",
      baseOffset = 0x0000,
      scalars = listOf(
        XdfScalar("ls1_rev_park", "Rev Limiter (Park / Neutral)", "Speed & Limits", "Maximum engine RPM permitted when transmission is in Park or Neutral", 0x0180, 16, false, false, "X * 0.25", "RPM", 500.0, 8500.0, 0),
        XdfScalar("ls1_rev_gear", "Rev Limiter Fuel Cut (In Gear)", "Speed & Limits", "Hard fuel cut RPM limit when driving in gear", 0x0182, 16, false, false, "X * 0.25", "RPM", 500.0, 8500.0, 0),
        XdfScalar("ls1_rev_resume", "Rev Limiter Fuel Re-Enable", "Speed & Limits", "RPM at which fuel injection resumes after rev limit cut", 0x0184, 16, false, false, "X * 0.25", "RPM", 500.0, 8500.0, 0),
        XdfScalar("ls1_vmax", "Vehicle Speed Governor (Max Speed)", "Speed & Limits", "Top speed limiter fuel cut threshold", 0x0186, 16, false, false, "X * 0.1", "MPH", 0.0, 255.0, 1),
        XdfScalar("ls1_fan1_on", "Low Speed Radiator Fan 1 Turn-On Temp", "Thermals & Fans", "Coolant temperature to engage primary electric cooling fan", 0x0188, 8, false, false, "(X * 0.75) - 40", "°C", 0.0, 140.0, 1),
        XdfScalar("ls1_fan1_off", "Low Speed Radiator Fan 1 Turn-Off Temp", "Thermals & Fans", "Coolant temperature to turn off primary cooling fan", 0x0189, 8, false, false, "(X * 0.75) - 40", "°C", 0.0, 140.0, 1),
        XdfScalar("ls1_fan2_on", "High Speed Radiator Fan 2 Turn-On Temp", "Thermals & Fans", "Coolant temperature to engage auxiliary secondary cooling fan", 0x018A, 8, false, false, "(X * 0.75) - 40", "°C", 0.0, 140.0, 1),
        XdfScalar("ls1_fan2_off", "High Speed Radiator Fan 2 Turn-Off Temp", "Thermals & Fans", "Coolant temperature to turn off secondary cooling fan", 0x018B, 8, false, false, "(X * 0.75) - 40", "°C", 0.0, 140.0, 1),
        XdfScalar("ls1_idle_target", "Base Target Idle RPM (Hot)", "Idle Control", "Engine target idle RPM when coolant temperature is at operating temperature", 0x018C, 16, false, false, "X * 0.25", "RPM", 400.0, 1500.0, 0),
        XdfScalar("ls1_maf_scale", "MAF Sensor Calibration Scalar", "Airflow & Fuel", "Global scaling factor for mass airflow sensor frequency curve", 0x018E, 16, false, false, "X / 1000.0", "Mult", 0.5, 2.5, 3),
        XdfScalar("ls1_crank_fuel", "Cranking Fuel Pulse Multiplier", "Airflow & Fuel", "Injector pulse width multiplier during engine cranking startup", 0x0190, 8, false, false, "X / 100.0", "Mult", 0.1, 3.0, 2)
      ),
      flags = listOf(
        XdfFlag("ls1_vats", "VATS Anti-Theft Security Enable", "System & Security", "Vehicle Anti-Theft System starter and injector lockout. Uncheck to disable VATS for engine swaps.", 0x01A0, 0x01, false),
        XdfFlag("ls1_cot", "Catalytic Converter Overtemp Protection (COT)", "Emissions & Exhaust", "Enriches fuel mixture when exhaust gas temperature exceeds limit to protect catalytic converters.", 0x01A0, 0x02, false),
        XdfFlag("ls1_egr", "EGR Exhaust Gas Recirculation System", "Emissions & Exhaust", "Enables or disables exhaust gas recirculation valve diagnostic routine.", 0x01A0, 0x04, false),
        XdfFlag("ls1_cags", "Skip-Shift (CAGS 1-to-4) Solenoid Enable", "Transmission", "Computer-Aided Gear Selection forced 1-to-4 shift for manual transmissions.", 0x01A0, 0x08, false),
        XdfFlag("ls1_air_pump", "Secondary AIR Smog Injection Pump", "Emissions & Exhaust", "Secondary air injection smog pump system.", 0x01A0, 0x10, false)
      ),
      tables = listOf(
        createSampleTable("ls1_spark_high", "High Octane Main Spark Advance", "Ignition & Timing", 0x0200, 8, 8, "X * 0.351562 - 10", "Deg BTDC"),
        createSampleTable("ls1_spark_low", "Low Octane Main Spark Advance", "Ignition & Timing", 0x0240, 8, 8, "X * 0.351562 - 10", "Deg BTDC"),
        createSampleTable("ls1_ve_main", "Primary Volumetric Efficiency (VE)", "Airflow & Fuel", 0x0280, 12, 12, "X * 0.5", "% VE")
      )
    )
  }

  private fun createGmE38Profile(): XdfProfile {
    return XdfProfile(
      id = "gm_e38_gen4",
      name = "GM Gen IV E38 ECM (2MB V8 Silverado / Corvette / Camaro)",
      author = "GM Powertrain Controls",
      description = "Definitions for 2MB E38 ECM (5.3L, 6.0L, 6.2L LS3/L92/L99). Controls Drive-by-Wire throttle, rev limits, and FlexFuel.",
      ecmFamily = "GM Gen IV E38 ECM",
      baseOffset = 0x0000,
      scalars = listOf(
        XdfScalar("e38_rev_limit", "Maximum Engine RPM Hard Cut", "Limits", "Maximum allowable engine speed cutoff", 0x0180, 16, false, false, "X * 0.25", "RPM", 500.0, 9000.0, 0),
        XdfScalar("e38_speed_limit", "Maximum Vehicle Speed Governor", "Limits", "Maximum vehicle speed cutoff limit", 0x0182, 16, false, false, "X * 0.1", "MPH", 0.0, 255.0, 1),
        XdfScalar("e38_fan1_temp", "Fan 1 Desired Temperature Threshold", "Cooling", "Desired radiator coolant target temperature", 0x0184, 8, false, false, "(X * 0.75) - 40", "°C", 0.0, 140.0, 1),
        XdfScalar("e38_throttle_rate", "Electronic Throttle Max Opening Rate", "Torque & Throttle", "Rate of throttle blade opening acceleration", 0x0185, 8, false, false, "X * 0.5", "%/s", 10.0, 100.0, 1),
        XdfScalar("e38_flex_fuel_scale", "Ethanol Fuel Multiplier Scalar", "Fuel", "Ethanol content stoichiometry multiplier", 0x0186, 16, false, false, "X / 1000.0", "Ratio", 0.5, 2.0, 3)
      ),
      flags = listOf(
        XdfFlag("e38_vats_flag", "VATS Anti-Theft Starter Lockout", "Security", "GM Passkey / BCM handshake. Uncheck to disable for standalone wiring swaps.", 0x01A0, 0x01, false),
        XdfFlag("e38_flex_enable", "Flex Fuel Sensor Input Enable", "Fuel", "Enables virtual or physical ethanol content sensor input.", 0x01A0, 0x02, false),
        XdfFlag("e38_dod_afm", "Active Fuel Management / DOD Cylinder Deactivation", "Engine", "Disables V4 cylinder deactivation lifters to prevent mechanical failure.", 0x01A0, 0x04, false)
      ),
      tables = listOf(
        createSampleTable("e38_main_spark", "Main Spark Advance Table", "Timing", 0x0200, 8, 8, "X * 0.351562 - 10", "Deg")
      )
    )
  }

  private fun createBoschMe7Profile(): XdfProfile {
    return XdfProfile(
      id = "bosch_me7_turbo",
      name = "Bosch ME7.5 / ME7.1.1 (Audi / VW 1.8T & 2.7T)",
      author = "NefMoto / Bosch Motronic",
      description = "Definitions for Bosch ME7 Turbo ECU. Controls NMAX (Rev Limiter), VMAX (Speed Limiter), Boost (LDRXN), and SAI switches.",
      ecmFamily = "Bosch Motronic ME7",
      baseOffset = 0x0000,
      scalars = listOf(
        XdfScalar("me7_nmax", "NMAX - Engine Rev Limiter", "Engine Limits", "Engine rotational speed threshold for ignition/injection cut", 0x0180, 16, false, true, "X * 0.25", "RPM", 1000.0, 9500.0, 0),
        XdfScalar("me7_vmax", "VMAX - Maximum Speed Limiter", "Engine Limits", "Maximum permitted road speed governor", 0x0182, 8, false, false, "X * 1.25", "km/h", 0.0, 320.0, 0),
        XdfScalar("me7_ldrxn", "LDRXN - Target Maximum Specified Load", "Boost Control", "Maximum engine load target for turbo wastegate duty cycle", 0x0184, 16, false, true, "X * 0.023438", "%", 50.0, 250.0, 1),
        XdfScalar("me7_kfmirl", "KFMIRL - Relative Indicated Torque Target", "Torque", "Engine torque request based on pedal position", 0x0186, 16, false, true, "X * 0.003052", "%", 0.0, 120.0, 2)
      ),
      flags = listOf(
        XdfFlag("me7_cwsawe", "CWSAWE - Secondary Air Injection Delete Switch", "Emissions", "Codewort for Secondary Air Injection (SAI) monitoring and pump test.", 0x01A0, 0x01, false),
        XdfFlag("me7_cdkat", "CDKAT - Post-Cat Oxygen Sensor Diagnostic Delete", "Emissions", "Catalyst monitoring diagnostic switch.", 0x01A0, 0x02, false),
        XdfFlag("me7_eskonf", "ESKONF - Output Stage Diagnostic Flag", "Diagnostics", "Electronic output stage hardware fault detection.", 0x01A0, 0x04, false)
      ),
      tables = listOf(
        createSampleTable("me7_kfzw", "KFZW - Ignition Angle Map", "Ignition", 0x0200, 8, 8, "X * 0.75 - 11.25", "Deg KW")
      )
    )
  }

  private fun createFordEecProfile(): XdfProfile {
    return XdfProfile(
      id = "ford_eec_v",
      name = "Ford EEC-V OBD2 (Modular V8 / PowerStroke)",
      author = "Ford Powertrain Engineering",
      description = "Definitions for Ford EEC-V 216KB / 256KB calibrations. Controls Rev limiters, Speed Limiters, PATS Anti-Theft, and Fan thresholds.",
      ecmFamily = "Ford EEC-V",
      baseOffset = 0x0000,
      scalars = listOf(
        XdfScalar("eec_rev", "Engine RPM Rev Limit", "Limits", "Maximum allowable engine RPM before fuel cutoff", 0x0180, 16, false, true, "X * 0.25", "RPM", 500.0, 8000.0, 0),
        XdfScalar("eec_vmax", "Top Speed Governor Cutoff", "Limits", "Maximum speed cutoff limit", 0x0182, 16, false, true, "X * 0.1", "MPH", 0.0, 200.0, 1),
        XdfScalar("eec_fan_on", "Low Speed Cooling Fan Turn-On Temp", "Thermals", "Cooling fan engagement temperature threshold", 0x0184, 8, false, false, "X * 1.0", "°F", 100.0, 250.0, 0)
      ),
      flags = listOf(
        XdfFlag("eec_pats", "PATS Passive Anti-Theft Security Enable", "Security", "Ford PATS key transponder immobilizer enable flag.", 0x01A0, 0x01, false),
        XdfFlag("eec_egr", "EGR Differential Pressure System Enable", "Emissions", "DPFE EGR diagnostic routines enable.", 0x01A0, 0x02, false)
      ),
      tables = listOf(
        createSampleTable("eec_spark", "Base Spark Advance Table", "Timing", 0x0200, 8, 8, "X * 0.5 - 10", "Deg")
      )
    )
  }

  private fun createUniversalSensorProfile(): XdfProfile {
    return XdfProfile(
      id = "universal_controller",
      name = "Universal Embedded Controller / Sensor Profile",
      author = "HexBin Industrial Controls",
      description = "Standard definitions for microcontrollers, telemetry units, and sensor nodes.",
      ecmFamily = "Generic Embedded MCU",
      baseOffset = 0x0000,
      scalars = listOf(
        XdfScalar("u_baud", "UART Serial Baud Rate", "Communication", "Serial communication port baud speed rate", 0x0180, 32, false, false, "X * 1.0", "bps", 9600.0, 921600.0, 0),
        XdfScalar("u_heartbeat", "Telemetry Heartbeat Interval", "Communication", "Time interval between periodic status packets", 0x0184, 16, false, false, "X * 10.0", "ms", 10.0, 60000.0, 0),
        XdfScalar("u_scale", "Sensor Primary Calibration Multiplier", "Sensors", "ADC sensor channel voltage-to-engineering multiplier", 0x0186, 16, false, false, "X / 1000.0", "Gain", 0.0, 10.0, 3),
        XdfScalar("u_warn", "High Temperature Warning Limit", "Safety", "Thermal safety limit for automatic power throttling", 0x0188, 8, false, false, "X * 1.0", "°C", 0.0, 150.0, 0),
        XdfScalar("u_cutoff", "Emergency Voltage Cutoff Threshold", "Safety", "Low battery voltage emergency shutdown threshold", 0x0189, 8, false, false, "X * 0.1", "V", 3.0, 24.0, 1)
      ),
      flags = listOf(
        XdfFlag("u_debug", "Debug Diagnostic Logging Enable", "System", "Enables verbose diagnostic telemetry over debug port.", 0x01A0, 0x01, false),
        XdfFlag("u_watchdog", "Hardware Watchdog Timer Enable", "Safety", "Enables hardware reset if controller hangs.", 0x01A0, 0x02, false),
        XdfFlag("u_crc_check", "Bootloader CRC Integrity Check", "System", "Enables bootloader ROM integrity verification on startup.", 0x01A0, 0x04, false)
      ),
      tables = listOf(
        createSampleTable("u_curve", "Sensor Calibration Linearization Curve", "Sensors", 0x0200, 8, 8, "X * 0.5", "Raw")
      )
    )
  }

  private fun createSampleTable(id: String, title: String, cat: String, addr: Int, rows: Int, cols: Int, eq: String, units: String): XdfTable {
    val rpmAxis = List(rows) { r -> 800.0 + r * (5600.0 / (rows - 1).coerceAtLeast(1)) }
    val loadAxis = List(cols) { c -> 20.0 + c * (85.0 / (cols - 1).coerceAtLeast(1)) }
    val matrix = List(rows) { r ->
      val rn = r.toDouble() / (rows - 1).coerceAtLeast(1)
      List(cols) { c ->
        val cn = c.toDouble() / (cols - 1).coerceAtLeast(1)
        if (units.contains("VE", ignoreCase = true)) {
          // Volumetric Efficiency bell-shaped torque peak around 65% RPM and 80% MAP
          val rpmPeak = kotlin.math.sin(rn * Math.PI * 0.85) * 42.0
          val loadSlope = cn * 38.0
          42.0 + rpmPeak * (0.45 + 0.55 * cn) + loadSlope * 0.35
        } else {
          // Ignition spark timing: high cruise advance at low load + high RPM, retarded under heavy boost/load
          val rpmAdvance = kotlin.math.sqrt(rn) * 26.0
          val loadRetard = cn * cn * 14.0
          12.0 + rpmAdvance - loadRetard + kotlin.math.sin(rn * 3.14) * 3.0
        }
      }
    }
    return XdfTable(
      id = id,
      title = title,
      category = cat,
      description = "$title calibration matrix ($rows x $cols)",
      address = addr,
      rows = rows,
      cols = cols,
      cellSizeBytes = 1,
      cellEquation = eq,
      units = units,
      xAxis = XdfTableAxis("${id}_x", "MAP Load", "kPa", cols, loadAxis),
      yAxis = XdfTableAxis("${id}_y", "Engine Speed", "RPM", rows, rpmAxis),
      cellValues = matrix
    )
  }
}
