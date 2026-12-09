package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BatchFileResult
import com.example.model.BatchInputFile
import com.example.model.EcuFamily
import com.example.model.MacroBatchEngine
import com.example.model.MacroScript
import com.example.model.MacroStep
import com.example.model.SampleBinaries
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose

@Composable
fun BatchMacroDialog(
  currentFileName: String,
  currentData: ByteArray,
  isRecordingMacro: Boolean,
  activeRecordingName: String,
  recordedSteps: List<MacroStep>,
  savedMacroScripts: List<MacroScript>,
  pickedBatchFiles: List<BatchInputFile>,
  onPickMultipleBinFiles: () -> Unit,
  onAddExternalBatchFiles: (List<BatchInputFile>) -> Unit,
  onClearBatchFiles: () -> Unit,
  onStartMacroRecording: (String) -> Unit,
  onStopAndSaveMacroRecording: () -> Unit,
  onRunMacroOnCurrentFile: (MacroScript) -> Unit,
  onExportBatchZip: (fileName: String, zipBytes: ByteArray) -> Unit,
  onLoadResultIntoEditor: (BatchFileResult) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) } // 0: Multi-File Batch Processor, 1: Macro Recorder
  var selectedScriptId by remember(savedMacroScripts) {
    mutableStateOf(savedMacroScripts.firstOrNull()?.id)
  }
  var enforceChecksumFix by remember { mutableStateOf(true) }
  var ecuOverride by remember { mutableStateOf<EcuFamily?>(null) } // null = Auto-Detect
  var batchResults by remember { mutableStateOf<List<BatchFileResult>>(emptyList()) }
  var macroNameInput by remember { mutableStateOf(activeRecordingName) }

  val selectedScript = savedMacroScripts.find { it.id == selectedScriptId }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .heightIn(max = 760.dp)
        .padding(12.dp)
        .testTag("dialog_batch_macro")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = NeonEmerald)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "Batch Checksum Utility & Macro Recorder",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "Automate multi-file ECU checksum verify/repair & record repeatable tuning macros",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
            }
          }
          IconButton(onClick = onDismiss, modifier = Modifier.testTag("btn_close_batch_macro")) {
            Icon(Icons.Default.Close, contentDescription = "Close")
          }
        }

        TabRow(selectedTabIndex = selectedTab) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("Batch Processor (${pickedBatchFiles.size})", fontSize = 12.sp) },
            modifier = Modifier.testTag("tab_batch_processor")
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text(if (isRecordingMacro) "Macro (REC)" else "Macro Recorder (${savedMacroScripts.size})", fontSize = 12.sp) },
            modifier = Modifier.testTag("tab_macro_recorder")
          )
        }

        if (selectedTab == 0) {
          // Action Strip: Pick Multi-Files + Built-in Samples + Active File
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = onPickMultipleBinFiles,
              colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
              modifier = Modifier.heightIn(min = 48.dp).testTag("btn_batch_pick_files")
            ) {
              Icon(Icons.Default.FolderOpen, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Select Multiple .BIN", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            OutlinedButton(
              onClick = {
                val activeItem = if (currentData.isNotEmpty()) {
                  listOf(BatchInputFile("active_${System.currentTimeMillis()}", currentFileName.ifBlank { "active.bin" }, currentData.clone()))
                } else emptyList()
                val samples = SampleBinaries.list.map {
                  BatchInputFile("sample_${it.name}", it.name, it.data.clone())
                }
                onAddExternalBatchFiles(activeItem + samples)
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("btn_batch_add_samples")
            ) {
              Icon(Icons.Default.Add, contentDescription = null, tint = NeonAmber)
              Spacer(modifier = Modifier.width(4.dp))
              Text("Add Active + Samples", fontSize = 12.sp)
            }

            if (pickedBatchFiles.isNotEmpty()) {
              OutlinedButton(
                onClick = {
                  onClearBatchFiles()
                  batchResults = emptyList()
                },
                modifier = Modifier.heightIn(min = 48.dp)
              ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = NeonRose)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear", fontSize = 12.sp)
              }
            }
          }

          // Script & ECU Family Override Selector
          Text(
            text = "ECU Checksum Algorithm:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = CyberCyan
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            FilterChip(
              selected = ecuOverride == null,
              onClick = { ecuOverride = null },
              label = { Text("Auto-Detect per File", fontSize = 11.sp) }
            )
            EcuFamily.entries.forEach { family ->
              FilterChip(
                selected = ecuOverride == family,
                onClick = { ecuOverride = family },
                label = { Text(family.shortLabel, fontSize = 11.sp) }
              )
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            FilterChip(
              selected = selectedScript == null,
              onClick = { selectedScriptId = null },
              label = { Text("Checksum Only (No Macro)", fontSize = 11.sp) }
            )
            savedMacroScripts.forEach { script ->
              FilterChip(
                selected = selectedScriptId == script.id,
                onClick = { selectedScriptId = script.id },
                label = { Text(script.name, fontSize = 11.sp) }
              )
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { enforceChecksumFix = !enforceChecksumFix }
          ) {
            Checkbox(checked = enforceChecksumFix, onCheckedChange = { enforceChecksumFix = it })
            Text(
              text = "Automatically verify & repair invalid ECU checksums on all files",
              fontSize = 12.sp
            )
          }

          // Run + Export Buttons
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = {
                batchResults = MacroBatchEngine.runBatch(
                  files = pickedBatchFiles,
                  selectedScript = selectedScript,
                  enforceChecksumRepair = enforceChecksumFix,
                  ecuFamilyOverride = ecuOverride
                )
              },
              enabled = pickedBatchFiles.isNotEmpty(),
              colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_run_batch_verify_fix")
            ) {
              Icon(Icons.Default.PlayArrow, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Run Batch (${pickedBatchFiles.size})", fontWeight = FontWeight.Bold)
            }

            Button(
              onClick = {
                val zipBytes = MacroBatchEngine.buildBatchZipBytes(batchResults)
                onExportBatchZip("hexbin_batch_repaired.zip", zipBytes)
              },
              enabled = batchResults.isNotEmpty(),
              colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White),
              modifier = Modifier.heightIn(min = 48.dp).testTag("btn_export_batch_zip")
            ) {
              Icon(Icons.Default.Archive, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Export ZIP", fontWeight = FontWeight.Bold)
            }
          }

          // Queue / Results List
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (batchResults.isNotEmpty()) {
              items(batchResults, key = { "${it.fileName}_${it.afterCrc32}" }) { res ->
                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                  border = BorderStroke(1.dp, if (res.isCleanVerified) NeonEmerald.copy(alpha = 0.5f) else NeonRose),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                          imageVector = if (res.isCleanVerified) Icons.Default.CheckCircle else Icons.Default.Warning,
                          contentDescription = null,
                          tint = if (res.isCleanVerified) NeonEmerald else NeonRose
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(res.fileName, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                      }
                      TextButton(onClick = { onLoadResultIntoEditor(res) }) {
                        Text("Open", fontSize = 11.sp, color = CyberCyan)
                      }
                    }
                    Text(
                      text = "ECU: ${res.detectedEcu.label} • CRC32: ${res.beforeCrc32} → ${res.afterCrc32} • Changed: ${res.bytesChanged} B",
                      fontSize = 10.sp,
                      fontFamily = FontFamily.Monospace,
                      color = CyberCyan
                    )
                    Text(
                      text = res.statusMessage,
                      fontSize = 11.sp,
                      color = if (res.isCleanVerified) NeonEmerald else NeonRose
                    )
                  }
                }
              }
            } else if (pickedBatchFiles.isEmpty()) {
              item {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(18.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = "Select multiple .bin files from storage or load Built-in ECU Samples to batch verify & repair checksums.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            } else {
              items(pickedBatchFiles, key = { it.id }) { file ->
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text(file.fileName, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                  Text("${file.data.size} B • Queued", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = NeonAmber)
                }
              }
            }
          }
        } else {
          // Tab 1: Macro Recorder & Script Library
          OutlinedTextField(
            value = macroNameInput,
            onValueChange = { macroNameInput = it },
            label = { Text("Macro Script Name") },
            singleLine = true,
            enabled = !isRecordingMacro,
            modifier = Modifier.fillMaxWidth().testTag("input_macro_name")
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            if (!isRecordingMacro) {
              Button(
                onClick = { onStartMacroRecording(macroNameInput) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonRose, contentColor = Color.White),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_start_macro_recording")
              ) {
                Icon(Icons.Default.FiberManualRecord, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Start Recording Edits", fontWeight = FontWeight.Bold)
              }
            } else {
              Button(
                onClick = onStopAndSaveMacroRecording,
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_stop_save_macro")
              ) {
                Icon(Icons.Default.Stop, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Stop & Save (${recordedSteps.size} steps)", fontWeight = FontWeight.Bold)
              }
            }
          }

          if (isRecordingMacro) {
            Card(
              colors = CardDefaults.cardColors(containerColor = NeonRose.copy(alpha = 0.14f)),
              border = BorderStroke(1.dp, NeonRose),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Text("Recording Live Edits (${recordedSteps.size} steps captured):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NeonRose)
                recordedSteps.takeLast(5).forEach { st ->
                  Text("• ${st.label}", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
              }
            }
          }

          Text("Saved Macro Scripts:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberCyan)

          LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            items(savedMacroScripts, key = { it.id }) { script ->
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(script.name, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberCyan)
                      Text(script.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                      onClick = { onRunMacroOnCurrentFile(script) },
                      colors = ButtonDefaults.buttonColors(containerColor = NeonAmber, contentColor = Color.Black),
                      modifier = Modifier.heightIn(min = 48.dp).testTag("btn_run_macro_${script.id}")
                    ) {
                      Icon(Icons.Default.PlayArrow, contentDescription = null)
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Run Now", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
