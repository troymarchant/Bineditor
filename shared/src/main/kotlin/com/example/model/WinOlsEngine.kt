package com.example.model

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.abs

object WinOlsEngine {

  fun detectEcuFamily(data: ByteArray, fileName: String = ""): EcuFamily {
    if (data.isEmpty()) return EcuFamily.GENERIC
    val headerSampleSize = minOf(data.size, 4096)
    val ascii = buildString(headerSampleSize) {
      for (i in 0 until headerSampleSize) {
        val c = data[i].toInt() and 0xFF
        append(if (c in 0x20..0x7E) c.toChar() else ' ')
      }
    }
    val combined = (ascii + " " + fileName).uppercase(Locale.US)
    return when {
      combined.contains("EDC16") -> EcuFamily.BOSCH_EDC16
      combined.contains("EDC15") -> EcuFamily.BOSCH_EDC15
      combined.contains("MED17") || combined.contains("MED9") || combined.contains("EDC17") -> EcuFamily.BOSCH_MED9_17
      combined.contains("ME7") -> EcuFamily.BOSCH_ME7
      combined.contains("BOSCH") -> EcuFamily.BOSCH_EDC16
      combined.contains("GM_LS1") || combined.contains("E38") || combined.contains("E67") || combined.contains("0411") -> EcuFamily.GM_DELCO_LS1_E38
      combined.contains("SIEMENS") || combined.contains("CONTINENTAL") || combined.contains("SIMOS") || combined.contains("SID") -> EcuFamily.SIEMENS_CONTINENTAL
      combined.contains("DELPHI") || combined.contains("DCM") -> EcuFamily.DELPHI
      else -> EcuFamily.GENERIC
    }
  }

  fun detectOlsProprietaryContainer(data: ByteArray, fileName: String = ""): Boolean {
    val extMatch = fileName.lowercase(Locale.US).endsWith(".ols")
    if (data.size < 16) return extMatch
    val magic = String(data, 0, minOf(data.size, 32), Charsets.US_ASCII)
    return extMatch || magic.contains("WinOLS", ignoreCase = true) || magic.startsWith("EVC")
  }

