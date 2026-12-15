# HexBin Release Notes

## Version 24.0 (Build 24) — December 14, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

### Highlights
- **Release Code Obfuscation & R8 Optimization:**
  - Enabled R8 full-mode code shrinking, class repackaging, obfuscation, and optimized resource shrinking for release builds while preserving Play Console stacktrace mapping (`mapping.txt`).
  - Tightened keep rules for Firestore DTO reflection (`ProMemberRecord`, `CloudBinaryRecord`, `CloudBookmarkRecord`) without blocking R8 obfuscation of `BinEditorViewModel` and helper classes.
- **DEX Bytecode & Startup Layout Optimization:**
  - Configured zero-dependency startup DEX layout optimization (`startup-prof.txt`) prioritizing app launch, Google Sign-In, Cloud Firestore sync, and Google Play Billing in the primary `classes.dex`.
  - Enabled selective release log stripping for verbose and debug `Log` calls while preserving warning and error diagnostics.
- **Release Verification:**
  - Verified R8 release minification, vital release lint analysis, and Robolectric/JVM unit tests for Version 24.0 (`versionCode 24`).

---

### Google Play Console "What's New" (Copy-Paste Ready, Under 500 Characters)

```text
Version 24.0 improves app startup speed, size, and release security:
• Enabled R8 code optimization, resource shrinking, and obfuscation for smaller release installs.
• Prioritized Google Sign-In, Cloud Sync, and Play Billing startup paths in the primary DEX layout.
• Removed debug logging overhead from release builds while keeping stability diagnostics active.
• Retains Pro Members license sync, Privacy Policy access, and full ECU/binary tools.
```

---

## Version 23.0 (Build 23) — December 14, 2026

### Highlights
- **Google Play Release Update (v23.0 / versionCode 23):** Updated build version metadata and aligned unit test verification for Google Play Console publishing.
- **HexBin Pro Members Account & License Verification:**
  - Added optional Google Sign-In powered by Android Credential Manager and Firebase Authentication.
  - Added Pro Members Firestore storage for verified Google Play Billing (`hexbin_pro_unlock`) purchases, custom member usernames, and cross-device Pro license restoration.
  - Added direct in-app account deletion controls for Pro Member cloud records under **Settings** and the **Pro Upgrade** dialog.
- **Integrated Privacy Policy & Hosted URL:**
  - Added an interactive in-app **Privacy Policy** dialog accessible from **Settings**, **Cloud Sync**, and **Pro Upgrade**.
  - Added configurable privacy policy URL support defaulting to `https://gen-lang-client-0528524260.web.app/privacy-policy.html`, backed by static HTML documentation in `docs/privacy-policy.html`.
- **Security & Reliability:**
  - Hardened Firestore security rules to enforce user-scoped access control and verified purchase metadata validation.

---

## Core Platform Capabilities
- **Binary & Hex Workstation:** View, search, compare, and edit `.bin` files with side-by-side hex/ASCII/UTF-8/UTF-16LE inspection, byte translation, fill/macro tools, and snapshot undo history.
- **ECU Calibration & Maps:** Interactive 2D graphs, 3D calibration surface views, TunerPro `.xdf` profile parsing, WinOLS map detection, and EFI/HPT parameter navigation.
- **Checksums & Multi-Format Export:** Built-in CRC32, hash calculators, and ECU checksum repair suites alongside universal export (`.bin`, `.hex`, `.s19`, `.json`, `.csv`, `.c`, `.txt`).
- **Diagnostics & Hardware Connectivity:** OBD-II fault & I/M readiness tools with USB OTG (`J2534` / serial) and Bluetooth adapter support (`neverForLocation`), plus Windows companion package export.
