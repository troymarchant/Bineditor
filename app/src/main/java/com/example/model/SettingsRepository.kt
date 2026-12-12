package com.example.model

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "hexbin_settings")

object SettingsRepository {

  private object Keys {
    val DARK_THEME_ENABLED = booleanPreferencesKey("dark_theme_enabled")
    val DISPLAY_DENSITY = stringPreferencesKey("display_density")
    val BYTES_PER_ROW = intPreferencesKey("bytes_per_row")
    val SHOW_ASCII_COLUMN = booleanPreferencesKey("show_ascii_column")
    val BYTE_FORMAT = stringPreferencesKey("byte_format")
    val ADDRESS_FORMAT = stringPreferencesKey("address_format")
    val DEFAULT_ENDIANNESS = stringPreferencesKey("default_endianness")
    val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
    val AUTO_SYNC_ON_SAVE = booleanPreferencesKey("auto_sync_on_save")
    val SYNC_BOOKMARKS_TO_CLOUD = booleanPreferencesKey("sync_bookmarks_to_cloud")
    val SYNC_XDF_PROFILES_TO_CLOUD = booleanPreferencesKey("sync_xdf_profiles_to_cloud")
    val XDF_DECIMAL_PRECISION = intPreferencesKey("xdf_decimal_precision")
    val AUTO_DETECT_XDF_ON_LOAD = booleanPreferencesKey("auto_detect_xdf_on_load")
    val OBDX_VPW_4X_ENABLED = booleanPreferencesKey("obdx_vpw_4x_enabled")
    val OBDX_MAX_BLOCK_BYTES = intPreferencesKey("obdx_max_block_bytes")
    val CONFIRM_BEFORE_FLASH_WRITE = booleanPreferencesKey("confirm_before_flash_write")
    val DESKTOP_HOVER_HIGHLIGHT = booleanPreferencesKey("desktop_hover_highlight")
    val PRIVACY_POLICY_URL = stringPreferencesKey("privacy_policy_url")
  }

  fun observeSettings(context: Context): Flow<AppSettingsState> {
    return context.applicationContext.settingsDataStore.data
      .catch { exception ->
        if (exception is IOException) emit(emptyPreferences()) else throw exception
      }
      .map { prefs ->
        AppSettingsState(
          darkThemeEnabled = prefs[Keys.DARK_THEME_ENABLED] ?: true,
          displayDensity = prefs[Keys.DISPLAY_DENSITY]?.let { name ->
            DisplayDensity.entries.firstOrNull { it.name == name }
          } ?: DisplayDensity.STANDARD,
          bytesPerRow = prefs[Keys.BYTES_PER_ROW]?.takeIf { it == 8 || it == 16 } ?: 8,
          showAsciiColumn = prefs[Keys.SHOW_ASCII_COLUMN] ?: true,
          byteFormat = prefs[Keys.BYTE_FORMAT]?.let { name ->
            NumberFormatRadix.entries.firstOrNull { it.name == name }
          } ?: NumberFormatRadix.HEX,
          addressFormat = prefs[Keys.ADDRESS_FORMAT]?.let { name ->
            NumberFormatRadix.entries.firstOrNull { it.name == name }
          } ?: NumberFormatRadix.HEX,
          defaultEndianness = prefs[Keys.DEFAULT_ENDIANNESS]?.let { name ->
            EndiannessPreference.entries.firstOrNull { it.name == name }
          } ?: EndiannessPreference.LITTLE_ENDIAN,
          cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: false,
          autoSyncOnSave = prefs[Keys.AUTO_SYNC_ON_SAVE] ?: false,
          syncBookmarksToCloud = prefs[Keys.SYNC_BOOKMARKS_TO_CLOUD] ?: true,
          syncXdfProfilesToCloud = prefs[Keys.SYNC_XDF_PROFILES_TO_CLOUD] ?: true,
          xdfDecimalPrecision = (prefs[Keys.XDF_DECIMAL_PRECISION] ?: 2).coerceIn(0, 3),
          autoDetectXdfOnLoad = prefs[Keys.AUTO_DETECT_XDF_ON_LOAD] ?: true,
          obdxVpw4xEnabled = prefs[Keys.OBDX_VPW_4X_ENABLED] ?: true,
          obdxMaxBlockBytes = (prefs[Keys.OBDX_MAX_BLOCK_BYTES] ?: 4096).coerceIn(512, 4096),
          confirmBeforeFlashWrite = prefs[Keys.CONFIRM_BEFORE_FLASH_WRITE] ?: true,
          desktopHoverHighlightEnabled = prefs[Keys.DESKTOP_HOVER_HIGHLIGHT] ?: true,
          privacyPolicyUrl = prefs[Keys.PRIVACY_POLICY_URL]?.let {
            PrivacyPolicyCatalog.sanitizeHttpUrl(it)
          } ?: PrivacyPolicyCatalog.DEFAULT_PRIVACY_POLICY_URL,
        )
      }
  }

  suspend fun saveSettings(context: Context, state: AppSettingsState) {
    context.applicationContext.settingsDataStore.edit { prefs ->
      prefs[Keys.DARK_THEME_ENABLED] = state.darkThemeEnabled
      prefs[Keys.DISPLAY_DENSITY] = state.displayDensity.name
      prefs[Keys.BYTES_PER_ROW] = state.bytesPerRow
      prefs[Keys.SHOW_ASCII_COLUMN] = state.showAsciiColumn
      prefs[Keys.BYTE_FORMAT] = state.byteFormat.name
      prefs[Keys.ADDRESS_FORMAT] = state.addressFormat.name
      prefs[Keys.DEFAULT_ENDIANNESS] = state.defaultEndianness.name
      prefs[Keys.CLOUD_SYNC_ENABLED] = state.cloudSyncEnabled
      prefs[Keys.AUTO_SYNC_ON_SAVE] = state.autoSyncOnSave
      prefs[Keys.SYNC_BOOKMARKS_TO_CLOUD] = state.syncBookmarksToCloud
      prefs[Keys.SYNC_XDF_PROFILES_TO_CLOUD] = state.syncXdfProfilesToCloud
      prefs[Keys.XDF_DECIMAL_PRECISION] = state.xdfDecimalPrecision
      prefs[Keys.AUTO_DETECT_XDF_ON_LOAD] = state.autoDetectXdfOnLoad
      prefs[Keys.OBDX_VPW_4X_ENABLED] = state.obdxVpw4xEnabled
      prefs[Keys.OBDX_MAX_BLOCK_BYTES] = state.obdxMaxBlockBytes
      prefs[Keys.CONFIRM_BEFORE_FLASH_WRITE] = state.confirmBeforeFlashWrite
      prefs[Keys.DESKTOP_HOVER_HIGHLIGHT] = state.desktopHoverHighlightEnabled
      prefs[Keys.PRIVACY_POLICY_URL] = PrivacyPolicyCatalog.sanitizeHttpUrl(state.privacyPolicyUrl)
        ?: PrivacyPolicyCatalog.DEFAULT_PRIVACY_POLICY_URL
    }
  }
}
