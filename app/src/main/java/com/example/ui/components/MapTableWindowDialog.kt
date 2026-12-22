package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.GraphSliceAxis
import com.example.model.IndexedMapTableEntry
import com.example.model.InterpolationCorners
import com.example.model.InterpolationMode
import com.example.model.MapTableIndexEngine
import com.example.model.MapTableSourceKind
import com.example.model.TableMathEngine
import com.example.model.TableSelectionRange
import com.example.model.XdfProfile
import com.example.model.XdfTable
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import kotlin.math.roundToInt

enum class MapWindowViewMode(val label: String) {
  TABLE_GRID("Table Grid"),
  CURVE_2D("2D Curve"),
  SURFACE_3D("3D Surface"),
}

internal fun mapTableSourceAccent(kind: MapTableSourceKind): Color {
  return when (kind) {
    MapTableSourceKind.XDF_TABLE -> NeonAmber
    MapTableSourceKind.WINOLS_PROJECT -> NeonEmerald
    MapTableSourceKind.WINOLS_POTENTIAL -> CyberCyan
    MapTableSourceKind.EFILIVE_MAP -> NeonPurple
    MapTableSourceKind.HPTUNERS_MAP -> CyberCyan
  }
}

/**
 * Separate floating editor window rendered on top of the main workspace whenever the user
 * picks a map or table from the indexed list. Supports switching between open map tabs,
 * stepping Prev/Next through the index, live cell editing, 2D curve plotting, and 3D preview.
 */
