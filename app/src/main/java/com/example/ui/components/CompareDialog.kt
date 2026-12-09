package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BinaryDiffItem
import com.example.model.CompareManager
import com.example.model.ComparisonResult
import com.example.model.SampleBinaries
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose

@Composable
fun CompareDialog(
  currentFileName: String,
  currentData: ByteArray,
  onApplySingleDiff: (offset: Int, newByte: Byte) -> Unit,
  onApplyAllDiffs: (List<BinaryDiffItem>) -> Unit,
  onLaunchOpenFileToCompare: () -> Unit,
  onDismiss: () -> Unit,
) {
  var sampleIndex by remember { mutableStateOf(1.coerceAtMost(SampleBinaries.list.lastIndex)) }
  var comparedName by remember { mutableStateOf(SampleBinaries.list[sampleIndex].name) }
  var comparedData by remember { mutableStateOf(SampleBinaries.list[sampleIndex].data) }

  val comparisonResult = remember(currentData, comparedData, comparedName) {
    CompareManager.compare(currentData, comparedData, comparedName)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("compare_dialog"),
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Compare, contentDescription = null, tint = NeonAmber)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Binary File Compare & Diff")
        }
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Compare current binary against another .BIN file or reference baseline to inspect and merge differences.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Compare target bar
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Column {
              Text(
                text = "Comparing against:",
                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
              )
              Text(
                text = comparisonResult.comparedFileName,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = onLaunchOpenFileToCompare,
                modifier = Modifier.height(32.dp)
              ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
                Text("Open File...", fontSize = 10.sp)
              }
              FilledTonalButton(
                onClick = {
                  sampleIndex = (sampleIndex + 1) % SampleBinaries.list.size
                  val nextRef = SampleBinaries.list[sampleIndex]
                  comparedName = nextRef.name
                  comparedData = nextRef.data
                },
                modifier = Modifier.height(32.dp)
              ) {
                Text("Next Reference", fontSize = 10.sp)
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Summary Statistics
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Differences Found: ${comparisonResult.totalDifferences}",
            style = MaterialTheme.typography.bodyMedium.copy(
              fontWeight = FontWeight.Bold,
              color = if (comparisonResult.totalDifferences > 0) NeonAmber else NeonEmerald
            )
          )

          if (comparisonResult.totalDifferences > 0) {
            FilledTonalButton(
              onClick = { onApplyAllDiffs(comparisonResult.diffs) },
              modifier = Modifier.height(28.dp).testTag("button_copy_all_diffs")
            ) {
              Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.height(12.dp).padding(end = 4.dp))
              Text("Copy All to Active", fontSize = 10.sp)
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Diff List
        if (comparisonResult.diffs.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxWidth().height(160.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Files are identical! No differences found.",
              style = MaterialTheme.typography.bodySmall,
              color = NeonEmerald
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().height(180.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            items(comparisonResult.diffs.take(100)) { diff ->
              DiffRow(
                diff = diff,
                onCopyByte = { onApplySingleDiff(diff.offset, diff.comparedByte) }
              )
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

@Composable
private fun DiffRow(
  diff: BinaryDiffItem,
  onCopyByte: () -> Unit,
) {
  val u1 = diff.originalByte.toInt() and 0xFF
  val u2 = diff.comparedByte.toInt() and 0xFF

  ElevatedCard(
    shape = RoundedCornerShape(6.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = "0x%04X:".format(diff.offset),
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "0x%02X".format(u1),
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, color = NeonRose)
        )
        Text(
          text = " → ",
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
        )
        Text(
          text = "0x%02X".format(u2),
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, color = NeonEmerald)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "(Δ %+d)".format(diff.delta),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = if (diff.delta > 0) NeonEmerald else NeonRose
          )
        )
      }

      FilledTonalButton(
        onClick = onCopyByte,
        modifier = Modifier.height(24.dp)
      ) {
        Text("Copy", fontSize = 9.sp)
      }
    }
  }
}
