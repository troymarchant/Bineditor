package com.example.model

import java.util.Locale

enum class MapTableSourceKind(val label: String, val shortBadge: String) {
  XDF_TABLE("XDF Tables", "XDF"),
  WINOLS_PROJECT("WinOLS Maps", "WINOLS"),
  WINOLS_POTENTIAL("Potential Maps", "POTENTIAL"),
  EFILIVE_MAP("EFILive", "EFI"),
  HPTUNERS_MAP("HP Tuners", "HPT"),
}

enum class MapTableSortOrder(val label: String) {
  ADDRESS("Address"),
  NAME("Name"),
  CATEGORY("Category"),
  SOURCE("Source"),
}

data class IndexedMapTableEntry(
  val index: Int,
  val id: String,
  val title: String,
  val category: String,
  val sourceKind: MapTableSourceKind,
  val address: Int,
  val rows: Int,
  val cols: Int,
  val cellSizeBytes: Int,
  val byteLength: Int,
  val wordFormatLabel: String,
  val units: String,
  val livePreview: String,
  val confidencePercent: Int = 100,
  val isModified: Boolean = false,
  val description: String = "",
  val xdfProfileId: String? = null,
  val xdfTableId: String? = null,
  val winOlsMapId: String? = null,
  val xdfTableSpec: XdfTable? = null,
) {
  val formattedIndex: String
    get() = "#%02d".format(Locale.US, index)

  val dimensionsLabel: String
    get() = "${rows}×${cols}"

  val hexAddress: String
    get() = "0x%04X".format(Locale.US, address)
}

/**
 * Unifies all calibration maps and tables (TunerPro XDF Tables, WinOLS Project Maps,
 * Auto-Scanned Potential Maps, and EFILive/HP Tuners calibration tables) into a single
 * numbered, searchable, sortable index whose entries can be opened in a floating window on top.
 */
object MapTableIndexEngine {

