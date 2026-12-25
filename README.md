# HexBin v38.0 — Android & Windows 10/11 ECU & Binary Workstation

HexBin is a cross-platform Kotlin & Jetpack Compose suite for inspecting, editing, diffing, checksum-repairing, and diagnosing `.bin` firmware dumps and ECU calibration files across **Android** (`:app`) and **Windows 10/11 x64 PC** (`:desktop`), backed by a shared pure-JVM engine (`:shared`).

## Project Structure

- **`:shared`** — Binary parser, unified indexed Maps & Tables engine (`MapTableIndexEngine`), Hex & String structure detector (ASCII / UTF-8 / UTF-16LE / magic headers), CRC32/ECU checksum engines, 2D calibration table math, WinOLS map detector, TunerPro XDF parser, Universal Exporter (`.bin`, `.hex`, `.s19`, `.json`, `.csv`, `.c`, `.txt`), VXDIAG VCX Nano primary protocol helpers (`ObdxProtocol`), and OBD Mode 01–0A / UDS fault & I/M Readiness engine.
- **`:app`** — Android Jetpack Compose application (`com.aistudio.bineditor.zqmvxr`) with Material 3 Light/Dark theming, numbered **Maps & Tables Index** opening any map/table in a floating window on top (`Table Grid` / `2D Curve` / `3D Surface`), side-by-side & Split Hex/String `.bin` viewer, **VXDIAG VCX Nano** primary USB OTG AT handling, OBD Readiness circular dashboard, R8 release obfuscation + startup DEX optimization + `SYMBOL_TABLE` native debug metadata, Google Play Billing Pro unlock, Cloud Firestore sync, and 1-tap Windows package exporter.
- **`:desktop`** — Windows 10/11 Compose Multiplatform workstation featuring:
  - Numbered **Maps & Tables Index** opening any map or table in a separate **always-on-top OS window** (`alwaysOnTop = true`) alongside separate full-screen OS windows (`WindowPlacement.Fullscreen`) for workspace tabs
  - 3-column layout with persistent window geometry & settings (`%APPDATA%\HexBin\workspace.properties`) and startup crash logging (`%LOCALAPPDATA%\HexBin\crash.log`)
  - Side-by-side **Hex + String Split**, **Hex Only**, and **String Stream** (`ASCII` / `UTF-8` / `UTF-16LE`) viewer with signature & string search/jump
  - New `.BIN` generator (`Ctrl+N`), recent files history, drag-and-drop loading, and Universal Format export
  - Native Windows **VXDIAG VCX Nano (Primary)**, `J2534 PassThru`, manual **COM Port Opener & AT Console** (`jSerialComm`), and Bluetooth RFCOMM hardware bridge
  - Native Windows `.msi` and `.exe` installer packaging with `java.xml`/`java.logging` runtime modules and `.bin`, `.xdf`, `.kp`, `.ori` file associations

## Running & Packaging on Windows 10 / 11

### Run directly from source
```bat
desktop\run_windows.bat
```
*(Or via Gradle: `gradle :desktop:run`)*

### Package native Windows `.msi` and `.exe` installers
```bat
desktop\package_windows_msi.bat
```
*(Or via Gradle: `gradle :desktop:packageMsi :desktop:packageExe`)*

## Automated GitHub Builds & CLI Verification

The Gradle daemon remains enabled by default for fast interactive builds; for isolated CLI verification without leaving background daemons running, pass `--no-daemon`:

```bash
gradle :shared:test :desktop:test :app:testDebugUnitTest --no-daemon
gradle :app:minifyReleaseWithR8 :app:lintVitalAnalyzeRelease --no-daemon
gradle :app:assembleDebug --no-daemon
```

Pushing this repository to GitHub (via **AI Studio Settings → Push to GitHub** or `git push`) triggers `.github/workflows/build_release.yml` automatically:
1. Runs `:shared:test`, `:desktop:test`, and `:app:testDebugUnitTest` (`--no-daemon`)
2. Builds the Android Debug APK and verifies R8 DEX optimization + vital release lint (`--no-daemon`)
3. Packages the Windows 10/11 `.msi` and `.exe` installers on `windows-latest` and attaches them as downloadable workflow artifacts (and GitHub Releases on `v*` tags).
