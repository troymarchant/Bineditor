package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.SearchState

@Composable
fun SearchReplaceDialog(
  searchState: SearchState,
  onSearch: (query: String, isHex: Boolean) -> Unit,
  onNextMatch: () -> Unit,
  onPrevMatch: () -> Unit,
  onReplace: (search: String, replace: String, isHex: Boolean, replaceAll: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf(searchState.query) }
  var replaceQuery by remember { mutableStateOf("") }
  var isHexMode by remember { mutableStateOf(searchState.isHex) }
  var showReplaceSection by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("search_replace_dialog"),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = if (showReplaceSection) "Search & Replace" else "Search Binary")
        }
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Mode switch chips (Hex vs Text)
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          FilterChip(
            selected = isHexMode,
            onClick = { isHexMode = true },
            label = { Text("Hex Bytes (e.g. 48 65 6C)") },
            modifier = Modifier.testTag("search_mode_hex")
          )
          FilterChip(
            selected = !isHexMode,
            onClick = { isHexMode = false },
            label = { Text("Text / ASCII") },
            modifier = Modifier.testTag("search_mode_text")
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Search Input
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          label = { Text(if (isHexMode) "Hex Sequence (e.g. 48 65 6C or 48 ?? 6C)" else "Text Query") },
          placeholder = { Text(if (isHexMode) "48 ?? 6C" else "Search string") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("search_query_input"),
          textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
        )

        // Matches info & navigation
        if (searchState.matches.isNotEmpty()) {
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "Match ${searchState.activeIndex + 1} of ${searchState.matches.size}",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary
            )
            Row {
              IconButton(onClick = onPrevMatch, modifier = Modifier.testTag("search_prev_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Match")
              }
              IconButton(onClick = onNextMatch, modifier = Modifier.testTag("search_next_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Match")
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Toggle Replace Section
        TextButton(
          onClick = { showReplaceSection = !showReplaceSection },
          modifier = Modifier.align(Alignment.End)
        ) {
          Text(if (showReplaceSection) "Hide Replace" else "Show Replace Option")
        }

        if (showReplaceSection) {
          Spacer(modifier = Modifier.height(4.dp))
          OutlinedTextField(
            value = replaceQuery,
            onValueChange = { replaceQuery = it },
            label = { Text(if (isHexMode) "Replace with Hex (e.g. 50 51 52)" else "Replace with Text") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("replace_query_input"),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
          )

          Spacer(modifier = Modifier.height(8.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            OutlinedButton(
              onClick = {
                onReplace(searchQuery, replaceQuery, isHexMode, false)
              },
              enabled = searchState.matches.isNotEmpty(),
              modifier = Modifier.weight(1f).testTag("button_replace_one")
            ) {
              Text("Replace", fontSize = 12.sp)
            }
            Button(
              onClick = {
                onReplace(searchQuery, replaceQuery, isHexMode, true)
              },
              enabled = searchState.matches.isNotEmpty(),
              modifier = Modifier.weight(1f).testTag("button_replace_all")
            ) {
              Text("Replace All", fontSize = 12.sp)
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSearch(searchQuery, isHexMode) },
        modifier = Modifier.testTag("button_perform_search")
      ) {
        Text("Find")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close")
      }
    }
  )
}
