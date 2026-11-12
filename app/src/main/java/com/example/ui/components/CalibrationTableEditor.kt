package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose

@Composable
fun CalibrationTableEditor(
  data: ByteArray,
  tableStartOffset: Int,
  rows: Int = 8,
  cols: Int = 8,
  title: String = "B5913 High-Octane Spark Advance",
  unitLabel: String = "° Degrees",
  onUpdateByte: (Int, Byte) -> Unit,
  onFillRange: (Int, Int, Byte) -> Unit,
  onCopyTable: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val totalCells = rows * cols
  var selectedCellIndex by remember { mutableIntStateOf(0) }
  var isEditingCell by remember { mutableStateOf(false) }
  var editCellText by remember { mutableStateOf("") }

  // Y axis labels (e.g. Engine RPM)
  val rowLabels = remember(rows) {
    listOf("800", "1200", "1600", "2400", "3200", "4000", "4800", "5600").take(rows)
  }

  // X axis labels (e.g. Manifold Pressure kPa / Airflow)
  val colLabels = remember(cols) {
    listOf("20", "30", "40", "50", "65", "80", "95", "105").take(cols)
  }

  val selectedAbsoluteOffset = tableStartOffset + selectedCellIndex
  val selectedByteVal = if (selectedAbsoluteOffset < data.size) (data[selectedAbsoluteOffset].toInt() and 0xFF) else 0

  Surface(
    modifier = modifier.testTag("calibration_table_editor"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.TableChart, contentDescription = null, tint = NeonEmerald)
          Spacer(modifier = Modifier.width(6.dp))
          Column {
            Text(
              text = "EFILIVE 2D CALIBRATION TABLE",
              style = MaterialTheme.typography.labelSmall.copy(
                color = NeonEmerald,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
              )
            )
            Text(
              text = "$title ($unitLabel) [0x%04X..0x%04X]".format(tableStartOffset, tableStartOffset + totalCells - 1),
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold)
            )
          }
        }

        IconButton(
          onClick = {
            val sb = StringBuilder()
            sb.append("RPM/MAP,").append(colLabels.joinToString(",")).append("\n")
            for (r in 0 until rows) {
              sb.append(rowLabels.getOrElse(r) { "$r" }).append(",")
              for (c in 0 until cols) {
                val off = tableStartOffset + r * cols + c
                val v = if (off < data.size) (data[off].toInt() and 0xFF) else 0
                sb.append(v)
                if (c != cols - 1) sb.append(",")
              }
              sb.append("\n")
            }
            onCopyTable(sb.toString())
          }
        ) {
          Icon(Icons.Default.ContentCopy, contentDescription = "Copy Table CSV")
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // 2D Table Matrix View
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFF090E1A))
          .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
          .horizontalScroll(rememberScrollState())
          .padding(6.dp)
      ) {
        Column {
          // X-Axis Header row
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "RPM \\ kPa",
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
              ),
              modifier = Modifier.width(55.dp)
            )
            colLabels.forEach { colLabel ->
              Box(
                modifier = Modifier.width(36.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = colLabel,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(4.dp))

          // Data Rows
          for (r in 0 until rows) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(vertical = 1.dp)
            ) {
              // Y-Axis label
              Text(
                text = rowLabels.getOrElse(r) { "$r" },
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.width(55.dp)
              )

              for (c in 0 until cols) {
                val cellIdx = r * cols + c
                val cellOffset = tableStartOffset + cellIdx
                val cellValue = if (cellOffset < data.size) (data[cellOffset].toInt() and 0xFF) else 0
                val isSelected = cellIdx == selectedCellIndex

                val heatColor = getTableHeatColor(cellValue)

                Box(
                  modifier = Modifier
                    .width(36.dp)
                    .height(26.dp)
                    .padding(horizontal = 1.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isSelected) CyberCyan else heatColor.copy(alpha = 0.35f))
                    .border(
                      width = if (isSelected) 1.5.dp else 1.dp,
                      color = if (isSelected) Color.White else heatColor,
                      shape = RoundedCornerShape(4.dp)
                    )
                    .clickable {
                      selectedCellIndex = cellIdx
                      editCellText = cellValue.toString()
                    },
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = cellValue.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontFamily = FontFamily.Monospace,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                      color = if (isSelected) Color.Black else Color.White,
                      fontSize = 10.sp
                    )
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Table Math & Adjustments Bar
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Cell [${selectedCellIndex / cols}, ${selectedCellIndex % cols}] (Offset 0x%04X): $selectedByteVal $unitLabel".format(selectedAbsoluteOffset),
              style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = CyberCyan
              )
            )

            // Direct input button
            FilledTonalButton(
              onClick = { isEditingCell = !isEditingCell },
              modifier = Modifier.height(28.dp)
            ) {
              Text(if (isEditingCell) "Close" else "Edit Cell", fontSize = 10.sp)
            }
          }

          if (isEditingCell) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              OutlinedTextField(
                value = editCellText,
                onValueChange = { editCellText = it },
                label = { Text("Value (0..255)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
              )
              FilledTonalButton(
                onClick = {
                  editCellText.toIntOrNull()?.let {
                    onUpdateByte(selectedAbsoluteOffset, it.coerceIn(0, 255).toByte())
                    isEditingCell = false
                  }
                }
              ) {
                Text("Set")
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))

          // EFILive Table Adjustments (+1, -1, +5%, -5%, Smooth)
          Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            FilledTonalButton(
              onClick = { onUpdateByte(selectedAbsoluteOffset, (selectedByteVal + 1).coerceAtMost(255).toByte()) },
              modifier = Modifier.weight(1f).height(28.dp)
            ) {
              Text("+1", fontSize = 10.sp)
            }
            FilledTonalButton(
              onClick = { onUpdateByte(selectedAbsoluteOffset, (selectedByteVal - 1).coerceAtLeast(0).toByte()) },
              modifier = Modifier.weight(1f).height(28.dp)
            ) {
              Text("-1", fontSize = 10.sp)
            }
            FilledTonalButton(
              onClick = {
                val newVal = (selectedByteVal * 1.05f).toInt().coerceIn(0, 255).toByte()
                onUpdateByte(selectedAbsoluteOffset, newVal)
              },
              modifier = Modifier.weight(1f).height(28.dp)
            ) {
              Text("+5%", fontSize = 10.sp)
            }
            FilledTonalButton(
              onClick = {
                val newVal = (selectedByteVal * 0.95f).toInt().coerceIn(0, 255).toByte()
                onUpdateByte(selectedAbsoluteOffset, newVal)
              },
              modifier = Modifier.weight(1f).height(28.dp)
            ) {
              Text("-5%", fontSize = 10.sp)
            }
            FilledTonalButton(
              onClick = {
                // Table-wide smooth
                for (i in 0 until totalCells) {
                  val off = tableStartOffset + i
                  if (off < data.size) {
                    val prev = if (i > 0) data[tableStartOffset + i - 1].toInt() and 0xFF else data[off].toInt() and 0xFF
                    val cur = data[off].toInt() and 0xFF
                    val next = if (i + 1 < totalCells && off + 1 < data.size) data[off + 1].toInt() and 0xFF else cur
                    val smoothed = ((prev + cur + next) / 3).toByte()
                    onUpdateByte(off, smoothed)
                  }
                }
              },
              modifier = Modifier.weight(1.2f).height(28.dp)
            ) {
              Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.height(12.dp).padding(end = 2.dp))
              Text("Smooth", fontSize = 10.sp)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Table-Specific Histogram
      Text(
        text = "Table Values Distribution Histogram:",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      )
      Spacer(modifier = Modifier.height(4.dp))
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xFF090E1A))
          .padding(4.dp)
      ) {
        val bins = IntArray(16)
        for (i in 0 until totalCells) {
          val off = tableStartOffset + i
          if (off < data.size) {
            val v = data[off].toInt() and 0xFF
            val binIdx = (v / 16).coerceIn(0, 15)
            bins[binIdx]++
          }
        }
        val maxBin = bins.maxOrNull()?.coerceAtLeast(1) ?: 1

        Canvas(modifier = Modifier.fillMaxSize()) {
          val barWidth = size.width / 16f
          for (b in 0 until 16) {
            val h = (bins[b].toFloat() / maxBin) * size.height
            val color = getTableHeatColor(b * 16)
            drawRect(
              color = color,
              topLeft = Offset(b * barWidth, size.height - h),
              size = Size(barWidth - 2f, h)
            )
          }
        }
      }
    }
  }
}

private fun getTableHeatColor(value: Int): Color {
  val norm = (value / 255f).coerceIn(0f, 1f)
  return when {
    norm < 0.25f -> Color(0xFF0284C7) // Blue
    norm < 0.5f -> Color(0xFF10B981) // Green
    norm < 0.75f -> Color(0xFFF59E0B) // Amber
    else -> Color(0xFFEF4444) // Red / Peak
  }
}
