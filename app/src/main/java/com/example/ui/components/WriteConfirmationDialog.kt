package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.model.BinaryIntegrityReport
import com.example.model.ChecksumManager
import com.example.model.ConnectedHardwareDevice
import com.example.model.EcuFamily
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import java.util.Locale

/**
 * Dedicated pre-flash Write Confirmation gate powered by ChecksumManager.
 * Computes global CRC32, MD5, and controller-specific ECU checksum block integrity
 * before allowing binary flash transmission to an adapter or ECU.
 */
@Composable
fun WriteConfirmationDialog(
  targetDevice: ConnectedHardwareDevice,
  binaryData: ByteArray,
  startAddress: Int,
  ecuFamily: EcuFamily,
  onAutoFixChecksums: () -> Unit,
  onConfirmFlash: () -> Unit,
  onDismiss: () -> Unit,
) {
  val report: BinaryIntegrityReport = remember(binaryData, ecuFamily) {
    ChecksumManager.shared.verifyBinary(binaryData, ecuFamily)
  }
  var userAcknowledged by remember(report.allValid) { mutableStateOf(report.allValid) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("write_confirmation_dialog"),
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
          imageVector = if (report.allValid) Icons.Default.VerifiedUser else Icons.Default.Warning,
          contentDescription = null,
          tint = if (report.allValid) NeonEmerald else NeonAmber
        )
        Column {
          Text(
            text = "Confirm ECM Flash Write",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
          )
          Text(
            text = "${targetDevice.name} @ 0x%06X (${binaryData.size} B)".format(Locale.US, startAddress),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              color = CyberCyan
            )
          )
        }
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Global Checksum Hashes Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          border = BorderStroke(1.dp, if (report.allValid) NeonEmerald.copy(alpha = 0.55f) else NeonRose.copy(alpha = 0.65f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "ECM BINARY INTEGRITY REPORT",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = CyberCyan)
              )
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (report.allValid) NeonEmerald.copy(alpha = 0.2f) else NeonRose.copy(alpha = 0.22f))
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              ) {
                Text(
                  text = if (report.allValid) "ALL BLOCKS VALID" else "${report.mismatchedBlockCount} MISMATCH",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.sp,
                    color = if (report.allValid) NeonEmerald else NeonRose
                  )
                )
              }
            }
            Text(
              text = "Controller: ${report.ecuFamily.label}",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp)
            )
            Text(
              text = "CRC32: 0x${report.crc32Hex}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = CyberCyan)
            )
            Text(
              text = "MD5:   ${report.md5Hex}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            )
          }
        }

        if (report.ecuEvaluations.isNotEmpty()) {
          Text(
            text = "ECM CHECKSUM BLOCKS (${report.verifiedBlockCount}/${report.ecuEvaluations.size} VERIFIED)",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = NeonAmber)
          )
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 140.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            items(report.ecuEvaluations) { eval ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(6.dp))
                  .background(MaterialTheme.colorScheme.surface)
                  .border(1.dp, if (eval.isMatch) NeonEmerald.copy(alpha = 0.35f) else NeonRose.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                  .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = eval.rule.name,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    maxLines = 1
                  )
                  Text(
                    text = "Calc ${eval.calculatedHex} vs Stored ${eval.storedHex}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  )
                }
                Icon(
                  imageVector = if (eval.isMatch) Icons.Default.CheckCircle else Icons.Default.Warning,
                  contentDescription = if (eval.isMatch) "Valid" else "Mismatch",
                  tint = if (eval.isMatch) NeonEmerald else NeonRose,
                  modifier = Modifier.height(16.dp)
                )
              }
            }
          }
        }

        if (!report.allValid) {
          FilledTonalButton(
            onClick = onAutoFixChecksums,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonAmber.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_write_confirm_autofix")
          ) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = NeonAmber)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Auto-Fix ECM Checksums First", color = NeonAmber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Checkbox(
            checked = userAcknowledged,
            onCheckedChange = { userAcknowledged = it },
            modifier = Modifier.testTag("checkbox_confirm_binary_integrity")
          )
          Text(
            text = "I verified target CRC32/MD5 integrity, battery voltage, and adapter power before writing the ECM.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp)
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirmFlash,
        enabled = userAcknowledged && binaryData.isNotEmpty(),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (report.allValid) NeonEmerald else NeonAmber
        ),
        modifier = Modifier.heightIn(min = 48.dp).testTag("button_confirm_flash_write")
      ) {
        Text(
          text = "Verify & Write ECM",
          color = Color.Black,
          fontWeight = FontWeight.Bold,
          fontSize = 12.sp
        )
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp).testTag("button_cancel_flash_confirm")
      ) {
        Text("Cancel")
      }
    }
  )
}
