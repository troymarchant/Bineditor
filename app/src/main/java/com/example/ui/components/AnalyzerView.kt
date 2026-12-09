package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BinaryStats
import com.example.model.ChecksumHelper
import com.example.ui.theme.ByteAscii
import com.example.ui.theme.ByteHigh
import com.example.ui.theme.ByteNull
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import java.util.Locale

@Composable
fun AnalyzerView(
  stats: BinaryStats?,
  fileName: String = "active.bin",
  baselineMd5Hex: String? = null,
  baselineSha256Hex: String? = null,
  onSnapshotBaseline: (() -> Unit)? = null,
  onCopyHash: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (stats == null) return

  Surface(
    modifier = modifier.testTag("analyzer_view"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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

      // Cryptographic Checksums & Integrity Verifier
      HashIntegrityPanel(
        stats = stats,
        fileName = fileName,
        baselineMd5Hex = baselineMd5Hex,
        baselineSha256Hex = baselineSha256Hex,
        onSnapshotBaseline = onSnapshotBaseline,
        onCopyText = onCopyHash,
      )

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
fun HashIntegrityPanel(
  stats: BinaryStats,
  fileName: String,
  baselineMd5Hex: String?,
  baselineSha256Hex: String?,
  onSnapshotBaseline: (() -> Unit)?,
  onCopyText: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var uppercaseHex by remember { mutableStateOf(false) }
  var expectedHashInput by remember { mutableStateOf("") }

  fun fmtHash(hex: String): String {
    return if (uppercaseHex) hex.uppercase(Locale.US) else hex.lowercase(Locale.US)
  }

  val isBaselineIntact = baselineSha256Hex.isNullOrBlank() ||
      baselineSha256Hex.equals(stats.sha256Hex, ignoreCase = true)

  val verification = remember(stats, expectedHashInput) {
    ChecksumHelper.verifyHash(stats, expectedHashInput)
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Baseline Integrity Banner
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(
          if (isBaselineIntact) NeonEmerald.copy(alpha = 0.14f) else NeonAmber.copy(alpha = 0.16f)
        )
        .border(
          1.dp,
          if (isBaselineIntact) NeonEmerald.copy(alpha = 0.5f) else NeonAmber.copy(alpha = 0.6f),
          RoundedCornerShape(8.dp)
        )
        .padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Icon(
          imageVector = if (isBaselineIntact) Icons.Default.VerifiedUser else Icons.Default.ErrorOutline,
          contentDescription = null,
          tint = if (isBaselineIntact) NeonEmerald else NeonAmber
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
          Text(
            text = if (isBaselineIntact) "DATA INTEGRITY: BASELINE INTACT" else "DATA MODIFIED SINCE LOAD",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              color = if (isBaselineIntact) NeonEmerald else NeonAmber
            )
          )
          Text(
            text = if (isBaselineIntact) {
              "$fileName (${stats.totalBytes} B) matches original SHA-256 fingerprint"
            } else {
              "Loaded MD5: ${(baselineMd5Hex ?: "").take(12)}… | SHA-256 changed"
            },
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      if (!isBaselineIntact && onSnapshotBaseline != null) {
        TextButton(
          onClick = onSnapshotBaseline,
          modifier = Modifier.testTag("btn_snapshot_baseline")
        ) {
          Icon(Icons.Default.Refresh, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Lock Baseline", fontSize = 10.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
        }
      }
    }

    // Format Controls Row (lowercase/UPPERCASE + Copy Integrity Report)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      FilterChip(
        selected = uppercaseHex,
        onClick = { uppercaseHex = !uppercaseHex },
        label = { Text(if (uppercaseHex) "HEX: UPPERCASE" else "hex: lowercase", fontSize = 10.sp) },
        modifier = Modifier.height(30.dp).testTag("chip_hash_case_toggle")
      )

      TextButton(
        onClick = {
          val report = ChecksumHelper.formatIntegrityReport(fileName, stats, baselineSha256Hex)
          onCopyText(report)
        },
        modifier = Modifier.testTag("btn_copy_integrity_report")
      ) {
        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Full Integrity Report", tint = CyberCyan, modifier = Modifier.height(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Copy Integrity Report", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
      }
    }

    // Full Non-Truncated Hash Rows (MD5, SHA-256, SHA-1, CRC32)
    ChecksumRow(
      label = "MD5 (128-bit)",
      value = fmtHash(stats.md5Hex),
      accentColor = CyberCyan,
      testTag = "hash_row_md5",
      onCopy = { onCopyText(fmtHash(stats.md5Hex)) }
    )
    ChecksumRow(
      label = "SHA-256 (256-bit)",
      value = fmtHash(stats.sha256Hex),
      accentColor = NeonEmerald,
      testTag = "hash_row_sha256",
      onCopy = { onCopyText(fmtHash(stats.sha256Hex)) }
    )
    if (stats.sha1Hex.isNotBlank()) {
      ChecksumRow(
        label = "SHA-1 (160-bit)",
        value = fmtHash(stats.sha1Hex),
        accentColor = NeonAmber,
        testTag = "hash_row_sha1",
        onCopy = { onCopyText(fmtHash(stats.sha1Hex)) }
      )
    }
    ChecksumRow(
      label = "CRC32 (32-bit)",
      value = "0x" + fmtHash(stats.crc32Hex),
      accentColor = MaterialTheme.colorScheme.primary,
      testTag = "hash_row_crc32",
      onCopy = { onCopyText(fmtHash(stats.crc32Hex)) }
    )

    // Interactive Hash Integrity Verifier
    ElevatedCard(
      shape = RoundedCornerShape(8.dp),
      colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "VERIFY INTEGRITY AGAINST EXPECTED HASH",
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            color = CyberCyan,
            fontSize = 10.sp
          )
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          OutlinedTextField(
            value = expectedHashInput,
            onValueChange = { expectedHashInput = it },
            label = { Text("Paste MD5, SHA-256, SHA-1, or CRC32", fontSize = 11.sp) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.weight(1f).testTag("input_verify_hash")
          )
          IconButton(
            onClick = {
              val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              val clipText = cm.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
              if (clipText.isNotBlank()) {
                expectedHashInput = clipText.trim()
              }
            },
            modifier = Modifier.testTag("btn_paste_verify_hash")
          ) {
            Icon(Icons.Default.ContentPaste, contentDescription = "Paste Expected Hash", tint = CyberCyan)
          }
        }

        if (!verification.isEmptyInput) {
          val badgeColor = when {
            !verification.isValidHexFormat -> NeonAmber
            verification.matches -> NeonEmerald
            else -> NeonRose
          }
          val badgeText = when {
            !verification.isValidHexFormat ->
              "Enter a valid 8 (CRC32), 32 (MD5), 40 (SHA-1), or 64 (SHA-256) hex digest."
            verification.matches ->
              "${verification.matchedAlgorithm?.label} VERIFIED — Loaded file matches expected checksum."
            else ->
              "${verification.matchedAlgorithm?.label} MISMATCH — Computed ${verification.matchedAlgorithm?.label} differs!"
          }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(6.dp))
              .background(badgeColor.copy(alpha = 0.16f))
              .border(1.dp, badgeColor.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
              .padding(horizontal = 8.dp, vertical = 6.dp)
              .testTag("hash_verification_result"),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = if (verification.matches) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
              contentDescription = null,
              tint = badgeColor,
              modifier = Modifier.height(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = badgeText,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = badgeColor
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
  accentColor: Color,
  testTag: String,
  onCopy: () -> Unit,
) {
  ElevatedCard(
    shape = RoundedCornerShape(6.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth().testTag(testTag)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(
            color = accentColor,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
          )
        )
        Spacer(modifier = Modifier.height(2.dp))
        SelectionContainer {
          Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp,
              lineHeight = 15.sp
            )
          )
        }
      }
      IconButton(onClick = onCopy) {
        Icon(Icons.Default.ContentCopy, contentDescription = "Copy $label Hash", modifier = Modifier.height(18.dp))
      }
    }
  }
}
