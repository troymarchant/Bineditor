package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ExtractedString
import com.example.model.ParsedStructField
import com.example.model.ParsedStructure
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.viewmodel.FileBookmark
import com.example.viewmodel.SearchMatchItem
import com.example.viewmodel.SearchMode
import com.example.viewmodel.SearchState

@Composable
fun SearchAndIndexHubDialog(
  currentOffset: Int,
  totalBytes: Int,
  searchState: SearchState,
  activeStructure: ParsedStructure?,
  extractedStrings: List<ExtractedString>,
  bookmarks: List<FileBookmark>,
  onSearch: (String, SearchMode) -> Unit,
  onJumpToOffset: (Int) -> Unit,
  onAddBookmark: (Int, String, String) -> Unit,
  onRemoveBookmark: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) } // 0: Universal Search, 1: Field & Symbol Index, 2: Memory Sectors, 3: Bookmarks
  var universalQuery by remember { mutableStateOf(searchState.query) }
  var indexFilterQuery by remember { mutableStateOf("") }
  var directOffsetInput by remember { mutableStateOf("") }

  // New bookmark dialog sub-state
  var showAddBookmarkRow by remember { mutableStateOf(false) }
  var bookmarkLabel by remember { mutableStateOf("") }
  var bookmarkNote by remember { mutableStateOf("") }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .fillMaxHeight(0.9f)
        .padding(16.dp)
        .testTag("dialog_search_and_index")
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp)
      ) {
        // Top Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CyberCyan.copy(alpha = 0.2f))
                .padding(8.dp)
            ) {
              Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Search & Index Hub",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "Universal finder, symbols index, memory sectors, and bookmarks",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
            }
          }

          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close")
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Navigation Tabs
        TabRow(
          selectedTabIndex = selectedTab,
          containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("Universal Search", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("Symbols & Fields", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Default.FormatListBulleted, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          Tab(
            selected = selectedTab == 2,
            onClick = { selectedTab = 2 },
            text = { Text("Memory Sectors", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          Tab(
            selected = selectedTab == 3,
            onClick = { selectedTab = 3 },
            text = { Text("Bookmarks (${bookmarks.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // TAB CONTENTS
        when (selectedTab) {
          0 -> {
            // TAB 0: Universal Search
            Column(modifier = Modifier.fillMaxSize()) {
              OutlinedTextField(
                value = universalQuery,
                onValueChange = {
                  universalQuery = it
                  // Smart detection: if contains spaces or hex pairs or wildcards, search hex; else search text
                  val mode = if (it.contains("??") || it.contains(" ") || (it.length >= 2 && it.all { c -> c in "0123456789abcdefABCDEF ," })) {
                    SearchMode.HEX_PATTERN
                  } else {
                    SearchMode.ASCII_CASE_INSENSITIVE
                  }
                  onSearch(it, mode)
                },
                placeholder = { Text("Search text (e.g. 'GM', 'VIN'), hex ('48 65 6C'), or wildcards ('48 ?? 6C')...") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan) },
                trailingIcon = {
                  if (universalQuery.isNotEmpty()) {
                    IconButton(onClick = {
                      universalQuery = ""
                      onSearch("", SearchMode.ASCII_CASE_INSENSITIVE)
                    }) {
                      Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                  }
                },
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = CyberCyan,
                  unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth().testTag("universal_search_input")
              )

              Spacer(modifier = Modifier.height(6.dp))

              // Quick Search Mode Selector
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "Mode:",
                  style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )

                FilterChip(
                  selected = searchState.searchMode == SearchMode.HEX_PATTERN,
                  onClick = { onSearch(universalQuery, SearchMode.HEX_PATTERN) },
                  label = { Text("Hex / Wildcards", fontSize = 11.sp) },
                  colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan.copy(alpha = 0.2f))
                )

                FilterChip(
                  selected = searchState.searchMode == SearchMode.ASCII_CASE_INSENSITIVE,
                  onClick = { onSearch(universalQuery, SearchMode.ASCII_CASE_INSENSITIVE) },
                  label = { Text("Text (A=a)", fontSize = 11.sp) },
                  colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonEmerald.copy(alpha = 0.2f))
                )

                FilterChip(
                  selected = searchState.searchMode == SearchMode.ASCII_EXACT,
                  onClick = { onSearch(universalQuery, SearchMode.ASCII_EXACT) },
                  label = { Text("Text Exact (Aa)", fontSize = 11.sp) }
                )
              }

              Spacer(modifier = Modifier.height(8.dp))

              // Matches Results Header
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = if (searchState.matches.isEmpty()) "SEARCH INDEX RESULTS (0)" else "SEARCH INDEX RESULTS (${searchState.matches.size})",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = CyberCyan,
                    letterSpacing = 1.sp
                  )
                )

                if (searchState.matches.isNotEmpty()) {
                  Text(
                    text = "Tap any result to jump in file",
                    style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                  )
                }
              }

              Spacer(modifier = Modifier.height(6.dp))

              if (searchState.matches.isEmpty()) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = if (universalQuery.isBlank()) "Type a pattern or text above to search the file" else "No matches found in file for '$universalQuery'",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                  )
                }
              } else {
                LazyColumn(
                  modifier = Modifier.fillMaxWidth().weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  itemsIndexed(searchState.matches) { index, match ->
                    val isCurrent = index == searchState.activeIndex
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isCurrent) CyberCyan.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                          1.dp,
                          if (isCurrent) CyberCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                          RoundedCornerShape(6.dp)
                        )
                        .clickable {
                          onJumpToOffset(match.offset)
                          onDismiss()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                          text = "#%02d".format(index + 1),
                          style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                          ),
                          modifier = Modifier.width(36.dp)
                        )
                        Box(
                          modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(NeonAmber.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                          Text(
                            text = "0x%06X".format(match.offset),
                            style = MaterialTheme.typography.labelSmall.copy(
                              fontFamily = FontFamily.Monospace,
                              fontWeight = FontWeight.Bold,
                              color = NeonAmber,
                              fontSize = 11.sp
                            )
                          )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                          text = match.hexPreview,
                          style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                          )
                        )
                      }

                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                          text = "\"${match.asciiPreview}\"",
                          style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = NeonEmerald,
                            fontSize = 11.sp
                          )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.Default.NearMe, contentDescription = "Jump", tint = CyberCyan, modifier = Modifier.height(14.dp))
                      }
                    }
                  }
                }
              }
            }
          }

          1 -> {
            // TAB 1: Symbols & Field Index
            Column(modifier = Modifier.fillMaxSize()) {
              OutlinedTextField(
                value = indexFilterQuery,
                onValueChange = { indexFilterQuery = it },
                placeholder = { Text("Filter parameters and strings by keyword (e.g. 'spark', 'vin', 'temp')...") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NeonEmerald) },
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = NeonEmerald,
                  unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                textStyle = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().testTag("symbols_filter_input")
              )

              Spacer(modifier = Modifier.height(8.dp))

              val fields = activeStructure?.fields ?: emptyList()
              val filteredFields = if (indexFilterQuery.isBlank()) fields else {
                fields.filter {
                  it.definition.name.contains(indexFilterQuery, ignoreCase = true) ||
                      it.humanReadableValue.contains(indexFilterQuery, ignoreCase = true) ||
                      it.definition.description.contains(indexFilterQuery, ignoreCase = true)
                }
              }

              val filteredStrings = if (indexFilterQuery.isBlank()) extractedStrings else {
                extractedStrings.filter { it.text.contains(indexFilterQuery, ignoreCase = true) }
              }

              LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                // Section 1: Structured Fields
                if (filteredFields.isNotEmpty()) {
                  item {
                    Text(
                      text = "INDEXED CALIBRATION & STRUCTURED FIELDS (${filteredFields.size})",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = CyberCyan,
                        letterSpacing = 1.sp
                      ),
                      modifier = Modifier.padding(vertical = 4.dp)
                    )
                  }

                  items(filteredFields) { field ->
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable {
                          onJumpToOffset(field.offset)
                          onDismiss()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                          modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(CyberCyan.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                          Text(
                            text = "0x%04X".format(field.offset),
                            style = MaterialTheme.typography.labelSmall.copy(
                              fontFamily = FontFamily.Monospace,
                              fontWeight = FontWeight.Bold,
                              color = CyberCyan,
                              fontSize = 10.sp
                            )
                          )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                          Text(
                            text = field.definition.name,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                          )
                          Text(
                            text = field.definition.type.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                              fontSize = 10.sp
                            )
                          )
                        }
                      }

                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                          text = field.humanReadableValue,
                          style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = NeonAmber,
                            fontSize = 11.sp
                          )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.Default.NearMe, contentDescription = "Jump", tint = CyberCyan, modifier = Modifier.height(14.dp))
                      }
                    }
                  }
                }

                // Section 2: Extracted Text Strings
                if (filteredStrings.isNotEmpty()) {
                  item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                      text = "INDEXED TEXT LABELS & STRINGS (${filteredStrings.size})",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = NeonEmerald,
                        letterSpacing = 1.sp
                      ),
                      modifier = Modifier.padding(vertical = 4.dp)
                    )
                  }

                  items(filteredStrings) { str ->
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable {
                          onJumpToOffset(str.offset)
                          onDismiss()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                          modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(NeonEmerald.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                          Text(
                            text = "0x%04X".format(str.offset),
                            style = MaterialTheme.typography.labelSmall.copy(
                              fontFamily = FontFamily.Monospace,
                              fontWeight = FontWeight.Bold,
                              color = NeonEmerald,
                              fontSize = 10.sp
                            )
                          )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                          text = "\"${str.text}\"",
                          style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                          ),
                          maxLines = 1
                        )
                      }

                      Icon(Icons.Default.NearMe, contentDescription = "Jump", tint = NeonEmerald, modifier = Modifier.height(14.dp))
                    }
                  }
                }
              }
            }
          }

          2 -> {
            // TAB 2: Memory Sectors & Direct Jump
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              // Direct Offset Address Jumper
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(10.dp)
              ) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Text(
                    text = "DIRECT OFFSET / ADDRESS JUMP",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = CyberCyan)
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    OutlinedTextField(
                      value = directOffsetInput,
                      onValueChange = { directOffsetInput = it },
                      placeholder = { Text("e.g. 0x01A0 or 416") },
                      singleLine = true,
                      textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                      modifier = Modifier.weight(1f).height(54.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                      onClick = {
                        val parsed = if (directOffsetInput.startsWith("0x", ignoreCase = true)) {
                          directOffsetInput.substring(2).toIntOrNull(16)
                        } else {
                          directOffsetInput.toIntOrNull()
                        }
                        if (parsed != null && parsed in 0 until totalBytes) {
                          onJumpToOffset(parsed)
                          onDismiss()
                        }
                      },
                      colors = ButtonDefaults.buttonColors(containerColor = CyberCyan)
                    ) {
                      Text("Go", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }

              // Predefined Memory Sectors Index
              Text(
                text = "INDEXED FILE PARTITIONS & BLOCKS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = NeonAmber, letterSpacing = 1.sp)
              )

              val sectors = listOf(
                SectorItem("File Header & Magic Signature", 0x0000, minOf(0x003F, maxOf(0, totalBytes - 1)), "Identity, Container Magic, OS ID, VIN"),
                SectorItem("Primary Metadata / Table Index", minOf(0x0040, totalBytes), minOf(0x00FF, maxOf(0, totalBytes - 1)), "Partition table, table offsets, descriptors"),
                SectorItem("Calibration Payloads & Maps", minOf(0x0100, totalBytes), minOf(0x03FF, maxOf(0, totalBytes - 1)), "Spark timing, fuel trim, throttle maps, sensors"),
                SectorItem("Strings & Identifier Pool", minOf(0x0400, totalBytes), minOf(0x07FF, maxOf(0, totalBytes - 1)), "Embedded text, serial numbers, labels"),
                SectorItem("Tail / Checksum Block", maxOf(0, totalBytes - 64), maxOf(0, totalBytes - 1), "Verification CRC32, checksum hashes, end marker")
              )

              LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                items(sectors) { sec ->
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(8.dp))
                      .background(MaterialTheme.colorScheme.surfaceVariant)
                      .clickable {
                        onJumpToOffset(sec.startOffset)
                        onDismiss()
                      }
                      .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(text = sec.title, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                      Text(
                        text = sec.description,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Box(
                        modifier = Modifier
                          .clip(RoundedCornerShape(4.dp))
                          .background(Color.Black)
                          .padding(horizontal = 6.dp, vertical = 3.dp)
                      ) {
                        Text(
                          text = "0x%04X .. 0x%04X".format(sec.startOffset, sec.endOffset),
                          style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = CyberCyan,
                            fontSize = 10.sp
                          )
                        )
                      }
                      Spacer(modifier = Modifier.width(6.dp))
                      Icon(Icons.Default.NearMe, contentDescription = "Jump", tint = CyberCyan, modifier = Modifier.height(16.dp))
                    }
                  }
                }
              }
            }
          }

          3 -> {
            // TAB 3: Bookmarks Index
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "SAVED BOOKMARKS & QUICK JUMPS (${bookmarks.size})",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = NeonPurple,
                    letterSpacing = 1.sp
                  )
                )

                Button(
                  onClick = { showAddBookmarkRow = !showAddBookmarkRow },
                  colors = ButtonDefaults.buttonColors(containerColor = NeonPurple)
                ) {
                  Text(
                    if (showAddBookmarkRow) "Cancel" else "+ Bookmark 0x%04X".format(currentOffset),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                  )
                }
              }

              if (showAddBookmarkRow) {
                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "Add Bookmark at current cursor: 0x%04X".format(currentOffset), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    OutlinedTextField(
                      value = bookmarkLabel,
                      onValueChange = { bookmarkLabel = it },
                      label = { Text("Bookmark Label (e.g. 'Spark Table Start')") },
                      singleLine = true,
                      modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                    OutlinedTextField(
                      value = bookmarkNote,
                      onValueChange = { bookmarkNote = it },
                      label = { Text("Optional Note") },
                      singleLine = true,
                      modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                      Button(
                        onClick = {
                          if (bookmarkLabel.isNotBlank()) {
                            onAddBookmark(currentOffset, bookmarkLabel, bookmarkNote)
                            bookmarkLabel = ""
                            bookmarkNote = ""
                            showAddBookmarkRow = false
                          }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald)
                      ) {
                        Text("Save Bookmark", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                      }
                    }
                  }
                }
              }

              if (bookmarks.isEmpty()) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                  contentAlignment = Alignment.Center
                ) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.BookmarkBorder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.height(32.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                      text = "No custom bookmarks yet.",
                      style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    Text(
                      text = "Tap '+ Bookmark' to save important locations in this file.",
                      style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    )
                  }
                }
              } else {
                LazyColumn(
                  modifier = Modifier.fillMaxWidth().weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  items(bookmarks) { bm ->
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable {
                          onJumpToOffset(bm.offset)
                          onDismiss()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                          modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(NeonPurple.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                          Text(
                            text = "0x%04X".format(bm.offset),
                            style = MaterialTheme.typography.labelSmall.copy(
                              fontFamily = FontFamily.Monospace,
                              fontWeight = FontWeight.Bold,
                              color = NeonPurple,
                              fontSize = 10.sp
                            )
                          )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                          Text(text = bm.label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                          if (bm.note.isNotBlank()) {
                            Text(text = bm.note, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                          }
                        }
                      }

                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NearMe, contentDescription = "Jump", tint = CyberCyan, modifier = Modifier.height(14.dp))
                        IconButton(onClick = { onRemoveBookmark(bm.offset) }) {
                          Icon(Icons.Default.Delete, contentDescription = "Delete", tint = NeonRose, modifier = Modifier.height(16.dp))
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

private data class SectorItem(
  val title: String,
  val startOffset: Int,
  val endOffset: Int,
  val description: String,
)
