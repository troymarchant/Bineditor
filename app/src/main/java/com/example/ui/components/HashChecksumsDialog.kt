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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BinaryStats
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonEmerald

/**
 * Quick-access Dialog displaying live cryptographic hash checksums (MD5, SHA-256, SHA-1, CRC32)
 * and interactive expected-hash verification for the currently loaded binary file.
 */
@Composable
fun HashChecksumsDialog(
  stats: BinaryStats?,
  fileName: String,
  baselineMd5Hex: String?,
  baselineSha256Hex: String?,
  onSnapshotBaseline: () -> Unit,
  onCopyText: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  if (stats == null) return

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .padding(vertical = 12.dp)
        .testTag("hash_checksums_dialog"),
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.5f))
    ) {
      Column(
        modifier = Modifier
          .padding(14.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = NeonEmerald)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "FILE HASH CHECKSUMS & INTEGRITY",
                style = MaterialTheme.typography.labelSmall.copy(
                  color = CyberCyan,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 1.sp
                )
              )
              Text(
                text = "$fileName • ${stats.totalBytes} bytes",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close Hash Checksums Dialog")
          }
        }

        HashIntegrityPanel(
          stats = stats,
          fileName = fileName,
          baselineMd5Hex = baselineMd5Hex,
          baselineSha256Hex = baselineSha256Hex,
          onSnapshotBaseline = onSnapshotBaseline,
          onCopyText = onCopyText,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text("Done", color = Color.Black, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
