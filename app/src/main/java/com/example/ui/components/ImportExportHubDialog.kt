package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.model.ExportFormat
import com.example.model.IntelHexHelper
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple

enum class AdvancedExportType(val title: String, val ext: String) {
  C_ARRAY("C/C++ Source Array", "c"),
  INTEL_HEX("Intel HEX (.hex)", "hex"),
  HEX_DUMP("Formatted Hex Dump", "txt"),
  CSV_MATRIX("CSV Spreadsheet Matrix", "csv"),
  BASE64("Base64 String", "txt"),
  ASSEMBLY("Assembly .byte Block", "asm")
}

@Composable
fun ImportExportHubDialog(
  currentFileName: String,
  currentData: ByteArray,
  onLaunchOpenFilePicker: () -> Unit,
  onLaunchSaveAsPicker: (defaultName: String) -> Unit,
  onImportRawBytes: (ByteArray, String) -> Unit,
  onOpenHptConvert: () -> Unit,
  onOpenDevices: () -> Unit,
  onCopyClipboard: (String) -> Unit,
  onShareFile: () -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) } // 0: Import, 1: Export
  var exportType by remember { mutableStateOf(AdvancedExportType.C_ARRAY) }

  // Paste / Text import text field
  var pastedText by remember { mutableStateOf("") }
  var pasteImportError by remember { mutableStateOf<String?>(null) }

  val previewText = remember(exportType, currentData) {
    when (exportType) {
      AdvancedExportType.C_ARRAY -> {
        val name = currentFileName.substringBeforeLast(".").replace(Regex("[^a-zA-Z0-9_]"), "_")
        val sb = StringBuilder()
        sb.append("// Exported from HexBin Editor (${currentData.size} bytes)\n")
        sb.append("const uint8_t ${name}_data[${currentData.size}] = {\n  ")
        for (i in currentData.indices) {
          sb.append("0x%02X".format(currentData[i].toInt() and 0xFF))
          if (i != currentData.size - 1) {
            sb.append(", ")
            if ((i + 1) % 12 == 0) sb.append("\n  ")
          }
        }
        sb.append("\n};\n")
        sb.toString()
      }
      AdvancedExportType.INTEL_HEX -> IntelHexHelper.toIntelHex(currentData)
      AdvancedExportType.CSV_MATRIX -> IntelHexHelper.toCsvMatrix(currentData)
      AdvancedExportType.HEX_DUMP -> {
        val sb = StringBuilder()
        for (i in currentData.indices step 16) {
          sb.append("%08X:  ".format(i))
          for (j in 0 until 16) {
            if (i + j < currentData.size) {
              sb.append("%02X ".format(currentData[i + j].toInt() and 0xFF))
            } else sb.append("   ")
            if (j == 7) sb.append(" ")
          }
          sb.append(" |")
          for (j in 0 until 16) {
            if (i + j < currentData.size) {
              val u = currentData[i + j].toInt() and 0xFF
              sb.append(if (u in 32..126) u.toChar() else '.')
            }
          }
          sb.append("|\n")
        }
        sb.toString()
      }
      AdvancedExportType.BASE64 -> android.util.Base64.encodeToString(currentData, android.util.Base64.DEFAULT)
      AdvancedExportType.ASSEMBLY -> {
        val sb = StringBuilder()
        sb.append("; Exported (${currentData.size} bytes)\n")
        for (i in currentData.indices step 8) {
          sb.append("  .byte ")
          val row = (0 until 8).mapNotNull { if (i + it < currentData.size) "0x%02X".format(currentData[i + it].toInt() and 0xFF) else null }
          sb.append(row.joinToString(", ")).append("\n")
        }
        sb.toString()
      }
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("import_export_hub_dialog"),
    title = {
      TabRow(
        selectedTabIndex = selectedTab,
        containerColor = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
      ) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.FileDownload, contentDescription = null, tint = NeonEmerald, modifier = Modifier.height(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("IMPORT")
            }
          }
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.FileUpload, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("EXPORT")
            }
          }
        )
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        if (selectedTab == 0) {
          // IMPORT PANE
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Choose an import source:",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // SAF Document Picker
            ElevatedCard(
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth().clickable {
                onDismiss()
                onLaunchOpenFilePicker()
              }
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.Description, contentDescription = null, tint = CyberCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text("Open File (.bin, .hpt, .rom, .hex)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                  Text("Storage Access Framework (Downloads, SD, Google Drive)", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }

            // USB / Bluetooth Hardware Dump
            ElevatedCard(
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth().clickable {
                onDismiss()
                onOpenDevices()
              }
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.Usb, contentDescription = null, tint = NeonAmber)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text("Read from USB / Bluetooth Device", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                  Text("FlashScan, AutoCal, ELM327 OBD, or USB Serial controller", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Paste Hex or Intel HEX or Base64
            Text(
              text = "Or paste raw Hex string, Intel HEX (:10...), or Base64:",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
              value = pastedText,
              onValueChange = {
                pastedText = it
                pasteImportError = null
              },
              placeholder = { Text("Paste '48 65 6C 6C 6F' or Intel HEX :1000... or Base64") },
              modifier = Modifier.fillMaxWidth().height(100.dp),
              textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            )

            pasteImportError?.let { err ->
              Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            }

            FilledTonalButton(
              onClick = {
                val trimmed = pastedText.trim()
                if (trimmed.isEmpty()) return@FilledTonalButton

                // 1. Check if Intel HEX
                if (trimmed.startsWith(":")) {
                  val parsed = IntelHexHelper.fromIntelHex(trimmed)
                  if (parsed != null && parsed.isNotEmpty()) {
                    onImportRawBytes(parsed, "Imported_IntelHex.bin")
                    onDismiss()
                    return@FilledTonalButton
                  }
                }

                // 2. Check if clean raw hex
                val cleanHex = trimmed.replace(" ", "").replace(",", "").replace("0x", "")
                if (cleanHex.length >= 2 && cleanHex.length % 2 == 0 && cleanHex.all { it in "0123456789abcdefABCDEF" }) {
                  val bytes = ByteArray(cleanHex.length / 2)
                  for (i in bytes.indices) {
                    bytes[i] = cleanHex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                  }
                  onImportRawBytes(bytes, "Imported_HexStream.bin")
                  onDismiss()
                  return@FilledTonalButton
                }

                // 3. Check Base64
                try {
                  val b64 = android.util.Base64.decode(trimmed, android.util.Base64.DEFAULT)
                  if (b64.isNotEmpty()) {
                    onImportRawBytes(b64, "Imported_Base64.bin")
                    onDismiss()
                    return@FilledTonalButton
                  }
                } catch (_: Exception) {}

                pasteImportError = "Could not decode text as Intel HEX, Hex stream, or Base64."
              },
              modifier = Modifier.fillMaxWidth()
            ) {
              Text("Import from Pasted Text")
            }
          }
        } else {
          // EXPORT PANE
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Quick Save / Convert Actions
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              FilledTonalButton(
                onClick = {
                  onDismiss()
                  onLaunchSaveAsPicker(currentFileName)
                },
                modifier = Modifier.weight(1f)
              ) {
                Text("Save As .BIN", fontSize = 11.sp)
              }
              FilledTonalButton(
                onClick = {
                  onDismiss()
                  onOpenHptConvert()
                },
                modifier = Modifier.weight(1f)
              ) {
                Text("Package .HPT", fontSize = 11.sp)
              }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Export format chips
            Text("Select Code / Data Export Format:", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              AdvancedExportType.values().forEach { exp ->
                FilterChip(
                  selected = exportType == exp,
                  onClick = { exportType = exp },
                  label = { Text(exp.title.substringBefore(" "), fontSize = 10.sp) }
                )
              }
            }

            // Preview
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(8.dp)
                .horizontalScroll(rememberScrollState())
            ) {
              Text(
                text = previewText,
                style = MaterialTheme.typography.bodySmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontSize = 9.sp,
                  color = CyberCyan
                )
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = { onCopyClipboard(previewText) },
                modifier = Modifier.weight(1f)
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
                Text("Copy Code", fontSize = 11.sp)
              }
              Button(
                onClick = { onShareFile() },
                modifier = Modifier.weight(1f)
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
                Text("Share .bin", fontSize = 11.sp)
              }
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
