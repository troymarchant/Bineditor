package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ParsedStructField
import com.example.model.ParsedStructure
import com.example.model.StructFieldDefinition
import com.example.model.StructFieldType
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose

@Composable
fun FileStructureVisualizer(
  activeStructure: ParsedStructure?,
  totalFileBytes: Int,
  selectedFieldIndex: Int,
  onSelectField: (Int) -> Unit,
  onAddFieldDefinition: (StructFieldDefinition) -> Unit,
  onJumpToOffset: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddFieldDialog by remember { mutableStateOf(false) }
  var visualizerMode by remember { mutableStateOf("Diagram") } // "Diagram" or "Tree"

  Surface(
    modifier = modifier.testTag("file_structure_visualizer"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.AccountTree, contentDescription = null, tint = CyberCyan)
          Spacer(modifier = Modifier.width(6.dp))
          Column {
            Text(
              text = "FILE STRUCTURE LAYOUT VISUALIZER",
              style = MaterialTheme.typography.labelSmall.copy(
                color = CyberCyan,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
              )
            )
            Text(
              text = "Memory map & layout diagram (${activeStructure?.fields?.size ?: 0} fields mapped)",
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          FilledTonalButton(
            onClick = { showAddFieldDialog = true },
            modifier = Modifier.height(30.dp)
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.height(12.dp).padding(end = 4.dp))
            Text("Add Field", fontSize = 11.sp)
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // View switcher chips (Diagram vs Tree)
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        FilterChip(
          selected = visualizerMode == "Diagram",
          onClick = { visualizerMode = "Diagram" },
          label = { Text("Memory Map Diagram", fontSize = 11.sp) },
          leadingIcon = { Icon(Icons.Default.InsertChart, contentDescription = null, modifier = Modifier.height(14.dp)) }
        )
        FilterChip(
          selected = visualizerMode == "Tree",
          onClick = { visualizerMode = "Tree" },
          label = { Text("Layout Tree", fontSize = 11.sp) },
          leadingIcon = { Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.height(14.dp)) }
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      val fields = activeStructure?.fields ?: emptyList()

      if (fields.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxWidth().height(180.dp),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "No structure layout defined yet.\nTap '+ Add Field' to map fields and generate the layout diagram.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      } else {
        if (visualizerMode == "Diagram") {
          // 1. VISUAL MEMORY MAP BLOCK DIAGRAM
          Column {
            Text(
              text = "Memory Allocation Tape Diagram (0x0000 .. 0x%04X):".format(totalFileBytes),
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
            Spacer(modifier = Modifier.height(4.dp))

            // Scrollable horizontal block diagram
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                .horizontalScroll(rememberScrollState())
                .padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(2.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              fields.forEachIndexed { index, field ->
                val isSelected = index == selectedFieldIndex
                val blockColor = getFieldTypeColor(field.definition.type)
                val blockWidth = (field.length * 18).coerceIn(48, 140)

                Box(
                  modifier = Modifier
                    .width(blockWidth.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSelected) blockColor else blockColor.copy(alpha = 0.35f))
                    .border(
                      width = if (isSelected) 2.dp else 1.dp,
                      color = if (isSelected) MaterialTheme.colorScheme.onSurface else blockColor,
                      shape = RoundedCornerShape(6.dp)
                    )
                    .clickable {
                      onSelectField(index)
                      onJumpToOffset(field.offset)
                    }
                    .padding(4.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                      text = field.definition.name,
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurface,
                        fontSize = 9.sp
                      ),
                      maxLines = 1
                    )
                    Text(
                      text = "[0x%02X] %dB".format(field.offset, field.length),
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        color = if (isSelected) Color.Black.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Details card for selected field in diagram
            if (selectedFieldIndex in fields.indices) {
              val selField = fields[selectedFieldIndex]
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column {
                    Text(
                      text = selField.definition.name,
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = CyberCyan)
                    )
                    Text(
                      text = "Type: ${selField.definition.type.displayName} | Offset: 0x%04X (%d B)".format(selField.offset, selField.length),
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    )
                    Text(
                      text = "Value: ${selField.humanReadableValue}",
                      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, color = NeonEmerald)
                    )
                  }
                  FilledTonalButton(onClick = { onJumpToOffset(selField.offset) }) {
                    Text("Jump", fontSize = 11.sp)
                  }
                }
              }
            }
          }
        } else {
          // 2. HIERARCHICAL LAYOUT TREE
          LazyColumn(
            modifier = Modifier.height(240.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            item {
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "File Root (0x0000 .. 0x%04X) [${fields.size} Fields]".format(totalFileBytes),
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                )
              }
            }

            itemsIndexed(fields) { index, field ->
              val isSelected = index == selectedFieldIndex
              val typeColor = getFieldTypeColor(field.definition.type)

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(start = 16.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(if (isSelected) typeColor.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface)
                  .border(
                    width = 1.dp,
                    color = if (isSelected) typeColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(6.dp)
                  )
                  .clickable {
                    onSelectField(index)
                    onJumpToOffset(field.offset)
                  }
                  .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                  Box(
                    modifier = Modifier
                      .width(4.dp)
                      .height(24.dp)
                      .background(typeColor, RoundedCornerShape(2.dp))
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Column {
                    Text(
                      text = field.definition.name,
                      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                      maxLines = 1
                    )
                    Text(
                      text = "${field.definition.type.displayName.substringBefore(" ")} | 0x%04X (${field.length}B)".format(field.offset),
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    )
                  }
                }

                Text(
                  text = field.humanReadableValue,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = typeColor,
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

  // Add Field Dialog
  if (showAddFieldDialog) {
    AddFieldDefinitionDialog(
      onAdd = { newFieldDef ->
        onAddFieldDefinition(newFieldDef)
        showAddFieldDialog = false
      },
      onDismiss = { showAddFieldDialog = false }
    )
  }
}

@Composable
private fun AddFieldDefinitionDialog(
  onAdd: (StructFieldDefinition) -> Unit,
  onDismiss: () -> Unit,
) {
  var fieldName by remember { mutableStateOf("New_Field") }
  var fieldType by remember { mutableStateOf(StructFieldType.UINT32_LE) }
  var lengthText by remember { mutableStateOf("4") }
  var desc by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    title = { Text("Add Field to File Layout") },
    text = {
      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = fieldName,
          onValueChange = { fieldName = it },
          label = { Text("Field Name (e.g. Serial_Number, Engine_Temp)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        Text("Data Type:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          listOf(
            StructFieldType.UINT32_LE to "uint32",
            StructFieldType.FLOAT32_LE to "float32",
            StructFieldType.STRING_FIXED to "Fixed String",
            StructFieldType.UINT16_LE to "uint16",
            StructFieldType.UINT8 to "uint8",
            StructFieldType.TIMESTAMP_EPOCH_LE to "Timestamp",
            StructFieldType.BITFIELD_8 to "8-bit Flags"
          ).forEach { (t, label) ->
            FilterChip(
              selected = fieldType == t,
              onClick = {
                fieldType = t
                lengthText = t.defaultSize.toString()
              },
              label = { Text(label, fontSize = 10.sp) }
            )
          }
        }

        if (fieldType == StructFieldType.STRING_FIXED || fieldType == StructFieldType.HEX_BYTES) {
          OutlinedTextField(
            value = lengthText,
            onValueChange = { lengthText = it },
            label = { Text("Length (Bytes)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }

        OutlinedTextField(
          value = desc,
          onValueChange = { desc = it },
          label = { Text("Description (Optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(onClick = {
        val len = lengthText.toIntOrNull() ?: fieldType.defaultSize
        onAdd(StructFieldDefinition(fieldName, fieldType, len, desc))
      }) {
        Text("Add to Layout")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

private fun getFieldTypeColor(type: StructFieldType): Color {
  return when (type) {
    StructFieldType.STRING_FIXED, StructFieldType.STRING_NULL_TERM -> CyberCyan
    StructFieldType.UINT8, StructFieldType.UINT16_LE, StructFieldType.UINT16_BE,
    StructFieldType.UINT32_LE, StructFieldType.UINT32_BE,
    StructFieldType.INT8, StructFieldType.INT16_LE, StructFieldType.INT16_BE,
    StructFieldType.INT32_LE, StructFieldType.INT32_BE -> NeonEmerald
    StructFieldType.FLOAT32_LE, StructFieldType.FLOAT32_BE,
    StructFieldType.FLOAT64_LE -> NeonPurple
    StructFieldType.TIMESTAMP_EPOCH_LE -> NeonAmber
    StructFieldType.BITFIELD_8 -> NeonRose
    StructFieldType.HEX_BYTES -> Color(0xFF64748B)
  }
}
