package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.viewmodel.CalibrationSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SnapshotHistoryDialog(
  snapshots: List<CalibrationSnapshot>,
  onCreateSnapshot: (note: String) -> Unit,
  onRestoreSnapshot: (snapshotId: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var noteInput by remember { mutableStateOf("") }
  val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .heightIn(max = 680.dp)
        .padding(12.dp)
        .testTag("dialog_snapshot_history")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.History, contentDescription = null, tint = CyberCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "Calibration Snapshot History",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "${snapshots.size} saved revision(s) for atomic rollback",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close")
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = noteInput,
            onValueChange = { noteInput = it },
            label = { Text("Snapshot Note (e.g. Base Stage 1 Fuel)", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("input_snapshot_note")
          )
          Button(
            onClick = {
              onCreateSnapshot(noteInput)
              noteInput = ""
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_save_snapshot")
          ) {
            Icon(Icons.Default.AddCircle, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Save", fontWeight = FontWeight.Bold)
          }
        }

        LazyColumn(
          modifier = Modifier.fillMaxWidth().weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          items(snapshots, key = { it.id }) { snap ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(snap.note, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberCyan)
                  Text(
                    text = "${timeFormat.format(Date(snap.timestampMs))} • CRC32: 0x${snap.crc32Hex} • Δ ${snap.bytesChangedFromBaseline} B",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (snap.bytesChangedFromBaseline > 0) NeonAmber else NeonEmerald
                  )
                }
                Button(
                  onClick = { onRestoreSnapshot(snap.id) },
                  colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("btn_restore_${snap.id}")
                ) {
                  Icon(Icons.Default.Restore, contentDescription = null)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Restore", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
              }
            }
          }
        }
      }
    }
  }
}
