package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Usb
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * ECM & Binary Read/Write I/O Center:
 * - Tab 0: Read / Write ECM over USB OTG or Bluetooth SPP + Storage .BIN I/O
 * - Tab 1: Read Memory Block Range (Peek Hex & ASCII) & Extract .bin
 * - Tab 2: Write Hex Bytes / ASCII Text / External .BIN Slice at any Offset
 */
@Composable
fun ReadWriteDialog(
  fileName: String,
  data: ByteArray,
  selectedOffset: Int,
  isModified: Boolean,
  onWriteBytesAtOffset: (startOffset: Int, bytes: ByteArray, expandIfNeeded: Boolean) -> Unit,
  onInjectFileAtOffset: (targetOffset: Int) -> Unit,
  onExportRangeToBin: (startOffset: Int, endOffsetInclusive: Int, fileName: String) -> Unit,
  onOpenFullFile: () -> Unit,
  onSaveFullFile: () -> Unit,
  onOpenHardwareDevices: () -> Unit,
  onOpenEcmRead: () -> Unit = onOpenHardwareDevices,
  onOpenEcmWrite: () -> Unit = onOpenHardwareDevices,
  onJumpToOffset: (Int) -> Unit,
  onCopyText: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var activeTab by remember { mutableIntStateOf(0) } // 0: Read/Write ECM, 1: Read Block, 2: Write Memory
  var startOffsetHex by remember { mutableStateOf("0x%04X".format(Locale.US, selectedOffset)) }
  var byteCountInput by remember { mutableStateOf("64") }

  var writeOffsetHex by remember { mutableStateOf("0x%04X".format(Locale.US, selectedOffset)) }
  var writePayloadInput by remember { mutableStateOf("DE AD BE EF") }
  var writeAsAscii by remember { mutableStateOf(false) }
  var expandIfNeeded by remember { mutableStateOf(false) }

  fun parseOffset(raw: String): Int {
    val clean = raw.trim().lowercase(Locale.US)
    return if (clean.startsWith("0x")) {
      clean.removePrefix("0x").toIntOrNull(16) ?: 0
    } else {
      clean.toIntOrNull(16) ?: clean.toIntOrNull() ?: 0
    }.coerceAtLeast(0)
  }

  fun parseHexBytes(raw: String): ByteArray? {
    val clean = raw.replace("0x", "", ignoreCase = true)
      .replace(",", "")
      .replace(" ", "")
      .trim()
    if (clean.isEmpty() || clean.length % 2 != 0) return null
    return try {
      ByteArray(clean.length / 2) { i ->
        clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
      }
    } catch (_: Exception) {
      null
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .widthIn(max = 600.dp)
        .padding(16.dp)
        .testTag("dialog_read_write")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Memory, contentDescription = null, tint = CyberCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "ECM Read & Write Center",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "$fileName (${data.size} B)" + if (isModified) " • Unsaved Changes" else "",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  color = CyberCyan
                )
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Icon(Icons.Default.Close, contentDescription = "Close")
          }
        }

        TabRow(
          selectedTabIndex = activeTab,
          containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
          Tab(
            selected = activeTab == 0,
            onClick = { activeTab = 0 },
            text = { Text("Read / Write ECM", fontSize = 11.sp) },
            icon = { Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.height(16.dp)) },
            modifier = Modifier.testTag("tab_rw_hardware")
          )
          Tab(
            selected = activeTab == 1,
            onClick = { activeTab = 1 },
            text = { Text("Read Block", fontSize = 11.sp) },
            icon = { Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.height(16.dp)) },
            modifier = Modifier.testTag("tab_rw_read")
          )
          Tab(
            selected = activeTab == 2,
            onClick = { activeTab = 2 },
            text = { Text("Write Memory", fontSize = 11.sp) },
            icon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.height(16.dp)) },
            modifier = Modifier.testTag("tab_rw_write")
          )
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          when (activeTab) {
            0 -> {
              // HARDWARE ECM FLASH READ / WRITE & STORAGE FILE I/O
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = androidx.compose.foundation.BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Direct ECM Flash Read & Write (USB OTG / BT)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NeonEmerald
                  )
                  Text(
                    text = "Connect OBDX Pro VT, VXDIAG VCX Nano, or Bluetooth SPP to read full ECM flash dumps (LS1 P01 512KB, P59 1MB, E38/E67 2MB, Bosch) or write verified calibrations.",
                    style = MaterialTheme.typography.bodySmall
                  )

                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                      onClick = {
                        onOpenEcmRead()
                        onDismiss()
                      },
                      colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("button_rw_read_ecm")
                    ) {
                      Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.height(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Read ECM", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Button(
                      onClick = {
                        onOpenEcmWrite()
                        onDismiss()
                      },
                      colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("button_rw_write_ecm")
                    ) {
                      Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.height(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Write ECM", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                  }

                  OutlinedButton(
                    onClick = {
                      onOpenHardwareDevices()
                      onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("button_rw_open_devices")
                  ) {
                    Icon(Icons.Default.Usb, contentDescription = null, tint = NeonPurple)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Configure ECM Hardware & Protocol...", color = NeonPurple, fontWeight = FontWeight.Bold)
                  }
                }
              }

              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Storage .BIN File Read & Write (SAF)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = CyberCyan
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                      onClick = {
                        onOpenFullFile()
                        onDismiss()
                      },
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                      Icon(Icons.Default.FileOpen, contentDescription = null)
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Read File...", fontSize = 11.sp)
                    }
                    Button(
                      onClick = {
                        onSaveFullFile()
                        onDismiss()
                      },
                      colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                      Icon(Icons.Default.Save, contentDescription = null)
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Write File", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }

            1 -> {
              // READ ADDRESS RANGE
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                  value = startOffsetHex,
                  onValueChange = { startOffsetHex = it },
                  label = { Text("Start Addr (Hex)") },
                  singleLine = true,
                  modifier = Modifier.weight(1f).testTag("rw_read_start_input")
                )
                OutlinedTextField(
                  value = byteCountInput,
                  onValueChange = { byteCountInput = it },
                  label = { Text("Length (Bytes)") },
                  singleLine = true,
                  modifier = Modifier.weight(1f).testTag("rw_read_len_input")
                )
              }

              val parsedStart = parseOffset(startOffsetHex).coerceIn(0, maxOf(0, data.size - 1))
              val parsedLen = (byteCountInput.trim().toIntOrNull() ?: 64).coerceIn(1, maxOf(1, data.size - parsedStart))
              val parsedEnd = (parsedStart + parsedLen - 1).coerceIn(parsedStart, maxOf(0, data.size - 1))
              val slice = if (data.isNotEmpty()) data.copyOfRange(parsedStart, parsedEnd + 1) else ByteArray(0)

              val hexString = remember(slice) {
                slice.joinToString(" ") { "%02X".format(Locale.US, it.toInt() and 0xFF) }
              }
              val asciiString = remember(slice) {
                buildString(slice.size) {
                  for (b in slice) {
                    val u = b.toInt() and 0xFF
                    append(if (u in 32..126) u.toChar() else '.')
                  }
                }
              }

              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = "Read 0x%04X .. 0x%04X (${slice.size} bytes)".format(Locale.US, parsedStart, parsedEnd),
                    style = MaterialTheme.typography.labelMedium.copy(
                      fontFamily = FontFamily.Monospace,
                      fontWeight = FontWeight.Bold,
                      color = CyberCyan
                    )
                  )
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(6.dp))
                      .background(Color(0xFF060A13))
                      .border(1.dp, CyberCyan.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                      .padding(8.dp)
                  ) {
                    Text(
                      text = hexString.ifBlank { "(Empty)" },
                      style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = Color(0xFFE2E8F0)
                      )
                    )
                  }
                  Text(
                    text = "ASCII: $asciiString",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontFamily = FontFamily.Monospace,
                      fontSize = 10.sp,
                      color = NeonEmerald
                    )
                  )
                }
              }

              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                OutlinedButton(
                  onClick = { onCopyText(hexString) },
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                  Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.height(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Copy Hex", fontSize = 11.sp)
                }
                OutlinedButton(
                  onClick = {
                    onJumpToOffset(parsedStart)
                    onDismiss()
                  },
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                  Text("Inspect Offset", fontSize = 11.sp)
                }
              }

              Button(
                onClick = {
                  val baseName = fileName.substringBeforeLast(".").ifBlank { "block" }
                  val outName = "%s_0x%04X_%dB.bin".format(Locale.US, baseName, parsedStart, slice.size)
                  onExportRangeToBin(parsedStart, parsedEnd, outName)
                },
                enabled = slice.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("button_export_block_bin")
              ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Write Range to .BIN File (${slice.size} B)", fontWeight = FontWeight.Bold)
              }
            }

            2 -> {
              // WRITE BYTES / TEXT / SPLICE FILE INTO MEMORY
              OutlinedTextField(
                value = writeOffsetHex,
                onValueChange = { writeOffsetHex = it },
                label = { Text("Target Write Offset (Hex)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("rw_write_offset_input")
              )

              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
              ) {
                FilterChip(
                  selected = !writeAsAscii,
                  onClick = { writeAsAscii = false },
                  label = { Text("Hex Bytes (e.g. DE AD BE EF)", fontSize = 11.sp) }
                )
                FilterChip(
                  selected = writeAsAscii,
                  onClick = { writeAsAscii = true },
                  label = { Text("UTF-8 ASCII Text", fontSize = 11.sp) }
                )
              }

              OutlinedTextField(
                value = writePayloadInput,
                onValueChange = { writePayloadInput = it },
                label = { Text(if (writeAsAscii) "ASCII Text to Write" else "Hex Byte Sequence") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("rw_write_payload_input")
              )

              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
              ) {
                Checkbox(
                  checked = expandIfNeeded,
                  onCheckedChange = { expandIfNeeded = it }
                )
                Text(
                  text = "Expand binary length if write extends past EOF",
                  style = MaterialTheme.typography.bodySmall
                )
              }

              val parsedWriteOff = parseOffset(writeOffsetHex)
              val parsedBytes = if (writeAsAscii) {
                writePayloadInput.toByteArray(StandardCharsets.UTF_8)
              } else {
                parseHexBytes(writePayloadInput)
              }

              Button(
                onClick = {
                  if (parsedBytes != null && parsedBytes.isNotEmpty()) {
                    onWriteBytesAtOffset(parsedWriteOff, parsedBytes, expandIfNeeded)
                    onDismiss()
                  }
                },
                enabled = parsedBytes != null && parsedBytes.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("button_rw_write_bytes")
              ) {
                Icon(Icons.Default.Upload, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (parsedBytes != null) "Write ${parsedBytes.size} B at 0x%04X".format(Locale.US, parsedWriteOff)
                  else "Enter valid Hex byte pairs",
                  fontWeight = FontWeight.Bold
                )
              }

              OutlinedButton(
                onClick = {
                  onInjectFileAtOffset(parsedWriteOff)
                  onDismiss()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("button_rw_inject_file")
              ) {
                Icon(Icons.Default.FileOpen, contentDescription = null, tint = NeonAmber)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Read External .BIN File Into 0x%04X...".format(Locale.US, parsedWriteOff), color = NeonAmber)
              }
            }
          }
        }
      }
    }
  }
}
