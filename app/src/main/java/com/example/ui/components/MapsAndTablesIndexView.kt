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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.model.IndexedMapTableEntry
import com.example.model.MapTableIndexEngine
import com.example.model.MapTableSortOrder
import com.example.model.MapTableSourceKind
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald

/**
 * Full workspace view presenting every discovered map and calibration table in a numbered,
 * searchable, sortable index. Tapping any row opens it in a separate floating window on top.
 */
@Composable
fun MapsAndTablesIndexView(
  fileName: String,
  entries: List<IndexedMapTableEntry>,
  openWindows: List<IndexedMapTableEntry>,
  activeWindowId: String?,
  isScanningPotentialMaps: Boolean,
  onScanPotentialMaps: () -> Unit,
  onOpenInWindow: (IndexedMapTableEntry) -> Unit,
  onCloseOpenWindow: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var sourceFilter by remember { mutableStateOf<MapTableSourceKind?>(null) }
  var sortOrder by remember { mutableStateOf(MapTableSortOrder.ADDRESS) }
  var groupByCategory by remember { mutableStateOf(false) }

  val filteredEntries = remember(entries, searchQuery, sourceFilter, sortOrder) {
    MapTableIndexEngine.filterAndSort(
      items = entries,
      query = searchQuery,
      sourceFilter = sourceFilter,
      sortOrder = sortOrder,
    )
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(8.dp)
      .testTag("view_maps_tables_index"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Header Card
    ElevatedCard(
      colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CyberCyan.copy(alpha = 0.2f))
                .padding(8.dp),
            ) {
              Icon(Icons.Default.FormatListNumbered, contentDescription = null, tint = CyberCyan)
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Indexed Maps & Tables (${filteredEntries.size}/${entries.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = CyberCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "$fileName • Tap any item to open in a separate window on top",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Spacer(modifier = Modifier.width(8.dp))
          FilledTonalButton(
            onClick = onScanPotentialMaps,
            enabled = !isScanningPotentialMaps,
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = NeonAmber.copy(alpha = 0.22f),
            ),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("maps_index_scan_btn"),
          ) {
            if (isScanningPotentialMaps) {
              CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = NeonAmber)
            } else {
              Icon(Icons.Default.FindInPage, contentDescription = "Scan binary for maps", tint = NeonAmber, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text("Scan Maps", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonAmber)
          }
        }

        // Open Windows Quick-Reopen Strip
        if (openWindows.isNotEmpty()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .testTag("maps_index_open_windows_strip"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Open Windows:",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            openWindows.forEach { win ->
              val accent = mapTableSourceAccent(win.sourceKind)
              val isActive = win.id == activeWindowId
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, if (isActive) accent else MaterialTheme.colorScheme.outline),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { onOpenInWindow(win) }
                    .padding(start = 10.dp, end = 2.dp)
                    .testTag("maps_index_reopen_${win.id}"),
                ) {
                  Icon(Icons.Default.TableChart, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "${win.formattedIndex} ${win.title}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                  )
                  IconButton(
                    onClick = { onCloseOpenWindow(win.id) },
                    modifier = Modifier.testTag("maps_index_close_${win.id}"),
                  ) {
                    Icon(Icons.Default.Close, contentDescription = "Close ${win.title} window", modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          }
        }

        // Search Input
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search by #index, map name, category, or 0xADDR...", fontSize = 12.sp) },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Default.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("maps_index_search_input"),
        )

        // Source Filter Chips
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilterChip(
            selected = sourceFilter == null,
            onClick = { sourceFilter = null },
            label = { Text("All (${entries.size})", fontSize = 11.sp) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("maps_index_filter_all"),
          )
          MapTableSourceKind.entries.forEach { kind ->
            val count = entries.count { it.sourceKind == kind }
            val accent = mapTableSourceAccent(kind)
            FilterChip(
              selected = sourceFilter == kind,
              onClick = { sourceFilter = if (sourceFilter == kind) null else kind },
              label = { Text("${kind.label} ($count)", fontSize = 11.sp) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent.copy(alpha = 0.22f)),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("maps_index_filter_${kind.name.lowercase()}"),
            )
          }
        }

        // Sort & Grouping Controls
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Sort:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
          MapTableSortOrder.entries.forEach { order ->
            FilterChip(
              selected = sortOrder == order,
              onClick = { sortOrder = order },
              label = { Text(order.label, fontSize = 10.sp) },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
          FilterChip(
            selected = groupByCategory,
            onClick = { groupByCategory = !groupByCategory },
            leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(14.dp)) },
            label = { Text(if (groupByCategory) "Grouped" else "Flat Index", fontSize = 10.sp) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("maps_index_group_toggle"),
          )
        }
      }
    }

    // Indexed List Content
    if (filteredEntries.isEmpty()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(Icons.Default.FindInPage, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(36.dp))
          Text(
            text = if (entries.isEmpty()) "No maps or tables indexed yet" else "No matching maps or tables",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
          )
          Text(
            text = if (entries.isEmpty()) {
              "Load a calibration binary or tap Scan Maps to discover maps and tables."
            } else {
              "Clear your search or source filter to see all ${entries.size} indexed entries."
            },
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (entries.isEmpty()) {
            Button(
              onClick = onScanPotentialMaps,
              colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text("Scan Binary for Maps", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("maps_index_list"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (groupByCategory) {
          val grouped = filteredEntries.groupBy { it.category }
          grouped.forEach { (category, groupItems) ->
            item(key = "cat_$category") {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp),
              ) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "$category (${groupItems.size})",
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp,
                  color = CyberCyan,
                )
              }
            }
            items(groupItems, key = { it.id }) { entry ->
              IndexedMapTableRow(
                entry = entry,
                isOpen = openWindows.any { it.id == entry.id },
                onOpen = { onOpenInWindow(entry) },
              )
            }
          }
        } else {
          items(filteredEntries, key = { it.id }) { entry ->
            IndexedMapTableRow(
              entry = entry,
              isOpen = openWindows.any { it.id == entry.id },
              onOpen = { onOpenInWindow(entry) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun IndexedMapTableRow(
  entry: IndexedMapTableEntry,
  isOpen: Boolean,
  onOpen: () -> Unit,
) {
  val accent = mapTableSourceAccent(entry.sourceKind)
  Card(
    colors = CardDefaults.cardColors(
      containerColor = if (isOpen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
    ),
    border = BorderStroke(
      width = 1.dp,
      color = if (isOpen) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
    ),
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onOpen)
      .testTag("maps_index_row_${entry.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp)
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Index Number Pill
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
      ) {
        Text(
          text = entry.formattedIndex,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Black,
          fontSize = 12.sp,
          color = accent,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = entry.sourceKind.shortBadge,
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            color = accent,
          )
          Text(
            text = entry.hexAddress,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = CyberCyan,
          )
          Text(
            text = "${entry.dimensionsLabel} ${entry.wordFormatLabel}",
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (entry.isModified) {
            Text(
              text = "MOD",
              fontSize = 9.sp,
              fontWeight = FontWeight.Black,
              color = NeonAmber,
            )
          }
        }

        Text(
          text = entry.title,
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Text(
          text = "${entry.category} • ${entry.livePreview}",
          fontFamily = FontFamily.Monospace,
          fontSize = 10.sp,
          color = NeonEmerald,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      FilledTonalButton(
        onClick = onOpen,
        colors = ButtonDefaults.filledTonalButtonColors(
          containerColor = accent.copy(alpha = 0.2f),
          contentColor = accent,
        ),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("maps_index_open_btn_${entry.id}"),
      ) {
        Icon(
          Icons.Default.OpenInNew,
          contentDescription = "Open ${entry.title} in window",
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("Open", fontSize = 11.sp, fontWeight = FontWeight.Bold)
      }
    }
  }
}
