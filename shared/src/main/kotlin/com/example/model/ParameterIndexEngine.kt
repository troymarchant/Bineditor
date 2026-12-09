package com.example.model

import java.util.Locale

enum class ParameterSourceKind(val label: String) {
  XDF_SCALAR("XDF Scalar"),
  XDF_FLAG("XDF Switch"),
  XDF_TABLE("XDF Table"),
  WINOLS_PROJECT("WinOLS Map"),
  WINOLS_POTENTIAL("Potential Map"),
  EFILIVE_PID("EFILive"),
  HPTUNERS_PARAM("HP Tuners"),
  STRUCT_FIELD("Struct Field"),
  ASCII_STRING("ASCII String"),
}

data class IndexedParameterItem(
  val id: String,
  val name: String,
  val category: String,
  val sourceKind: ParameterSourceKind,
  val address: Int,
  val byteLength: Int,
  val dimensionsLabel: String,
  val liveValuePreview: String,
  val units: String = "",
  val xdfProfileId: String? = null,
  val xdfTableId: String? = null,
  val winOlsMapId: String? = null,
)

data class ParameterHierarchyFolder(
  val folderName: String,
  val items: List<IndexedParameterItem>,
)

/**
 * Unifies and indexes ALL supported ECU parameters across:
 * - Built-in & Active TunerPro XDF Profiles (Scalars, Flags, Tables)
 * - WinOLS Project Maps & Imported .kp/.csv MapPacks
 * - Identified Potential Maps (with parameter names)
 * - EFILive Calibration Parameters (Fxxxx, Bxxxx, Gxxxx, Hxxxx, Dxxxx)
 * - HP Tuners VCM Editor Parameters (HPT-AFxx, FLxx, EXxx, SPxx, BSTx, TQx, TRx, DTCx)
 * - Parsed Structure Fields & Extracted ASCII Strings
 */
object ParameterIndexEngine {

