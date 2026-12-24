@echo off
setlocal
title HexBin v35.0 Windows Installer Packager
echo ============================================================
echo   HexBin v35.0 Windows 10 / 11 Installer Packager (.MSI/.EXE)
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
  echo Install JDK 21+ and Gradle (plus WiX Toolset v3+ for .MSI packaging).
  pause
  exit /b 1
)

echo Building native Windows 10/11 MSI and EXE installers...
call "%GRADLE_CMD%" :desktop:packageMsi --no-configuration-cache --stacktrace
if %ERRORLEVEL% NEQ 0 (
  echo [ERROR] Windows MSI packaging failed. Verify JDK 21+ and WiX Toolset are installed.
  pause
  exit /b %ERRORLEVEL%
)
call "%GRADLE_CMD%" :desktop:packageExe --no-configuration-cache --stacktrace
if %ERRORLEVEL% NEQ 0 (
  echo [ERROR] Windows EXE packaging failed. Verify JDK 21+ and WiX Toolset are installed.
  pause
  exit /b %ERRORLEVEL%
)

echo.
echo [SUCCESS] Installers generated in:
echo   %cd%\desktop\build\compose\binaries\main\msi\
echo   %cd%\desktop\build\compose\binaries\main\exe\
explorer "%cd%\desktop\build\compose\binaries\main"
pause
