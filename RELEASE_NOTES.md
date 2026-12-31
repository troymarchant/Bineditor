# HexBin Release Notes

## Version 42.0 (Build 42) — December 30, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

### Highlights
- **GM Class 2 VPW (SAE J1850) AT Init, Mode 09 Info & Node `0x98` Sweep:**
  - Added pure protocol builders in `:shared` for the 5-command GM Class 2 VPW init (`AT D`, `AT AL`, `AT H1`, `AT S1`, `AT TP 2`), OBD-II Mode 09 queries (`AT SH 68 6A F1`, `09 02`, `09 04`, `09 06`), and the Node `0x98` dynamic read sweep (`AT SH 6C 98 F1`, `20`, `2CFE4A37013701`–`2CFE4A38003800`, 256 frames / 267 total).
  - Updated spaced AT command timeouts (`AT D`, `AT TP 2`, `09`, `2C`) and echo banner filtering.
  - Added real wire-I/O cancellable sequence runners with live TX/RX logs and Stop controls on both Android (USB OTG / Bluetooth SPP) and Windows Desktop (COM serial).
- **Prominent `ECM Read` Button:**
  - Added a dedicated, high-visibility **ECM Read** button to the main Android toolbar, the Windows Desktop top bar, and inside the diagnostics workspace / GM Class 2 panel on both platforms.
- **Cross-Platform Version Alignment (`42.0` / `42.0.0`):**
  - Synced Android (`versionCode = 42`, `versionName = "42.0"`), Windows Desktop (`packageVersion = "42.0.0"`), Windows download filenames (`HexBin_v42_Windows_Program.zip` & `HexBin_v42_Windows_Installer.bat`), install directory (`%LOCALAPPDATA%\HexBin_v42`), shortcuts (`HexBin v42.0 WinOLS.lnk`), `.bat` launchers, `README.md`, and `RELEASE_NOTES.md`.

---

### Google Play Console Release Notes (Paste Only This Block)

```xml
<en-US>
Version 42.0 adds GM Class 2 VPW tools and a direct ECM Read button:
• Added 5-command VPW init (AT D/AL/H1/S1/TP 2) and Mode 09 info queries.
• Added Node 0x98 2CFE4A 3701–3800 sweep with live TX/RX log and Stop button.
• Added a prominent ECM Read button to the toolbar and diagnostics view.
• Upgraded Windows downloads and desktop package to v42.0.
</en-US>
```

---

## Version 41.0 (Build 41) — December 26, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

### Highlights
- **New v41.0 Windows Download Package (`HexBin_v41_Windows_Program.zip` & `HexBin_v41_Windows_Installer.bat`):**
  - Updated all Windows download filenames, install path (`%LOCALAPPDATA%\HexBin_v41`), Desktop shortcut (`HexBin v41.0 WinOLS.lnk`), WinForms window titles, dialogs, banners, README, and in-app download dialog labels from `v21.0` to **`v41.0`**.
  - Includes all PowerShell scroll-fix hardening (clean `exit /b 0` before Base64 payload, no unescaped `&` in titles, `-STA` flags, single-line stderr reporting, `$script:IsRefreshing` resize guard, and no blocking COM probing during window resize).
- **Cross-Platform Version Alignment (`41.0` / `41.0.0`):**
  - Synced Android (`versionCode = 41`, `versionName = "41.0"`), Windows Desktop (`packageVersion = "41.0.0"`), `.bat` launchers, `README.md`, and `RELEASE_NOTES.md`.

---

### Google Play Console Release Notes (Paste Only This Block)

```xml
<en-US>
Version 41.0 delivers updated v41.0 Windows downloads and stability improvements:
• Upgraded Windows ZIP, installer BAT, shortcut, and GUI labels to v41.0.
• Keeps PowerShell scroll-loop, -STA, and clean single-line error fixes.
• Added WinForms resize re-entrancy guards and stopped COM polling on resize.
• Synced Android 41.0 and Windows Desktop 41.0.0 with VCX Nano primary.
</en-US>
```

---

## Version 38.0 (Build 38) — December 25, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

