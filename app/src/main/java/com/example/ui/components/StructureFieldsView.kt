package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.model.DetectedSignature
import com.example.model.ExtractedString
import com.example.model.ParsedStructField
import com.example.model.ParsedStructure
import com.example.model.StructFieldDefinition
import com.example.model.StructFieldType
import com.example.model.StructTemplate
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StructureFieldsView(
  activeStructure: ParsedStructure?,
  availableTemplates: List<StructTemplate>,
  activeTemplate: StructTemplate?,
  detectedSignatures: List<DetectedSignature>,
  extractedStrings: List<ExtractedString>,
  selectedFieldIndex: Int,
  onSelectField: (Int) -> Unit,
  onApplyTemplate: (StructTemplate, Int) -> Unit,
  onUpdateFieldValue: (ParsedStructField, String) -> Unit,
  onJumpToOffset: (Int) -> Unit,
  onAddCustomTemplate: (String, String, List<StructFieldDefinition>) -> Unit,
  modifier: Modifier = Modifier,
  onJumpToRange: ((Int, Int) -> Unit)? = null,
) {
  var showTemplateDropdown by remember { mutableStateOf(false) }
  var fieldToEdit by remember { mutableStateOf<ParsedStructField?>(null) }
  var showCustomStructDialog by remember { mutableStateOf(false) }
  var activeSection by remember { mutableIntStateOf(0) } // 0: Structure Fields, 1: Extracted Strings
  var stringsFilter by remember { mutableStateOf("") }

  Surface(
    modifier = modifier.testTag("structure_fields_view"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      // Header: Title & Template selector
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Default.Layers,
              contentDescription = null,
              tint = NeonEmerald,
              modifier = Modifier.padding(end = 6.dp)
            )
            Text(
              text = "STRUCTURED INTERPRETER",
              style = MaterialTheme.typography.labelSmall.copy(
                color = NeonEmerald,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
              )
            )
          }
          Text(
            text = activeStructure?.templateName ?: "No Structure Applied",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1
          )
        }

        Box {
          FilledTonalButton(
            onClick = { showTemplateDropdown = true },
            modifier = Modifier.testTag("button_select_template")
          ) {
            Text("Template", fontSize = 12.sp)
          }

          DropdownMenu(
            expanded = showTemplateDropdown,
            onDismissRequest = { showTemplateDropdown = false }
          ) {
            Text(
              text = "Built-in Templates",
              style = MaterialTheme.typography.labelSmall.copy(
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
              ),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
            availableTemplates.forEach { template ->
              DropdownMenuItem(
                text = {
                  Column {
                    Text(template.name, fontWeight = FontWeight.SemiBold)
                    Text(
                      template.description,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      fontSize = 10.sp
                    )
                  }
                },
                leadingIcon = {
                  if (template.id == activeTemplate?.id) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = NeonEmerald)
                  } else {
                    Icon(Icons.Default.Code, contentDescription = null)
                  }
                },
                onClick = {
                  onApplyTemplate(template, 0)
                  showTemplateDropdown = false
                }
              )
            }
            DropdownMenuItem(
              text = { Text("+ Create Custom Structure...") },
              leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
              onClick = {
                showTemplateDropdown = false
                showCustomStructDialog = true
              }
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Auto-detection Banner (if signature recognized!)
      if (detectedSignatures.isNotEmpty()) {
        Card(
          colors = CardDefaults.cardColors(containerColor = NeonPurple.copy(alpha = 0.15f)),
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonPurple)
              Spacer(modifier = Modifier.width(6.dp))
              Column {
                Text(
                  text = "Auto-detected: ${detectedSignatures.first().name}",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = NeonPurple,
                    fontWeight = FontWeight.Bold
                  )
                )
                Text(
                  text = "Signature found at offset 0x%04X".format(detectedSignatures.first().matchedOffset),
                  style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp)
                )
              }
            }

            detectedSignatures.first().associatedTemplate?.let { tmpl ->
              TextButton(
                onClick = { onApplyTemplate(tmpl, detectedSignatures.first().matchedOffset) },
                modifier = Modifier.testTag("apply_detected_template_button")
              ) {
                Text("Apply", color = NeonPurple, fontWeight = FontWeight.Bold, fontSize = 11.sp)
              }
            }
          }
        }
      }

      // Sub-tabs: Structured Fields vs Extracted Strings
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        FilterChip(
          selected = activeSection == 0,
          onClick = { activeSection = 0 },
          label = { Text("Fields (${activeStructure?.fields?.size ?: 0})", fontSize = 11.sp) },
          leadingIcon = { Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.height(14.dp)) },
          modifier = Modifier.testTag("tab_structure_fields")
        )
        FilterChip(
          selected = activeSection == 1,
          onClick = { activeSection = 1 },
          label = { Text("Strings (${extractedStrings.size})", fontSize = 11.sp) },
          leadingIcon = { Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.height(14.dp)) },
          modifier = Modifier.testTag("tab_extracted_strings")
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Main List
      if (activeSection == 0) {
        if (activeStructure == null || activeStructure.fields.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxWidth().height(260.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "No binary structure applied.\nSelect a template above to interpret fields.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.height(300.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            itemsIndexed(activeStructure.fields) { index, field ->
              val isSelected = index == selectedFieldIndex
              StructFieldItem(
                field = field,
                isSelected = isSelected,
                onClick = { onSelectField(index) },
                onEditClick = { fieldToEdit = field }
              )
            }
          }
        }
      } else {
        val visibleStrings = remember(extractedStrings, stringsFilter) {
          val q = stringsFilter.trim()
          if (q.isEmpty()) extractedStrings
          else extractedStrings.filter { it.text.contains(q, ignoreCase = true) }
        }
        OutlinedTextField(
          value = stringsFilter,
          onValueChange = { stringsFilter = it },
          label = { Text("Filter extracted strings", fontSize = 11.sp) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).testTag("strings_filter_input")
        )
        // Extracted strings list
        if (visibleStrings.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxWidth().height(220.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = if (extractedStrings.isEmpty()) "No ASCII strings found in binary data." else "No extracted strings match \"$stringsFilter\".",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.height(250.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            itemsIndexed(visibleStrings) { _, strItem ->
              ExtractedStringRow(
                item = strItem,
                onClick = {
                  onJumpToRange?.invoke(strItem.offset, strItem.length) ?: onJumpToOffset(strItem.offset)
                }
              )
            }
          }
        }
      }
    }
  }

  // Edit Field Dialog
  fieldToEdit?.let { field ->
    EditFieldDialog(
      field = field,
      onSave = { newVal ->
        onUpdateFieldValue(field, newVal)
        fieldToEdit = null
      },
      onDismiss = { fieldToEdit = null }
    )
  }

  // Custom Structure Dialog
  if (showCustomStructDialog) {
    CreateCustomStructDialog(
      onCreate = { name, desc, fields ->
        onAddCustomTemplate(name, desc, fields)
        showCustomStructDialog = false
      },
      onDismiss = { showCustomStructDialog = false }
    )
  }
}

