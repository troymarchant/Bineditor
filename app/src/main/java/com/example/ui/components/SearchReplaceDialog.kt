package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BinaryFindReplaceEngine
import com.example.model.BinarySearchKind
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import com.example.viewmodel.SearchMode
import com.example.viewmodel.SearchState
import java.util.Locale

@Composable
fun SearchReplaceDialog(
  searchState: SearchState,
  fileName: String = "loaded.bin",
  totalBytes: Int = 0,
  onSearch: (query: String, mode: SearchMode) -> Unit,
  onNextMatch: () -> Unit,
  onPrevMatch: () -> Unit,
  onSelectMatch: (Int) -> Unit = {},
  onReplace: (search: String, replace: String, searchMode: SearchMode, replaceIsHex: Boolean, replaceAll: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf(searchState.query) }
  var searchMode by remember { mutableStateOf(searchState.searchMode) }
  var replaceQuery by remember { mutableStateOf(searchState.replaceQuery) }
  var replaceIsHex by remember { mutableStateOf(searchState.replaceIsHex) }

  val findPreview = remember(searchQuery, searchMode) {
    BinaryFindReplaceEngine.previewInput(searchQuery, searchMode.toSharedKind(), allowWildcards = true)
  }
  val replacePreview = remember(replaceQuery, replaceIsHex) {
    val kind = if (replaceIsHex) BinarySearchKind.HEX_PATTERN else BinarySearchKind.ASCII_EXACT
    BinaryFindReplaceEngine.previewInput(replaceQuery, kind, allowWildcards = false)
  }

  val activeMatch = searchState.activeMatch
  val canReplace = searchQuery.isNotBlank() &&
    searchState.matches.isNotEmpty() &&
    replaceQuery.isNotBlank() &&
    replacePreview.isValid

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      tonalElevation = 6.dp,
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .widthIn(max = 600.dp)
        .padding(12.dp)
        .testTag("search_replace_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CyberCyan.copy(alpha = 0.2f))
                .padding(8.dp)
            ) {
              Icon(Icons.Default.FindReplace, contentDescription = null, tint = CyberCyan)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Find & Replace",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "$fileName • $totalBytes bytes",
                style = MaterialTheme.typography.bodySmall.copy(
                  fontFamily = FontFamily.Monospace,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              )
            }
          }

          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Icon(Icons.Default.Close, contentDescription = "Close Find & Replace")
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        // FIND SECTION
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "1. FIND BYTE SEQUENCE",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              color = CyberCyan,
              letterSpacing = 1.sp
            )
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            FilterChip(
              selected = searchMode == SearchMode.HEX_PATTERN,
              onClick = {
                searchMode = SearchMode.HEX_PATTERN
                onSearch(searchQuery, searchMode)
              },
              label = { Text("Hex Bytes (??)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan.copy(alpha = 0.22f)),
              modifier = Modifier.testTag("search_mode_hex")
            )
            FilterChip(
              selected = searchMode == SearchMode.ASCII_CASE_INSENSITIVE,
              onClick = {
                searchMode = SearchMode.ASCII_CASE_INSENSITIVE
                onSearch(searchQuery, searchMode)
              },
              label = { Text("ASCII (A=a)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonEmerald.copy(alpha = 0.22f)),
              modifier = Modifier.testTag("search_mode_text")
            )
            FilterChip(
              selected = searchMode == SearchMode.ASCII_EXACT,
              onClick = {
                searchMode = SearchMode.ASCII_EXACT
                onSearch(searchQuery, searchMode)
              },
              label = { Text("ASCII Exact (Aa)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonEmerald.copy(alpha = 0.22f)),
              modifier = Modifier.testTag("search_mode_text_exact")
            )
            FilterChip(
              selected = searchMode == SearchMode.BYTE_VALUE,
              onClick = {
                searchMode = SearchMode.BYTE_VALUE
                onSearch(searchQuery, searchMode)
              },
              label = { Text("Byte (0-255)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
              modifier = Modifier.testTag("search_mode_byte")
            )
          }

          OutlinedTextField(
            value = searchQuery,
            onValueChange = {
              searchQuery = it
              onSearch(it, searchMode)
            },
            label = {
              Text(
                when (searchMode) {
                  SearchMode.HEX_PATTERN -> "Hex Pattern (e.g. 48 65 6C or 48 ?? 6C)"
                  SearchMode.ASCII_CASE_INSENSITIVE -> "ASCII Text (Case-Insensitive)"
                  SearchMode.ASCII_EXACT -> "ASCII Text (Case-Sensitive)"
                  SearchMode.BYTE_VALUE -> "Single Byte Value (0-255 or 0xFF)"
                }
              )
            },
            placeholder = {
              Text(
                when (searchMode) {
                  SearchMode.HEX_PATTERN -> "48 65 6C or 48 ?? 6C"
                  SearchMode.ASCII_CASE_INSENSITIVE,
                  SearchMode.ASCII_EXACT -> "e.g. Hello or 1G1YY26"
                  SearchMode.BYTE_VALUE -> "255 or 0xFF"
                }
              )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(
                  onClick = {
                    searchQuery = ""
                    onSearch("", searchMode)
                  },
                  modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                  Icon(Icons.Default.Close, contentDescription = "Clear find text")
                }
              }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch(searchQuery, searchMode) }),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = CyberCyan,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("search_query_input")
          )

          if (searchQuery.isNotBlank()) {
            val statusColor = if (findPreview.isValid) NeonEmerald else NeonRose
            val statusMsg = if (findPreview.isValid) {
              "${findPreview.byteCount} B • Hex: ${findPreview.hexPreview} • ASCII: \"${findPreview.asciiPreview}\""
            } else {
              findPreview.errorMessage ?: "Invalid search sequence"
            }
            Text(
              text = statusMsg,
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                color = statusColor,
                fontSize = 11.sp
              )
            )
          }
        }

        // MATCH STATUS & PREVIEW CARD
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(
            1.dp,
            when {
              searchState.matches.isNotEmpty() -> NeonAmber.copy(alpha = 0.6f)
              searchQuery.isNotBlank() && findPreview.isValid -> NeonRose.copy(alpha = 0.5f)
              else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            }
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = when {
                  searchState.matches.isNotEmpty() ->
                    "Match ${searchState.activeIndex + 1} of ${searchState.matches.size}"
                  searchQuery.isNotBlank() && findPreview.isValid ->
                    "0 matches found in $fileName"
                  else ->
                    "Enter a hex or ASCII sequence to scan $fileName"
                },
                style = MaterialTheme.typography.bodySmall.copy(
                  fontWeight = FontWeight.Bold,
                  color = when {
                    searchState.matches.isNotEmpty() -> NeonAmber
                    searchQuery.isNotBlank() && findPreview.isValid -> NeonRose
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  }
                ),
                modifier = Modifier.testTag("dialog_match_status_text")
              )

              if (searchState.matches.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  IconButton(
                    onClick = onPrevMatch,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("search_prev_button")
                  ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Match", tint = CyberCyan)
                  }
                  IconButton(
                    onClick = onNextMatch,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("search_next_button")
                  ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Match", tint = CyberCyan)
                  }
                }
              }
            }

            if (activeMatch != null) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(6.dp))
                  .background(MaterialTheme.colorScheme.surface)
                  .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "Offset 0x%06X (%d B)".format(Locale.US, activeMatch.offset, activeMatch.length),
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = CyberCyan
                  )
                )
                Text(
                  text = "${activeMatch.hexPreview}  \"${activeMatch.asciiPreview}\"",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    color = NeonEmerald
                  ),
                  maxLines = 1
                )
              }
            }

            if (searchState.matches.size > 1) {
              LazyColumn(
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(max = 110.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
              ) {
                itemsIndexed(searchState.matches) { idx, item ->
                  val isCurrent = idx == searchState.activeIndex
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(4.dp))
                      .background(if (isCurrent) CyberCyan.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                      .clickable { onSelectMatch(idx) }
                      .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = "#%d @ 0x%06X".format(Locale.US, idx + 1, item.offset),
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        color = if (isCurrent) CyberCyan else NeonAmber,
                        fontSize = 11.sp
                      )
                    )
                    Text(
                      text = "${item.hexPreview}  \"${item.asciiPreview}\"",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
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

        // REPLACE SECTION (Always visible for Find & Replace workflow)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "2. REPLACE WITH",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                color = NeonAmber,
                letterSpacing = 1.sp
              )
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              FilterChip(
                selected = replaceIsHex,
                onClick = { replaceIsHex = true },
                label = { Text("Hex Bytes", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan.copy(alpha = 0.22f)),
                modifier = Modifier.testTag("replace_mode_hex")
              )
              FilterChip(
                selected = !replaceIsHex,
                onClick = { replaceIsHex = false },
                label = { Text("ASCII Text", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonEmerald.copy(alpha = 0.22f)),
                modifier = Modifier.testTag("replace_mode_ascii")
              )
            }
          }

          OutlinedTextField(
            value = replaceQuery,
            onValueChange = { replaceQuery = it },
            label = {
              Text(if (replaceIsHex) "Replacement Hex (e.g. 4E 4F 50)" else "Replacement ASCII Text")
            },
            placeholder = {
              Text(if (replaceIsHex) "e.g. 50 51 52 or 9090" else "e.g. World")
            },
            leadingIcon = { Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = NeonAmber) },
            trailingIcon = {
              if (replaceQuery.isNotEmpty()) {
                IconButton(
                  onClick = { replaceQuery = "" },
                  modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                  Icon(Icons.Default.Close, contentDescription = "Clear replace text")
                }
              }
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = NeonAmber,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("replace_query_input")
          )

          if (replaceQuery.isNotBlank()) {
            val repColor = if (replacePreview.isValid) NeonEmerald else NeonRose
            val repText = if (replacePreview.isValid) {
              "${replacePreview.byteCount} B • Hex: ${replacePreview.hexPreview} • ASCII: \"${replacePreview.asciiPreview}\""
            } else {
              replacePreview.errorMessage ?: "Invalid replacement bytes"
            }
            Text(
              text = repText,
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                color = repColor,
                fontSize = 11.sp
              )
            )
          }

          // Size Impact Badge
          val matchByteLen = activeMatch?.length ?: findPreview.byteCount.takeIf { findPreview.isValid }
          if (matchByteLen != null && matchByteLen > 0 && replacePreview.isValid && replaceQuery.isNotBlank()) {
            val delta = replacePreview.byteCount - matchByteLen
            val (badgeColor, badgeText) = if (delta == 0) {
              NeonEmerald to "Exact length match ($matchByteLen B) — binary offsets preserved"
            } else {
              val sign = if (delta > 0) "+$delta" else "$delta"
              NeonAmber to "Length shifts: $matchByteLen B → ${replacePreview.byteCount} B ($sign B) — downstream offsets will shift"
            }
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(badgeColor.copy(alpha = 0.14f))
                .border(1.dp, badgeColor.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .testTag("replace_length_badge")
            ) {
              Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.SemiBold,
                  color = badgeColor,
                  fontSize = 10.sp
                )
              )
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        // Action Bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Text("Close")
          }

          Spacer(modifier = Modifier.weight(1f))

          OutlinedButton(
            onClick = { onSearch(searchQuery, searchMode) },
            enabled = searchQuery.isNotBlank(),
            modifier = Modifier.minimumInteractiveComponentSize().testTag("button_perform_search")
          ) {
            Text("Find", fontSize = 12.sp)
          }

          OutlinedButton(
            onClick = { onReplace(searchQuery, replaceQuery, searchMode, replaceIsHex, false) },
            enabled = canReplace,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("button_replace_one")
          ) {
            Text("Replace", fontSize = 12.sp)
          }

          Button(
            onClick = { onReplace(searchQuery, replaceQuery, searchMode, replaceIsHex, true) },
            enabled = canReplace,
            colors = ButtonDefaults.buttonColors(containerColor = NeonAmber),
            modifier = Modifier.minimumInteractiveComponentSize().testTag("button_replace_all")
          ) {
            Text(
              text = if (searchState.matches.isNotEmpty()) "Replace All (${searchState.matches.size})" else "Replace All",
              color = Color.Black,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp
            )
          }
        }
      }
    }
  }
}
