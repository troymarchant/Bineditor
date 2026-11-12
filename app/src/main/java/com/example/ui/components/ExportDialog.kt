package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ExportFormat
import com.example.ui.theme.CyberCyan

@Composable
fun ExportDialog(
  onGetExportString: (ExportFormat) -> String,
  onCopyClipboard: (String) -> Unit,
  onShareFile: () -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedFormat by remember { mutableStateOf(ExportFormat.C_ARRAY) }
  val previewText = remember(selectedFormat) { onGetExportString(selectedFormat) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("export_dialog"),
    title = {
      Text("Export Binary Data")
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Format selection chips
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
          ExportFormat.values().forEach { format ->
            FilterChip(
              selected = selectedFormat == format,
              onClick = { selectedFormat = format },
              label = { Text(format.displayName.substringBefore(" "), fontSize = 11.sp) }
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Preview Box
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(8.dp)
            .horizontalScroll(rememberScrollState())
        ) {
          Text(
            text = previewText,
            style = MaterialTheme.typography.bodySmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              color = CyberCyan
            )
          )
        }
      }
    },
    confirmButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { onCopyClipboard(previewText) },
          modifier = Modifier.testTag("button_copy_export")
        ) {
          Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
          Text("Copy")
        }
        Button(
          onClick = onShareFile,
          modifier = Modifier.testTag("button_share_export")
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
          Text("Share .bin")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close")
      }
    }
  )
}