@Composable
private fun StructFieldItem(
  field: ParsedStructField,
  isSelected: Boolean,
  onClick: () -> Unit,
  onEditClick: () -> Unit,
) {
  val borderColor = if (isSelected) NeonEmerald else MaterialTheme.colorScheme.outline
  val bgColor = if (isSelected) NeonEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface

  ElevatedCard(
    shape = RoundedCornerShape(8.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = bgColor),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, borderColor, RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        // Field name & type badge
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = field.definition.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1
          )
          Spacer(modifier = Modifier.width(6.dp))
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(horizontal = 4.dp, vertical = 1.dp)
          ) {
            Text(
              text = field.definition.type.displayName.substringBefore(" "),
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.primary,
                fontFamily = FontFamily.Monospace
              )
            )
          }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Human-readable interpreted value
        Text(
          text = field.humanReadableValue,
          style = MaterialTheme.typography.bodyMedium.copy(
            color = if (isSelected) NeonEmerald else CyberCyan,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp
          ),
          maxLines = 2
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Offset & raw hex
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "[0x%04X..0x%04X] (%d B)".format(field.offset, field.offset + field.length - 1, field.length),
            style = MaterialTheme.typography.labelSmall.copy(
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp
            )
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Hex: ${field.rawHex}",
            style = MaterialTheme.typography.labelSmall.copy(
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp
            ),
            maxLines = 1
          )
        }
      }

      IconButton(
        onClick = onEditClick,
        modifier = Modifier.padding(start = 4.dp)
      ) {
        Icon(Icons.Default.Edit, contentDescription = "Edit Field Value", tint = MaterialTheme.colorScheme.primary)
      }
    }
  }
}

