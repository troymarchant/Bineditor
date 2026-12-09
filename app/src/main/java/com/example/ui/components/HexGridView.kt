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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DisplayDensity
import com.example.model.NumberFormatRadix
import com.example.ui.theme.ByteAscii
import com.example.ui.theme.ByteControl
import com.example.ui.theme.ByteHigh
import com.example.ui.theme.ByteNull
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.HexAddressStyle
import com.example.ui.theme.HexAsciiStyle
import com.example.ui.theme.HexByteStyle
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow

private enum class BinViewerMode(val label: String, val tag: String) {
  SPLIT_HEX_STRING("Hex + String", "split"),
  HEX_ONLY("Hex Only", "hex"),
  STRING_VIEW("String View", "string"),
}

private enum class StringDecodeEncoding(val label: String, val tag: String) {
  ASCII("ASCII", "ascii"),
  UTF8("UTF-8", "utf8"),
  UTF16_LE("UTF-16LE", "utf16"),
}

@Composable
fun HexGridView(
  data: ByteArray,
  selectedOffset: Int,
  highlightedRange: IntRange?,
  bytesPerRow: Int,
  pageStartOffset: Int,
  pageLength: Int,
  searchMatches: List<Int> = emptyList(),
  searchState: com.example.viewmodel.SearchState? = null,
  displayDensity: DisplayDensity = DisplayDensity.STANDARD,
  byteFormat: NumberFormatRadix = NumberFormatRadix.HEX,
  addressFormat: NumberFormatRadix = NumberFormatRadix.HEX,
  showAsciiColumn: Boolean = true,
  hoverHighlightEnabled: Boolean = true,
  onByteClick: (Int) -> Unit,
  onByteDoubleTap: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val hScrollState = rememberScrollState()
  val listState = rememberLazyListState()
  var hoveredOffset by remember { mutableStateOf<Int?>(null) }
  var viewerMode by remember(showAsciiColumn) {
    mutableStateOf(if (showAsciiColumn) BinViewerMode.SPLIT_HEX_STRING else BinViewerMode.HEX_ONLY)
  }
  var stringEncoding by remember { mutableStateOf(StringDecodeEncoding.ASCII) }

  val rowCount = remember(pageLength, bytesPerRow) {
    if (pageLength == 0) 0 else (pageLength + bytesPerRow - 1) / bytesPerRow
  }

  val extraDecWidth = if (byteFormat == NumberFormatRadix.DECIMAL) 5 else 0
  val cellWidth = (displayDensity.cellWidthDp + extraDecWidth).dp
  val cellHeight = displayDensity.cellHeightDp.dp
  val cellFontSize = if (byteFormat == NumberFormatRadix.DECIMAL && displayDensity == DisplayDensity.COMPACT) {
    9.sp
  } else if (byteFormat == NumberFormatRadix.DECIMAL) {
    (displayDensity.fontSizeSp - 1).sp
  } else {
    displayDensity.fontSizeSp.sp
  }
  val addressColumnWidth = if (addressFormat == NumberFormatRadix.DECIMAL) 68.dp else 60.dp

  val effectiveShowAscii = viewerMode == BinViewerMode.SPLIT_HEX_STRING

  Surface(
    modifier = modifier.testTag("hex_grid_container"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
      // Hexadecimal & String Interpretation Mode Selector
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .testTag("hex_viewer_mode_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        BinViewerMode.entries.forEach { mode ->
          FilterChip(
            selected = viewerMode == mode,
            onClick = { viewerMode = mode },
            label = {
              Text(
                text = mode.label,
                fontSize = 11.sp,
                fontWeight = if (viewerMode == mode) FontWeight.Bold else FontWeight.Medium
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = CyberCyan.copy(alpha = 0.2f),
              selectedLabelColor = CyberCyan
            ),
            modifier = Modifier.testTag("viewer_mode_${mode.tag}")
          )
        }

        if (viewerMode == BinViewerMode.STRING_VIEW) {
          Spacer(modifier = Modifier.width(6.dp))
          StringDecodeEncoding.entries.forEach { enc ->
            FilterChip(
              selected = stringEncoding == enc,
              onClick = { stringEncoding = enc },
              label = { Text(enc.label, fontSize = 10.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = NeonEmerald.copy(alpha = 0.2f),
                selectedLabelColor = NeonEmerald
              ),
              modifier = Modifier.testTag("string_encoding_${enc.tag}")
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      if (viewerMode == BinViewerMode.STRING_VIEW) {
        DecodedStringStreamPanel(
          data = data,
          pageStartOffset = pageStartOffset,
          pageLength = pageLength,
          selectedOffset = selectedOffset,
          encoding = stringEncoding,
          onSelectOffsetAndSwitchToSplit = { off ->
            onByteClick(off)
          },
          onSwitchToSplit = { viewerMode = BinViewerMode.SPLIT_HEX_STRING }
        )
      } else {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(hScrollState)
        ) {
          Column {
            // Table Header
            HeaderRow(
              bytesPerRow = bytesPerRow,
              cellWidth = cellWidth,
              addressColumnWidth = addressColumnWidth,
              byteFormat = byteFormat,
              addressFormat = addressFormat,
              showAsciiColumn = effectiveShowAscii,
            )
            Spacer(modifier = Modifier.height(4.dp))

            // Hex Rows
            LazyColumn(
              state = listState,
              modifier = Modifier.height(if (bytesPerRow == 8) 320.dp else 360.dp),
              verticalArrangement = Arrangement.spacedBy(displayDensity.rowSpacingDp.dp),
            ) {
              items(rowCount) { rowIndex ->
                val rowBaseOffset = pageStartOffset + (rowIndex * bytesPerRow)
                HexRow(
                  rowBaseOffset = rowBaseOffset,
                  bytesPerRow = bytesPerRow,
                  data = data,
                  selectedOffset = selectedOffset,
                  highlightedRange = highlightedRange,
                  searchMatches = searchMatches,
                  searchState = searchState,
                  cellWidth = cellWidth,
                  cellHeight = cellHeight,
                  cellFontSize = cellFontSize,
                  addressColumnWidth = addressColumnWidth,
                  byteFormat = byteFormat,
                  addressFormat = addressFormat,
                  showAsciiColumn = effectiveShowAscii,
                  hoveredOffset = hoveredOffset,
                  hoverHighlightEnabled = hoverHighlightEnabled,
                  onHoverOffsetChange = { hoveredOffset = it },
                  onByteClick = onByteClick,
                  onByteDoubleTap = onByteDoubleTap,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Live Hex & String Structure Context Strip for selected offset
      CursorHexStringContextBar(
        data = data,
        selectedOffset = selectedOffset,
        addressFormat = addressFormat
      )
    }
  }
}

@Composable
private fun DecodedStringStreamPanel(
  data: ByteArray,
  pageStartOffset: Int,
  pageLength: Int,
  selectedOffset: Int,
  encoding: StringDecodeEncoding,
  onSelectOffsetAndSwitchToSplit: (Int) -> Unit,
  onSwitchToSplit: () -> Unit,
) {
  val endOffset = minOf(data.size, pageStartOffset + pageLength)
  val chunkSize = 32
  val rowCount = if (endOffset <= pageStartOffset) 0 else ((endOffset - pageStartOffset) + chunkSize - 1) / chunkSize

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .height(340.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(MaterialTheme.colorScheme.surface)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
      .padding(8.dp)
      .testTag("decoded_string_stream_panel")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "DECODED ${encoding.label} INTERPRETATION (0x%04X..0x%04X)".format(
          pageStartOffset,
          (endOffset - 1).coerceAtLeast(0)
        ),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        color = CyberCyan
      )
      Text(
        text = "Tap row to highlight hex",
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    Spacer(modifier = Modifier.height(6.dp))

    if (rowCount == 0) {
      Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
        Text("No bytes in active page.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    } else {
      SelectionContainer(modifier = Modifier.weight(1f)) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          items(rowCount) { rowIndex ->
            val rowStart = pageStartOffset + rowIndex * chunkSize
            val rowEnd = minOf(endOffset, rowStart + chunkSize)
            val slice = data.copyOfRange(rowStart, rowEnd)
            val hexPreview = slice.take(6).joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
            val decodedLine = remember(rowStart, rowEnd, encoding, slice.contentHashCode()) {
              when (encoding) {
                StringDecodeEncoding.ASCII -> buildString {
                  for (b in slice) {
                    val u = b.toInt() and 0xFF
                    append(if (u in 32..126) u.toChar() else '·')
                  }
                }
                StringDecodeEncoding.UTF8 -> {
                  String(slice, Charsets.UTF_8).map { ch ->
                    if (ch.code < 32 || ch.code == 127) '·' else ch
                  }.joinToString("")
                }
                StringDecodeEncoding.UTF16_LE -> {
                  if (slice.size < 2) "·"
                  else String(slice, Charsets.UTF_16LE).map { ch ->
                    if (ch.code < 32 || ch.code == 127) '·' else ch
                  }.joinToString("")
                }
              }
            }
            val isRowSelected = selectedOffset in rowStart until rowEnd

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(
                  if (isRowSelected) CyberCyan.copy(alpha = 0.14f)
                  else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                )
                .clickable {
                  onSelectOffsetAndSwitchToSplit(rowStart)
                  onSwitchToSplit()
                }
                .padding(horizontal = 8.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                text = "0x%05X".format(rowStart),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = CyberCyan
              )
              Text(
                text = hexPreview,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.width(116.dp)
              )
              Text(
                text = decodedLine,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (decodedLine.any { it != '·' }) FontWeight.SemiBold else FontWeight.Normal,
                color = if (decodedLine.any { it != '·' }) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CursorHexStringContextBar(
  data: ByteArray,
  selectedOffset: Int,
  addressFormat: NumberFormatRadix,
) {
  if (data.isEmpty()) return
  val clamped = selectedOffset.coerceIn(0, data.size - 1)
  val b = data[clamped].toInt() and 0xFF
  val byteClassLabel = when {
    b == 0 -> "Null Padding (0x00)"
    b in 32..126 -> "ASCII '${b.toChar()}'"
    b >= 128 -> "Binary / High (0x%02X)".format(b)
    else -> "Control Char (0x%02X)".format(b)
  }
  val winStart = (clamped - 8).coerceAtLeast(0)
  val winEnd = (clamped + 16).coerceAtMost(data.size)
  val nearbyString = remember(clamped, data.size) {
    buildString {
      for (i in winStart until winEnd) {
        val u = data[i].toInt() and 0xFF
        append(if (u in 32..126) u.toChar() else '·')
      }
    }
  }
  val offsetLabel = if (addressFormat == NumberFormatRadix.DECIMAL) "$clamped" else "0x%05X".format(clamped)

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(6.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    modifier = Modifier.fillMaxWidth().testTag("hex_string_context_bar")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 8.dp, vertical = 5.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "@$offsetLabel  Hex: %02X  Dec: %3d".format(b, b),
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        color = CyberCyan
      )
      Text(
        text = byteClassLabel,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (b in 32..126) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant
      )
      Text(
        text = "Window: \"$nearbyString\"",
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.onSurface
      )
    }
  }
}

@Composable
private fun HeaderRow(
  bytesPerRow: Int,
  cellWidth: androidx.compose.ui.unit.Dp,
  addressColumnWidth: androidx.compose.ui.unit.Dp,
  byteFormat: NumberFormatRadix,
  addressFormat: NumberFormatRadix,
  showAsciiColumn: Boolean,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .background(
        MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(6.dp)
      )
      .padding(vertical = 4.dp, horizontal = 6.dp)
  ) {
    Text(
      text = if (addressFormat == NumberFormatRadix.DECIMAL) "OFF(DEC)" else "OFFSET",
      style = HexAddressStyle.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.primary
      ),
      modifier = Modifier.width(addressColumnWidth)
    )

    Spacer(modifier = Modifier.width(6.dp))

    for (i in 0 until bytesPerRow) {
      if (i > 0 && i % 4 == 0) {
        Spacer(modifier = Modifier.width(4.dp))
      }
      Text(
        text = if (byteFormat == NumberFormatRadix.DECIMAL) "+%02d".format(i) else "%02X".format(i),
        style = HexByteStyle.copy(
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        modifier = Modifier.width(cellWidth)
      )
    }

    if (showAsciiColumn) {
      Spacer(modifier = Modifier.width(10.dp))

      Text(
        text = "ASCII",
        style = HexAsciiStyle.copy(
          fontWeight = FontWeight.Bold,
          fontSize = 10.sp,
          color = MaterialTheme.colorScheme.primary
        ),
        modifier = Modifier.width(if (bytesPerRow == 8) 68.dp else 136.dp)
      )
    }
  }
}

@Composable
private fun HexRow(
  rowBaseOffset: Int,
  bytesPerRow: Int,
  data: ByteArray,
  selectedOffset: Int,
  highlightedRange: IntRange?,
  searchMatches: List<Int>,
  searchState: com.example.viewmodel.SearchState? = null,
  cellWidth: androidx.compose.ui.unit.Dp,
  cellHeight: androidx.compose.ui.unit.Dp,
  cellFontSize: androidx.compose.ui.unit.TextUnit,
  addressColumnWidth: androidx.compose.ui.unit.Dp,
  byteFormat: NumberFormatRadix,
  addressFormat: NumberFormatRadix,
  showAsciiColumn: Boolean,
  hoveredOffset: Int?,
  hoverHighlightEnabled: Boolean,
  onHoverOffsetChange: (Int?) -> Unit,
  onByteClick: (Int) -> Unit,
  onByteDoubleTap: (Int) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.padding(vertical = 1.dp, horizontal = 6.dp)
  ) {
    Text(
      text = if (addressFormat == NumberFormatRadix.DECIMAL) {
        "%07d".format(rowBaseOffset)
      } else {
        "%06X".format(rowBaseOffset)
      },
      style = HexAddressStyle.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        fontSize = 11.sp
      ),
      modifier = Modifier.width(addressColumnWidth)
    )

    Spacer(modifier = Modifier.width(6.dp))

    // Hex / Decimal Bytes
    for (col in 0 until bytesPerRow) {
      val byteOffset = rowBaseOffset + col
      if (col > 0 && col % 4 == 0) {
        Spacer(modifier = Modifier.width(4.dp))
      }

      if (byteOffset < data.size) {
        val b = data[byteOffset]
        val isSelected = byteOffset == selectedOffset
        val isHighlighted = highlightedRange != null && byteOffset in highlightedRange
        val isMatch = searchState?.isOffsetMatched(byteOffset) ?: searchMatches.contains(byteOffset)
        val isActiveMatch = searchState?.isActiveMatch(byteOffset) ?: false
        val isHovered = hoverHighlightEnabled && hoveredOffset == byteOffset

        HexByteCell(
          b = b,
          byteFormat = byteFormat,
          cellWidth = cellWidth,
          cellHeight = cellHeight,
          cellFontSize = cellFontSize,
          isSelected = isSelected,
          isHighlighted = isHighlighted,
          isMatch = isMatch,
          isActiveMatch = isActiveMatch,
          isHovered = isHovered,
          hoverModifier = if (hoverHighlightEnabled) {
            Modifier.pointerInput(byteOffset) {
              awaitPointerEventScope {
                while (true) {
                  val event = awaitPointerEvent()
                  when (event.type) {
                    PointerEventType.Enter -> onHoverOffsetChange(byteOffset)
                    PointerEventType.Exit -> if (hoveredOffset == byteOffset) onHoverOffsetChange(null)
                  }
                }
              }
            }
          } else Modifier,
          onClick = {
            if (isSelected) {
              onByteDoubleTap(byteOffset)
            } else {
              onByteClick(byteOffset)
            }
          }
        )
      } else {
        Spacer(modifier = Modifier.width(cellWidth))
      }
    }

    if (showAsciiColumn) {
      Spacer(modifier = Modifier.width(10.dp))

      // ASCII Column
      Row(
        modifier = Modifier
          .background(
            MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
            shape = RoundedCornerShape(4.dp)
          )
          .padding(horizontal = 4.dp, vertical = 2.dp)
      ) {
        for (col in 0 until bytesPerRow) {
          val byteOffset = rowBaseOffset + col
          if (byteOffset < data.size) {
            val u = data[byteOffset].toInt() and 0xFF
            val isSelected = byteOffset == selectedOffset
            val isHighlighted = highlightedRange != null && byteOffset in highlightedRange
            val isMatch = searchState?.isOffsetMatched(byteOffset) ?: searchMatches.contains(byteOffset)
            val isActiveMatch = searchState?.isActiveMatch(byteOffset) ?: false
            val charStr = if (u in 32..126) u.toChar().toString() else "·"

            Text(
              text = charStr,
              style = HexAsciiStyle.copy(
                color = when {
                  isActiveMatch -> Color.Black
                  isSelected -> CyberCyan
                  isHighlighted -> NeonEmerald
                  isMatch -> NeonAmber
                  else -> getByteColor(u)
                },
                fontWeight = if (isSelected || isHighlighted || isMatch || isActiveMatch) FontWeight.Bold else FontWeight.Normal,
                fontSize = cellFontSize,
              ),
              modifier = Modifier
                .then(
                  if (isActiveMatch) Modifier.background(CyberCyan, RoundedCornerShape(2.dp))
                  else if (isMatch) Modifier.background(NeonAmber.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
                  else Modifier
                )
                .clickable { onByteClick(byteOffset) }
                .padding(horizontal = 1.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HexByteCell(
  b: Byte,
  byteFormat: NumberFormatRadix,
  cellWidth: androidx.compose.ui.unit.Dp,
  cellHeight: androidx.compose.ui.unit.Dp,
  cellFontSize: androidx.compose.ui.unit.TextUnit,
  isSelected: Boolean,
  isHighlighted: Boolean,
  isMatch: Boolean,
  isActiveMatch: Boolean = false,
  isHovered: Boolean = false,
  hoverModifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val u = b.toInt() and 0xFF
  val displayText = if (byteFormat == NumberFormatRadix.DECIMAL) {
    "%03d".format(u)
  } else {
    "%02X".format(u)
  }

  val textColor = when {
    isActiveMatch -> Color.Black
    isSelected -> Color.Black
    isHighlighted -> Color.Black
    isMatch -> NeonAmber
    else -> getByteColor(u)
  }

  val bgColor = when {
    isActiveMatch -> CyberCyan
    isSelected -> CyberCyan
    isHighlighted -> NeonEmerald
    isMatch -> NeonAmber.copy(alpha = 0.35f)
    isHovered -> CyberCyan.copy(alpha = 0.16f)
    else -> Color.Transparent
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = hoverModifier
      .width(cellWidth)
      .height(cellHeight)
      .clip(RoundedCornerShape(4.dp))
      .background(bgColor)
      .then(
        if (isActiveMatch) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(4.dp))
        else if (isSelected) Modifier.border(1.dp, Color.White, RoundedCornerShape(4.dp))
        else if (isHighlighted) Modifier.border(1.dp, NeonEmerald, RoundedCornerShape(4.dp))
        else if (isMatch) Modifier.border(1.dp, NeonAmber, RoundedCornerShape(4.dp))
        else if (isHovered) Modifier.border(1.dp, CyberCyan.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
        else Modifier
      )
      .clickable(onClick = onClick)
  ) {
    Text(
      text = displayText,
      style = HexByteStyle.copy(
        color = textColor,
        fontSize = cellFontSize,
        fontWeight = if (isActiveMatch || isMatch) FontWeight.Bold else FontWeight.Normal
      )
    )
  }
}

private fun getByteColor(u: Int): Color {
  return when {
    u == 0 -> ByteNull
    u in 32..126 -> ByteAscii
    u >= 128 -> ByteHigh
    else -> ByteControl
  }
}