  fun buildIndex(
    data: ByteArray,
    activeXdfProfile: XdfProfile?,
    availableXdfProfiles: List<XdfProfile>,
    projectMaps: List<WinOlsMapEntry>,
    potentialMaps: List<WinOlsMapEntry>,
    includeSuiteCatalog: Boolean = true,
  ): List<IndexedMapTableEntry> {
    val rawItems = mutableListOf<IndexedMapTableEntry>()
    val seenKeys = mutableSetOf<String>()

    fun addUnique(item: IndexedMapTableEntry) {
      val key = "${item.sourceKind.name}|${item.address}|${item.title.lowercase(Locale.US)}"
      if (seenKeys.add(key)) {
        rawItems += item
      }
    }

    // 1. TunerPro XDF Tables (active profile first, then built-in / imported profiles)
    val orderedProfiles = buildList {
      if (activeXdfProfile != null) add(activeXdfProfile)
      availableXdfProfiles.forEach { if (it.id != activeXdfProfile?.id) add(it) }
    }
    orderedProfiles.forEach { rawProf ->
      val populated = if (data.isNotEmpty() && rawProf.tables.all { it.cellValues.isEmpty() }) {
        TunerProXdfEngine.populateProfile(rawProf, data)
      } else {
        rawProf
      }
      val profileSuffix = if (rawProf.id == activeXdfProfile?.id) "" else " [${rawProf.name.substringBefore(" (")}]"
      populated.tables.forEach { table ->
        val absAddr = (table.address + populated.baseOffset).coerceAtLeast(0)
        val avgVal = table.cellValues.flatten().takeIf { it.isNotEmpty() }?.average()
        val byteLen = (table.rows * table.cols * table.cellSizeBytes).coerceAtLeast(1)
        val isModified = false
        addUnique(
          IndexedMapTableEntry(
            index = 0,
            id = "xdf_${populated.id}_${table.id}",
            title = "${table.title}$profileSuffix",
            category = table.category.ifBlank { "XDF Tables" },
            sourceKind = MapTableSourceKind.XDF_TABLE,
            address = absAddr,
            rows = table.rows.coerceAtLeast(1),
            cols = table.cols.coerceAtLeast(1),
            cellSizeBytes = table.cellSizeBytes.coerceIn(1, 2),
            byteLength = byteLen,
            wordFormatLabel = "${table.cellSizeBytes * 8}b",
            units = table.units,
            livePreview = if (avgVal != null) "avg %.1f %s".format(Locale.US, avgVal, table.units).trim() else "${byteLen}B",
            confidencePercent = 100,
            isModified = isModified,
            description = table.description.ifBlank { "${populated.name} • ${table.rows}×${table.cols}" },
            xdfProfileId = populated.id,
            xdfTableId = table.id,
            xdfTableSpec = table,
          )
        )
      }
    }

    // 2. WinOLS Project Maps
    projectMaps.forEach { map ->
      if (map.address < 0) return@forEach
      val matrix = if (map.address + map.totalByteLength <= data.size) {
        WinOlsEngine.extractMapMatrix(data, map)
      } else emptyList()
      val avg = matrix.flatten().takeIf { it.isNotEmpty() }?.average()
      val spec = map.toXdfTable()
      addUnique(
        IndexedMapTableEntry(
          index = 0,
          id = "winols_prj_${map.id}",
          title = map.name,
          category = map.folder.ifBlank { "WinOLS Maps" },
          sourceKind = MapTableSourceKind.WINOLS_PROJECT,
          address = map.address,
          rows = map.rows.coerceAtLeast(1),
          cols = map.cols.coerceAtLeast(1),
          cellSizeBytes = map.wordFormat.byteSize.coerceIn(1, 2),
          byteLength = map.totalByteLength.coerceAtLeast(1),
          wordFormatLabel = map.wordFormat.shortLabel,
          units = map.units,
          livePreview = if (avg != null) "avg %.1f %s".format(Locale.US, avg, map.units).trim() else "${map.totalByteLength}B",
          confidencePercent = map.confidencePercent,
          isModified = map.isModifiedFromBaseline,
          description = map.description.ifBlank { "${map.discoveryMethod} • ${map.rows}×${map.cols} ${map.wordFormat.shortLabel}" },
          winOlsMapId = map.id,
          xdfTableSpec = spec,
        )
      )
    }

    // 3. Auto-Identified Potential Maps
    potentialMaps.forEach { map ->
      if (map.address < 0) return@forEach
      val matrix = if (map.address + map.totalByteLength <= data.size) {
        WinOlsEngine.extractMapMatrix(data, map)
      } else emptyList()
      val avg = matrix.flatten().takeIf { it.isNotEmpty() }?.average()
      val spec = map.toXdfTable()
      addUnique(
        IndexedMapTableEntry(
          index = 0,
          id = "winols_pot_${map.id}",
          title = map.name,
          category = map.folder.ifBlank { "Potential Maps" },
          sourceKind = MapTableSourceKind.WINOLS_POTENTIAL,
          address = map.address,
          rows = map.rows.coerceAtLeast(1),
          cols = map.cols.coerceAtLeast(1),
          cellSizeBytes = map.wordFormat.byteSize.coerceIn(1, 2),
          byteLength = map.totalByteLength.coerceAtLeast(1),
          wordFormatLabel = map.wordFormat.shortLabel,
          units = map.units,
          livePreview = if (avg != null) "avg %.1f %s".format(Locale.US, avg, map.units).trim() else "${map.confidencePercent}% conf",
          confidencePercent = map.confidencePercent,
          isModified = map.isModifiedFromBaseline,
          description = map.description.ifBlank { "Detected candidate (${map.confidencePercent}% confidence)" },
          winOlsMapId = map.id,
          xdfTableSpec = spec,
        )
      )
    }

    // 4. Optional EFILive / HP Tuners calibration map catalog entries
    if (includeSuiteCatalog) {
      EfiHptParameterCatalog.allParameters.forEach { param ->
        if (param.length < 4) return@forEach
        val dims = inferGridDimensions(param.length)
        val kind = if (param.suite == TuningSuiteOrigin.EFILIVE) {
          MapTableSourceKind.EFILIVE_MAP
        } else {
          MapTableSourceKind.HPTUNERS_MAP
        }
        val eq = if (param.paramOffset == 0.0) "X * ${param.factor}" else "X * ${param.factor} + ${param.paramOffset}"
        val tableSpec = XdfTable(
          id = "suite_${param.id}",
          title = "${param.code} — ${param.title}",
          category = "${param.suite.label} • ${param.category}",
          description = param.description,
          address = param.offset.coerceAtLeast(0),
          rows = dims.first,
          cols = dims.second,
          cellSizeBytes = 1,
          cellEquation = eq,
          units = param.units,
        )
        val safeOff = if (data.isNotEmpty()) param.offset.coerceIn(0, data.size - 1) else 0
        val rawByte = if (safeOff in data.indices) (data[safeOff].toInt() and 0xFF) else 0
        val previewVal = rawByte * param.factor + param.paramOffset
        addUnique(
          IndexedMapTableEntry(
            index = 0,
            id = "suite_${param.id}",
            title = "${param.code} — ${param.title}",
            category = "${param.suite.label} • ${param.category}",
            sourceKind = kind,
            address = param.offset.coerceAtLeast(0),
            rows = dims.first,
            cols = dims.second,
            cellSizeBytes = 1,
            byteLength = dims.first * dims.second,
            wordFormatLabel = "8b",
            units = param.units,
            livePreview = "%.1f %s".format(Locale.US, previewVal, param.units).trim(),
            confidencePercent = 95,
            description = param.description,
            xdfTableSpec = tableSpec,
          )
        )
      }
    }

    return rawItems
      .sortedWith(
        compareBy<IndexedMapTableEntry> { it.address }
          .thenBy { it.sourceKind.ordinal }
          .thenBy { it.title.lowercase(Locale.US) }
      )
      .mapIndexed { idx, entry -> entry.copy(index = idx + 1) }
  }

  fun filterAndSort(
    items: List<IndexedMapTableEntry>,
    query: String = "",
    sourceFilter: MapTableSourceKind? = null,
    sortOrder: MapTableSortOrder = MapTableSortOrder.ADDRESS,
  ): List<IndexedMapTableEntry> {
    val q = query.trim().lowercase(Locale.US)
    val numericIndex = q.removePrefix("#").toIntOrNull()
    val filtered = items.filter { entry ->
      val sourceOk = sourceFilter == null || entry.sourceKind == sourceFilter
      if (!sourceOk) return@filter false
      if (q.isEmpty()) return@filter true
      entry.title.lowercase(Locale.US).contains(q) ||
        entry.category.lowercase(Locale.US).contains(q) ||
        entry.description.lowercase(Locale.US).contains(q) ||
        entry.hexAddress.lowercase(Locale.US).contains(q) ||
        entry.formattedIndex.lowercase(Locale.US).contains(q) ||
        entry.units.lowercase(Locale.US).contains(q) ||
        (numericIndex != null && entry.index == numericIndex)
    }
    return when (sortOrder) {
      MapTableSortOrder.ADDRESS -> filtered.sortedWith(compareBy<IndexedMapTableEntry> { it.address }.thenBy { it.index })
      MapTableSortOrder.NAME -> filtered.sortedWith(compareBy<IndexedMapTableEntry> { it.title.lowercase(Locale.US) }.thenBy { it.address })
      MapTableSortOrder.CATEGORY -> filtered.sortedWith(compareBy<IndexedMapTableEntry> { it.category.lowercase(Locale.US) }.thenBy { it.address })
      MapTableSortOrder.SOURCE -> filtered.sortedWith(compareBy<IndexedMapTableEntry> { it.sourceKind.ordinal }.thenBy { it.address })
    }
  }

  fun resolvePopulatedTable(
    entry: IndexedMapTableEntry,
    data: ByteArray,
    activeProfile: XdfProfile?,
    availableProfiles: List<XdfProfile>,
  ): Pair<XdfProfile, XdfTable> {
    val matchedProfile = entry.xdfProfileId?.let { pid ->
      if (activeProfile?.id == pid) activeProfile
      else availableProfiles.find { it.id == pid }
    }
    if (matchedProfile != null && entry.xdfTableId != null) {
      val populated = TunerProXdfEngine.populateProfile(matchedProfile, data)
      val tbl = populated.tables.find { it.id == entry.xdfTableId }
      if (tbl != null) return populated to tbl
    }
    val fallbackSpec = entry.xdfTableSpec ?: XdfTable(
      id = entry.id,
      title = entry.title,
      category = entry.category,
      description = entry.description,
      address = entry.address,
      rows = entry.rows.coerceAtLeast(1),
      cols = entry.cols.coerceAtLeast(1),
      cellSizeBytes = entry.cellSizeBytes.coerceIn(1, 2),
      cellEquation = "X",
      units = entry.units,
    )
    val dynamicProfile = XdfProfile(
      id = "window_${entry.id}",
      name = entry.title,
      author = "HexBin Maps & Tables Index",
      description = entry.description,
      ecmFamily = entry.sourceKind.label,
      baseOffset = 0,
      tables = listOf(fallbackSpec),
    )
    val populated = TunerProXdfEngine.populateProfile(dynamicProfile, data)
    val table = populated.tables.firstOrNull() ?: fallbackSpec
    return populated to table
  }

  private fun inferGridDimensions(byteLength: Int): Pair<Int, Int> {
    return when {
      byteLength >= 64 -> 8 to 8
      byteLength >= 32 -> 4 to 8
      byteLength >= 16 -> 4 to 4
      byteLength >= 8 -> 2 to 4
      else -> 1 to byteLength.coerceAtLeast(1)
    }
  }
}
