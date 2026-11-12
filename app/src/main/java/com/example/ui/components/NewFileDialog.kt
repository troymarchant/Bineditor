package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.NewFileFillMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewFileDialog(
  onCreate: (name: String, size: Int, fillMode: NewFileFillMode, customText: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var fileName by remember { mutableStateOf("firmware.bin") }
  var selectedSize by remember { mutableIntStateOf(256) }
  var customSizeText by remember { mutableStateOf("256") }
  var isCustomSize by remember { mutableStateOf(false) }
  var fillMode by remember { mutableStateOf(NewFileFillMode.ZEROES) }
  var customTextContent by remember { mutableStateOf("Hello Binary World!") }

  val presetSizes = listOf(32, 64, 128, 256, 512, 1024, 4096)

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("new_file_dialog"),
    title = {
      Text("Create New .BIN File", style = MaterialTheme.typography.titleLarge)
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        // File Name
        OutlinedTextField(
          value = fileName,
          onValueChange = { fileName = it },
          label = { Text("File Name (.bin)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_file_name_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Preset sizes
        Text(
          text = "Initial Size (Bytes)",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          presetSizes.forEach { size ->
            val label = if (size >= 1024) "${size / 1024} KB" else "$size B"
            FilterChip(
              selected = !isCustomSize && selectedSize == size,
              onClick = {
                isCustomSize = false
                selectedSize = size
                customSizeText = size.toString()
              },
              label = { Text(label, fontSize = 11.sp) }
            )
          }
          FilterChip(
            selected = isCustomSize,
            onClick = { isCustomSize = true },
            label = { Text("Custom...", fontSize = 11.sp) }
          )
        }

        if (isCustomSize) {
          Spacer(modifier = Modifier.height(6.dp))
          OutlinedTextField(
            value = customSizeText,
            onValueChange = { str ->
              customSizeText = str
              str.toIntOrNull()?.let { selectedSize = it }
            },
            label = { Text("Custom Size (1 to 1,048,576 bytes)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_size_input"),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Fill pattern
        Text(
          text = "Fill Pattern",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          FilterChip(
            selected = fillMode == NewFileFillMode.ZEROES,
            onClick = { fillMode = NewFileFillMode.ZEROES },
            label = { Text("0x00 Null", fontSize = 11.sp) }
          )
          FilterChip(
            selected = fillMode == NewFileFillMode.ONES,
            onClick = { fillMode = NewFileFillMode.ONES },
            label = { Text("0xFF Ones", fontSize = 11.sp) }
          )
          FilterChip(
            selected = fillMode == NewFileFillMode.RANDOM,
            onClick = { fillMode = NewFileFillMode.RANDOM },
            label = { Text("Random Noise", fontSize = 11.sp) }
          )
          FilterChip(
            selected = fillMode == NewFileFillMode.TEXT_ASCII,
            onClick = { fillMode = NewFileFillMode.TEXT_ASCII },
            label = { Text("Text String", fontSize = 11.sp) }
          )
        }

        if (fillMode == NewFileFillMode.TEXT_ASCII) {
          Spacer(modifier = Modifier.height(6.dp))
          OutlinedTextField(
            value = customTextContent,
            onValueChange = { customTextContent = it },
            label = { Text("Initial Text Payload") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("initial_text_input")
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val size = if (isCustomSize) customSizeText.toIntOrNull() ?: 256 else selectedSize
          onCreate(fileName, size, fillMode, customTextContent)
        },
        modifier = Modifier.testTag("button_confirm_create_file")
      ) {
        Text("Create")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    }
  )
}
