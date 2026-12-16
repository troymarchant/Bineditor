package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.MenuOpen
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CalibrationLogicEngine
import com.example.model.DependencyFlowchartEngine
import com.example.model.DependencyRole
import com.example.model.FlowchartEdgeSpec
import com.example.model.FlowchartFoundMap
import com.example.model.FlowchartNodeSpec
import com.example.model.FlowchartTabTarget
import com.example.model.FoundMapSource
import com.example.model.PhysicalUnitMode
import com.example.model.WinOlsMapEntry
import com.example.model.XdfProfile
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private fun roleAccentColor(role: DependencyRole): Color {
  return when (role) {
    DependencyRole.AXIS_LOAD, DependencyRole.AIR_MASS -> CyberCyan
    DependencyRole.AIR_VE, DependencyRole.IGNITION -> NeonEmerald
    DependencyRole.BOOST, DependencyRole.TORQUE_LIMIT -> NeonPurple
    DependencyRole.THERMAL -> NeonRose
    DependencyRole.FUEL_AFR, DependencyRole.INJECTOR -> NeonAmber
  }
}

private fun sourceAccentColor(source: FoundMapSource): Color {
  return when (source) {
    FoundMapSource.PROJECT -> NeonEmerald
    FoundMapSource.POTENTIAL -> CyberCyan
    FoundMapSource.XDF -> NeonAmber
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DependencyFlowchartView(
  data: ByteArray,
  onJumpToOffset: (Int) -> Unit,
  onApplyDelta: (offset: Int, newByte: Byte, description: String) -> Unit,
  modifier: Modifier = Modifier,
  projectMaps: List<WinOlsMapEntry> = emptyList(),
  potentialMaps: List<WinOlsMapEntry> = emptyList(),
  xdfProfile: XdfProfile? = null,
  isScanningPotentialMaps: Boolean = false,
  onScanPotentialMaps: () -> Unit = {},
  openedMapTabs: List<FlowchartFoundMap> = emptyList(),
  onCloseOpenedMapTab: (String) -> Unit = {},
  onOpenFoundMapInTab: (FlowchartFoundMap, FlowchartTabTarget) -> Unit = { map, _ ->
    onJumpToOffset(map.address)
  },
) {
  val foundMaps = remember(projectMaps, potentialMaps, xdfProfile) {
    DependencyFlowchartEngine.buildFoundMaps(
      projectMaps = projectMaps,
      potentialMaps = potentialMaps,
      xdfProfile = xdfProfile,
    )
  }

  var searchQuery by remember { mutableStateOf("") }
  var sourceFilter by remember { mutableStateOf<FoundMapSource?>(null) }
  var focusedMapId by remember { mutableStateOf<String?>(null) }
  var customEdges by remember { mutableStateOf<List<FlowchartEdgeSpec>>(emptyList()) }
  var selectedNodeId by remember { mutableStateOf("main_ve") }
  var ripplePercent by remember { mutableFloatStateOf(0f) }
  var showLinkMenu by remember { mutableStateOf(false) }
  var showCompactSidebar by remember { mutableStateOf(false) }

  val topology = remember(foundMaps, focusedMapId, customEdges) {
    DependencyFlowchartEngine.buildGraphTopology(
      foundMaps = foundMaps,
      focusedMapId = focusedMapId,
      customEdges = customEdges,
    )
  }
  val nodes = topology.nodes
  val edges = topology.edges

  LaunchedEffect(nodes) {
    if (nodes.none { it.id == selectedNodeId } && nodes.isNotEmpty()) {
      selectedNodeId = nodes.first().id
    }
  }

  val selectedNode = nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.first()
  val textMeasurer = rememberTextMeasurer()

  val impactedWeights = remember(selectedNode.id, edges) {
    DependencyFlowchartEngine.computeRippleImpacts(selectedNode.id, edges)
  }

  val filteredSidebarMaps = remember(foundMaps, searchQuery, sourceFilter) {
    val q = searchQuery.trim().lowercase(Locale.US)
    foundMaps.filter { item ->
      val matchesSource = sourceFilter == null || item.source == sourceFilter
      val hexAddr = "0x%04x".format(Locale.US, item.address)
      val matchesQuery = q.isEmpty() ||
        item.title.lowercase(Locale.US).contains(q) ||
        item.folder.lowercase(Locale.US).contains(q) ||
        hexAddr.contains(q)
      matchesSource && matchesQuery
    }
  }

  fun selectFoundMap(map: FlowchartFoundMap) {
    focusedMapId = map.id
    val nextTopology = DependencyFlowchartEngine.buildGraphTopology(
      foundMaps = foundMaps,
      focusedMapId = map.id,
      customEdges = customEdges,
    )
    selectedNodeId = DependencyFlowchartEngine.resolveNodeIdForFoundMap(map, nextTopology)
  }

  fun openNodeInTab(node: FlowchartNodeSpec, target: FlowchartTabTarget? = null) {
    val mapped = node.foundMap ?: FlowchartFoundMap(
      id = "core_${node.id}",
      title = node.title,
      folder = "Core Calibration",
      address = node.address,
      rows = 8,
      cols = 8,
      source = FoundMapSource.PROJECT,
      unitMode = node.unitMode,
      unitLabel = node.unitMode.shortUnit,
      wordLabel = "8b",
      confidencePercent = 100,
      isModified = false,
      description = node.roleSummary,
      preferredTab = target ?: FlowchartTabTarget.TABLE_2D,
      role = node.role,
    )
    onOpenFoundMapInTab(mapped, target ?: mapped.preferredTab)
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .testTag("view_dependency_flowchart")
  ) {
    val isWideScreen = maxWidth >= 720.dp

    if (!isWideScreen && showCompactSidebar) {
      BackHandler { showCompactSidebar = false }
    }

    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(8.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      if (isWideScreen) {
        FoundMapsSidebar(
          maps = filteredSidebarMaps,
          totalMapCount = foundMaps.size,
          searchQuery = searchQuery,
          sourceFilter = sourceFilter,
          selectedMapId = selectedNode.foundMap?.id ?: focusedMapId,
          isScanning = isScanningPotentialMaps,
          onSearchQueryChange = { searchQuery = it },
          onSourceFilterChange = { sourceFilter = it },
          onScanMaps = onScanPotentialMaps,
          onSelectMap = { map -> selectFoundMap(map) },
          onOpenMapInTab = { map ->
            selectFoundMap(map)
            onOpenFoundMapInTab(map, map.preferredTab)
          },
          modifier = Modifier
            .width(280.dp)
            .fillMaxHeight()
        )
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (openedMapTabs.isNotEmpty()) {
          OpenedMapTabStrip(
            openedTabs = openedMapTabs,
            activeMapId = selectedNode.foundMap?.id ?: focusedMapId,
            onActivateTab = { map ->
              selectFoundMap(map)
              onOpenFoundMapInTab(map, map.preferredTab)
            },
            onCloseTab = onCloseOpenedMapTab,
          )
        }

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
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
              ) {
                Icon(Icons.Default.AccountTree, contentDescription = null, tint = CyberCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = "Parameter Dependency & Ripple Flowchart",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = CyberCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Select any map block or sidebar map (${foundMaps.size} found) to trace ripples & open in tabs",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                if (!isWideScreen) {
                  FilledTonalButton(
                    onClick = { showCompactSidebar = true },
                    colors = ButtonDefaults.filledTonalButtonColors(
                      containerColor = CyberCyan.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("flowchart_toggle_sidebar_btn")
                  ) {
                    Icon(
                      Icons.Default.MenuOpen,
                      contentDescription = "Open found maps sidebar",
                      tint = CyberCyan,
                      modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Maps (${foundMaps.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                  }
                }

                Box {
                  OutlinedButton(
                    onClick = { showLinkMenu = true },
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("btn_add_dependency_link")
                  ) {
                    Icon(Icons.Default.AddLink, contentDescription = null, tint = NeonPurple)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Link", fontSize = 11.sp)
                  }
                  DropdownMenu(expanded = showLinkMenu, onDismissRequest = { showLinkMenu = false }) {
                    nodes.filter { candidate ->
                      candidate.id != selectedNode.id &&
                        edges.none { it.fromId == selectedNode.id && it.toId == candidate.id }
                    }.forEach { target ->
                      DropdownMenuItem(
                        text = { Text("${selectedNode.code} -> ${target.title}", fontSize = 12.sp) },
                        onClick = {
                          customEdges = customEdges + FlowchartEdgeSpec(
                            fromId = selectedNode.id,
                            toId = target.id,
                            relationLabel = "Custom link",
                            weight = 0.6,
                            isCustom = true,
                          )
                          showLinkMenu = false
                        }
                      )
                    }
                  }
                }
              }
            }

            // Interactive Graph Canvas with safe inset bounds (zero overlap/clipping)
            val gridLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            val nodeSelectedFill = MaterialTheme.colorScheme.primaryContainer
            val nodeDefaultFill = MaterialTheme.colorScheme.surfaceVariant
            val nodeDefaultBorder = MaterialTheme.colorScheme.outline
            val nodeValueTextColor = MaterialTheme.colorScheme.onSurface
            val edgeInactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            val maxNodesInColumn = remember(nodes) {
              nodes.groupBy { it.role.tierColumn }.values.maxOfOrNull { it.size } ?: 3
            }
            val canvasHeight = remember(maxNodesInColumn) {
              maxOf(320, maxNodesInColumn * 68).dp
            }

            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(canvasHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            ) {
              Canvas(
                modifier = Modifier
                  .fillMaxSize()
                  .pointerInput(nodes) {
                    detectTapGestures { tapOffset ->
                      val w = size.width.toFloat().coerceAtLeast(1f)
                      val h = size.height.toFloat().coerceAtLeast(1f)
                      val boxW = (w * 0.19f).coerceIn(76f, 152f)
                      val boxH = (h * 0.14f).coerceIn(44f, 56f)
                      val padX = boxW / 2f + 10f
                      val padY = boxH / 2f + 10f
                      val usableW = (w - 2f * padX).coerceAtLeast(1f)
                      val usableH = (h - 2f * padY).coerceAtLeast(1f)

                      val hit = nodes.minByOrNull { node ->
                        val cx = padX + node.normX * usableW
                        val cy = padY + node.normY * usableH
                        val dx = tapOffset.x - cx
                        val dy = tapOffset.y - cy
                        dx * dx + dy * dy
                      }
                      if (hit != null) {
                        val cx = padX + hit.normX * usableW
                        val cy = padY + hit.normY * usableH
                        if (abs(tapOffset.x - cx) <= boxW * 0.65f &&
                          abs(tapOffset.y - cy) <= boxH * 0.75f
                        ) {
                          selectedNodeId = hit.id
                          if (hit.foundMap != null) {
                            focusedMapId = hit.foundMap?.id
                          }
                        }
                      }
                    }
                  }
              ) {
                val w = size.width
                val h = size.height
                val boxW = (w * 0.19f).coerceIn(76f, 152f)
                val boxH = (h * 0.14f).coerceIn(44f, 56f)
                val padX = boxW / 2f + 10f
                val padY = boxH / 2f + 10f
                val usableW = (w - 2f * padX).coerceAtLeast(1f)
                val usableH = (h - 2f * padY).coerceAtLeast(1f)

                fun centerOf(node: FlowchartNodeSpec): Offset {
                  return Offset(
                    x = padX + node.normX * usableW,
                    y = padY + node.normY * usableH,
                  )
                }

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
                  val fromNode = nodes.find { it.id == edge.fromId } ?: return@forEach
                  val toNode = nodes.find { it.id == edge.toId } ?: return@forEach
                  val start = centerOf(fromNode)
                  val end = centerOf(toNode)
                  val isActivePath = impactedWeights.containsKey(edge.fromId) && impactedWeights.containsKey(edge.toId)
                  val strokeColor = when {
                    edge.isCustom && isActivePath -> NeonPurple
                    isActivePath -> CyberCyan
                    else -> edgeInactiveColor
                  }
                  val strokeW = if (isActivePath) 3.2f else 1.8f

                  val ctrl = Offset((start.x + end.x) / 2f, start.y * 0.55f + end.y * 0.45f - 18f)
                  val path = Path().apply {
                    moveTo(start.x, start.y)
                    quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
                  }
                  drawPath(path = path, color = strokeColor, style = Stroke(width = strokeW))

                  val angle = atan2((end.y - ctrl.y).toDouble(), (end.x - ctrl.x).toDouble())
                  val tipX = end.x - cos(angle).toFloat() * (boxW * 0.48f)
                  val tipY = end.y - sin(angle).toFloat() * (boxH * 0.48f)
                  val arrowLen = 10f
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
                nodes.forEach { node ->
                  val center = centerOf(node)
                  val topLeft = Offset(center.x - boxW / 2f, center.y - boxH / 2f)
                  val isSelected = node.id == selectedNode.id
                  val accentColor = roleAccentColor(node.role)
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
                      impact != null -> accentColor
                      else -> nodeDefaultBorder
                    },
                    topLeft = topLeft,
                    size = Size(boxW, boxH),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = if (isSelected) 3.5f else 1.8f)
                  )

                  val maxTextWidthPx = (boxW - 14f).toInt().coerceAtLeast(24)
                  val headerTitle = if (node.foundMap != null) {
                    node.foundMap!!.title
                  } else {
                    node.code
                  }
                  val headerLayout = textMeasurer.measure(
                    text = headerTitle,
                    style = TextStyle(
                      color = accentColor,
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      fontFamily = FontFamily.Monospace
                    ),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxTextWidthPx)
                  )
                  val valLayout = textMeasurer.measure(
                    text = "$liveStr ${node.unitMode.shortUnit}",
                    style = TextStyle(
                      color = nodeValueTextColor,
                      fontSize = 9.sp,
                      fontWeight = FontWeight.SemiBold,
                      fontFamily = FontFamily.Monospace
                    ),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxTextWidthPx)
                  )
                  drawText(headerLayout, topLeft = Offset(topLeft.x + 7f, topLeft.y + 6f))
                  drawText(valLayout, topLeft = Offset(topLeft.x + 7f, topLeft.y + boxH * 0.50f))
                }
              }
            }

            // Quick node selector chips
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              nodes.forEach { node ->
                val imp = impactedWeights[node.id]
                FilterChip(
                  selected = node.id == selectedNode.id,
                  onClick = {
                    selectedNodeId = node.id
                    if (node.foundMap != null) {
                      focusedMapId = node.foundMap?.id
                    }
                  },
                  label = {
                    val badge = if (imp != null && node.id != selectedNode.id) {
                      " (${"%.0f".format(Locale.US, imp * 100)}%)"
                    } else ""
                    Text(
                      text = "${node.code}: ${node.title.substringBefore(" (")}$badge",
                      fontSize = 10.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                  modifier = Modifier.testTag("flow_node_${node.id}")
                )
              }
            }
          }
        }

        // Selected Node Inspector, Tab Opener & Ripple Propagator
        val selectedAccent = roleAccentColor(selectedNode.role)
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          border = BorderStroke(1.dp, selectedAccent.copy(alpha = 0.6f)),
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
                  color = selectedAccent,
                  fontFamily = FontFamily.Monospace
                )
                Text(
                  text = selectedNode.roleSummary,
                  fontSize = 11.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Button(
                onClick = { openNodeInTab(selectedNode) },
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("btn_open_selected_map_tab")
              ) {
                Icon(Icons.Default.OpenInNew, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = selectedNode.foundMap?.let { "Open ${it.preferredTab.label}" } ?: "Open Tab",
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp
                )
              }
            }

            // Quick Workspace Tab Open Targets for the selected map
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              OutlinedButton(
                onClick = { openNodeInTab(selectedNode, FlowchartTabTarget.WINOLS) },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("btn_open_selected_winols")
              ) {
                Icon(Icons.Default.Timeline, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("WinOLS Tab", fontSize = 11.sp)
              }
              OutlinedButton(
                onClick = { openNodeInTab(selectedNode, FlowchartTabTarget.XDF) },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("btn_open_selected_xdf")
              ) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("XDF Tab", fontSize = 11.sp)
              }
              OutlinedButton(
                onClick = { openNodeInTab(selectedNode, FlowchartTabTarget.SURFACE_3D) },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("btn_open_selected_3d")
              ) {
                Icon(Icons.Default.ViewInAr, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("3D Surface", fontSize = 11.sp)
              }
              OutlinedButton(
                onClick = { onJumpToOffset(selectedNode.address) },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("btn_flow_jump_offset")
              ) {
                Icon(Icons.Default.NearMe, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Hex Offset", fontSize = 11.sp)
              }
            }

            val rawHexText = "%02X".format(Locale.US, rawByte)
            val rippleText = "%+.0f%%".format(Locale.US, ripplePercent)
            Text(
              text = "Current: 0x$rawHexText ($physicalVal ${selectedNode.unitMode.shortUnit}) | Ripple: $rippleText",
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp,
              color = NeonAmber,
              modifier = Modifier.fillMaxWidth()
            )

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
                    "Applied ${"%+.0f%%".format(Locale.US, ripplePercent)} to ${selectedNode.title}"
                  )
                  ripplePercent = 0f
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_commit_ripple_delta")
              ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply ${"%+.0f%%".format(Locale.US, ripplePercent)} to Binary", fontWeight = FontWeight.Bold)
              }
            }

            // Downstream Impact Summary
            val downstream = nodes.filter { it.id != selectedNode.id && impactedWeights.containsKey(it.id) }
            if (downstream.isNotEmpty()) {
              Text(
                text = "Downstream Dependent Parameters (${downstream.size}):",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = CyberCyan
              )
              downstream.forEach { dep ->
                val depAccent = roleAccentColor(dep.role)
                val imp = impactedWeights[dep.id] ?: 0.0
                val deltaPct = ripplePercent * imp
                val baseB = if (data.isNotEmpty()) data[dep.address.coerceIn(0, data.size - 1)].toInt() and 0xFF else 0
                val projB = (baseB * (1.0 + deltaPct / 100.0)).toInt().coerceIn(0, 255)
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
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
                    color = depAccent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "Coupling ${"%.0f%%".format(Locale.US, imp * 100)} • Est: ${CalibrationLogicEngine.formatCellValue(projB, dep.unitMode)} ${dep.unitMode.shortUnit}",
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

    // Compact-screen animated drawer for Found Maps Sidebar
    if (!isWideScreen && showCompactSidebar) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.45f))
          .clickable { showCompactSidebar = false }
      )
    }

    AnimatedVisibility(
      visible = !isWideScreen && showCompactSidebar,
      enter = slideInHorizontally(initialOffsetX = { -it }),
      exit = slideOutHorizontally(targetOffsetX = { -it }),
      modifier = Modifier.align(Alignment.CenterStart)
    ) {
      FoundMapsSidebar(
        maps = filteredSidebarMaps,
        totalMapCount = foundMaps.size,
        searchQuery = searchQuery,
        sourceFilter = sourceFilter,
        selectedMapId = selectedNode.foundMap?.id ?: focusedMapId,
        isScanning = isScanningPotentialMaps,
        onSearchQueryChange = { searchQuery = it },
        onSourceFilterChange = { sourceFilter = it },
        onScanMaps = onScanPotentialMaps,
        onSelectMap = { map ->
          selectFoundMap(map)
          showCompactSidebar = false
        },
        onOpenMapInTab = { map ->
          selectFoundMap(map)
          showCompactSidebar = false
          onOpenFoundMapInTab(map, map.preferredTab)
        },
        onCloseDrawer = { showCompactSidebar = false },
        modifier = Modifier
          .widthIn(min = 270.dp, max = 320.dp)
          .fillMaxHeight()
          .padding(8.dp)
      )
    }
  }
}