@Composable
private fun ExtractedStringRow(
  item: ExtractedString,
  onClick: () -> Unit,
) {
  ElevatedCard(
    shape = RoundedCornerShape(8.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("extracted_string_row_${item.offset}")
      .clickable(onClick = onClick)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "\"${item.text}\"",
          style = MaterialTheme.typography.bodyMedium.copy(
            color = CyberCyan,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace
          ),
          maxLines = 2
        )
        Text(
          text = "Offset: 0x%04X (%d) | Length: %d chars".format(item.offset, item.offset, item.length),
          style = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
          )
        )
      }
      Icon(Icons.Default.Code, contentDescription = "Jump", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun EditFieldDialog(
  field: ParsedStructField,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var inputValue by remember {
    mutableStateOf(field.humanReadableValue.removeSurrounding("\"").substringBefore(" ("))
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    title = {
      Text("Edit ${field.definition.name}")
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Type: ${field.definition.type.displayName}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary
        )
        Text(
          text = "Offset: 0x%04X (%d bytes)".format(field.offset, field.length),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = inputValue,
          onValueChange = { inputValue = it },
          label = { Text("Interpreted Value") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_field_value_input"),
          textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Updates the raw binary bytes automatically upon save.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 11.sp
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(inputValue) },
        modifier = Modifier.testTag("button_confirm_edit_field")
      ) {
        Text("Save & Update Binary")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    }
  )
}

@Composable
private fun CreateCustomStructDialog(
  onCreate: (name: String, description: String, fields: List<StructFieldDefinition>) -> Unit,
  onDismiss: () -> Unit,
) {
  var structName by remember { mutableStateOf("Custom_Packet") }
  var structDesc by remember { mutableStateOf("User defined binary structure") }
  val fields = remember {
    androidx.compose.runtime.mutableStateListOf(
      StructFieldDefinition("Magic_Header", StructFieldType.STRING_FIXED, 4, "Signature ID"),
      StructFieldDefinition("Device_ID", StructFieldType.UINT16_LE, 2, "16-bit node ID"),
      StructFieldDefinition("Telemetry_Value", StructFieldType.FLOAT32_LE, 4, "Calibrated reading"),
      StructFieldDefinition("Status_Flags", StructFieldType.BITFIELD_8, 1, "Status bitmask"),
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    title = {
      Text("Create Custom Structure")
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = structName,
          onValueChange = { structName = it },
          label = { Text("Structure Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = structDesc,
          onValueChange = { structDesc = it },
          label = { Text("Description") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "Fields in this structure:",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))

        fields.forEachIndexed { i, f ->
          Text(
            text = "${i + 1}. ${f.name} : ${f.type.displayName.substringBefore(" ")}",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            fontSize = 11.sp
          )
        }
      }
    },
    confirmButton = {
      Button(onClick = { onCreate(structName, structDesc, fields.toList()) }) {
        Text("Create & Apply")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    }
  )
}