### Highlights
- **Windows Download PowerShell Scroll Loop & Installer Hardening:**
  - Fixed the unescaped `&` in `HexBin_v21_Windows_Installer.bat`'s `title` line that caused `cmd.exe` to execute `Launcher` as a command.
  - Replaced `goto :eof` with `exit /b 0` before the embedded Base64 payload in `HexBin_v21_Windows_Installer.bat` so `cmd.exe` can never fall through and scroll hundreds of Base64 lines across the console.
  - Hardened Base64 marker matching and whitespace stripping (`-replace '\s+',''`), wrapped extraction in `try/catch` with single-line stderr reporting, and passed `-STA` to both the Desktop shortcut and `start "" powershell.exe`.
  - Updated `Launch_HexBin_Windows.bat` and `Create_Desktop_Shortcut.bat` to use `powershell.exe`, explicit `exit /b`, safe `HEXBIN_DIR` env-var path handling, and crash-log path guidance (`%LOCALAPPDATA%\HexBin\ps_crash.log`).
  - Added `$script:IsRefreshing` re-entrancy guards, skipped blocking `obdx` COM probing during window `Resize`/auto-refreshes, disposed previous GDI+ curve bitmaps, and replaced `Write-Error` with clean `[Console]::Error.WriteLine`.
- **Cross-Platform Version Alignment (`38.0` / `38.0.0`):**
  - Synced Android (`versionCode = 38`, `versionName = "38.0"`), Windows Desktop (`packageVersion = "38.0.0"`), window title, status banner, `.bat` launchers, `README.md`, and `RELEASE_NOTES.md`.

---

### Google Play Console Release Notes (Paste Only This Block)

```xml
<en-US>
Version 38.0 fixes Windows download PowerShell scrolling and syncs v38.0:
• Fixed installer title & error and stopped fall-through into Base64 lines.
• Added -STA flags, safe Base64 decoding, and clean single-line error output.
• Added WinForms resize re-entrancy guards and stopped COM polling on resize.
• Synced Android 38.0 and Windows Desktop 38.0.0 with VCX Nano primary.
</en-US>
```

---

## Version 35.0 (Build 35) — December 23, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

### Highlights
- **Windows Startup Crash Hardening (Desktop `.MSI`/`.EXE` & Exported `.BAT`/`.PS1`):**
  - Deferred hardware auto-probing during desktop startup so COM ports and third-party J2534 DLLs are not probed before the window renders.
  - Added missing `java.xml` and `java.logging` modules to the packaged Windows `jpackage` runtime.
  - Added readable startup crash dialogs and automatic logs (`%LOCALAPPDATA%\HexBin\crash.log` for Desktop and `ps_crash.log` for the PowerShell WinForms script) so errors never close silently.
  - Added `-STA`, missing-script checks, `gradlew.bat` fallback, and `pause` handling to Windows launchers.
- **Cross-Platform Version Alignment (`35.0` / `35.0.0`):**
  - Synced Windows Desktop packaging (`35.0.0`), window title, status banner, `.bat` launchers, `README.md`, and `RELEASE_NOTES.md` with Android **Version 35.0 (Build 35)**.

---

### Google Play Console Release Notes (Paste Only This Block)

```xml
<en-US>
Version 35.0 hardens Windows startup and keeps VXDIAG VCX Nano primary:
• Fixed silent Windows startup exits with crash logs and safer init order.
• Added missing runtime modules and -STA launcher error handling.
• VXDIAG VCX Nano primary ranking with Windows COM port & AT console.
• USB VCX Nano AT framing fixes and release debug symbol table config.
</en-US>
```

---

## Version 34.0 (Build 34) — December 23, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

### Highlights
- **Google Play Native Debug Symbol Tables:**
  - Enabled `ndk { debugSymbolLevel = "SYMBOL_TABLE" }` in Android release builds so native symbol tables are extracted automatically during App Bundle builds for Android vitals crash symbolication.
- **Cross-Platform Version Alignment (`34.0` / `34.0.0`):**
  - Aligned Windows Desktop installer packaging (`34.0.0`), status banners, and release documentation with Android **Version 34.0 (Build 34)**.
- **Includes All Recent VCX Nano & Windows COM Port Upgrades:**
  - **VXDIAG VCX Nano** promoted as primary device ahead of **OBDX Pro VT** on Android and Windows.
  - **Windows Manual COM Port Opener & Live AT Console** with persistent handle reuse across AT checks, DTC scans, and ECM Read/Write.
  - **USB VXDIAG VCX Nano AT Command Fixes** (single-CR framing, RX flushing, reset timeouts, baud probing/caching, CDC-ACM cleanup, FTDI-only stripping, skip `STIX`).

---

### Google Play Console Release Notes (Paste Only This Block)

```xml
<en-US>
Version 34.0 makes VXDIAG VCX Nano primary and adds Windows COM port tools:
• VXDIAG VCX Nano now ranks first across auto-connect and diagnostics.
• Added Windows COM port open/close, baud selector, and live AT console.
• Fixed USB VCX Nano AT framing, RX flushing, timeouts, and baud probing.
• Enabled release native debug symbol tables and v34.0 alignment.
</en-US>
```

