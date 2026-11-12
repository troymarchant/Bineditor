package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.HptConverter
import com.example.model.HptMetadata
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald

enum class HptConvertDirection {
  HPT_TO_BIN,
  BIN_TO_HPT
}

@Composable
fun HptConvertDialog(
  currentFileName: String,
  currentData: ByteArray,
  onConvertHptToBin: () -> Unit,
  onConvertBinToHpt: (controller: String, osId: String, vin: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val isAlreadyHpt = remember { HptConverter.isHptFile(currentData) || currentFileName.endsWith(".hpt", ignoreCase = true) }
  var direction by remember {
    mutableStateOf(if (isAlreadyHpt) HptConvertDirection.HPT_TO_BIN else HptConvertDirection.BIN_TO_HPT)
  }

  var controllerType by remember { mutableStateOf("GM_GEN4_PCM") }
  var osId by remember { mutableStateOf("12617631") }
  var vin by remember { mutableStateOf("1G1YY22U765100000") }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("hpt_convert_dialog"),
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.SyncAlt, contentDescription = null, tint = NeonAmber)
        Spacer(modifier = Modifier.width(8.dp))
        Text(".HPT ↔ .BIN Converter")
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Two-way automotive calibration format converter between HP Tuners (.HPT) and raw binary (.BIN) images.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Direction Selector
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          FilterChip(
            selected = direction == HptConvertDirection.HPT_TO_BIN,
            onClick = { direction = HptConvertDirection.HPT_TO_BIN },
            label = { Text("Extract .BIN from .HPT", fontSize = 11.sp) },
            modifier = Modifier.weight(1f)
          )
          FilterChip(
            selected = direction == HptConvertDirection.BIN_TO_HPT,
            onClick = { direction = HptConvertDirection.BIN_TO_HPT },
            label = { Text("Package .BIN into .HPT", fontSize = 11.sp) },
            modifier = Modifier.weight(1f)
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (direction == HptConvertDirection.HPT_TO_BIN) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text(
                text = "HPT Extraction Mode",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = NeonEmerald)
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Source: $currentFileName (${currentData.size} bytes)",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Strips the 64-byte HPT calibration header/container and extracts the raw executable binary calibration table for WinOLS, TunerPro, or Hex editing.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
            }
          }
        } else {
          // BIN to HPT container settings
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "HPT Container Header Configuration",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = CyberCyan)
            )

            OutlinedTextField(
              value = controllerType,
              onValueChange = { controllerType = it },
              label = { Text("Controller Type (e.g. GM_E38_ECU)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            )

            OutlinedTextField(
              value = osId,
              onValueChange = { osId = it },
              label = { Text("Operating System ID") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            )

            OutlinedTextField(
              value = vin,
              onValueChange = { vin = it },
              label = { Text("Vehicle VIN (17 characters)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (direction == HptConvertDirection.HPT_TO_BIN) {
            onConvertHptToBin()
          } else {
            onConvertBinToHpt(controllerType, osId, vin)
          }
        },
        modifier = Modifier.testTag("confirm_convert_hpt_button")
      ) {
        Text(if (direction == HptConvertDirection.HPT_TO_BIN) "Convert to .BIN" else "Convert to .HPT")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    }
  )
}
