package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DataInspector
import com.example.model.EndiannessPreference
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import java.util.Locale

private enum class TranslatorEndianMode(val label: String) {
  BOTH("Both (LE + BE)"),
  LE("Little-Endian"),
  BE("Big-Endian"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ByteRangeTranslatorSidePanel(
  data: ByteArray,
  selectedOffset: Int,
  highlightedRange: IntRange?,
  defaultEndianness: EndiannessPreference = EndiannessPreference.LITTLE_ENDIAN,
  isRangePickMode: Boolean = false,
  onToggleRangePickMode: (Boolean) -> Unit = {},
  onSelectRangeLength: (Int) -> Unit = {},
  onCopyValue: (String, String) -> Unit = { _, _ -> },
  onClosePanel: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val translation = remember(data, highlightedRange, selectedOffset) {
    DataInspector.translateRange(data, highlightedRange, selectedOffset)
  }

  var endianMode by remember(defaultEndianness) {
    mutableStateOf(
      if (defaultEndianness == EndiannessPreference.BIG_ENDIAN) TranslatorEndianMode.BE else TranslatorEndianMode.BOTH
    )
  }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
    tonalElevation = 4.dp,
    modifier = modifier.testTag("byte_range_translator_side_panel")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      // Header Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(
            imageVector = Icons.Default.Translate,
            contentDescription = "Data Translator",
            tint = CyberCyan,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Column {
            Text(
              text = "BYTE RANGE TRANSLATOR",
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Black,
                color = CyberCyan,
                letterSpacing = 0.8.sp
              )
            )
            if (translation != null) {
              Text(
                text = "0x%04X .. 0x%04X (%d byte${if (translation.byteCount == 1) "" else "s"})".format(
                  Locale.US,
                  translation.startOffset,
                  translation.endOffset,
                  translation.byteCount
                ),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = NeonEmerald,
                modifier = Modifier.testTag("translator_range_summary")
              )
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          if (translation != null) {
            IconButton(
              onClick = {
                val report = buildString {
                  appendLine("Offset: 0x%04X..0x%04X (%dB)".format(Locale.US, translation.startOffset, translation.endOffset, translation.byteCount))
                  appendLine("Hex: ${translation.hexBytes}")
                  appendLine("ASCII: ${translation.asciiText}")
                  appendLine("UTF-8: ${translation.utf8Text}")
                  appendLine("Int8 / UInt8: ${translation.int8} / ${translation.uint8}")
                  appendLine("Int16 LE / BE: ${translation.int16LE ?: "N/A"} / ${translation.int16BE ?: "N/A"}")
                  appendLine("UInt16 LE / BE: ${translation.uint16LE ?: "N/A"} / ${translation.uint16BE ?: "N/A"}")
                  appendLine("Int32 LE / BE: ${translation.int32LE ?: "N/A"} / ${translation.int32BE ?: "N/A"}")
                  appendLine("UInt32 LE / BE: ${translation.uint32LE ?: "N/A"} / ${translation.uint32BE ?: "N/A"}")
                  appendLine("Float32 LE / BE: ${DataInspector.formatFloat(translation.float32LE)} / ${DataInspector.formatFloat(translation.float32BE)}")
                  appendLine("Float64 LE / BE: ${DataInspector.formatDouble(translation.float64LE)} / ${DataInspector.formatDouble(translation.float64BE)}")
                  appendLine("Int64 LE / BE: ${translation.int64LE ?: "N/A"} / ${translation.int64BE ?: "N/A"}")
                }
                onCopyValue(report, "Byte Range Translation")
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("translator_copy_all")
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy all translated formats", tint = CyberCyan, modifier = Modifier.size(16.dp))
            }
          }
          if (onClosePanel != null) {
            IconButton(
              onClick = onClosePanel,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("translator_close_panel")
            ) {
              Icon(Icons.Default.Close, contentDescription = "Close Side Panel")
            }
          }
        }
      }

      // Range Selection Controls
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        FilterChip(
          selected = isRangePickMode,
          onClick = { onToggleRangePickMode(!isRangePickMode) },
          leadingIcon = {
            Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(14.dp))
          },
          label = {
            Text(
              text = if (isRangePickMode) "Tap End Byte..." else "Pick End Byte",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold
            )
          },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = NeonAmber.copy(alpha = 0.25f),
            selectedLabelColor = NeonAmber
          ),
          modifier = Modifier.testTag("translator_pick_end_button")
        )
        listOf(1, 2, 4, 8, 16).forEach { spanLen ->
          val active = translation?.byteCount == spanLen
          FilterChip(
            selected = active,
            onClick = { onSelectRangeLength(spanLen) },
            label = { Text("${spanLen}B", fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = CyberCyan.copy(alpha = 0.22f),
              selectedLabelColor = CyberCyan
            ),
            modifier = Modifier.testTag("translator_span_${spanLen}b")
          )
        }
      }