@Composable
fun MapTableWindowDialog(
  activeEntry: IndexedMapTableEntry,
  openWindows: List<IndexedMapTableEntry>,
  allIndexedEntries: List<IndexedMapTableEntry>,
  data: ByteArray,
  baselineData: ByteArray,
  activeXdfProfile: XdfProfile?,
  availableXdfProfiles: List<XdfProfile>,
  decimalPrecision: Int,
  selection: TableSelectionRange,
  sliceAxis: GraphSliceAxis,
  hoverHighlightEnabled: Boolean,
  onSelectWindowTab: (IndexedMapTableEntry) -> Unit,
  onCloseWindowTab: (String) -> Unit,
  onSelectionChange: (TableSelectionRange) -> Unit,
  onSliceAxisChange: (GraphSliceAxis) -> Unit,
  onUpdateTableCell: (XdfProfile, XdfTable, Int, Int, Double) -> Unit,
  onApplyTableOp: (XdfProfile, XdfTable, TableSelectionRange, InterpolationMode, Double) -> Unit,
  onApplyCustomInterpolation: ((XdfProfile, XdfTable, TableSelectionRange, InterpolationMode, InterpolationCorners?, Boolean) -> Unit)? = null,
  onJumpToHex: (Int) -> Unit,
  onOpenFullWorkspace: (IndexedMapTableEntry) -> Unit,
  onExportTableCsv: (suggestedFileName: String, csvContent: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var viewMode by remember { mutableStateOf(MapWindowViewMode.TABLE_GRID) }
  var isMaximized by remember { mutableStateOf(false) }

  val (resolvedProfile, resolvedTable) = remember(activeEntry.id, data, activeXdfProfile, availableXdfProfiles) {
    MapTableIndexEngine.resolvePopulatedTable(
      entry = activeEntry,
      data = data,
      activeProfile = activeXdfProfile,
      availableProfiles = availableXdfProfiles,
    )
  }

  val safeRows = resolvedTable.rows.coerceAtLeast(1)
  val safeCols = resolvedTable.cols.coerceAtLeast(1)
  val safeSel = TableSelectionRange(
    anchorRow = selection.anchorRow.coerceIn(0, safeRows - 1),
    anchorCol = selection.anchorCol.coerceIn(0, safeCols - 1),
    activeRow = selection.activeRow.coerceIn(0, safeRows - 1),
    activeCol = selection.activeCol.coerceIn(0, safeCols - 1),
  )

  val rowLabels = remember(resolvedTable.id, safeRows) {
    val axisVals = resolvedTable.yAxis?.values.orEmpty()
    List(safeRows) { r -> axisVals.getOrNull(r)?.roundToInt()?.toString() ?: "R$r" }
  }
  val colLabels = remember(resolvedTable.id, safeCols) {
    val axisVals = resolvedTable.xAxis?.values.orEmpty()
    List(safeCols) { c -> axisVals.getOrNull(c)?.roundToInt()?.toString() ?: "C$c" }
  }

  val positionInIndex = remember(allIndexedEntries, activeEntry.id) {
    allIndexedEntries.indexOfFirst { it.id == activeEntry.id }
  }
  val prevEntry = if (positionInIndex > 0) allIndexedEntries[positionInIndex - 1] else null
  val nextEntry = if (positionInIndex >= 0 && positionInIndex < allIndexedEntries.lastIndex) {
    allIndexedEntries[positionInIndex + 1]
  } else null

  val sourceColor = mapTableSourceAccent(activeEntry.sourceKind)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(if (isMaximized) 4.dp else 16.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 12.dp,
      shadowElevation = 24.dp,
      border = BorderStroke(1.5.dp, sourceColor.copy(alpha = 0.7f)),
      modifier = Modifier
        .fillMaxWidth(if (isMaximized) 0.99f else 0.94f)
        .fillMaxHeight(if (isMaximized) 0.98f else 0.88f)
        .padding(if (isMaximized) 2.dp else 8.dp)
        .testTag("dialog_map_table_window")
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Window Chrome Title Bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = sourceColor.copy(alpha = 0.2f),
              border = BorderStroke(1.dp, sourceColor.copy(alpha = 0.6f)),
            ) {
              Text(
                text = "${activeEntry.formattedIndex} ${activeEntry.sourceKind.shortBadge}",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                color = sourceColor,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = activeEntry.title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${activeEntry.hexAddress} • ${activeEntry.dimensionsLabel} ${activeEntry.wordFormatLabel} (${activeEntry.byteLength} B) • ${activeEntry.category}",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { prevEntry?.let(onSelectWindowTab) },
              enabled = prevEntry != null,
              modifier = Modifier.testTag("map_window_prev_btn"),
            ) {
              Icon(
                Icons.Default.ChevronLeft,
                contentDescription = "Previous map in index",
                tint = if (prevEntry != null) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
              )
            }
            IconButton(
              onClick = { nextEntry?.let(onSelectWindowTab) },
              enabled = nextEntry != null,
              modifier = Modifier.testTag("map_window_next_btn"),
            ) {
              Icon(
                Icons.Default.ChevronRight,
                contentDescription = "Next map in index",
                tint = if (nextEntry != null) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
              )
            }
            IconButton(
              onClick = { isMaximized = !isMaximized },
              modifier = Modifier.testTag("map_window_maximize_btn"),
            ) {
              Icon(
                imageVector = if (isMaximized) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                contentDescription = if (isMaximized) "Restore window size" else "Maximize window",
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("map_window_close_btn"),
            ) {
              Icon(
                Icons.Default.Close,
                contentDescription = "Close map window",
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        // Open Window Tabs Bar (when 1+ maps/tables have been opened)
        if (openWindows.size > 1) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(MaterialTheme.colorScheme.background)
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 8.dp, vertical = 4.dp)
              .testTag("map_window_tabs_bar"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            openWindows.forEach { item ->
              val isCurrent = item.id == activeEntry.id
              val itemColor = mapTableSourceAccent(item.sourceKind)
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, if (isCurrent) itemColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { onSelectWindowTab(item) }
                    .padding(start = 10.dp, end = 2.dp)
                    .testTag("map_window_tab_${item.id}"),
                ) {
                  Text(
                    text = "${item.formattedIndex} ${item.title}",
                    fontSize = 11.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                  )
                  IconButton(
                    onClick = { onCloseWindowTab(item.id) },
                    modifier = Modifier.testTag("map_window_close_tab_${item.id}"),
                  ) {
                    Icon(
                      Icons.Default.Close,
                      contentDescription = "Close ${item.title} tab",
                      modifier = Modifier.size(16.dp),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        // View Mode Switcher Row
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilterChip(
            selected = viewMode == MapWindowViewMode.TABLE_GRID,
            onClick = { viewMode = MapWindowViewMode.TABLE_GRID },
            leadingIcon = { Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Table Grid", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan.copy(alpha = 0.22f)),
            modifier = Modifier.heightIn(min = 48.dp).testTag("map_window_mode_table"),
          )
          FilterChip(
            selected = viewMode == MapWindowViewMode.CURVE_2D,
            onClick = { viewMode = MapWindowViewMode.CURVE_2D },
            leadingIcon = { Icon(Icons.Default.ShowChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("2D Curve", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonEmerald.copy(alpha = 0.22f)),
            modifier = Modifier.heightIn(min = 48.dp).testTag("map_window_mode_2d"),
          )
          FilterChip(
            selected = viewMode == MapWindowViewMode.SURFACE_3D,
            onClick = { viewMode = MapWindowViewMode.SURFACE_3D },
            leadingIcon = { Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("3D Surface", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonAmber.copy(alpha = 0.22f)),
            modifier = Modifier.heightIn(min = 48.dp).testTag("map_window_mode_3d"),
          )
        }

        // Active Editor Body
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
          when (viewMode) {
            MapWindowViewMode.TABLE_GRID -> {
              TableEditorCard(
                table = resolvedTable,
                baseOffset = resolvedProfile.baseOffset,
                data = data,
                baselineData = baselineData,
                decimalPrecision = decimalPrecision,
                selection = safeSel,
                sliceAxis = sliceAxis,
                hoverHighlightEnabled = hoverHighlightEnabled,
                onSelectionChange = onSelectionChange,
                onSliceAxisChange = onSliceAxisChange,
                onUpdateCell = { r, c, v -> onUpdateTableCell(resolvedProfile, resolvedTable, r, c, v) },
                onApplyTableOperation = { sel, mode, op ->
                  onApplyTableOp(resolvedProfile, resolvedTable, sel, mode, op)
                },
                onApplyCustomInterpolation = onApplyCustomInterpolation?.let { cb ->
                  { sel, mode, corners, weight -> cb(resolvedProfile, resolvedTable, sel, mode, corners, weight) }
                },
                onOpenFull3D = { viewMode = MapWindowViewMode.SURFACE_3D },
                onExportCsv = {
                  val csv = TableMathEngine.formatCalibrationTableCsv(
                    tableTitle = resolvedTable.title,
                    matrix = resolvedTable.cellValues,
                    rowLabels = rowLabels,
                    colLabels = colLabels,
                    rowAxisTitle = resolvedTable.yAxis?.title ?: "RPM",
                    colAxisTitle = resolvedTable.xAxis?.title ?: "MAP kPa",
                    unitLabel = resolvedTable.units,
                    baseAddress = resolvedTable.address + resolvedProfile.baseOffset,
                    decimalPrecision = decimalPrecision,
                  )
                  onExportTableCsv(TableMathEngine.sanitizeCsvFileName(resolvedTable.title), csv)
                },
                onJump = { onJumpToHex(activeEntry.address) },
              )
            }

            MapWindowViewMode.CURVE_2D -> {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = "2D Interactive Slice Graph — ${activeEntry.title}",
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp,
                  color = CyberCyan,
                )
                Table2DGraphCanvas(
                  matrix = resolvedTable.cellValues,
                  rowLabels = rowLabels,
                  colLabels = colLabels,
                  unitLabel = resolvedTable.units.ifBlank { activeEntry.wordFormatLabel },
                  selection = safeSel,
                  sliceAxis = sliceAxis,
                  onSliceAxisChange = onSliceAxisChange,
                  onSelectCell = { r, c ->
                    onSelectionChange(TableSelectionRange(r, c, r, c))
                  },
                  modifier = Modifier.fillMaxWidth().height(300.dp),
                )
              }
            }

            MapWindowViewMode.SURFACE_3D -> {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = "3D Surface Preview — ${activeEntry.title}",
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp,
                  color = NeonAmber,
                )
                CalibrationSurface3DCanvas(
                  matrix = resolvedTable.cellValues,
                  rowLabels = rowLabels,
                  colLabels = colLabels,
                  unitLabel = resolvedTable.units.ifBlank { activeEntry.wordFormatLabel },
                  rowAxisTitle = resolvedTable.yAxis?.title ?: "RPM",
                  colAxisTitle = resolvedTable.xAxis?.title ?: "MAP kPa",
                  selection = safeSel,
                  decimalPrecision = decimalPrecision.coerceIn(0, 2),
                  onSelectCell = { r, c ->
                    onSelectionChange(TableSelectionRange(r, c, r, c))
                  },
                  modifier = Modifier.fillMaxWidth().height(340.dp),
                )
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        // Footer Quick Actions
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = { onJumpToHex(activeEntry.address) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("map_window_jump_hex_btn"),
          ) {
            Icon(Icons.Default.NearMe, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Jump to ${activeEntry.hexAddress}", fontSize = 11.sp)
          }

          OutlinedButton(
            onClick = { onOpenFullWorkspace(activeEntry) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("map_window_open_full_btn"),
          ) {
            Icon(Icons.Default.OpenInNew, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Open Full Editor", fontSize = 11.sp)
          }

          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
            modifier = Modifier.heightIn(min = 48.dp).testTag("map_window_done_btn"),
          ) {
            Text("Done", fontWeight = FontWeight.Bold, fontSize = 11.sp)
          }
        }
      }
    }
  }
}