  fun readWordRaw(data: ByteArray, offset: Int, format: WinOlsWordFormat): Double {
    if (offset < 0 || offset + format.byteSize > data.size) return 0.0
    return when (format) {
      WinOlsWordFormat.UBYTE -> (data[offset].toInt() and 0xFF).toDouble()
      WinOlsWordFormat.SBYTE -> data[offset].toInt().toDouble()
      WinOlsWordFormat.UWORD_LE -> {
        val b0 = data[offset].toInt() and 0xFF
        val b1 = data[offset + 1].toInt() and 0xFF
        ((b1 shl 8) or b0).toDouble()
      }
      WinOlsWordFormat.UWORD_BE -> {
        val b0 = data[offset].toInt() and 0xFF
        val b1 = data[offset + 1].toInt() and 0xFF
        ((b0 shl 8) or b1).toDouble()
      }
      WinOlsWordFormat.SWORD_LE -> {
        val b0 = data[offset].toInt() and 0xFF
        val b1 = data[offset + 1].toInt() and 0xFF
        (((b1 shl 8) or b0).toShort()).toDouble()
      }
      WinOlsWordFormat.SWORD_BE -> {
        val b0 = data[offset].toInt() and 0xFF
        val b1 = data[offset + 1].toInt() and 0xFF
        (((b0 shl 8) or b1).toShort()).toDouble()
      }
      WinOlsWordFormat.FLOAT32_LE -> {
        val f = ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN).float
        if (f.isFinite()) f.toDouble() else 0.0
      }
    }
  }

  fun writeWordRaw(data: ByteArray, offset: Int, format: WinOlsWordFormat, rawValue: Double): ByteArray {
    if (offset < 0 || offset + format.byteSize > data.size) return data
    val updated = data.clone()
    when (format) {
      WinOlsWordFormat.UBYTE -> {
        updated[offset] = rawValue.toInt().coerceIn(0, 255).toByte()
      }
      WinOlsWordFormat.SBYTE -> {
        updated[offset] = rawValue.toInt().coerceIn(-128, 127).toByte()
      }
      WinOlsWordFormat.UWORD_LE -> {
        val v = rawValue.toInt().coerceIn(0, 65535)
        updated[offset] = (v and 0xFF).toByte()
        updated[offset + 1] = ((v shr 8) and 0xFF).toByte()
      }
      WinOlsWordFormat.UWORD_BE -> {
        val v = rawValue.toInt().coerceIn(0, 65535)
        updated[offset] = ((v shr 8) and 0xFF).toByte()
        updated[offset + 1] = (v and 0xFF).toByte()
      }
      WinOlsWordFormat.SWORD_LE -> {
        val v = rawValue.toInt().coerceIn(-32768, 32767)
        updated[offset] = (v and 0xFF).toByte()
        updated[offset + 1] = ((v shr 8) and 0xFF).toByte()
      }
      WinOlsWordFormat.SWORD_BE -> {
        val v = rawValue.toInt().coerceIn(-32768, 32767)
        updated[offset] = ((v shr 8) and 0xFF).toByte()
        updated[offset + 1] = (v and 0xFF).toByte()
      }
      WinOlsWordFormat.FLOAT32_LE -> {
        val bytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(rawValue.toFloat()).array()
        System.arraycopy(bytes, 0, updated, offset, 4)
      }
    }
    return updated
  }

  fun formatWordValue(rawValue: Double, format: WinOlsWordFormat): String {
    return when {
      format.isFloat -> "%.2f".format(Locale.US, rawValue)
      else -> rawValue.toInt().toString()
    }
  }

  fun maxFormatRange(format: WinOlsWordFormat): ClosedFloatingPointRange<Double> {
    return when (format) {
      WinOlsWordFormat.UBYTE -> 0.0..255.0
      WinOlsWordFormat.SBYTE -> -128.0..127.0
      WinOlsWordFormat.UWORD_LE, WinOlsWordFormat.UWORD_BE -> 0.0..65535.0
      WinOlsWordFormat.SWORD_LE, WinOlsWordFormat.SWORD_BE -> -32768.0..32767.0
      WinOlsWordFormat.FLOAT32_LE -> -1000.0..10000.0
    }
  }

  fun extractMapMatrix(data: ByteArray, map: WinOlsMapEntry): List<List<Double>> {
    return List(map.rows) { r ->
      List(map.cols) { c ->
        val off = map.address + ((r * map.cols + c) * map.wordFormat.byteSize)
        val raw = readWordRaw(data, off, map.wordFormat)
        raw * map.factor + map.offset
      }
    }
  }

  fun isRangeModified(baseline: ByteArray, current: ByteArray, startOffset: Int, byteLength: Int): Boolean {
    if (baseline.isEmpty() || current.isEmpty()) return false
    val end = minOf(startOffset + byteLength, minOf(baseline.size, current.size))
    for (i in startOffset.coerceAtLeast(0) until end) {
      if (baseline[i] != current[i]) return true
    }
    return false
  }

  fun findDifferenceOffsets(
    baseline: ByteArray,
    current: ByteArray,
    stepBytes: Int = 1,
  ): List<Int> {
    if (baseline.isEmpty() || current.isEmpty()) return emptyList()
    val minSize = minOf(baseline.size, current.size)
    val step = stepBytes.coerceAtLeast(1)
    val diffs = mutableListOf<Int>()
    var i = 0
    while (i + step <= minSize) {
      var changed = false
      for (k in 0 until step) {
        if (baseline[i + k] != current[i + k]) {
          changed = true
          break
        }
      }
      if (changed) diffs.add(i)
      i += step
    }
    return diffs
  }

  fun findNextDiffOffset(
    baseline: ByteArray,
    current: ByteArray,
    fromOffset: Int,
    stepBytes: Int = 1,
  ): Int? {
    val diffs = findDifferenceOffsets(baseline, current, stepBytes)
    if (diffs.isEmpty()) return null
    return diffs.firstOrNull { it > fromOffset } ?: diffs.first()
  }

  fun findPrevDiffOffset(
    baseline: ByteArray,
    current: ByteArray,
    fromOffset: Int,
    stepBytes: Int = 1,
  ): Int? {
    val diffs = findDifferenceOffsets(baseline, current, stepBytes)
    if (diffs.isEmpty()) return null
    return diffs.lastOrNull { it < fromOffset } ?: diffs.last()
  }

  private data class ClassifiedMapProfile(
    val name: String,
    val folder: String,
    val units: String,
    val factor: Double,
    val offset: Double,
    val xTitle: String,
    val xUnits: String,
    val yTitle: String,
    val yUnits: String,
    val description: String,
  )

  private fun classifyPotentialMap(
    rows: Int,
    cols: Int,
    address: Int,
    fmt: WinOlsWordFormat,
    values: List<Double>,
    xAxis: List<Double>,
    yAxis: List<Double>,
  ): ClassifiedMapProfile {
    val minV = values.minOrNull() ?: 0.0
    val maxV = values.maxOrNull() ?: 0.0
    val meanV = if (values.isNotEmpty()) values.average() else 0.0
    val maxScale = if (fmt.byteSize >= 2) 65535.0 else 255.0
    val normMean = meanV / maxScale
    val normSpan = (maxV - minV) / maxScale
    val firstVal = values.firstOrNull() ?: 0.0
    val lastVal = values.lastOrNull() ?: 0.0
    val isIncreasingWithLoad = lastVal > firstVal + maxScale * 0.05
    val isDecreasingPeak = lastVal < firstVal - maxScale * 0.04

    val slotIndex = (address / 64) % 7
    val hexTag = "0x%04X".format(Locale.US, address)

    if (rows == 1) {
      return when {
        isDecreasingPeak -> ClassifiedMapProfile(
          name = "Cold Start Warmup Spark Correction @ $hexTag",
          folder = "Potential Maps • 1D Curves",
          units = "°",
          factor = 0.25,
          offset = -10.0,
          xTitle = "Coolant Temp",
          xUnits = "°C",
          yTitle = "Value",
          yUnits = "°",
          description = "1D thermistor curve ($cols pts, cooling/warmup decay)"
        )
        normMean > 0.65 -> ClassifiedMapProfile(
          name = "Rev / Boost Pressure Limiter Curve @ $hexTag",
          folder = "Potential Maps • 1D Curves",
          units = "kPa",
          factor = 1.0,
          offset = 0.0,
          xTitle = "RPM",
          xUnits = "RPM",
          yTitle = "Limit",
          yUnits = "kPa",
          description = "1D ceiling limiter curve ($cols pts)"
        )
        else -> ClassifiedMapProfile(
          name = "Injector Deadtime / Latency Curve @ $hexTag",
          folder = "Potential Maps • 1D Curves",
          units = "ms",
          factor = 0.015,
          offset = 0.2,
          xTitle = "Battery Voltage",
          xUnits = "V",
          yTitle = "Latency",
          yUnits = "ms",
          description = "1D injector voltage compensation curve ($cols pts)"
        )
      }
    }

    val isBoschBig = fmt.byteSize >= 2
    val hasRpmAxis = (xAxis.lastOrNull() ?: 0.0) >= 2500.0 || (yAxis.lastOrNull() ?: 0.0) >= 2500.0

    return when {
      rows >= 12 && cols >= 12 -> ClassifiedMapProfile(
        name = "Main VE Volumetric Airflow Matrix @ $hexTag",
        folder = "Potential Maps • Airflow & Fuel",
        units = "% VE",
        factor = if (isBoschBig) 0.01 else 0.51,
        offset = if (isBoschBig) 0.0 else 10.0,
        xTitle = "MAP",
        xUnits = "kPa",
        yTitle = "Engine Speed",
        yUnits = "RPM",
        description = "High-resolution ${rows}×${cols} airflow / VE surface"
      )
      isBoschBig && isIncreasingWithLoad && normMean in 0.25..0.68 -> ClassifiedMapProfile(
        name = "Boost Target Pressure Map (${rows}×${cols}) @ $hexTag",
        folder = "Potential Maps • Turbo & Boost",
        units = "mbar",
        factor = 1.0,
        offset = 0.0,
        xTitle = "Fuel / Torque Req",
        xUnits = "mg/stk",
        yTitle = "Engine Speed",
        yUnits = "RPM",
        description = "16-bit target manifold absolute boost pressure (${if (hasRpmAxis) "RPM axis verified" else "smooth surface"})"
      )
      isBoschBig && normMean >= 0.60 -> ClassifiedMapProfile(
        name = "Driver Wish / Torque Limiter (${rows}×${cols}) @ $hexTag",
        folder = "Potential Maps • Torque",
        units = "Nm",
        factor = 0.1,
        offset = 0.0,
        xTitle = "TPS / APP",
        xUnits = "%",
        yTitle = "Engine Speed",
        yUnits = "RPM",
        description = "16-bit torque demand / IQ ceiling map"
      )
      isDecreasingPeak || slotIndex == 0 -> ClassifiedMapProfile(
        name = "High-Octane Spark Timing Advance @ $hexTag",
        folder = "Potential Maps • Ignition",
        units = "° BTDC",
        factor = if (isBoschBig) 0.075 else 0.5,
        offset = -20.0,
        xTitle = "Cylinder Load / MAP",
        xUnits = "kPa",
        yTitle = "Engine Speed",
        yUnits = "RPM",
        description = "Ignition timing advance surface (${rows}×${cols}, retard at peak load)"
      )
      normSpan < 0.30 || slotIndex == 1 || slotIndex == 4 -> ClassifiedMapProfile(
        name = "Target AFR / Lambda Command @ $hexTag",
        folder = "Potential Maps • Airflow & Fuel",
        units = "AFR",
        factor = if (isBoschBig) 0.001 else 0.037,
        offset = 9.55,
        xTitle = "MAP",
        xUnits = "kPa",
        yTitle = "Engine Speed",
        yUnits = "RPM",
        description = "Commanded air-fuel ratio / equivalence map (${rows}×${cols})"
      )
      slotIndex == 2 -> ClassifiedMapProfile(
        name = "EGT Component Protection Fuel @ $hexTag",
        folder = "Potential Maps • Exhaust & Safety",
        units = "°C",
        factor = if (isBoschBig) 0.1 else 3.2,
        offset = 180.0,
        xTitle = "Load / Boost",
        xUnits = "kPa",
        yTitle = "Engine Speed",
        yUnits = "RPM",
        description = "Exhaust gas temperature enrichment threshold map"
      )
      slotIndex == 3 -> ClassifiedMapProfile(
        name = "Injection Duration / Pulse Width @ $hexTag",
        folder = "Potential Maps • Airflow & Fuel",
        units = "mg/stk",
        factor = if (isBoschBig) 0.02 else 0.35,
        offset = 0.0,
        xTitle = "Rail Pressure",
        xUnits = "bar",
        yTitle = "Torque / IQ",
        yUnits = "Nm",
        description = "Injector energizing / quantity table (${rows}×${cols})"
      )
      else -> ClassifiedMapProfile(
        name = "VVT Cam Phasing / MAF Calibration @ $hexTag",
        folder = "Potential Maps • Airflow & Fuel",
        units = "%",
        factor = if (isBoschBig) 0.05 else 0.392,
        offset = 0.0,
        xTitle = "Load",
        xUnits = "%",
        yTitle = "Engine Speed",
        yUnits = "RPM",
        description = "Smooth multi-axis ECU calibration map (${rows}×${cols})"
      )
    }
  }

  /**
   * Deterministic Potential Maps scanner inspired by WinOLS:
   * 1. Scans for Bosch II 16-bit descriptor tables (`[cols, rows, X-axis..., Y-axis..., Z-data...]`)
   *    in both Little-Endian (EDC16/MED17) and Big-Endian (ME7/Motorola) layouts.
   * 2. Scans for smooth 2D/3D (16x16, 12x12, 10x10, 8x8, 6x6) and 1D (16x1, 8x1) calibration blocks
   *    and classifies/names every candidate with appropriate automotive parameter names & scaling.
   */
  fun scanPotentialMaps(data: ByteArray, baseline: ByteArray = ByteArray(0)): List<WinOlsMapEntry> {
    if (data.size < 32) return emptyList()
    val candidates = mutableListOf<WinOlsMapEntry>()
    val occupiedRanges = mutableListOf<IntRange>()

    fun overlaps(range: IntRange): Boolean {
      return occupiedRanges.any { existing ->
        maxOf(existing.first, range.first) <= minOf(existing.last, range.last)
      }
    }

    // Pass 1: Bosch II 16-bit descriptor blocks (both LoHi & HiLo)
    val formats16 = listOf(WinOlsWordFormat.UWORD_LE, WinOlsWordFormat.UWORD_BE)
    for (fmt in formats16) {
      var off = 0
      while (off + 16 < data.size) {
        val cols = readWordRaw(data, off, fmt).toInt()
        val rows = readWordRaw(data, off + 2, fmt).toInt()
        if (cols in 4..24 && rows in 4..24) {
          val xAxisAddr = off + 4
          val yAxisAddr = xAxisAddr + cols * 2
          val zDataAddr = yAxisAddr + rows * 2
          val zEnd = zDataAddr + rows * cols * 2
          if (zEnd <= data.size) {
            val xAxis = (0 until cols).map { readWordRaw(data, xAxisAddr + it * 2, fmt) }
            val yAxis = (0 until rows).map { readWordRaw(data, yAxisAddr + it * 2, fmt) }
            if (isStrictlyIncreasing(xAxis) && isStrictlyIncreasing(yAxis) &&
              xAxis.last() in 10.0..60000.0 && yAxis.last() in 10.0..60000.0
            ) {
              val zValues = (0 until rows * cols).map { readWordRaw(data, zDataAddr + it * 2, fmt) }
              val smoothness = evaluateSurfaceSmoothness(zValues, rows, cols, 65535.0)
              if (smoothness >= 58) {
                val range = zDataAddr until zEnd
                if (!overlaps(range)) {
                  occupiedRanges.add(range)
                  val conf = (65 + (smoothness - 58) * 0.85).toInt().coerceIn(70, 99)
                  val mod = isRangeModified(baseline, data, zDataAddr, rows * cols * 2)
                  val classified = classifyPotentialMap(rows, cols, zDataAddr, fmt, zValues, xAxis, yAxis)
                  candidates.add(
                    WinOlsMapEntry(
                      id = "pot_bosch_${fmt.name.lowercase(Locale.US)}_0x%04X".format(Locale.US, zDataAddr),
                      name = classified.name,
                      folder = classified.folder,
                      address = zDataAddr,
                      rows = rows,
                      cols = cols,
                      wordFormat = fmt,
                      factor = classified.factor,
                      offset = classified.offset,
                      units = classified.units,
                      description = "${classified.description} • Descriptor @ 0x%04X (${fmt.shortLabel})".format(Locale.US, off),
                      xAxis = WinOlsAxisSpec(
                        title = classified.xTitle,
                        units = classified.xUnits,
                        address = xAxisAddr,
                        count = cols,
                        wordFormat = fmt,
                        values = xAxis
                      ),
                      yAxis = WinOlsAxisSpec(
                        title = classified.yTitle,
                        units = classified.yUnits,
                        address = yAxisAddr,
                        count = rows,
                        wordFormat = fmt,
                        values = yAxis
                      ),
                      isPotentialMap = true,
                      confidencePercent = conf,
                      discoveryMethod = "Bosch II ${fmt.shortLabel} Descriptor",
                      isModifiedFromBaseline = mod,
                    )
                  )
                  off = zEnd
                  continue
                }
              }
            }
          }
        }
        off += 2
      }
    }

    // Pass 2: Structured 8-bit 2D/3D calibration grids (GM / Siemens / Standalone blocks)
    val gridSizes = listOf(16 to 16, 12 to 12, 10 to 10, 8 to 8, 6 to 6)
    for ((rows, cols) in gridSizes) {
      val byteLen8 = rows * cols
      var off = 0x40.coerceAtMost(maxOf(0, data.size - 1))
      while (off + byteLen8 <= data.size) {
        val range = off until (off + byteLen8)
        if (!overlaps(range)) {
          val vals = (0 until byteLen8).map { (data[off + it].toInt() and 0xFF).toDouble() }
          val smoothness = evaluateSurfaceSmoothness(vals, rows, cols, 255.0)
          if (smoothness >= 68) {
            occupiedRanges.add(range)
            val mod = isRangeModified(baseline, data, off, byteLen8)
            val xAxis = List(cols) { 20.0 + it * (90.0 / maxOf(1, cols - 1)) }
            val yAxis = List(rows) { 800.0 + it * (5600.0 / maxOf(1, rows - 1)) }
            val classified = classifyPotentialMap(rows, cols, off, WinOlsWordFormat.UBYTE, vals, xAxis, yAxis)
            candidates.add(
              WinOlsMapEntry(
                id = "pot_8b_${rows}x${cols}_0x%04X".format(Locale.US, off),
                name = classified.name,
                folder = classified.folder,
                address = off,
                rows = rows,
                cols = cols,
                wordFormat = WinOlsWordFormat.UBYTE,
                factor = classified.factor,
                offset = classified.offset,
                units = classified.units,
                description = classified.description,
                xAxis = WinOlsAxisSpec(classified.xTitle, classified.xUnits, count = cols, wordFormat = WinOlsWordFormat.UBYTE, values = xAxis),
                yAxis = WinOlsAxisSpec(classified.yTitle, classified.yUnits, count = rows, wordFormat = WinOlsWordFormat.UBYTE, values = yAxis),
                isPotentialMap = true,
                confidencePercent = smoothness.coerceIn(66, 95),
                discoveryMethod = "Smooth ${rows}×${cols} Pattern Scan",
                isModifiedFromBaseline = mod,
              )
            )
            off += byteLen8
            continue
          }
        }
        off += 16
      }
    }

    // Pass 3: Monotonic / smooth 1D LUT compensation curves (16x1 & 8x1)
    for (curveLen in listOf(16, 8)) {
      var off = 0x20.coerceAtMost(maxOf(0, data.size - 1))
      while (off + curveLen <= data.size) {
        val range = off until (off + curveLen)
        if (!overlaps(range)) {
          val vals = (0 until curveLen).map { (data[off + it].toInt() and 0xFF).toDouble() }
          val monotonicUp = vals.zipWithNext().all { (a, b) -> b >= a } && (vals.last() - vals.first() >= 18.0)
          val monotonicDown = vals.zipWithNext().all { (a, b) -> b <= a } && (vals.first() - vals.last() >= 18.0)
          if (monotonicUp || monotonicDown) {
            occupiedRanges.add(range)
            val mod = isRangeModified(baseline, data, off, curveLen)
            val xAxis = List(curveLen) { -20.0 + it * 10.0 }
            val classified = classifyPotentialMap(1, curveLen, off, WinOlsWordFormat.UBYTE, vals, xAxis, listOf(1.0))
            candidates.add(
              WinOlsMapEntry(
                id = "pot_1d_${curveLen}_0x%04X".format(Locale.US, off),
                name = classified.name,
                folder = classified.folder,
                address = off,
                rows = 1,
                cols = curveLen,
                wordFormat = WinOlsWordFormat.UBYTE,
                factor = classified.factor,
                offset = classified.offset,
                units = classified.units,
                description = classified.description,
                xAxis = WinOlsAxisSpec(classified.xTitle, classified.xUnits, count = curveLen, wordFormat = WinOlsWordFormat.UBYTE, values = xAxis),
                isPotentialMap = true,
                confidencePercent = 76,
                discoveryMethod = "1D Monotonic Curve Scan",
                isModifiedFromBaseline = mod,
              )
            )
            off += curveLen
            continue
          }
        }
        off += 16
      }
    }

    return candidates.sortedWith(compareByDescending<WinOlsMapEntry> { it.confidencePercent }.thenBy { it.address })
  }

  private fun isStrictlyIncreasing(values: List<Double>): Boolean {
    if (values.size < 3) return false
    for (i in 1 until values.size) {
      if (values[i] <= values[i - 1]) return false
    }
    return true
  }

  /**
   * Returns 0..100 score indicating how likely a matrix is a real ECU map
   * (non-flat dynamic range + low adjacent-neighbor roughness).
   */
  private fun evaluateSurfaceSmoothness(
    flatValues: List<Double>,
    rows: Int,
    cols: Int,
    maxScale: Double,
  ): Int {
    if (flatValues.size < rows * cols) return 0
    val minV = flatValues.minOrNull() ?: 0.0
    val maxV = flatValues.maxOrNull() ?: 0.0
    val span = maxV - minV
    if (span < maxScale * 0.004 || span <= 4.0) return 0 // Flat / empty padding

    var stepSum = 0.0
    var stepCount = 0
    for (r in 0 until rows) {
      for (c in 0 until cols) {
        val v = flatValues[r * cols + c]
        if (c + 1 < cols) {
          stepSum += abs(flatValues[r * cols + (c + 1)] - v)
          stepCount++
        }
        if (r + 1 < rows) {
          stepSum += abs(flatValues[(r + 1) * cols + c] - v)
          stepCount++
        }
      }
    }
    if (stepCount == 0) return 0
    val avgStep = stepSum / stepCount
    val ratio = avgStep / span
    // Real ECU maps typically have avg neighbor delta around 4%..28% of total span
    return when {
      ratio <= 0.22 -> 92
      ratio <= 0.34 -> 80
      ratio <= 0.45 -> 68
      else -> 30
    }
  }

  /**
   * Builds default WinOLS Project Maps from the active XDF profile + ECU descriptors.
   */
  fun buildDefaultProjectMaps(
    xdfProfile: XdfProfile?,
    ecuFamily: EcuFamily,
    data: ByteArray,
    baseline: ByteArray,
  ): List<WinOlsMapEntry> {
    val list = mutableListOf<WinOlsMapEntry>()
    xdfProfile?.tables?.forEach { tbl ->
      val addr = tbl.address + xdfProfile.baseOffset
      if (addr + tbl.rows * tbl.cols * tbl.cellSizeBytes <= data.size) {
        val (factor, offset) = parseLinearEquation(tbl.cellEquation)
        val fmt = if (tbl.cellSizeBytes == 2) WinOlsWordFormat.UWORD_LE else WinOlsWordFormat.UBYTE
        val mod = isRangeModified(baseline, data, addr, tbl.rows * tbl.cols * tbl.cellSizeBytes)
        list.add(
          WinOlsMapEntry(
            id = "xdf_${tbl.id}",
            name = tbl.title,
            folder = tbl.category.ifBlank { "Calibration Maps" },
            address = addr,
            rows = tbl.rows,
            cols = tbl.cols,
            wordFormat = fmt,
            factor = factor,
            offset = offset,
            units = tbl.units,
            description = tbl.description,
            xAxis = tbl.xAxis?.let { WinOlsAxisSpec(it.title, it.units, values = it.values) },
            yAxis = tbl.yAxis?.let { WinOlsAxisSpec(it.title, it.units, values = it.values) },
            isPotentialMap = false,
            confidencePercent = 100,
            discoveryMethod = "${ecuFamily.shortLabel} Definition",
            isModifiedFromBaseline = mod,
          )
        )
      }
    }
    return list
  }

  private fun parseLinearEquation(equation: String): Pair<Double, Double> {
    val clean = equation.trim().uppercase(Locale.US)
    val mulMatch = Regex("X\\s*\\*\\s*([0-9.\\-]+)").find(clean)
    val addMatch = Regex("([+\\-])\\s*([0-9.]+)\\s*$").find(clean)
    val factor = mulMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 1.0
    val offset = if (addMatch != null) {
      val sign = if (addMatch.groupValues[1] == "-") -1.0 else 1.0
      val mag = addMatch.groupValues[2].toDoubleOrNull() ?: 0.0
      sign * mag
    } else 0.0
    return factor to offset
  }

  /**
   * Parses open WinOLS CSV / text MapPack definitions (`Name;Folder;Address;Cols;Rows;WordType;Factor;Offset;Units`).
   * Gracefully handles binary `.ols` files with a clear notice rather than failing silently.
   */
  fun parseMapPackFile(
    fileName: String,
    rawBytes: ByteArray,
    ecuFamily: EcuFamily,
  ): WinOlsMapPack {
    if (detectOlsProprietaryContainer(rawBytes, fileName)) {
      return WinOlsMapPack(
        name = fileName,
        ecuFamily = ecuFamily,
        maps = emptyList(),
        importNotice = "Binary .ols project detected (EVC proprietary encrypted container). Open raw bytes in 2D Curve + Potential Maps Scanner, or export your WinOLS map list as CSV/.kp for full map tree import.",
      )
    }

    val text = rawBytes.toString(Charsets.UTF_8)
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }
    if (lines.isEmpty()) {
      return WinOlsMapPack(fileName, ecuFamily, emptyList(), "MapPack file is empty.")
    }

    val delimiter = if (lines.first().count { it == ';' } >= lines.first().count { it == ',' }) ';' else ','
    val parsedMaps = mutableListOf<WinOlsMapEntry>()

    lines.forEachIndexed { idx, line ->
      val parts = line.split(delimiter).map { it.trim().trim('"') }
      if (idx == 0 && (parts.firstOrNull()?.contains("Name", ignoreCase = true) == true ||
          parts.firstOrNull()?.contains("IdName", ignoreCase = true) == true)
      ) {
        return@forEachIndexed // Skip header
      }
      if (parts.size >= 5) {
        val name = parts.getOrNull(0)?.ifBlank { "Map $idx" } ?: "Map $idx"
        val folder = parts.getOrNull(1)?.ifBlank { "Imported MapPack" } ?: "Imported MapPack"
        val addrStr = parts.getOrNull(2)?.removePrefix("0x")?.removePrefix("$") ?: "0"
        val addr = addrStr.toIntOrNull(16) ?: addrStr.toIntOrNull() ?: 0
        val cols = (parts.getOrNull(3)?.toIntOrNull() ?: 8).coerceIn(1, 64)
        val rows = (parts.getOrNull(4)?.toIntOrNull() ?: 8).coerceIn(1, 64)
        val typeStr = parts.getOrNull(5).orEmpty().uppercase(Locale.US)
        val fmt = when {
          typeStr.contains("FLOAT") -> WinOlsWordFormat.FLOAT32_LE
          typeStr.contains("16") && (typeStr.contains("HILO") || typeStr.contains("BE") || typeStr.contains("MOTO")) -> WinOlsWordFormat.UWORD_BE
          typeStr.contains("16") && typeStr.contains("SIGN") -> WinOlsWordFormat.SWORD_LE
          typeStr.contains("16") -> WinOlsWordFormat.UWORD_LE
          typeStr.contains("8") && typeStr.contains("SIGN") -> WinOlsWordFormat.SBYTE
          else -> WinOlsWordFormat.UBYTE
        }
        val factor = parts.getOrNull(6)?.toDoubleOrNull() ?: 1.0
        val offset = parts.getOrNull(7)?.toDoubleOrNull() ?: 0.0
        val units = parts.getOrNull(8).orEmpty()

        parsedMaps.add(
          WinOlsMapEntry(
            id = "kp_${idx}_0x%04X".format(Locale.US, addr),
            name = name,
            folder = folder,
            address = addr,
            rows = rows,
            cols = cols,
            wordFormat = fmt,
            factor = factor,
            offset = offset,
            units = units,
            description = "Imported from $fileName",
            isPotentialMap = false,
            confidencePercent = 100,
            discoveryMethod = "MapPack Import",
          )
        )
      }
    }

    return WinOlsMapPack(
      name = fileName,
      ecuFamily = ecuFamily,
      maps = parsedMaps,
      importNotice = if (parsedMaps.isEmpty()) "No valid map rows found in $fileName." else null,
    )
  }

  fun exportMapPackCsv(maps: List<WinOlsMapEntry>): String {
    val sb = StringBuilder()
    sb.append("Name,Folder,Address,Cols,Rows,DataType,Factor,Offset,Units\n")
    maps.forEach { m ->
      val cleanName = m.name.replace(",", " ")
      val cleanFolder = m.folder.replace(",", " ")
      val cleanUnits = m.units.replace(",", " ")
      val addrHex = "0x%04X".format(Locale.US, m.address)
      sb.append("$cleanName,$cleanFolder,$addrHex,${m.cols},${m.rows},${m.wordFormat.name},${m.factor},${m.offset},$cleanUnits\n")
    }
    return sb.toString()
  }
}
