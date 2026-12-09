package com.example.model

import kotlin.math.roundToInt

enum class InterpolationMode(val label: String, val shortLabel: String) {
  LINEAR_HORIZONTAL("Linear Horizontal", "Lerp H"),
  LINEAR_VERTICAL("Linear Vertical", "Lerp V"),
  BILINEAR_CORNERS("Bilinear 2D Fill", "Bilinear"),
  SMOOTH_GAUSSIAN("Smooth Selection", "Smooth"),
  ADD_OFFSET("Add Offset", "+/-"),
  SCALE_PERCENT("Scale Percent", "% Scale")
}

enum class GraphSliceAxis(val label: String) {
  ROWS("Rows (RPM Slices)"),
  COLS("Cols (Load Slices)")
}

data class InterpolationCorners(
  val topLeft: Double,
  val topRight: Double,
  val bottomLeft: Double,
  val bottomRight: Double,
)

data class InterpolationPreviewResult(
  val rowRange: IntRange,
  val colRange: IntRange,
  val beforeValues: List<List<Double>>,
  val afterValues: List<List<Double>>,
  val mode: InterpolationMode,
)

data class TableSelectionRange(
  val anchorRow: Int = 0,
  val anchorCol: Int = 0,
  val activeRow: Int = 0,
  val activeCol: Int = 0,
) {
  val rowRange: IntRange
    get() = minOf(anchorRow, activeRow)..maxOf(anchorRow, activeRow)

  val colRange: IntRange
    get() = minOf(anchorCol, activeCol)..maxOf(anchorCol, activeCol)

  val cellCount: Int
    get() = (rowRange.last - rowRange.first + 1) * (colRange.last - colRange.first + 1)

  val isMultiCell: Boolean
    get() = cellCount > 1

  fun contains(row: Int, col: Int): Boolean {
    return row in rowRange && col in colRange
  }
}

object TableMathEngine {

  /**
   * Applies interpolation, smoothing, or batch math to a rectangular sub-grid
   * in a raw 8-bit calibration byte table. Returns a cloned modified ByteArray.
   */
  fun applyOperation(
    data: ByteArray,
    tableStartOffset: Int,
    rows: Int,
    cols: Int,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    operand: Double = 0.0,
  ): ByteArray {
    if (rows <= 0 || cols <= 0 || data.isEmpty()) return data
    val result = data.clone()

    val r0 = selection.rowRange.first.coerceIn(0, rows - 1)
    val r1 = selection.rowRange.last.coerceIn(r0, rows - 1)
    val c0 = selection.colRange.first.coerceIn(0, cols - 1)
    val c1 = selection.colRange.last.coerceIn(c0, cols - 1)

    fun readCell(r: Int, c: Int): Double {
      val off = tableStartOffset + (r * cols) + c
      return if (off in data.indices) (data[off].toInt() and 0xFF).toDouble() else 0.0
    }

    fun writeCell(r: Int, c: Int, value: Double) {
      val off = tableStartOffset + (r * cols) + c
      if (off in result.indices) {
        result[off] = value.roundToInt().coerceIn(0, 255).toByte()
      }
    }

    when (mode) {
      InterpolationMode.LINEAR_HORIZONTAL -> {
        val span = (c1 - c0).coerceAtLeast(1)
        for (r in r0..r1) {
          val startVal = readCell(r, c0)
          val endVal = readCell(r, c1)
          for (c in c0..c1) {
            val t = if (c1 == c0) 0.0 else (c - c0).toDouble() / span
            writeCell(r, c, startVal + (endVal - startVal) * t)
          }
        }
      }

      InterpolationMode.LINEAR_VERTICAL -> {
        val span = (r1 - r0).coerceAtLeast(1)
        for (c in c0..c1) {
          val topVal = readCell(r0, c)
          val bottomVal = readCell(r1, c)
          for (r in r0..r1) {
            val t = if (r1 == r0) 0.0 else (r - r0).toDouble() / span
            writeCell(r, c, topVal + (bottomVal - topVal) * t)
          }
        }
      }

      InterpolationMode.BILINEAR_CORNERS -> {
        val q00 = readCell(r0, c0)
        val q01 = readCell(r0, c1)
        val q10 = readCell(r1, c0)
        val q11 = readCell(r1, c1)

        val rSpan = (r1 - r0).coerceAtLeast(1)
        val cSpan = (c1 - c0).coerceAtLeast(1)

        for (r in r0..r1) {
          val ty = if (r1 == r0) 0.0 else (r - r0).toDouble() / rSpan
          val topInterp = q00 * (1.0 - 0.0) // computed per col below
          for (c in c0..c1) {
            val tx = if (c1 == c0) 0.0 else (c - c0).toDouble() / cSpan
            val top = q00 + (q01 - q00) * tx
            val bottom = q10 + (q11 - q10) * tx
            val val2D = top + (bottom - top) * ty
            writeCell(r, c, val2D)
          }
          @Suppress("UNUSED_VARIABLE")
          val unused = topInterp
        }
      }

      InterpolationMode.SMOOTH_GAUSSIAN -> {
        for (r in r0..r1) {
          for (c in c0..c1) {
            var weightedSum = 0.0
            var weightTotal = 0.0
            for (dr in -1..1) {
              for (dc in -1..1) {
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until rows && nc in 0 until cols) {
                  val weight = when {
                    dr == 0 && dc == 0 -> 4.0
                    dr == 0 || dc == 0 -> 2.0
                    else -> 1.0
                  }
                  weightedSum += readCell(nr, nc) * weight
                  weightTotal += weight
                }
              }
            }
            if (weightTotal > 0.0) {
              writeCell(r, c, weightedSum / weightTotal)
            }
          }
        }
      }

      InterpolationMode.ADD_OFFSET -> {
        for (r in r0..r1) {
          for (c in c0..c1) {
            writeCell(r, c, readCell(r, c) + operand)
          }
        }
      }

      InterpolationMode.SCALE_PERCENT -> {
        val factor = 1.0 + (operand / 100.0)
        for (r in r0..r1) {
          for (c in c0..c1) {
            writeCell(r, c, readCell(r, c) * factor)
          }
        }
      }
    }

