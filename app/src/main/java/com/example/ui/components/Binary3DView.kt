package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ChangeHistory
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class Map3DMode(val label: String) {
  HEIGHTFIELD("3D Terrain Mesh"),
  POINT_CLOUD("3D Byte Space (X,Y,Z)"),
}

enum class ColorPalette3D(val label: String) {
  CYBER_NEON("Cyber Neon"),
  THERMAL("Thermal"),
  TOPOGRAPHIC("Topographic"),
  MATRIX("Matrix Green")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Binary3DView(
  data: ByteArray,
  selectedOffset: Int,
  onSelectOffset: (Int) -> Unit,
  onUpdateByte: (Int, Byte) -> Unit,
  onFillRange: (Int, Int, Byte) -> Unit,
  modifier: Modifier = Modifier,
) {
  var mode by remember { mutableStateOf(Map3DMode.HEIGHTFIELD) }
  var palette by remember { mutableStateOf(ColorPalette3D.CYBER_NEON) }

  // 3D camera angles
  var rotX by remember { mutableFloatStateOf(45f) } // pitch
  var rotY by remember { mutableFloatStateOf(35f) } // yaw
  var zoom by remember { mutableFloatStateOf(1.0f) }

  var is3DEditActive by remember { mutableStateOf(true) }
  var selected3DOffset by remember { mutableIntStateOf(selectedOffset) }

  // Grid resolution for 3D terrain: e.g. 16x16 = 256 bytes per 3D mesh
  val gridCols = 16
  val gridRows = 16
  val meshSize = gridCols * gridRows

  Surface(
    modifier = modifier.testTag("binary_3d_view"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      // Header & Controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.ViewInAr, contentDescription = null, tint = CyberCyan)
          Spacer(modifier = Modifier.width(6.dp))
          Column {
            Text(
              text = "3D BINARY MAPPING & EDITING",
              style = MaterialTheme.typography.labelSmall.copy(
                color = CyberCyan,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
              )
            )
            Text(
              text = if (mode == Map3DMode.HEIGHTFIELD) "Heightfield Topology (Height = Byte Value)" else "3D Byte Triplet Vector Cloud",
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
          }
        }

        IconButton(
          onClick = {
            rotX = 45f
            rotY = 35f
            zoom = 1.0f
          }
        ) {
          Icon(Icons.Default.Refresh, contentDescription = "Reset Camera")
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Mode chips
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          FilterChip(
            selected = mode == Map3DMode.HEIGHTFIELD,
            onClick = { mode = Map3DMode.HEIGHTFIELD },
            label = { Text("3D Mesh", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = mode == Map3DMode.POINT_CLOUD,
            onClick = { mode = Map3DMode.POINT_CLOUD },
            label = { Text("Byte Space Cloud", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.ChangeHistory, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
        }

        FilledTonalButton(
          onClick = { is3DEditActive = !is3DEditActive },
          colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (is3DEditActive) NeonEmerald.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface
          ),
          modifier = Modifier.height(32.dp).testTag("toggle_3d_edit_mode")
        ) {
          Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
          Text(if (is3DEditActive) "3D Edit: ON" else "3D Edit: OFF", fontSize = 11.sp)
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // 3D Canvas
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(260.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFF070B14))
          .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
          .pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
              change.consume()
              rotY += dragAmount.x * 0.6f
              rotX = (rotX - dragAmount.y * 0.6f).coerceIn(-80f, 80f)
            }
          }
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cx = size.width / 2f
          val cy = size.height / 2f
          val radX = Math.toRadians(rotX.toDouble())
          val radY = Math.toRadians(rotY.toDouble())

          val cosX = cos(radX).toFloat()
          val sinX = sin(radX).toFloat()
          val cosY = cos(radY).toFloat()
          val sinY = sin(radY).toFloat()

          fun project3D(x: Float, y: Float, z: Float): Offset {
            // Yaw (around Y axis)
            val x1 = x * cosY - z * sinY
            val z1 = x * sinY + z * cosY

            // Pitch (around X axis)
            val y2 = y * cosX - z1 * sinX
            val z2 = y * sinX + z1 * cosX

            // Perspective scale
            val fov = 400f * zoom
            val dist = 350f
            val scale = fov / (dist + z2).coerceAtLeast(50f)

            return Offset(cx + x1 * scale, cy + y2 * scale)
          }

          if (mode == Map3DMode.HEIGHTFIELD) {
            // Draw 3D Heightfield Mesh
            val step = 14f
            val startX = -((gridCols - 1) * step) / 2f
            val startZ = -((gridRows - 1) * step) / 2f

            val points = Array(gridRows) { Array(gridCols) { Offset.Zero } }
            val heights = Array(gridRows) { FloatArray(gridCols) }

            for (r in 0 until gridRows) {
              for (c in 0 until gridCols) {
                val byteIdx = r * gridCols + c
                val byteVal = if (byteIdx < data.size) (data[byteIdx].toInt() and 0xFF) else 0
                val h = -(byteVal / 255f) * 65f // vertical elevation
                heights[r][c] = h
                points[r][c] = project3D(startX + c * step, h, startZ + r * step)
              }
            }

            // Draw grid polygons / lines
            for (r in 0 until gridRows) {
              for (c in 0 until gridCols) {
                val p1 = points[r][c]
                val byteIdx = r * gridCols + c
                val isSelected = byteIdx == selectedOffset

                // Connect to right neighbor
                if (c + 1 < gridCols) {
                  val p2 = points[r][c + 1]
                  val color = get3DColor(heights[r][c], palette)
                  drawLine(
                    color = color.copy(alpha = 0.6f),
                    start = p1,
                    end = p2,
                    strokeWidth = 1.2f
                  )
                }

                // Connect to bottom neighbor
                if (r + 1 < gridRows) {
                  val p3 = points[r + 1][c]
                  val color = get3DColor(heights[r][c], palette)
                  drawLine(
                    color = color.copy(alpha = 0.6f),
                    start = p1,
                    end = p3,
                    strokeWidth = 1.2f
                  )
                }

                // Draw vertex dots for selected or high peaks
                if (isSelected) {
                  drawCircle(
                    color = CyberCyan,
                    radius = 5.5f,
                    center = p1
                  )
                  drawCircle(
                    color = Color.White,
                    radius = 2.5f,
                    center = p1
                  )
                }
              }
            }

            // Draw 3D Base Reference Grid
            val corner1 = project3D(startX, 0f, startZ)
            val corner2 = project3D(-startX, 0f, startZ)
            val corner3 = project3D(-startX, 0f, -startZ)
            val corner4 = project3D(startX, 0f, -startZ)

            val baseBox = Path().apply {
              moveTo(corner1.x, corner1.y)
              lineTo(corner2.x, corner2.y)
              lineTo(corner3.x, corner3.y)
              lineTo(corner4.x, corner4.y)
              close()
            }
            drawPath(baseBox, Color(0xFF1E293B), style = Stroke(width = 1.5f))

          } else {
            // Draw 3D Byte Space Cloud (Digram/Trigram Space)
            // Bounding cube in 3D: [-80..80]^3
            val b = 80f
            val c000 = project3D(-b, -b, -b)
            val c100 = project3D(b, -b, -b)
            val c110 = project3D(b, b, -b)
            val c010 = project3D(-b, b, -b)
            val c001 = project3D(-b, -b, b)
            val c101 = project3D(b, -b, b)
            val c111 = project3D(b, b, b)
            val c011 = project3D(-b, b, b)

            val cubeEdges = listOf(
              Pair(c000, c100), Pair(c100, c110), Pair(c110, c010), Pair(c010, c000),
              Pair(c001, c101), Pair(c101, c111), Pair(c111, c011), Pair(c011, c001),
              Pair(c000, c001), Pair(c100, c101), Pair(c110, c111), Pair(c010, c011)
            )
            for (edge in cubeEdges) {
              drawLine(Color(0xFF26334D), edge.first, edge.second, strokeWidth = 1f)
            }

            // Plot consecutive byte triplets (B[i], B[i+1], B[i+2])
            val maxPoints = minOf(data.size - 2, 256)
            for (i in 0 until maxPoints step 2) {
              val x = ((data[i].toInt() and 0xFF) / 255f - 0.5f) * (b * 2)
              val y = -((data[i + 1].toInt() and 0xFF) / 255f - 0.5f) * (b * 2)
              val z = ((data[i + 2].toInt() and 0xFF) / 255f - 0.5f) * (b * 2)

              val pt = project3D(x, y, z)
              val isSelected = i == selectedOffset || (i + 1) == selectedOffset

              drawCircle(
                color = if (isSelected) CyberCyan else getPointColor(data[i].toInt() and 0xFF, palette),
                radius = if (isSelected) 5f else 2.5f,
                center = pt
              )
            }
          }
        }

        // Overlay camera hint
        Text(
          text = "Drag to Rotate 3D | Zoom: %.1fx".format(zoom),
          style = MaterialTheme.typography.labelSmall.copy(
            color = Color(0xFF64748B),
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp
          ),
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(6.dp)
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      // 3D Interactive Editing Panel
      if (is3DEditActive && selectedOffset < data.size) {
        val currentByteVal = data[selectedOffset].toInt() and 0xFF
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "3D VERTEX SCULPTOR (Offset 0x%04X)".format(selectedOffset),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  color = NeonEmerald
                )
              )
              Text(
                text = "Height/Value: $currentByteVal (0x%02X)".format(currentByteVal),
                style = MaterialTheme.typography.bodySmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold,
                  color = CyberCyan
                )
              )
            }

            // Height / Value Slider
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth()
            ) {
              Text("0", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(20.dp))
              Slider(
                value = currentByteVal.toFloat(),
                onValueChange = { newVal ->
                  onUpdateByte(selectedOffset, newVal.toInt().toByte())
                },
                valueRange = 0f..255f,
                modifier = Modifier.weight(1f).testTag("slider_3d_height")
              )
              Text("255", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp))
            }

