package com.example.model

enum class DisplayDensity(
  val label: String,
  val description: String,
  val cellWidthDp: Int,
  val cellHeightDp: Int,
  val fontSizeSp: Int,
  val rowSpacingDp: Int,
) {
  COMPACT(
    label = "Compact",
    description = "High density for scanning large calibration blocks",
    cellWidthDp = 21,
    cellHeightDp = 20,
    fontSizeSp = 10,
    rowSpacingDp = 1
  ),
  STANDARD(
    label = "Standard",
    description = "Balanced grid spacing and legible monospace cells",
    cellWidthDp = 24,
    cellHeightDp = 24,
    fontSizeSp = 12,
    rowSpacingDp = 2
  ),
  COMFORTABLE(
    label = "Comfortable",
    description = "Larger touch targets and generous row padding",
    cellWidthDp = 30,
    cellHeightDp = 30,
    fontSizeSp = 13,
    rowSpacingDp = 4
  )
}

enum class NumberFormatRadix(
  val label: String,
  val shortTag: String,
  val sampleByte: String,
  val sampleAddress: String,
) {
  HEX(
    label = "Hexadecimal (Base-16)",
    shortTag = "HEX",
    sampleByte = "4A",
    sampleAddress = "0x000180"
  ),
  DECIMAL(
    label = "Decimal (Base-10)",
    shortTag = "DEC",
    sampleByte = "074",
    sampleAddress = "0000384"
  )
}

enum class EndiannessPreference(
  val label: String,
  val shortTag: String,
) {
  LITTLE_ENDIAN(
    label = "Little-Endian (GM LS / Intel x86)",
    shortTag = "LE"
  ),
  BIG_ENDIAN(
    label = "Big-Endian (Motorola / PowerPC)",
    shortTag = "BE"
  )
}

data class AppSettingsState(
  // Appearance & Theme
  val darkThemeEnabled: Boolean = true,
  // Display Density
  val displayDensity: DisplayDensity = DisplayDensity.STANDARD,
  val bytesPerRow: Int = 8,
  val showAsciiColumn: Boolean = true,
  // Data Format Preferences (Hex / Decimal)
  val byteFormat: NumberFormatRadix = NumberFormatRadix.HEX,
  val addressFormat: NumberFormatRadix = NumberFormatRadix.HEX,
  val defaultEndianness: EndiannessPreference = EndiannessPreference.LITTLE_ENDIAN,
  // Cloud Sync Toggles
  val cloudSyncEnabled: Boolean = false,
  val autoSyncOnSave: Boolean = false,
  val syncBookmarksToCloud: Boolean = true,
  val syncXdfProfilesToCloud: Boolean = true,
  // TunerPro XDF & Math Precision
  val xdfDecimalPrecision: Int = 2,
  val autoDetectXdfOnLoad: Boolean = true,
  // OBDX Pro VT Hardware & Flash Safety
  val obdxVpw4xEnabled: Boolean = true,
  val obdxMaxBlockBytes: Int = 4096,
  val confirmBeforeFlashWrite: Boolean = true,
  // Windows & Desktop Ergonomics
  val desktopHoverHighlightEnabled: Boolean = true,
  // Privacy Policy Hosted URL (Google Play Console App Content)
  val privacyPolicyUrl: String = PrivacyPolicyCatalog.DEFAULT_PRIVACY_POLICY_URL,
)
