package com.example.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.HorizontalScrollbar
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.desktop.DesktopWorkstationState
import com.example.model.BinaryFindReplaceEngine
import com.example.model.BinarySearchKind
import com.example.model.CalibrationLogicEngine
import com.example.model.DataInspector
import com.example.model.IndexedMapTableEntry
import com.example.model.InterpolationMode
import com.example.model.MapTableIndexEngine
import com.example.model.MapTableSortOrder
import com.example.model.MapTableSourceKind
import com.example.model.ParameterIndexEngine
import com.example.model.ParameterSourceKind
import com.example.model.PhysicalUnitMode
import com.example.model.TableSelectionRange
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.util.Locale

@Composable
fun DesktopLeftExplorerPane(
  state: DesktopWorkstationState,
  onSelectParameter: (Int, String?) -> Unit,
  onScanPotentialMaps: () -> Unit,
  onIndexAllParams: () -> Unit,
  modifier: Modifier = Modifier,
  onOpenMapTableWindow: ((IndexedMapTableEntry) -> Unit)? = null,
) {
  var showMapsIndex by remember { mutableStateOf(true) }
  var query by remember { mutableStateOf("") }
  var minAddrHex by remember { mutableStateOf("") }
  var maxAddrHex by remember { mutableStateOf("") }
  var sourceFilter by remember { mutableStateOf<ParameterSourceKind?>(null) }
  var mapSourceFilter by remember { mutableStateOf<MapTableSourceKind?>(null) }

  val minAddr = remember(minAddrHex) { ParameterIndexEngine.parseHexAddressOrNull(minAddrHex) }
  val maxAddr = remember(maxAddrHex) { ParameterIndexEngine.parseHexAddressOrNull(maxAddrHex) }

  val filtered = remember(state.indexedParameters, query, sourceFilter, minAddr, maxAddr) {
    ParameterIndexEngine.filterParameters(
      items = state.indexedParameters,
      query = query,
      sourceFilter = sourceFilter,
      minAddress = minAddr,
      maxAddress = maxAddr
    )
  }

  val filteredMaps = remember(state.indexedMapsAndTables, query, mapSourceFilter) {
    MapTableIndexEngine.filterAndSort(
      items = state.indexedMapsAndTables,
      query = query,
      sourceFilter = mapSourceFilter,
      sortOrder = MapTableSortOrder.ADDRESS
    )
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxHeight()
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          if (showMapsIndex) "Maps & Tables Index" else "Parameter Explorer",
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
          color = DesktopColors.CyberCyan
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          TextButton(onClick = onScanPotentialMaps) {
            Text("Scan Maps", fontSize = 11.sp, color = DesktopColors.NeonEmerald)
          }
          TextButton(onClick = onIndexAllParams) {
            Text("Re-Index", fontSize = 11.sp)
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        FilterChip(
          selected = showMapsIndex,
          onClick = { showMapsIndex = true },
          label = { Text("Maps # (${state.indexedMapsAndTables.size})", fontSize = 10.sp) }
        )
        FilterChip(
          selected = !showMapsIndex,
          onClick = { showMapsIndex = false },
          label = { Text("Params (${state.indexedParameters.size})", fontSize = 10.sp) }
        )
      }

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = {
          Text(
            if (showMapsIndex) "Search #01, title, or 0xHex..." else "Filter EFILive, HPT, XDF or 0xHex...",
            fontSize = 11.sp
          )
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
      )

      if (!showMapsIndex) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedTextField(
            value = minAddrHex,
            onValueChange = { minAddrHex = it },
            label = { Text("0xFrom", fontSize = 10.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = maxAddrHex,
            onValueChange = { maxAddrHex = it },
            label = { Text("0xTo", fontSize = 10.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }

        DesktopHorizontalScrollRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          FilterChip(
            selected = sourceFilter == null,
            onClick = { sourceFilter = null },
            label = { Text("All (${state.indexedParameters.size})", fontSize = 10.sp) }
          )
          listOf(
            ParameterSourceKind.EFILIVE_PID,
            ParameterSourceKind.HPTUNERS_PARAM,
            ParameterSourceKind.WINOLS_POTENTIAL,
            ParameterSourceKind.XDF_TABLE,
          ).forEach { kind ->
            FilterChip(
              selected = sourceFilter == kind,
              onClick = { sourceFilter = if (sourceFilter == kind) null else kind },
              label = { Text(kind.label, fontSize = 10.sp) }
            )
          }
        }

        DesktopLazyColumnWithScrollbar(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          items(filtered, key = { it.id }) { item ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onSelectParameter(item.address, item.winOlsMapId) }
                .padding(horizontal = 8.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(item.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                  text = "0x%04X".format(Locale.US, item.address) + " • ${item.sourceKind.label} • ${item.dimensionsLabel}",
                  fontSize = 10.sp,
                  fontFamily = FontFamily.Monospace,
                  color = DesktopColors.CyberCyan
                )
              }
              Text(
                text = item.liveValuePreview,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = DesktopColors.NeonEmerald
              )
            }
          }
        }
      } else {
        DesktopHorizontalScrollRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          FilterChip(
            selected = mapSourceFilter == null,
            onClick = { mapSourceFilter = null },
            label = { Text("All (${state.indexedMapsAndTables.size})", fontSize = 10.sp) }
          )
          MapTableSourceKind.entries.forEach { kind ->
            FilterChip(
              selected = mapSourceFilter == kind,
              onClick = { mapSourceFilter = if (mapSourceFilter == kind) null else kind },
              label = { Text(kind.shortBadge, fontSize = 10.sp) }
            )
          }
        }

        DesktopLazyColumnWithScrollbar(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          items(filteredMaps, key = { it.id }) { entry ->
            val isOpen = state.openMapTableWindows.any { it.id == entry.id }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(
                  if (isOpen) DesktopColors.CyberCyan.copy(alpha = 0.16f)
                  else MaterialTheme.colorScheme.surfaceVariant
                )
                .border(
                  width = if (isOpen) 1.dp else 0.dp,
                  color = if (isOpen) DesktopColors.CyberCyan else Color.Transparent,
                  shape = RoundedCornerShape(6.dp)
                )
                .clickable {
                  if (onOpenMapTableWindow != null) {
                    onOpenMapTableWindow(entry)
                  } else {
                    onSelectParameter(entry.address, entry.winOlsMapId)
                  }
                }
                .padding(horizontal = 8.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(4.dp))
                  .background(DesktopColors.CyberCyan.copy(alpha = 0.18f))
                  .padding(horizontal = 6.dp, vertical = 3.dp)
              ) {
                Text(
                  text = entry.formattedIndex,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  fontFamily = FontFamily.Monospace,
                  color = DesktopColors.CyberCyan
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(entry.title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                  text = "${entry.hexAddress} • ${entry.dimensionsLabel} • ${entry.sourceKind.shortBadge}",
                  fontSize = 10.sp,
                  fontFamily = FontFamily.Monospace,
                  color = DesktopColors.NeonEmerald
                )
              }
              Text(
                text = if (isOpen) "OPEN" else "POP",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = if (isOpen) DesktopColors.NeonEmerald else DesktopColors.CyberCyan
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun DesktopOverviewCenterPane(
  state: DesktopWorkstationState,
  onRepairChecksums: () -> Unit,
  onOpenBatchDialog: () -> Unit,
  onOpenHardwareDialog: () -> Unit,
  onPopout3D: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val modifiedCount = remember(state.data, state.baselineData) {
    state.data.indices.count { i -> i >= state.baselineData.size || state.data[i] != state.baselineData[i] }
  }
  val report = state.checksumReport

  DesktopVerticalScrollColumn(
    modifier = modifier.fillMaxSize().padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      border = BorderStroke(1.dp, DesktopColors.CyberCyan.copy(alpha = 0.4f)),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("HexBin v30.0 Windows 10/11 Workstation", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = DesktopColors.CyberCyan)
        Text(
          text = "File: ${state.fileName} (${state.data.size} B) • ECU: ${state.ecuFamily.label} • Diffs vs Orig: $modifiedCount B",
          fontFamily = FontFamily.Monospace,
          fontSize = 12.sp
        )
        report?.let { rep ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "CRC32: 0x${rep.crc32Hex} • Blocks Verified: ${rep.verifiedBlockCount}/${rep.verifiedBlockCount + rep.mismatchedBlockCount}",
              fontFamily = FontFamily.Monospace,
              fontSize = 12.sp,
              color = if (rep.allValid) DesktopColors.NeonEmerald else DesktopColors.NeonRose
            )
            Button(
              onClick = onRepairChecksums,
              colors = ButtonDefaults.buttonColors(
                containerColor = if (rep.allValid) DesktopColors.NeonEmerald else DesktopColors.NeonRose,
                contentColor = if (rep.allValid) Color.Black else Color.White
              )
            ) {
              Text(if (rep.allValid) "Re-Verify Checksums" else "Repair All Checksums", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      OutlinedButton(onClick = onPopout3D, modifier = Modifier.weight(1f).height(52.dp)) {
        Text("Pop-Out 3D Surface Window", fontWeight = FontWeight.Bold)
      }
      OutlinedButton(onClick = onOpenBatchDialog, modifier = Modifier.weight(1f).height(52.dp)) {
        Text("Batch Checksum & Macros", fontWeight = FontWeight.Bold)
      }
      OutlinedButton(onClick = onOpenHardwareDialog, modifier = Modifier.weight(1f).height(52.dp)) {
        Text("Read / Write ECM (J2534/COM/BT)", fontWeight = FontWeight.Bold)
      }
    }
  }
}

private enum class DesktopHexViewMode(val label: String) {
  SPLIT("Hex + String"),
  HEX_ONLY("Hex Only"),
  STRING_STREAM("String View"),
}

private enum class DesktopStringEncoding(val label: String) {
  ASCII("ASCII"),
  UTF8("UTF-8"),
  UTF16LE("UTF-16LE"),
}

@Composable
fun DesktopHexDiffPane(
  state: DesktopWorkstationState,
  onSelectOffset: (Int) -> Unit,
  onUpdateByte: (Int, Byte) -> Unit,
  modifier: Modifier = Modifier,
  onSelectByteRange: (Int, Int) -> Unit = { off, _ -> onSelectOffset(off) },
  onFindInBinary: (String, BinarySearchKind) -> Unit = { _, _ -> },
  onNextSearchMatch: () -> Unit = {},
  onPrevSearchMatch: () -> Unit = {},
  onReplaceInBinary: (String, String, BinarySearchKind, Boolean, Boolean) -> Unit = { _, _, _, _, _ -> },
) {
  var editHexInput by remember(state.selectedOffset, state.data) {
    val curB = if (state.selectedOffset in state.data.indices) state.data[state.selectedOffset].toInt() and 0xFF else 0
    mutableStateOf("%02X".format(Locale.US, curB))
  }
  var viewMode by remember { mutableStateOf(DesktopHexViewMode.SPLIT) }
  var stringEncoding by remember { mutableStateOf(DesktopStringEncoding.ASCII) }
  var stringFilter by remember { mutableStateOf("") }
  var isRangePickMode by remember { mutableStateOf(false) }
  var rangeAnchorOffset by remember { mutableStateOf(state.selectedOffset) }
  var showFindReplacePanel by remember { mutableStateOf(true) }
  var findInput by remember(state.searchQuery) { mutableStateOf(state.searchQuery) }
  var findKind by remember(state.searchKind) { mutableStateOf(state.searchKind) }
  var replaceInput by remember { mutableStateOf("") }
  var replaceIsHex by remember { mutableStateOf(true) }
  val replacePreview = remember(replaceInput, replaceIsHex) {
    val k = if (replaceIsHex) BinarySearchKind.HEX_PATTERN else BinarySearchKind.ASCII_EXACT
    BinaryFindReplaceEngine.previewInput(replaceInput, k, allowWildcards = false)
  }

  val handleByteClick: (Int) -> Unit = { off ->
    if (isRangePickMode) {
      val start = minOf(rangeAnchorOffset, off)
      val end = maxOf(rangeAnchorOffset, off)
      onSelectByteRange(start, end - start + 1)
      isRangePickMode = false
    } else {
      rangeAnchorOffset = off
      onSelectOffset(off)
    }
  }

  val cols = 16
  val rowsPerPage = 20
  val maxRows = ((state.data.size + cols - 1) / cols).coerceAtLeast(1)
  val maxPage = ((maxRows - 1) / rowsPerPage).coerceAtLeast(0)
  var currentPage by remember(state.data.size) { mutableStateOf(0) }

  androidx.compose.runtime.LaunchedEffect(state.selectedOffset) {
    val targetRow = (state.selectedOffset / cols).coerceIn(0, maxRows - 1)
    currentPage = (targetRow / rowsPerPage).coerceIn(0, maxPage)
  }

  val startRow = currentPage * rowsPerPage
  val endRow = minOf(maxRows, startRow + rowsPerPage)
  val visibleRows = (startRow until endRow)

  val filteredStrings = remember(state.extractedStrings, stringFilter) {
    val q = stringFilter.trim().lowercase(Locale.US)
    if (q.isEmpty()) state.extractedStrings
    else state.extractedStrings.filter {
      it.text.lowercase(Locale.US).contains(q) ||
        "%04x".format(Locale.US, it.offset).contains(q.removePrefix("0x"))
    }
  }

  Column(modifier = modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // Top Toolbar: Byte Editor & Mode Switcher with visible horizontal scrollbar
    DesktopHorizontalScrollRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Selected @ 0x%04X".format(Locale.US, state.selectedOffset),
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        color = DesktopColors.CyberCyan
      )
      OutlinedTextField(
        value = editHexInput,
        onValueChange = { editHexInput = it.take(2).uppercase(Locale.US) },
        label = { Text("Hex Byte", fontSize = 10.sp) },
        singleLine = true,
        modifier = Modifier.width(88.dp)
      )
      Button(
        onClick = {
          editHexInput.toIntOrNull(16)?.let { v ->
            onUpdateByte(state.selectedOffset, v.toByte())
          }
        }
      ) {
        Text("Write Byte", fontSize = 11.sp)
      }

      Spacer(modifier = Modifier.width(6.dp))

      DesktopHexViewMode.entries.forEach { mode ->
        FilterChip(
          selected = viewMode == mode,
          onClick = { viewMode = mode },
          label = { Text(mode.label, fontSize = 11.sp) }
        )
      }

      FilterChip(
        selected = isRangePickMode,
        onClick = {
          if (!isRangePickMode) {
            rangeAnchorOffset = state.highlightedRange?.first ?: state.selectedOffset
          }
          isRangePickMode = !isRangePickMode
        },
        label = {
          Text(
            if (isRangePickMode) "Click End Byte..." else "Pick Range",
            fontSize = 11.sp,
            color = if (isRangePickMode) DesktopColors.NeonAmber else MaterialTheme.colorScheme.onSurface
          )
        }
      )

      if (viewMode == DesktopHexViewMode.STRING_STREAM) {
        DesktopStringEncoding.entries.forEach { enc ->
          FilterChip(
            selected = stringEncoding == enc,
            onClick = { stringEncoding = enc },
            label = { Text(enc.label, fontSize = 10.sp) }
          )
        }
      }

      FilterChip(
        selected = showFindReplacePanel,
        onClick = { showFindReplacePanel = !showFindReplacePanel },
        label = {
          Text(
            if (state.searchMatches.isNotEmpty()) "Find & Replace (${state.searchMatches.size})" else "Find & Replace",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
          )
        }
      )
    }

    if (showFindReplacePanel) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, DesktopColors.CyberCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          DesktopHorizontalScrollRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Find Mode:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DesktopColors.CyberCyan)
            FilterChip(
              selected = findKind == BinarySearchKind.HEX_PATTERN,
              onClick = {
                findKind = BinarySearchKind.HEX_PATTERN
                replaceIsHex = true
                if (findInput.isNotBlank()) onFindInBinary(findInput, findKind)
              },
              label = { Text("Hex (??)", fontSize = 10.sp) }
            )
            FilterChip(
              selected = findKind == BinarySearchKind.ASCII_CASE_INSENSITIVE,
              onClick = {
                findKind = BinarySearchKind.ASCII_CASE_INSENSITIVE
                replaceIsHex = false
                if (findInput.isNotBlank()) onFindInBinary(findInput, findKind)
              },
              label = { Text("ASCII (A=a)", fontSize = 10.sp) }
            )
            FilterChip(
              selected = findKind == BinarySearchKind.ASCII_EXACT,
              onClick = {
                findKind = BinarySearchKind.ASCII_EXACT
                replaceIsHex = false
                if (findInput.isNotBlank()) onFindInBinary(findInput, findKind)
              },
              label = { Text("ASCII Exact", fontSize = 10.sp) }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text("Replace Mode:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DesktopColors.NeonAmber)
            FilterChip(
              selected = replaceIsHex,
              onClick = { replaceIsHex = true },
              label = { Text("Hex Bytes", fontSize = 10.sp) }
            )
            FilterChip(
              selected = !replaceIsHex,
              onClick = { replaceIsHex = false },
              label = { Text("ASCII Text", fontSize = 10.sp) }
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            OutlinedTextField(
              value = findInput,
              onValueChange = {
                findInput = it
                onFindInBinary(it, findKind)
              },
              label = {
                Text(
                  if (findKind == BinarySearchKind.HEX_PATTERN) "Find Hex (e.g. 48 65 or 48 ?? 6C)" else "Find ASCII Sequence",
                  fontSize = 10.sp
                )
              },
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
              value = replaceInput,
              onValueChange = { replaceInput = it },
              label = {
                Text(
                  if (replaceIsHex) "Replace Hex (e.g. 4E 4F 50)" else "Replace ASCII Text",
                  fontSize = 10.sp
                )
              },
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
            Text(
              text = if (state.searchMatches.isNotEmpty()) "${state.activeSearchIndex + 1}/${state.searchMatches.size}" else "0",
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
              color = if (state.searchMatches.isNotEmpty()) DesktopColors.NeonAmber else MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = onPrevSearchMatch, enabled = state.searchMatches.isNotEmpty()) {
              Text("Prev", fontSize = 11.sp)
            }
            OutlinedButton(onClick = onNextSearchMatch, enabled = state.searchMatches.isNotEmpty()) {
              Text("Next", fontSize = 11.sp)
            }
            val canDesktopReplace = state.searchMatches.isNotEmpty() && findInput.isNotBlank() && replacePreview.isValid
            OutlinedButton(
              onClick = { onReplaceInBinary(findInput, replaceInput, findKind, replaceIsHex, false) },
              enabled = canDesktopReplace
            ) {
              Text("Replace", fontSize = 11.sp)
            }
            Button(
              onClick = { onReplaceInBinary(findInput, replaceInput, findKind, replaceIsHex, true) },
              enabled = canDesktopReplace,
              colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.NeonAmber, contentColor = Color.Black)
            ) {
              Text("Replace All", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    // Main Content Area: Left Grid/String View + Right Signatures & Strings Explorer
    Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Column(modifier = Modifier.weight(1.45f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (viewMode == DesktopHexViewMode.STRING_STREAM) {
          val streamStart = (startRow * cols).coerceIn(0, state.data.size)
          val streamEnd = minOf(state.data.size, streamStart + rowsPerPage * cols)
          val slice = if (streamStart < streamEnd) state.data.copyOfRange(streamStart, streamEnd) else ByteArray(0)
          val decodedText = remember(slice, stringEncoding) {
            when (stringEncoding) {
              DesktopStringEncoding.ASCII -> buildString(slice.size) {
                slice.forEach { b ->
                  val u = b.toInt() and 0xFF
                  append(if (u in 32..126) u.toChar() else if (u == 10 || u == 13) '\n' else '.')
                }
              }
              DesktopStringEncoding.UTF8 -> String(slice, Charsets.UTF_8).map { ch ->
                if (ch.isISOControl() && ch != '\n' && ch != '\t') '.' else ch
              }.joinToString("")
              DesktopStringEncoding.UTF16LE -> String(slice, Charsets.UTF_16LE).map { ch ->
                if (ch.isISOControl() && ch != '\n' && ch != '\t') '.' else ch
              }.joinToString("")
            }
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(MaterialTheme.colorScheme.background)
              .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
          ) {
            DesktopVerticalScrollColumn(
              modifier = Modifier.fillMaxSize().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = "${stringEncoding.label} Interpretation (" + "0x%04X – 0x%04X".format(
                  Locale.US,
                  streamStart,
                  (streamEnd - 1).coerceAtLeast(streamStart)
                ) + ")",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = DesktopColors.CyberCyan
              )
              Text(
                text = decodedText.ifEmpty { "(Empty binary window)" },
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onBackground
              )
            }
          }
        } else {
          val hexHorizScroll = rememberScrollState()
          // Hex Header
          Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().horizontalScroll(hexHorizScroll).padding(horizontal = 2.dp)
          ) {
            Text(
              text = "OFFSET",
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.width(56.dp)
            )
            for (c in 0 until cols) {
              Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                Text(
                  text = "%02X".format(Locale.US, c),
                  fontFamily = FontFamily.Monospace,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
            if (viewMode == DesktopHexViewMode.SPLIT) {
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "ASCII",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = DesktopColors.NeonEmerald
              )
            }
          }

          DesktopLazyColumnWithScrollbar(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
          ) {
            items(visibleRows.toList()) { rowIdx ->
              val rowOff = rowIdx * cols
              Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(hexHorizScroll)
              ) {
                Text(
                  text = "0x%04X".format(Locale.US, rowOff),
                  fontFamily = FontFamily.Monospace,
                  fontSize = 11.sp,
                  color = DesktopColors.CyberCyan,
                  modifier = Modifier.width(56.dp)
                )
                for (c in 0 until cols) {
                  val off = rowOff + c
                  if (off < state.data.size) {
                    val cur = state.data[off].toInt() and 0xFF
                    val isModified = off < state.baselineData.size && state.data[off] != state.baselineData[off]
                    val isSel = off == state.selectedOffset
                    val isHighlighted = state.highlightedRange?.contains(off) == true
                    val activeMatch = state.searchMatches.getOrNull(state.activeSearchIndex)
                    val isActiveSearch = activeMatch != null && off in activeMatch.offset until (activeMatch.offset + activeMatch.length)
                    val isAnySearch = !isActiveSearch && state.searchMatches.any { off in it.offset until (it.offset + it.length) }
                    Box(
                      modifier = Modifier
                        .width(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                          when {
                            isSel -> DesktopColors.CyberCyan
                            isActiveSearch -> DesktopColors.NeonAmber
                            isAnySearch -> DesktopColors.NeonAmber.copy(alpha = 0.35f)
                            isHighlighted -> DesktopColors.NeonEmerald.copy(alpha = 0.35f)
                            isModified -> DesktopColors.NeonAmber.copy(alpha = 0.35f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                          }
                        )
                        .clickable { handleByteClick(off) }
                        .padding(vertical = 3.dp),
                      contentAlignment = Alignment.Center
                    ) {
                      Text(
                        text = "%02X".format(Locale.US, cur),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = if (isSel || isModified || isHighlighted || isActiveSearch || isAnySearch) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSel || isActiveSearch) Color.Black else MaterialTheme.colorScheme.onSurface
                      )
                    }
                  } else {
                    Spacer(modifier = Modifier.width(24.dp))
                  }
                }

                if (viewMode == DesktopHexViewMode.SPLIT) {
                  Spacer(modifier = Modifier.width(6.dp))
                  Row(
                    modifier = Modifier
                      .clip(RoundedCornerShape(4.dp))
                      .background(MaterialTheme.colorScheme.background)
                      .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                  ) {
                    for (c in 0 until cols) {
                      val off = rowOff + c
                      if (off < state.data.size) {
                        val u = state.data[off].toInt() and 0xFF
                        val ch = if (u in 32..126) u.toChar() else '.'
                        val isSel = off == state.selectedOffset
                        val isHighlighted = state.highlightedRange?.contains(off) == true
                        Text(
                          text = ch.toString(),
                          fontFamily = FontFamily.Monospace,
                          fontSize = 11.sp,
                          fontWeight = if (isSel || isHighlighted) FontWeight.Bold else FontWeight.Normal,
                          color = when {
                            isSel -> Color.Black
                            isHighlighted -> DesktopColors.NeonEmerald
                            u in 32..126 -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                          },
                          modifier = Modifier
                            .background(
                              when {
                                isSel -> DesktopColors.CyberCyan
                                isHighlighted -> DesktopColors.NeonEmerald.copy(alpha = 0.22f)
                                else -> Color.Transparent
                              }
                            )
                            .clickable { handleByteClick(off) }
                        )
                      }
                    }
                  }
                }
              }
            }
          }
          HorizontalScrollbar(
            adapter = rememberScrollbarAdapter(hexHorizScroll),
            style = desktopScrollbarStyle(),
            modifier = Modifier.fillMaxWidth()
          )
        }

        // Pagination & Cursor Context Footer
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          val curByte = if (state.selectedOffset in state.data.indices) state.data[state.selectedOffset].toInt() and 0xFF else 0
          val curChar = if (curByte in 32..126) curByte.toChar() else '.'
          Text(
            text = "Cursor: 0x%04X | Hex: %02X | Dec: %d | Char: '%c'".format(
              Locale.US,
              state.selectedOffset,
              curByte,
              curByte,
              curChar
            ),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = DesktopColors.NeonEmerald
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
              onClick = { if (currentPage > 0) currentPage-- },
              enabled = currentPage > 0
            ) {
              Text("Prev", fontSize = 10.sp)
            }
            Text(
              text = "Page ${currentPage + 1}/${maxPage + 1}",
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp
            )
            OutlinedButton(
              onClick = { if (currentPage < maxPage) currentPage++ },
              enabled = currentPage < maxPage
            ) {
              Text("Next", fontSize = 10.sp)
            }
          }
        }
      }

      // Side Panel: Detected File Signatures & Extracted Strings
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.weight(0.75f).fillMaxHeight()
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "File Structure & Strings",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = DesktopColors.CyberCyan
          )

          if (state.detectedSignatures.isNotEmpty()) {
            Text("Detected Signatures", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = DesktopColors.NeonAmber)
            state.detectedSignatures.take(4).forEach { sig ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(6.dp))
                  .background(MaterialTheme.colorScheme.surface)
                  .clickable { onSelectOffset(sig.matchedOffset) }
                  .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(sig.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                  Text(sig.category, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                  text = "0x%04X".format(Locale.US, sig.matchedOffset),
                  fontFamily = FontFamily.Monospace,
                  fontSize = 10.sp,
                  color = DesktopColors.NeonAmber
                )
              }
            }
          }

          OutlinedTextField(
            value = stringFilter,
            onValueChange = { stringFilter = it },
            label = { Text("Search Extracted Strings (${state.extractedStrings.size})", fontSize = 10.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          DesktopLazyColumnWithScrollbar(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            items(filteredStrings.take(150)) { item ->
              val isSelectedRange = state.highlightedRange?.first == item.offset
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(6.dp))
                  .background(
                    if (isSelectedRange) DesktopColors.CyberCyan.copy(alpha = 0.2f)
                    else MaterialTheme.colorScheme.surface
                  )
                  .clickable { onSelectByteRange(item.offset, item.length) }
                  .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = item.text,
                  fontFamily = FontFamily.Monospace,
                  fontSize = 11.sp,
                  maxLines = 1,
                  modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "0x%04X (${item.length}B)".format(Locale.US, item.offset),
                  fontFamily = FontFamily.Monospace,
                  fontSize = 10.sp,
                  color = DesktopColors.CyberCyan
                )
              }
            }
            if (filteredStrings.isEmpty()) {
              item {
                Text(
                  text = "No ASCII strings matched filter.",
                  fontSize = 11.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(8.dp)
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopCalibrationTablePane(
  state: DesktopWorkstationState,
  onSetUnitMode: (PhysicalUnitMode) -> Unit,
  onSetSelection: (TableSelectionRange) -> Unit,
  onApplyTableOp: (Int, Int, Int, TableSelectionRange, InterpolationMode, Double) -> Unit,
  onPopout3D: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tableStart = (state.selectedOffset / 64) * 64
  val rows = 8
  val cols = 8
  var cellSearch by remember { mutableStateOf("") }
  var showDiffOverlay by remember { mutableStateOf(false) }

  val matchedCells = remember(cellSearch, state.data, tableStart) {
    val q = cellSearch.trim()
    if (q.isBlank()) emptySet()
    else {
      val set = mutableSetOf<Pair<Int, Int>>()
      val rangeMatch = Regex("^(-?\\d+(?:\\.\\d+)?)\\s*(?:\\.\\.|-)\\s*(-?\\d+(?:\\.\\d+)?)$").find(q)
      val hexTarget = if (q.startsWith("0x", true)) q.drop(2).toIntOrNull(16) else null
      for (r in 0 until rows) {
        for (c in 0 until cols) {
          val off = tableStart + r * cols + c
          if (off in state.data.indices) {
            val raw = state.data[off].toInt() and 0xFF
            val hit = when {
              hexTarget != null -> off == hexTarget || "%04X".format(Locale.US, off).equals(q.removePrefix("0x"), true)
              rangeMatch != null -> {
                val lo = rangeMatch.groupValues[1].toDoubleOrNull() ?: 0.0
                val hi = rangeMatch.groupValues[2].toDoubleOrNull() ?: 0.0
                raw.toDouble() in minOf(lo, hi)..maxOf(lo, hi)
              }
              else -> raw.toString() == q || "%02X".format(Locale.US, raw).equals(q, true)
            }
            if (hit) set.add(r to c)
          }
        }
      }
      set
    }
  }

  DesktopVerticalScrollColumn(
    modifier = modifier.fillMaxSize().padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = "2D Calibration Table @ 0x%04X (8×8)".format(Locale.US, tableStart),
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        color = DesktopColors.CyberCyan
      )
      OutlinedButton(onClick = onPopout3D) { Text("Open in 3D Window", fontSize = 11.sp) }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
      OutlinedTextField(
        value = cellSearch,
        onValueChange = { cellSearch = it },
        label = { Text("Search cell hex (0x004A) or range (80..120)", fontSize = 11.sp) },
        singleLine = true,
        modifier = Modifier.weight(1f)
      )
      FilterChip(
        selected = showDiffOverlay,
        onClick = { showDiffOverlay = !showDiffOverlay },
        label = { Text("Orig Diff", fontSize = 11.sp) }
      )
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      listOf(
        PhysicalUnitMode.RAW_HEX,
        PhysicalUnitMode.DECIMAL,
        PhysicalUnitMode.TIMING_ADVANCE_DEG,
        PhysicalUnitMode.AFR,
        PhysicalUnitMode.VE_PERCENT,
        PhysicalUnitMode.BOOST_KPA,
        PhysicalUnitMode.EGT_CELSIUS,
      ).forEach { mode ->
        FilterChip(
          selected = state.tableUnitMode == mode,
          onClick = { onSetUnitMode(mode) },
          label = { Text(mode.shortUnit, fontSize = 10.sp) }
        )
      }
    }

    DesktopHorizontalScrollRow(modifier = Modifier.fillMaxWidth()) {
      Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
      for (r in 0 until rows) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
          for (c in 0 until cols) {
            val off = tableStart + r * cols + c
            val raw = if (off in state.data.indices) state.data[off].toInt() and 0xFF else 0
            val baseRaw = if (off in state.baselineData.indices) state.baselineData[off].toInt() and 0xFF else raw
            val delta = raw - baseRaw
            val isMatch = matchedCells.contains(r to c)
            val isSel = state.tableSelection.contains(r, c)
            val display = if (showDiffOverlay && delta != 0) {
              if (delta > 0) "+$delta" else "$delta"
            } else {
              CalibrationLogicEngine.formatCellValue(raw, state.tableUnitMode)
            }
            Box(
              modifier = Modifier
                .width(56.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                  when {
                    isMatch -> DesktopColors.NeonRose.copy(alpha = 0.45f)
                    isSel -> DesktopColors.CyberCyan.copy(alpha = 0.35f)
                    delta != 0 -> DesktopColors.NeonAmber.copy(alpha = 0.25f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                  }
                )
                .border(1.dp, if (isSel) DesktopColors.CyberCyan else MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                .clickable { onSetSelection(TableSelectionRange(r, c, r, c)) },
              contentAlignment = Alignment.Center
            ) {
              Text(display, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
          }
        }
        }
      }
    }

    DesktopHorizontalScrollRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
      Button(onClick = {
        onApplyTableOp(tableStart, rows, cols, TableSelectionRange(0, 0, rows - 1, cols - 1), InterpolationMode.BILINEAR_CORNERS, 0.0)
      }) {
        Text("Bilinear Interpolate", fontSize = 11.sp)
      }
      OutlinedButton(onClick = {
        onApplyTableOp(tableStart, rows, cols, TableSelectionRange(0, 0, rows - 1, cols - 1), InterpolationMode.LINEAR_HORIZONTAL, 0.0)
      }) {
        Text("Linear H", fontSize = 11.sp)
      }
      OutlinedButton(onClick = {
        onApplyTableOp(tableStart, rows, cols, TableSelectionRange(0, 0, rows - 1, cols - 1), InterpolationMode.SCALE_PERCENT, 5.0)
      }) {
        Text("+5%", fontSize = 11.sp)
      }
      OutlinedButton(onClick = {
        onApplyTableOp(tableStart, rows, cols, TableSelectionRange(0, 0, rows - 1, cols - 1), InterpolationMode.SCALE_PERCENT, -5.0)
      }) {
        Text("-5%", fontSize = 11.sp)
      }
    }
  }
}

@Composable
fun DesktopWinOlsCurvePane(
  state: DesktopWorkstationState,
  onAdjustColumns: (Int) -> Unit,
  onJumpNextDiff: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var curveZoom by remember { mutableFloatStateOf(1f) }
  Column(modifier = modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    DesktopHorizontalScrollRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      Text("WinOLS Synchronized 2D Curve (${state.winOlsColumnsPerRow} cols)", fontWeight = FontWeight.Bold, color = DesktopColors.CyberCyan)
      OutlinedButton(onClick = { onAdjustColumns(-1) }) { Text("- Col (M)") }
      OutlinedButton(onClick = { onAdjustColumns(1) }) { Text("+ Col (W)") }
      OutlinedButton(onClick = onJumpNextDiff) { Text("Next Diff (Ctrl+Shift+D)") }
      OutlinedButton(onClick = { curveZoom = (curveZoom * 1.4f).coerceIn(1f, 4f) }) { Text("Zoom +") }
      OutlinedButton(onClick = { curveZoom = (curveZoom / 1.4f).coerceIn(1f, 4f) }) { Text("Zoom -") }
    }

    DesktopBidirectionalScrollBox(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .clip(RoundedCornerShape(10.dp))
        .background(MaterialTheme.colorScheme.background)
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
    ) {
      Canvas(
        modifier = Modifier
          .width((920 * curveZoom).dp)
          .height((420 * minOf(2f, curveZoom)).dp)
      ) {
        val start = (state.selectedOffset / 256) * 256
        val count = minOf(256, state.data.size - start)
        if (count > 1) {
          val path = Path()
          val basePath = Path()
          for (i in 0 until count) {
            val x = (i.toFloat() / (count - 1)) * size.width
            val y = size.height - ((state.data[start + i].toInt() and 0xFF) / 255f) * (size.height - 20f) - 10f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            if (start + i < state.baselineData.size) {
              val by = size.height - ((state.baselineData[start + i].toInt() and 0xFF) / 255f) * (size.height - 20f) - 10f
              if (i == 0) basePath.moveTo(x, by) else basePath.lineTo(x, by)
            }
          }
          drawPath(basePath, color = DesktopColors.NeonAmber.copy(alpha = 0.45f), style = Stroke(2f))
          drawPath(path, color = DesktopColors.CyberCyan, style = Stroke(3f))
        }
      }
    }
  }
}

private enum class DesktopEndianMode(val label: String) {
  BOTH("LE+BE"),
  LE("LE"),
  BE("BE"),
}

@Composable
fun DesktopRightInspectorPane(
  state: DesktopWorkstationState,
  onPopout3D: () -> Unit,
  onPopoutFlowchart: () -> Unit,
  onSelectRangeLength: (Int) -> Unit = {},
  onCopyNotice: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val translation = remember(state.data, state.highlightedRange, state.selectedOffset) {
    DataInspector.translateRange(state.data, state.highlightedRange, state.selectedOffset)
  }
  var endianMode by remember { mutableStateOf(DesktopEndianMode.BOTH) }

  fun copyText(value: String, label: String) {
    runCatching {
      Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(value), null)
    }
    onCopyNotice("Copied $label: $value")
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxHeight()
  ) {
    Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text("Byte Range Translator", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DesktopColors.CyberCyan)
          if (translation != null) {
            Text(
              text = "0x%04X .. 0x%04X (%dB)".format(Locale.US, translation.startOffset, translation.endOffset, translation.byteCount),
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              color = DesktopColors.NeonEmerald
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          DesktopEndianMode.entries.forEach { mode ->
            FilterChip(
              selected = endianMode == mode,
              onClick = { endianMode = mode },
              label = { Text(mode.label, fontSize = 9.sp) }
            )
          }
        }
      }

      // Range length presets with horizontal scrollbar
      DesktopHorizontalScrollRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        listOf(1, 2, 4, 8, 16).forEach { span ->
          FilterChip(
            selected = translation?.byteCount == span,
            onClick = { onSelectRangeLength(span) },
            label = { Text("${span}B", fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
          )
        }
      }

      DesktopVerticalScrollColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        if (translation != null) {
          Text(
            text = "Hex: ${translation.hexBytes}",
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .clickable { copyText(translation.hexBytes, "Raw Hex") }
              .padding(6.dp)
          )

          DesktopTranslatorRow("ASCII", "\"${translation.asciiText}\"", DesktopColors.NeonEmerald) {
            copyText(translation.asciiText, "ASCII")
          }
          DesktopTranslatorRow("UTF-8", "\"${translation.utf8Text}\"") {
            copyText(translation.utf8Text, "UTF-8")
          }
          translation.utf16LeText?.let { u16 ->
            DesktopTranslatorRow("UTF-16LE", "\"$u16\"") {
              copyText(u16, "UTF-16LE")
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

          DesktopTranslatorRow("Int8 / UInt8", "${translation.int8} / ${translation.uint8} (Bits: ${translation.binaryFirstByte})") {
            copyText("${translation.int8} / ${translation.uint8}", "Int8/UInt8")
          }

          if (endianMode == DesktopEndianMode.LE || endianMode == DesktopEndianMode.BOTH) {
            DesktopTranslatorRow("Int16 (LE)", translation.int16LE?.toString() ?: "Need >=2B", DesktopColors.CyberCyan) {
              translation.int16LE?.let { copyText(it.toString(), "Int16 LE") }
            }
            DesktopTranslatorRow("UInt16 (LE)", translation.uint16LE?.let { "$it (0x%04X)".format(Locale.US, it) } ?: "Need >=2B") {
              translation.uint16LE?.let { copyText(it.toString(), "UInt16 LE") }
            }
            DesktopTranslatorRow("Int32 (LE)", translation.int32LE?.toString() ?: "Need >=4B", DesktopColors.NeonAmber) {
              translation.int32LE?.let { copyText(it.toString(), "Int32 LE") }
            }
            DesktopTranslatorRow("UInt32 (LE)", translation.uint32LE?.let { "$it (0x%08X)".format(Locale.US, it) } ?: "Need >=4B") {
              translation.uint32LE?.let { copyText(it.toString(), "UInt32 LE") }
            }
            DesktopTranslatorRow("Float32 (LE)", DataInspector.formatFloat(translation.float32LE), DesktopColors.NeonPurple) {
              translation.float32LE?.let { copyText(DataInspector.formatFloat(it), "Float32 LE") }
            }
            DesktopTranslatorRow("Int64 (LE)", translation.int64LE?.toString() ?: "Need >=8B") {
              translation.int64LE?.let { copyText(it.toString(), "Int64 LE") }
            }
            DesktopTranslatorRow("Float64 (LE)", DataInspector.formatDouble(translation.float64LE)) {
              translation.float64LE?.let { copyText(DataInspector.formatDouble(it), "Float64 LE") }
            }
          }

          if (endianMode == DesktopEndianMode.BE || endianMode == DesktopEndianMode.BOTH) {
            DesktopTranslatorRow("Int16 (BE)", translation.int16BE?.toString() ?: "Need >=2B", DesktopColors.CyberCyan) {
              translation.int16BE?.let { copyText(it.toString(), "Int16 BE") }
            }
            DesktopTranslatorRow("UInt16 (BE)", translation.uint16BE?.let { "$it (0x%04X)".format(Locale.US, it) } ?: "Need >=2B") {
              translation.uint16BE?.let { copyText(it.toString(), "UInt16 BE") }
            }
            DesktopTranslatorRow("Int32 (BE)", translation.int32BE?.toString() ?: "Need >=4B", DesktopColors.NeonAmber) {
              translation.int32BE?.let { copyText(it.toString(), "Int32 BE") }
            }
            DesktopTranslatorRow("UInt32 (BE)", translation.uint32BE?.let { "$it (0x%08X)".format(Locale.US, it) } ?: "Need >=4B") {
              translation.uint32BE?.let { copyText(it.toString(), "UInt32 BE") }
            }
            DesktopTranslatorRow("Float32 (BE)", DataInspector.formatFloat(translation.float32BE), DesktopColors.NeonPurple) {
              translation.float32BE?.let { copyText(DataInspector.formatFloat(it), "Float32 BE") }
            }
            DesktopTranslatorRow("Int64 (BE)", translation.int64BE?.toString() ?: "Need >=8B") {
              translation.int64BE?.let { copyText(it.toString(), "Int64 BE") }
            }
            DesktopTranslatorRow("Float64 (BE)", DataInspector.formatDouble(translation.float64BE)) {
              translation.float64BE?.let { copyText(DataInspector.formatDouble(it), "Float64 BE") }
            }
          }
        }
      }

      Desktop3DSurfaceCanvas(
        data = state.data,
        tableStartOffset = (state.selectedOffset / 64) * 64,
        selectedCellRow = state.tableSelection.activeRow,
        selectedCellCol = state.tableSelection.activeCol,
        modifier = Modifier.fillMaxWidth().height(175.dp)
      )

      Button(onClick = onPopout3D, modifier = Modifier.fillMaxWidth()) {
        Text("Pop-Out Live 3D Surface Window", fontWeight = FontWeight.Bold, fontSize = 11.sp)
      }
      OutlinedButton(onClick = onPopoutFlowchart, modifier = Modifier.fillMaxWidth()) {
        Text("Pop-Out Dependency Graph", fontSize = 11.sp)
      }
    }
  }
}

@Composable
private fun DesktopTranslatorRow(
  label: String,
  value: String,
  accent: Color = MaterialTheme.colorScheme.onSurface,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(5.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 5.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      fontSize = 10.sp,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(end = 6.dp)
    )
    Text(
      text = value,
      fontFamily = FontFamily.Monospace,
      fontWeight = FontWeight.Bold,
      fontSize = 10.sp,
      color = accent,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false)
    )
  }
}
