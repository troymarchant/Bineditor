package com.example.desktop.storage

import com.example.model.AppSettingsState
import com.example.model.DisplayDensity
import com.example.model.EndiannessPreference
import com.example.model.NumberFormatRadix
import java.io.File
import java.util.Properties

data class DesktopWorkspacePrefs(
  val windowWidthDp: Int = 1440,
  val windowHeightDp: Int = 900,
  val recentFiles: List<String> = emptyList(),
  val settings: AppSettingsState = AppSettingsState(bytesPerRow = 16, desktopHoverHighlightEnabled = true),
)

/**
 * Persists Windows Desktop preferences, recent file paths, and snapshots into
 * `%APPDATA%\HexBin` (or `~/.hexbin` on Linux/macOS).
 */
object WindowsWorkspaceStorage {

  fun resolveAppDataDirectory(): File {
    val appData = System.getenv("APPDATA")
    val baseDir = if (!appData.isNullOrBlank()) {
      File(appData, "HexBin")
    } else {
      File(System.getProperty("user.home"), ".hexbin")
    }
    if (!baseDir.exists()) {
      baseDir.mkdirs()
    }
    return baseDir
  }

  private fun prefsFile(): File = File(resolveAppDataDirectory(), "workspace.properties")

  fun loadPreferences(): DesktopWorkspacePrefs {
    val file = prefsFile()
    if (!file.exists()) return DesktopWorkspacePrefs()
    return runCatching {
      val props = Properties()
      file.inputStream().use { props.load(it) }
      val recents = props.getProperty("recentFiles", "")
        .split("|")
        .filter { it.isNotBlank() && File(it).exists() }
      val settings = AppSettingsState(
        darkThemeEnabled = props.getProperty("darkThemeEnabled", "true").toBoolean(),
        displayDensity = runCatching {
          DisplayDensity.valueOf(props.getProperty("displayDensity", DisplayDensity.STANDARD.name))
        }.getOrDefault(DisplayDensity.STANDARD),
        bytesPerRow = props.getProperty("bytesPerRow", "16").toIntOrNull()?.let { if (it == 8) 8 else 16 } ?: 16,
        showAsciiColumn = props.getProperty("showAsciiColumn", "true").toBoolean(),
        byteFormat = runCatching {
          NumberFormatRadix.valueOf(props.getProperty("byteFormat", NumberFormatRadix.HEX.name))
        }.getOrDefault(NumberFormatRadix.HEX),
        addressFormat = runCatching {
          NumberFormatRadix.valueOf(props.getProperty("addressFormat", NumberFormatRadix.HEX.name))
        }.getOrDefault(NumberFormatRadix.HEX),
        defaultEndianness = runCatching {
          EndiannessPreference.valueOf(props.getProperty("defaultEndianness", EndiannessPreference.LITTLE_ENDIAN.name))
        }.getOrDefault(EndiannessPreference.LITTLE_ENDIAN),
        confirmBeforeFlashWrite = props.getProperty("confirmBeforeFlashWrite", "true").toBoolean(),
        desktopHoverHighlightEnabled = props.getProperty("desktopHoverHighlightEnabled", "true").toBoolean(),
      )
      DesktopWorkspacePrefs(
        windowWidthDp = props.getProperty("windowWidthDp", "1440").toIntOrNull()?.coerceIn(960, 3840) ?: 1440,
        windowHeightDp = props.getProperty("windowHeightDp", "900").toIntOrNull()?.coerceIn(640, 2160) ?: 900,
        recentFiles = recents,
        settings = settings,
      )
    }.getOrDefault(DesktopWorkspacePrefs())
  }

  fun savePreferences(prefs: DesktopWorkspacePrefs) {
    runCatching {
      val props = Properties().apply {
        setProperty("windowWidthDp", prefs.windowWidthDp.toString())
        setProperty("windowHeightDp", prefs.windowHeightDp.toString())
        setProperty("recentFiles", prefs.recentFiles.take(10).joinToString("|"))
        setProperty("darkThemeEnabled", prefs.settings.darkThemeEnabled.toString())
        setProperty("displayDensity", prefs.settings.displayDensity.name)
        setProperty("bytesPerRow", prefs.settings.bytesPerRow.toString())
        setProperty("showAsciiColumn", prefs.settings.showAsciiColumn.toString())
        setProperty("byteFormat", prefs.settings.byteFormat.name)
        setProperty("addressFormat", prefs.settings.addressFormat.name)
        setProperty("defaultEndianness", prefs.settings.defaultEndianness.name)
        setProperty("confirmBeforeFlashWrite", prefs.settings.confirmBeforeFlashWrite.toString())
        setProperty("desktopHoverHighlightEnabled", prefs.settings.desktopHoverHighlightEnabled.toString())
      }
      prefsFile().outputStream().use { props.store(it, "HexBin Windows Workstation Configuration") }
    }
  }
}
