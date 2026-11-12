package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FillRangeDialog(
  currentOffset: Int,
  totalBytes: Int,
  onFill: (start: Int, end: Int, value: Byte) -> Unit,
  onDismiss: () -> Unit,
) {
  var startText by remember { mutableStateOf(currentOffset.toString()) }
  var endText by remember { mutableStateOf(minOf(currentOffset + 15, maxOf(0, totalBytes - 1)).toString()) }
  var valueHexText by remember { mutableStateOf("00") }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("fill_range_dialog"),
    title = {
      Text("Fill Byte Range")
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Total document size: $totalBytes bytes",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          OutlinedTextField(
            value = startText,
            onValueChange = { startText = it },
            label = { Text("Start Offset") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("fill_start_input"),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
          )
          OutlinedTextField(
            value = endText,
            onValueChange = { endText = it },
            label = { Text("End Offset") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("fill_end_input"),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = valueHexText,
          onValueChange = { if (it.length <= 2) valueHexText = it.uppercase() },
          label = { Text("Fill Byte Hex (00 - FF)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("fill_hex_input"),
          textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Quick presets
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          FilterChip(
            selected = valueHexText == "00",
            onClick = { valueHexText = "00" },
            label = { Text("0x00", fontSize = 11.sp) }
          )
          FilterChip(
            selected = valueHexText == "FF",
            onClick = { valueHexText = "FF" },
            label = { Text("0xFF", fontSize = 11.sp) }
          )
          FilterChip(
            selected = valueHexText == "AA",
            onClick = { valueHexText = "AA" },
            label = { Text("0xAA", fontSize = 11.sp) }
          )
          FilterChip(
            selected = valueHexText == "55",
            onClick = { valueHexText = "55" },
            label = { Text("0x55", fontSize = 11.sp) }
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val start = startText.toIntOrNull() ?: currentOffset
          val end = endText.toIntOrNull() ?: currentOffset
          val byteVal = (valueHexText.toIntOrNull(16) ?: 0).toByte()
          onFill(start, end, byteVal)
        },
        modifier = Modifier.testTag("button_confirm_fill")
      ) {
        Text("Apply Fill")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    }
  )
}
