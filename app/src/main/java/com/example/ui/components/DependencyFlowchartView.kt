package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CalibrationLogicEngine
import com.example.model.PhysicalUnitMode
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class CalibrationGraphNode(
  val id: String,
  val title: String,
  val code: String,
  val address: Int,
  val unitMode: PhysicalUnitMode,
  val normX: Float,
  val normY: Float,
  val accentColor: Color,
  val roleSummary: String,
)

data class CalibrationGraphEdge(
  val fromId: String,
  val toId: String,
  val relationLabel: String,
  val weight: Double,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DependencyFlowchartView(
  data: ByteArray,
  onJumpToOffset: (Int) -> Unit,
  onApplyDelta: (offset: Int, newByte: Byte, description: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val initialNodes = remember {
    listOf(
      CalibrationGraphNode(
        id = "rpm_load",
        title = "RPM / MAP Load",
        code = "AXIS",
        address = 0x00D0,
        unitMode = PhysicalUnitMode.PERCENTAGE,
        normX = 0.14f,
        normY = 0.28f,
        accentColor = CyberCyan,
        roleSummary = "Master engine speed & manifold pressure breakpoints driving airmass lookups.",
      ),
      CalibrationGraphNode(
        id = "main_ve",
        title = "Main VE (B0101)",
        code = "VE%",
        address = 0x0040,
        unitMode = PhysicalUnitMode.VE_PERCENT,
        normX = 0.36f,
        normY = 0.22f,
        accentColor = NeonEmerald,
        roleSummary = "Speed-density volumetric efficiency surface determining cylinder airmass.",
      ),
      CalibrationGraphNode(
        id = "boost_target",
        title = "Boost Target",
        code = "BST",
        address = 0x0430,
        unitMode = PhysicalUnitMode.BOOST_KPA,
        normX = 0.36f,
        normY = 0.54f,
        accentColor = NeonPurple,
        roleSummary = "Commanded manifold absolute boost target fed into WGDC closed-loop PID.",
      ),
      CalibrationGraphNode(
        id = "egt_temp",
        title = "EGT Protection",
        code = "EGT",
        address = 0x0384,
        unitMode = PhysicalUnitMode.EGT_CELSIUS,
        normX = 0.36f,
        normY = 0.82f,
        accentColor = NeonRose,
        roleSummary = "Logarithmic exhaust gas thermocouple safety enrichment & boost taper trigger.",
      ),
      CalibrationGraphNode(
        id = "air_mass",
        title = "Cylinder Air Mass",
        code = "AIR",
        address = 0x00D8,
        unitMode = PhysicalUnitMode.PERCENTAGE,
        normX = 0.60f,
        normY = 0.32f,
        accentColor = CyberCyan,
        roleSummary = "Blended MAF + Speed-Density predicted charge mass per combustion event.",
      ),
      CalibrationGraphNode(
        id = "target_afr",
        title = "Target AFR / λ",
        code = "AFR",
        address = 0x0110,
        unitMode = PhysicalUnitMode.AFR,
        normX = 0.60f,
        normY = 0.70f,
        accentColor = NeonAmber,
        roleSummary = "Commanded open-loop & Power Enrichment equivalence ratio target.",
      ),
      CalibrationGraphNode(
        id = "inj_pw",
        title = "Injector PW",
        code = "INJ",
        address = 0x0170,
        unitMode = PhysicalUnitMode.PERCENTAGE,
        normX = 0.80f,
        normY = 0.56f,
        accentColor = NeonAmber,
        roleSummary = "Computed injector pulsewidth after Flow Rate & Voltage deadtime compensation.",
      ),
      CalibrationGraphNode(
        id = "spark_hi",
        title = "High-Octane Spark",
        code = "IGN",
        address = 0x01A0,
        unitMode = PhysicalUnitMode.TIMING_ADVANCE_DEG,
        normX = 0.80f,
        normY = 0.22f,
        accentColor = NeonEmerald,
        roleSummary = "Primary MBT/knock-limited ignition timing advance (B5913) indexed by Air Mass.",
      ),
      CalibrationGraphNode(
        id = "torque_lim",
        title = "Delivered Torque",
        code = "TQ",
        address = 0x0470,
        unitMode = PhysicalUnitMode.TORQUE_NM,
        normX = 0.90f,
        normY = 0.80f,
        accentColor = NeonPurple,
        roleSummary = "Virtual brake torque ceiling gating shift pressure, ETC throttle & spark cut.",
      ),
    )
  }

  var edges by remember {
    mutableStateOf(
      listOf(
        CalibrationGraphEdge("rpm_load", "main_ve", "RPM × MAP lookup", 1.0),
        CalibrationGraphEdge("rpm_load", "boost_target", "Load request", 0.85),
        CalibrationGraphEdge("main_ve", "air_mass", "VE × MAP", 1.0),
        CalibrationGraphEdge("boost_target", "air_mass", "Density ratio", 0.75),
        CalibrationGraphEdge("air_mass", "target_afr", "PE enrich gate", 0.65),
        CalibrationGraphEdge("egt_temp", "target_afr", "EGT cooling (+fuel)", 0.55),
        CalibrationGraphEdge("target_afr", "inj_pw", "AirMass / AFR", 1.0),
        CalibrationGraphEdge("air_mass", "spark_hi", "g/cyl index", 0.9),
        CalibrationGraphEdge("spark_hi", "torque_lim", "Timing efficiency", 0.8),
        CalibrationGraphEdge("inj_pw", "torque_lim", "Thermal load", 0.7),
      )
    )
  }

  var selectedNodeId by remember { mutableStateOf("main_ve") }
  var ripplePercent by remember { mutableFloatStateOf(0f) }
  var showLinkMenu by remember { mutableStateOf(false) }

  val selectedNode = initialNodes.firstOrNull { it.id == selectedNodeId } ?: initialNodes.first()
  val textMeasurer = rememberTextMeasurer()

  // Compute downstream ripple impacts from selected node using BFS
  val impactedWeights = remember(selectedNodeId, edges) {
    val map = mutableMapOf(selectedNodeId to 1.0)
    val queue = ArrayDeque<Pair<String, Double>>()
    queue.add(selectedNodeId to 1.0)
    while (queue.isNotEmpty()) {
      val (curId, curW) = queue.removeFirst()
      edges.filter { it.fromId == curId }.forEach { edge ->
        val nextW = curW * edge.weight
        if (nextW > (map[edge.toId] ?: 0.0) && edge.toId != selectedNodeId) {
          map[edge.toId] = nextW
          queue.add(edge.toId to nextW)
        }
      }
    }
    map
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(8.dp)
      .testTag("view_dependency_flowchart"),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    ElevatedCard(
      colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.AccountTree, contentDescription = null, tint = CyberCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "Parameter Dependency & Ripple Flowchart",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = CyberCyan
              )
              Text(
                text = "Tap any calibration block to trace physical airflow/fuel/spark propagation across maps",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          Box {
            OutlinedButton(
              onClick = { showLinkMenu = true },
              modifier = Modifier.heightIn(min = 48.dp).testTag("btn_add_dependency_link")
            ) {
              Icon(Icons.Default.AddLink, contentDescription = null, tint = NeonPurple)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Link To...", fontSize = 11.sp)
            }
            DropdownMenu(expanded = showLinkMenu, onDismissRequest = { showLinkMenu = false }) {
              initialNodes.filter { candidate ->
                candidate.id != selectedNode.id && edges.none { it.fromId == selectedNode.id && it.toId == candidate.id }
              }.forEach { target ->
                DropdownMenuItem(
                  text = { Text("${selectedNode.code} -> ${target.title}", fontSize = 12.sp) },
                  onClick = {
                    edges = edges + CalibrationGraphEdge(selectedNode.id, target.id, "Custom link", 0.6)
                    showLinkMenu = false
                  }
                )
              }
            }
          }
        }

        // Interactive Graph Canvas
        val gridLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        val nodeSelectedFill = MaterialTheme.colorScheme.primaryContainer
        val nodeDefaultFill = MaterialTheme.colorScheme.surfaceVariant
        val nodeDefaultBorder = MaterialTheme.colorScheme.outline
        val nodeValueTextColor = MaterialTheme.colorScheme.onSurface
        val edgeInactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(310.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.background)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
        ) {
          Canvas(
            modifier = Modifier
              .fillMaxSize()
              .pointerInput(initialNodes) {
                detectTapGestures { tapOffset ->
                  val w = size.width.toFloat().coerceAtLeast(1f)
                  val h = size.height.toFloat().coerceAtLeast(1f)
                  val boxW = (w * 0.165f).coerceIn(96f, 155f)
                  val boxH = 54f
                  val hit = initialNodes.minByOrNull { node ->
                    val cx = node.normX * w
                    val cy = node.normY * h
                    val dx = tapOffset.x - cx
                    val dy = tapOffset.y - cy
                    dx * dx + dy * dy
                  }
                  if (hit != null) {
                    val cx = hit.normX * w
                    val cy = hit.normY * h
                    if (kotlin.math.abs(tapOffset.x - cx) <= boxW * 0.7f &&
                      kotlin.math.abs(tapOffset.y - cy) <= boxH * 0.9f
                    ) {
                      selectedNodeId = hit.id
                    }
                  }
                }
              }
          ) {
            val w = size.width
            val h = size.height
            val boxW = (w * 0.165f).coerceIn(96f, 155f)
            val boxH = 54f

            // Subtle telemetry grid
            val stepX = w / 10f
            val stepY = h / 6f
            for (gx in 1..9) {
              drawLine(
                color = gridLineColor,
                start = Offset(gx * stepX, 0f),
                end = Offset(gx * stepX, h),
                strokeWidth = 1f
              )
            }
            for (gy in 1..5) {
              drawLine(
                color = gridLineColor,
                start = Offset(0f, gy * stepY),
                end = Offset(w, gy * stepY),
                strokeWidth = 1f
              )
            }

            // Edges with directional arrowheads
            edges.forEach { edge ->
              val fromNode = initialNodes.find { it.id == edge.fromId } ?: return@forEach
              val toNode = initialNodes.find { it.id == edge.toId } ?: return@forEach
              val start = Offset(fromNode.normX * w, fromNode.normY * h)
              val end = Offset(toNode.normX * w, toNode.normY * h)
              val isActivePath = impactedWeights.containsKey(edge.fromId) && impactedWeights.containsKey(edge.toId)
              val strokeColor = if (isActivePath) CyberCyan else edgeInactiveColor
              val strokeW = if (isActivePath) 3.2f else 1.8f

              val ctrl = Offset((start.x + end.x) / 2f, start.y * 0.55f + end.y * 0.45f - 18f)
              val path = Path().apply {
                moveTo(start.x, start.y)
                quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
              }
              drawPath(path = path, color = strokeColor, style = Stroke(width = strokeW))

              // Arrowhead near target node
              val angle = atan2((end.y - ctrl.y).toDouble(), (end.x - ctrl.x).toDouble())
              val tipX = end.x - cos(angle).toFloat() * (boxW * 0.38f)
              val tipY = end.y - sin(angle).toFloat() * (boxH * 0.42f)
              val arrowLen = 11f
              drawLine(
                color = strokeColor,
                start = Offset(tipX, tipY),
                end = Offset(
                  tipX - arrowLen * cos(angle - 0.45).toFloat(),
                  tipY - arrowLen * sin(angle - 0.45).toFloat()
                ),
                strokeWidth = strokeW
              )
              drawLine(
                color = strokeColor,
                start = Offset(tipX, tipY),
                end = Offset(
                  tipX - arrowLen * cos(angle + 0.45).toFloat(),
                  tipY - arrowLen * sin(angle + 0.45).toFloat()
                ),
                strokeWidth = strokeW
              )
            }

            // Nodes
            initialNodes.forEach { node ->
              val cx = node.normX * w
              val cy = node.normY * h
              val topLeft = Offset(cx - boxW / 2f, cy - boxH / 2f)
              val isSelected = node.id == selectedNodeId
              val impact = impactedWeights[node.id]
              val rawByte = if (data.isNotEmpty()) {
                val safeIdx = node.address.coerceIn(0, data.size - 1)
                data[safeIdx].toInt() and 0xFF
              } else 0
              val adjustedFactor = 1.0 + ((ripplePercent / 100.0) * (impact ?: 0.0))
              val adjustedByte = (rawByte * adjustedFactor).toInt().coerceIn(0, 255)
              val liveStr = CalibrationLogicEngine.formatCellValue(adjustedByte, node.unitMode)

              drawRoundRect(
                color = if (isSelected) nodeSelectedFill else nodeDefaultFill,
                topLeft = topLeft,
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(10f, 10f)
              )
              drawRoundRect(
                color = when {
                  isSelected -> CyberCyan
                  impact != null -> node.accentColor
                  else -> nodeDefaultBorder
                },
                topLeft = topLeft,
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = if (isSelected) 3.5f else 1.8f)
              )

              val headerLayout = textMeasurer.measure(
                text = node.code,
                style = TextStyle(
                  color = node.accentColor,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  fontFamily = FontFamily.Monospace
                )
              )
              val valLayout = textMeasurer.measure(
                text = "$liveStr ${node.unitMode.shortUnit}",
                style = TextStyle(
                  color = nodeValueTextColor,
                  fontSize = 9.sp,
                  fontWeight = FontWeight.SemiBold,
                  fontFamily = FontFamily.Monospace
                )
              )
              drawText(headerLayout, topLeft = Offset(topLeft.x + 8f, topLeft.y + 6f))
              drawText(valLayout, topLeft = Offset(topLeft.x + 8f, topLeft.y + 26f))
            }
          }
        }

        // Quick node selector chips (full keyboard & small-screen accessibility)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          initialNodes.forEach { node ->
            val imp = impactedWeights[node.id]
            FilterChip(
              selected = node.id == selectedNodeId,
              onClick = { selectedNodeId = node.id },
              label = {
                val badge = if (imp != null && node.id != selectedNodeId) {
                  " (${"%.0f".format(Locale.US, imp * 100)}%)"
                } else ""
                Text("${node.code}: ${node.title.substringBefore(" (")}$badge", fontSize = 10.sp)
              },
              modifier = Modifier.testTag("flow_node_${node.id}")
            )
          }
        }
      }
    }

    // Selected Node Inspector & Ripple Propagator
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      border = BorderStroke(1.dp, selectedNode.accentColor.copy(alpha = 0.6f)),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val rawByte = if (data.isNotEmpty()) {
          data[selectedNode.address.coerceIn(0, data.size - 1)].toInt() and 0xFF
        } else 0
        val physicalVal = CalibrationLogicEngine.formatCellValue(rawByte, selectedNode.unitMode)

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${selectedNode.title} @ 0x%04X".format(Locale.US, selectedNode.address),
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
              color = selectedNode.accentColor,
              fontFamily = FontFamily.Monospace
            )
            Text(
              text = selectedNode.roleSummary,
              fontSize = 11.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Button(
            onClick = { onJumpToOffset(selectedNode.address) },
            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_flow_jump_offset")
          ) {
            Icon(Icons.Default.NearMe, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Inspect Byte", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Current: 0x%02X ($physicalVal ${selectedNode.unitMode.shortUnit}) | Ripple: ${"%+.0f".format(Locale.US, ripplePercent)}%%".format(Locale.US, rawByte),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = NeonAmber,
            modifier = Modifier.weight(1f)
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = { ripplePercent -= 5f },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_ripple_minus5")
          ) {
            Icon(Icons.Default.TrendingDown, contentDescription = null, tint = NeonRose)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Step -5%", fontSize = 11.sp)
          }
          OutlinedButton(
            onClick = { ripplePercent += 5f },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_ripple_plus5")
          ) {
            Icon(Icons.Default.TrendingUp, contentDescription = null, tint = NeonEmerald)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Step +5%", fontSize = 11.sp)
          }
          OutlinedButton(
            onClick = { ripplePercent = 0f },
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Icon(Icons.Default.Refresh, contentDescription = "Reset ripple")
          }
        }

        if (ripplePercent != 0f) {
          Button(
            onClick = {
              val targetByte = (rawByte * (1.0 + ripplePercent / 100.0)).toInt().coerceIn(0, 255).toByte()
              onApplyDelta(
                selectedNode.address.coerceIn(0, (data.size - 1).coerceAtLeast(0)),
                targetByte,
                "Applied ${"%+.0f".format(Locale.US, ripplePercent)}% to ${selectedNode.title}"
              )
              ripplePercent = 0f
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_commit_ripple_delta")
          ) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Apply ${"%+.0f".format(Locale.US, ripplePercent)}% to Binary", fontWeight = FontWeight.Bold)
          }
        }

        // Downstream Impact Summary
        val downstream = initialNodes.filter { it.id != selectedNodeId && impactedWeights.containsKey(it.id) }
        if (downstream.isNotEmpty()) {
          Text(
            text = "Downstream Dependent Parameters (${downstream.size}):",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = CyberCyan
          )
          downstream.forEach { dep ->
            val imp = impactedWeights[dep.id] ?: 0.0
            val deltaPct = ripplePercent * imp
            val baseB = if (data.isNotEmpty()) data[dep.address.coerceIn(0, data.size - 1)].toInt() and 0xFF else 0
            val projB = (baseB * (1.0 + deltaPct / 100.0)).toInt().coerceIn(0, 255)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.background)
                .clickable { selectedNodeId = dep.id }
                .padding(horizontal = 10.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${dep.title} (0x%04X)".format(Locale.US, dep.address),
                fontSize = 11.sp,
                color = dep.accentColor,
                fontWeight = FontWeight.SemiBold
              )
              Text(
                text = "Coupling ${"%.0f".format(Locale.US, imp * 100)}% • Est: ${CalibrationLogicEngine.formatCellValue(projB, dep.unitMode)} ${dep.unitMode.shortUnit}",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = if (ripplePercent != 0f) NeonAmber else MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }
    }
  }
}
