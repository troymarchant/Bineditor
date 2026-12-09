package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DecodedInspection
import com.example.model.EndiannessPreference
import com.example.ui.theme.BitBinaryStyle
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ByteInspectorSheet(
  inspection: DecodedInspection?,
  defaultEndianness: EndiannessPreference = EndiannessPreference.LITTLE_ENDIAN,
  onUpdateByte: (Int, Byte) -> Unit,
  onToggleBit: (Int, Int) -> Unit,
  onInsertByte: (Int) -> Unit,
  onDeleteByte: (Int) -> Unit,
  onFillRangeRequest: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (inspection == null) return

  var isEditingHex by remember(inspection.offset) { mutableStateOf(false) }
  var hexInputText by remember(inspection.offset) {
    mutableStateOf("%02X".format(inspection.uint8))
  }
  var decInputText by remember(inspection.offset) {
    mutableStateOf(inspection.uint8.toString())
  }
  var asciiInputText by remember(inspection.offset) {
    mutableStateOf(if (inspection.uint8 in 32..126) inspection.asciiChar else "")
  }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("byte_inspector_sheet"),
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    tonalElevation = 8.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
      // Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
      ) {
        Column {
          Text(
            text = "BYTE INSPECTOR",
            style = MaterialTheme.typography.labelSmall.copy(
              color = CyberCyan,
              fontWeight = FontWeight.Bold,
              letterSpacing = 1.sp
            )
          )
          Text(
            text = "Offset: 0x%06X (%d)".format(inspection.offset, inspection.offset),
            style = MaterialTheme.typography.titleMedium.copy(
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold
            )
          )
        }

        Row {
          FilledTonalButton(
            onClick = { isEditingHex = !isEditingHex },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (isEditingHex) CyberCyan.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.testTag("edit_byte_button")
          ) {
            Icon(Icons.Default.Edit, contentDescription = "Edit Byte", modifier = Modifier.padding(end = 4.dp))
            Text(if (isEditingHex) "Done" else "Edit")
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close Inspector")
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Direct Byte Edit Panel
      if (isEditingHex) {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Text(
              text = "Direct Byte Modification",
              style = MaterialTheme.typography.labelMedium.copy(color = CyberCyan, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth()
            ) {
              // Hex input
              OutlinedTextField(
                value = hexInputText,
                onValueChange = { str ->
                  if (str.length <= 2) {
                    hexInputText = str.uppercase()
                    str.toIntOrNull(16)?.let {
                      onUpdateByte(inspection.offset, it.toByte())
                      decInputText = it.toString()
                      asciiInputText = if (it in 32..126) it.toChar().toString() else ""
                    }
                  }
                },
                label = { Text("Hex (00-FF)") },
                modifier = Modifier.weight(1f).testTag("input_hex_byte"),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
              )

              // Dec input
              OutlinedTextField(
                value = decInputText,
                onValueChange = { str ->
                  if (str.length <= 3) {
                    decInputText = str
                    str.toIntOrNull()?.let {
                      if (it in 0..255) {
                        onUpdateByte(inspection.offset, it.toByte())
                        hexInputText = "%02X".format(it)
                        asciiInputText = if (it in 32..126) it.toChar().toString() else ""
                      }
                    }
                  }
                },
                label = { Text("Dec (0-255)") },
                modifier = Modifier.weight(1f).testTag("input_dec_byte"),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
              )

              // Char input
              OutlinedTextField(
                value = asciiInputText,
                onValueChange = { str ->
                  if (str.isNotEmpty()) {
                    val char = str.last()
                    asciiInputText = char.toString()
                    val b = char.code.toByte()
                    onUpdateByte(inspection.offset, b)
                    val u = b.toInt() and 0xFF
                    hexInputText = "%02X".format(u)
                    decInputText = u.toString()
                  } else {
                    asciiInputText = ""
                  }
                },
                label = { Text("ASCII") },
                modifier = Modifier.weight(0.8f).testTag("input_ascii_char"),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
              )
            }
          }
        }
      }

      // Bit-Flipper Panel (Bits 7 to 0)
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "8-BIT MATRIX (Tap to flip bit)",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
              )
            )
            Text(
              text = "Hex: ${inspection.hexValue} | Dec: ${inspection.uint8}",
              style = BitBinaryStyle.copy(fontSize = 12.sp, color = NeonEmerald)
            )
          }

          Spacer(modifier = Modifier.height(6.dp))

          // 8 Bit chips
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            for (bitIdx in 7 downTo 0) {
              val isOne = inspection.bits[7 - bitIdx]
              BitChip(
                bitIndex = bitIdx,
                isOne = isOne,
                onClick = { onToggleBit(inspection.offset, bitIdx) }
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Decoded Types Flow Grid
      Text(
        text = "MULTI-TYPE DECODER (${defaultEndianness.shortTag} PRIORITY)",
        style = MaterialTheme.typography.labelSmall.copy(
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      )

      Spacer(modifier = Modifier.height(6.dp))

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 3
      ) {
        TypeDecodeBadge(label = "uint8", value = inspection.uint8.toString(), modifier = Modifier.weight(1f))
        TypeDecodeBadge(label = "int8", value = inspection.int8.toString(), modifier = Modifier.weight(1f))
        TypeDecodeBadge(label = "ASCII", value = "'${inspection.asciiChar}'", modifier = Modifier.weight(1f))
      }

      Spacer(modifier = Modifier.height(6.dp))

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 2
      ) {
        if (defaultEndianness == EndiannessPreference.LITTLE_ENDIAN) {
          inspection.uint16LE?.let {
            TypeDecodeBadge(label = "uint16 (LE)", value = "$it (0x%04X)".format(it), modifier = Modifier.weight(1f))
          }
          inspection.uint16BE?.let {
            TypeDecodeBadge(label = "uint16 (BE)", value = "$it (0x%04X)".format(it), modifier = Modifier.weight(1f))
          }
          inspection.int32LE?.let {
            TypeDecodeBadge(label = "int32 (LE)", value = it.toString(), modifier = Modifier.weight(1f))
          }
          inspection.float32LE?.let {
            TypeDecodeBadge(label = "float32 (LE)", value = "%.4f".format(it), modifier = Modifier.weight(1f))
          }
        } else {
          inspection.uint16BE?.let {
            TypeDecodeBadge(label = "uint16 (BE)", value = "$it (0x%04X)".format(it), modifier = Modifier.weight(1f))
          }
          inspection.uint16LE?.let {
            TypeDecodeBadge(label = "uint16 (LE)", value = "$it (0x%04X)".format(it), modifier = Modifier.weight(1f))
          }
          inspection.int32BE?.let {
            TypeDecodeBadge(label = "int32 (BE)", value = it.toString(), modifier = Modifier.weight(1f))
          }
          inspection.float32BE?.let {
            TypeDecodeBadge(label = "float32 (BE)", value = "%.4f".format(it), modifier = Modifier.weight(1f))
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Quick Actions Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        FilledTonalButton(
          onClick = { onInsertByte(inspection.offset) },
          modifier = Modifier.weight(1f).testTag("action_insert_byte")
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
          Text("Insert", fontSize = 12.sp)
        }
        FilledTonalButton(
          onClick = { onDeleteByte(inspection.offset) },
          colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonRose.copy(alpha = 0.2f)),
          modifier = Modifier.weight(1f).testTag("action_delete_byte")
        ) {
          Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.padding(end = 4.dp), tint = NeonRose)
          Text("Delete", fontSize = 12.sp, color = NeonRose)
        }
        FilledTonalButton(
          onClick = onFillRangeRequest,
          modifier = Modifier.weight(1.2f).testTag("action_fill_range")
        ) {
          Text("Fill Range...", fontSize = 12.sp)
        }
      }
    }
  }
}

@Composable
private fun BitChip(
  bitIndex: Int,
  isOne: Boolean,
  onClick: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .clip(RoundedCornerShape(6.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 2.dp, vertical = 2.dp)
  ) {
    Text(
      text = "b$bitIndex",
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 9.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    )
    Spacer(modifier = Modifier.height(2.dp))
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .width(32.dp)
        .height(30.dp)
        .clip(RoundedCornerShape(6.dp))
        .background(if (isOne) CyberCyan else MaterialTheme.colorScheme.surface)
        .border(
          width = 1.dp,
          color = if (isOne) CyberCyan else MaterialTheme.colorScheme.outline,
          shape = RoundedCornerShape(6.dp)
        )
    ) {
      Text(
        text = if (isOne) "1" else "0",
        style = BitBinaryStyle.copy(
          color = if (isOne) Color.Black else MaterialTheme.colorScheme.onSurface,
          fontSize = 14.sp
        )
      )
    }
  }
}

@Composable
private fun TypeDecodeBadge(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  ElevatedCard(
    shape = RoundedCornerShape(8.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = modifier
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 10.sp
        )
      )
      Text(
        text = value,
        style = MaterialTheme.typography.bodySmall.copy(
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
          fontSize = 11.sp
        )
      )
    }
  }
}
