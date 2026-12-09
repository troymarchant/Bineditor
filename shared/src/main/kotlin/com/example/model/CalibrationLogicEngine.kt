package com.example.model

import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln

enum class TransferFunctionType(val label: String) {
  LINEAR("Linear (m·x + b)"),
  LOGARITHMIC("Logarithmic (a·ln(x+1) + b)"),
}

enum class PhysicalUnitMode(
  val label: String,
  val shortUnit: String,
  val defaultTransfer: TransferFunctionType,
  val slopeA: Double,
  val offsetB: Double,
  val precision: Int,
) {
  RAW_HEX("Raw Hex Byte", "Hex", TransferFunctionType.LINEAR, 1.0, 0.0, 0),
  DECIMAL("Raw Decimal", "Dec", TransferFunctionType.LINEAR, 1.0, 0.0, 0),
  PERCENTAGE("Load / Duty (%)", "%", TransferFunctionType.LINEAR, 100.0 / 255.0, 0.0, 1),
  LAMBDA("Lambda (λ)", "λ", TransferFunctionType.LINEAR, 0.65 / 255.0, 0.65, 3),
  AFR("Air-Fuel Ratio (AFR)", "AFR", TransferFunctionType.LINEAR, (0.65 * 14.7) / 255.0, 0.65 * 14.7, 2),
  TIMING_ADVANCE_DEG("Timing Advance (° BTDC)", "°", TransferFunctionType.LINEAR, 0.5, -20.0, 1),
  EGT_CELSIUS("EGT Temp (°C • Log)", "°C", TransferFunctionType.LOGARITHMIC, 185.0, 120.0, 0),
  BOOST_KPA("Boost Pressure (kPa)", "kPa", TransferFunctionType.LINEAR, 250.0 / 255.0, 100.0, 1),
  VE_PERCENT("Volumetric Efficiency (%)", "% VE", TransferFunctionType.LINEAR, 130.0 / 255.0, 10.0, 1),
  TORQUE_NM("Engine Torque (Nm)", "Nm", TransferFunctionType.LINEAR, 3.0, 0.0, 0),
}

data class CalibrationFormulaSpec(
  val transferType: TransferFunctionType = TransferFunctionType.LINEAR,
  val factorOrA: Double = 1.0,
  val offsetB: Double = 0.0,
  val unitSuffix: String = "",
  val decimals: Int = 2,
)

data class CalibrationMapPreset(
  val id: String,
  val name: String,
  val description: String,
  val rows: Int,
  val cols: Int,
  val unitMode: PhysicalUnitMode,
  val wordFormat: WinOlsWordFormat = WinOlsWordFormat.UBYTE,
)

/**
 * Mathematical Calibration Logic Engine for mapping raw hex bytes/words
 * into real physical automotive parameters via Linear and Logarithmic curves.
 */
object CalibrationLogicEngine {

  val builtInPresets: List<CalibrationMapPreset> = listOf(
    CalibrationMapPreset(
      id = "preset_spark_b5913",
      name = "High-Octane Spark Timing (8×8)",
      description = "0.5 * raw - 20.0 (° BTDC Ignition Advance)",
      rows = 8,
      cols = 8,
      unitMode = PhysicalUnitMode.TIMING_ADVANCE_DEG,
    ),
    CalibrationMapPreset(
      id = "preset_afr_lambda",
      name = "Target AFR / Lambda Fuel Map (8×8)",
      description = "14.7 * (0.65 + raw * 0.00255) Stoichiometric fueling curve",
      rows = 8,
      cols = 8,
      unitMode = PhysicalUnitMode.AFR,
    ),
    CalibrationMapPreset(
      id = "preset_ve_main",
      name = "Main VE Airflow Matrix (12×12)",
      description = "10.0 + raw * (130 / 255) % Volumetric Efficiency",
      rows = 12,
      cols = 12,
      unitMode = PhysicalUnitMode.VE_PERCENT,
    ),
    CalibrationMapPreset(
      id = "preset_egt_protection",
      name = "EGT Component Protection (Log °C)",
      description = "Logarithmic thermocouple curve 185 * ln(x+1) + 120 °C",
      rows = 8,
      cols = 8,
      unitMode = PhysicalUnitMode.EGT_CELSIUS,
    ),
    CalibrationMapPreset(
      id = "preset_boost_target",
      name = "Turbo Boost Target (8×8 kPa)",
      description = "100.0 + raw * (250 / 255) kPa absolute boost pressure",
      rows = 8,
      cols = 8,
      unitMode = PhysicalUnitMode.BOOST_KPA,
    ),
  )

