package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.example.model.GraphSliceAxis
import com.example.model.InterpolationCorners
import com.example.model.InterpolationMode
import com.example.model.TableMathEngine
import com.example.model.TableSelectionRange
import com.example.model.TunerProXdfEngine
import com.example.model.XdfFlag
import com.example.model.XdfProfile
import com.example.model.XdfScalar
import com.example.model.XdfTable
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import kotlin.math.roundToInt

/**
 * TunerPro XDF Parameter Engine UI.
 * Interprets raw .bin calibration files into engineering scalars, tables, and bit switches.
 */
@Composable
fun TunerProXdfView(
  activeProfile: XdfProfile?,
  availableProfiles: List<XdfProfile>,
  onSelectProfile: (XdfProfile) -> Unit,
  onImportXdfXml: (String) -> Unit,
  onUpdateScalar: (XdfScalar, Double) -> Unit,
  onToggleFlag: (XdfFlag, Boolean) -> Unit,
  onUpdateTableCell: (XdfTable, Int, Int, Double) -> Unit,
  onJumpToOffset: (Int) -> Unit,
  onOpenSaveDialog: () -> Unit,
  data: ByteArray = ByteArray(0),
  baselineData: ByteArray = ByteArray(0),
  decimalPrecision: Int = 2,
  selection: TableSelectionRange = TableSelectionRange(),
  sliceAxis: GraphSliceAxis = GraphSliceAxis.ROWS,
  hoverHighlightEnabled: Boolean = true,
  onSelectionChange: (TableSelectionRange) -> Unit = {},
  onSliceAxisChange: (GraphSliceAxis) -> Unit = {},
  onApplyXdfTableOperation: (XdfTable, TableSelectionRange, InterpolationMode, Double) -> Unit = { _, _, _, _ -> },
  onApplyCustomXdfInterpolation: ((XdfTable, TableSelectionRange, InterpolationMode, InterpolationCorners?, Boolean) -> Unit)? = null,
  onOpen3DSurface: (XdfTable) -> Unit = {},
  onExportTableCsv: (suggestedFileName: String, csvContent: String) -> Unit = { _, _ -> },
  onOpenTableWindow: ((XdfTable) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) } // 0: Scalars, 1: Bit Switches / Flags, 2: Tables, 3: Import / Export XDF
  var searchQuery by remember { mutableStateOf("") }
  var showImportBox by remember { mutableStateOf(false) }
  var rawXdfInput by remember { mutableStateOf("") }

  val profile = activeProfile ?: TunerProXdfEngine.builtInProfiles.first()

  Column(modifier = modifier.fillMaxSize().padding(8.dp)) {

    // Profile Selector Header
    ElevatedCard(
      colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth().testTag("xdf_profile_header")
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(NeonAmber)
                .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
              Text(
                text = "TUNERPRO XDF",
                fontWeight = FontWeight.Black,
                color = Color.Black,
                fontSize = 11.sp,
                letterSpacing = 1.sp
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = profile.name,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1
              )
              Text(
                text = profile.ecmFamily,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          Row {
            Button(
              onClick = onOpenSaveDialog,
              colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
              modifier = Modifier.height(32.dp).testTag("button_export_xdf_format")
            ) {
              Icon(Icons.Default.Save, contentDescription = null, tint = Color.Black, modifier = Modifier.height(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Save As...", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Profile quick chips
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("ECU Definition:", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          availableProfiles.forEach { p ->
            val isSel = p.id == profile.id
            FilterChip(
              selected = isSel,
              onClick = { onSelectProfile(p) },
              label = { Text(p.name.substringBefore(" ("), fontSize = 11.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = NeonAmber.copy(alpha = 0.25f)
              )
            )
          }

          FilterChip(
            selected = showImportBox,
            onClick = { showImportBox = !showImportBox },
            label = { Text("+ Import .XDF XML", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
        }

        if (showImportBox) {
          Spacer(modifier = Modifier.height(8.dp))
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(8.dp)
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text("Paste TunerPro .XDF Definition XML text:", fontWeight = FontWeight.Bold, fontSize = 11.sp)
              Spacer(modifier = Modifier.height(4.dp))
              OutlinedTextField(
                value = rawXdfInput,
                onValueChange = { rawXdfInput = it },
                placeholder = { Text("<XDFFORMAT version=\"1.60\"><XDFCONSTANT>...</XDFCONSTANT></XDFFORMAT>") },
                modifier = Modifier.fillMaxWidth().height(100.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp)
              )
              Spacer(modifier = Modifier.height(6.dp))
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                  onClick = {
                    if (rawXdfInput.isNotBlank()) {
                      onImportXdfXml(rawXdfInput)
                      showImportBox = false
                      rawXdfInput = ""
                    }
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald)
                ) {
                  Text("Parse & Apply XDF", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Navigation Sub-tabs: Scalars, Flags/Switches, Tables
    TabRow(
      selectedTabIndex = selectedTab,
      containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
      Tab(
        selected = selectedTab == 0,
        onClick = { selectedTab = 0 },
        text = { Text("Scalars (${profile.scalars.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
        icon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.height(14.dp)) }
      )
      Tab(
        selected = selectedTab == 1,
        onClick = { selectedTab = 1 },
        text = { Text("Bit Switches (${profile.flags.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
        icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.height(14.dp)) }
      )
      Tab(
        selected = selectedTab == 2,
        onClick = { selectedTab = 2 },
        text = { Text("Tables (${profile.tables.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
        icon = { Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.height(14.dp)) }
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Search bar for parameters
    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      placeholder = { Text("Search parameters (e.g. 'rev', 'fan', 'vats', 'spark')...") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().height(52.dp).testTag("xdf_search_field"),
      colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = NeonAmber,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline
      )
    )

    Spacer(modifier = Modifier.height(8.dp))

    // TAB CONTENTS
    when (selectedTab) {
      0 -> {
        // SCALARS TAB
        val filteredScalars = if (searchQuery.isBlank()) profile.scalars else {
          profile.scalars.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
          }
        }

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(filteredScalars) { scalar ->
            ScalarEditorCard(
              scalar = scalar,
              baseOffset = profile.baseOffset,
              decimalPrecision = decimalPrecision,
              onUpdateValue = { newVal -> onUpdateScalar(scalar, newVal) },
              onJump = { onJumpToOffset(scalar.address + profile.baseOffset) }
            )
          }
        }
      }

      1 -> {
        // BIT SWITCHES & FLAGS TAB
        val filteredFlags = if (searchQuery.isBlank()) profile.flags else {
          profile.flags.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
          }
        }

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(filteredFlags) { flag ->
            FlagEditorCard(
              flag = flag,
              baseOffset = profile.baseOffset,
              onToggle = { enable -> onToggleFlag(flag, enable) },
              onJump = { onJumpToOffset(flag.address + profile.baseOffset) }
            )
          }
        }
      }

      2 -> {
        // TABLES TAB
        val filteredTables = if (searchQuery.isBlank()) profile.tables else {
          profile.tables.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
          }
        }

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          items(filteredTables) { table ->
            TableEditorCard(
              table = table,
              baseOffset = profile.baseOffset,
              data = data,
              baselineData = baselineData,
              decimalPrecision = decimalPrecision,
              selection = selection,
              sliceAxis = sliceAxis,
              hoverHighlightEnabled = hoverHighlightEnabled,
              onSelectionChange = onSelectionChange,
              onSliceAxisChange = onSliceAxisChange,
              onUpdateCell = { r, c, v -> onUpdateTableCell(table, r, c, v) },
              onApplyTableOperation = { sel, mode, op -> onApplyXdfTableOperation(table, sel, mode, op) },
              onApplyCustomInterpolation = if (onApplyCustomXdfInterpolation != null) {
                { sel, mode, corners, weight -> onApplyCustomXdfInterpolation(table, sel, mode, corners, weight) }
              } else null,
              onOpenFull3D = { onOpen3DSurface(table) },
              onOpenInWindow = onOpenTableWindow?.let { cb -> { cb(table) } },
              onExportCsv = {
                val rLabels = List(table.rows) { r -> table.yAxis?.values?.getOrNull(r)?.roundToInt()?.toString() ?: "R$r" }
                val cLabels = List(table.cols) { c -> table.xAxis?.values?.getOrNull(c)?.roundToInt()?.toString() ?: "C$c" }
                val csv = TableMathEngine.formatCalibrationTableCsv(
                  tableTitle = table.title,
                  matrix = table.cellValues,
                  rowLabels = rLabels,
                  colLabels = cLabels,
                  rowAxisTitle = table.yAxis?.title ?: "RPM",
                  colAxisTitle = table.xAxis?.title ?: "MAP kPa",
                  unitLabel = table.units,
                  baseAddress = table.address + profile.baseOffset,
                  decimalPrecision = decimalPrecision,
                )
                onExportTableCsv(TableMathEngine.sanitizeCsvFileName(table.title), csv)
              },
              onJump = { onJumpToOffset(table.address + profile.baseOffset) }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ScalarEditorCard(
  scalar: XdfScalar,
  baseOffset: Int,
  decimalPrecision: Int,
  onUpdateValue: (Double) -> Unit,
  onJump: () -> Unit,
) {
  var isEditing by remember { mutableStateOf(false) }
  var editInput by remember { mutableStateOf(scalar.humanValue.toString()) }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("scalar_card_${scalar.id}")
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black)
                .clickable { onJump() }
                .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = "0x%04X".format(scalar.address + baseOffset),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  color = CyberCyan,
                  fontSize = 10.sp
                )
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = scalar.title,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp
            )
          }

          if (scalar.description.isNotBlank()) {
            Text(
              text = scalar.description,
              fontSize = 11.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        val prec = decimalPrecision.coerceIn(0, 3)
        // Live human value badge
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(NeonAmber.copy(alpha = 0.2f))
            .border(1.dp, NeonAmber, RoundedCornerShape(8.dp))
            .clickable {
              editInput = "%.${prec}f".format(scalar.humanValue)
              isEditing = !isEditing
            }
            .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
          Text(
            text = "%.${prec}f %s".format(scalar.humanValue, scalar.units).trim(),
            style = MaterialTheme.typography.bodyMedium.copy(
              fontWeight = FontWeight.Black,
              fontFamily = FontFamily.Monospace,
              color = NeonAmber,
              fontSize = 13.sp
            )
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Equation and metadata formula note
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Formula: ${scalar.equation} | Raw: 0x%04X (%d)".format(scalar.rawValue, scalar.rawValue),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp
          )
        )

        TextButton(
          onClick = {
            editInput = "%.2f".format(scalar.humanValue)
            isEditing = !isEditing
          }
        ) {
          Text(if (isEditing) "Done" else "Edit Value", fontSize = 11.sp, color = CyberCyan)
        }
      }

      // Interactive Editor (Slider or Direct Value Input)
      AnimatedVisibility(visible = isEditing) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(10.dp)
        ) {
          Text("Adjust ${scalar.units} value directly:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
          Spacer(modifier = Modifier.height(4.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            OutlinedTextField(
              value = editInput,
              onValueChange = { editInput = it },
              modifier = Modifier.weight(1f).height(50.dp),
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
              onClick = {
                val parsed = editInput.toDoubleOrNull()
                if (parsed != null) {
                  onUpdateValue(parsed)
                  isEditing = false
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald)
            ) {
              Text("Apply", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
          }

          if (scalar.maxVal > scalar.minVal && scalar.maxVal - scalar.minVal <= 10000) {
            Spacer(modifier = Modifier.height(8.dp))
            Slider(
              value = scalar.humanValue.coerceIn(scalar.minVal, scalar.maxVal).toFloat(),
              onValueChange = {
                editInput = "%.1f".format(it)
                onUpdateValue(it.toDouble())
              },
              valueRange = scalar.minVal.toFloat()..scalar.maxVal.toFloat(),
              colors = SliderDefaults.colors(thumbColor = NeonAmber, activeTrackColor = NeonAmber)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FlagEditorCard(
  flag: XdfFlag,
  baseOffset: Int,
  onToggle: (Boolean) -> Unit,
  onJump: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("flag_card_${flag.id}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(Color.Black)
              .clickable { onJump() }
              .padding(horizontal = 6.dp, vertical = 2.dp)
          ) {
            Text(
              text = "0x%04X (Bit 0x%02X)".format(flag.address + baseOffset, flag.bitMask),
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                color = NeonPurple,
                fontSize = 10.sp
              )
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = flag.title,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
          )
        }

        if (flag.description.isNotBlank()) {
          Text(
            text = flag.description,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      Switch(
        checked = flag.isEnabled,
        onCheckedChange = { onToggle(it) },
        colors = SwitchDefaults.colors(
          checkedThumbColor = NeonEmerald,
          checkedTrackColor = NeonEmerald.copy(alpha = 0.4f)
        ),
        modifier = Modifier.testTag("switch_${flag.id}")
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TableEditorCard(
  table: XdfTable,
  baseOffset: Int,
  data: ByteArray,
  baselineData: ByteArray,
  decimalPrecision: Int,
  selection: TableSelectionRange,
  sliceAxis: GraphSliceAxis,
  hoverHighlightEnabled: Boolean,
  onSelectionChange: (TableSelectionRange) -> Unit,
  onSliceAxisChange: (GraphSliceAxis) -> Unit,
  onUpdateCell: (Int, Int, Double) -> Unit,
  onApplyTableOperation: (TableSelectionRange, InterpolationMode, Double) -> Unit,
  onApplyCustomInterpolation: ((TableSelectionRange, InterpolationMode, InterpolationCorners?, Boolean) -> Unit)? = null,
  onOpenFull3D: () -> Unit,
  onExportCsv: () -> Unit,
  onJump: () -> Unit,
  onOpenInWindow: (() -> Unit)? = null,
) {
  val prec = decimalPrecision.coerceIn(0, 3)
  val rows = table.rows.coerceAtLeast(1)
  val cols = table.cols.coerceAtLeast(1)
  val safeSel = TableSelectionRange(
    anchorRow = selection.anchorRow.coerceIn(0, rows - 1),
    anchorCol = selection.anchorCol.coerceIn(0, cols - 1),
    activeRow = selection.activeRow.coerceIn(0, rows - 1),
    activeCol = selection.activeCol.coerceIn(0, cols - 1),
  )

  var isRangeSelectMode by remember { mutableStateOf(false) }
  var isGraphVisible by remember { mutableStateOf(true) }
  var is3DSurfaceVisible by remember { mutableStateOf(false) }
  var showDiffOverlay by remember { mutableStateOf(false) }
  var cellSearchQuery by remember { mutableStateOf("") }
  var cellSearchCursor by remember { mutableIntStateOf(0) }
  var isEditingCell by remember { mutableStateOf(false) }
  var showInterpolationDialog by remember { mutableStateOf(false) }
  var editCellText by remember { mutableStateOf("") }
  var hoveredCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }

  val matchedCells = remember(table.id, table.cellValues, cellSearchQuery, data, baseOffset) {
    findMatchingTableCells(
      query = cellSearchQuery,
      rows = rows,
      cols = cols,
      addressForCell = { r, c -> table.address + baseOffset + (r * cols + c) * table.cellSizeBytes },
      rawByteForCell = { r, c ->
        val off = table.address + baseOffset + (r * cols + c) * table.cellSizeBytes
        if (off in data.indices) (data[off].toInt() and 0xFF) else 0
      },
      displayValueForCell = { r, c -> table.cellValues.getOrNull(r)?.getOrNull(c) ?: 0.0 }
    )
  }

  val rowLabels = remember(table.id, rows) {
    val axisVals = table.yAxis?.values.orEmpty()
    List(rows) { r -> axisVals.getOrNull(r)?.roundToInt()?.toString() ?: "R$r" }
  }
  val colLabels = remember(table.id, cols) {
    val axisVals = table.xAxis?.values.orEmpty()
    List(cols) { c -> axisVals.getOrNull(c)?.roundToInt()?.toString() ?: "C$c" }
  }

  val activeValue = table.cellValues.getOrNull(safeSel.activeRow)?.getOrNull(safeSel.activeCol) ?: 0.0

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("table_card_${table.id}")
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black)
                .clickable { onJump() }
                .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = "0x%04X".format(table.address + baseOffset),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  color = CyberCyan,
                  fontSize = 10.sp
                )
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = table.title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
          }
          Text(
            text = "${table.rows}×${table.cols} (${table.units}) • Eq: ${table.cellEquation}",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
          if (onOpenInWindow != null) {
            IconButton(
              onClick = onOpenInWindow,
              modifier = Modifier.testTag("xdf_table_open_window_${table.id}")
            ) {
              Icon(
                imageVector = Icons.Default.OpenInNew,
                contentDescription = "Open ${table.title} in window",
                tint = CyberCyan,
              )
            }
          }
          FilterChip(
            selected = isGraphVisible,
            onClick = { isGraphVisible = !isGraphVisible },
            label = { Text(if (isGraphVisible) "2D ON" else "2D", fontSize = 10.sp) },
            leadingIcon = { Icon(Icons.Default.ShowChart, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp)) },
            modifier = Modifier.heightIn(min = 48.dp)
          )
          FilterChip(
            selected = is3DSurfaceVisible,
            onClick = { is3DSurfaceVisible = !is3DSurfaceVisible },
            label = { Text(if (is3DSurfaceVisible) "3D ON" else "3D Map", fontSize = 10.sp) },
            leadingIcon = { Icon(Icons.Default.ViewInAr, contentDescription = null, tint = NeonAmber, modifier = Modifier.height(14.dp)) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonAmber.copy(alpha = 0.25f)),
            modifier = Modifier.heightIn(min = 48.dp).testTag("xdf_table_3d_toggle_${table.id}")
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Selection Mode Chips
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
          modifier = Modifier.height(28.dp)
        )
        FilterChip(
          selected = false,
          onClick = { onSelectionChange(TableSelectionRange(safeSel.activeRow, 0, safeSel.activeRow, cols - 1)) },
          label = { Text("Row", fontSize = 10.sp) },
          modifier = Modifier.height(28.dp)
        )
        FilterChip(
          selected = false,
          onClick = { onSelectionChange(TableSelectionRange(0, safeSel.activeCol, rows - 1, safeSel.activeCol)) },
          label = { Text("Col", fontSize = 10.sp) },
          modifier = Modifier.height(28.dp)
        )
        FilterChip(
          selected = safeSel.rowRange == 0 until rows && safeSel.colRange == 0 until cols,
          onClick = { onSelectionChange(TableSelectionRange(0, 0, rows - 1, cols - 1)) },
          label = { Text("All", fontSize = 10.sp) },
          leadingIcon = { Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.height(12.dp)) },
          modifier = Modifier.height(28.dp)
        )
        FilterChip(
          selected = showDiffOverlay,
          onClick = { showDiffOverlay = !showDiffOverlay },
          label = { Text(if (showDiffOverlay) "Diff: ON" else "Orig Diff", fontSize = 10.sp) },
          leadingIcon = { Icon(Icons.Default.CompareArrows, contentDescription = null, tint = NeonAmber, modifier = Modifier.height(12.dp)) },
          modifier = Modifier.height(28.dp)
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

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
          placeholder = { Text("Search cell hex (0x...) or range (15..35, >=80)...", fontSize = 10.sp) },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan) },
          trailingIcon = {
            if (cellSearchQuery.isNotEmpty()) {
              IconButton(onClick = { cellSearchQuery = "" }) {
                Icon(Icons.Default.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
          modifier = Modifier.weight(1f).testTag("xdf_cell_search_${table.id}")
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
            modifier = Modifier.height(48.dp)
          ) {
            Icon(Icons.Default.NearMe, contentDescription = "Jump", tint = CyberCyan, modifier = Modifier.height(14.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("${matchedCells.size}", fontSize = 10.sp, fontFamily = FontFamily.Monospace)
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Interactive Engineering Matrix
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color.Black.copy(alpha = 0.55f))
          .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
          .padding(8.dp)
          .horizontalScroll(rememberScrollState())
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          // Column axis header
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "R \\ C",
              fontSize = 9.sp,
              fontFamily = FontFamily.Monospace,
              color = CyberCyan,
              modifier = Modifier.width(34.dp)
            )
            colLabels.forEachIndexed { c, lbl ->
              Box(
                modifier = Modifier
                  .width(46.dp)
                  .clip(RoundedCornerShape(3.dp))
                  .clickable { onSelectionChange(TableSelectionRange(0, c, rows - 1, c)) },
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = lbl,
                  fontSize = 9.sp,
                  fontFamily = FontFamily.Monospace,
                  fontWeight = if (c in safeSel.colRange) FontWeight.Bold else FontWeight.Normal,
                  color = if (c in safeSel.colRange) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }

          table.cellValues.forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = rowLabels.getOrElse(r) { "R$r" },
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (r in safeSel.rowRange) FontWeight.Bold else FontWeight.Normal,
                color = if (r in safeSel.rowRange) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                  .width(34.dp)
                  .clickable { onSelectionChange(TableSelectionRange(r, 0, r, cols - 1)) }
              )

              row.forEachIndexed { c, cellVal ->
                val isFocus = r == safeSel.activeRow && c == safeSel.activeCol
                val isInSel = safeSel.contains(r, c)
                val isSearchMatch = matchedCells.contains(r to c)
                val cellAddr = table.address + baseOffset + (r * cols + c) * table.cellSizeBytes
                val isDiffModified = baselineData.isNotEmpty() && cellAddr in data.indices && cellAddr in baselineData.indices &&
                  data[cellAddr] != baselineData[cellAddr]
                val isHovered = hoverHighlightEnabled && hoveredCell == (r to c)

                val hoverMod = if (hoverHighlightEnabled) {
                  Modifier.pointerInput(table.id, r, c) {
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
                    .width(46.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                      when {
                        isFocus -> CyberCyan
                        isSearchMatch -> NeonPurple.copy(alpha = 0.45f)
                        isInSel -> NeonAmber.copy(alpha = 0.35f)
                        showDiffOverlay && isDiffModified -> NeonAmber.copy(alpha = 0.25f)
                        isHovered -> CyberCyan.copy(alpha = 0.25f)
                        else -> CyberCyan.copy(alpha = 0.12f)
                      }
                    )
                    .border(
                      width = if (isFocus || isSearchMatch) 1.5.dp else if (isInSel || isHovered || (showDiffOverlay && isDiffModified)) 1.dp else 0.5.dp,
                      color = when {
                        isFocus -> Color.White
                        isSearchMatch -> CyberCyan
                        isInSel -> NeonAmber
                        showDiffOverlay && isDiffModified -> NeonAmber
                        isHovered -> CyberCyan
                        else -> CyberCyan.copy(alpha = 0.3f)
                      },
                      shape = RoundedCornerShape(4.dp)
                    )
                    .clickable {
                      if (isRangeSelectMode) {
                        onSelectionChange(safeSel.copy(activeRow = r, activeCol = c))
                      } else {
                        onSelectionChange(TableSelectionRange(r, c, r, c))
                      }
                      editCellText = "%.${prec}f".format(cellVal)
                    },
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = "%.${prec}f".format(cellVal),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isFocus || isInSel || isSearchMatch || isDiffModified) FontWeight.Bold else FontWeight.Normal,
                    color = if (isFocus) Color.Black else Color.White
                  )
                }
              }
            }
          }
        }
      }

      if (isGraphVisible && table.cellValues.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        Table2DGraphCanvas(
          matrix = table.cellValues,
          rowLabels = rowLabels,
          colLabels = colLabels,
          unitLabel = table.units,
          selection = safeSel,
          sliceAxis = sliceAxis,
          onSliceAxisChange = onSliceAxisChange,
          onSelectCell = { r, c ->
            onSelectionChange(TableSelectionRange(r, c, r, c))
            val v = table.cellValues.getOrNull(r)?.getOrNull(c) ?: 0.0
            editCellText = "%.${prec}f".format(v)
          }
        )
      }

      if (is3DSurfaceVisible && table.cellValues.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        CalibrationSurface3DCanvas(
          matrix = table.cellValues,
          rowLabels = rowLabels,
          colLabels = colLabels,
          unitLabel = table.units,
          rowAxisTitle = table.yAxis?.title ?: "RPM",
          colAxisTitle = table.xAxis?.title ?: "MAP kPa",
          selection = safeSel,
          palette = ColorPalette3D.THERMAL,
          decimalPrecision = prec,
          onSelectCell = { r, c ->
            onSelectionChange(TableSelectionRange(r, c, r, c))
            val v = table.cellValues.getOrNull(r)?.getOrNull(c) ?: 0.0
            editCellText = "%.${prec}f".format(v)
          }
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically
        ) {
          TextButton(
            onClick = onExportCsv,
            modifier = Modifier.testTag("btn_xdf_export_3d_csv_${table.id}")
          ) {
            Icon(Icons.Default.FileDownload, contentDescription = "Export 3D Table CSV", tint = NeonEmerald, modifier = Modifier.height(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Export 3D CSV", fontSize = 11.sp, color = NeonEmerald, fontWeight = FontWeight.Bold)
          }
          TextButton(onClick = onOpenFull3D) {
            Icon(Icons.Default.ViewInAr, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Open in Full 3D Sculptor", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Active Selection Readout & Engineering Value Editor
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = if (safeSel.isMultiCell) {
            "Block [${safeSel.rowRange.first}..${safeSel.rowRange.last}, ${safeSel.colRange.first}..${safeSel.colRange.last}] (${safeSel.cellCount} cells)"
          } else {
            "Cell [${safeSel.activeRow}, ${safeSel.activeCol}] = %.${prec}f %s".format(activeValue, table.units)
          },
          fontSize = 11.sp,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Bold,
          color = if (safeSel.isMultiCell) NeonAmber else CyberCyan,
          modifier = Modifier.weight(1f)
        )

        TextButton(
          onClick = {
            editCellText = "%.${prec}f".format(activeValue)
            isEditingCell = !isEditingCell
          }
        ) {
          Text(if (isEditingCell) "Close" else "Edit Value", fontSize = 11.sp, color = CyberCyan)
        }
      }

      AnimatedVisibility(visible = isEditingCell) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = editCellText,
            onValueChange = { editCellText = it },
            label = { Text("Target ${table.units}") },
            singleLine = true,
            modifier = Modifier.weight(1f).height(52.dp),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
          )
          Button(
            onClick = {
              val parsed = editCellText.toDoubleOrNull()
              if (parsed != null) {
                for (r in safeSel.rowRange) {
                  for (c in safeSel.colRange) {
                    onUpdateCell(r, c, parsed)
                  }
                }
                isEditingCell = false
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text("Apply", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
          }
        }
      }

      // Interpolation & Math Operations for XDF Table
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        FilledTonalButton(
          onClick = { onApplyTableOperation(safeSel, InterpolationMode.LINEAR_HORIZONTAL, 0.0) },
          colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.2f)),
          modifier = Modifier.height(32.dp)
        ) {
          Text("Lerp H", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
        }
        FilledTonalButton(
          onClick = { onApplyTableOperation(safeSel, InterpolationMode.LINEAR_VERTICAL, 0.0) },
          colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.2f)),
          modifier = Modifier.height(32.dp)
        ) {
          Text("Lerp V", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
        }
        FilledTonalButton(
          onClick = { onApplyTableOperation(safeSel, InterpolationMode.BILINEAR_CORNERS, 0.0) },
          colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonAmber.copy(alpha = 0.22f)),
          modifier = Modifier.height(32.dp)
        ) {
          Text("Bilinear 2D", fontSize = 10.sp, color = NeonAmber, fontWeight = FontWeight.Bold)
        }
        FilledTonalButton(
          onClick = { onApplyTableOperation(safeSel, InterpolationMode.SMOOTH_GAUSSIAN, 0.0) },
          colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(alpha = 0.22f)),
          modifier = Modifier.height(32.dp)
        ) {
          Text("Smooth", fontSize = 10.sp, color = NeonEmerald, fontWeight = FontWeight.Bold)
        }
        FilledTonalButton(
          onClick = { onApplyTableOperation(safeSel, InterpolationMode.SCALE_PERCENT, 5.0) },
          modifier = Modifier.height(32.dp)
        ) {
          Text("+5%", fontSize = 10.sp)
        }
        FilledTonalButton(
          onClick = { onApplyTableOperation(safeSel, InterpolationMode.SCALE_PERCENT, -5.0) },
          modifier = Modifier.height(32.dp)
        ) {
          Text("-5%", fontSize = 10.sp)
        }
        FilledTonalButton(
          onClick = { showInterpolationDialog = true },
          colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.28f)),
          modifier = Modifier.height(32.dp).testTag("xdf_btn_interpolate_tool_${table.id}")
        ) {
          Icon(Icons.Default.Tune, contentDescription = "Open Interpolation Tool", tint = CyberCyan, modifier = Modifier.height(12.dp).padding(end = 3.dp))
          Text("Interpolate...", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
        }
      }
    }

    if (showInterpolationDialog && table.cellValues.isNotEmpty()) {
      TableInterpolationDialog(
        tableTitle = table.title,
        matrix = table.cellValues,
        rowLabels = rowLabels,
        colLabels = colLabels,
        rowAxisValues = table.yAxis?.values.orEmpty(),
        colAxisValues = table.xAxis?.values.orEmpty(),
        unitLabel = table.units,
        initialSelection = safeSel,
        decimalPrecision = prec,
        quantizeToByte = false,
        onDismiss = { showInterpolationDialog = false },
        onApply = { targetSel, mode, customCorners, useAxisWeight ->
          if (onApplyCustomInterpolation != null) {
            onApplyCustomInterpolation(targetSel, mode, customCorners, useAxisWeight)
          } else {
            onSelectionChange(targetSel)
            onApplyTableOperation(targetSel, mode, 0.0)
          }
        }
      )
    }
  }
}
