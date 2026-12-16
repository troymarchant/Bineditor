package com.example.model

import java.util.Locale

enum class FoundMapSource(val label: String) {
  PROJECT("Project"),
  POTENTIAL("Potential"),
  XDF("XDF"),
}

enum class FlowchartTabTarget(val label: String) {
  WINOLS("WinOLS Tab"),
  XDF("XDF Tab"),
  TABLE_2D("2D Table"),
  SURFACE_3D("3D Tab"),
  HEX("Hex Tab"),
}

enum class DependencyRole(val shortCode: String, val tierColumn: Int) {
  AXIS_LOAD("AXIS", 0),
  AIR_VE("VE%", 1),
  BOOST("BST", 1),
  THERMAL("EGT", 1),
  AIR_MASS("AIR", 2),
  FUEL_AFR("AFR", 2),
  IGNITION("IGN", 3),
  INJECTOR("INJ", 3),
  TORQUE_LIMIT("TQ", 3),
}

data class FlowchartFoundMap(
  val id: String,
  val title: String,
  val folder: String,
  val address: Int,
  val rows: Int,
  val cols: Int,
  val source: FoundMapSource,
  val unitMode: PhysicalUnitMode,
  val unitLabel: String,
  val wordLabel: String,
  val confidencePercent: Int,
  val isModified: Boolean,
  val description: String,
  val winOlsMapId: String? = null,
  val xdfTableId: String? = null,
  val preferredTab: FlowchartTabTarget,
  val role: DependencyRole,
)

data class FlowchartNodeSpec(
  val id: String,
  val title: String,
  val code: String,
  val address: Int,
  val unitMode: PhysicalUnitMode,
  val normX: Float,
  val normY: Float,
  val role: DependencyRole,
  val roleSummary: String,
  val foundMap: FlowchartFoundMap? = null,
)

data class FlowchartEdgeSpec(
  val fromId: String,
  val toId: String,
  val relationLabel: String,
  val weight: Double,
  val isCustom: Boolean = false,
)

data class FlowchartTopology(
  val nodes: List<FlowchartNodeSpec>,
  val edges: List<FlowchartEdgeSpec>,
)

object DependencyFlowchartEngine {

  val coreNodes: List<FlowchartNodeSpec> = listOf(
    FlowchartNodeSpec(
      id = "rpm_load",
      title = "RPM / MAP Load",
      code = "AXIS",
      address = 0x00D0,
      unitMode = PhysicalUnitMode.PERCENTAGE,
      normX = 0.04f,
      normY = 0.34f,
      role = DependencyRole.AXIS_LOAD,
      roleSummary = "Master engine speed & manifold pressure breakpoints driving airmass lookups.",
    ),
    FlowchartNodeSpec(
      id = "main_ve",
      title = "Main VE (B0101)",
      code = "VE%",
      address = 0x0040,
      unitMode = PhysicalUnitMode.VE_PERCENT,
      normX = 0.35f,
      normY = 0.14f,
      role = DependencyRole.AIR_VE,
      roleSummary = "Speed-density volumetric efficiency surface determining cylinder airmass.",
    ),
    FlowchartNodeSpec(
      id = "boost_target",
      title = "Boost Target",
      code = "BST",
      address = 0x0430,
      unitMode = PhysicalUnitMode.BOOST_KPA,
      normX = 0.35f,
      normY = 0.50f,
      role = DependencyRole.BOOST,
      roleSummary = "Commanded manifold absolute boost target fed into WGDC closed-loop PID.",
    ),
    FlowchartNodeSpec(
      id = "egt_temp",
      title = "EGT Protection",
      code = "EGT",
      address = 0x0384,
      unitMode = PhysicalUnitMode.EGT_CELSIUS,
      normX = 0.35f,
      normY = 0.86f,
      role = DependencyRole.THERMAL,
      roleSummary = "Logarithmic exhaust gas thermocouple safety enrichment & boost taper trigger.",
    ),
    FlowchartNodeSpec(
      id = "air_mass",
      title = "Cylinder Air Mass",
      code = "AIR",
      address = 0x00D8,
      unitMode = PhysicalUnitMode.PERCENTAGE,
      normX = 0.66f,
      normY = 0.28f,
      role = DependencyRole.AIR_MASS,
      roleSummary = "Blended MAF + Speed-Density predicted charge mass per combustion event.",
    ),
    FlowchartNodeSpec(
      id = "target_afr",
      title = "Target AFR / λ",
      code = "AFR",
      address = 0x0110,
      unitMode = PhysicalUnitMode.AFR,
      normX = 0.66f,
      normY = 0.72f,
      role = DependencyRole.FUEL_AFR,
      roleSummary = "Commanded open-loop & Power Enrichment equivalence ratio target.",
    ),
    FlowchartNodeSpec(
      id = "spark_hi",
      title = "High-Octane Spark",
      code = "IGN",
      address = 0x01A0,
      unitMode = PhysicalUnitMode.TIMING_ADVANCE_DEG,
      normX = 0.96f,
      normY = 0.14f,
      role = DependencyRole.IGNITION,
      roleSummary = "Primary MBT/knock-limited ignition timing advance (B5913) indexed by Air Mass.",
    ),
    FlowchartNodeSpec(
      id = "inj_pw",
      title = "Injector PW",
      code = "INJ",
      address = 0x0170,
      unitMode = PhysicalUnitMode.PERCENTAGE,
      normX = 0.96f,
      normY = 0.50f,
      role = DependencyRole.INJECTOR,
      roleSummary = "Computed injector pulsewidth after Flow Rate & Voltage deadtime compensation.",
    ),
    FlowchartNodeSpec(
      id = "torque_lim",
      title = "Delivered Torque",
      code = "TQ",
      address = 0x0470,
      unitMode = PhysicalUnitMode.TORQUE_NM,
      normX = 0.96f,
      normY = 0.86f,
      role = DependencyRole.TORQUE_LIMIT,
      roleSummary = "Virtual brake torque ceiling gating shift pressure, ETC throttle & spark cut.",
    ),
  )

