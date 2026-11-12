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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import com.example.viewmodel.SearchMatchItem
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
  modifier: Modifier = Modifier,
) {
  var textQuery by remember(searchState.query) { mutableStateOf(searchState.query) }
  var currentMode by remember(searchState.searchMode) { mutableStateOf(searchState.searchMode) }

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
      // Top row: Mode chips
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
            if (textQuery.isNotBlank()) onSearch(textQuery, currentMode)
          },
          label = { Text("Hex Bytes (?? wildcards)", fontSize = 11.sp) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan.copy(alpha = 0.2f)),
          modifier = Modifier.testTag("search_chip_hex")
        )

        FilterChip(
          selected = currentMode == SearchMode.ASCII_CASE_INSENSITIVE,
          onClick = {
            currentMode = SearchMode.ASCII_CASE_INSENSITIVE
            if (textQuery.isNotBlank()) onSearch(textQuery, currentMode)
          },
          label = { Text("Text (A=a)", fontSize = 11.sp) },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonEmerald.copy(alpha = 0.2f)),
          modifier = Modifier.testTag("search_chip_ascii_nocase")
        )

        FilterChip(
          selected = currentMode == SearchMode.ASCII_EXACT,
          onClick = {
            currentMode = SearchMode.ASCII_EXACT
            if (textQuery.isNotBlank()) onSearch(textQuery, currentMode)
          },
          label = { Text("Text Exact (Aa)", fontSize = 11.sp) },
          modifier = Modifier.testTag("search_chip_ascii_exact")
        )

        FilterChip(
          selected = currentMode == SearchMode.BYTE_VALUE,
          onClick = {
            currentMode = SearchMode.BYTE_VALUE
            if (textQuery.isNotBlank()) onSearch(textQuery, currentMode)
          },
          label = { Text("Byte Value (0-255)", fontSize = 11.sp) },
          modifier = Modifier.testTag("search_chip_byte")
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
                SearchMode.HEX_PATTERN -> "e.g. 48 65 6C or 48 ?? 6C"
                SearchMode.ASCII_CASE_INSENSITIVE -> "Search text (case-insensitive)..."
                SearchMode.ASCII_EXACT -> "Search exact text..."
                SearchMode.BYTE_VALUE -> "e.g. 255 or 0"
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
              IconButton(onClick = {
                textQuery = ""
                onSearch("", currentMode)
              }) {
                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.height(16.dp))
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
            .height(52.dp)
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
              )
            )
          }

          Spacer(modifier = Modifier.width(4.dp))

          // Prev match
          IconButton(
            onClick = onPrevMatch,
            modifier = Modifier.testTag("search_btn_prev")
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Match", tint = CyberCyan)
          }

          // Next match
          IconButton(
            onClick = onNextMatch,
            modifier = Modifier.testTag("search_btn_next")
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Match", tint = CyberCyan)
          }

          // Toggle match list
          IconButton(
            onClick = onToggleMatchList,
            modifier = Modifier.testTag("search_btn_list")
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
              style = MaterialTheme.typography.labelSmall.copy(color = NeonRose, fontSize = 11.sp)
            )
          }
        }

        // Advanced Replace dialog launcher
        IconButton(
          onClick = onOpenAdvancedDialog,
          modifier = Modifier.testTag("search_btn_advanced")
        ) {
          Icon(Icons.Default.FindReplace, contentDescription = "Advanced Search & Replace")
        }

        // Close search bar
        IconButton(
          onClick = onClose,
          modifier = Modifier.testTag("search_btn_close")
        ) {
          Icon(Icons.Default.Close, contentDescription = "Close Search")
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
