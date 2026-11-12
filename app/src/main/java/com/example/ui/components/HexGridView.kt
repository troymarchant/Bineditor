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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
  onByteClick: (Int) -> Unit,
  onByteDoubleTap: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val hScrollState = rememberScrollState()
  val listState = rememberLazyListState()

  val rowCount = remember(pageLength, bytesPerRow) {
    if (pageLength == 0) 0 else (pageLength + bytesPerRow - 1) / bytesPerRow
  }

  Surface(
    modifier = modifier.testTag("hex_grid_container"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(hScrollState)
        .padding(8.dp)
    ) {
      Column {
        // Table Header
        HeaderRow(bytesPerRow = bytesPerRow)
        Spacer(modifier = Modifier.height(4.dp))

        // Hex Rows
        LazyColumn(
          state = listState,
          modifier = Modifier.height(if (bytesPerRow == 8) 320.dp else 360.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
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
              onByteClick = onByteClick,
              onByteDoubleTap = onByteDoubleTap,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HeaderRow(bytesPerRow: Int) {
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
      text = "OFFSET",
      style = HexAddressStyle.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.primary
      ),
      modifier = Modifier.width(60.dp)
    )

    Spacer(modifier = Modifier.width(6.dp))

    for (i in 0 until bytesPerRow) {
      if (i > 0 && i % 4 == 0) {
        Spacer(modifier = Modifier.width(4.dp))
      }
      Text(
        text = "%02X".format(i),
        style = HexByteStyle.copy(
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        modifier = Modifier.width(24.dp)
      )
    }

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

@Composable
private fun HexRow(
  rowBaseOffset: Int,
  bytesPerRow: Int,
  data: ByteArray,
  selectedOffset: Int,
  highlightedRange: IntRange?,
  searchMatches: List<Int>,
  searchState: com.example.viewmodel.SearchState? = null,
  onByteClick: (Int) -> Unit,
  onByteDoubleTap: (Int) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.padding(vertical = 1.dp, horizontal = 6.dp)
  ) {
    Text(
      text = "%06X".format(rowBaseOffset),
      style = HexAddressStyle.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        fontSize = 11.sp
      ),
      modifier = Modifier.width(60.dp)
    )

    Spacer(modifier = Modifier.width(6.dp))

    // Hex Bytes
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

        HexByteCell(
          b = b,
          isSelected = isSelected,
          isHighlighted = isHighlighted,
          isMatch = isMatch,
          isActiveMatch = isActiveMatch,
          onClick = {
            if (isSelected) {
              onByteDoubleTap(byteOffset)
            } else {
              onByteClick(byteOffset)
            }
          }
        )
      } else {
        Spacer(modifier = Modifier.width(24.dp))
      }
    }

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
              fontSize = 12.sp,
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

@Composable
private fun HexByteCell(
  b: Byte,
  isSelected: Boolean,
  isHighlighted: Boolean,
  isMatch: Boolean,
  isActiveMatch: Boolean = false,
  onClick: () -> Unit,
) {
  val u = b.toInt() and 0xFF
  val hexString = "%02X".format(u)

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
    else -> Color.Transparent
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .width(24.dp)
      .height(24.dp)
      .clip(RoundedCornerShape(4.dp))
      .background(bgColor)
      .then(
        if (isActiveMatch) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(4.dp))
        else if (isSelected) Modifier.border(1.dp, Color.White, RoundedCornerShape(4.dp))
        else if (isHighlighted) Modifier.border(1.dp, NeonEmerald, RoundedCornerShape(4.dp))
        else if (isMatch) Modifier.border(1.dp, NeonAmber, RoundedCornerShape(4.dp))
        else Modifier
      )
      .clickable(onClick = onClick)
  ) {
    Text(
      text = hexString,
      style = HexByteStyle.copy(
        color = textColor,
        fontSize = 12.sp,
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