@Composable
private fun OpenedMapTabStrip(
  openedTabs: List<FlowchartFoundMap>,
  activeMapId: String?,
  onActivateTab: (FlowchartFoundMap) -> Unit,
  onCloseTab: (String) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.surface)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 8.dp, vertical = 4.dp)
      .testTag("opened_map_tabs_strip"),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = "Open Map Tabs:",
      fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(end = 2.dp)
    )
    openedTabs.forEach { map ->
      val isActive = map.id == activeMapId
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (isActive) CyberCyan else MaterialTheme.colorScheme.outline),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable { onActivateTab(map) }
            .padding(start = 10.dp, end = 2.dp)
            .testTag("open_map_tab_${map.id}")
        ) {
          Icon(
            Icons.Default.TableChart,
            contentDescription = null,
            tint = sourceAccentColor(map.source),
            modifier = Modifier.size(14.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${map.title} (0x%04X)".format(Locale.US, map.address),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 180.dp)
          )
          IconButton(
            onClick = { onCloseTab(map.id) },
            modifier = Modifier.testTag("close_map_tab_${map.id}")
          ) {
            Icon(
              Icons.Default.Close,
              contentDescription = "Close ${map.title} tab",
              modifier = Modifier.size(16.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FoundMapsSidebar(
  maps: List<FlowchartFoundMap>,
  totalMapCount: Int,
  searchQuery: String,
  sourceFilter: FoundMapSource?,
  selectedMapId: String?,
  isScanning: Boolean,
  onSearchQueryChange: (String) -> Unit,
  onSourceFilterChange: (FoundMapSource?) -> Unit,
  onScanMaps: () -> Unit,
  onSelectMap: (FlowchartFoundMap) -> Unit,
  onOpenMapInTab: (FlowchartFoundMap) -> Unit,
  modifier: Modifier = Modifier,
  onCloseDrawer: (() -> Unit)? = null,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.testTag("flowchart_sidebar")
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Found Maps ($totalMapCount)",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = CyberCyan
          )
          Text(
            text = "Tap to focus • Open into tab",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          FilledTonalButton(
            onClick = onScanMaps,
            enabled = !isScanning,
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = NeonAmber.copy(alpha = 0.22f)
            ),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("flowchart_scan_maps_btn")
          ) {
            if (isScanning) {
              CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp), color = NeonAmber)
            } else {
              Icon(Icons.Default.FindInPage, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text("Scan", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonAmber)
          }
          if (onCloseDrawer != null) {
            IconButton(
              onClick = onCloseDrawer,
              modifier = Modifier.testTag("flowchart_close_sidebar_btn")
            ) {
              Icon(Icons.Default.Close, contentDescription = "Close found maps sidebar")
            }
          }
        }
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = { Text("Filter map or 0xADDR...", fontSize = 11.sp) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("flowchart_sidebar_search"),
        textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        FilterChip(
          selected = sourceFilter == null,
          onClick = { onSourceFilterChange(null) },
          label = { Text("All", fontSize = 10.sp) },
          modifier = Modifier.testTag("flowchart_filter_all")
        )
        FoundMapSource.entries.forEach { src ->
          val tag = when (src) {
            FoundMapSource.PROJECT -> "flowchart_filter_project"
            FoundMapSource.POTENTIAL -> "flowchart_filter_potential"
            FoundMapSource.XDF -> "flowchart_filter_xdf"
          }
          FilterChip(
            selected = sourceFilter == src,
            onClick = { onSourceFilterChange(if (sourceFilter == src) null else src) },
            label = { Text(src.label, fontSize = 10.sp) },
            modifier = Modifier.testTag(tag)
          )
        }
      }

      if (maps.isEmpty()) {
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp),
          contentAlignment = Alignment.Center
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              Icons.Default.FindInPage,
              contentDescription = null,
              tint = CyberCyan,
              modifier = Modifier.size(28.dp)
            )
            Text(
              text = if (totalMapCount == 0) "No maps scanned yet" else "No matching maps found",
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp
            )
            Text(
              text = if (totalMapCount == 0) {
                "Scan the active binary to list all detected calibration maps and open them in tabs."
              } else {
                "Clear your search or source filter to view all discovered maps."
              },
              fontSize = 11.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (totalMapCount == 0) {
              Button(
                onClick = onScanMaps,
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                modifier = Modifier.heightIn(min = 48.dp)
              ) {
                Text("Scan Binary for Maps", fontWeight = FontWeight.Bold, fontSize = 11.sp)
              }
            }
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag("flowchart_sidebar_list"),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          items(maps, key = { it.id }) { map ->
            val isSelected = map.id == selectedMapId
            val srcColor = sourceAccentColor(map.source)
            Card(
              colors = CardDefaults.cardColors(
                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
              ),
              border = BorderStroke(
                1.dp,
                if (isSelected) CyberCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
              ),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("flowchart_map_item_${map.id}")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onSelectMap(map) }
                  .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Box(
                      modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(srcColor.copy(alpha = 0.2f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                      Text(
                        text = map.source.label.uppercase(Locale.US),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = srcColor
                      )
                    }
                    Text(
                      text = "0x%04X".format(Locale.US, map.address),
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      fontFamily = FontFamily.Monospace,
                      color = CyberCyan
                    )
                    if (map.isModified) {
                      Text(
                        text = "MOD",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = NeonAmber
                      )
                    }
                  }
                  Text(
                    text = map.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = "${map.rows}×${map.cols} ${map.wordLabel} • ${map.unitLabel} (${map.confidencePercent}%)",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Spacer(modifier = Modifier.width(4.dp))
                FilledTonalButton(
                  onClick = { onOpenMapInTab(map) },
                  colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = CyberCyan.copy(alpha = 0.2f),
                    contentColor = CyberCyan
                  ),
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("flowchart_open_tab_${map.id}")
                ) {
                  Icon(
                    Icons.Default.OpenInNew,
                    contentDescription = "Open ${map.title} into tab",
                    modifier = Modifier.size(16.dp)
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Open", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    }
  }
}