    return result
  }

  /**
   * Applies interpolation, smoothing, or batch math directly to an XdfTable's
   * engineering values and writes back via TunerProXdfEngine inverse evaluation.
   */
  fun applyXdfTableOperation(
    data: ByteArray,
    profile: XdfProfile,
    table: XdfTable,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    operand: Double = 0.0,
  ): ByteArray {
    val rows = table.rows
    val cols = table.cols
    if (rows <= 0 || cols <= 0 || data.isEmpty()) return data

    val r0 = selection.rowRange.first.coerceIn(0, rows - 1)
    val r1 = selection.rowRange.last.coerceIn(r0, rows - 1)
    val c0 = selection.colRange.first.coerceIn(0, cols - 1)
    val c1 = selection.colRange.last.coerceIn(c0, cols - 1)

    fun readEng(r: Int, c: Int): Double {
      val off = table.address + profile.baseOffset + ((r * cols + c) * table.cellSizeBytes)
      val raw = TunerProXdfEngine.readRawValue(data, off, table.cellSizeBytes * 8, false, false)
      return TunerProXdfEngine.evaluateEquation(table.cellEquation, raw.toDouble())
    }

    var working = data.clone()

    fun writeEng(r: Int, c: Int, engVal: Double) {
      val off = table.address + profile.baseOffset + ((r * cols + c) * table.cellSizeBytes)
      val raw = TunerProXdfEngine.inverseEvaluate(table.cellEquation, engVal)
      working = TunerProXdfEngine.writeRawValue(working, off, table.cellSizeBytes * 8, false, raw)
    }

    when (mode) {
      InterpolationMode.LINEAR_HORIZONTAL -> {
        val span = (c1 - c0).coerceAtLeast(1)
        for (r in r0..r1) {
          val startVal = readEng(r, c0)
          val endVal = readEng(r, c1)
          for (c in c0..c1) {
            val t = if (c1 == c0) 0.0 else (c - c0).toDouble() / span
            writeEng(r, c, startVal + (endVal - startVal) * t)
          }
        }
      }

      InterpolationMode.LINEAR_VERTICAL -> {
        val span = (r1 - r0).coerceAtLeast(1)
        for (c in c0..c1) {
          val topVal = readEng(r0, c)
          val bottomVal = readEng(r1, c)
          for (r in r0..r1) {
            val t = if (r1 == r0) 0.0 else (r - r0).toDouble() / span
            writeEng(r, c, topVal + (bottomVal - topVal) * t)
          }
        }
      }

      InterpolationMode.BILINEAR_CORNERS -> {
        val q00 = readEng(r0, c0)
        val q01 = readEng(r0, c1)
        val q10 = readEng(r1, c0)
        val q11 = readEng(r1, c1)
        val rSpan = (r1 - r0).coerceAtLeast(1)
        val cSpan = (c1 - c0).coerceAtLeast(1)
        for (r in r0..r1) {
          val ty = if (r1 == r0) 0.0 else (r - r0).toDouble() / rSpan
          for (c in c0..c1) {
            val tx = if (c1 == c0) 0.0 else (c - c0).toDouble() / cSpan
            val top = q00 + (q01 - q00) * tx
            val bottom = q10 + (q11 - q10) * tx
            writeEng(r, c, top + (bottom - top) * ty)
          }
        }
      }

      InterpolationMode.SMOOTH_GAUSSIAN -> {
        val snapshot = Array(rows) { r -> DoubleArray(cols) { c -> readEng(r, c) } }
        for (r in r0..r1) {
          for (c in c0..c1) {
            var weightedSum = 0.0
            var weightTotal = 0.0
            for (dr in -1..1) {
              for (dc in -1..1) {
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until rows && nc in 0 until cols) {
                  val weight = when {
                    dr == 0 && dc == 0 -> 4.0
                    dr == 0 || dc == 0 -> 2.0
                    else -> 1.0
                  }
                  weightedSum += snapshot[nr][nc] * weight
                  weightTotal += weight
                }
              }
            }
            if (weightTotal > 0.0) {
              writeEng(r, c, weightedSum / weightTotal)
            }
          }
        }
      }

      InterpolationMode.ADD_OFFSET -> {
        for (r in r0..r1) {
          for (c in c0..c1) {
            writeEng(r, c, readEng(r, c) + operand)
          }
        }
      }

      InterpolationMode.SCALE_PERCENT -> {
        val factor = 1.0 + (operand / 100.0)
        for (r in r0..r1) {
          for (c in c0..c1) {
            writeEng(r, c, readEng(r, c) * factor)
          }
        }
      }
    }

    return working
  }

  /**
   * Formats a 2D/3D calibration surface matrix with axis labels, engineering units,
   * and optional metadata header as an RFC-4180 CSV string using US decimal formatting.
   */
  fun formatCalibrationTableCsv(
    tableTitle: String,
    matrix: List<List<Double>>,
    rowLabels: List<String>,
    colLabels: List<String>,
    rowAxisTitle: String = "RPM",
    colAxisTitle: String = "MAP kPa",
    unitLabel: String = "",
    baseAddress: Int? = null,
    decimalPrecision: Int = 2,
    includeMetadata: Boolean = true,
  ): String {
    val sb = StringBuilder()
    val prec = decimalPrecision.coerceIn(0, 4)
    val rows = matrix.size
    val cols = matrix.maxOfOrNull { it.size } ?: colLabels.size

    if (includeMetadata) {
      sb.append("Table,").append(escapeCsvCell(tableTitle)).append('\n')
      if (unitLabel.isNotBlank()) {
        sb.append("Units,").append(escapeCsvCell(unitLabel)).append('\n')
      }
      sb.append("Y Axis,").append(escapeCsvCell(rowAxisTitle)).append('\n')
      sb.append("X Axis,").append(escapeCsvCell(colAxisTitle)).append('\n')
      if (baseAddress != null && baseAddress >= 0) {
        sb.append("Address,").append("0x%04X".format(java.util.Locale.US, baseAddress)).append('\n')
      }
      sb.append("Dimensions,").append("${rows}x${cols}").append('\n')
      sb.append('\n')
    }

    val cornerHeader = buildString {
      append(rowAxisTitle).append(" / ").append(colAxisTitle)
      if (unitLabel.isNotBlank()) {
        append(" (").append(unitLabel).append(')')
      }
    }
    sb.append(escapeCsvCell(cornerHeader))
    for (c in 0 until cols) {
      sb.append(',').append(escapeCsvCell(colLabels.getOrElse(c) { "C$c" }))
    }
    sb.append('\n')

    val fmt = "%.${prec}f"
    for (r in 0 until rows) {
      sb.append(escapeCsvCell(rowLabels.getOrElse(r) { "R$r" }))
      val rowValues = matrix[r]
      for (c in 0 until cols) {
        val value = rowValues.getOrElse(c) { 0.0 }
        sb.append(',').append(fmt.format(java.util.Locale.US, value))
      }
      sb.append('\n')
    }

    return sb.toString()
  }

  fun sanitizeCsvFileName(rawTitle: String): String {
    val slug = rawTitle
      .lowercase(java.util.Locale.US)
      .replace(Regex("[^a-z0-9]+"), "_")
      .trim('_')
      .ifBlank { "calibration_table" }
    return "${slug}_3d_surface.csv"
  }

  private fun escapeCsvCell(value: String): String {
    return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
      "\"${value.replace("\"", "\"\"")}\""
    } else {
      value
    }
  }

  private fun normalizedFraction(
    index: Int,
    startIndex: Int,
    endIndex: Int,
    axisValues: List<Double>,
    useAxisWeighting: Boolean,
  ): Double {
    if (endIndex <= startIndex) return 0.0
    if (useAxisWeighting && startIndex in axisValues.indices && endIndex in axisValues.indices && index in axisValues.indices) {
      val a0 = axisValues[startIndex]
      val a1 = axisValues[endIndex]
      val denom = a1 - a0
      if (kotlin.math.abs(denom) > 1e-6) {
        return ((axisValues[index] - a0) / denom).coerceIn(0.0, 1.0)
      }
    }
    return (index - startIndex).toDouble() / (endIndex - startIndex).toDouble()
  }

  /**
   * Computes a before/after preview matrix for linear or bilinear interpolation (or smoothing)
   * over the selected cell block, optionally honoring custom endpoint/corner values and axis weights.
   */
  fun computeInterpolationPreview(
    matrix: List<List<Double>>,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    customCorners: InterpolationCorners? = null,
    rowAxisValues: List<Double> = emptyList(),
    colAxisValues: List<Double> = emptyList(),
    useAxisWeighting: Boolean = false,
    quantizeToByte: Boolean = false,
  ): InterpolationPreviewResult {
    val rows = matrix.size
    val cols = matrix.firstOrNull()?.size ?: 0
    if (rows == 0 || cols == 0) {
      return InterpolationPreviewResult(0..0, 0..0, emptyList(), emptyList(), mode)
    }

    val r0 = selection.rowRange.first.coerceIn(0, rows - 1)
    val r1 = selection.rowRange.last.coerceIn(r0, rows - 1)
    val c0 = selection.colRange.first.coerceIn(0, cols - 1)
    val c1 = selection.colRange.last.coerceIn(c0, cols - 1)

    fun read(r: Int, c: Int): Double = matrix.getOrNull(r)?.getOrNull(c) ?: 0.0
    fun maybeQuantize(v: Double): Double = if (quantizeToByte) v.roundToInt().coerceIn(0, 255).toDouble() else v

    val beforeValues = (r0..r1).map { r ->
      (c0..c1).map { c -> read(r, c) }
    }

    val afterValues = (r0..r1).map { r ->
      val ty = normalizedFraction(r, r0, r1, rowAxisValues, useAxisWeighting)
      (c0..c1).map { c ->
        val tx = normalizedFraction(c, c0, c1, colAxisValues, useAxisWeighting)
        val raw = when (mode) {
          InterpolationMode.LINEAR_HORIZONTAL -> {
            val left = if (customCorners != null) {
              if (r0 == r1) customCorners.topLeft else customCorners.topLeft + (customCorners.bottomLeft - customCorners.topLeft) * ty
            } else read(r, c0)
            val right = if (customCorners != null) {
              if (r0 == r1) customCorners.topRight else customCorners.topRight + (customCorners.bottomRight - customCorners.topRight) * ty
            } else read(r, c1)
            left + (right - left) * tx
          }

          InterpolationMode.LINEAR_VERTICAL -> {
            val top = if (customCorners != null) {
              if (c0 == c1) customCorners.topLeft else customCorners.topLeft + (customCorners.topRight - customCorners.topLeft) * tx
            } else read(r0, c)
            val bottom = if (customCorners != null) {
              if (c0 == c1) customCorners.bottomLeft else customCorners.bottomLeft + (customCorners.bottomRight - customCorners.bottomLeft) * tx
            } else read(r1, c)
            top + (bottom - top) * ty
          }

          InterpolationMode.BILINEAR_CORNERS -> {
            val q00 = customCorners?.topLeft ?: read(r0, c0)
            val q01 = customCorners?.topRight ?: read(r0, c1)
            val q10 = customCorners?.bottomLeft ?: read(r1, c0)
            val q11 = customCorners?.bottomRight ?: read(r1, c1)
            val top = q00 + (q01 - q00) * tx
            val bottom = q10 + (q11 - q10) * tx
            top + (bottom - top) * ty
          }

          InterpolationMode.SMOOTH_GAUSSIAN -> {
            var weightedSum = 0.0
            var weightTotal = 0.0
            for (dr in -1..1) {
              for (dc in -1..1) {
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until rows && nc in 0 until cols) {
                  val weight = when {
                    dr == 0 && dc == 0 -> 4.0
                    dr == 0 || dc == 0 -> 2.0
                    else -> 1.0
                  }
                  weightedSum += read(nr, nc) * weight
                  weightTotal += weight
                }
              }
            }
            if (weightTotal > 0.0) weightedSum / weightTotal else read(r, c)
          }

          InterpolationMode.ADD_OFFSET,
          InterpolationMode.SCALE_PERCENT -> read(r, c)
        }
        maybeQuantize(raw)
      }
    }

    return InterpolationPreviewResult(
      rowRange = r0..r1,
      colRange = c0..c1,
      beforeValues = beforeValues,
      afterValues = afterValues,
      mode = mode,
    )
  }

  /**
   * Commits a linear/bilinear interpolation (with optional custom corner targets & axis weighting)
   * directly to a raw 8-bit calibration byte table.
   */
  fun applyInterpolatedValuesToBinary(
    data: ByteArray,
    tableStartOffset: Int,
    rows: Int,
    cols: Int,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    customCorners: InterpolationCorners? = null,
    rowAxisValues: List<Double> = emptyList(),
    colAxisValues: List<Double> = emptyList(),
    useAxisWeighting: Boolean = false,
  ): ByteArray {
    if (rows <= 0 || cols <= 0 || data.isEmpty()) return data
    val matrix = List(rows) { r ->
      List(cols) { c ->
        val off = tableStartOffset + r * cols + c
        if (off in data.indices) (data[off].toInt() and 0xFF).toDouble() else 0.0
      }
    }
    val preview = computeInterpolationPreview(
      matrix = matrix,
      selection = selection,
      mode = mode,
      customCorners = customCorners,
      rowAxisValues = rowAxisValues,
      colAxisValues = colAxisValues,
      useAxisWeighting = useAxisWeighting,
      quantizeToByte = true,
    )
    val result = data.clone()
    preview.rowRange.forEachIndexed { localR, r ->
      preview.colRange.forEachIndexed { localC, c ->
        val off = tableStartOffset + r * cols + c
        if (off in result.indices) {
          val v = preview.afterValues.getOrNull(localR)?.getOrNull(localC) ?: 0.0
          result[off] = v.roundToInt().coerceIn(0, 255).toByte()
        }
      }
    }
    return result
  }

  /**
   * Commits a linear/bilinear interpolation (with optional custom corner targets & axis weighting)
   * to an XdfTable's engineering cells using TunerProXdfEngine inverse equation encoding.
   */
  fun applyInterpolatedValuesToXdf(
    data: ByteArray,
    profile: XdfProfile,
    table: XdfTable,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    customCorners: InterpolationCorners? = null,
    useAxisWeighting: Boolean = false,
  ): ByteArray {
    val rows = table.rows
    val cols = table.cols
    if (rows <= 0 || cols <= 0 || data.isEmpty()) return data
    val matrix = List(rows) { r ->
      List(cols) { c ->
        val off = table.address + profile.baseOffset + ((r * cols + c) * table.cellSizeBytes)
        val raw = TunerProXdfEngine.readRawValue(data, off, table.cellSizeBytes * 8, false, false)
        TunerProXdfEngine.evaluateEquation(table.cellEquation, raw.toDouble())
      }
    }
    val preview = computeInterpolationPreview(
      matrix = matrix,
      selection = selection,
      mode = mode,
      customCorners = customCorners,
      rowAxisValues = table.yAxis?.values.orEmpty(),
      colAxisValues = table.xAxis?.values.orEmpty(),
      useAxisWeighting = useAxisWeighting,
      quantizeToByte = false,
    )
    var working = data.clone()
    preview.rowRange.forEachIndexed { localR, r ->
      preview.colRange.forEachIndexed { localC, c ->
        val off = table.address + profile.baseOffset + ((r * cols + c) * table.cellSizeBytes)
        val engVal = preview.afterValues.getOrNull(localR)?.getOrNull(localC) ?: 0.0
        val raw = TunerProXdfEngine.inverseEvaluate(table.cellEquation, engVal)
        working = TunerProXdfEngine.writeRawValue(working, off, table.cellSizeBytes * 8, false, raw)
      }
    }
    return working
  }
}

