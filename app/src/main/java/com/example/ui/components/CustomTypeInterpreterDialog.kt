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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.model.StructFieldType
import com.example.model.StructureDetector
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonEmerald

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomTypeInterpreterDialog(
  currentOffset: Int,
  totalBytes: Int,
  data: ByteArray,
  onSelectOffset: (Int) -> Unit,
  onUpdateByteSequence: (offset: Int, bytes: ByteArray) -> Unit,
  onDismiss: () -> Unit,
) {
  var offsetText by remember { mutableStateOf("0x%04X".format(currentOffset)) }
  var selectedType by remember { mutableStateOf(StructFieldType.FLOAT32_LE) }
  var customLengthText by remember { mutableStateOf("8") }

  var isEditingValue by remember { mutableStateOf(false) }
  var newValueText by remember { mutableStateOf("") }

  // Parse offset
  val parsedOffset = remember(offsetText) {
    val clean = offsetText.trim()
    if (clean.startsWith("0x", ignoreCase = true)) {
      clean.substring(2).toIntOrNull(16) ?: 0
    } else {
      clean.toIntOrNull() ?: 0
    }.coerceIn(0, maxOf(0, totalBytes - 1))
  }

  val customLen = customLengthText.toIntOrNull()?.coerceIn(1, 256) ?: selectedType.defaultSize

  // Calculate field length and extract raw bytes
  val fieldLength = when (selectedType) {
    StructFieldType.STRING_NULL_TERM -> {
      var len = 0
      while (parsedOffset + len < data.size && data[parsedOffset + len] != 0.toByte()) {
        len++
      }
      if (parsedOffset + len < data.size) len + 1 else len
    }
    StructFieldType.STRING_FIXED, StructFieldType.HEX_BYTES -> customLen
    else -> selectedType.defaultSize
  }

  val actualLen = minOf(fieldLength, maxOf(0, data.size - parsedOffset))
  val rawBytes = remember(parsedOffset, actualLen, data) {
    if (actualLen > 0 && parsedOffset + actualLen <= data.size) {
      val slice = ByteArray(actualLen)
      System.arraycopy(data, parsedOffset, slice, 0, actualLen)
      slice
    } else ByteArray(0)
  }

  val interpretedValue = remember(rawBytes, selectedType) {
    StructureDetector.formatHumanValue(rawBytes, selectedType)
  }

  val rawHex = remember(rawBytes) {
    rawBytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("custom_type_interpreter_dialog"),
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Pin, contentDescription = null, tint = CyberCyan)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Interpret Data Type at Offset")
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Offset Input
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          OutlinedTextField(
            value = offsetText,
            onValueChange = { offsetText = it },
            label = { Text("Offset (Hex or Dec)") },
            placeholder = { Text("0x0010 or 16") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("custom_interpreter_offset_input"),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
          )
          FilledTonalButton(
            onClick = { offsetText = "0x%04X".format(currentOffset) },
            modifier = Modifier.height(48.dp)
          ) {
            Text("Current", fontSize = 11.sp)
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Data Type Selection
        Text(
          text = "Select Data Type:",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          listOf(
            StructFieldType.FLOAT32_LE to "Float32 (LE)",
            StructFieldType.FLOAT32_BE to "Float32 (BE)",
            StructFieldType.UINT32_LE to "uint32 (LE)",
            StructFieldType.INT32_LE to "int32 (LE)",
            StructFieldType.UINT16_LE to "uint16 (LE)",
            StructFieldType.INT16_LE to "int16 (LE)",
            StructFieldType.UINT8 to "uint8",
            StructFieldType.INT8 to "int8",
            StructFieldType.STRING_NULL_TERM to "Null-Term String",
            StructFieldType.STRING_FIXED to "Fixed String",
            StructFieldType.TIMESTAMP_EPOCH_LE to "Timestamp",
            StructFieldType.FLOAT64_LE to "Double64",
            StructFieldType.BITFIELD_8 to "8-bit Flags",
            StructFieldType.HEX_BYTES to "Raw Hex"
          ).forEach { (type, label) ->
            FilterChip(
              selected = selectedType == type,
              onClick = { selectedType = type },
              label = { Text(label, fontSize = 10.sp) },
              modifier = Modifier.height(28.dp)
            )
          }
        }

        if (selectedType == StructFieldType.STRING_FIXED || selectedType == StructFieldType.HEX_BYTES) {
          Spacer(modifier = Modifier.height(6.dp))
          OutlinedTextField(
            value = customLengthText,
            onValueChange = { customLengthText = it },
            label = { Text("Length in Bytes") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Live Result Card
        ElevatedCard(
          shape = RoundedCornerShape(8.dp),
          colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = "Interpreted Value",
                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
              Text(
                text = "Range: [0x%04X..0x%04X] (%d B)".format(parsedOffset, parsedOffset + actualLen - 1, actualLen),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp)
              )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = interpretedValue,
              style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = CyberCyan
              )
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Raw Hex: $rawHex",
              style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            )
          }
        }

        // Edit Value section
        if (isEditingValue) {
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedTextField(
            value = newValueText,
            onValueChange = { newValueText = it },
            label = { Text("New ${selectedType.displayName.substringBefore(" ")} Value") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_interpreter_new_val_input"),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
          )

          Spacer(modifier = Modifier.height(6.dp))
          Button(
            onClick = {
              val encoded = StructureDetector.encodeValue(selectedType, customLen, newValueText)
              if (encoded != null) {
                onUpdateByteSequence(parsedOffset, encoded)
                isEditingValue = false
              }
            },
            modifier = Modifier.fillMaxWidth()
          ) {
            Text("Write New Value into Binary")
          }
        } else {
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            OutlinedButton(
              onClick = {
                newValueText = interpretedValue.removeSurrounding("\"").substringBefore(" (")
                isEditingValue = true
              },
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
              Text("Edit Value", fontSize = 11.sp)
            }
            FilledTonalButton(
              onClick = {
                onSelectOffset(parsedOffset)
                onDismiss()
              },
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
              Text("Jump to Hex", fontSize = 11.sp)
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close")
      }
    }
  )
}
