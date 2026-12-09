package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TableSelectionRange
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class SurfaceCameraPreset(val label: String, val pitchDeg: Float, val yawDeg: Float) {
  ISOMETRIC("Iso 3D", 38f, 40f),
  FRONT("RPM Curve", 10f, 0f),
  SIDE("Load Slice", 10f, 90f),
  TOP_DOWN("Top Map", 84f, 0f),
}

private data class ProjectedVertex(
  val screen: Offset,
  val depth: Float,
  val norm: Float,
)

private data class SurfaceQuad(
  val r: Int,
  val c: Int,
  val v00: ProjectedVertex,
  val v01: ProjectedVertex,
  val v11: ProjectedVertex,
  val v10: ProjectedVertex,
  val avgDepth: Float,
  val avgNorm: Float,
  val isSelectedBlock: Boolean,
)

/**
 * Interactive Shaded 3D Engine Calibration Surface Map Canvas.
 * Supports multi-touch pinch-to-zoom, single-finger 3D orbit rotation,
 * desktop scroll-wheel zoom, camera presets, solid+wireframe shading,
 * and tap-to-inspect 3D vertices.
 */
@Composable
fun CalibrationSurface3DCanvas(
  matrix: List<List<Double>>,
  rowLabels: List<String>,
  colLabels: List<String>,
  unitLabel: String,
  rowAxisTitle: String = "RPM",
  colAxisTitle: String = "MAP kPa",
  selection: TableSelectionRange = TableSelectionRange(),
  palette: ColorPalette3D = ColorPalette3D.THERMAL,
  decimalPrecision: Int = 1,
  onSelectCell: (row: Int, col: Int) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val rows = matrix.size
  val cols = matrix.firstOrNull()?.size ?: 0
  if (rows < 2 || cols < 2) {
    Surface(
      modifier = modifier.fillMaxWidth().height(160.dp),
      shape = RoundedCornerShape(10.dp),
      color = Color(0xFF070B14),
      border = BorderStroke(1.dp, Color(0xFF1E293B))
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
          text = "3D Surface Mapping requires at least a 2×2 calibration matrix.",
          color = Color(0xFF94A3B8),
          fontSize = 12.sp
        )
      }
    }
    return
  }

  var rotX by remember { mutableFloatStateOf(SurfaceCameraPreset.ISOMETRIC.pitchDeg) }
  var rotY by remember { mutableFloatStateOf(SurfaceCameraPreset.ISOMETRIC.yawDeg) }
  var zoom by remember { mutableFloatStateOf(1.1f) }
  var panOffset by remember { mutableStateOf(Offset.Zero) }
  var showSolidFill by remember { mutableStateOf(true) }
  var showWireframe by remember { mutableStateOf(true) }
  var zExaggeration by remember { mutableFloatStateOf(1.0f) }

  val prec = decimalPrecision.coerceIn(0, 3)
  val allValues = remember(matrix) { matrix.flatten() }
  val minVal = remember(allValues) { allValues.minOrNull() ?: 0.0 }
  val maxVal = remember(allValues, minVal) {
    (allValues.maxOrNull() ?: 100.0).let { if (it <= minVal) minVal + 1.0 else it }
  }
  val range = maxVal - minVal

  val safeRow = selection.activeRow.coerceIn(0, rows - 1)
  val safeCol = selection.activeCol.coerceIn(0, cols - 1)
  val activeValue = matrix.getOrNull(safeRow)?.getOrNull(safeCol) ?: minVal

  // Store projected vertex screen points for hit testing on tap
  val lastProjected = remember(rows, cols) {
    Array(rows) { Array(cols) { Offset.Zero } }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(Color(0xFF070B14))
      .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
      .padding(10.dp)
      .testTag("calibration_surface_3d_canvas")
  ) {
    // Camera Presets & Shading Controls Strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      SurfaceCameraPreset.entries.forEach { preset ->
        val isNearPreset = kotlin.math.abs(rotX - preset.pitchDeg) < 4f &&
          kotlin.math.abs(((rotY % 360f) + 360f) % 360f - ((preset.yawDeg % 360f) + 360f) % 360f) < 6f
        FilterChip(
          selected = isNearPreset,
          onClick = {
            rotX = preset.pitchDeg
            rotY = preset.yawDeg
            panOffset = Offset.Zero
          },
          label = { Text(preset.label, fontSize = 10.sp) },
          modifier = Modifier.height(28.dp).testTag("preset_3d_${preset.name.lowercase()}")
        )
      }

      FilterChip(
        selected = showSolidFill,
        onClick = { showSolidFill = !showSolidFill },
        label = { Text("Solid", fontSize = 10.sp) },
        leadingIcon = { Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.height(12.dp)) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan.copy(alpha = 0.22f)),
        modifier = Modifier.height(28.dp).testTag("toggle_3d_solid_fill")
      )

      FilterChip(
        selected = showWireframe,
        onClick = { showWireframe = !showWireframe },
        label = { Text("Mesh", fontSize = 10.sp) },
        leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.height(12.dp)) },
        modifier = Modifier.height(28.dp).testTag("toggle_3d_wireframe")
      )

      FilterChip(
        selected = zExaggeration > 1.05f,
        onClick = {
          zExaggeration = when {
            zExaggeration < 1.3f -> 1.5f
            zExaggeration < 1.8f -> 2.0f
            else -> 1.0f
          }
        },
        label = { Text("Z ×%.1f".format(zExaggeration), fontSize = 10.sp) },
        modifier = Modifier.height(28.dp).testTag("toggle_3d_z_scale")
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Interactive 3D Viewport
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(280.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(Color(0xFF04070D))
        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
        .pointerInput(rows, cols) {
          awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
              val event = awaitPointerEvent()
              if (event.type == PointerEventType.Scroll) {
                val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                if (dy != 0f) {
                  zoom = (zoom - dy * 0.14f).coerceIn(0.45f, 3.0f)
                  event.changes.forEach { it.consume() }
                }
              } else {
                val pressedCount = event.changes.count { it.pressed }
                if (pressedCount >= 2) {
                  val zoomChange = event.calculateZoom()
                  val panChange = event.calculatePan()
                  if (zoomChange != 1f || panChange.getDistance() > 1f) {
                    zoom = (zoom * zoomChange).coerceIn(0.45f, 3.0f)
                    panOffset = Offset(
                      x = (panOffset.x + panChange.x).coerceIn(-220f, 220f),
                      y = (panOffset.y + panChange.y).coerceIn(-160f, 160f)
                    )
                    event.changes.forEach { it.consume() }
                  }
                } else if (pressedCount == 1) {
                  val drag = event.calculatePan()
                  if (drag.getDistance() > 1.5f) {
                    rotY += drag.x * 0.55f
                    rotX = (rotX - drag.y * 0.55f).coerceIn(4f, 88f)
                    event.changes.forEach { it.consume() }
                  }
                }
              }
            } while (event.changes.any { it.pressed })
          }
        }
        .pointerInput(rows, cols, rotX, rotY, zoom, panOffset) {
          detectTapGestures { tapOffset ->
            var bestR = -1
            var bestC = -1
            var bestDist = 42f
            for (r in 0 until rows) {
              for (c in 0 until cols) {
                val p = lastProjected[r][c]
                val d = hypot(p.x - tapOffset.x, p.y - tapOffset.y)
                if (d < bestDist) {
                  bestDist = d
                  bestR = r
                  bestC = c
                }
              }
            }
            if (bestR in 0 until rows && bestC in 0 until cols) {
              onSelectCell(bestR, bestC)
            }
          }
        }
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f + panOffset.x
        val cy = size.height / 2f + 22f + panOffset.y
        val radX = Math.toRadians(rotX.toDouble())
        val radY = Math.toRadians(rotY.toDouble())

        val cosX = cos(radX).toFloat()
        val sinX = sin(radX).toFloat()
        val cosY = cos(radY).toFloat()
        val sinY = sin(radY).toFloat()

        val spanSize = 180f
        val stepX = spanSize / (cols - 1).coerceAtLeast(1)
        val stepZ = spanSize / (rows - 1).coerceAtLeast(1)
        val startX = -spanSize / 2f
        val startZ = -spanSize / 2f
        val maxHeight = 82f * zExaggeration

        fun project(x: Float, y: Float, z: Float): Pair<Offset, Float> {
          val x1 = x * cosY - z * sinY
          val z1 = x * sinY + z * cosY
          val y2 = y * cosX - z1 * sinX
          val z2 = y * sinX + z1 * cosX

          val fov = 410f * zoom
          val dist = 370f
          val scale = fov / (dist + z2).coerceAtLeast(60f)
          return Offset(cx + x1 * scale, cy + y2 * scale) to z2
        }

        // Draw base reference dyno floor outline & grid lines
        val floorCorners = listOf(
          project(startX, 0f, startZ).first,
          project(startX + spanSize, 0f, startZ).first,
          project(startX + spanSize, 0f, startZ + spanSize).first,
          project(startX, 0f, startZ + spanSize).first,
        )
        val floorPath = Path().apply {
          moveTo(floorCorners[0].x, floorCorners[0].y)
          lineTo(floorCorners[1].x, floorCorners[1].y)
          lineTo(floorCorners[2].x, floorCorners[2].y)
          lineTo(floorCorners[3].x, floorCorners[3].y)
          close()
        }
        drawPath(floorPath, color = Color(0xFF0A1222), style = Fill)
        drawPath(floorPath, color = Color(0xFF283548), style = Stroke(width = 1.6f))

        // Subtle floor grid subdivisions
        for (i in 1 until 4) {
          val t = i / 4f
          val gx = startX + spanSize * t
          val gz = startZ + spanSize * t
          drawLine(
            color = Color(0xFF152033),
            start = project(gx, 0f, startZ).first,
            end = project(gx, 0f, startZ + spanSize).first,
            strokeWidth = 1f
          )
          drawLine(
            color = Color(0xFF152033),
            start = project(startX, 0f, gz).first,
            end = project(startX + spanSize, 0f, gz).first,
            strokeWidth = 1f
          )
        }

        // Draw Z-Axis elevation pole at front-left origin corner
        val zBottom = project(startX, 0f, startZ).first
        val zTop = project(startX, -maxHeight, startZ).first
        drawLine(
          color = CyberCyan.copy(alpha = 0.7f),
          start = zBottom,
          end = zTop,
          strokeWidth = 2f
        )

        // Precompute projected vertices for the entire matrix
        val vertices = Array(rows) { r ->
          Array(cols) { c ->
            val v = matrix.getOrNull(r)?.getOrNull(c) ?: minVal
            val norm = ((v - minVal) / range).toFloat().coerceIn(0f, 1f)
            val yWorld = -norm * maxHeight
            val (screenPt, depth) = project(startX + c * stepX, yWorld, startZ + r * stepZ)
            lastProjected[r][c] = screenPt
            ProjectedVertex(screenPt, depth, norm)
          }
        }

        // Build quads & depth-sort back-to-front (Painter's algorithm)
        val quads = ArrayList<SurfaceQuad>((rows - 1) * (cols - 1))
        for (r in 0 until rows - 1) {
          for (c in 0 until cols - 1) {
            val v00 = vertices[r][c]
            val v01 = vertices[r][c + 1]
            val v11 = vertices[r + 1][c + 1]
            val v10 = vertices[r + 1][c]
            val avgDepth = (v00.depth + v01.depth + v11.depth + v10.depth) / 4f
            val avgNorm = (v00.norm + v01.norm + v11.norm + v10.norm) / 4f
            val isSelectedBlock = selection.isMultiCell && (
              selection.contains(r, c) ||
                selection.contains(r, c + 1) ||
                selection.contains(r + 1, c) ||
                selection.contains(r + 1, c + 1)
              )
            quads.add(SurfaceQuad(r, c, v00, v01, v11, v10, avgDepth, avgNorm, isSelectedBlock))
          }
        }

        // Larger depth (z2) is farther from camera in perspective scale = fov / (dist + z2)
        quads.sortByDescending { it.avgDepth }

        for (q in quads) {
          val quadPath = Path().apply {
            moveTo(q.v00.screen.x, q.v00.screen.y)
            lineTo(q.v01.screen.x, q.v01.screen.y)
            lineTo(q.v11.screen.x, q.v11.screen.y)
            lineTo(q.v10.screen.x, q.v10.screen.y)
            close()
          }

          val baseColor = surfaceElevationColor(q.avgNorm, palette)
          if (showSolidFill) {
            // Directional lighting modulation from corner gradient
            val slopeBias = ((q.v11.norm - q.v00.norm) * 0.25f).coerceIn(-0.18f, 0.22f)
            val fillAlpha = (0.72f + slopeBias).coerceIn(0.45f, 0.94f)
            val fillColor = if (q.isSelectedBlock) {
              NeonAmber.copy(alpha = 0.65f)
            } else {
              baseColor.copy(alpha = fillAlpha)
            }
            drawPath(quadPath, color = fillColor, style = Fill)
          }

          if (showWireframe || q.isSelectedBlock) {
            drawPath(
              quadPath,
              color = when {
                q.isSelectedBlock -> NeonAmber
                showSolidFill -> Color(0xFF070B14).copy(alpha = 0.65f)
                else -> baseColor.copy(alpha = 0.9f)
              },
              style = Stroke(width = if (q.isSelectedBlock) 2.2f else if (showSolidFill) 1.1f else 1.5f)
            )
          }
        }

        // Drop projection stem & highlight reticle for active selected vertex
        val selV = vertices[safeRow][safeCol]
        val selFloorPt = project(startX + safeCol * stepX, 0f, startZ + safeRow * stepZ).first
        drawLine(
          color = CyberCyan.copy(alpha = 0.8f),
          start = selFloorPt,
          end = selV.screen,
          strokeWidth = 1.6f
        )
        drawCircle(color = Color.White, radius = 6.5f, center = selV.screen)
        drawCircle(color = CyberCyan, radius = 4.2f, center = selV.screen)
      }

      // Top-left active vertex inspection HUD
      Box(
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(8.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xCC090E1A))
          .border(1.dp, CyberCyan.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
          .padding(horizontal = 8.dp, vertical = 5.dp)
      ) {
        val rowLbl = rowLabels.getOrElse(safeRow) { "R$safeRow" }
        val colLbl = colLabels.getOrElse(safeCol) { "C$safeCol" }
        Column {
          Text(
            text = "$rowAxisTitle $rowLbl × $colAxisTitle $colLbl",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              color = CyberCyan,
              fontWeight = FontWeight.Bold
            )
          )
          Text(
            text = "%.${prec}f %s (Min %.${prec}f / Peak %.${prec}f)".format(
              activeValue,
              unitLabel,
              minVal,
              maxVal
            ).trim(),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              color = Color.White
            )
          )
        }
      }

      // Top-right Zoom & Reset Overlay Controls (48dp accessible hit targets)
      Row(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(4.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xAA090E1A)),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = { zoom = (zoom - 0.2f).coerceIn(0.45f, 3.0f) },
          modifier = Modifier.testTag("surface_3d_zoom_out")
        ) {
          Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out 3D Surface", tint = CyberCyan)
        }
        Text(
          text = "%.1fx".format(zoom),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            color = Color.White,
            fontWeight = FontWeight.Bold
          )
        )
        IconButton(
          onClick = { zoom = (zoom + 0.2f).coerceIn(0.45f, 3.0f) },
          modifier = Modifier.testTag("surface_3d_zoom_in")
        ) {
          Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In 3D Surface", tint = CyberCyan)
        }
        IconButton(
          onClick = {
            rotX = SurfaceCameraPreset.ISOMETRIC.pitchDeg
            rotY = SurfaceCameraPreset.ISOMETRIC.yawDeg
            zoom = 1.1f
            panOffset = Offset.Zero
            zExaggeration = 1.0f
          },
          modifier = Modifier.testTag("surface_3d_reset_camera")
        ) {
          Icon(Icons.Default.Refresh, contentDescription = "Reset 3D Camera", tint = NeonAmber)
        }
      }

      // Bottom hint strip
      Row(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .background(Color(0x9904070D))
          .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Drag: Rotate • Pinch / Wheel: Zoom • Tap Peak: Inspect",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            color = Color(0xFF94A3B8)
          )
        )
        Text(
          text = "Pitch %.0f° • Yaw %.0f°".format(rotX, ((rotY % 360f) + 360f) % 360f),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            color = NeonEmerald
          )
        )
      }
    }
  }
}

