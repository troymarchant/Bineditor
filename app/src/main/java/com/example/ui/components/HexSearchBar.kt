package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BinaryFindReplaceEngine
import com.example.model.BinarySearchKind
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.viewmodel.SearchMode
import com.example.viewmodel.SearchState

@Composable
fun HexSearchBar(
  searchState: SearchState,
  onSearch: (query: String, mode: SearchMode) -> Unit,
  onNextMatch: () -> Unit,
  onPrevMatch: () -> Unit,
  onSelectMatch: (Int) -> Unit,
  onToggleMatchList: () -> Unit,
  onOpenAdvancedDialog: () -> Unit,
  onClose: () -> Unit,
  onToggleInlineReplace: () -> Unit = {},
  onReplace: (search: String, replace: String, mode: SearchMode, replaceIsHex: Boolean, replaceAll: Boolean) -> Unit = { _, _, _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  var textQuery by remember(searchState.query) { mutableStateOf(searchState.query) }
  var currentMode by remember(searchState.searchMode) { mutableStateOf(searchState.searchMode) }
  var replaceQuery by remember(searchState.replaceQuery) { mutableStateOf(searchState.replaceQuery) }
  var replaceIsHex by remember(searchState.replaceIsHex) { mutableStateOf(searchState.replaceIsHex) }

  val replacePreview = remember(replaceQuery, replaceIsHex) {
    val kind = if (replaceIsHex) BinarySearchKind.HEX_PATTERN else BinarySearchKind.ASCII_EXACT
    BinaryFindReplaceEngine.previewInput(replaceQuery, kind, allowWildcards = false)
  }

  ElevatedCard(
    shape = RoundedCornerShape(10.dp),
    modifier = modifier
      .fillMaxWidth()
      .testTag("hex_search_bar")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .padding(8.dp)
    ) {
      // Top row: Mode chips + Inline Replace toggle
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        FilterChip(
          selected = currentMode == SearchMode.HEX_PATTERN,
          onClick = {
            currentMode = SearchMode.HEX_PATTERN
            replaceIsHex = true
            if (textQuery.isNotBlank()) onSearch(textQuery, currentMode)
          },
          label = { Text("Hex Bytes (??)", fontSize = 11.sp) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan.copy(alpha = 0.2f)),
          modifier = Modifier.testTag("search_chip_hex")
        )

        FilterChip(
          selected = currentMode == SearchMode.ASCII_CASE_INSENSITIVE,
          onClick = {
            currentMode = SearchMode.ASCII_CASE_INSENSITIVE
            replaceIsHex = false
            if (textQuery.isNotBlank()) onSearch(textQuery, currentMode)
          },
          label = { Text("ASCII (A=a)", fontSize = 11.sp) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonEmerald.copy(alpha = 0.2f)),
          modifier = Modifier.testTag("search_chip_ascii_nocase")
        )

        FilterChip(
          selected = currentMode == SearchMode.ASCII_EXACT,
          onClick = {
            currentMode = SearchMode.ASCII_EXACT
            replaceIsHex = false
            if (textQuery.isNotBlank()) onSearch(textQuery, currentMode)
          },
          label = { Text("ASCII Exact (Aa)", fontSize = 11.sp) },
          modifier = Modifier.testTag("search_chip_ascii_exact")
        )

        FilterChip(
          selected = currentMode == SearchMode.BYTE_VALUE,
          onClick = {
            currentMode = SearchMode.BYTE_VALUE
            replaceIsHex = true
            if (textQuery.isNotBlank()) onSearch(textQuery, currentMode)
          },
          label = { Text("Byte (0-255)", fontSize = 11.sp) },
          modifier = Modifier.testTag("search_chip_byte")
        )

        FilterChip(
          selected = searchState.isInlineReplaceOpen,
          onClick = onToggleInlineReplace,
          leadingIcon = {
            Icon(
              Icons.Default.FindReplace,
              contentDescription = null,
              tint = if (searchState.isInlineReplaceOpen) NeonAmber else CyberCyan,
              modifier = Modifier.height(14.dp)
            )
          },
          label = {
            Text(
              text = "Replace",
              fontSize = 11.sp,
              fontWeight = if (searchState.isInlineReplaceOpen) FontWeight.Bold else FontWeight.Medium,
            )
          },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonAmber.copy(alpha = 0.24f)),
          modifier = Modifier.testTag("search_chip_toggle_replace")
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Main Input & Controls Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        OutlinedTextField(
          value = textQuery,
          onValueChange = {
            textQuery = it
            onSearch(it, currentMode)
          },
          placeholder = {
            Text(
              when (currentMode) {
                SearchMode.HEX_PATTERN -> "Find hex e.g. 48 65 6C or 48 ?? 6C"
                SearchMode.ASCII_CASE_INSENSITIVE -> "Find ASCII text (case-insensitive)..."
                SearchMode.ASCII_EXACT -> "Find exact ASCII text..."
                SearchMode.BYTE_VALUE -> "Find byte 0-255 or 0xFF..."
              },
              fontSize = 12.sp
            )
          },
          singleLine = true,
          leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(18.dp))
          },
          trailingIcon = {
            if (textQuery.isNotEmpty()) {
              IconButton(
                onClick = {
                  textQuery = ""
                  onSearch("", currentMode)
                },
                modifier = Modifier.minimumInteractiveComponentSize()
              ) {
                Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.height(16.dp))
              }
            }
          },
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { onNextMatch() }),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CyberCyan,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
          ),
          textStyle = MaterialTheme.typography.bodyMedium.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("hex_search_input")
        )

        Spacer(modifier = Modifier.width(6.dp))

        // Match status count
        if (searchState.matches.isNotEmpty()) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(NeonAmber.copy(alpha = 0.2f))
              .border(1.dp, NeonAmber, RoundedCornerShape(6.dp))
              .padding(horizontal = 8.dp, vertical = 6.dp)
          ) {
            Text(
              text = "${searchState.activeIndex + 1}/${searchState.matches.size}",
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = NeonAmber,
                fontSize = 11.sp
              ),
              modifier = Modifier.testTag("hex_search_match_count")
            )
          }

          Spacer(modifier = Modifier.width(2.dp))

          IconButton(
            onClick = onPrevMatch,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("search_btn_prev")
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Match", tint = CyberCyan)
          }

          IconButton(
            onClick = onNextMatch,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("search_btn_next")
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Match", tint = CyberCyan)
          }

          IconButton(
            onClick = onToggleMatchList,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("search_btn_list")
          ) {
            Icon(
              Icons.Default.List,
              contentDescription = "Match List",
              tint = if (searchState.isMatchListOpen) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        } else if (textQuery.isNotBlank()) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(NeonRose.copy(alpha = 0.2f))
              .padding(horizontal = 8.dp, vertical = 6.dp)
          ) {
            Text(
              text = "0 matches",
              style = MaterialTheme.typography.labelSmall.copy(color = NeonRose, fontSize = 11.sp),
              modifier = Modifier.testTag("hex_search_zero_matches")
            )
          }
        }

        // Full Find & Replace Studio Dialog launcher
        IconButton(
          onClick = onOpenAdvancedDialog,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("search_btn_advanced")
        ) {
          Icon(Icons.Default.OpenInNew, contentDescription = "Open Find & Replace Dialog", tint = NeonPurple)
        }

        // Close search bar
        IconButton(
          onClick = onClose,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("search_btn_close")
        ) {
          Icon(Icons.Default.Close, contentDescription = "Close Search")
        }
      }

      // Expandable Inline Replace Controls
      AnimatedVisibility(
        visible = searchState.isInlineReplaceOpen,
        enter = expandVertically(),
        exit = shrinkVertically()
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            .border(1.dp, NeonAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            OutlinedTextField(
              value = replaceQuery,
              onValueChange = { replaceQuery = it },
              placeholder = {
                Text(
                  if (replaceIsHex) "Replace with hex e.g. 4E 4F 50" else "Replace with ASCII text...",
                  fontSize = 12.sp
                )
              },
              singleLine = true,
              leadingIcon = {
                Icon(Icons.Default.FindReplace, contentDescription = null, tint = NeonAmber, modifier = Modifier.height(18.dp))
              },
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeonAmber,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
              ),
              textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
              ),
              modifier = Modifier
                .weight(1f)
                .testTag("inline_replace_input")
            )

            FilterChip(
              selected = replaceIsHex,
              onClick = { replaceIsHex = true },
              label = { Text("Hex", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan.copy(alpha = 0.22f)),
              modifier = Modifier.testTag("inline_replace_mode_hex")
            )

            FilterChip(
              selected = !replaceIsHex,
              onClick = { replaceIsHex = false },
              label = { Text("ASCII", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonEmerald.copy(alpha = 0.22f)),
              modifier = Modifier.testTag("inline_replace_mode_ascii")
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            val statusText = when {
              replaceQuery.isBlank() -> "Enter replacement bytes (${if (replaceIsHex) "Hex" else "ASCII"})"
              !replacePreview.isValid -> replacePreview.errorMessage ?: "Invalid hex sequence"
              else -> {
                val activeLen = searchState.activeMatch?.length
                val lenNote = if (activeLen != null && activeLen != replacePreview.byteCount) {
                  " • Shifts size ($activeLen B → ${replacePreview.byteCount} B)"
                } else {
                  ""
                }
                "${replacePreview.byteCount} B: ${replacePreview.hexPreview}$lenNote"
              }
            }
            Text(
              text = statusText,
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = when {
                  replaceQuery.isNotBlank() && !replacePreview.isValid -> NeonRose
                  searchState.activeMatch != null && replacePreview.isValid &&
                    searchState.activeMatch!!.length != replacePreview.byteCount -> NeonAmber
                  else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
              ),
              modifier = Modifier.weight(1f).padding(end = 8.dp)
            )

            val canReplace = searchState.matches.isNotEmpty() && replacePreview.isValid && textQuery.isNotBlank()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              OutlinedButton(
                onClick = { onReplace(textQuery, replaceQuery, currentMode, replaceIsHex, false) },
                enabled = canReplace,
                modifier = Modifier.testTag("inline_btn_replace_one")
              ) {
                Text("Replace", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
              }

              Button(
                onClick = { onReplace(textQuery, replaceQuery, currentMode, replaceIsHex, true) },
                enabled = canReplace,
                colors = ButtonDefaults.buttonColors(containerColor = NeonAmber),
                modifier = Modifier.testTag("inline_btn_replace_all")
              ) {
                Text(
                  text = if (searchState.matches.isNotEmpty()) "Replace All (${searchState.matches.size})" else "Replace All",
                  color = Color.Black,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }
          }
        }
      }

      // Expandable Matches List Dropdown
      AnimatedVisibility(
        visible = searchState.isMatchListOpen && searchState.matches.isNotEmpty(),
        enter = expandVertically(),
        exit = shrinkVertically()
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(8.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "ALL OCCURRENCES (${searchState.matches.size})",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                color = CyberCyan,
                letterSpacing = 1.sp
              )
            )
            Text(
              text = "Tap to jump",
              style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            )
          }

          Spacer(modifier = Modifier.height(4.dp))

          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .height(140.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            itemsIndexed(searchState.matches) { index, item ->
              val isSelected = index == searchState.activeIndex
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (isSelected) CyberCyan.copy(alpha = 0.25f) else Color.Transparent)
                  .clickable { onSelectMatch(index) }
                  .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    text = "#%d".format(index + 1),
                    style = MaterialTheme.typography.bodySmall.copy(
                      fontFamily = FontFamily.Monospace,
                      color = if (isSelected) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                      fontSize = 11.sp
                    ),
                    modifier = Modifier.width(32.dp)
                  )
                  Text(
                    text = "0x%06X".format(item.offset),
                    style = MaterialTheme.typography.bodySmall.copy(
                      fontFamily = FontFamily.Monospace,
                      fontWeight = FontWeight.Bold,
                      color = if (isSelected) CyberCyan else NeonAmber,
                      fontSize = 11.sp
                    ),
                    modifier = Modifier.width(72.dp)
                  )
                  Text(
                    text = item.hexPreview,
                    style = MaterialTheme.typography.bodySmall.copy(
                      fontFamily = FontFamily.Monospace,
                      fontSize = 11.sp
                    ),
                    maxLines = 1
                  )
                }

                Text(
                  text = "\"${item.asciiPreview}\"",
                  style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    color = NeonEmerald,
                    fontSize = 11.sp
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
