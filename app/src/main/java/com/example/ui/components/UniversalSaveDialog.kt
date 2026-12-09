package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BinaryStats
import com.example.model.ExportResult
import com.example.model.SaveFormat
import com.example.model.UniversalExporter
import com.example.model.XdfProfile
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple

/**
 * Universal Save Dialog supporting saving in any format:
 * .bin, .hpt, .hex, .xdf, .s19, .c, .csv, .json, .txt, .base64.
 */
@Composable
fun UniversalSaveDialog(
  currentFileName: String,
  currentData: ByteArray,
  activeProfile: XdfProfile?,
  stats: BinaryStats?,
  onTriggerSaveAsFilePicker: (String, SaveFormat) -> Unit,
  onCopyClipboard: (String) -> Unit,
  onShareFile: () -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedFormat by remember { mutableStateOf(SaveFormat.RAW_BIN) }
  var exportResult by remember(selectedFormat, currentData) {
    mutableStateOf(UniversalExporter.export(selectedFormat, currentFileName, currentData, activeProfile, stats))
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .fillMaxHeight(0.9f)
        .padding(16.dp)
        .testTag("dialog_universal_save")
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp)
      ) {
        // Header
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
              Icon(Icons.Default.Save, contentDescription = null, tint = CyberCyan)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Save in Any Format",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "Select output format for flashing, tuning, or source code",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
            }
          }

          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close")
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Format Selector Chips
        Text(
          text = "CHOOSE OUTPUT FORMAT (${SaveFormat.values().size} AVAILABLE)",
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            color = CyberCyan,
            letterSpacing = 1.sp
          )
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          SaveFormat.values().forEach { fmt ->
            val isSel = fmt == selectedFormat
            FilterChip(
              selected = isSel,
              onClick = { selectedFormat = fmt },
              label = {
                Text(
                  text = ".${fmt.extension.uppercase()} - ${fmt.displayName.substringBefore(" (")}",
                  fontSize = 11.sp,
                  fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = when (fmt) {
                  SaveFormat.RAW_BIN -> CyberCyan.copy(alpha = 0.25f)
                  SaveFormat.HP_TUNERS -> NeonAmber.copy(alpha = 0.25f)
                  SaveFormat.TUNERPRO_XDF -> NeonPurple.copy(alpha = 0.25f)
                  else -> NeonEmerald.copy(alpha = 0.25f)
                }
              )
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Selected Format Information Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = exportResult.suggestedFileName,
                style = MaterialTheme.typography.titleSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold,
                  color = CyberCyan
                )
              )
              Text(
                text = "${exportResult.byteData.size} bytes",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = selectedFormat.description,
              fontSize = 11.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Preview Box
        Text(
          text = "FILE CONTENT PREVIEW",
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            color = NeonEmerald,
            letterSpacing = 1.sp
          )
        )

        Spacer(modifier = Modifier.height(4.dp))

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.6f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
            .padding(10.dp)
            .verticalScroll(rememberScrollState())
        ) {
          Text(
            text = exportResult.textPreview,
            style = MaterialTheme.typography.bodySmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp,
              color = Color.LightGray
            )
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Bottom Action Buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { onCopyClipboard(exportResult.textPreview) },
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.height(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Copy Text", fontSize = 11.sp)
            }

            Button(
              onClick = onShareFile,
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.height(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Share File", fontSize = 11.sp)
            }
          }

          Button(
            onClick = {
              onTriggerSaveAsFilePicker(exportResult.suggestedFileName, selectedFormat)
              onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
            modifier = Modifier.testTag("button_confirm_save_as")
          ) {
            Icon(Icons.Default.FileDownload, contentDescription = null, tint = Color.Black, modifier = Modifier.height(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save As ${selectedFormat.extension.uppercase()}", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }
      }
    }
  }
}