---

## Version 32.0 (Build 32) — December 23, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

### Highlights
- **VXDIAG VCX Nano as Primary Device (Android & Windows):**
  - Promoted **VXDIAG VCX Nano** above **OBDX Pro VT** across adapter ranking, auto-connect probe order, diagnostics headers, and verified connection badges.
  - USB/COM VCX Nano adapters now cleanly prioritize ahead of J2534 PassThru VCX Nano, which in turn prioritizes ahead of OBDX Pro VT and generic adapters.
- **Windows Manual COM Port Opener & AT Console:**
  - Added a reusable **Windows COM Port Panel** inside both **Read / Write ECM** and **VCX Nano / OBD Diagnostics** on Windows Desktop.
  - Supports selecting detected `COMx` ports or manual entry (`COM3`, `com12`, `\\.\COM10`), explicit or auto-probed baud rates (`Auto`, `115200`, `38400`, `9600`, `500000`), **Open / Reopen / Close COM**, and a live **Send AT** console (`ATZ`, `ATI`, `AT@1`, `ATRV`, `0101`).
  - Persistent COM port handle reuse prevents Windows port-busy errors across AT checks, DTC scans, and ECM Read/Write sessions.
- **USB VXDIAG VCX Nano AT Command Fixes:**
  - Strict single-CR (`\r`) command framing, pre-TX RX flushing, extended `ATZ`/`ATD` reset timeouts (no premature truncation), automatic baud-rate probing with caching, CDC-ACM control-interface cleanup, FTDI-only modem-status header stripping, and tailored init sequences skipping STN-only `STIX`.

---

### Google Play Console Release Notes (Paste Only This Block)

```xml
<en-US>
Version 32.0 makes VXDIAG VCX Nano primary and adds Windows COM port tools:
• VXDIAG VCX Nano now ranks first across auto-connect and diagnostics.
• Added Windows COM port open/close, baud selector, and live AT console.
• Fixed USB VCX Nano AT framing, RX flushing, timeouts, and baud probing.
• Includes Indexed Maps & Tables floating windows and desktop parity.
</en-US>
```

---

## Version 30.0 (Build 30) — December 22, 2026

**Package:** `com.aistudio.bineditor.zqmvxr`

### Highlights
- **Unified Indexed Maps & Tables List (`#01`, `#02`, ...):**
  - Added a dedicated **Maps & Tables** workspace view unifying **TunerPro XDF Tables**, **WinOLS Project Maps**, **Auto-Scanned Potential Maps**, and **EFILive / HP Tuners** calibration maps into one numbered, searchable, and sortable index.
  - Supports instant filtering by `#index`, `0xADDR` hex offset, title, category, or units, plus source filter chips, sort controls, and grouped vs. flat index toggles.
- **Floating Window On Top (Android & Desktop):**
  - Tapping any map or table opens it in a separate floating window on top (`Dialog` overlay on Android; always-on-top OS `Window` on Desktop) with open-window tabs, Prev/Next stepping, Maximize/Restore, and live binary editing.
  - Seamlessly switch between **Table Grid**, **2D Curve**, and **3D Surface** views directly inside the floating window, or jump straight to the matching Hex offset or full editor.
- **Direct Open-in-Window Entry Points:**
  - Added open-in-window actions inside **TunerPro XDF**, **WinOLS Studio**, the **Search & Index Hub**, and the **Desktop Explorer Pane**.

---

### Google Play Console "What's New" (Copy-Paste Ready, Under 500 Characters)

```text
Version 30.0 adds a unified Indexed Maps & Tables List with floating windows on top:
• Browse all XDF tables, WinOLS maps, auto-scanned maps, and EFILive/HPT tables in a numbered (#01, #02...) searchable index.
• Tap any map or table to open it in a separate floating window on top with window tabs, Prev/Next stepping, and Maximize.
• Switch between Table Grid, 2D Curve, and 3D Surface modes with live binary editing.
• Desktop parity with always-on-top floating map windows.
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

### Google Play Console "What's New" (Copy-Paste Ready, Under 500 Characters)

```text
Version 25.0 delivers build reliability, startup optimization, and test hardening:
• Updated to Version 25.0 with verified R8 code shrinking, obfuscation, and DEX layout optimization.
• Prioritized app entry, Google Sign-In, Cloud Sync, and Play Billing startup paths in classes.dex.
• Improved launch stability and automated verification across Android and companion modules.
• Includes Pro Members license sync, Privacy Policy access, and full ECU/binary tools.
```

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
