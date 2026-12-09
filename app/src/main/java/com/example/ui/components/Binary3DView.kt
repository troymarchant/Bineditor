package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ChangeHistory
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import java.util.Locale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.pointer.PointerEventType
import com.example.model.InterpolationCorners
import com.example.model.InterpolationMode
import com.example.model.TableMathEngine
import com.example.model.TableSelectionRange
import com.example.model.XdfProfile
import com.example.model.XdfTable
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class Map3DMode(val label: String) {
  HEIGHTFIELD("Full Binary Mesh"),
  TABLE_SURFACE("2D Table Surface"),
  POINT_CLOUD("3D Byte Cloud"),
}

enum class ColorPalette3D(val label: String) {
  CYBER_NEON("Cyber Neon"),
  THERMAL("Thermal"),
  TOPOGRAPHIC("Topographic"),
  MATRIX("Matrix Green")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Binary3DView(
  data: ByteArray,
  selectedOffset: Int,
  tableStartOffset: Int = (selectedOffset / 64) * 64,
  tableRows: Int = 8,
  tableCols: Int = 8,
  tableSelection: TableSelectionRange = TableSelectionRange(),
  xdfProfile: XdfProfile? = null,
  selectedXdfTableId: String? = null,
  preferredMode: Map3DMode? = null,
  decimalPrecision: Int = 2,
  onSelectXdfTable: (String?) -> Unit = {},
  onSelectTableCell: (Int, Int) -> Unit = { _, _ -> },
  onApplyTableOp: ((TableSelectionRange, InterpolationMode) -> Unit)? = null,
  onUpdateXdfCell: ((XdfTable, Int, Int, Double) -> Unit)? = null,
  onApplyXdfTableOp: ((XdfTable, TableSelectionRange, InterpolationMode, Double) -> Unit)? = null,
  onSelectOffset: (Int) -> Unit,
  onUpdateByte: (Int, Byte) -> Unit,
  onFillRange: (Int, Int, Byte) -> Unit,
  onApplyCustomTableOp: ((TableSelectionRange, InterpolationMode, InterpolationCorners?, Boolean, List<Double>, List<Double>) -> Unit)? = null,
  onApplyCustomXdfOp: ((XdfTable, TableSelectionRange, InterpolationMode, InterpolationCorners?, Boolean) -> Unit)? = null,
  onExportTableCsv: ((suggestedFileName: String, csvContent: String) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var mode by remember { mutableStateOf(preferredMode ?: Map3DMode.TABLE_SURFACE) }
  var palette by remember { mutableStateOf(ColorPalette3D.THERMAL) }
  var showInterpolationDialog by remember { mutableStateOf(false) }

  LaunchedEffect(preferredMode) {
    if (preferredMode != null) {
      mode = preferredMode
    }
  }

  val xdfTables = xdfProfile?.tables.orEmpty()
  val activeXdfTable = remember(xdfTables, selectedXdfTableId) {
    if (selectedXdfTableId != null) xdfTables.find { it.id == selectedXdfTableId } else null
  }

  // 3D camera angles for Binary Mesh & Point Cloud modes
  var rotX by remember { mutableFloatStateOf(45f) } // pitch
  var rotY by remember { mutableFloatStateOf(35f) } // yaw
  var zoom by remember { mutableFloatStateOf(1.0f) }

  var is3DEditActive by remember { mutableStateOf(true) }

  val gridCols = if (mode == Map3DMode.TABLE_SURFACE) (activeXdfTable?.cols ?: tableCols) else 16
  val gridRows = if (mode == Map3DMode.TABLE_SURFACE) (activeXdfTable?.rows ?: tableRows) else 16
  val baseMeshOffset = if (mode == Map3DMode.TABLE_SURFACE) {
    if (activeXdfTable != null) activeXdfTable.address + (xdfProfile?.baseOffset ?: 0) else tableStartOffset
  } else 0

  val surfaceMatrix = remember(activeXdfTable, data, tableStartOffset, tableRows, tableCols, mode, baseMeshOffset, gridRows, gridCols) {
    if (mode == Map3DMode.TABLE_SURFACE && activeXdfTable != null && activeXdfTable.cellValues.isNotEmpty()) {
      activeXdfTable.cellValues
    } else {
      List(gridRows) { r ->
        List(gridCols) { c ->
          val off = baseMeshOffset + r * gridCols + c
          if (off in data.indices) (data[off].toInt() and 0xFF).toDouble() else 0.0
        }
      }
    }
  }
  val surfaceRowLabels = remember(activeXdfTable, gridRows, mode) {
    val axisVals = if (mode == Map3DMode.TABLE_SURFACE) activeXdfTable?.yAxis?.values.orEmpty() else emptyList()
    List(gridRows) { r ->
      axisVals.getOrNull(r)?.roundToInt()?.toString()
        ?: if (mode == Map3DMode.TABLE_SURFACE) {
          listOf("800", "1200", "1600", "2400", "3200", "4000", "4800", "5600").getOrElse(r) { "R$r" }
        } else {
          "Row $r"
        }
    }
  }
  val surfaceColLabels = remember(activeXdfTable, gridCols, mode) {
    val axisVals = if (mode == Map3DMode.TABLE_SURFACE) activeXdfTable?.xAxis?.values.orEmpty() else emptyList()
    List(gridCols) { c ->
      axisVals.getOrNull(c)?.roundToInt()?.toString()
        ?: if (mode == Map3DMode.TABLE_SURFACE) {
          listOf("20", "30", "40", "50", "65", "80", "95", "105").getOrElse(c) { "C$c" }
        } else {
          "Col $c"
        }
    }
  }

  Surface(
    modifier = modifier.testTag("binary_3d_view"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      // Header & Controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(Icons.Default.ViewInAr, contentDescription = null, tint = CyberCyan)
          Spacer(modifier = Modifier.width(6.dp))
          Column {
            Text(
              text = "3D BINARY MAPPING & EDITING",
              style = MaterialTheme.typography.labelSmall.copy(
                color = CyberCyan,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
              )
            )
            Text(
              text = when (mode) {
                Map3DMode.HEIGHTFIELD -> "Heightfield Topology (Height = Byte Value)"
                Map3DMode.TABLE_SURFACE -> if (activeXdfTable != null) {
                  "Engine Surface: ${activeXdfTable.title} (${activeXdfTable.rows}×${activeXdfTable.cols} ${activeXdfTable.units})"
                } else {
                  "2D Table Surface Mesh (${tableRows}×${tableCols} @ 0x%04X)".format(tableStartOffset)
                }
                Map3DMode.POINT_CLOUD -> "3D Byte Triplet Vector Cloud"
              },
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          if (onExportTableCsv != null && mode != Map3DMode.POINT_CLOUD) {
            FilledTonalButton(
              onClick = {
                val exportTitle = when {
                  mode == Map3DMode.TABLE_SURFACE && activeXdfTable != null -> activeXdfTable.title
                  mode == Map3DMode.TABLE_SURFACE -> "Raw Calibration Surface 0x%04X".format(tableStartOffset)
                  else -> "Binary Heightfield Mesh 16x16"
                }
                val csv = TableMathEngine.formatCalibrationTableCsv(
                  tableTitle = exportTitle,
                  matrix = surfaceMatrix,
                  rowLabels = surfaceRowLabels,
                  colLabels = surfaceColLabels,
                  rowAxisTitle = if (mode == Map3DMode.TABLE_SURFACE) (activeXdfTable?.yAxis?.title ?: "RPM") else "Row Index",
                  colAxisTitle = if (mode == Map3DMode.TABLE_SURFACE) (activeXdfTable?.xAxis?.title ?: "MAP kPa") else "Col Offset",
                  unitLabel = if (mode == Map3DMode.TABLE_SURFACE) (activeXdfTable?.units ?: "Raw") else "Byte",
                  baseAddress = baseMeshOffset,
                  decimalPrecision = if (mode == Map3DMode.TABLE_SURFACE && activeXdfTable != null) decimalPrecision else 0,
                )
                onExportTableCsv(TableMathEngine.sanitizeCsvFileName(exportTitle), csv)
              },
              colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.18f)),
              modifier = Modifier.height(34.dp).testTag("btn_export_3d_csv")
            ) {
              Icon(
                Icons.Default.FileDownload,
                contentDescription = "Export 3D Table as CSV",
                tint = CyberCyan,
                modifier = Modifier.height(14.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("Export CSV", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
            }
          }

          IconButton(
            onClick = {
              rotX = 45f
              rotY = 35f
              zoom = 1.0f
            }
          ) {
            Icon(Icons.Default.Refresh, contentDescription = "Reset Camera")
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Mode chips
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          modifier = Modifier
            .weight(1f)
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          FilterChip(
            selected = mode == Map3DMode.TABLE_SURFACE,
            onClick = { mode = Map3DMode.TABLE_SURFACE },
            label = { Text("Table Surface", fontSize = 10.sp) },
            leadingIcon = { Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.height(14.dp)) },
            modifier = Modifier.testTag("chip_3d_table_surface")
          )
          FilterChip(
            selected = mode == Map3DMode.HEIGHTFIELD,
            onClick = { mode = Map3DMode.HEIGHTFIELD },
            label = { Text("Binary Mesh", fontSize = 10.sp) },
            leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = mode == Map3DMode.POINT_CLOUD,
            onClick = { mode = Map3DMode.POINT_CLOUD },
            label = { Text("Point Cloud", fontSize = 10.sp) },
            leadingIcon = { Icon(Icons.Default.ChangeHistory, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
        }

        Spacer(modifier = Modifier.width(6.dp))

        FilledTonalButton(
          onClick = { is3DEditActive = !is3DEditActive },
          colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (is3DEditActive) NeonEmerald.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface
          ),
          modifier = Modifier.height(32.dp).testTag("toggle_3d_edit_mode")
        ) {
          Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
          Text(if (is3DEditActive) "3D Edit: ON" else "3D Edit: OFF", fontSize = 11.sp)
        }
      }

      // Engine Calibration Table Source Selector when in TABLE_SURFACE mode
      if (mode == Map3DMode.TABLE_SURFACE && xdfTables.isNotEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Map Source:",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
          )
          FilterChip(
            selected = activeXdfTable == null,
            onClick = { onSelectXdfTable(null) },
            label = { Text("Raw 8×8 (0x%04X)".format(tableStartOffset), fontSize = 10.sp) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan.copy(alpha = 0.22f)),
            modifier = Modifier.height(28.dp).testTag("chip_3d_source_raw")
          )
          xdfTables.forEach { tbl ->
            val isSel = activeXdfTable?.id == tbl.id
            FilterChip(
              selected = isSel,
              onClick = { onSelectXdfTable(tbl.id) },
              label = { Text("${tbl.title.substringBefore(" (")} (${tbl.rows}×${tbl.cols})", fontSize = 10.sp) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonAmber.copy(alpha = 0.25f)),
              modifier = Modifier.height(28.dp).testTag("chip_3d_source_${tbl.id}")
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      if (mode == Map3DMode.TABLE_SURFACE) {
        CalibrationSurface3DCanvas(
          matrix = surfaceMatrix,
          rowLabels = surfaceRowLabels,
          colLabels = surfaceColLabels,
          unitLabel = activeXdfTable?.units ?: "Raw",
          rowAxisTitle = activeXdfTable?.yAxis?.title ?: "RPM",
          colAxisTitle = activeXdfTable?.xAxis?.title ?: "MAP kPa",
          selection = tableSelection,
          palette = palette,
          decimalPrecision = if (activeXdfTable != null) decimalPrecision else 0,
          onSelectCell = { r, c ->
            onSelectTableCell(r, c)
            val targetOff = baseMeshOffset + r * gridCols + c
            if (targetOff in data.indices) {
              onSelectOffset(targetOff)
            }
          }
        )
      } else {
        // 3D Canvas for Full Binary Mesh & Point Cloud (supports 1-finger drag rotate, 2-finger pinch zoom, mouse wheel zoom)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF070B14))
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
            .pointerInput(mode) {
              awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                  val event = awaitPointerEvent()
                  if (event.type == PointerEventType.Scroll) {
                    val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                    if (dy != 0f) {
                      zoom = (zoom - dy * 0.14f).coerceIn(0.4f, 2.8f)
                      event.changes.forEach { it.consume() }
                    }
                  } else {
                    val pressed = event.changes.count { it.pressed }
                    if (pressed >= 2) {
                      val zc = event.calculateZoom()
                      if (zc != 1f) {
                        zoom = (zoom * zc).coerceIn(0.4f, 2.8f)
                        event.changes.forEach { it.consume() }
                      }
                    } else if (pressed == 1) {
                      val drag = event.calculatePan()
                      if (drag.getDistance() > 1.5f) {
                        rotY += drag.x * 0.6f
                        rotX = (rotX - drag.y * 0.6f).coerceIn(-80f, 80f)
                        event.changes.forEach { it.consume() }
                      }
                    }
                  }
                } while (event.changes.any { it.pressed })
              }
            }
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
          val cx = size.width / 2f
          val cy = size.height / 2f
          val radX = Math.toRadians(rotX.toDouble())
          val radY = Math.toRadians(rotY.toDouble())

          val cosX = cos(radX).toFloat()
          val sinX = sin(radX).toFloat()
          val cosY = cos(radY).toFloat()
          val sinY = sin(radY).toFloat()

          fun project3D(x: Float, y: Float, z: Float): Offset {
            // Yaw (around Y axis)
            val x1 = x * cosY - z * sinY
            val z1 = x * sinY + z * cosY

            // Pitch (around X axis)
            val y2 = y * cosX - z1 * sinX
            val z2 = y * sinX + z1 * cosX

            // Perspective scale
            val fov = 400f * zoom
            val dist = 350f
            val scale = fov / (dist + z2).coerceAtLeast(50f)

            return Offset(cx + x1 * scale, cy + y2 * scale)
          }

          if (mode == Map3DMode.HEIGHTFIELD || mode == Map3DMode.TABLE_SURFACE) {
            // Draw 3D Heightfield Mesh
            val step = if (mode == Map3DMode.TABLE_SURFACE) 24f else 14f
            val startX = -((gridCols - 1) * step) / 2f
            val startZ = -((gridRows - 1) * step) / 2f

            val points = Array(gridRows) { Array(gridCols) { Offset.Zero } }
            val heights = Array(gridRows) { FloatArray(gridCols) }

            for (r in 0 until gridRows) {
              for (c in 0 until gridCols) {
                val byteIdx = baseMeshOffset + r * gridCols + c
                val byteVal = if (byteIdx in data.indices) (data[byteIdx].toInt() and 0xFF) else 0
                val h = -(byteVal / 255f) * 65f // vertical elevation
                heights[r][c] = h
                points[r][c] = project3D(startX + c * step, h, startZ + r * step)
              }
            }

            // Draw grid polygons / lines
            for (r in 0 until gridRows) {
              for (c in 0 until gridCols) {
                val p1 = points[r][c]
                val byteIdx = baseMeshOffset + r * gridCols + c
                val isSelected = byteIdx == selectedOffset
                val inTableBlock = mode == Map3DMode.TABLE_SURFACE && tableSelection.contains(r, c)

                // Connect to right neighbor
                if (c + 1 < gridCols) {
                  val p2 = points[r][c + 1]
                  val color = if (inTableBlock) NeonAmber else get3DColor(heights[r][c], palette)
                  drawLine(
                    color = color.copy(alpha = if (inTableBlock) 0.95f else 0.65f),
                    start = p1,
                    end = p2,
                    strokeWidth = if (inTableBlock) 2.2f else 1.3f
                  )
                }

                // Connect to bottom neighbor
                if (r + 1 < gridRows) {
                  val p3 = points[r + 1][c]
                  val color = if (inTableBlock) NeonAmber else get3DColor(heights[r][c], palette)
                  drawLine(
                    color = color.copy(alpha = if (inTableBlock) 0.95f else 0.65f),
                    start = p1,
                    end = p3,
                    strokeWidth = if (inTableBlock) 2.2f else 1.3f
                  )
                }

                // Draw vertex dots for selected cell or selected multi-cell block
                if (isSelected) {
                  drawCircle(
                    color = CyberCyan,
                    radius = 5.5f,
                    center = p1
                  )
                  drawCircle(
                    color = Color.White,
                    radius = 2.5f,
                    center = p1
                  )
                } else if (inTableBlock) {
                  drawCircle(
                    color = NeonAmber,
                    radius = 3.2f,
                    center = p1
                  )
                }
              }
            }

            // Draw 3D Base Reference Grid
            val corner1 = project3D(startX, 0f, startZ)
            val corner2 = project3D(-startX, 0f, startZ)
            val corner3 = project3D(-startX, 0f, -startZ)
            val corner4 = project3D(startX, 0f, -startZ)

            val baseBox = Path().apply {
              moveTo(corner1.x, corner1.y)
              lineTo(corner2.x, corner2.y)
              lineTo(corner3.x, corner3.y)
              lineTo(corner4.x, corner4.y)
              close()
            }
            drawPath(baseBox, Color(0xFF1E293B), style = Stroke(width = 1.5f))

          } else {
            // Draw 3D Byte Space Cloud (Digram/Trigram Space)
            // Bounding cube in 3D: [-80..80]^3
            val b = 80f
            val c000 = project3D(-b, -b, -b)
            val c100 = project3D(b, -b, -b)
            val c110 = project3D(b, b, -b)
            val c010 = project3D(-b, b, -b)
            val c001 = project3D(-b, -b, b)
            val c101 = project3D(b, -b, b)
            val c111 = project3D(b, b, b)
            val c011 = project3D(-b, b, b)

            val cubeEdges = listOf(
              Pair(c000, c100), Pair(c100, c110), Pair(c110, c010), Pair(c010, c000),
              Pair(c001, c101), Pair(c101, c111), Pair(c111, c011), Pair(c011, c001),
              Pair(c000, c001), Pair(c100, c101), Pair(c110, c111), Pair(c010, c011)
            )
            for (edge in cubeEdges) {
              drawLine(Color(0xFF26334D), edge.first, edge.second, strokeWidth = 1f)
            }

            // Plot consecutive byte triplets (B[i], B[i+1], B[i+2])
            val maxPoints = minOf(data.size - 2, 256)
            for (i in 0 until maxPoints step 2) {
              val x = ((data[i].toInt() and 0xFF) / 255f - 0.5f) * (b * 2)
              val y = -((data[i + 1].toInt() and 0xFF) / 255f - 0.5f) * (b * 2)
              val z = ((data[i + 2].toInt() and 0xFF) / 255f - 0.5f) * (b * 2)

              val pt = project3D(x, y, z)
              val isSelected = i == selectedOffset || (i + 1) == selectedOffset

              drawCircle(
                color = if (isSelected) CyberCyan else getPointColor(data[i].toInt() and 0xFF, palette),
                radius = if (isSelected) 5f else 2.5f,
                center = pt
              )
            }
          }
        }

          // Overlay camera hint
          Text(
            text = "Drag: Rotate | Pinch / Wheel: Zoom (%.1fx)".format(zoom),
            style = MaterialTheme.typography.labelSmall.copy(
              color = Color(0xFF64748B),
              fontFamily = FontFamily.Monospace,
              fontSize = 9.sp
            ),
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(6.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // 3D Interactive Editing Panel
      if (is3DEditActive && mode == Map3DMode.TABLE_SURFACE && activeXdfTable != null) {
        val safeR = tableSelection.activeRow.coerceIn(0, (activeXdfTable.rows - 1).coerceAtLeast(0))
        val safeC = tableSelection.activeCol.coerceIn(0, (activeXdfTable.cols - 1).coerceAtLeast(0))
        val curEng = activeXdfTable.cellValues.getOrNull(safeR)?.getOrNull(safeC) ?: 0.0
        val prec = decimalPrecision.coerceIn(0, 3)
        val cellByteAddr = activeXdfTable.address + (xdfProfile?.baseOffset ?: 0) + (safeR * activeXdfTable.cols + safeC) * activeXdfTable.cellSizeBytes
        val tableEndOffset = activeXdfTable.address + (xdfProfile?.baseOffset ?: 0) + (activeXdfTable.rows * activeXdfTable.cols * activeXdfTable.cellSizeBytes)
        val isBackedByBinary = tableEndOffset <= data.size
        val targetBlock = TableSelectionRange(
          anchorRow = tableSelection.anchorRow.coerceIn(0, activeXdfTable.rows - 1),
          anchorCol = tableSelection.anchorCol.coerceIn(0, activeXdfTable.cols - 1),
          activeRow = safeR,
          activeCol = safeC
        ).let { if (it.isMultiCell) it else TableSelectionRange(0, 0, activeXdfTable.rows - 1, activeXdfTable.cols - 1) }

        var exactCellInput by remember(activeXdfTable.id, safeR, safeC, curEng) {
          mutableStateOf("%.${prec}f".format(Locale.US, curEng))
        }

        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "3D ENGINE TABLE SCULPTOR [$safeR, $safeC] @ 0x%04X".format(Locale.US, cellByteAddr),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  color = NeonEmerald
                )
              )
              Text(
                text = "%.${prec}f %s".format(Locale.US, curEng, activeXdfTable.units).trim(),
                style = MaterialTheme.typography.bodySmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold,
                  color = CyberCyan
                )
              )
            }

            if (!isBackedByBinary) {
              Text(
                text = "Preview surface: open an ECU binary ≥ ${tableEndOffset} B (e.g. Samples → LS1_0411_VE_Spark.bin) for live byte sculpting.",
                fontSize = 10.sp,
                color = NeonAmber,
                modifier = Modifier.padding(top = 4.dp)
              )
            } else {
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                OutlinedTextField(
                  value = exactCellInput,
                  onValueChange = { exactCellInput = it },
                  label = { Text("Exact Value (${activeXdfTable.units})") },
                  singleLine = true,
                  textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                  modifier = Modifier.weight(1f).testTag("input_3d_exact_cell_value")
                )
                FilledTonalButton(
                  onClick = {
                    exactCellInput.toDoubleOrNull()?.let { targetVal ->
                      onUpdateXdfCell?.invoke(activeXdfTable, safeR, safeC, targetVal)
                    }
                  },
                  colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(alpha = 0.25f)),
                  modifier = Modifier.height(48.dp).testTag("btn_3d_set_exact_value")
                ) {
                  Text("Set Cell", fontSize = 11.sp, color = NeonEmerald, fontWeight = FontWeight.Bold)
                }
              }

              Spacer(modifier = Modifier.height(6.dp))
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                FilledTonalButton(
                  onClick = { onUpdateXdfCell?.invoke(activeXdfTable, safeR, safeC, curEng + 1.0) },
                  modifier = Modifier.height(32.dp)
                ) { Text("+1.0", fontSize = 10.sp) }
                FilledTonalButton(
                  onClick = { onUpdateXdfCell?.invoke(activeXdfTable, safeR, safeC, curEng - 1.0) },
                  modifier = Modifier.height(32.dp)
                ) { Text("-1.0", fontSize = 10.sp) }
                FilledTonalButton(
                  onClick = { onUpdateXdfCell?.invoke(activeXdfTable, safeR, safeC, curEng * 1.05) },
                  modifier = Modifier.height(32.dp)
                ) { Text("+5%", fontSize = 10.sp) }
                FilledTonalButton(
                  onClick = { onUpdateXdfCell?.invoke(activeXdfTable, safeR, safeC, curEng * 0.95) },
                  modifier = Modifier.height(32.dp)
                ) { Text("-5%", fontSize = 10.sp) }
                FilledTonalButton(
                  onClick = { onApplyXdfTableOp?.invoke(activeXdfTable, targetBlock, InterpolationMode.BILINEAR_CORNERS, 0.0) },
                  colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonAmber.copy(alpha = 0.22f)),
                  modifier = Modifier.height(32.dp).testTag("btn_3d_xdf_bilinear")
                ) { Text("Bilinear 3D Surface", fontSize = 10.sp, color = NeonAmber) }
                FilledTonalButton(
                  onClick = { onApplyXdfTableOp?.invoke(activeXdfTable, targetBlock, InterpolationMode.SMOOTH_GAUSSIAN, 0.0) },
                  colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(alpha = 0.22f)),
                  modifier = Modifier.height(32.dp).testTag("btn_3d_xdf_smooth")
                ) { Text("Smooth 3D Surface", fontSize = 10.sp, color = NeonEmerald) }
                FilledTonalButton(
                  onClick = { showInterpolationDialog = true },
                  colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.28f)),
                  modifier = Modifier.height(32.dp).testTag("btn_3d_xdf_interpolate_tool")
                ) {
                  Icon(Icons.Default.Tune, contentDescription = "Open Interpolation Tool", tint = CyberCyan, modifier = Modifier.height(12.dp).padding(end = 3.dp))
                  Text("Interpolate...", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      } else if (is3DEditActive && selectedOffset < data.size) {
        val currentByteVal = data[selectedOffset].toInt() and 0xFF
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
                text = "3D VERTEX SCULPTOR (Offset 0x%04X)".format(selectedOffset),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  color = NeonEmerald
                )
              )
              Text(
                text = "Height/Value: $currentByteVal (0x%02X)".format(currentByteVal),
                style = MaterialTheme.typography.bodySmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold,
                  color = CyberCyan
                )
              )
            }

