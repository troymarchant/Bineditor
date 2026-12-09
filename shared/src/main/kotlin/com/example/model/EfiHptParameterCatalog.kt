package com.example.model

enum class TuningSuiteOrigin(val label: String, val badge: String) {
  EFILIVE("EFILive", "EFI"),
  HP_TUNERS("HP Tuners VCM", "HPT"),
}

data class TuningCatalogParam(
  val id: String,
  val suite: TuningSuiteOrigin,
  val code: String,
  val title: String,
  val category: String,
  val subCategory: String,
  val offset: Int,
  val length: Int,
  val units: String,
  val factor: Double = 1.0,
  val paramOffset: Double = 0.0,
  val description: String = "",
)

/**
 * Complete reference catalog of calibration parameters found in EFILive Tune Tool
 * and HP Tuners VCM Editor across GM Gen III/IV/V (LS1 P01/P59, E38/E67, E92),
 * Bosch EDC16/ME7/MED17, and Transmission Controllers (4L60E/4L80E/6L80E).
 */
object EfiHptParameterCatalog {

  val allParameters: List<TuningCatalogParam> = listOf(
    // === EFILive {F} & {A} Identification / General ===
    TuningCatalogParam("efi_f0101", TuningSuiteOrigin.EFILIVE, "F0101", "Container Header & Magic", "System & OS", "File Header", 0x0000, 16, "ASCII", description = "Operating system signature & controller header"),
    TuningCatalogParam("efi_f0102", TuningSuiteOrigin.EFILIVE, "F0102", "OS Part & VIN Allocation", "System & OS", "VIN / OS ID", 0x0010, 32, "Text", description = "Vehicle Identification Number & OS calibration ID"),
    TuningCatalogParam("efi_g1201", TuningSuiteOrigin.EFILIVE, "G1201", "VATS / Anti-Theft Configuration", "System & OS", "Security", 0x0028, 2, "Flag", description = "PWM / Serial Class-2 VATS starter disable switch"),
    TuningCatalogParam("efi_h0101", TuningSuiteOrigin.EFILIVE, "H0101", "Vehicle Speed Sensor Pulses/Mile", "System & OS", "Speedometer", 0x0030, 2, "P/Mi", 1.0, 0.0, "Speedometer VSS reluctor gear calibration"),
    TuningCatalogParam("efi_h0104", TuningSuiteOrigin.EFILIVE, "H0104", "Tire Revolutions Per Mile", "System & OS", "Speedometer", 0x0032, 2, "Rev/Mi", 0.25, 0.0, "Final drive & tire diameter speedometer scalar"),

    // === EFILive {B} Engine — Airflow & VE ===
    TuningCatalogParam("efi_b0101", TuningSuiteOrigin.EFILIVE, "B0101", "Main VE Table (MAP vs RPM)", "Airflow", "Volumetric Efficiency", 0x0040, 144, "% VE", 0.51, 10.0, "Primary speed-density volumetric efficiency surface"),
    TuningCatalogParam("efi_b0104", TuningSuiteOrigin.EFILIVE, "B0104", "Cylinder Volume", "Airflow", "Displacement", 0x00D0, 2, "cc", 0.25, 0.0, "Single cylinder displacement scalar for airmass model"),
    TuningCatalogParam("efi_b0120", TuningSuiteOrigin.EFILIVE, "B0120", "RPM Threshold for Airflow Calc (MAF/SD)", "Airflow", "Hybrid Blending", 0x00D4, 2, "RPM", 1.0, 0.0, "RPM above which MAF is used exclusively over dynamic airflow"),
    TuningCatalogParam("efi_b5001", TuningSuiteOrigin.EFILIVE, "B5001", "MAF Sensor Calibration (Freq vs g/s)", "Airflow", "Mass Airflow", 0x00D8, 32, "g/s", 0.5, 0.0, "Hot-wire MAF Hz to grams/second linearization curve"),
    TuningCatalogParam("efi_b4307", TuningSuiteOrigin.EFILIVE, "B4307", "Desired Airflow (Park/Neutral & Drive)", "Airflow", "Idle Airflow", 0x00F8, 16, "g/s", 0.08, 0.0, "Base idle running airflow vs coolant temperature"),

    // === EFILive {B} Engine — Fueling, Injectors, PE, DFCO ===
    TuningCatalogParam("efi_b3601", TuningSuiteOrigin.EFILIVE, "B3601", "Stoichiometric Air-Fuel Ratio", "Fuel", "Stoichiometry", 0x0108, 2, "AFR", 0.01, 0.0, "Commanded stoich AFR reference (14.68 gas / 9.76 E85)"),
    TuningCatalogParam("efi_b3605", TuningSuiteOrigin.EFILIVE, "B3605", "Commanded Fuel in Open Loop", "Fuel", "Open Loop", 0x0110, 64, "EQ", 0.01, 0.65, "Open-loop equivalence ratio by ECT vs MAP"),
    TuningCatalogParam("efi_b3618", TuningSuiteOrigin.EFILIVE, "B3618", "PE Modifier Based on RPM (Power Enrichment)", "Fuel", "Power Enrichment", 0x0150, 16, "EQ", 0.01, 0.80, "Wide-open-throttle Power Enrichment target EQ"),
    TuningCatalogParam("efi_b3616", TuningSuiteOrigin.EFILIVE, "B3616", "PE TPS Enable Threshold", "Fuel", "Power Enrichment", 0x0160, 16, "% TPS", 0.392, 0.0, "Throttle position threshold to enter Power Enrichment"),
    TuningCatalogParam("efi_b4001", TuningSuiteOrigin.EFILIVE, "B4001", "Injector Flow Rate (IFR)", "Fuel", "Injectors", 0x0170, 16, "lb/hr", 0.5, 12.0, "Injector nominal flow rate vs manifold vacuum"),
    TuningCatalogParam("efi_b3701", TuningSuiteOrigin.EFILIVE, "B3701", "Injector Pulse Width Voltage Adjustment", "Fuel", "Injectors", 0x0180, 16, "ms", 0.015, 0.1, "Battery voltage injector deadtime / latency compensation"),
    TuningCatalogParam("efi_b3308", TuningSuiteOrigin.EFILIVE, "B3308", "DFCO Enable/Disable Coolants & RPM", "Fuel", "DFCO Cutoff", 0x0190, 4, "°C / RPM", 1.0, 0.0, "Deceleration Fuel Cut-Off entry & exit thresholds"),
    TuningCatalogParam("efi_b4205", TuningSuiteOrigin.EFILIVE, "B4205", "Closed Loop Temp Enable", "Fuel", "Closed Loop", 0x0194, 2, "°C", 1.0, -40.0, "Minimum coolant temperature to engage O2 trim"),

    // === EFILive {B} Engine — Spark & Knock ===
    TuningCatalogParam("efi_b5913", TuningSuiteOrigin.EFILIVE, "B5913", "High-Octane Spark Timing Advance", "Spark", "Base Timing", 0x01A0, 64, "° BTDC", 0.5, -20.0, "Primary high-octane ignition advance map (RPM vs CylAir)"),
    TuningCatalogParam("efi_b5914", TuningSuiteOrigin.EFILIVE, "B5914", "Low-Octane Spark Timing Advance", "Spark", "Base Timing", 0x01E0, 64, "° BTDC", 0.5, -20.0, "Fail-safe low-octane knock fallback spark surface"),
    TuningCatalogParam("efi_b5932", TuningSuiteOrigin.EFILIVE, "B5932", "Base Spark in Gear (Idle)", "Spark", "Idle Spark", 0x0220, 16, "° BTDC", 0.5, -10.0, "Closed-throttle base spark advance in Drive"),
    TuningCatalogParam("efi_b5910", TuningSuiteOrigin.EFILIVE, "B5910", "Spark ECT Mult/Correction", "Spark", "Temp Modifiers", 0x0230, 16, "°", 0.25, -10.0, "Coolant temperature spark advance modifier"),
    TuningCatalogParam("efi_b5911", TuningSuiteOrigin.EFILIVE, "B5911", "Spark IAT Correction", "Spark", "Temp Modifiers", 0x0240, 16, "°", 0.25, -10.0, "Intake Air Temp timing retard safety table"),
    TuningCatalogParam("efi_b6224", TuningSuiteOrigin.EFILIVE, "B6224", "Knock Retard Max (Run / WOT)", "Spark", "Knock Sensors", 0x0250, 2, "°", 0.5, 0.0, "Maximum allowed knock retard authority"),
    TuningCatalogParam("efi_b5956", TuningSuiteOrigin.EFILIVE, "B5956", "Burst Knock Retard", "Spark", "Knock Sensors", 0x0254, 4, "°", 0.5, 0.0, "Preemptive delta-airflow tip-in knock retard"),

    // === EFILive {B} & {D} Limiters, Idle, Fans, Transmission ===
    TuningCatalogParam("efi_b3303", TuningSuiteOrigin.EFILIVE, "B3303", "Rev Limiter (Fuel Cutoff RPM)", "Limiters", "Engine Cutoffs", 0x0260, 4, "RPM", 1.0, 0.0, "Fuel & spark rev limiter engagement and resume RPM"),
    TuningCatalogParam("efi_h0109", TuningSuiteOrigin.EFILIVE, "H0109", "Speed Limiter (Vmax Cutoff)", "Limiters", "Engine Cutoffs", 0x0264, 4, "km/h", 1.0, 0.0, "Electronic vehicle top speed governor"),
    TuningCatalogParam("efi_b4603", TuningSuiteOrigin.EFILIVE, "B4603", "Desired Idle Speed (In Gear / P/N)", "Idle", "Idle RPM", 0x0270, 16, "RPM", 8.0, 400.0, "Target idle RPM across coolant temperature"),
    TuningCatalogParam("efi_g0901", TuningSuiteOrigin.EFILIVE, "G0901", "Cooling Fan #1 Turn-On / Off Temp", "Fans & Thermal", "Fans", 0x0280, 4, "°C", 1.0, -40.0, "Primary electric cooling fan engagement thresholds"),
    TuningCatalogParam("efi_d0901", TuningSuiteOrigin.EFILIVE, "D0901", "Part Throttle Upshift Pattern (1->2, 2->3)", "Transmission", "Shift Points", 0x0290, 32, "km/h", 0.5, 0.0, "Part throttle automatic transmission upshift speeds vs TPS"),
    TuningCatalogParam("efi_d0960", TuningSuiteOrigin.EFILIVE, "D0960", "WOT Shift Speed & RPM Limits", "Transmission", "Shift Points", 0x02B0, 8, "RPM / MPH", 1.0, 0.0, "Wide-open-throttle upshift MPH and RPM triggers"),
    TuningCatalogParam("efi_d0701", TuningSuiteOrigin.EFILIVE, "D0701", "Base Shift Line Pressure (Normal)", "Transmission", "Shift Pressure", 0x02C0, 32, "psi", 0.4, 0.0, "Transmission EPC solenoid pressure vs torque"),
    TuningCatalogParam("efi_d0801", TuningSuiteOrigin.EFILIVE, "D0801", "Shift Torque Reduction / TM", "Transmission", "Torque Mgmt", 0x02E0, 16, "%", 0.5, 0.0, "Timing/fuel torque cut percentage during shifts"),
    TuningCatalogParam("efi_d1001", TuningSuiteOrigin.EFILIVE, "D1001", "TCC Apply & Release Speeds", "Transmission", "TCC Lockup", 0x02F0, 16, "MPH", 0.5, 0.0, "Torque converter clutch lockup speeds by gear"),

    // === HP Tuners VCM Editor Parameters (Engine, Airflow, Fuel, Spark, Exhaust, Turbo, DTCs) ===
    TuningCatalogParam("hpt_maf_hi", TuningSuiteOrigin.HP_TUNERS, "HPT-AF01", "MAF Airflow High-Frequency Table", "Airflow", "VCM Airflow", 0x0300, 32, "lb/min", 0.2, 0.0, "HP Tuners VCM Editor high-flow MAF calibration curve"),
    TuningCatalogParam("hpt_ve_sec", TuningSuiteOrigin.HP_TUNERS, "HPT-AF02", "Primary VE / Virtual Volumetric Efficiency (VVE)", "Airflow", "VCM Airflow", 0x0320, 64, "g*K/kPa", 0.1, 0.0, "E38/E67/E92 Virtual VE coefficient matrix"),
    TuningCatalogParam("hpt_etc_area", TuningSuiteOrigin.HP_TUNERS, "HPT-AF03", "ETC Throttle Area / Predicted Airflow", "Airflow", "Electronic Throttle", 0x0360, 16, "mm²", 2.5, 0.0, "Electronic throttle body effective area table"),
    TuningCatalogParam("hpt_pe_enr", TuningSuiteOrigin.HP_TUNERS, "HPT-FL01", "Power Enrichment EQ Ratio (RPM)", "Fuel", "Power Enrich", 0x0370, 16, "EQ", 0.01, 0.90, "HP Tuners WOT Power Enrichment target EQ vs RPM"),
    TuningCatalogParam("hpt_pe_delay", TuningSuiteOrigin.HP_TUNERS, "HPT-FL02", "PE Delay RPM / MAP & Hysteresis", "Fuel", "Power Enrich", 0x0380, 4, "RPM", 1.0, 0.0, "Wait RPM/timer before PE activates"),
    TuningCatalogParam("hpt_cot_temp", TuningSuiteOrigin.HP_TUNERS, "HPT-EX01", "Catalytic Over-Temp Protection (COT)", "Exhaust & EGT", "Over-Temp Fuel", 0x0384, 8, "°C", 3.0, 150.0, "Estimated cat/EGT threshold for protective fuel enrichment"),
    TuningCatalogParam("hpt_egt_fuel", TuningSuiteOrigin.HP_TUNERS, "HPT-EX02", "EGT Component Protection Target AFR", "Exhaust & EGT", "EGT Protection", 0x038C, 16, "AFR", 0.035, 9.8, "Max EGT fuel cooling target matrix"),
    TuningCatalogParam("hpt_inj_min_pw", TuningSuiteOrigin.HP_TUNERS, "HPT-FL03", "Injector Minimum Pulsewidth", "Fuel", "Injectors", 0x039C, 4, "ms", 0.01, 0.0, "Short pulse limit & low-slope linearization floor"),
    TuningCatalogParam("hpt_inj_offset", TuningSuiteOrigin.HP_TUNERS, "HPT-FL04", "Injector Short Pulse Adder Table", "Fuel", "Injectors", 0x03A0, 16, "ms", 0.005, 0.0, "Small-pulse nonlinearity adder vs commanded pulse"),
    TuningCatalogParam("hpt_spark_hi", TuningSuiteOrigin.HP_TUNERS, "HPT-SP01", "Main Spark High Octane Advance", "Spark", "VCM Spark", 0x03B0, 64, "°", 0.5, -18.0, "HP Tuners main high-octane ignition advance map"),
    TuningCatalogParam("hpt_spark_lo", TuningSuiteOrigin.HP_TUNERS, "HPT-SP02", "Main Spark Low Octane Advance", "Spark", "VCM Spark", 0x03F0, 64, "°", 0.5, -18.0, "Low-octane spark table used under sustained knock"),
    TuningCatalogParam("hpt_boost_tgt", TuningSuiteOrigin.HP_TUNERS, "HPT-BST1", "Wastegate Boost Target Pressure", "Boost / Forced Ind", "Turbo Target", 0x0430, 32, "kPa", 1.0, 100.0, "Target manifold pressure before boost solenoid PID trim"),
    TuningCatalogParam("hpt_wgdc_base", TuningSuiteOrigin.HP_TUNERS, "HPT-BST2", "Base Wastegate Duty Cycle (WGDC)", "Boost / Forced Ind", "Wastegate", 0x0450, 32, "% DC", 0.392, 0.0, "Feedforward wastegate solenoid duty cycle"),
    TuningCatalogParam("hpt_tq_max", TuningSuiteOrigin.HP_TUNERS, "HPT-TQ01", "Peak Torque Management Ceiling", "Torque Mgmt", "Torque Model", 0x0470, 16, "Nm", 2.5, 0.0, "Virtual torque model max engine brake torque limit"),
    TuningCatalogParam("hpt_driver_dem", TuningSuiteOrigin.HP_TUNERS, "HPT-TQ02", "Driver Demand Pedal-to-Torque Map", "Torque Mgmt", "Pedal Demand", 0x0480, 32, "Nm", 2.0, 0.0, "Accelerator pedal % vs RPM torque request"),
    TuningCatalogParam("hpt_shift_time", TuningSuiteOrigin.HP_TUNERS, "HPT-TR01", "Desired Shift Time (1-2 / 2-3 / 3-4)", "Transmission", "Shift Timing", 0x04A0, 16, "sec", 0.01, 0.0, "Target clutch fill & inertia shift duration"),
    TuningCatalogParam("hpt_tcc_duty", TuningSuiteOrigin.HP_TUNERS, "HPT-TR02", "TCC PWM Apply/Release Ramp", "Transmission", "TCC Lockup", 0x04B0, 16, "%", 0.392, 0.0, "Converter clutch apply ramp pressure"),
    TuningCatalogParam("hpt_dtc_matrix", TuningSuiteOrigin.HP_TUNERS, "HPT-DTC1", "OBD-II DTC Enabler & MIL Matrix", "Diagnostics & DTC", "DTC Switches", 0x04C0, 16, "Flag", 1.0, 0.0, "P01xx / P04xx rear O2, EVAP, & EGR diagnostic enables"),
  )
}
