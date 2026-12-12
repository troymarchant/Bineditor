package com.example.model

data class PrivacyPolicySection(
  val heading: String,
  val body: String,
)

object PrivacyPolicyCatalog {
  const val APP_NAME = "HexBin"
  const val PACKAGE_ID = "com.aistudio.bineditor.zqmvxr"
  const val EFFECTIVE_DATE = "December 12, 2026"
  const val CONTACT_EMAIL = "troymarchant127@gmail.com"
  const val DEFAULT_PRIVACY_POLICY_URL = "https://gen-lang-client-0528524260.web.app/privacy-policy.html"

  val sections: List<PrivacyPolicySection> = listOf(
    PrivacyPolicySection(
      heading = "1. Local Binary & Diagnostic File Processing",
      body = "Binary files (.bin), calibration definitions (.xdf), and exported tables are processed locally on your device. HexBin never uploads raw firmware or calibration files to external servers unless you explicitly enable optional Cloud Sync in Settings."
    ),
    PrivacyPolicySection(
      heading = "2. Google Sign-In, Pro Members Database & Credentials",
      body = "Optional sign-in uses Google Sign-In via Android Credential Manager and Firebase Authentication. HexBin never collects or stores plaintext account passwords in Firestore. When signed in with a verified Google Play Pro purchase (hexbin_pro_unlock), HexBin stores your Firebase UID, verified email, chosen Pro member username, Google Play order ID, and a SHA-256 digest of your purchase token in Cloud Firestore for license verification and multi-device restoration."
    ),
    PrivacyPolicySection(
      heading = "3. Google Play Billing",
      body = "In-app purchases for HexBin Pro are processed exclusively by Google Play Billing. HexBin does not collect, process, or store credit card numbers, billing addresses, or bank account details."
    ),
    PrivacyPolicySection(
      heading = "4. Hardware Permissions (USB Host & Bluetooth)",
      body = "USB OTG and Bluetooth permissions are used strictly to communicate with user-selected automotive OBD-II, CAN, or J2534 diagnostic adapters. Bluetooth scanning declares neverForLocation and is never used for location tracking."
    ),
    PrivacyPolicySection(
      heading = "5. Zero Advertising & No Data Selling",
      body = "HexBin contains no advertising SDKs, performs no cross-app behavioral tracking, and never sells or rents user data to third parties."
    ),
    PrivacyPolicySection(
      heading = "6. Data Retention & Account Deletion",
      body = "Signed-in users can delete their Pro Member database profile directly inside HexBin under Settings or Pro Upgrade, or request complete cloud data deletion by emailing $CONTACT_EMAIL."
    ),
  )

  fun sanitizeHttpUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.length > 500) return null
    val lower = trimmed.lowercase()
    if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null
    val afterScheme = trimmed.substringAfter("://")
    val host = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
    if (host.isBlank() || !host.contains('.') || host.contains(' ')) return null
    return trimmed
  }
}
