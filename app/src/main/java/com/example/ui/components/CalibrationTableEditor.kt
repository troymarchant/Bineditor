package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CalibrationLogicEngine
import com.example.model.CalibrationMapPreset
import com.example.model.GraphSliceAxis
import com.example.model.InterpolationCorners
import com.example.model.InterpolationMode
import com.example.model.NumberFormatRadix
import com.example.model.PhysicalUnitMode
import com.example.model.TableSelectionRange
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalibrationTableEditor(
  data: ByteArray,
  tableStartOffset: Int,
  rows: Int = 8,
  cols: Int = 8,
  title: String = "B5913 High-Octane Spark Advance",
  unitLabel: String = "° Degrees",
  baselineData: ByteArray = ByteArray(0),
  unitMode: PhysicalUnitMode = PhysicalUnitMode.RAW_HEX,
  savedPresets: List<CalibrationMapPreset> = CalibrationLogicEngine.builtInPresets,
  selection: TableSelectionRange = TableSelectionRange(),
  isGraphVisible: Boolean = true,
  sliceAxis: GraphSliceAxis = GraphSliceAxis.ROWS,
  byteFormat: NumberFormatRadix = NumberFormatRadix.DECIMAL,
  hoverHighlightEnabled: Boolean = true,
  onUnitModeChange: (PhysicalUnitMode) -> Unit = {},
  onApplyPreset: (CalibrationMapPreset) -> Unit = {},
  onSavePreset: (String, Int, Int, PhysicalUnitMode) -> Unit = { _, _, _, _ -> },
  onSelectionChange: (TableSelectionRange) -> Unit = {},
  onToggleGraph: () -> Unit = {},
  onSliceAxisChange: (GraphSliceAxis) -> Unit = {},
  onApplyTableOp: (TableSelectionRange, InterpolationMode, Double) -> Unit = { _, _, _ -> },
  onApplyCustomInterpolation: ((TableSelectionRange, InterpolationMode, InterpolationCorners?, Boolean, List<Double>, List<Double>) -> Unit)? = null,
  onOpen3DView: (() -> Unit)? = null,
  onUpdateByte: (Int, Byte) -> Unit,
  onFillRange: (Int, Int, Byte) -> Unit,
  onCopyTable: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val totalCells = rows * cols
  var isRangeSelectMode by remember { mutableStateOf(false) }
  var isEditingCell by remember { mutableStateOf(false) }
  var showInterpolationDialog by remember { mutableStateOf(false) }
  var showSavePresetDialog by remember { mutableStateOf(false) }
  var showPresetsStrip by remember { mutableStateOf(false) }
  var presetNameInput by remember { mutableStateOf("") }
  var showDiffOverlay by remember { mutableStateOf(false) }
  var cellSearchQuery by remember { mutableStateOf("") }
  var cellSearchCursor by remember { mutableIntStateOf(0) }
  var editCellText by remember { mutableStateOf("") }
  var hoveredCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }

  // Y axis labels (e.g. Engine RPM)
  val rowLabels = remember(rows) {
    List(rows) { idx ->
      listOf("800", "1200", "1600", "2400", "3200", "4000", "4800", "5600").getOrElse(idx) { "${(idx + 1) * 600}" }
    }
  }

  // X axis labels (e.g. Manifold Pressure kPa / Airflow)
  val colLabels = remember(cols) {
    List(cols) { idx ->
      listOf("20", "30", "40", "50", "65", "80", "95", "105").getOrElse(idx) { "${20 + idx * 12}" }
    }
  }

  val activeRow = selection.activeRow.coerceIn(0, (rows - 1).coerceAtLeast(0))
  val activeCol = selection.activeCol.coerceIn(0, (cols - 1).coerceAtLeast(0))
  val selectedCellIndex = activeRow * cols + activeCol
  val selectedAbsoluteOffset = tableStartOffset + selectedCellIndex
  val selectedByteVal = if (selectedAbsoluteOffset in data.indices) (data[selectedAbsoluteOffset].toInt() and 0xFF) else 0
  val effectiveUnitLabel = if (unitMode == PhysicalUnitMode.RAW_HEX || unitMode == PhysicalUnitMode.DECIMAL) unitLabel else unitMode.shortUnit

  val matrix = remember(data, tableStartOffset, rows, cols, unitMode) {
    List(rows) { r ->
      List(cols) { c ->
        val off = tableStartOffset + r * cols + c
        val raw = if (off in data.indices) (data[off].toInt() and 0xFF).toDouble() else 0.0
        if (unitMode == PhysicalUnitMode.RAW_HEX || unitMode == PhysicalUnitMode.DECIMAL) {
          raw
        } else {
          CalibrationLogicEngine.rawToPhysical(raw, unitMode)
        }
      }
    }
  }

  val matchedCells = remember(data, tableStartOffset, rows, cols, cellSearchQuery, matrix) {
    findMatchingTableCells(
      query = cellSearchQuery,
      rows = rows,
      cols = cols,
      addressForCell = { r, c -> tableStartOffset + r * cols + c },
      rawByteForCell = { r, c ->
        val off = tableStartOffset + r * cols + c
        if (off in data.indices) (data[off].toInt() and 0xFF) else 0
      },
      displayValueForCell = { r, c -> matrix.getOrNull(r)?.getOrNull(c) ?: 0.0 }
    )
  }

  Surface(
    modifier = modifier.testTag("calibration_table_editor"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(Icons.Default.TableChart, contentDescription = null, tint = NeonEmerald)
          Spacer(modifier = Modifier.width(6.dp))
          Column {
            Text(
              text = "2D CALIBRATION TABLE & INTERPOLATOR",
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

        Row(verticalAlignment = Alignment.CenterVertically) {
          onOpen3DView?.let { open3D ->
            FilledTonalButton(
              onClick = open3D,
              colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.2f)),
              modifier = Modifier.height(32.dp).testTag("table_open_3d_button")
            ) {
              Icon(Icons.Default.ViewInAr, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("3D Mesh", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(4.dp))
          }

          IconButton(
            onClick = {
              val sb = StringBuilder()
              sb.append("RPM/MAP,").append(colLabels.joinToString(",")).append("\n")
              for (r in 0 until rows) {
                sb.append(rowLabels.getOrElse(r) { "$r" }).append(",")
                for (c in 0 until cols) {
                  val off = tableStartOffset + r * cols + c
                  val v = if (off in data.indices) (data[off].toInt() and 0xFF) else 0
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
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Selection Mode Chips Row (Single vs Range, Row, Col, All, 2D Graph Toggle)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        FilterChip(
          selected = isRangeSelectMode,
          onClick = { isRangeSelectMode = !isRangeSelectMode },
          label = { Text(if (isRangeSelectMode) "Range Select: ON" else "Range Select", fontSize = 10.sp) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonAmber.copy(alpha = 0.25f)),
          modifier = Modifier.height(30.dp).testTag("table_range_select_chip")
        )
        FilterChip(
          selected = false,
          onClick = {
            onSelectionChange(TableSelectionRange(activeRow, 0, activeRow, cols - 1))
          },
          label = { Text("Select Row", fontSize = 10.sp) },
          modifier = Modifier.height(30.dp).testTag("table_select_row_chip")
        )
        FilterChip(
          selected = false,
          onClick = {
            onSelectionChange(TableSelectionRange(0, activeCol, rows - 1, activeCol))
          },
          label = { Text("Select Col", fontSize = 10.sp) },
          modifier = Modifier.height(30.dp).testTag("table_select_col_chip")
        )
        FilterChip(
          selected = selection.rowRange == 0 until rows && selection.colRange == 0 until cols,
          onClick = {
            onSelectionChange(TableSelectionRange(0, 0, rows - 1, cols - 1))
          },
          label = { Text("All (${rows}×${cols})", fontSize = 10.sp) },
          leadingIcon = { Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.height(14.dp)) },
          modifier = Modifier.height(30.dp).testTag("table_select_all_chip")
        )
        FilterChip(
          selected = isGraphVisible,
          onClick = onToggleGraph,
          label = { Text(if (isGraphVisible) "2D Graph: ON" else "2D Graph", fontSize = 10.sp) },
          leadingIcon = { Icon(Icons.Default.ShowChart, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp)) },
          modifier = Modifier.height(30.dp).testTag("table_toggle_2d_graph")
        )
        FilterChip(
          selected = showDiffOverlay,
          onClick = { showDiffOverlay = !showDiffOverlay },
          label = { Text(if (showDiffOverlay) "Orig Diff: ON" else "Orig Diff", fontSize = 10.sp) },
          leadingIcon = { Icon(Icons.Default.CompareArrows, contentDescription = null, tint = NeonAmber, modifier = Modifier.height(14.dp)) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonAmber.copy(alpha = 0.25f)),
          modifier = Modifier.height(30.dp).testTag("table_toggle_diff_overlay")
        )
        FilterChip(
          selected = showPresetsStrip,
          onClick = { showPresetsStrip = !showPresetsStrip },
          label = { Text("Presets (${savedPresets.size})", fontSize = 10.sp) },
          modifier = Modifier.height(30.dp).testTag("table_presets_chip")
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Physical Calibration Units Strip (Linear & Logarithmic Engine)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Units:",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
        )
        PhysicalUnitMode.entries.forEach { mode ->
          FilterChip(
            selected = unitMode == mode,
            onClick = { onUnitModeChange(mode) },
            label = { Text(mode.shortUnit, fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonPurple.copy(alpha = 0.25f)),
            modifier = Modifier.height(28.dp).testTag("table_unit_${mode.name.lowercase(Locale.US)}")
          )
        }
      }

      if (showPresetsStrip) {
        Spacer(modifier = Modifier.height(6.dp))
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("CALIBRATION MAP PRESETS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
              TextButton(onClick = {
                presetNameInput = "$title (${unitMode.shortUnit})"
                showSavePresetDialog = true
              }) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.height(14.dp), tint = NeonEmerald)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save Preset", fontSize = 10.sp, color = NeonEmerald, fontWeight = FontWeight.Bold)
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              savedPresets.forEach { preset ->
                FilterChip(
                  selected = unitMode == preset.unitMode,
                  onClick = { onApplyPreset(preset) },
                  label = { Text("${preset.name} [${preset.unitMode.shortUnit}]", fontSize = 10.sp) }
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Table Cell Search Bar (Hex address OR numerical value / range)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        OutlinedTextField(
          value = cellSearchQuery,
          onValueChange = {
            cellSearchQuery = it
            cellSearchCursor = 0
          },
          placeholder = { Text("Find cell by hex addr (0x004A) or range (80..120, >=100)...", fontSize = 10.sp) },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan) },
          trailingIcon = {
            if (cellSearchQuery.isNotEmpty()) {
              IconButton(onClick = { cellSearchQuery = "" }) {
                Icon(Icons.Default.Close, contentDescription = "Clear cell search")
              }
            }
          },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
          modifier = Modifier.weight(1f).testTag("table_cell_search_input")
        )
        if (cellSearchQuery.isNotBlank()) {
          FilledTonalButton(
            onClick = {
              if (matchedCells.isNotEmpty()) {
                val (r, c) = matchedCells[cellSearchCursor % matchedCells.size]
                cellSearchCursor = (cellSearchCursor + 1) % matchedCells.size
                onSelectionChange(TableSelectionRange(r, c, r, c))
              }
            },
            enabled = matchedCells.isNotEmpty(),
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (matchedCells.isNotEmpty()) CyberCyan.copy(alpha = 0.22f) else NeonRose.copy(alpha = 0.15f)
            ),
            modifier = Modifier.heightIn(min = 48.dp).testTag("table_cell_search_jump")
          ) {
            Icon(Icons.Default.NearMe, contentDescription = "Jump to matched cell", tint = if (matchedCells.isNotEmpty()) CyberCyan else NeonRose, modifier = Modifier.height(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("${matchedCells.size}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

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
            colLabels.forEachIndexed { colIdx, colLabel ->
              Box(
                modifier = Modifier
                  .width(38.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .clickable {
                    onSelectionChange(TableSelectionRange(0, colIdx, rows - 1, colIdx))
                  },
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = colLabel,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = if (colIdx in selection.colRange) FontWeight.Bold else FontWeight.Normal,
                    color = if (colIdx in selection.colRange) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant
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
              // Y-Axis label (tap selects entire row)
              Text(
                text = rowLabels.getOrElse(r) { "$r" },
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontSize = 10.sp,
                  fontWeight = if (r in selection.rowRange) FontWeight.Bold else FontWeight.SemiBold,
                  color = if (r in selection.rowRange) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                  .width(55.dp)
                  .clickable {
                    onSelectionChange(TableSelectionRange(r, 0, r, cols - 1))
                  }
              )

              for (c in 0 until cols) {
                val cellIdx = r * cols + c
                val cellOffset = tableStartOffset + cellIdx
                val cellValue = if (cellOffset in data.indices) (data[cellOffset].toInt() and 0xFF) else 0
                val baselineByte = if (cellOffset in baselineData.indices) (baselineData[cellOffset].toInt() and 0xFF) else cellValue
                val rawDelta = cellValue - baselineByte
                val isModifiedVsOrig = baselineData.isNotEmpty() && rawDelta != 0
                val isSearchMatch = matchedCells.contains(r to c)
                val isFocusCell = (r == activeRow && c == activeCol)
                val isInSelection = selection.contains(r, c)
                val isHovered = hoverHighlightEnabled && hoveredCell == (r to c)

                val heatColor = getTableHeatColor(cellValue)
                val formattedCell = when {
                  showDiffOverlay && baselineData.isNotEmpty() -> {
                    if (rawDelta == 0) "=" else "%+d".format(Locale.US, rawDelta)
                  }
                  unitMode != PhysicalUnitMode.RAW_HEX && unitMode != PhysicalUnitMode.DECIMAL -> {
                    CalibrationLogicEngine.formatCellValue(cellValue, unitMode)
                  }
                  byteFormat == NumberFormatRadix.HEX -> "%02X".format(Locale.US, cellValue)
                  else -> cellValue.toString()
                }

                val hoverMod = if (hoverHighlightEnabled) {
                  Modifier.pointerInput(r, c) {
                    awaitPointerEventScope {
                      while (true) {
                        val ev = awaitPointerEvent()
                        when (ev.type) {
                          PointerEventType.Enter -> hoveredCell = r to c
                          PointerEventType.Exit -> if (hoveredCell == (r to c)) hoveredCell = null
                        }
                      }
                    }
                  }
                } else Modifier

                Box(
                  modifier = hoverMod
                    .width(44.dp)
                    .height(28.dp)
                    .padding(horizontal = 1.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                      when {
                        isFocusCell -> CyberCyan
                        isSearchMatch -> NeonPurple.copy(alpha = 0.45f)
                        isInSelection -> NeonAmber.copy(alpha = 0.45f)
                        showDiffOverlay && isModifiedVsOrig && rawDelta > 0 -> NeonEmerald.copy(alpha = 0.35f)
                        showDiffOverlay && isModifiedVsOrig && rawDelta < 0 -> NeonRose.copy(alpha = 0.35f)
                        isHovered -> CyberCyan.copy(alpha = 0.25f)
                        else -> heatColor.copy(alpha = 0.35f)
                      }
                    )
                    .border(
                      width = if (isFocusCell || isSearchMatch) 1.5.dp else if (isInSelection || isHovered) 1.2.dp else 1.dp,
                      color = when {
                        isFocusCell -> Color.White
                        isSearchMatch -> CyberCyan
                        isInSelection -> NeonAmber
                        showDiffOverlay && isModifiedVsOrig -> NeonAmber
                        isHovered -> CyberCyan
                        else -> heatColor
                      },
                      shape = RoundedCornerShape(4.dp)
                    )
                    .clickable {
                      if (isRangeSelectMode) {
                        onSelectionChange(selection.copy(activeRow = r, activeCol = c))
                      } else {
                        onSelectionChange(TableSelectionRange(r, c, r, c))
                      }
                      editCellText = CalibrationLogicEngine.formatCellValue(cellValue, unitMode)
                    },
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = formattedCell,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontFamily = FontFamily.Monospace,
                      fontWeight = if (isFocusCell || isInSelection || isSearchMatch || isModifiedVsOrig) FontWeight.Bold else FontWeight.Normal,
                      color = if (isFocusCell) Color.Black else Color.White,
                      fontSize = 10.sp
                    ),
                    maxLines = 1
                  )
                }
              }
            }
          }
        }
      }

      // Synchronized 2D Curve Plotter
      if (isGraphVisible) {
        Spacer(modifier = Modifier.height(8.dp))
        Table2DGraphCanvas(
          matrix = matrix,
          rowLabels = rowLabels,
          colLabels = colLabels,
          unitLabel = unitLabel,
          selection = selection,
          sliceAxis = sliceAxis,
          onSliceAxisChange = onSliceAxisChange,
          onSelectCell = { r, c ->
            onSelectionChange(TableSelectionRange(r, c, r, c))
            editCellText = (matrix.getOrNull(r)?.getOrNull(c)?.toInt() ?: 0).toString()
          }
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Table Math, Interpolation & Adjustments Bar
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
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (selection.isMultiCell) {
                  "Block [${selection.rowRange.first}..${selection.rowRange.last}, ${selection.colRange.first}..${selection.colRange.last}] (${selection.cellCount} cells)"
                } else {
                  "Cell [$activeRow, $activeCol] (0x%04X): $selectedByteVal $unitLabel".format(selectedAbsoluteOffset)
                },
                style = MaterialTheme.typography.bodySmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold,
                  color = if (selection.isMultiCell) NeonAmber else CyberCyan
                )
              )
              if (selection.isMultiCell) {
                Text(
                  text = "Active focus: [$activeRow, $activeCol] = $selectedByteVal",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                )
              }
            }

            FilledTonalButton(
              onClick = { isEditingCell = !isEditingCell },
              modifier = Modifier.heightIn(min = 36.dp)
            ) {
              Text(if (isEditingCell) "Close" else "Set Value", fontSize = 10.sp)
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
                label = { Text("Target ${unitMode.shortUnit}") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
              )
              FilledTonalButton(
                onClick = {
                  val targetByte: Byte? = when (unitMode) {
                    PhysicalUnitMode.RAW_HEX -> {
                      editCellText.trim().removePrefix("0x").toIntOrNull(16)?.coerceIn(0, 255)?.toByte()
                        ?: editCellText.trim().toIntOrNull()?.coerceIn(0, 255)?.toByte()
                    }
                    PhysicalUnitMode.DECIMAL -> {
                      editCellText.trim().toIntOrNull()?.coerceIn(0, 255)?.toByte()
                    }
                    else -> {
                      editCellText.trim().toDoubleOrNull()?.let { phys ->
                        CalibrationLogicEngine.physicalToRawByte(phys, unitMode)
                      }
                    }
                  }
                  if (targetByte != null) {
                    for (r in selection.rowRange) {
                      for (c in selection.colRange) {
                        val off = tableStartOffset + r * cols + c
                        if (off in data.indices) onUpdateByte(off, targetByte)
                      }
                    }
                    isEditingCell = false
                  }
                }
              ) {
                Text("Apply")
              }
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Interpolation Actions Row
          Text(
            text = "INTERPOLATION & SMOOTHING",
            style = MaterialTheme.typography.labelSmall.copy(
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = NeonEmerald
            )
          )
          Spacer(modifier = Modifier.height(4.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            FilledTonalButton(
              onClick = { onApplyTableOp(selection, InterpolationMode.LINEAR_HORIZONTAL, 0.0) },
              colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.2f)),
              modifier = Modifier.height(34.dp).testTag("table_btn_lerp_h")
            ) {
              Text("Lerp H", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
              onClick = { onApplyTableOp(selection, InterpolationMode.LINEAR_VERTICAL, 0.0) },
              colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.2f)),
              modifier = Modifier.height(34.dp).testTag("table_btn_lerp_v")
            ) {
              Text("Lerp V", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
              onClick = { onApplyTableOp(selection, InterpolationMode.BILINEAR_CORNERS, 0.0) },
              colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonAmber.copy(alpha = 0.22f)),
              modifier = Modifier.height(34.dp).testTag("table_btn_bilinear")
            ) {
              Text("Bilinear 2D", fontSize = 10.sp, color = NeonAmber, fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
              onClick = { onApplyTableOp(selection, InterpolationMode.SMOOTH_GAUSSIAN, 0.0) },
              colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(alpha = 0.22f)),
              modifier = Modifier.height(34.dp).testTag("table_btn_smooth")
            ) {
              Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = NeonEmerald, modifier = Modifier.height(12.dp).padding(end = 3.dp))
              Text("Smooth", fontSize = 10.sp, color = NeonEmerald, fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
              onClick = { showInterpolationDialog = true },
              colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.28f)),
              modifier = Modifier.height(34.dp).testTag("table_btn_interpolate_tool")
            ) {
              Icon(Icons.Default.Tune, contentDescription = "Open Interpolation Tool", tint = CyberCyan, modifier = Modifier.height(12.dp).padding(end = 3.dp))
              Text("Interpolate...", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Batch Scalar Adjustments (+1, -1, +5%, -5%, +10)
          Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            FilledTonalButton(
              onClick = { onApplyTableOp(selection, InterpolationMode.ADD_OFFSET, 1.0) },
              modifier = Modifier.weight(1f).height(32.dp)
            ) {
              Text("+1", fontSize = 10.sp)
            }
            FilledTonalButton(
              onClick = { onApplyTableOp(selection, InterpolationMode.ADD_OFFSET, -1.0) },
              modifier = Modifier.weight(1f).height(32.dp)
            ) {
              Text("-1", fontSize = 10.sp)
            }
            FilledTonalButton(
              onClick = { onApplyTableOp(selection, InterpolationMode.SCALE_PERCENT, 5.0) },
              modifier = Modifier.weight(1f).height(32.dp)
            ) {
              Text("+5%", fontSize = 10.sp)
            }
            FilledTonalButton(
              onClick = { onApplyTableOp(selection, InterpolationMode.SCALE_PERCENT, -5.0) },
              modifier = Modifier.weight(1f).height(32.dp)
            ) {
              Text("-5%", fontSize = 10.sp)
            }
            FilledTonalButton(
              onClick = { onApplyTableOp(selection, InterpolationMode.ADD_OFFSET, 10.0) },
              colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonPurple.copy(alpha = 0.2f)),
              modifier = Modifier.weight(1f).height(32.dp)
            ) {
              Text("+10", fontSize = 10.sp, color = NeonPurple)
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
          .height(44.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xFF090E1A))
          .padding(4.dp)
      ) {
        val bins = IntArray(16)
        for (i in 0 until totalCells) {
          val off = tableStartOffset + i
          if (off in data.indices) {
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

    if (showInterpolationDialog) {
      val rowAxisNums = remember(rowLabels) { rowLabels.mapNotNull { it.toDoubleOrNull() } }
      val colAxisNums = remember(colLabels) { colLabels.mapNotNull { it.toDoubleOrNull() } }
      TableInterpolationDialog(
        tableTitle = title,
        matrix = matrix,
        rowLabels = rowLabels,
        colLabels = colLabels,
        rowAxisValues = rowAxisNums,
        colAxisValues = colAxisNums,
        unitLabel = effectiveUnitLabel,
        initialSelection = selection,
        decimalPrecision = unitMode.precision,
        quantizeToByte = unitMode == PhysicalUnitMode.RAW_HEX || unitMode == PhysicalUnitMode.DECIMAL,
        onDismiss = { showInterpolationDialog = false },
        onApply = { targetSel, mode, customCorners, useAxisWeight ->
          if (onApplyCustomInterpolation != null) {
            onApplyCustomInterpolation(targetSel, mode, customCorners, useAxisWeight, rowAxisNums, colAxisNums)
          } else {
            onSelectionChange(targetSel)
            onApplyTableOp(targetSel, mode, 0.0)
          }
        }
      )
    }

    if (showSavePresetDialog) {
      AlertDialog(
        onDismissRequest = { showSavePresetDialog = false },
        title = { Text("Save Calibration Map Preset") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Saves ${rows}×${cols} geometry and ${unitMode.label} transfer formula.",
              style = MaterialTheme.typography.bodySmall
            )
            OutlinedTextField(
              value = presetNameInput,
              onValueChange = { presetNameInput = it },
              label = { Text("Preset Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              onSavePreset(presetNameInput, rows, cols, unitMode)
              showSavePresetDialog = false
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald)
          ) {
            Text("Save", color = Color.Black, fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          OutlinedButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
        }
      )
    }
  }
}

internal fun findMatchingTableCells(
  query: String,
  rows: Int,
  cols: Int,
  addressForCell: (Int, Int) -> Int,
  rawByteForCell: (Int, Int) -> Int,
  displayValueForCell: (Int, Int) -> Double,
): List<Pair<Int, Int>> {
  val q = query.trim()
  if (q.isBlank()) return emptyList()

  val hexAddr = if (q.startsWith("0x", ignoreCase = true) || q.startsWith("$")) {
    q.removePrefix("0x").removePrefix("0X").removePrefix("$").toIntOrNull(16)
  } else null

  // Range syntax: "80..120" or "80-120"
  val rangeParts = Regex("^(-?\\d+(?:\\.\\d+)?)\\s*(?:\\.\\.|to|-)\\s*(-?\\d+(?:\\.\\d+)?)$", RegexOption.IGNORE_CASE).find(q)
  val rangeMinMax = rangeParts?.let {
    val a = it.groupValues[1].toDoubleOrNull()
    val b = it.groupValues[2].toDoubleOrNull()
    if (a != null && b != null) minOf(a, b) to maxOf(a, b) else null
  }

  val opMatch = Regex("^(>=|<=|>|<|=)\\s*(-?\\d+(?:\\.\\d+)?)$").find(q)
  val exactNum = q.toDoubleOrNull()

  val results = mutableListOf<Pair<Int, Int>>()
  for (r in 0 until rows) {
    for (c in 0 until cols) {
      val addr = addressForCell(r, c)
      val raw = rawByteForCell(r, c)
      val phys = displayValueForCell(r, c)
      val matches = when {
        hexAddr != null -> addr == hexAddr || "%04X".format(Locale.US, addr).contains(q.removePrefix("0x"), ignoreCase = true)
        rangeMinMax != null -> (phys in rangeMinMax.first..rangeMinMax.second) || (raw.toDouble() in rangeMinMax.first..rangeMinMax.second)
        opMatch != null -> {
          val op = opMatch.groupValues[1]
          val target = opMatch.groupValues[2].toDoubleOrNull() ?: Double.NaN
          when (op) {
            ">=" -> phys >= target || raw >= target
            "<=" -> phys <= target || raw <= target
            ">" -> phys > target || raw > target
            "<" -> phys < target || raw < target
            else -> kotlin.math.abs(phys - target) < 0.5 || raw.toDouble() == target
          }
        }
        exactNum != null -> kotlin.math.abs(phys - exactNum) < 0.5 || raw == exactNum.toInt()
        else -> "%04X".format(Locale.US, addr).contains(q, ignoreCase = true)
      }
      if (matches) results.add(r to c)
    }
  }
  return results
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
