@echo off
setlocal
title HexBin v38.0 Windows Workstation Launcher
echo ============================================================
echo   HexBin v38.0 Windows 10 / 11 x64 Workstation Launcher
echo ============================================================

cd /d "%~dp0.."

set "GRADLE_CMD="
where gradle >nul 2>nul
if %ERRORLEVEL% EQU 0 (
  set "GRADLE_CMD=gradle"
) else if exist "%cd%\gradlew.bat" (
  set "GRADLE_CMD=%cd%\gradlew.bat"
)

if "%GRADLE_CMD%"=="" (
  echo [ERROR] Neither gradle nor gradlew.bat was found.
  echo Install JDK 21+ and Gradle, or use the Windows MSI/EXE installer from GitHub Actions.
  pause
  exit /b 1
)

where java >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
  echo [ERROR] Java (JDK 21+) was not found in PATH.
  pause
  exit /b 1
)

echo Launching HexBin v38.0 Windows Workstation...
call "%GRADLE_CMD%" :desktop:run --no-configuration-cache
if %ERRORLEVEL% NEQ 0 (
  echo.
  echo [ERROR] HexBin Desktop exited with code %ERRORLEVEL%.
  echo Check JDK 21+ installation or inspect %%LOCALAPPDATA%%\HexBin\crash.log if created.
  pause
  exit /b %ERRORLEVEL%
)
