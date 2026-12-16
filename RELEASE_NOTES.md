# HexBin Release Notes

## Version 28.0 (Build 28) — December 16, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

### Highlights
- **Dependency Flowchart Overhaul & Safe Topology Layout:**
  - Rebuilt the interactive Parameter Dependency & Ripple Flowchart around `DependencyFlowchartEngine` so nodes and causal airflow/fuel/spark/torque edges bind dynamically to discovered binary maps instead of remaining static demo blocks.
  - Fixed narrow-viewport box collisions and right-edge clipping with safe-inset coordinate normalization, proportional ellipsis bounds, and clean single-step telemetry formatting.
- **Found Maps Sidebar & Open-In-Tab Workflow:**
  - Added a responsive **Found Maps Sidebar** (docked side rail on tablets/wide screens and animated drawer on phones) listing all discovered **WinOLS Project**, **Auto-Scanned Potential**, and **TunerPro XDF** maps with instant search, source filter chips, and an inline **Scan** action.
  - Added one-tap **Open into Tab** controls and an **Open Map Tabs Strip** across Android and Windows Desktop so any found map launches straight into **WinOLS Studio**, **TunerPro XDF (Tables)**, **3D Surface**, or **Hex View** at its exact binary offset.

---

### Google Play Console "What's New" (Copy-Paste Ready, Under 500 Characters)

```text
Version 28.0 upgrades the Parameter Dependency Flowchart and map navigation:
• Added a Found Maps Sidebar listing all WinOLS Project, Potential Scan, and TunerPro XDF maps with search and source filters.
• Open any discovered map directly from the sidebar or flowchart inspector into WinOLS Studio, TunerPro XDF Tables, 3D Surface, or Hex View tabs.
• Fixed flowchart node overlap, edge clipping, and telemetry readout formatting on compact and tablet screens.
```

---

## Version 25.0 (Build 25) — December 15, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

### Highlights
- **Google Play Version 25.0 (`versionCode 25`):** Updated release build version metadata and aligned automated test verification cleanly across version bumps.
- **Gradle & Build Pipeline Optimization:**
  - Kept the Gradle daemon enabled by default for responsive interactive builds while standardizing isolated `--no-daemon` CLI and CI execution for tests, release R8 checks, and APK packaging.
  - Hardened CI verification to validate release R8 DEX minification and vital release lint alongside multi-module JVM and Robolectric tests.
- **Startup & Stability Verification:**
  - Improved Robolectric `MainActivity` launch test lifecycle cleanup (`ActivityScenario`) to prevent UI idle timeouts across full-suite test runs.
  - Verified R8 code shrinking/obfuscation, startup DEX layout prioritization (Google Sign-In, Cloud Firestore sync, and Google Play Billing), and all 56 unit and Robolectric tests.

---

## Version 24.0 (Build 24) — December 14, 2026

### Highlights
- **Release Code Obfuscation & R8 Optimization:**
  - Enabled R8 full-mode code shrinking, class repackaging, obfuscation, and optimized resource shrinking for release builds while preserving Play Console stacktrace mapping (`mapping.txt`).
  - Tightened keep rules for Firestore DTO reflection (`ProMemberRecord`, `CloudBinaryRecord`, `CloudBookmarkRecord`) without blocking R8 obfuscation of `BinEditorViewModel` and helper classes.
- **DEX Bytecode & Startup Layout Optimization:**
  - Configured zero-dependency startup DEX layout optimization (`startup-prof.txt`) prioritizing app launch, Google Sign-In, Cloud Firestore sync, and Google Play Billing in the primary `classes.dex`.
  - Enabled selective release log stripping for verbose and debug `Log` calls while preserving warning and error diagnostics.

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