  val coreEdges: List<FlowchartEdgeSpec> = listOf(
    FlowchartEdgeSpec("rpm_load", "main_ve", "RPM × MAP lookup", 1.0),
    FlowchartEdgeSpec("rpm_load", "boost_target", "Load request", 0.85),
    FlowchartEdgeSpec("main_ve", "air_mass", "VE × MAP", 1.0),
    FlowchartEdgeSpec("boost_target", "air_mass", "Density ratio", 0.75),
    FlowchartEdgeSpec("air_mass", "target_afr", "PE enrich gate", 0.65),
    FlowchartEdgeSpec("egt_temp", "target_afr", "EGT cooling (+fuel)", 0.55),
    FlowchartEdgeSpec("target_afr", "inj_pw", "AirMass / AFR", 1.0),
    FlowchartEdgeSpec("air_mass", "spark_hi", "g/cyl index", 0.9),
    FlowchartEdgeSpec("spark_hi", "torque_lim", "Timing efficiency", 0.8),
    FlowchartEdgeSpec("inj_pw", "torque_lim", "Thermal load", 0.7),
  )

  fun inferUnitMode(title: String, folder: String, units: String): PhysicalUnitMode {
    val combined = "$title $folder $units".lowercase(Locale.US)
    return when {
      combined.contains("ve") || combined.contains("volumetric") -> PhysicalUnitMode.VE_PERCENT
      combined.contains("boost") || combined.contains("kpa") || combined.contains("wgdc") || combined.contains("turbo") -> PhysicalUnitMode.BOOST_KPA
      combined.contains("egt") || combined.contains("exhaust") || combined.contains("temp") || combined.contains("°c") -> PhysicalUnitMode.EGT_CELSIUS
      combined.contains("afr") || combined.contains("lambda") || combined.contains("fuel") -> PhysicalUnitMode.AFR
      combined.contains("spark") || combined.contains("ign") || combined.contains("timing") || combined.contains("advance") || combined.contains("deg") -> PhysicalUnitMode.TIMING_ADVANCE_DEG
      combined.contains("torque") || combined.contains("nm") || combined.contains("tq") -> PhysicalUnitMode.TORQUE_NM
      else -> PhysicalUnitMode.PERCENTAGE
    }
  }

  fun inferRole(title: String, folder: String, units: String): DependencyRole {
    val combined = "$title $folder $units".lowercase(Locale.US)
    return when {
      combined.contains("axis") || combined.contains("rpm") || combined.contains("breakpoint") -> DependencyRole.AXIS_LOAD
      combined.contains("ve") || combined.contains("volumetric") || combined.contains("airflow") -> DependencyRole.AIR_VE
      combined.contains("boost") || combined.contains("wgdc") || combined.contains("turbo") || combined.contains("wastegate") -> DependencyRole.BOOST
      combined.contains("egt") || combined.contains("temp") || combined.contains("coolant") || combined.contains("iat") -> DependencyRole.THERMAL
      combined.contains("air mass") || combined.contains("airmass") || combined.contains("maf") -> DependencyRole.AIR_MASS
      combined.contains("inj") || combined.contains("pulse") || combined.contains("deadtime") -> DependencyRole.INJECTOR
      combined.contains("afr") || combined.contains("lambda") || combined.contains("fuel") || combined.contains("enrichment") -> DependencyRole.FUEL_AFR
      combined.contains("spark") || combined.contains("ign") || combined.contains("timing") || combined.contains("knock") -> DependencyRole.IGNITION
      combined.contains("torque") || combined.contains("limit") || combined.contains("rev") || combined.contains("throttle") -> DependencyRole.TORQUE_LIMIT
      else -> DependencyRole.AIR_VE
    }
  }

