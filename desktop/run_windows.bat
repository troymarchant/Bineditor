@echo off
setlocal
echo ============================================================
echo   HexBin v21.0 Windows 10 / 11 x64 Workstation Launcher
echo ============================================================

cd /d "%~dp0.."

where gradle >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
  echo [ERROR] Gradle is not found in PATH.
  echo Please install JDK 17+ and Gradle, or build the Windows MSI installer via GitHub Actions.
  pause
  exit /b 1
)

echo Launching HexBin Windows Workstation...
gradle :desktop:run
if %ERRORLEVEL% NEQ 0 (
  echo [ERROR] HexBin Desktop failed to launch. Check JDK 17+ installation.
  pause
  exit /b 1
)