  fun buildFullParameterIndex(
    data: ByteArray,
    activeXdfProfile: XdfProfile?,
    availableXdfProfiles: List<XdfProfile>,
    projectMaps: List<WinOlsMapEntry>,
    potentialMaps: List<WinOlsMapEntry>,
    activeStructure: ParsedStructure?,
    extractedStrings: List<ExtractedString>,
  ): List<IndexedParameterItem> {
    val items = mutableListOf<IndexedParameterItem>()
    val seenKeys = mutableSetOf<String>()

    fun addUnique(item: IndexedParameterItem) {
      val key = "${item.sourceKind.name}_${item.name}_${item.address}_${item.xdfProfileId ?: ""}"
      if (seenKeys.add(key)) {
        items.add(item)
      }
    }

    // 1. All XDF Profiles (Active first, then remaining built-in/imported profiles)
    val orderedProfiles = buildList {
      if (activeXdfProfile != null) add(activeXdfProfile)
      availableXdfProfiles.forEach { if (it.id != activeXdfProfile?.id) add(it) }
    }

    orderedProfiles.forEach { rawProf ->
      val populated = if (data.isNotEmpty() && rawProf.scalars.all { it.humanValue == 0.0 }) {
        TunerProXdfEngine.populateProfile(rawProf, data)
      } else {
        rawProf
      }
      val profileTag = if (rawProf.id == activeXdfProfile?.id) "" else "[${rawProf.name.substringBefore(" (")}] "

      populated.scalars.forEach { sc ->
        val absAddr = sc.address + populated.baseOffset
        addUnique(
          IndexedParameterItem(
            id = "xdf_sc_${populated.id}_${sc.id}",
            name = "$profileTag${sc.title}",
            category = sc.category.ifBlank { "XDF Scalars" },
            sourceKind = ParameterSourceKind.XDF_SCALAR,
            address = absAddr,
            byteLength = (sc.sizeBits / 8).coerceAtLeast(1),
            dimensionsLabel = "${sc.sizeBits}b Scalar",
            liveValuePreview = "%.2f %s".format(Locale.US, sc.humanValue, sc.units).trim(),
            units = sc.units,
            xdfProfileId = populated.id,
          )
        )
      }

      populated.flags.forEach { fl ->
        val absAddr = fl.address + populated.baseOffset
        addUnique(
          IndexedParameterItem(
            id = "xdf_fl_${populated.id}_${fl.id}",
            name = "$profileTag${fl.title}",
            category = fl.category.ifBlank { "XDF Bit Switches" },
            sourceKind = ParameterSourceKind.XDF_FLAG,
            address = absAddr,
            byteLength = 1,
            dimensionsLabel = "Bit 0x%02X".format(Locale.US, fl.bitMask),
            liveValuePreview = if (fl.isEnabled) "ENABLED" else "DISABLED",
            xdfProfileId = populated.id,
          )
        )
      }

      populated.tables.forEach { tb ->
        val absAddr = tb.address + populated.baseOffset
        val avgVal = tb.cellValues.flatten().takeIf { it.isNotEmpty() }?.average()
        addUnique(
          IndexedParameterItem(
            id = "xdf_tb_${populated.id}_${tb.id}",
            name = "$profileTag${tb.title}",
            category = tb.category.ifBlank { "XDF Calibration Tables" },
            sourceKind = ParameterSourceKind.XDF_TABLE,
            address = absAddr,
            byteLength = tb.rows * tb.cols * tb.cellSizeBytes,
            dimensionsLabel = "${tb.rows}×${tb.cols} (${tb.cellSizeBytes * 8}b)",
            liveValuePreview = if (avgVal != null) "avg %.1f %s".format(Locale.US, avgVal, tb.units).trim() else tb.units,
            units = tb.units,
            xdfProfileId = populated.id,
            xdfTableId = tb.id,
          )
        )
      }
    }

    // 2. WinOLS Project Maps & Imported .kp/.csv MapPack trees
    projectMaps.forEach { map ->
      val matrix = if (map.address + map.totalByteLength <= data.size) {
        WinOlsEngine.extractMapMatrix(data, map)
      } else emptyList()
      val avg = matrix.flatten().takeIf { it.isNotEmpty() }?.average()
      addUnique(
        IndexedParameterItem(
          id = "win_proj_${map.id}",
          name = map.name,
          category = map.folder.ifBlank { "WinOLS MapPack" },
          sourceKind = ParameterSourceKind.WINOLS_PROJECT,
          address = map.address,
          byteLength = map.totalByteLength,
          dimensionsLabel = "${map.rows}×${map.cols} ${map.wordFormat.shortLabel}",
          liveValuePreview = if (avg != null) "avg %.1f %s".format(Locale.US, avg, map.units).trim() else "${map.totalByteLength}B",
          units = map.units,
          winOlsMapId = map.id,
        )
      )
    }

    // 3. Auto-Identified Potential Maps
    potentialMaps.forEach { map ->
      val matrix = if (map.address + map.totalByteLength <= data.size) {
        WinOlsEngine.extractMapMatrix(data, map)
      } else emptyList()
      val avg = matrix.flatten().takeIf { it.isNotEmpty() }?.average()
      addUnique(
        IndexedParameterItem(
          id = "win_pot_${map.id}",
          name = map.name,
          category = map.folder.ifBlank { "Potential Maps" },
          sourceKind = ParameterSourceKind.WINOLS_POTENTIAL,
          address = map.address,
          byteLength = map.totalByteLength,
          dimensionsLabel = "${map.rows}×${map.cols} (${map.confidencePercent}% conf)",
          liveValuePreview = if (avg != null) "avg %.1f %s".format(Locale.US, avg, map.units).trim() else "${map.totalByteLength}B",
          units = map.units,
          winOlsMapId = map.id,
        )
      )
    }

    // 4. All EFILive & HP Tuners Calibration Parameters
    EfiHptParameterCatalog.allParameters.forEach { param ->
      val mappedOffset = if (data.isNotEmpty()) param.offset.coerceIn(0, data.size - 1) else param.offset
      val rawByte = if (mappedOffset in data.indices) (data[mappedOffset].toInt() and 0xFF) else 0
      val scaledVal = rawByte * param.factor + param.paramOffset
      val sourceKind = if (param.suite == TuningSuiteOrigin.EFILIVE) {
        ParameterSourceKind.EFILIVE_PID
      } else {
        ParameterSourceKind.HPTUNERS_PARAM
      }
      addUnique(
        IndexedParameterItem(
          id = param.id,
          name = "${param.code} — ${param.title}",
          category = "${param.suite.label} • ${param.category}",
          sourceKind = sourceKind,
          address = param.offset,
          byteLength = param.length,
          dimensionsLabel = "${param.length}B • ${param.subCategory}",
          liveValuePreview = "%.1f %s".format(Locale.US, scaledVal, param.units).trim(),
          units = param.units,
        )
      )
    }

    // 5. Active Structure Fields
    activeStructure?.fields?.forEachIndexed { idx, field ->
      addUnique(
        IndexedParameterItem(
          id = "struct_${idx}_${field.offset}",
          name = field.definition.name,
          category = "Structure Fields (${activeStructure.templateName})",
          sourceKind = ParameterSourceKind.STRUCT_FIELD,
          address = field.offset,
          byteLength = field.rawBytes.size.coerceAtLeast(1),
          dimensionsLabel = field.definition.type.displayName,
          liveValuePreview = field.humanReadableValue,
        )
      )
    }

    // 6. Extracted ASCII Strings
    extractedStrings.forEachIndexed { idx, str ->
      addUnique(
        IndexedParameterItem(
          id = "str_${idx}_${str.offset}",
          name = "\"${str.text.take(40)}\"",
          category = "Extracted ASCII Identifiers",
          sourceKind = ParameterSourceKind.ASCII_STRING,
          address = str.offset,
          byteLength = str.length,
          dimensionsLabel = "${str.length} chars",
          liveValuePreview = str.text.take(24),
        )
      )
    }

    return items.sortedWith(compareBy<IndexedParameterItem> { it.address }.thenBy { it.name })
  }

  fun filterParameters(
    items: List<IndexedParameterItem>,
    query: String = "",
    sourceFilter: ParameterSourceKind? = null,
    minAddress: Int? = null,
    maxAddress: Int? = null,
  ): List<IndexedParameterItem> {
    val q = query.trim()
    return items.filter { item ->
      val sourceOk = sourceFilter == null || item.sourceKind == sourceFilter
      val minOk = minAddress == null || item.address >= minAddress
      val maxOk = maxAddress == null || item.address <= maxAddress
      val queryOk = if (q.isBlank()) {
        true
      } else {
        val hexAddr = "0x%04X".format(Locale.US, item.address)
        item.name.contains(q, ignoreCase = true) ||
          item.category.contains(q, ignoreCase = true) ||
          item.units.contains(q, ignoreCase = true) ||
          item.liveValuePreview.contains(q, ignoreCase = true) ||
          hexAddr.contains(q, ignoreCase = true)
      }
      sourceOk && minOk && maxOk && queryOk
    }
  }

  fun parseHexAddressOrNull(input: String): Int? {
    val clean = input.trim().removePrefix("0x").removePrefix("0X").removePrefix("$")
    if (clean.isBlank()) return null
    return clean.toIntOrNull(16)
  }

  fun groupIntoHierarchy(items: List<IndexedParameterItem>): List<ParameterHierarchyFolder> {
    return items.groupBy { it.category }
      .entries
      .sortedBy { it.key }
      .map { (folder, list) -> ParameterHierarchyFolder(folder, list.sortedBy { it.address }) }
  }
}