  fun buildFoundMaps(
    projectMaps: List<WinOlsMapEntry>,
    potentialMaps: List<WinOlsMapEntry>,
    xdfProfile: XdfProfile?,
  ): List<FlowchartFoundMap> {
    val result = mutableListOf<FlowchartFoundMap>()
    val seenIds = mutableSetOf<String>()

    fun addWinOls(entry: WinOlsMapEntry, source: FoundMapSource) {
      if (entry.address < 0) return
      val uniqueId = "winols_${entry.id}"
      if (!seenIds.add(uniqueId)) return
      val unitMode = inferUnitMode(entry.name, entry.folder, entry.units)
      val role = inferRole(entry.name, entry.folder, entry.units)
      result += FlowchartFoundMap(
        id = uniqueId,
        title = entry.name,
        folder = entry.folder.ifBlank { source.label },
        address = entry.address,
        rows = entry.rows,
        cols = entry.cols,
        source = source,
        unitMode = unitMode,
        unitLabel = entry.units.ifBlank { unitMode.shortUnit },
        wordLabel = entry.wordFormat.shortLabel,
        confidencePercent = entry.confidencePercent,
        isModified = entry.isModifiedFromBaseline,
        description = entry.description.ifBlank {
          "${entry.discoveryMethod} • ${entry.rows}×${entry.cols} ${entry.wordFormat.shortLabel}"
        },
        winOlsMapId = entry.id,
        xdfTableId = null,
        preferredTab = FlowchartTabTarget.WINOLS,
        role = role,
      )
    }

    projectMaps.forEach { addWinOls(it, FoundMapSource.PROJECT) }

    if (xdfProfile != null) {
      xdfProfile.tables.forEach { table ->
        val absAddr = (table.address + xdfProfile.baseOffset).coerceAtLeast(0)
        val uniqueId = "xdf_${table.id}"
        if (!seenIds.add(uniqueId)) return@forEach
        val unitMode = inferUnitMode(table.title, table.category, table.units)
        val role = inferRole(table.title, table.category, table.units)
        val wordLabel = if (table.cellSizeBytes >= 2) "16b" else "8b"
        result += FlowchartFoundMap(
          id = uniqueId,
          title = table.title,
          folder = table.category.ifBlank { xdfProfile.name },
          address = absAddr,
          rows = table.rows,
          cols = table.cols,
          source = FoundMapSource.XDF,
          unitMode = unitMode,
          unitLabel = table.units.ifBlank { unitMode.shortUnit },
          wordLabel = wordLabel,
          confidencePercent = 100,
          isModified = false,
          description = table.description.ifBlank { "${xdfProfile.name} • ${table.rows}×${table.cols}" },
          winOlsMapId = null,
          xdfTableId = table.id,
          preferredTab = FlowchartTabTarget.XDF,
          role = role,
        )
      }
    }

    potentialMaps.forEach { addWinOls(it, FoundMapSource.POTENTIAL) }

    return result.sortedWith(
      compareBy<FlowchartFoundMap> { it.source.ordinal }
        .thenByDescending { it.isModified }
        .thenByDescending { it.confidencePercent }
        .thenBy { it.address }
    )
  }