  fun formulaForMode(mode: PhysicalUnitMode): CalibrationFormulaSpec {
    return CalibrationFormulaSpec(
      transferType = mode.defaultTransfer,
      factorOrA = mode.slopeA,
      offsetB = mode.offsetB,
      unitSuffix = mode.shortUnit,
      decimals = mode.precision,
    )
  }

  /**
   * Forward transform: Raw hexadecimal/numeric value -> Physical automotive engineering value.
   */
  fun rawToPhysical(rawValue: Double, spec: CalibrationFormulaSpec): Double {
    return when (spec.transferType) {
      TransferFunctionType.LINEAR -> rawValue * spec.factorOrA + spec.offsetB
      TransferFunctionType.LOGARITHMIC -> {
        val safeArg = (rawValue + 1.0).coerceAtLeast(1.0)
        spec.factorOrA * ln(safeArg) + spec.offsetB
      }
    }
  }

  /**
   * Convenience forward transform for built-in automotive physical unit modes.
   */
  fun rawToPhysical(rawValue: Double, mode: PhysicalUnitMode): Double {
    return rawToPhysical(rawValue, formulaForMode(mode))
  }

  /**
   * Inverse transform: Physical automotive value -> Raw numeric value (e.g., for writing back to hex).
   */
  fun physicalToRaw(physicalValue: Double, spec: CalibrationFormulaSpec): Double {
    return when (spec.transferType) {
      TransferFunctionType.LINEAR -> {
        if (spec.factorOrA == 0.0) physicalValue else (physicalValue - spec.offsetB) / spec.factorOrA
      }
      TransferFunctionType.LOGARITHMIC -> {
        if (spec.factorOrA == 0.0) {
          0.0
        } else {
          val exponent = ((physicalValue - spec.offsetB) / spec.factorOrA).coerceIn(-20.0, 20.0)
          (exp(exponent) - 1.0).coerceAtLeast(0.0)
        }
      }
    }
  }

  fun physicalToRawByte(physicalValue: Double, mode: PhysicalUnitMode): Byte {
    val raw = physicalToRaw(physicalValue, formulaForMode(mode))
    return raw.toInt().coerceIn(0, 255).toByte()
  }

  fun formatCellValue(rawByte: Int, mode: PhysicalUnitMode): String {
    val cleanByte = rawByte and 0xFF
    if (mode == PhysicalUnitMode.RAW_HEX) {
      return "%02X".format(Locale.US, cleanByte)
    }
    if (mode == PhysicalUnitMode.DECIMAL) {
      return cleanByte.toString()
    }
    val physical = rawToPhysical(cleanByte.toDouble(), mode)
    return when (mode.precision) {
      0 -> "%.0f".format(Locale.US, physical)
      1 -> "%.1f".format(Locale.US, physical)
      2 -> "%.2f".format(Locale.US, physical)
      else -> "%.3f".format(Locale.US, physical)
    }
  }

  fun inferUnitModeFromTitle(title: String, units: String = ""): PhysicalUnitMode {
    val combined = "$title $units".uppercase(Locale.US)
    return when {
      combined.contains("SPARK") || combined.contains("TIMING") || combined.contains("IGN") || combined.contains("BTDC") ->
        PhysicalUnitMode.TIMING_ADVANCE_DEG
      combined.contains("EGT") || combined.contains("EXHAUST TEMP") ->
        PhysicalUnitMode.EGT_CELSIUS
      combined.contains("LAMBDA") || combined.contains("λ") ->
        PhysicalUnitMode.LAMBDA
      combined.contains("AFR") || combined.contains("AIR FUEL") || combined.contains("AIR-FUEL") ->
        PhysicalUnitMode.AFR
      combined.contains("BOOST") || combined.contains("TURBO") || combined.contains("N75") ->
        PhysicalUnitMode.BOOST_KPA
      combined.contains("VE") || combined.contains("AIRFLOW") || combined.contains("VOLUMETRIC") ->
        PhysicalUnitMode.VE_PERCENT
      combined.contains("TORQUE") || combined.contains("DRIVER WISH") || combined.contains("NM") ->
        PhysicalUnitMode.TORQUE_NM
      else -> PhysicalUnitMode.PERCENTAGE
    }
  }
}