private fun surfaceElevationColor(norm: Float, palette: ColorPalette3D): Color {
  val t = norm.coerceIn(0f, 1f)
  return when (palette) {
    ColorPalette3D.THERMAL -> {
      when {
        t < 0.25f -> Color(0xFF1D4ED8) // Cool Blue
        t < 0.50f -> Color(0xFF10B981) // Emerald Mid
        t < 0.75f -> Color(0xFFF59E0B) // Warm Amber
        else -> Color(0xFFEF4444)      // Peak Crimson
      }
    }
    ColorPalette3D.CYBER_NEON -> {
      when {
        t < 0.25f -> Color(0xFF0284C7)
        t < 0.50f -> Color(0xFF00E5FF)
        t < 0.75f -> Color(0xFFA855F7)
        else -> Color(0xFFF43F5E)
      }
    }
    ColorPalette3D.TOPOGRAPHIC -> {
      when {
        t < 0.25f -> Color(0xFF1E3A8A)
        t < 0.55f -> Color(0xFF059669)
        t < 0.82f -> Color(0xFFD97706)
        else -> Color(0xFFF8FAFC)
      }
    }
    ColorPalette3D.MATRIX -> {
      Color(
        red = (t * 0.15f),
        green = 0.35f + t * 0.65f,
        blue = (t * 0.22f)
      )
    }
  }
}