  fun buildGraphTopology(
    foundMaps: List<FlowchartFoundMap>,
    focusedMapId: String? = null,
    customEdges: List<FlowchartEdgeSpec> = emptyList(),
  ): FlowchartTopology {
    // Bind matching core slots to found maps at exact/near addresses when available,
    // and attach distinct discovered maps into balanced column lanes with zero overlap.
    val matchedCoreAddresses = mutableSetOf<Int>()
    val boundCoreNodes = coreNodes.map { core ->
      val exact = foundMaps.firstOrNull { it.address == core.address }
      if (exact != null) {
        matchedCoreAddresses += exact.address
        core.copy(
          title = exact.title,
          unitMode = exact.unitMode,
          roleSummary = exact.description,
          foundMap = exact,
        )
      } else {
        core
      }
    }.toMutableList()

    val candidateExtras = foundMaps
      .filter { it.address !in matchedCoreAddresses }
      .let { remaining ->
        val focused = remaining.firstOrNull { it.id == focusedMapId }
        val top = remaining.take(4)
        if (focused != null && top.none { it.id == focused.id }) {
          listOf(focused) + top.take(3)
        } else {
          top
        }
      }

    val dynamicEdges = mutableListOf<FlowchartEdgeSpec>()
    candidateExtras.forEach { fmap ->
      val nodeId = "map_${fmap.id}"
      val shortCode = buildShortCode(fmap)
      boundCoreNodes += FlowchartNodeSpec(
        id = nodeId,
        title = fmap.title,
        code = shortCode,
        address = fmap.address,
        unitMode = fmap.unitMode,
        normX = fmap.role.tierColumn / 3f,
        normY = 0.5f,
        role = fmap.role,
        roleSummary = fmap.description,
        foundMap = fmap,
      )
      when (fmap.role) {
        DependencyRole.AXIS_LOAD -> {
          dynamicEdges += FlowchartEdgeSpec(nodeId, "main_ve", "Axis lookup", 0.9)
          dynamicEdges += FlowchartEdgeSpec(nodeId, "spark_hi", "Load index", 0.75)
        }
        DependencyRole.AIR_VE, DependencyRole.BOOST -> {
          dynamicEdges += FlowchartEdgeSpec("rpm_load", nodeId, "RPM × MAP", 0.9)
          dynamicEdges += FlowchartEdgeSpec(nodeId, "air_mass", "Charge mass", 0.85)
        }
        DependencyRole.THERMAL -> {
          dynamicEdges += FlowchartEdgeSpec(nodeId, "target_afr", "Thermal enrich", 0.65)
        }
        DependencyRole.AIR_MASS -> {
          dynamicEdges += FlowchartEdgeSpec("main_ve", nodeId, "VE × MAP", 0.9)
          dynamicEdges += FlowchartEdgeSpec(nodeId, "spark_hi", "Load timing", 0.85)
        }
        DependencyRole.FUEL_AFR -> {
          dynamicEdges += FlowchartEdgeSpec("air_mass", nodeId, "Equivalence demand", 0.8)
          dynamicEdges += FlowchartEdgeSpec(nodeId, "inj_pw", "AFR -> Pulsewidth", 0.9)
        }
        DependencyRole.IGNITION -> {
          dynamicEdges += FlowchartEdgeSpec("air_mass", nodeId, "g/cyl spark index", 0.85)
          dynamicEdges += FlowchartEdgeSpec(nodeId, "torque_lim", "Combustion eff.", 0.8)
        }
        DependencyRole.INJECTOR -> {
          dynamicEdges += FlowchartEdgeSpec("target_afr", nodeId, "Fuel mass calc", 0.9)
          dynamicEdges += FlowchartEdgeSpec(nodeId, "torque_lim", "Fuel energy", 0.75)
        }
        DependencyRole.TORQUE_LIMIT -> {
          dynamicEdges += FlowchartEdgeSpec("spark_hi", nodeId, "Spark torque", 0.8)
          dynamicEdges += FlowchartEdgeSpec("inj_pw", nodeId, "Fuel ceiling", 0.7)
        }
      }
    }

    // Rebalance normalized positions per tier column cleanly so nodes never collide on any viewport.
    val tiers = boundCoreNodes.groupBy { it.role.tierColumn }
    val colX = listOf(0.06f, 0.36f, 0.65f, 0.94f)
    val rebalancedNodes = boundCoreNodes.map { node ->
      val colNodes = tiers[node.role.tierColumn].orEmpty()
      val idx = colNodes.indexOfFirst { it.id == node.id }.coerceAtLeast(0)
      val count = colNodes.size.coerceAtLeast(1)
      val balancedY = if (count == 1) {
        0.50f
      } else {
        0.10f + (idx.toFloat() / (count - 1).toFloat()) * 0.80f
      }
      val balancedX = colX[node.role.tierColumn.coerceIn(0, 3)]
      node.copy(normX = balancedX, normY = balancedY)
    }

    val validIds = rebalancedNodes.map { it.id }.toSet()
    val mergedEdges = (coreEdges + dynamicEdges + customEdges)
      .filter { it.fromId in validIds && it.toId in validIds && it.fromId != it.toId }
      .distinctBy { "${it.fromId}->${it.toId}" }

    return FlowchartTopology(nodes = rebalancedNodes, edges = mergedEdges)
  }

  fun computeRippleImpacts(selectedNodeId: String, edges: List<FlowchartEdgeSpec>): Map<String, Double> {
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
    return map
  }

  fun resolveNodeIdForFoundMap(map: FlowchartFoundMap, topology: FlowchartTopology): String {
    return topology.nodes.firstOrNull { it.foundMap?.id == map.id }?.id
      ?: topology.nodes.firstOrNull { it.address == map.address }?.id
      ?: "map_${map.id}"
  }

  private fun buildShortCode(fmap: FlowchartFoundMap): String {
    val sourceTag = when (fmap.source) {
      FoundMapSource.PROJECT -> "PRJ"
      FoundMapSource.POTENTIAL -> "POT"
      FoundMapSource.XDF -> "XDF"
    }
    return "$sourceTag:${fmap.role.shortCode}"
  }
}
