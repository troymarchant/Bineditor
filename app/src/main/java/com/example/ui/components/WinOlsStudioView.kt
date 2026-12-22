package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChecksumEvaluation
import com.example.model.EcuFamily
import com.example.model.ParameterIndexEngine
import com.example.model.WinOlsDiffDisplayMode
import com.example.model.WinOlsEngine
import com.example.model.WinOlsMapEntry
import com.example.model.WinOlsWordFormat
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import java.util.Locale
import kotlin.math.abs

/**
 * WinOLS-Style Synchronized ECU Calibration Workstation:
 * - Adaptive Pane: Folder Map Tree (Project + Potential Maps) beside Synchronized Split Pane
 * - Synchronized Split Pane: Interactive 2D Hex-Curve (top) + Word/Hex Dump Grid (bottom)
 * - Controls: Word Format (8b/16b LoHi/HiLo/F32), Col Width -1/+1 (M/W), Value/Δ Orig/% Orig,
 *   Next/Prev Diff, Revert Original, MapPack Import/Export, Potential Maps Auto-Scan, ECU Checksum Suite, and 3D Surface Bridge.
 */
@Composable
fun WinOlsStudioView(
  data: ByteArray,
  baselineData: ByteArray,
  selectedOffset: Int,
  detectedEcuFamily: EcuFamily,
  wordFormat: WinOlsWordFormat,
  diffMode: WinOlsDiffDisplayMode,
  columnsPerRow: Int,
  potentialMaps: List<WinOlsMapEntry>,
  projectMaps: List<WinOlsMapEntry>,
  selectedMapId: String?,
  isScanningPotentialMaps: Boolean,
  ecuChecksums: List<ChecksumEvaluation>,
  onSelectOffset: (Int) -> Unit,
  onSelectWordFormat: (WinOlsWordFormat) -> Unit,
  onSelectDiffMode: (WinOlsDiffDisplayMode) -> Unit,
  onAdjustColumns: (Int) -> Unit,
  onScanPotentialMaps: () -> Unit,
  onPromotePotentialMap: (String) -> Unit,
  onSelectMap: (String) -> Unit,
  onUpdateWordAtOffset: (Int, Double) -> Unit,
  onRevertOffsetToOriginal: (Int) -> Unit,
  onJumpNextDiff: () -> Unit,
  onJumpPrevDiff: () -> Unit,
  onImportMapPack: () -> Unit,
  onExportMapPack: () -> Unit,
  onOpenChecksumSuite: () -> Unit,
  onOpenMapIn3D: (WinOlsMapEntry) -> Unit,
  onOpenMapWindow: ((WinOlsMapEntry) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var mapSearchQuery by remember { mutableStateOf("") }
  var addrFromQuery by remember { mutableStateOf("") }
  var addrToQuery by remember { mutableStateOf("") }
  var showMapTreeOnCompact by remember { mutableStateOf(false) }
  var editingOffset by remember { mutableStateOf<Int?>(null) }
  var editTextValue by remember { mutableStateOf("") }

  val allMaps = remember(projectMaps, potentialMaps) { projectMaps + potentialMaps }
  val activeMap = remember(allMaps, selectedMapId) { allMaps.find { it.id == selectedMapId } }
  val highlightedRange = activeMap?.let { it.address until (it.address + it.totalByteLength) }
  val mismatchCount = remember(ecuChecksums) { ecuChecksums.count { !it.isMatch } }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    // 1. Top WinOLS Command Ribbon
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      FilledTonalButton(
        onClick = onOpenChecksumSuite,
        colors = ButtonDefaults.filledTonalButtonColors(
          containerColor = if (mismatchCount > 0) NeonRose.copy(alpha = 0.22f) else NeonEmerald.copy(alpha = 0.20f)
        ),
        modifier = Modifier.heightIn(min = 40.dp).testTag("winols_ecu_checksum_button")
      ) {
        Icon(
          Icons.Default.Build,
          contentDescription = "ECU Checksum Suite",
          tint = if (mismatchCount > 0) NeonRose else NeonEmerald
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "${detectedEcuFamily.shortLabel} Checksums" + if (mismatchCount > 0) " ($mismatchCount ERR)" else " (OK)",
          color = if (mismatchCount > 0) NeonRose else NeonEmerald,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold
        )
      }

      FilledTonalButton(
        onClick = onScanPotentialMaps,
        enabled = !isScanningPotentialMaps,
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonAmber.copy(alpha = 0.20f)),
        modifier = Modifier.heightIn(min = 40.dp).testTag("winols_scan_potential_maps_button")
      ) {
        if (isScanningPotentialMaps) {
          CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(16.dp).width(16.dp), color = NeonAmber)
        } else {
          Icon(Icons.Default.FindInPage, contentDescription = "Scan Potential Maps", tint = NeonAmber)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Scan Maps (${potentialMaps.size})",
          color = NeonAmber,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold
        )
      }

      OutlinedButton(
        onClick = onImportMapPack,
        modifier = Modifier.heightIn(min = 40.dp).testTag("winols_import_mappack_button")
      ) {
        Icon(Icons.Default.FileUpload, contentDescription = "Import MapPack", tint = CyberCyan)
        Spacer(modifier = Modifier.width(4.dp))
        Text("Import .kp/CSV", fontSize = 11.sp, color = CyberCyan)
      }

      OutlinedButton(
        onClick = onExportMapPack,
        modifier = Modifier.heightIn(min = 40.dp).testTag("winols_export_mappack_button")
      ) {
        Icon(Icons.Default.FileDownload, contentDescription = "Export MapPack", tint = CyberCyan)
        Spacer(modifier = Modifier.width(4.dp))
        Text("Export MapPack", fontSize = 11.sp, color = CyberCyan)
      }

      if (activeMap != null) {
        if (onOpenMapWindow != null) {
          FilledTonalButton(
            onClick = { onOpenMapWindow(activeMap) },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.22f)),
            modifier = Modifier.heightIn(min = 48.dp).testTag("winols_open_map_window_button")
          ) {
            Icon(Icons.Default.OpenInNew, contentDescription = "Open active map in window", tint = CyberCyan)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Open Window", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
          }
        }
        Button(
          onClick = { onOpenMapIn3D(activeMap) },
          colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White),
          modifier = Modifier.heightIn(min = 48.dp).testTag("winols_open_map_3d_button")
        ) {
          Icon(Icons.Default.ViewInAr, contentDescription = "Open Active Map in 3D")
          Spacer(modifier = Modifier.width(4.dp))
          Text("3D Surface", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    // 2. Adaptive Workspace (Wide: Left Map Tree + Right Split Pane; Compact: Toggleable Map Tree + Split Pane)
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
      val isWide = maxWidth >= 820.dp

      if (isWide) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          WinOlsMapTreePane(
            projectMaps = projectMaps,
            potentialMaps = potentialMaps,
            selectedMapId = selectedMapId,
            searchQuery = mapSearchQuery,
            addrFromQuery = addrFromQuery,
            addrToQuery = addrToQuery,
            onSearchChange = { mapSearchQuery = it },
            onAddrFromChange = { addrFromQuery = it },
            onAddrToChange = { addrToQuery = it },
            onIdentifyAll = onScanPotentialMaps,
            onSelectMap = onSelectMap,
            onPromoteMap = onPromotePotentialMap,
            modifier = Modifier
              .width(300.dp)
              .fillMaxHeight()
          )

          WinOlsSynchronizedSplitPane(
            data = data,
            baselineData = baselineData,
            selectedOffset = selectedOffset,
            wordFormat = wordFormat,
            diffMode = diffMode,
            columnsPerRow = columnsPerRow,
            highlightedRange = highlightedRange,
            activeMap = activeMap,
            onSelectOffset = onSelectOffset,
            onSelectWordFormat = onSelectWordFormat,
            onSelectDiffMode = onSelectDiffMode,
            onAdjustColumns = onAdjustColumns,
            onRequestEditOffset = { off ->
              editingOffset = off
              editTextValue = WinOlsEngine.formatWordValue(
                WinOlsEngine.readWordRaw(data, off, wordFormat),
                wordFormat
              )
            },
            onRevertOffsetToOriginal = onRevertOffsetToOriginal,
            onJumpNextDiff = onJumpNextDiff,
            onJumpPrevDiff = onJumpPrevDiff,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
          )
        }
      } else {
        Column(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = activeMap?.let { "${it.name} (${it.rows}×${it.cols})" }
                ?: "Maps: ${projectMaps.size} Project • ${potentialMaps.size} Potential",
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                color = CyberCyan,
                fontWeight = FontWeight.Bold
              ),
              modifier = Modifier.weight(1f),
              maxLines = 1
            )
            TextButton(
              onClick = { showMapTreeOnCompact = !showMapTreeOnCompact },
              modifier = Modifier.testTag("winols_toggle_compact_tree")
            ) {
              Icon(Icons.Default.Folder, contentDescription = null, tint = NeonAmber)
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                if (showMapTreeOnCompact) "Hide Maps" else "Map Tree (${projectMaps.size + potentialMaps.size})",
                color = NeonAmber,
                fontSize = 11.sp
              )
            }
          }

          if (showMapTreeOnCompact) {
            WinOlsMapTreePane(
              projectMaps = projectMaps,
              potentialMaps = potentialMaps,
              selectedMapId = selectedMapId,
              searchQuery = mapSearchQuery,
              onSearchChange = { mapSearchQuery = it },
              onSelectMap = { id ->
                onSelectMap(id)
                showMapTreeOnCompact = false
              },
              onPromoteMap = onPromotePotentialMap,
              modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
            )
          }

          WinOlsSynchronizedSplitPane(
            data = data,
            baselineData = baselineData,
            selectedOffset = selectedOffset,
            wordFormat = wordFormat,
            diffMode = diffMode,
            columnsPerRow = columnsPerRow,
            highlightedRange = highlightedRange,
            activeMap = activeMap,
            onSelectOffset = onSelectOffset,
            onSelectWordFormat = onSelectWordFormat,
            onSelectDiffMode = onSelectDiffMode,
            onAdjustColumns = onAdjustColumns,
            onRequestEditOffset = { off ->
              editingOffset = off
              editTextValue = WinOlsEngine.formatWordValue(
                WinOlsEngine.readWordRaw(data, off, wordFormat),
                wordFormat
              )
            },
            onRevertOffsetToOriginal = onRevertOffsetToOriginal,
            onJumpNextDiff = onJumpNextDiff,
            onJumpPrevDiff = onJumpPrevDiff,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
          )
        }
      }
    }
  }

  // Inline Word / Byte Value Edit Dialog
  val targetOff = editingOffset
  if (targetOff != null) {
    val origVal = if (targetOff + wordFormat.byteSize <= baselineData.size) {
      WinOlsEngine.readWordRaw(baselineData, targetOff, wordFormat)
    } else null
    AlertDialog(
      onDismissRequest = { editingOffset = null },
      title = {
        Text(
          text = "Edit ${wordFormat.label} @ 0x%04X".format(Locale.US, targetOff),
          style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace, color = CyberCyan)
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (origVal != null) {
            Text(
              text = "Original Baseline: ${WinOlsEngine.formatWordValue(origVal, wordFormat)}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, color = NeonAmber)
            )
          }
          OutlinedTextField(
            value = editTextValue,
            onValueChange = { editTextValue = it },
            label = { Text("Raw ${wordFormat.shortLabel} value") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("winols_edit_word_input")
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val parsed = editTextValue.trim().toDoubleOrNull()
            if (parsed != null) {
              onUpdateWordAtOffset(targetOff, parsed)
              editingOffset = null
            }
          },
          modifier = Modifier.testTag("winols_edit_word_confirm")
        ) {
          Text("Apply")
        }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (origVal != null) {
            TextButton(onClick = {
              onRevertOffsetToOriginal(targetOff)
              editingOffset = null
            }) {
              Text("Revert Orig", color = NeonAmber)
            }
          }
          TextButton(onClick = { editingOffset = null }) {
            Text("Cancel")
          }
        }
      }
    )
  }
}

