package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.WinOlsDiffDisplayMode
import com.example.model.WinOlsEngine
import com.example.model.WinOlsWordFormat
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * WinOLS-style 2D Hex-Curve Oscilloscope Waveform Canvas.
 * Renders decoded numeric traces (`8b`, `16b LoHi/HiLo`, `F32`), dashed Original
 * baseline trace + delta shading when modified, column-width period markers,
 * pinch/wheel horizontal zoom, and interactive tap/drag cursor synchronization.
 */
@Composable
fun WinOls2DCurveCanvas(
  data: ByteArray,
  baselineData: ByteArray,
  selectedOffset: Int,
  wordFormat: WinOlsWordFormat,
  diffMode: WinOlsDiffDisplayMode,
  columnsPerRow: Int,
  highlightedRange: IntRange?,
  onSelectOffset: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val wordSize = wordFormat.byteSize.coerceAtLeast(1)
  val totalWords = if (data.size >= wordSize) data.size / wordSize else 0

  var visibleWords by remember { mutableIntStateOf(96) }

  val clampedVisible = visibleWords.coerceIn(24, minOf(512, maxOf(24, totalWords)))
  val selectedWordIdx = (selectedOffset / wordSize).coerceIn(0, maxOf(0, totalWords - 1))
  val halfWindow = clampedVisible / 2
  val maxStartWord = maxOf(0, totalWords - clampedVisible)
  val startWord = (selectedWordIdx - halfWindow).coerceIn(0, maxStartWord)
  val endWord = minOf(totalWords, startWord + clampedVisible)

  val windowValues = remember(data, startWord, endWord, wordFormat, diffMode, baselineData) {
    val cur = DoubleArray(maxOf(0, endWord - startWord))
    val orig = DoubleArray(cur.size)
    for (i in cur.indices) {
      val byteOff = (startWord + i) * wordSize
      val cVal = WinOlsEngine.readWordRaw(data, byteOff, wordFormat)
      val oVal = if (byteOff + wordSize <= baselineData.size) {
        WinOlsEngine.readWordRaw(baselineData, byteOff, wordFormat)
      } else {
        cVal
      }
      cur[i] = cVal
      orig[i] = oVal
    }
    cur to orig
  }

  val curArr = windowValues.first
  val origArr = windowValues.second
  val currentSelectedVal = if (selectedOffset + wordSize <= data.size) {
    WinOlsEngine.readWordRaw(data, selectedOffset, wordFormat)
  } else 0.0
  val origSelectedVal = if (selectedOffset + wordSize <= baselineData.size) {
    WinOlsEngine.readWordRaw(baselineData, selectedOffset, wordFormat)
  } else currentSelectedVal
  val deltaSelected = currentSelectedVal - origSelectedVal

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.background)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
  ) {
    // HUD Bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = 10.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "2D HEX-CURVE  •  ${wordFormat.shortLabel}  •  Col=${columnsPerRow}  •  Span=${endWord - startWord} pts",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = CyberCyan
          ),
          maxLines = 1
        )
        val deltaText = when {
          abs(deltaSelected) < 1e-6 -> "ORIG"
          deltaSelected > 0 -> "+${WinOlsEngine.formatWordValue(deltaSelected, wordFormat)}"
          else -> WinOlsEngine.formatWordValue(deltaSelected, wordFormat)
        }
        Text(
          text = "Cursor 0x%04X  |  Cur: %s  |  Orig: %s  |  Δ: %s".format(
            Locale.US,
            selectedOffset,
            WinOlsEngine.formatWordValue(currentSelectedVal, wordFormat),
            WinOlsEngine.formatWordValue(origSelectedVal, wordFormat),
            deltaText,
          ),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = if (abs(deltaSelected) > 1e-6) NeonAmber else MaterialTheme.colorScheme.onSurfaceVariant
          ),
          maxLines = 1
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = { visibleWords = (visibleWords * 0.75f).roundToInt().coerceIn(24, 512) },
          modifier = Modifier.testTag("winols_curve_zoom_in")
        ) {
          Icon(
            Icons.Default.ZoomIn,
            contentDescription = "Zoom In 2D Curve",
            tint = CyberCyan
          )
        }
        IconButton(
          onClick = { visibleWords = (visibleWords * 1.33f).roundToInt().coerceIn(24, 512) },
          modifier = Modifier.testTag("winols_curve_zoom_out")
        ) {
          Icon(
            Icons.Default.ZoomOut,
            contentDescription = "Zoom Out 2D Curve",
            tint = CyberCyan
          )
        }
      }
    }

    // Curve Canvas
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(175.dp)
        .background(MaterialTheme.colorScheme.background)
        .testTag("winols_2d_curve_canvas")
        .pointerInput(Unit) {
          awaitPointerEventScope {
            while (true) {
              val event = awaitPointerEvent()
              if (event.type == PointerEventType.Scroll) {
                val scrollY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                if (scrollY != 0f) {
                  val factor = if (scrollY > 0f) 1.15f else 0.85f
                  visibleWords = (visibleWords * factor).roundToInt().coerceIn(24, 512)
                }
              }
            }
          }
        }
        .pointerInput(startWord, curArr.size, wordSize, data.size) {
          detectTapGestures { pos ->
            if (curArr.isNotEmpty() && size.width > 0) {
              val relX = (pos.x / size.width.toFloat()).coerceIn(0f, 0.9999f)
              val idx = (relX * curArr.size).toInt().coerceIn(0, curArr.size - 1)
              val off = ((startWord + idx) * wordSize).coerceIn(0, maxOf(0, data.size - 1))
              onSelectOffset(off)
            }
          }
        }
        .pointerInput(startWord, curArr.size, wordSize, data.size) {
          detectDragGestures { change, _ ->
            change.consume()
            if (curArr.isNotEmpty() && size.width > 0) {
              val relX = (change.position.x / size.width.toFloat()).coerceIn(0f, 0.9999f)
              val idx = (relX * curArr.size).toInt().coerceIn(0, curArr.size - 1)
              val off = ((startWord + idx) * wordSize).coerceIn(0, maxOf(0, data.size - 1))
              onSelectOffset(off)
            }
          }
        }
        .pointerInput(Unit) {
          detectTransformGestures { _, _, zoom, _ ->
            if (zoom != 1f) {
              visibleWords = (visibleWords / zoom).roundToInt().coerceIn(24, 512)
            }
          }
        }
    ) {
      Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 10.dp)) {
        if (curArr.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val count = curArr.size
        val stepX = if (count > 1) w / (count - 1).toFloat() else w

        // Determine scaling min/max
        var minV = Double.POSITIVE_INFINITY
        var maxV = Double.NEGATIVE_INFINITY
        for (i in 0 until count) {
          val v1 = curArr[i]
          val v2 = origArr[i]
          if (v1 < minV) minV = v1
          if (v2 < minV) minV = v2
          if (v1 > maxV) maxV = v1
          if (v2 > maxV) maxV = v2
        }
        if (!minV.isFinite() || !maxV.isFinite() || abs(maxV - minV) < 1.0) {
          val range = WinOlsEngine.maxFormatRange(wordFormat)
          minV = range.start
          maxV = range.endInclusive
        } else {
          val pad = (maxV - minV) * 0.08
          minV -= pad
          maxV += pad
        }
        val span = (maxV - minV).coerceAtLeast(1.0)

        fun yFor(value: Double): Float {
          val norm = ((value - minV) / span).toFloat().coerceIn(0f, 1f)
          return h - (norm * h)
        }

        // Highlight active WinOLS map range band if visible
        if (highlightedRange != null) {
          val firstWordInRange = (highlightedRange.first / wordSize) - startWord
          val lastWordInRange = (highlightedRange.last / wordSize) - startWord
          if (lastWordInRange >= 0 && firstWordInRange < count) {
            val rx0 = (firstWordInRange.coerceAtLeast(0)) * stepX
            val rx1 = (lastWordInRange.coerceAtMost(count - 1)) * stepX
            drawRect(
              color = NeonAmber.copy(alpha = 0.09f),
              topLeft = Offset(rx0, 0f),
              size = androidx.compose.ui.geometry.Size((rx1 - rx0).coerceAtLeast(4f), h)
            )
          }
        }

        // Horizontal reference grid lines
        for (g in 1..3) {
          val gy = h * (g / 4f)
          drawLine(
            color = Color.White.copy(alpha = 0.07f),
            start = Offset(0f, gy),
            end = Offset(w, gy),
            strokeWidth = 1f
          )
        }

        // Column-width alignment markers (`Col Width -1/+1` period boundaries)
        val period = columnsPerRow.coerceAtLeast(2)
        for (i in 0 until count) {
          val absWord = startWord + i
          if (absWord % period == 0) {
            val x = i * stepX
            drawLine(
              color = CyberCyan.copy(alpha = 0.18f),
              start = Offset(x, 0f),
              end = Offset(x, h),
              strokeWidth = 1f,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
            )
          }
        }

        // Delta vertical shading bars where Current != Original
        for (i in 0 until count) {
          val d = curArr[i] - origArr[i]
          if (abs(d) > 1e-6) {
            val x = i * stepX
            val yCur = yFor(curArr[i])
            val yOrig = yFor(origArr[i])
            val deltaColor = if (d > 0) NeonEmerald.copy(alpha = 0.45f) else NeonRose.copy(alpha = 0.45f)
            drawLine(
              color = deltaColor,
              start = Offset(x, yOrig),
              end = Offset(x, yCur),
              strokeWidth = 3f
            )
          }
        }

        // Original Baseline dashed ghost trace
        val origPath = Path()
        for (i in 0 until count) {
          val x = i * stepX
          val y = yFor(origArr[i])
          if (i == 0) origPath.moveTo(x, y) else origPath.lineTo(x, y)
        }
        drawPath(
          path = origPath,
          color = Color(0xFF94A3B8).copy(alpha = 0.7f),
          style = Stroke(
            width = 1.6f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f)
          )
        )

        // Active Current trace
        val curPath = Path()
        for (i in 0 until count) {
          val x = i * stepX
          val y = yFor(curArr[i])
          if (i == 0) curPath.moveTo(x, y) else curPath.lineTo(x, y)
        }
        drawPath(
          path = curPath,
          color = CyberCyan,
          style = Stroke(width = 2.4f, cap = StrokeCap.Round)
        )

        // Selected Cursor Crosshair
        val relSel = (selectedWordIdx - startWord)
        if (relSel in 0 until count) {
          val cx = relSel * stepX
          val cy = yFor(curArr[relSel])
          drawLine(
            color = NeonAmber.copy(alpha = 0.85f),
            start = Offset(cx, 0f),
            end = Offset(cx, h),
            strokeWidth = 1.6f
          )
          drawCircle(
            color = NeonAmber,
            radius = 5.5f,
            center = Offset(cx, cy)
          )
        }
      }

      // Legend Overlay
      Surface(
        color = Color(0xCC0B1120),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(6.dp)
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("━ Cur", color = CyberCyan, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
          Text("╌ Orig", color = Color(0xFF94A3B8), fontSize = 9.sp, fontFamily = FontFamily.Monospace)
          Text("│ Col=$columnsPerRow", color = NeonAmber, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        }
      }
    }
  }
}
