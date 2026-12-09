package com.example.model

enum class WinOlsWordFormat(
  val label: String,
  val shortLabel: String,
  val byteSize: Int,
  val isSigned: Boolean,
  val isBigEndian: Boolean,
  val isFloat: Boolean = false,
) {
  UBYTE("8-bit Unsigned", "8b", 1, false, false),
  SBYTE("8-bit Signed", "8b±", 1, true, false),
  UWORD_LE("16-bit LoHi (Intel)", "16b LoHi", 2, false, false),
  UWORD_BE("16-bit HiLo (Motorola)", "16b HiLo", 2, false, true),
  SWORD_LE("16-bit Signed LoHi", "16b± LoHi", 2, true, false),
  SWORD_BE("16-bit Signed HiLo", "16b± HiLo", 2, true, true),
  FLOAT32_LE("32-bit Float LE", "F32", 4, true, false, isFloat = true),
}

enum class WinOlsDiffDisplayMode(val label: String) {
  VALUE("Value"),
  DELTA_ORIG("Δ Orig"),
  PERCENT_ORIG("% Orig"),
}

enum class EcuFamily(val label: String, val shortLabel: String) {
  BOSCH_EDC15("Bosch EDC15", "EDC15"),
  BOSCH_EDC16("Bosch EDC16", "EDC16"),
  BOSCH_ME7("Bosch ME7", "ME7"),
  BOSCH_MED9_17("Bosch MED9 / MED17", "MED9/17"),
  GM_DELCO_LS1_E38("GM LS1 / E38 / E67", "GM ECU"),
  SIEMENS_CONTINENTAL("Siemens / Continental", "Siemens"),
  DELPHI("Delphi DCM / MPC", "Delphi"),
  GENERIC("Generic 8/16-bit ECU", "Generic"),
}

data class WinOlsAxisSpec(
  val title: String,
  val units: String,
  val address: Int = -1,
  val count: Int = 0,
  val wordFormat: WinOlsWordFormat = WinOlsWordFormat.UWORD_LE,
  val factor: Double = 1.0,
  val offset: Double = 0.0,
  val values: List<Double> = emptyList(),
)

data class WinOlsMapEntry(
  val id: String,
  val name: String,
  val folder: String,
  val address: Int,
  val rows: Int,
  val cols: Int,
  val wordFormat: WinOlsWordFormat = WinOlsWordFormat.UWORD_LE,
  val factor: Double = 1.0,
  val offset: Double = 0.0,
  val units: String = "",
  val description: String = "",
  val xAxis: WinOlsAxisSpec? = null,
  val yAxis: WinOlsAxisSpec? = null,
  val isPotentialMap: Boolean = false,
  val confidencePercent: Int = 100,
  val discoveryMethod: String = "Defined Map",
  val isModifiedFromBaseline: Boolean = false,
) {
  val totalByteLength: Int
    get() = rows * cols * wordFormat.byteSize

  fun toXdfTable(): XdfTable {
    val eq = if (offset == 0.0) {
      "X * $factor"
    } else {
      "X * $factor + $offset"
    }
    return XdfTable(
      id = "winols_$id",
      title = name,
      category = folder,
      description = description.ifBlank { "$discoveryMethod • ${rows}×${cols} ${wordFormat.shortLabel}" },
      address = address,
      rows = rows,
      cols = cols,
      cellSizeBytes = wordFormat.byteSize.coerceIn(1, 2),
      cellEquation = eq,
      units = units,
      xAxis = xAxis?.let { XdfTableAxis(id = "x_$id", title = it.title, units = it.units, elementCount = cols, values = it.values) },
      yAxis = yAxis?.let { XdfTableAxis(id = "y_$id", title = it.title, units = it.units, elementCount = rows, values = it.values) },
    )
  }
}

data class WinOlsMapPack(
  val name: String,
  val ecuFamily: EcuFamily,
  val maps: List<WinOlsMapEntry>,
  val importNotice: String? = null,
)
