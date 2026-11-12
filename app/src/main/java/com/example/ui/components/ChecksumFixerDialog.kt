package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.model.ChecksumAlgorithm
import com.example.model.ChecksumEvaluation
import com.example.model.ChecksumFixer
import com.example.model.ChecksumRule
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose

@Composable
fun ChecksumFixerDialog(
  data: ByteArray,
  onApplyFixedBytes: (ByteArray, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val rules = remember {
    val detected = ChecksumFixer.autoDetectRules(data)
    mutableStateListOf<ChecksumRule>().apply { addAll(detected) }
  }

  var showAddRuleDialog by remember { mutableStateOf(false) }

  val evaluations = remember(data, rules.size) {
    rules.map { ChecksumFixer.evaluate(data, it) }
  }

  val invalidCount = evaluations.count { !it.isMatch }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("checksum_fixer_dialog"),
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = if (invalidCount > 0) NeonRose else NeonEmerald)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Automatic Checksum Fixer")
        }
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Recalculates and repairs embedded checksums (CRC32, Sum32, Sum16) to prevent ECU DTC errors (e.g. P0601) or bootloader rejections.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Status Summary Card
        Card(
          colors = CardDefaults.cardColors(
            containerColor = if (invalidCount > 0) NeonRose.copy(alpha = 0.15f) else NeonEmerald.copy(alpha = 0.15f)
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                if (invalidCount > 0) Icons.Default.Warning else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = if (invalidCount > 0) NeonRose else NeonEmerald
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(
                  text = if (invalidCount > 0) "$invalidCount Checksum(s) Corrupt!" else "All Checksums Valid & Verified",
                  style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (invalidCount > 0) NeonRose else NeonEmerald
                  )
                )
                Text(
                  text = "${evaluations.size} checksum block(s) evaluated",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                )
              }
            }

            if (invalidCount > 0) {
              Button(
                onClick = {
                  var updated = data
                  for (eval in evaluations) {
                    if (!eval.isMatch) {
                      updated = ChecksumFixer.fixChecksum(updated, eval.rule)
                    }
                  }
                  onApplyFixedBytes(updated, "Fixed $invalidCount invalid checksum(s) automatically")
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                modifier = Modifier.testTag("button_fix_all_checksums")
              ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
                Text("Fix All", fontSize = 11.sp, color = Color.Black)
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Checksum Rules List
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(200.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          items(evaluations) { eval ->
            ChecksumEvaluationCard(
              eval = eval,
              onFix = {
                val fixed = ChecksumFixer.fixChecksum(data, eval.rule)
                onApplyFixedBytes(fixed, "Repaired '${eval.rule.name}' at 0x%04X".format(eval.rule.targetOffset))
              }
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        FilledTonalButton(
          onClick = { showAddRuleDialog = true },
          modifier = Modifier.fillMaxWidth().height(32.dp)
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
          Text("Define Custom Checksum Rule", fontSize = 11.sp)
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

  if (showAddRuleDialog) {
    AddChecksumRuleDialog(
      totalBytes = data.size,
      onAddRule = { newRule ->
        rules.add(newRule)
        showAddRuleDialog = false
      },
      onDismiss = { showAddRuleDialog = false }
    )
  }
}

@Composable
private fun ChecksumEvaluationCard(
  eval: ChecksumEvaluation,
  onFix: () -> Unit,
) {
  val borderColor = if (eval.isMatch) NeonEmerald else NeonRose
  val bgColor = if (eval.isMatch) NeonEmerald.copy(alpha = 0.08f) else NeonRose.copy(alpha = 0.08f)

  ElevatedCard(
    shape = RoundedCornerShape(8.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = bgColor),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, borderColor, RoundedCornerShape(8.dp))
  ) {
    Column(modifier = Modifier.padding(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = eval.rule.name,
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
          maxLines = 1
        )
        Text(
          text = if (eval.isMatch) "VALID" else "CORRUPT",
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            color = if (eval.isMatch) NeonEmerald else NeonRose,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp
          )
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "Stored:   ${eval.storedHex}",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              color = if (eval.isMatch) NeonEmerald else NeonRose
            )
          )
          Text(
            text = "Expected: ${eval.calculatedHex}",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              color = CyberCyan
            )
          )
          Text(
            text = "Range: [0x%04X..0x%04X] → Target: 0x%04X".format(eval.rule.rangeStart, eval.rule.rangeEnd, eval.rule.targetOffset),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 8.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          )
        }

        if (!eval.isMatch) {
          FilledTonalButton(
            onClick = onFix,
            modifier = Modifier.height(28.dp)
          ) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.height(12.dp).padding(end = 2.dp))
            Text("Fix", fontSize = 10.sp)
          }
        }
      }
    }
  }
}

@Composable
private fun AddChecksumRuleDialog(
  totalBytes: Int,
  onAddRule: (ChecksumRule) -> Unit,
  onDismiss: () -> Unit,
) {
  var ruleName by remember { mutableStateOf("Custom_Module_CRC") }
  var algorithm by remember { mutableStateOf(ChecksumAlgorithm.CRC32_LE) }
  var startText by remember { mutableStateOf("0") }
  var endText by remember { mutableStateOf((totalBytes - 5).coerceAtLeast(0).toString()) }
  var targetText by remember { mutableStateOf((totalBytes - 4).coerceAtLeast(0).toString()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    title = { Text("Define Checksum Rule") },
    text = {
      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = ruleName,
          onValueChange = { ruleName = it },
          label = { Text("Rule Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        Text("Algorithm:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          ChecksumAlgorithm.values().forEach { alg ->
            FilterChip(
              selected = algorithm == alg,
              onClick = { algorithm = alg },
              label = { Text(alg.displayName.substringBefore(" "), fontSize = 10.sp) }
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = startText,
            onValueChange = { startText = it },
            label = { Text("Start Offset") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = endText,
            onValueChange = { endText = it },
            label = { Text("End Offset") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }

        OutlinedTextField(
          value = targetText,
          onValueChange = { targetText = it },
          label = { Text("Target Offset to Write Checksum") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(onClick = {
        val s = startText.toIntOrNull() ?: 0
        val e = endText.toIntOrNull() ?: totalBytes - 1
        val t = targetText.toIntOrNull() ?: totalBytes - 4
        onAddRule(
          ChecksumRule(
            id = "custom_${System.currentTimeMillis()}",
            name = ruleName,
            algorithm = algorithm,
            rangeStart = s,
            rangeEnd = e,
            targetOffset = t
          )
        )
      }) {
        Text("Save Rule")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}
