package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ExtractedString
import com.example.model.ParsedStructField
import com.example.model.ParsedStructure
import com.example.model.StructFieldType
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose

@Composable
fun HumanInteractionView(
  fileName: String,
  totalBytes: Int,
  activeStructure: ParsedStructure?,
  extractedStrings: List<ExtractedString>,
  humanSummaryText: String,
  humanJsonText: String,
  onUpdateField: (ParsedStructField, String) -> Unit,
  onUpdateStringAtOffset: (Int, String) -> Unit,
  onJumpToOffset: (Int) -> Unit,
  onCopyText: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) } // 0: Form Editor, 1: Text & Labels, 2: Human JSON / Report

  Column(
    modifier = modifier
      .fillMaxSize()
      .testTag("human_interaction_view")
  ) {
    // Executive File Summary Card
    ElevatedCard(
      shape = RoundedCornerShape(12.dp),
      colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(14.dp)) {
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
              Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyberCyan)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Human Interaction Studio",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "Interpreted and editable in plain English without raw hex math",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
            }
          }

          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Text(
              text = "$totalBytes Bytes",
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = CyberCyan
              )
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Studio Navigation Tabs
    TabRow(
      selectedTabIndex = selectedTab,
      containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
      Tab(
        selected = selectedTab == 0,
        onClick = { selectedTab = 0 },
        text = { Text("Human Form Editor", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
      )
      Tab(
        selected = selectedTab == 1,
        onClick = { selectedTab = 1 },
        text = { Text("Text & Labels (${extractedStrings.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
      )
      Tab(
        selected = selectedTab == 2,
        onClick = { selectedTab = 2 },
        text = { Text("Human JSON & Report", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Studio Tab Body
    when (selectedTab) {
      0 -> {
        // Tab 0: Human Form Editor
        if (activeStructure == null || activeStructure.fields.isEmpty()) {
          Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Icon(Icons.Default.Info, contentDescription = null, tint = NeonAmber, modifier = Modifier.height(32.dp))
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "No structured parameters currently mapped.",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium
              )
              Text(
                text = "Use the 'Side-by-Side' or 'File Structure' tab to select a template, or browse readable strings in the 'Text & Labels' tab.",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier.padding(top = 4.dp)
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            itemsIndexed(activeStructure.fields) { index, field ->
              HumanFieldCard(
                field = field,
                onUpdateValue = { newVal -> onUpdateField(field, newVal) },
                onJump = { onJumpToOffset(field.offset) }
              )
            }
          }
        }
      }

      1 -> {
        // Tab 1: Text & Labels Explorer
        if (extractedStrings.isEmpty()) {
          Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
          ) {
            Text(
              text = "No ASCII text strings found in this binary file.",
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(16.dp)
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            itemsIndexed(extractedStrings) { index, str ->
              HumanStringItemCard(
                str = str,
                onUpdateText = { newText -> onUpdateStringAtOffset(str.offset, newText) },
                onJump = { onJumpToOffset(str.offset) }
              )
            }
          }
        }
      }

      2 -> {
        // Tab 2: Human JSON & Plain-English Report
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          item {
            Card(
              shape = RoundedCornerShape(10.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "PLAIN ENGLISH EXECUTIVE SUMMARY",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      color = CyberCyan,
                      letterSpacing = 1.sp
                    )
                  )
                  IconButton(onClick = { onCopyText(humanSummaryText, "Executive Summary") }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Summary", tint = CyberCyan)
                  }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = humanSummaryText,
                  style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                  )
                )
              }
            }
          }

          item {
            Card(
              shape = RoundedCornerShape(10.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "HUMAN-READABLE JSON REPRESENTATION",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      color = NeonEmerald,
                      letterSpacing = 1.sp
                    )
                  )
                  IconButton(onClick = { onCopyText(humanJsonText, "Human JSON") }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy JSON", tint = NeonEmerald)
                  }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black)
                    .padding(10.dp)
                ) {
                  Text(
                    text = humanJsonText,
                    style = MaterialTheme.typography.bodySmall.copy(
                      fontFamily = FontFamily.Monospace,
                      color = CyberCyan,
                      fontSize = 11.sp
                    )
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HumanFieldCard(
  field: ParsedStructField,
  onUpdateValue: (String) -> Unit,
  onJump: () -> Unit,
) {
  var isEditing by remember { mutableStateOf(false) }
  var editedValue by remember(field.humanReadableValue) { mutableStateOf(field.humanReadableValue) }

  Card(
    shape = RoundedCornerShape(10.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = field.definition.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
          )
          Text(
            text = field.definition.description,
            style = MaterialTheme.typography.bodySmall.copy(
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 11.sp
            )
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(CyberCyan.copy(alpha = 0.15f))
              .padding(horizontal = 6.dp, vertical = 2.dp)
          ) {
            Text(
              text = "0x%04X".format(field.offset),
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                color = CyberCyan,
                fontSize = 10.sp
              )
            )
          }

          Spacer(modifier = Modifier.width(6.dp))

          TextButton(onClick = onJump) {
            Text("Jump", fontSize = 11.sp)
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      if (!isEditing) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "Value: ",
              style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
            Text(
              text = field.humanReadableValue,
              style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = NeonAmber
              )
            )
          }

          IconButton(onClick = { isEditing = true }) {
            Icon(Icons.Default.Edit, contentDescription = "Edit Value", tint = CyberCyan, modifier = Modifier.height(16.dp))
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = editedValue,
            onValueChange = { editedValue = it },
            singleLine = true,
            label = { Text("New Human Value") },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.weight(1f).height(56.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Button(
            onClick = {
              onUpdateValue(editedValue)
              isEditing = false
            },
            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan)
          ) {
            Text("Save", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
          IconButton(onClick = { isEditing = false }) {
            Icon(Icons.Default.Close, contentDescription = "Cancel")
          }
        }
      }
    }
  }
}

@Composable
private fun HumanStringItemCard(
  str: ExtractedString,
  onUpdateText: (String) -> Unit,
  onJump: () -> Unit,
) {
  var isEditing by remember { mutableStateOf(false) }
  var editedText by remember(str.text) { mutableStateOf(str.text) }

  Card(
    shape = RoundedCornerShape(8.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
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
              text = "0x%04X (%d chars)".format(str.offset, str.length),
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                color = NeonEmerald,
                fontSize = 10.sp
              )
            )
          }
        }

        Row {
          TextButton(onClick = onJump) {
            Text("View Hex", fontSize = 11.sp)
          }
          IconButton(onClick = { isEditing = !isEditing }) {
            Icon(Icons.Default.Edit, contentDescription = "Edit Text", tint = CyberCyan, modifier = Modifier.height(16.dp))
          }
        }
      }

      if (!isEditing) {
        Text(
          text = "\"${str.text}\"",
          style = MaterialTheme.typography.bodyMedium.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = CyberCyan
          ),
          modifier = Modifier.padding(vertical = 4.dp)
        )
      } else {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = editedText,
            onValueChange = { editedText = it },
            singleLine = true,
            label = { Text("Edit String") },
            modifier = Modifier.weight(1f).height(56.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Button(
            onClick = {
              onUpdateText(editedText)
              isEditing = false
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald)
          ) {
            Text("Apply", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
          }
        }
      }
    }
  }
}
