package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChecksumEvaluation
import com.example.model.ChecksumRule
import com.example.model.EcuFamily
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import java.util.Locale

/**
 * Multi-block WinOLS ECU Checksum Suite Dialog supporting:
 * Bosch EDC15, EDC16, ME7, MED9/MED17, GM LS1/E38/E67, Siemens/Continental, and Delphi ECUs.
 */
@Composable
fun EcuChecksumSuiteDialog(
  selectedFamily: EcuFamily,
  evaluations: List<ChecksumEvaluation>,
  onSelectFamily: (EcuFamily) -> Unit,
  onFixAll: (List<ChecksumRule>) -> Unit,
  onFixSingle: (ChecksumRule) -> Unit,
  onJumpToOffset: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val mismatchRules = evaluations.filter { !it.isMatch }.map { it.rule }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column {
        Text(
          text = "WinOLS ECU Checksum Suite",
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Bold,
            color = CyberCyan
          )
        )
        Text(
          text = "Multi-block CRC32, 16-bit Sum & Two's Complement Verification",
          style = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp
          )
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 460.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "Target ECU Family Module",
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            color = NeonAmber
          )
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          EcuFamily.entries.forEach { family ->
            FilterChip(
              selected = selectedFamily == family,
              onClick = { onSelectFamily(family) },
              label = { Text(family.shortLabel, fontSize = 11.sp) },
              modifier = Modifier.testTag("ecu_family_chip_${family.name.lowercase(Locale.US)}")
            )
          }
        }

        if (evaluations.isEmpty()) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "Binary too small (<32 bytes) for multi-block ECU checksum evaluation.",
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(12.dp)
            )
          }
        } else {
          val okCount = evaluations.count { it.isMatch }
          val statusColor = if (mismatchRules.isEmpty()) NeonEmerald else NeonRose
          Surface(
            color = statusColor.copy(alpha = 0.14f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                  imageVector = if (mismatchRules.isEmpty()) Icons.Default.CheckCircle else Icons.Default.Warning,
                  contentDescription = null,
                  tint = statusColor
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = "${selectedFamily.label} — $okCount / ${evaluations.size} Checksums Valid",
                    style = MaterialTheme.typography.bodySmall.copy(
                      fontWeight = FontWeight.Bold,
                      color = statusColor
                    )
                  )
                  Text(
                    text = if (mismatchRules.isEmpty()) "All active ECU blocks match stored signatures."
                    else "${mismatchRules.size} block(s) out of sync — repair before flashing.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                  )
                }
              }
            }
          }

          evaluations.forEach { eval ->
            val cardBorder = if (eval.isMatch) NeonEmerald.copy(alpha = 0.35f) else NeonRose.copy(alpha = 0.55f)
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, cardBorder, RoundedCornerShape(8.dp))
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = eval.rule.name,
                  style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                  ),
                  modifier = Modifier.weight(1f)
                )
                Surface(
                  color = if (eval.isMatch) NeonEmerald.copy(alpha = 0.2f) else NeonRose.copy(alpha = 0.2f),
                  shape = RoundedCornerShape(4.dp)
                ) {
                  Text(
                    text = if (eval.isMatch) "VERIFIED OK" else "MISMATCH",
                    color = if (eval.isMatch) NeonEmerald else NeonRose,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
              }

              Text(
                text = "Algo: ${eval.rule.algorithm.displayName}  •  Range: 0x%04X..0x%04X  •  Target: 0x%04X".format(
                  Locale.US,
                  eval.rule.rangeStart,
                  eval.rule.rangeEnd,
                  eval.rule.targetOffset
                ),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontSize = 10.sp,
                  color = CyberCyan
                )
              )
              Text(
                text = "Stored: [${eval.storedHex}]   Calc: [${eval.calculatedHex}]",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontSize = 10.sp,
                  color = if (eval.isMatch) NeonEmerald else NeonAmber
                )
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedButton(
                  onClick = { onJumpToOffset(eval.rule.targetOffset) },
                  modifier = Modifier.heightIn(min = 38.dp)
                ) {
                  Text("Jump Target", fontSize = 11.sp)
                }
                if (!eval.isMatch) {
                  Button(
                    onClick = { onFixSingle(eval.rule) },
                    colors = ButtonDefaults.buttonColors(
                      containerColor = NeonRose,
                      contentColor = Color.White
                    ),
                    modifier = Modifier
                      .heightIn(min = 38.dp)
                      .testTag("fix_single_checksum_${eval.rule.id}")
                  ) {
                    Text("Fix Block", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (mismatchRules.isNotEmpty()) {
        Button(
          onClick = { onFixAll(mismatchRules) },
          colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("button_fix_all_ecu_checksums")
        ) {
          Icon(Icons.Default.Build, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Fix All (${mismatchRules.size})", fontWeight = FontWeight.Bold)
        }
      } else {
        TextButton(onClick = onDismiss) {
          Text("Done", color = CyberCyan)
        }
      }
    },
    dismissButton = {
      if (mismatchRules.isNotEmpty()) {
        TextButton(onClick = onDismiss) {
          Text("Close")
        }
      }
    }
  )
}