            // Height / Value Slider
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth()
            ) {
              Text("0", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(20.dp))
              Slider(
                value = currentByteVal.toFloat(),
                onValueChange = { newVal ->
                  onUpdateByte(selectedOffset, newVal.toInt().toByte())
                },
                valueRange = 0f..255f,
                modifier = Modifier.weight(1f).testTag("slider_3d_height")
              )
              Text("255", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp))
            }

            // 3D Sculpting tools
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              FilledTonalButton(
                onClick = {
                  // 3D Smooth: Average with adjacent neighbors
                  val prev = if (selectedOffset > 0) data[selectedOffset - 1].toInt() and 0xFF else currentByteVal
                  val next = if (selectedOffset + 1 < data.size) data[selectedOffset + 1].toInt() and 0xFF else currentByteVal
                  val smoothed = ((prev + currentByteVal + next) / 3).toByte()
                  onUpdateByte(selectedOffset, smoothed)
                },
                modifier = Modifier.height(30.dp)
              ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.height(12.dp).padding(end = 4.dp))
                Text("Smooth 3D", fontSize = 10.sp)
              }

              FilledTonalButton(
                onClick = {
                  // Invert 3D height
                  val inverted = (255 - currentByteVal).toByte()
                  onUpdateByte(selectedOffset, inverted)
                },
                modifier = Modifier.height(30.dp)
              ) {
                Text("Invert Height", fontSize = 10.sp)
              }

              FilledTonalButton(
                onClick = {
                  // Peak
                  onUpdateByte(selectedOffset, 0xFF.toByte())
                },
                modifier = Modifier.height(30.dp)
              ) {
                Text("Set Peak (0xFF)", fontSize = 10.sp)
              }

              FilledTonalButton(
                onClick = {
                  // Floor
                  onUpdateByte(selectedOffset, 0x00.toByte())
                },
                modifier = Modifier.height(30.dp)
              ) {
                Text("Flatten (0x00)", fontSize = 10.sp)
              }

              onApplyTableOp?.let { applyOp ->
                FilledTonalButton(
                  onClick = {
                    val targetRange = if (tableSelection.isMultiCell) tableSelection else TableSelectionRange(0, 0, tableRows - 1, tableCols - 1)
                    applyOp(targetRange, InterpolationMode.BILINEAR_CORNERS)
                  },
                  colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonAmber.copy(alpha = 0.22f)),
                  modifier = Modifier.height(30.dp).testTag("btn_3d_bilinear_surface")
                ) {
                  Text("Bilinear Surface", fontSize = 10.sp, color = NeonAmber)
                }
                FilledTonalButton(
                  onClick = {
                    val targetRange = if (tableSelection.isMultiCell) tableSelection else TableSelectionRange(0, 0, tableRows - 1, tableCols - 1)
                    applyOp(targetRange, InterpolationMode.SMOOTH_GAUSSIAN)
                  },
                  colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(alpha = 0.22f)),
                  modifier = Modifier.height(30.dp).testTag("btn_3d_smooth_surface")
                ) {
                  Text("Smooth Surface", fontSize = 10.sp, color = NeonEmerald)
                }
                FilledTonalButton(
                  onClick = { showInterpolationDialog = true },
                  colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.28f)),
                  modifier = Modifier.height(30.dp).testTag("btn_3d_interpolate_tool")
                ) {
                  Icon(Icons.Default.Tune, contentDescription = "Open Interpolation Tool", tint = CyberCyan, modifier = Modifier.height(12.dp).padding(end = 3.dp))
                  Text("Interpolate...", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Palettes & Zoom
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          modifier = Modifier
            .weight(1f)
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          ColorPalette3D.values().forEach { pal ->
            FilterChip(
              selected = palette == pal,
              onClick = { palette = pal },
              label = { Text(pal.label, fontSize = 9.sp) },
              modifier = Modifier.height(26.dp)
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          TextButton(onClick = { zoom = (zoom - 0.2f).coerceAtLeast(0.4f) }) {
            Text("-", fontWeight = FontWeight.Bold)
          }
          TextButton(onClick = { zoom = (zoom + 0.2f).coerceAtMost(2.5f) }) {
            Text("+", fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    if (showInterpolationDialog && surfaceMatrix.isNotEmpty()) {
      val rowAxisNums = remember(activeXdfTable, surfaceRowLabels) {
        activeXdfTable?.yAxis?.values?.takeIf { it.size >= surfaceMatrix.size }
          ?: surfaceRowLabels.mapNotNull { it.toDoubleOrNull() }
      }
      val colAxisNums = remember(activeXdfTable, surfaceColLabels) {
        activeXdfTable?.xAxis?.values?.takeIf { it.size >= (surfaceMatrix.firstOrNull()?.size ?: 0) }
          ?: surfaceColLabels.mapNotNull { it.toDoubleOrNull() }
      }
      TableInterpolationDialog(
        tableTitle = activeXdfTable?.title ?: "Raw Calibration Surface 0x%04X".format(tableStartOffset),
        matrix = surfaceMatrix,
        rowLabels = surfaceRowLabels,
        colLabels = surfaceColLabels,
        rowAxisValues = rowAxisNums,
        colAxisValues = colAxisNums,
        unitLabel = activeXdfTable?.units ?: "Raw",
        initialSelection = tableSelection,
        decimalPrecision = if (activeXdfTable != null) decimalPrecision else 0,
        quantizeToByte = activeXdfTable == null,
        onDismiss = { showInterpolationDialog = false },
        onApply = { targetSel, interpMode, customCorners, useAxisWeight ->
          if (activeXdfTable != null) {
            if (onApplyCustomXdfOp != null) {
              onApplyCustomXdfOp(activeXdfTable, targetSel, interpMode, customCorners, useAxisWeight)
            } else {
              onApplyXdfTableOp?.invoke(activeXdfTable, targetSel, interpMode, 0.0)
            }
          } else {
            if (onApplyCustomTableOp != null) {
              onApplyCustomTableOp(targetSel, interpMode, customCorners, useAxisWeight, rowAxisNums, colAxisNums)
            } else {
              onApplyTableOp?.invoke(targetSel, interpMode)
            }
          }
        }
      )
    }
  }
}

private fun get3DColor(height: Float, palette: ColorPalette3D): Color {
  // height is 0 to -65
  val norm = (-height / 65f).coerceIn(0f, 1f)
  return when (palette) {
    ColorPalette3D.CYBER_NEON -> {
      when {
        norm < 0.25f -> Color(0xFF00B4D8)
        norm < 0.5f -> Color(0xFF00F5D4)
        norm < 0.75f -> Color(0xFFA855F7)
        else -> Color(0xFFF43F5E)
      }
    }
    ColorPalette3D.THERMAL -> {
      when {
        norm < 0.25f -> Color(0xFF3B82F6)
        norm < 0.5f -> Color(0xFF10B981)
        norm < 0.75f -> Color(0xFFF59E0B)
        else -> Color(0xFFEF4444)
      }
    }
    ColorPalette3D.TOPOGRAPHIC -> {
      when {
        norm < 0.2f -> Color(0xFF1E3A8A)
        norm < 0.5f -> Color(0xFF059669)
        norm < 0.8f -> Color(0xFFD97706)
        else -> Color(0xFFF8FAFC)
      }
    }
    ColorPalette3D.MATRIX -> {
      Color(
        red = (norm * 0.1f),
        green = 0.4f + norm * 0.6f,
        blue = (norm * 0.2f)
      )
    }
  }
}

private fun getPointColor(byteVal: Int, palette: ColorPalette3D): Color {
  val norm = byteVal / 255f
  return when (palette) {
    ColorPalette3D.CYBER_NEON -> if (norm > 0.5f) Color(0xFF00E5FF) else Color(0xFFA855F7)
    ColorPalette3D.THERMAL -> if (norm > 0.5f) Color(0xFFEF4444) else Color(0xFF3B82F6)
    ColorPalette3D.TOPOGRAPHIC -> if (norm > 0.5f) Color(0xFF10B981) else Color(0xFF38BDF8)
    ColorPalette3D.MATRIX -> Color(0xFF22C55E)
  }
}