@Composable
private fun WinOlsMapTreePane(
  projectMaps: List<WinOlsMapEntry>,
  potentialMaps: List<WinOlsMapEntry>,
  selectedMapId: String?,
  searchQuery: String,
  addrFromQuery: String = "",
  addrToQuery: String = "",
  onSearchChange: (String) -> Unit,
  onAddrFromChange: (String) -> Unit = {},
  onAddrToChange: (String) -> Unit = {},
  onIdentifyAll: () -> Unit = {},
  onSelectMap: (String) -> Unit,
  onPromoteMap: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val minAddr = remember(addrFromQuery) { ParameterIndexEngine.parseHexAddressOrNull(addrFromQuery) }
  val maxAddr = remember(addrToQuery) { ParameterIndexEngine.parseHexAddressOrNull(addrToQuery) }

  val filteredProject = remember(projectMaps, searchQuery, minAddr, maxAddr) {
    projectMaps.filter {
      val textOk = searchQuery.isBlank() ||
        it.name.contains(searchQuery, ignoreCase = true) ||
        it.folder.contains(searchQuery, ignoreCase = true) ||
        "0x%04X".format(Locale.US, it.address).contains(searchQuery, ignoreCase = true)
      val minOk = minAddr == null || it.address >= minAddr
      val maxOk = maxAddr == null || it.address <= maxAddr
      textOk && minOk && maxOk
    }
  }
  val filteredPotential = remember(potentialMaps, searchQuery, minAddr, maxAddr) {
    potentialMaps.filter {
      val textOk = searchQuery.isBlank() ||
        it.name.contains(searchQuery, ignoreCase = true) ||
        it.folder.contains(searchQuery, ignoreCase = true) ||
        it.discoveryMethod.contains(searchQuery, ignoreCase = true) ||
        "0x%04X".format(Locale.US, it.address).contains(searchQuery, ignoreCase = true)
      val minOk = minAddr == null || it.address >= minAddr
      val maxOk = maxAddr == null || it.address <= maxAddr
      textOk && minOk && maxOk
    }
  }

  Column(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.surface)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "MAP EXPLORER (${filteredProject.size + filteredPotential.size})",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = CyberCyan)
      )
      TextButton(
        onClick = onIdentifyAll,
        modifier = Modifier.testTag("winols_tree_identify_all")
      ) {
        Text("Identify All", fontSize = 10.sp, color = NeonAmber, fontWeight = FontWeight.Bold)
      }
    }

    OutlinedTextField(
      value = searchQuery,
      onValueChange = onSearchChange,
      leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan) },
      placeholder = { Text("Filter map name, folder, 0x...", fontSize = 11.sp) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("winols_map_tree_search")
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      OutlinedTextField(
        value = addrFromQuery,
        onValueChange = onAddrFromChange,
        placeholder = { Text("0xFrom", fontSize = 10.sp) },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
        modifier = Modifier.weight(1f).testTag("winols_addr_from")
      )
      OutlinedTextField(
        value = addrToQuery,
        onValueChange = onAddrToChange,
        placeholder = { Text("0xTo", fontSize = 10.sp) },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
        modifier = Modifier.weight(1f).testTag("winols_addr_to")
      )
    }

    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      if (filteredProject.isNotEmpty()) {
        val grouped = filteredProject.groupBy { it.folder }
        grouped.forEach { (folder, mapsInFolder) ->
          item(key = "folder_$folder") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            ) {
              Icon(Icons.Default.Folder, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "$folder (${mapsInFolder.size})",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  color = CyberCyan
                )
              )
            }
          }
          items(mapsInFolder, key = { it.id }) { map ->
            WinOlsMapRowCard(
              map = map,
              isSelected = map.id == selectedMapId,
              onClick = { onSelectMap(map.id) },
              onPromote = null
            )
          }
        }
      }

      if (filteredPotential.isNotEmpty()) {
        item(key = "folder_potential") {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
          ) {
            Icon(Icons.Default.FindInPage, contentDescription = null, tint = NeonAmber, modifier = Modifier.height(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Potential Maps (${filteredPotential.size})",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                color = NeonAmber
              )
            )
          }
        }
        items(filteredPotential, key = { it.id }) { map ->
          WinOlsMapRowCard(
            map = map,
            isSelected = map.id == selectedMapId,
            onClick = { onSelectMap(map.id) },
            onPromote = { onPromoteMap(map.id) }
          )
        }
      }

      if (filteredProject.isEmpty() && filteredPotential.isEmpty()) {
        item(key = "empty_maps") {
          Text(
            text = "No matching maps. Tap 'Scan Maps' or import a MapPack CSV.",
            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
            modifier = Modifier.padding(8.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun WinOlsMapRowCard(
  map: WinOlsMapEntry,
  isSelected: Boolean,
  onClick: () -> Unit,
  onPromote: (() -> Unit)?,
) {
  val borderColor = when {
    isSelected -> CyberCyan
    map.isModifiedFromBaseline -> NeonAmber.copy(alpha = 0.7f)
    else -> MaterialTheme.colorScheme.outline
  }
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(6.dp))
      .background(if (isSelected) CyberCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant)
      .border(1.dp, borderColor, RoundedCornerShape(6.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp)
      .testTag("winols_map_item_${map.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = map.name,
          style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            color = if (isSelected) CyberCyan else MaterialTheme.colorScheme.onSurface
          ),
          maxLines = 1
        )
        if (map.isModifiedFromBaseline) {
          Surface(color = NeonAmber.copy(alpha = 0.22f), shape = RoundedCornerShape(4.dp)) {
            Text(
              text = "MODIFIED",
              color = NeonAmber,
              fontSize = 8.sp,
              fontWeight = FontWeight.Black,
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
          }
        }
      }
      Text(
        text = "0x%04X • ${map.rows}×${map.cols} ${map.wordFormat.shortLabel}".format(Locale.US, map.address) +
          if (map.isPotentialMap) " • ${map.confidencePercent}% conf" else "",
        style = MaterialTheme.typography.labelSmall.copy(
          fontFamily = FontFamily.Monospace,
          fontSize = 10.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      )
    }

    if (onPromote != null) {
      OutlinedButton(
        onClick = onPromote,
        modifier = Modifier.heightIn(min = 34.dp).testTag("winols_promote_map_${map.id}")
      ) {
        Icon(Icons.Default.AddCircleOutline, contentDescription = "Promote Map", tint = NeonEmerald, modifier = Modifier.height(14.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text("Promote", fontSize = 10.sp, color = NeonEmerald)
      }
    }
  }
}

@Composable
private fun WinOlsSynchronizedSplitPane(
  data: ByteArray,
  baselineData: ByteArray,
  selectedOffset: Int,
  wordFormat: WinOlsWordFormat,
  diffMode: WinOlsDiffDisplayMode,
  columnsPerRow: Int,
  highlightedRange: IntRange?,
  activeMap: WinOlsMapEntry?,
  onSelectOffset: (Int) -> Unit,
  onSelectWordFormat: (WinOlsWordFormat) -> Unit,
  onSelectDiffMode: (WinOlsDiffDisplayMode) -> Unit,
  onAdjustColumns: (Int) -> Unit,
  onRequestEditOffset: (Int) -> Unit,
  onRevertOffsetToOriginal: (Int) -> Unit,
  onJumpNextDiff: () -> Unit,
  onJumpPrevDiff: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.surface)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    // Word Format + Diff Mode + Col Width Controls
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      WinOlsWordFormat.entries.forEach { fmt ->
        FilterChip(
          selected = wordFormat == fmt,
          onClick = { onSelectWordFormat(fmt) },
          label = { Text(fmt.shortLabel, fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
          modifier = Modifier.testTag("winols_fmt_${fmt.name.lowercase(Locale.US)}")
        )
      }

      Spacer(modifier = Modifier.width(4.dp))

      WinOlsDiffDisplayMode.entries.forEach { mode ->
        FilterChip(
          selected = diffMode == mode,
          onClick = { onSelectDiffMode(mode) },
          label = { Text(mode.label, fontSize = 10.sp) },
          modifier = Modifier.testTag("winols_diffmode_${mode.name.lowercase(Locale.US)}")
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      OutlinedButton(
        onClick = { onAdjustColumns(-1) },
        modifier = Modifier.heightIn(min = 38.dp).testTag("winols_col_minus")
      ) {
        Text("Col -1 (M)", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = CyberCyan)
      }
      OutlinedButton(
        onClick = { onAdjustColumns(1) },
        modifier = Modifier.heightIn(min = 38.dp).testTag("winols_col_plus")
      ) {
        Text("Col +1 (W)", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = CyberCyan)
      }
      OutlinedButton(
        onClick = onJumpPrevDiff,
        modifier = Modifier.heightIn(min = 38.dp).testTag("winols_prev_diff")
      ) {
        Icon(Icons.Default.SkipPrevious, contentDescription = null, tint = NeonAmber, modifier = Modifier.height(15.dp))
        Text("Prev Diff", fontSize = 10.sp, color = NeonAmber)
      }
      OutlinedButton(
        onClick = onJumpNextDiff,
        modifier = Modifier.heightIn(min = 38.dp).testTag("winols_next_diff")
      ) {
        Icon(Icons.Default.SkipNext, contentDescription = null, tint = NeonAmber, modifier = Modifier.height(15.dp))
        Text("Next Diff", fontSize = 10.sp, color = NeonAmber)
      }
      OutlinedButton(
        onClick = { onRevertOffsetToOriginal(selectedOffset) },
        modifier = Modifier.heightIn(min = 38.dp).testTag("winols_revert_orig")
      ) {
        Icon(Icons.Default.Restore, contentDescription = null, tint = NeonEmerald, modifier = Modifier.height(15.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text("Revert Orig", fontSize = 10.sp, color = NeonEmerald)
      }
      if (activeMap != null) {
        Text(
          text = "Map: ${activeMap.name}",
          style = MaterialTheme.typography.labelSmall.copy(color = NeonAmber, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        )
      }
    }

    // TOP SPLIT PANE: Synchronized 2D Hex-Curve Canvas
    WinOls2DCurveCanvas(
      data = data,
      baselineData = baselineData,
      selectedOffset = selectedOffset,
      wordFormat = wordFormat,
      diffMode = diffMode,
      columnsPerRow = columnsPerRow,
      highlightedRange = highlightedRange,
      onSelectOffset = onSelectOffset
    )

    // BOTTOM SPLIT PANE: Synchronized Word / Hex Dump Grid
    WinOlsSynchronizedWordGrid(
      data = data,
      baselineData = baselineData,
      selectedOffset = selectedOffset,
      wordFormat = wordFormat,
      diffMode = diffMode,
      columnsPerRow = columnsPerRow,
      highlightedRange = highlightedRange,
      onSelectOffset = onSelectOffset,
      onEditOffset = onRequestEditOffset,
      modifier = Modifier.weight(1f).fillMaxWidth()
    )
  }
}

@Composable
private fun WinOlsSynchronizedWordGrid(
  data: ByteArray,
  baselineData: ByteArray,
  selectedOffset: Int,
  wordFormat: WinOlsWordFormat,
  diffMode: WinOlsDiffDisplayMode,
  columnsPerRow: Int,
  highlightedRange: IntRange?,
  onSelectOffset: (Int) -> Unit,
  onEditOffset: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val wordSize = wordFormat.byteSize.coerceAtLeast(1)
  val rowByteStride = (columnsPerRow.coerceIn(4, 32)) * wordSize
  val rowCount = if (data.isEmpty()) 0 else ((data.size - 1) / rowByteStride) + 1
  val listState = rememberLazyListState()
  val selectedRow = (selectedOffset / rowByteStride).coerceIn(0, maxOf(0, rowCount - 1))

  LaunchedEffect(selectedRow) {
    if (selectedRow in 0 until rowCount) {
      val visible = listState.layoutInfo.visibleItemsInfo.map { it.index }
      if (selectedRow !in visible) {
        listState.animateScrollToItem(selectedRow)
      }
    }
  }

  LazyColumn(
    state = listState,
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(MaterialTheme.colorScheme.background)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
      .padding(6.dp)
      .testTag("winols_word_dump_grid"),
    verticalArrangement = Arrangement.spacedBy(3.dp)
  ) {
    items(rowCount, key = { it }) { rowIdx ->
      val rowStart = rowIdx * rowByteStride
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "0x%04X".format(Locale.US, rowStart),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = CyberCyan.copy(alpha = 0.85f)
          ),
          modifier = Modifier.width(52.dp)
        )

        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.weight(1f)
        ) {
          items(columnsPerRow) { colIdx ->
            val off = rowStart + colIdx * wordSize
            if (off + wordSize <= data.size) {
              val curVal = WinOlsEngine.readWordRaw(data, off, wordFormat)
              val origVal = if (off + wordSize <= baselineData.size) {
                WinOlsEngine.readWordRaw(baselineData, off, wordFormat)
              } else curVal
              val delta = curVal - origVal
              val isMod = abs(delta) > 1e-6
              val isSelected = selectedOffset in off until (off + wordSize)
              val inMapRange = highlightedRange?.let { off in it } == true

              val cellText = when (diffMode) {
                WinOlsDiffDisplayMode.VALUE -> WinOlsEngine.formatWordValue(curVal, wordFormat)
                WinOlsDiffDisplayMode.DELTA_ORIG -> when {
                  !isMod -> "0"
                  delta > 0 -> "+${WinOlsEngine.formatWordValue(delta, wordFormat)}"
                  else -> WinOlsEngine.formatWordValue(delta, wordFormat)
                }
                WinOlsDiffDisplayMode.PERCENT_ORIG -> {
                  if (!isMod) "0%" else {
                    val denom = if (abs(origVal) > 1e-6) abs(origVal) else 1.0
                    val pct = (delta / denom) * 100.0
                    "%+.1f%%".format(Locale.US, pct)
                  }
                }
              }

              val bg = when {
                isSelected -> CyberCyan.copy(alpha = 0.28f)
                isMod && delta > 0 -> NeonEmerald.copy(alpha = 0.18f)
                isMod && delta < 0 -> NeonRose.copy(alpha = 0.18f)
                inMapRange -> NeonAmber.copy(alpha = 0.10f)
                else -> MaterialTheme.colorScheme.surfaceVariant
              }
              val txtColor = when {
                isSelected -> CyberCyan
                isMod && delta > 0 -> NeonEmerald
                isMod && delta < 0 -> NeonRose
                inMapRange -> NeonAmber
                else -> MaterialTheme.colorScheme.onSurface
              }

              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .width(if (wordFormat.byteSize >= 2) 56.dp else 38.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(bg)
                  .border(1.dp, if (isSelected) CyberCyan else Color.Transparent, RoundedCornerShape(4.dp))
                  .clickable {
                    if (isSelected) onEditOffset(off) else onSelectOffset(off)
                  }
                  .padding(horizontal = 4.dp, vertical = 5.dp)
              ) {
                Text(
                  text = cellText,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = if (isSelected || isMod) FontWeight.Bold else FontWeight.Normal,
                    color = txtColor
                  ),
                  maxLines = 1
                )
              }
            }
          }
        }
      }
    }
  }
}