            // 3D Sculpting tools
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              FilledTonalButton(
                onClick = {
                  // 3D Smooth: Average with adjacent neighbors
                  val prev = if (selectedOffset > 0) data[selectedOffset - 1].toInt() and 0xFF else currentByteVal
                  val next = if (selectedOffset + 1 < data.size) data[selectedOffset + 1].toInt() and 0xFF else currentByteVal
                  val smoothed = ((prev + currentByteVal + next) / 3).toByte()
                  onUpdateByte(selectedOffset, smoothed)
                },
                modifier = Modifier.height(30.dp)
              ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.height(12.dp).padding(end = 4.dp))
                Text("Smooth 3D", fontSize = 10.sp)
              }

              FilledTonalButton(
                onClick = {
                  // Invert 3D height
                  val inverted = (255 - currentByteVal).toByte()
                  onUpdateByte(selectedOffset, inverted)
                },
                modifier = Modifier.height(30.dp)
              ) {
                Text("Invert Height", fontSize = 10.sp)
              }

              FilledTonalButton(
                onClick = {
                  // Peak
                  onUpdateByte(selectedOffset, 0xFF.toByte())
                },
                modifier = Modifier.height(30.dp)
              ) {
                Text("Set Peak (0xFF)", fontSize = 10.sp)
              }

              FilledTonalButton(
                onClick = {
                  // Floor
                  onUpdateByte(selectedOffset, 0x00.toByte())
                },
                modifier = Modifier.height(30.dp)
              ) {
                Text("Flatten (0x00)", fontSize = 10.sp)
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Palettes & Zoom
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          ColorPalette3D.values().forEach { pal ->
            FilterChip(
              selected = palette == pal,
              onClick = { palette = pal },
              label = { Text(pal.label, fontSize = 9.sp) },
              modifier = Modifier.height(26.dp)
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          TextButton(onClick = { zoom = (zoom - 0.2f).coerceAtLeast(0.4f) }) {
            Text("-", fontWeight = FontWeight.Bold)
          }
          TextButton(onClick = { zoom = (zoom + 0.2f).coerceAtMost(2.5f) }) {
            Text("+", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

private fun get3DColor(height: Float, palette: ColorPalette3D): Color {
  // height is 0 to -65
  val norm = (-height / 65f).coerceIn(0f, 1f)
  return when (palette) {
    ColorPalette3D.CYBER_NEON -> {
      when {
        norm < 0.25f -> Color(0xFF00B4D8)
        norm < 0.5f -> Color(0xFF00F5D4)
        norm < 0.75f -> Color(0xFFA855F7)
        else -> Color(0xFFF43F5E)
      }
    }
    ColorPalette3D.THERMAL -> {
      when {
        norm < 0.25f -> Color(0xFF3B82F6)
        norm < 0.5f -> Color(0xFF10B981)
        norm < 0.75f -> Color(0xFFF59E0B)
        else -> Color(0xFFEF4444)
      }
    }
    ColorPalette3D.TOPOGRAPHIC -> {
      when {
        norm < 0.2f -> Color(0xFF1E3A8A)
        norm < 0.5f -> Color(0xFF059669)
        norm < 0.8f -> Color(0xFFD97706)
        else -> Color(0xFFF8FAFC)
      }
    }
    ColorPalette3D.MATRIX -> {
      Color(
        red = (norm * 0.1f),
        green = 0.4f + norm * 0.6f,
        blue = (norm * 0.2f)
      )
    }
  }
}

private fun getPointColor(byteVal: Int, palette: ColorPalette3D): Color {
  val norm = byteVal / 255f
  return when (palette) {
    ColorPalette3D.CYBER_NEON -> if (norm > 0.5f) Color(0xFF00E5FF) else Color(0xFFA855F7)
    ColorPalette3D.THERMAL -> if (norm > 0.5f) Color(0xFFEF4444) else Color(0xFF3B82F6)
    ColorPalette3D.TOPOGRAPHIC -> if (norm > 0.5f) Color(0xFF10B981) else Color(0xFF38BDF8)
    ColorPalette3D.MATRIX -> Color(0xFF22C55E)
  }
}
