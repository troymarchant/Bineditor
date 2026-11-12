package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.model.BinaryStats
import com.example.ui.theme.ByteAscii
import com.example.ui.theme.ByteHigh
import com.example.ui.theme.ByteNull
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose

@Composable
fun AnalyzerView(
  stats: BinaryStats?,
  onCopyHash: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (stats == null) return

  Surface(
    modifier = modifier.testTag("analyzer_view"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(Icons.Default.Analytics, contentDescription = null, tint = NeonAmber)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "BINARY METRICS & INTEGRITY",
          style = MaterialTheme.typography.labelSmall.copy(
            color = NeonAmber,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
          )
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Shannon Entropy Gauge
      ElevatedCard(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Shannon Entropy",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
              text = "%.3f / 8.000 bits/byte".format(stats.entropy),
              style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = when {
                  stats.entropy > 7.5 -> NeonRose // High entropy = Encrypted / Compressed
                  stats.entropy > 5.0 -> CyberCyan // Executable / Code / Data
                  else -> NeonEmerald // Plain Text / Sparse
                }
              )
            )
          }

          Spacer(modifier = Modifier.height(6.dp))
          LinearProgressIndicator(
            progress = { (stats.entropy / 8.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = when {
              stats.entropy > 7.5 -> NeonRose
              stats.entropy > 5.0 -> CyberCyan
              else -> NeonEmerald
            },
            trackColor = MaterialTheme.colorScheme.surfaceVariant
          )

          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = when {
              stats.entropy > 7.5 -> "High Randomness: likely encrypted, packed, or compressed binary payload"
              stats.entropy > 4.5 -> "Moderate Entropy: typical executable machine code or structured binary stream"
              else -> "Low Entropy: repetitive bytes, sparse padding (0x00), or plain ASCII text"
            },
            style = MaterialTheme.typography.bodySmall.copy(
              fontSize = 10.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Byte Composition Breakdown
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        ByteStatTile(
          label = "Null 0x00",
          count = stats.nullBytesCount,
          total = stats.totalBytes,
          color = ByteNull,
          modifier = Modifier.weight(1f)
        )
        ByteStatTile(
          label = "ASCII",
          count = stats.printableAsciiCount,
          total = stats.totalBytes,
          color = ByteAscii,
          modifier = Modifier.weight(1f)
        )
        ByteStatTile(
          label = "High 0x80+",
          count = stats.highBytesCount,
          total = stats.totalBytes,
          color = ByteHigh,
          modifier = Modifier.weight(1f)
        )
        ByteStatTile(
          label = "Control",
          count = stats.controlBytesCount,
          total = stats.totalBytes,
          color = NeonAmber,
          modifier = Modifier.weight(1f)
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Cryptographic Checksums
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        ChecksumRow(label = "CRC32", value = "0x" + stats.crc32Hex, onCopy = { onCopyHash(stats.crc32Hex) })
        ChecksumRow(label = "MD5", value = stats.md5Hex, onCopy = { onCopyHash(stats.md5Hex) })
        ChecksumRow(label = "SHA-256", value = stats.sha256Hex, onCopy = { onCopyHash(stats.sha256Hex) })
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 256-bin Frequency Histogram
      Text(
        text = "256-BYTE FREQUENCY HISTOGRAM",
        style = MaterialTheme.typography.labelSmall.copy(
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      )
      Spacer(modifier = Modifier.height(4.dp))
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(60.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(MaterialTheme.colorScheme.surface)
          .padding(4.dp)
      ) {
        val maxFreq = stats.frequencyMap.maxOrNull()?.coerceAtLeast(1) ?: 1
        Canvas(modifier = Modifier.fillMaxSize()) {
          val barWidth = size.width / 256f
          for (i in 0 until 256) {
            val h = (stats.frequencyMap[i].toFloat() / maxFreq) * size.height
            val color = when {
              i == 0 -> ByteNull
              i in 32..126 -> ByteAscii
              i >= 128 -> ByteHigh
              else -> NeonAmber
            }
            drawRect(
              color = color,
              topLeft = Offset(i * barWidth, size.height - h),
              size = Size(barWidth, h)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ByteStatTile(
  label: String,
  count: Int,
  total: Int,
  color: Color,
  modifier: Modifier = Modifier,
) {
  val pct = if (total > 0) (count * 100f / total) else 0f
  ElevatedCard(
    shape = RoundedCornerShape(6.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(6.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = color, fontWeight = FontWeight.Bold)
      )
      Text(
        text = "$count",
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
      )
      Text(
        text = "%.1f%%".format(pct),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      )
    }
  }
}

@Composable
private fun ChecksumRow(
  label: String,
  value: String,
  onCopy: () -> Unit,
) {
  ElevatedCard(
    shape = RoundedCornerShape(6.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp
          )
        )
        Text(
          text = value,
          style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
          ),
          maxLines = 1
        )
      }
      IconButton(onClick = onCopy) {
        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Hash", modifier = Modifier.height(16.dp))
      }
    }
  }
}
