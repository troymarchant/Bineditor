@echo off
setlocal
echo ============================================================
echo   HexBin v30.0 Windows 10 / 11 Installer Packager (.MSI/.EXE)
echo ============================================================

cd /d "%~dp0.."

where gradle >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
  echo [ERROR] Gradle is not found in PATH.
  echo Install JDK 21+ and Gradle (plus WiX Toolset v3+ for .MSI packaging).
  pause
  exit /b 1
)

echo Building native Windows 10/11 MSI and EXE installers...
gradle :desktop:packageMsi --no-configuration-cache
if %ERRORLEVEL% NEQ 0 (
  echo [ERROR] Windows MSI packaging failed. Verify JDK 21+ and WiX Toolset are installed.
  pause
  exit /b 1
)
gradle :desktop:packageExe --no-configuration-cache
if %ERRORLEVEL% NEQ 0 (
  echo [ERROR] Windows EXE packaging failed. Verify JDK 21+ and WiX Toolset are installed.
  pause
  exit /b 1
)

echo.
echo [SUCCESS] Installers generated in:
echo   %cd%\desktop\build\compose\binaries\main\msi\
echo   %cd%\desktop\build\compose\binaries\main\exe\
explorer "%cd%\desktop\build\compose\binaries\main"
