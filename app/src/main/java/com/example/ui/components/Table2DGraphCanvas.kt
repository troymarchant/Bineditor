package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GraphSliceAxis
import com.example.model.TableSelectionRange
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import kotlin.math.roundToInt

private val CurvePalette = listOf(
  CyberCyan,
  NeonEmerald,
  NeonAmber,
  NeonPurple,
  NeonRose,
  Color(0xFF38BDF8),
  Color(0xFFF472B6),
  Color(0xFFA3E635),
)

/**
 * Interactive 2D Multi-Series XY Curve Plotter for calibration tables.
 * Plots either RPM Rows or Load Columns across the X axis with interactive vertex selection.
 */
@Composable
fun Table2DGraphCanvas(
  matrix: List<List<Double>>,
  rowLabels: List<String>,
  colLabels: List<String>,
  unitLabel: String,
  selection: TableSelectionRange,
  sliceAxis: GraphSliceAxis,
  onSliceAxisChange: (GraphSliceAxis) -> Unit,
  onSelectCell: (row: Int, col: Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val rows = matrix.size
  val cols = matrix.firstOrNull()?.size ?: 0
  if (rows == 0 || cols == 0) return

  val allValues = matrix.flatten()
  val minVal = allValues.minOrNull() ?: 0.0
  val maxVal = (allValues.maxOrNull() ?: 100.0).let { if (it <= minVal) minVal + 1.0 else it }
  val range = maxVal - minVal

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(Color(0xFF070B14))
      .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
      .padding(10.dp)
      .testTag("table_2d_graph_canvas")
  ) {
    // Graph Header & Axis Toggle
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.ShowChart, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Column {
          Text(
            text = "2D PROFILE CURVE PLOTTER",
            style = MaterialTheme.typography.labelSmall.copy(
              color = CyberCyan,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.8.sp
            )
          )
          Text(
            text = "Min: %.1f • Max: %.1f %s (Tap curve to target cell)".format(minVal, maxVal, unitLabel),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              color = Color(0xFF94A3B8)
            )
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        FilterChip(
          selected = sliceAxis == GraphSliceAxis.ROWS,
          onClick = { onSliceAxisChange(GraphSliceAxis.ROWS) },
          label = { Text("Rows", fontSize = 10.sp) },
          modifier = Modifier.height(28.dp).testTag("graph_axis_rows")
        )
        FilterChip(
          selected = sliceAxis == GraphSliceAxis.COLS,
          onClick = { onSliceAxisChange(GraphSliceAxis.COLS) },
          label = { Text("Cols", fontSize = 10.sp) },
          modifier = Modifier.height(28.dp).testTag("graph_axis_cols")
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(155.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      // Y-Axis Scale Readout
      Column(
        modifier = Modifier
          .width(42.dp)
          .height(145.dp)
          .padding(end = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End
      ) {
        Text("%.1f".format(maxVal), fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF94A3B8))
        Text("%.1f".format(minVal + range / 2.0), fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF64748B))
        Text("%.1f".format(minVal), fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF94A3B8))
      }

      // Main Interactive XY Canvas
      Box(
        modifier = Modifier
          .weight(1f)
          .height(145.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xFF0B1120))
          .pointerInput(rows, cols, sliceAxis, selection) {
            detectTapGestures { offset ->
              val pointCount = if (sliceAxis == GraphSliceAxis.ROWS) cols else rows
              if (pointCount > 1 && size.width > 0) {
                val pad = 16f
                val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                val xRatio = ((offset.x - pad) / usableW).coerceIn(0f, 1f)
                val idx = (xRatio * (pointCount - 1)).roundToInt().coerceIn(0, pointCount - 1)
                if (sliceAxis == GraphSliceAxis.ROWS) {
                  onSelectCell(selection.activeRow.coerceIn(0, rows - 1), idx)
                } else {
                  onSelectCell(idx, selection.activeCol.coerceIn(0, cols - 1))
                }
              }
            }
          }
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val pad = 14f
          val w = (size.width - pad * 2).coerceAtLeast(1f)
          val h = (size.height - pad * 2).coerceAtLeast(1f)

          // Horizontal reference grid lines
          for (i in 0..4) {
            val gy = pad + (h * i / 4f)
            drawLine(
              color = Color(0xFF1E293B),
              start = Offset(pad, gy),
              end = Offset(pad + w, gy),
              strokeWidth = 1f
            )
          }

          val seriesCount = if (sliceAxis == GraphSliceAxis.ROWS) rows else cols
          val pointCount = if (sliceAxis == GraphSliceAxis.ROWS) cols else rows
          val xDivisor = (pointCount - 1).coerceAtLeast(1).toFloat()

          // Vertical reference lines
          for (p in 0 until pointCount) {
            val gx = pad + (w * p / xDivisor)
            drawLine(
              color = Color(0xFF172033),
              start = Offset(gx, pad),
              end = Offset(gx, pad + h),
              strokeWidth = 1f
            )
          }

          // Draw non-active series first, then active/selected series on top
          val orderedSeries = (0 until seriesCount).sortedBy { s ->
            val inSelection = if (sliceAxis == GraphSliceAxis.ROWS) s in selection.rowRange else s in selection.colRange
            val isActive = if (sliceAxis == GraphSliceAxis.ROWS) s == selection.activeRow else s == selection.activeCol
            when {
              isActive -> 2
              inSelection -> 1
              else -> 0
            }
          }

          for (s in orderedSeries) {
            val isInSelection = if (sliceAxis == GraphSliceAxis.ROWS) s in selection.rowRange else s in selection.colRange
            val isActive = if (sliceAxis == GraphSliceAxis.ROWS) s == selection.activeRow else s == selection.activeCol
            val baseColor = CurvePalette[s % CurvePalette.size]
            val strokeColor = when {
              isActive -> baseColor
              isInSelection -> baseColor.copy(alpha = 0.8f)
              else -> baseColor.copy(alpha = 0.25f)
            }
            val strokeWidth = if (isActive) 3.5f else if (isInSelection) 2.2f else 1.3f

            val path = Path()
            val points = mutableListOf<Offset>()
            for (p in 0 until pointCount) {
              val r = if (sliceAxis == GraphSliceAxis.ROWS) s else p
              val c = if (sliceAxis == GraphSliceAxis.ROWS) p else s
              val v = matrix.getOrNull(r)?.getOrNull(c) ?: minVal
              val normY = ((v - minVal) / range).toFloat().coerceIn(0f, 1f)
              val px = pad + (w * p / xDivisor)
              val py = pad + h * (1f - normY)
              val pt = Offset(px, py)
              points.add(pt)
              if (p == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }

            drawPath(
              path = path,
              color = strokeColor,
              style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Draw vertex nodes for active or multi-selected curves
            if (isActive || isInSelection) {
              points.forEachIndexed { p, pt ->
                val r = if (sliceAxis == GraphSliceAxis.ROWS) s else p
                val c = if (sliceAxis == GraphSliceAxis.ROWS) p else s
                val isCellSelected = selection.contains(r, c)
                val isFocusCell = r == selection.activeRow && c == selection.activeCol
                if (isFocusCell) {
                  drawCircle(color = Color.White, radius = 6.5f, center = pt)
                  drawCircle(color = CyberCyan, radius = 4f, center = pt)
                } else if (isCellSelected) {
                  drawCircle(color = NeonAmber, radius = 4f, center = pt)
                } else if (isActive) {
                  drawCircle(color = baseColor, radius = 3f, center = pt)
                }
              }
            }
          }
        }
      }
    }

    // X-Axis Labels Strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 44.dp, top = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      val xLabels = if (sliceAxis == GraphSliceAxis.ROWS) colLabels else rowLabels
      val step = if (xLabels.size > 8) 2 else 1
      xLabels.forEachIndexed { idx, lbl ->
        if (idx % step == 0 || idx == xLabels.lastIndex) {
          Text(
            text = lbl,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFF94A3B8)
          )
        }
      }
    }
  }
}