      // Endianness Mode Selector
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        TranslatorEndianMode.entries.forEach { mode ->
          FilterChip(
            selected = endianMode == mode,
            onClick = { endianMode = mode },
            label = { Text(mode.label, fontSize = 10.sp) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = NeonPurple.copy(alpha = 0.22f),
              selectedLabelColor = NeonPurple
            ),
            modifier = Modifier.testTag("translator_endian_${mode.name.lowercase(Locale.US)}")
          )
        }
      }

      if (translation == null) {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "Open or create a binary file and tap any byte or range in the hex grid to translate formats.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp)
          )
        }
      } else {
        // Raw Hex & Binary Preview
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("RAW BYTES", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
              Text(
                text = "Bits[0]: ${translation.binaryFirstByte}",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = NeonEmerald
              )
            }
            Text(
              text = translation.hexBytes,
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp,
              color = MaterialTheme.colorScheme.onSurface
            )
          }
        }

        // ASCII & String Representations
        TranslatorSectionCard(title = "ASCII & TEXT REPRESENTATION", accentColor = NeonEmerald) {
          TranslatorFormatRow(
            label = "ASCII (${translation.byteCount}B)",
            value = "\"${translation.asciiText}\"",
            accentColor = NeonEmerald,
            tag = "translator_value_ascii",
            onCopy = { onCopyValue(translation.asciiText, "ASCII") }
          )
          TranslatorFormatRow(
            label = "UTF-8",
            value = "\"${translation.utf8Text}\"",
            tag = "translator_value_utf8",
            onCopy = { onCopyValue(translation.utf8Text, "UTF-8") }
          )
          translation.utf16LeText?.let { u16 ->
            TranslatorFormatRow(
              label = "UTF-16LE",
              value = "\"$u16\"",
              tag = "translator_value_utf16le",
              onCopy = { onCopyValue(u16, "UTF-16LE") }
            )
          }
        }

        // 16-bit & 8-bit Integers
        TranslatorSectionCard(title = "8-BIT & 16-BIT INTEGERS", accentColor = CyberCyan) {
          TranslatorFormatRow(
            label = "Int8 / UInt8",
            value = "${translation.int8}  /  ${translation.uint8}",
            tag = "translator_value_int8",
            onCopy = { onCopyValue("${translation.int8} / ${translation.uint8}", "Int8/UInt8") }
          )
          if (endianMode == TranslatorEndianMode.LE || endianMode == TranslatorEndianMode.BOTH) {
            TranslatorFormatRow(
              label = "Int16 (LE)",
              value = translation.int16LE?.toString() ?: "Need ≥2B",
              accentColor = CyberCyan,
              tag = "translator_value_int16_le",
              onCopy = { translation.int16LE?.let { onCopyValue(it.toString(), "Int16 LE") } }
            )
            TranslatorFormatRow(
              label = "UInt16 (LE)",
              value = translation.uint16LE?.let { "$it (0x%04X)".format(Locale.US, it) } ?: "Need ≥2B",
              tag = "translator_value_uint16_le",
              onCopy = { translation.uint16LE?.let { onCopyValue(it.toString(), "UInt16 LE") } }
            )
          }
          if (endianMode == TranslatorEndianMode.BE || endianMode == TranslatorEndianMode.BOTH) {
            TranslatorFormatRow(
              label = "Int16 (BE)",
              value = translation.int16BE?.toString() ?: "Need ≥2B",
              tag = "translator_value_int16_be",
              onCopy = { translation.int16BE?.let { onCopyValue(it.toString(), "Int16 BE") } }
            )
            TranslatorFormatRow(
              label = "UInt16 (BE)",
              value = translation.uint16BE?.let { "$it (0x%04X)".format(Locale.US, it) } ?: "Need ≥2B",
              tag = "translator_value_uint16_be",
              onCopy = { translation.uint16BE?.let { onCopyValue(it.toString(), "UInt16 BE") } }
            )
          }
        }

        // 32-bit & 64-bit Integers
        TranslatorSectionCard(title = "32-BIT & 64-BIT INTEGERS", accentColor = NeonAmber) {
          if (endianMode == TranslatorEndianMode.LE || endianMode == TranslatorEndianMode.BOTH) {
            TranslatorFormatRow(
              label = "Int32 (LE)",
              value = translation.int32LE?.toString() ?: "Need ≥4B",
              accentColor = NeonAmber,
              tag = "translator_value_int32_le",
              onCopy = { translation.int32LE?.let { onCopyValue(it.toString(), "Int32 LE") } }
            )
            TranslatorFormatRow(
              label = "UInt32 (LE)",
              value = translation.uint32LE?.let { "$it (0x%08X)".format(Locale.US, it) } ?: "Need ≥4B",
              tag = "translator_value_uint32_le",
              onCopy = { translation.uint32LE?.let { onCopyValue(it.toString(), "UInt32 LE") } }
            )
            TranslatorFormatRow(
              label = "Int64 (LE)",
              value = translation.int64LE?.toString() ?: "Need ≥8B",
              tag = "translator_value_int64_le",
              onCopy = { translation.int64LE?.let { onCopyValue(it.toString(), "Int64 LE") } }
            )
          }
          if (endianMode == TranslatorEndianMode.BE || endianMode == TranslatorEndianMode.BOTH) {
            TranslatorFormatRow(
              label = "Int32 (BE)",
              value = translation.int32BE?.toString() ?: "Need ≥4B",
              tag = "translator_value_int32_be",
              onCopy = { translation.int32BE?.let { onCopyValue(it.toString(), "Int32 BE") } }
            )
            TranslatorFormatRow(
              label = "UInt32 (BE)",
              value = translation.uint32BE?.let { "$it (0x%08X)".format(Locale.US, it) } ?: "Need ≥4B",
              tag = "translator_value_uint32_be",
              onCopy = { translation.uint32BE?.let { onCopyValue(it.toString(), "UInt32 BE") } }
            )
            TranslatorFormatRow(
              label = "Int64 (BE)",
              value = translation.int64BE?.toString() ?: "Need ≥8B",
              tag = "translator_value_int64_be",
              onCopy = { translation.int64BE?.let { onCopyValue(it.toString(), "Int64 BE") } }
            )
          }
        }

        // IEEE 754 Floating Point
        TranslatorSectionCard(title = "FLOATING POINT (IEEE 754)", accentColor = NeonPurple) {
          if (endianMode == TranslatorEndianMode.LE || endianMode == TranslatorEndianMode.BOTH) {
            TranslatorFormatRow(
              label = "Float32 (LE)",
              value = DataInspector.formatFloat(translation.float32LE),
              accentColor = NeonPurple,
              tag = "translator_value_float32_le",
              onCopy = { translation.float32LE?.let { onCopyValue(DataInspector.formatFloat(it), "Float32 LE") } }
            )
            TranslatorFormatRow(
              label = "Float64 (LE)",
              value = DataInspector.formatDouble(translation.float64LE),
              tag = "translator_value_float64_le",
              onCopy = { translation.float64LE?.let { onCopyValue(DataInspector.formatDouble(it), "Float64 LE") } }
            )
          }
          if (endianMode == TranslatorEndianMode.BE || endianMode == TranslatorEndianMode.BOTH) {
            TranslatorFormatRow(
              label = "Float32 (BE)",
              value = DataInspector.formatFloat(translation.float32BE),
              tag = "translator_value_float32_be",
              onCopy = { translation.float32BE?.let { onCopyValue(DataInspector.formatFloat(it), "Float32 BE") } }
            )
            TranslatorFormatRow(
              label = "Float64 (BE)",
              value = DataInspector.formatDouble(translation.float64BE),
              tag = "translator_value_float64_be",
              onCopy = { translation.float64BE?.let { onCopyValue(DataInspector.formatDouble(it), "Float64 BE") } }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TranslatorSectionCard(
  title: String,
  accentColor: Color,
  content: @Composable () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.3f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = title,
        fontSize = 10.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 0.6.sp,
        color = accentColor
      )
      HorizontalDivider(color = accentColor.copy(alpha = 0.2f))
      content()
    }
  }
}

@Composable
private fun TranslatorFormatRow(
  label: String,
  value: String,
  tag: String,
  accentColor: Color = MaterialTheme.colorScheme.onSurface,
  onCopy: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(6.dp))
      .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
      .clickable(onClick = onCopy)
      .padding(horizontal = 8.dp, vertical = 6.dp)
      .testTag(tag),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      fontSize = 10.sp,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(end = 6.dp)
    )
    Text(
      text = value,
      fontFamily = FontFamily.Monospace,
      fontWeight = FontWeight.Bold,
      fontSize = 11.sp,
      color = accentColor,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false)
    )
  }
}
