# HexBin Release Notes

## Version 23.0 (Build 23) — December 14, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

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
  - Verified release Kotlin compilation, release lint analysis, and automated Robolectric/JVM unit tests.

---

### Google Play Console "What's New" (Copy-Paste Ready, Under 500 Characters)

```text
Version 23.0 brings enhanced Pro license support and transparency updates:
• Sign in with Google to link and restore your verified HexBin Pro unlock across devices.
• Register a custom Pro member username and manage or delete your cloud profile in Settings.
• View our integrated Privacy Policy and hosted policy link directly from Settings, Cloud Sync, and Pro Upgrade.
• Stability, security rule hardening, and build compatibility improvements.
```

---

## Core Platform Capabilities
- **Binary & Hex Workstation:** View, search, compare, and edit `.bin` files with side-by-side hex/ASCII/UTF-8/UTF-16LE inspection, byte translation, fill/macro tools, and snapshot undo history.
- **ECU Calibration & Maps:** Interactive 2D graphs, 3D calibration surface views, TunerPro `.xdf` profile parsing, WinOLS map detection, and EFI/HPT parameter navigation.
- **Checksums & Multi-Format Export:** Built-in CRC32, hash calculators, and ECU checksum repair suites alongside universal export (`.bin`, `.hex`, `.s19`, `.json`, `.csv`, `.c`, `.txt`).
- **Diagnostics & Hardware Connectivity:** OBD-II fault & I/M readiness tools with USB OTG (`J2534` / serial) and Bluetooth adapter support (`neverForLocation`), plus Windows companion package export.
