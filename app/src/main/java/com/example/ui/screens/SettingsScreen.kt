package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.model.AppSettingsState
import com.example.model.DisplayDensity
import com.example.model.EndiannessPreference
import com.example.model.NumberFormatRadix
import com.example.model.PlayBillingManager
import com.example.model.PlayBillingUiState
import com.example.model.ProMemberRecord
import com.example.ui.theme.ByteAscii
import com.example.ui.theme.ByteHigh
import com.example.ui.theme.ByteNull
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.HexAddressStyle
import com.example.ui.theme.HexAsciiStyle
import com.example.ui.theme.HexByteStyle
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose

@Composable
fun SettingsScreen(
  settings: AppSettingsState,
  cloudUserEmail: String?,
  isCloudSyncing: Boolean,
  onSetDisplayDensity: (DisplayDensity) -> Unit,
  onSetBytesPerRow: (Int) -> Unit,
  onSetShowAsciiColumn: (Boolean) -> Unit,
  onSetByteFormat: (NumberFormatRadix) -> Unit,
  onSetAddressFormat: (NumberFormatRadix) -> Unit,
  onSetDefaultEndianness: (EndiannessPreference) -> Unit,
  onSetCloudSyncEnabled: (Boolean) -> Unit,
  onSetAutoSyncOnSave: (Boolean) -> Unit,
  onSetSyncBookmarksToCloud: (Boolean) -> Unit,
  onSetSyncXdfProfilesToCloud: (Boolean) -> Unit,
  onSignInWithGoogle: () -> Unit,
  onSignOutCloud: () -> Unit,
  onSyncNow: () -> Unit,
  onResetDefaults: () -> Unit,
  onNavigateBack: () -> Unit,
  onSetXdfDecimalPrecision: (Int) -> Unit = {},
  onSetAutoDetectXdfOnLoad: (Boolean) -> Unit = {},
  onSetObdxVpw4xEnabled: (Boolean) -> Unit = {},
  onSetObdxMaxBlockBytes: (Int) -> Unit = {},
  onSetConfirmBeforeFlashWrite: (Boolean) -> Unit = {},
  onSetDesktopHoverHighlightEnabled: (Boolean) -> Unit = {},
  onSetDarkThemeEnabled: (Boolean) -> Unit = {},
  playBillingState: PlayBillingUiState = PlayBillingUiState(),
  onOpenProUpgrade: () -> Unit = {},
  onRestoreProPurchase: () -> Unit = {},
  proMemberRecord: ProMemberRecord? = null,
  onSetPrivacyPolicyUrl: (String) -> Boolean = { true },
  onOpenPrivacyPolicy: () -> Unit = {},
  onOpenPrivacyUrlInBrowser: (String) -> Unit = {},
  onCopyPrivacyUrl: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler { onNavigateBack() }
  var privacyUrlDraft by remember { mutableStateOf(settings.privacyPolicyUrl) }
  LaunchedEffect(settings.privacyPolicyUrl) {
    privacyUrlDraft = settings.privacyPolicyUrl
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 8.dp, vertical = 4.dp)
      .testTag("settings_screen"),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 860.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Top Screen Header
      ElevatedCard(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
          ) {
            IconButton(
              onClick = onNavigateBack,
              modifier = Modifier
                .size(48.dp)
                .testTag("settings_back_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to Editor",
                tint = CyberCyan
              )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CyberCyan.copy(alpha = 0.16f))
                .padding(8.dp)
            ) {
              Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = null,
                tint = CyberCyan,
                modifier = Modifier.size(20.dp)
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Preferences & Settings",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Display, formats & cloud sync",
                style = MaterialTheme.typography.bodySmall.copy(
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 11.sp
                )
              )
            }
          }

          TextButton(
            onClick = onResetDefaults,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("settings_reset_defaults")
          ) {
            Icon(
              imageVector = Icons.Default.RestartAlt,
              contentDescription = null,
              tint = NeonAmber,
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Reset",
              color = NeonAmber,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp
            )
          }
        }
      }

      // PRO LICENSE / GOOGLE PLAY BILLING ($10.00)
      SettingsSectionCard(
        title = "HEXBIN PRO LICENSE (GOOGLE PLAY BILLING)",
        subtitle = "One-time ${playBillingState.formattedPrice ?: PlayBillingManager.TARGET_DISPLAY_PRICE} in-app unlock via Google Play (${playBillingState.productId})",
        icon = Icons.Default.Lock,
        accentColor = if (playBillingState.isProUnlocked) NeonEmerald else NeonAmber
      ) {
        Text(
          text = playBillingState.statusMessage,
          style = MaterialTheme.typography.bodySmall.copy(
            color = if (playBillingState.isProUnlocked) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp
          )
        )
        if (proMemberRecord != null) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Pro Member DB: @${proMemberRecord.username} (${proMemberRecord.email})",
            style = MaterialTheme.typography.bodySmall.copy(
              color = CyberCyan,
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp
            )
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = onOpenProUpgrade,
            colors = ButtonDefaults.buttonColors(
              containerColor = if (playBillingState.isProUnlocked) NeonEmerald else CyberCyan,
              contentColor = Color.Black
            ),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("settings_button_pro_upgrade")
          ) {
            Text(
              text = if (playBillingState.isProUnlocked) {
                "Pro Active (Details)"
              } else {
                "Unlock Pro (${playBillingState.formattedPrice ?: PlayBillingManager.TARGET_DISPLAY_PRICE})"
              },
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp
            )
          }
          OutlinedButton(
            onClick = onRestoreProPurchase,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("settings_button_restore_pro")
          ) {
            Text("Restore Purchase", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }
      }

      // 0. APPEARANCE & INTERFACE THEME SECTION
      val themeAccent = MaterialTheme.colorScheme.primary
      SettingsSectionCard(
        title = "APPEARANCE & INTERFACE THEME",
        subtitle = "Switch the entire application between Daylight Light Mode and Cyber Dark Mode",
        icon = if (settings.darkThemeEnabled) Icons.Default.DarkMode else Icons.Default.LightMode,
        accentColor = themeAccent
      ) {
        SettingsToggleRow(
          title = "Dark Interface Theme",
          subtitle = if (settings.darkThemeEnabled) {
            "Cyber Dark cockpit active across all editors, graphs, and diagnostics"
          } else {
            "Daylight Light theme active across all editors, graphs, and diagnostics"
          },
          checked = settings.darkThemeEnabled,
          onCheckedChange = onSetDarkThemeEnabled,
          accentColor = themeAccent,
          testTag = "settings_switch_dark_theme"
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          ThemeModeOptionCard(
            title = "Light Theme",
            subtitle = "Daylight High-Contrast",
            isSelected = !settings.darkThemeEnabled,
            isDarkPreview = false,
            accentColor = themeAccent,
            onClick = { onSetDarkThemeEnabled(false) },
            modifier = Modifier
              .weight(1f)
              .testTag("settings_theme_light")
          )
          ThemeModeOptionCard(
            title = "Dark Theme",
            subtitle = "Cyber Dark Cockpit",
            isSelected = settings.darkThemeEnabled,
            isDarkPreview = true,
            accentColor = themeAccent,
            onClick = { onSetDarkThemeEnabled(true) },
            modifier = Modifier
              .weight(1f)
              .testTag("settings_theme_dark")
          )
        }
      }

      // 1. DISPLAY DENSITY SECTION
      SettingsSectionCard(
        title = "DISPLAY DENSITY & GRID LAYOUT",
        subtitle = "Adjust byte cell spacing, row density, and ASCII decoding visibility",
        icon = Icons.Default.GridView,
        accentColor = CyberCyan
      ) {
        Text(
          text = "Grid Density Preset",
          style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
          )
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          DisplayDensity.entries.forEach { density ->
            val selected = settings.displayDensity == density
            DensityOptionCard(
              density = density,
              selected = selected,
              onClick = { onSetDisplayDensity(density) },
              modifier = Modifier
                .weight(1f)
                .testTag("settings_density_${density.name.lowercase()}")
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Row Width Selector (8 vs 16 bytes/row)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Bytes Per Row",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
              text = "8 bytes/row fits portrait screens; 16 fits tablets & Windows desktop",
              style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
              )
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RadixChip(
              label = "8 B/Row",
              selected = settings.bytesPerRow == 8,
              accentColor = CyberCyan,
              onClick = { onSetBytesPerRow(8) },
              modifier = Modifier.testTag("settings_bytes_per_row_8")
            )
            RadixChip(
              label = "16 B/Row",
              selected = settings.bytesPerRow == 16,
              accentColor = CyberCyan,
              onClick = { onSetBytesPerRow(16) },
              modifier = Modifier.testTag("settings_bytes_per_row_16")
            )
          }
        }

        HorizontalDivider(
          modifier = Modifier.padding(vertical = 10.dp),
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )

        SettingsToggleRow(
          title = "Show ASCII Text Column",
          subtitle = "Display printable ASCII characters beside raw byte cells",
          checked = settings.showAsciiColumn,
          onCheckedChange = onSetShowAsciiColumn,
          accentColor = CyberCyan,
          testTag = "settings_switch_ascii_column"
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Live Visual Preview Card
        LiveHexGridPreview(settings = settings)
      }

      // 2. DATA FORMAT PREFERENCES SECTION (HEX / DECIMAL)
      SettingsSectionCard(
        title = "DATA FORMAT PREFERENCES (HEX / DECIMAL)",
        subtitle = "Choose numeral base for grid cells, address offsets, and multi-byte inspection",
        icon = Icons.Default.Code,
        accentColor = NeonAmber
      ) {
        // Byte Value Format
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Grid Byte Values",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
              text = "Current sample: ${settings.byteFormat.sampleByte} (${settings.byteFormat.label})",
              style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
              )
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RadixChip(
              label = "Hex (4A)",
              selected = settings.byteFormat == NumberFormatRadix.HEX,
              accentColor = NeonAmber,
              onClick = { onSetByteFormat(NumberFormatRadix.HEX) },
              modifier = Modifier.testTag("settings_byte_format_hex")
            )
            RadixChip(
              label = "Dec (074)",
              selected = settings.byteFormat == NumberFormatRadix.DECIMAL,
              accentColor = NeonAmber,
              onClick = { onSetByteFormat(NumberFormatRadix.DECIMAL) },
              modifier = Modifier.testTag("settings_byte_format_dec")
            )
          }
        }

        HorizontalDivider(
          modifier = Modifier.padding(vertical = 10.dp),
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )

        // Address Offset Format
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Address Offsets",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
              text = "Current sample: ${settings.addressFormat.sampleAddress} (${settings.addressFormat.label})",
              style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
              )
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RadixChip(
              label = "Hex (0x..)",
              selected = settings.addressFormat == NumberFormatRadix.HEX,
              accentColor = NeonAmber,
              onClick = { onSetAddressFormat(NumberFormatRadix.HEX) },
              modifier = Modifier.testTag("settings_addr_format_hex")
            )
            RadixChip(
              label = "Dec (000..)",
              selected = settings.addressFormat == NumberFormatRadix.DECIMAL,
              accentColor = NeonAmber,
              onClick = { onSetAddressFormat(NumberFormatRadix.DECIMAL) },
              modifier = Modifier.testTag("settings_addr_format_dec")
            )
          }
        }

        HorizontalDivider(
          modifier = Modifier.padding(vertical = 10.dp),
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )

        // Default Multi-Byte Endianness
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Default Inspector Endianness",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
              text = settings.defaultEndianness.label,
              style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
              )
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RadixChip(
              label = "Little (LE)",
              selected = settings.defaultEndianness == EndiannessPreference.LITTLE_ENDIAN,
              accentColor = NeonPurple,
              onClick = { onSetDefaultEndianness(EndiannessPreference.LITTLE_ENDIAN) },
              modifier = Modifier.testTag("settings_endian_le")
            )
            RadixChip(
              label = "Big (BE)",
              selected = settings.defaultEndianness == EndiannessPreference.BIG_ENDIAN,
              accentColor = NeonPurple,
              onClick = { onSetDefaultEndianness(EndiannessPreference.BIG_ENDIAN) },
              modifier = Modifier.testTag("settings_endian_be")
            )
          }
        }
      }

      // 3. CLOUD SYNC TOGGLES & ACCOUNT SECTION
      SettingsSectionCard(
        title = "CLOUD SYNC & FIRESTORE PREFERENCES",
        subtitle = "Local-first storage with optional Firebase Cloud synchronization",
        icon = if (cloudUserEmail != null) Icons.Default.CloudDone else Icons.Default.CloudUpload,
        accentColor = NeonEmerald
      ) {
        // Google Account Connection Card
        Card(
          colors = CardDefaults.cardColors(
            containerColor = if (cloudUserEmail != null) NeonEmerald.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant
          ),
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(
            1.dp,
            if (cloudUserEmail != null) NeonEmerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
              ) {
                Icon(
                  imageVector = if (cloudUserEmail != null) Icons.Default.CloudDone else Icons.Default.AccountCircle,
                  contentDescription = null,
                  tint = if (cloudUserEmail != null) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(
                    text = if (cloudUserEmail != null) "Google Account Connected" else "Local-Only Mode (Not Signed In)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                  )
                  Text(
                    text = cloudUserEmail ?: "Sign in with Google to sync calibration hashes & bookmarks",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }

              if (cloudUserEmail != null) {
                TextButton(
                  onClick = onSignOutCloud,
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings_cloud_signout_btn")
                ) {
                  Text("Sign Out", color = NeonRose, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              if (cloudUserEmail == null) {
                Button(
                  onClick = onSignInWithGoogle,
                  enabled = !isCloudSyncing,
                  colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("settings_cloud_auth_btn")
                ) {
                  if (isCloudSyncing) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(16.dp),
                      color = Color.Black,
                      strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                  }
                  Text("Sign in with Google", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
              } else {
                OutlinedButton(
                  onClick = onSyncNow,
                  enabled = !isCloudSyncing,
                  border = BorderStroke(1.dp, NeonEmerald),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("settings_cloud_sync_now_btn")
                ) {
                  if (isCloudSyncing) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(16.dp),
                      color = NeonEmerald,
                      strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                  } else {
                    Icon(
                      imageVector = Icons.Default.CloudUpload,
                      contentDescription = null,
                      tint = NeonEmerald,
                      modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                  }
                  Text("Sync Active Binary Now", color = NeonEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        SettingsToggleRow(
          title = "Enable Cloud Sync",
          subtitle = "Master switch for syncing calibration metadata and hashes with Firestore",
          checked = settings.cloudSyncEnabled,
          onCheckedChange = onSetCloudSyncEnabled,
          accentColor = NeonEmerald,
          testTag = "settings_switch_cloud_master"
        )

        HorizontalDivider(
          modifier = Modifier.padding(vertical = 8.dp),
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )

        SettingsToggleRow(
          title = "Auto-Sync on File Save",
          subtitle = "Automatically push CRC32, SHA-256, and notes whenever you save a .bin/.hpt",
          checked = settings.autoSyncOnSave,
          enabled = settings.cloudSyncEnabled,
          onCheckedChange = onSetAutoSyncOnSave,
          accentColor = NeonEmerald,
          testTag = "settings_switch_auto_sync_save"
        )

        HorizontalDivider(
          modifier = Modifier.padding(vertical = 8.dp),
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )

        SettingsToggleRow(
          title = "Sync Bookmarks & Offsets",
          subtitle = "Back up newly pinned hex offsets and inspection notes to your cloud profile",
          checked = settings.syncBookmarksToCloud,
          enabled = settings.cloudSyncEnabled,
          onCheckedChange = onSetSyncBookmarksToCloud,
          accentColor = NeonEmerald,
          testTag = "settings_switch_sync_bookmarks"
        )

        HorizontalDivider(
          modifier = Modifier.padding(vertical = 8.dp),
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )

        SettingsToggleRow(
          title = "Include TunerPro XDF Profile",
          subtitle = "Attach active scalar and switch summary when backing up a calibration",
          checked = settings.syncXdfProfilesToCloud,
          enabled = settings.cloudSyncEnabled,
          onCheckedChange = onSetSyncXdfProfilesToCloud,
          accentColor = NeonEmerald,
          testTag = "settings_switch_sync_xdf"
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Local device storage remains primary; cloud records are scoped strictly to your Google UID.",
            style = MaterialTheme.typography.labelSmall.copy(
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 10.sp
            )
          )
        }
      }

      // 4. TUNERPRO XDF & MATH PRECISION SECTION
      SettingsSectionCard(
        title = "TUNERPRO XDF & MATH PRECISION",
        subtitle = "Control engineering equation decimal rounding and automatic .XDF profile matching",
        icon = Icons.Default.Tune,
        accentColor = NeonPurple
      ) {
        SettingsToggleRow(
          title = "Auto-Detect .XDF Definition on File Load",
          subtitle = "Automatically match GM LS1/E38, Bosch ME7, or Ford EEC definitions when opening a .bin",
          checked = settings.autoDetectXdfOnLoad,
          onCheckedChange = onSetAutoDetectXdfOnLoad,
          accentColor = NeonPurple,
          testTag = "settings_switch_auto_detect_xdf"
        )

        HorizontalDivider(
          modifier = Modifier.padding(vertical = 10.dp),
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Scalar & Table Decimal Precision",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
              text = "Displayed decimal digits for converted values (e.g. %." + settings.xdfDecimalPrecision + "f)",
              style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
              )
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(0, 1, 2, 3).forEach { dec ->
              RadixChip(
                label = "$dec dec",
                selected = settings.xdfDecimalPrecision == dec,
                accentColor = NeonPurple,
                onClick = { onSetXdfDecimalPrecision(dec) },
                modifier = Modifier.testTag("settings_xdf_precision_$dec")
              )
            }
          }
        }
      }

      // 5. HARDWARE (OBDX PRO VT) & WINDOWS DESKTOP SECTION
      SettingsSectionCard(
        title = "HARDWARE (OBDX PRO VT) & WINDOWS DESKTOP",
        subtitle = "Configure VPW 4x transfer framing, ECU flash safety guards, and desktop mouse hover cues",
        icon = Icons.Default.Usb,
        accentColor = CyberCyan
      ) {
        SettingsToggleRow(
          title = "OBDX VPW 4x High-Speed Link",
          subtitle = "Enable 41.6 kbps J1850 VPW 4x transfer mode on OBDX Pro VT (OBX Pro VT) interfaces",
          checked = settings.obdxVpw4xEnabled,
          onCheckedChange = onSetObdxVpw4xEnabled,
          accentColor = CyberCyan,
          testTag = "settings_switch_obdx_vpw4x"
        )

        HorizontalDivider(
          modifier = Modifier.padding(vertical = 10.dp),
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )

        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Max Frame Block Size (${settings.obdxMaxBlockBytes} B)",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
          )
          Text(
            text = "Maximum payload per frame when reading/writing flash sectors over USB or Bluetooth",
            style = MaterialTheme.typography.bodySmall.copy(
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 11.sp
            )
          )
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf(512, 1024, 2048, 4096).forEach { blockSize ->
              RadixChip(
                label = "${blockSize}B",
                selected = settings.obdxMaxBlockBytes == blockSize,
                accentColor = CyberCyan,
                onClick = { onSetObdxMaxBlockBytes(blockSize) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("settings_obdx_block_$blockSize")
              )
            }
          }
        }

        HorizontalDivider(
          modifier = Modifier.padding(vertical = 10.dp),
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )

        SettingsToggleRow(
          title = "Confirm Before ECU Flash Write",
          subtitle = "Require explicit confirmation step before writing binary data to a connected controller",
          checked = settings.confirmBeforeFlashWrite,
          onCheckedChange = onSetConfirmBeforeFlashWrite,
          accentColor = NeonAmber,
          testTag = "settings_switch_confirm_flash"
        )

        HorizontalDivider(
          modifier = Modifier.padding(vertical = 10.dp),
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )

        SettingsToggleRow(
          title = "Desktop Mouse Hover Highlights",
          subtitle = "Highlight byte and table cells under mouse cursor on Windows 11 WSA & tablets",
          checked = settings.desktopHoverHighlightEnabled,
          onCheckedChange = onSetDesktopHoverHighlightEnabled,
          accentColor = CyberCyan,
          testTag = "settings_switch_desktop_hover"
        )
      }

      // 6. PRIVACY POLICY & PLAY CONSOLE HOSTED URL
      SettingsSectionCard(
        title = "PRIVACY POLICY & PLAY CONSOLE URL",
        subtitle = "View policy disclosures, copy the hosted HTTPS URL for Play Console, or configure your hosting domain",
        icon = Icons.Default.PrivacyTip,
        accentColor = CyberCyan
      ) {
        OutlinedTextField(
          value = privacyUrlDraft,
          onValueChange = { privacyUrlDraft = it },
          label = { Text("Hosted Privacy Policy HTTPS URL") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_input_privacy_url")
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = { onSetPrivacyPolicyUrl(privacyUrlDraft) },
            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("settings_btn_save_privacy_url")
          ) {
            Text("Save URL", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
          OutlinedButton(
            onClick = onOpenPrivacyPolicy,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("settings_btn_view_privacy_policy")
          ) {
            Text("View Policy", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = { onOpenPrivacyUrlInBrowser(settings.privacyPolicyUrl) },
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("settings_btn_open_privacy_url")
          ) {
            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Open URL", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
          OutlinedButton(
            onClick = { onCopyPrivacyUrl(settings.privacyPolicyUrl) },
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("settings_btn_copy_privacy_url")
          ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Copy URL", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun SettingsSectionCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  content: @Composable () -> Unit,
) {
  ElevatedCard(
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accentColor.copy(alpha = 0.16f))
            .padding(6.dp)
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
              color = accentColor,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 0.8.sp
            )
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 11.sp
            )
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      content()
    }
  }
}

@Composable
private fun DensityOptionCard(
  density: DisplayDensity,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor = if (selected) CyberCyan else MaterialTheme.colorScheme.outline
  val bgColor = if (selected) CyberCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = bgColor,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
    modifier = modifier
      .heightIn(min = 76.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = density.label,
          fontWeight = FontWeight.Bold,
          fontSize = 12.sp,
          color = if (selected) CyberCyan else MaterialTheme.colorScheme.onSurface
        )
        if (selected) {
          Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "Selected",
            tint = CyberCyan,
            modifier = Modifier.size(14.dp)
          )
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "${density.cellWidthDp}×${density.cellHeightDp}dp • ${density.fontSizeSp}sp",
        fontFamily = FontFamily.Monospace,
        fontSize = 10.sp,
        color = if (selected) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant
      )
      Text(
        text = density.description,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2
      )
    }
  }
}

@Composable
private fun RadixChip(
  label: String,
  selected: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = if (selected) accentColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, if (selected) accentColor else MaterialTheme.colorScheme.outline),
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
      Text(
        text = label,
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun SettingsToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  accentColor: Color,
  testTag: String,
  enabled: Boolean = true,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 52.dp)
      .clip(RoundedCornerShape(8.dp))
      .clickable(enabled = enabled) { onCheckedChange(!checked) }
      .padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium.copy(
          fontWeight = FontWeight.SemiBold,
          color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall.copy(
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 11.sp
        )
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      colors = SwitchDefaults.colors(
        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
        checkedTrackColor = accentColor,
        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
      ),
      modifier = Modifier.testTag(testTag)
    )
  }
}

@Composable
private fun ThemeModeOptionCard(
  title: String,
  subtitle: String,
  isSelected: Boolean,
  isDarkPreview: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor = if (isSelected) accentColor else MaterialTheme.colorScheme.outline
  val containerBg = if (isSelected) accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
  val previewBg = if (isDarkPreview) Color(0xFF0A0F1D) else Color(0xFFF3F4F6)
  val previewCard = if (isDarkPreview) Color(0xFF1A2234) else Color(0xFFFFFFFF)
  val previewDot = if (isDarkPreview) Color(0xFF00E5FF) else Color(0xFF0284C7)

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = containerBg,
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    modifier = modifier
      .heightIn(min = 72.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
  ) {
    Row(
      modifier = Modifier.padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(previewBg)
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
          .padding(5.dp)
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(4.dp))
            .background(previewCard)
            .padding(4.dp)
        ) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(previewDot)
              .align(Alignment.TopEnd)
          )
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface
          )
          if (isSelected) {
            Icon(
              imageVector = Icons.Default.Check,
              contentDescription = "$title Selected",
              tint = accentColor,
              modifier = Modifier.size(14.dp)
            )
          }
        }
        Text(
          text = subtitle,
          fontSize = 10.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1
        )
      }
    }
  }
}

@Composable
private fun LiveHexGridPreview(settings: AppSettingsState) {
  val sampleBytes = intArrayOf(0x4C, 0x53, 0x31, 0x00, 0x9F, 0x4A, 0x7E, 0x21)
  val density = settings.displayDensity
  val cellW = (density.cellWidthDp + if (settings.byteFormat == NumberFormatRadix.DECIMAL) 5 else 0).dp
  val cellH = density.cellHeightDp.dp
  val fontSize = if (settings.byteFormat == NumberFormatRadix.DECIMAL) {
    (density.fontSizeSp - 1).sp
  } else {
    density.fontSizeSp.sp
  }

  Surface(
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Text(
        text = "LIVE GRID PREVIEW (${density.label.uppercase()} • ${settings.byteFormat.shortTag} BYTES • ${settings.addressFormat.shortTag} OFFSETS)",
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 9.sp,
          fontWeight = FontWeight.Bold,
          color = CyberCyan
        )
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = if (settings.addressFormat == NumberFormatRadix.DECIMAL) "0000384" else "000180",
          style = HexAddressStyle.copy(
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        )
        Spacer(modifier = Modifier.width(8.dp))
        sampleBytes.forEachIndexed { idx, value ->
          if (idx == 4) Spacer(modifier = Modifier.width(4.dp))
          val isSelected = idx == 5
          val formatted = if (settings.byteFormat == NumberFormatRadix.DECIMAL) "%03d".format(value) else "%02X".format(value)
          val color = when {
            isSelected -> Color.Black
            value == 0 -> ByteNull
            value >= 128 -> ByteHigh
            else -> ByteAscii
          }
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .width(cellW)
              .height(cellH)
              .clip(RoundedCornerShape(4.dp))
              .background(if (isSelected) CyberCyan else Color.Transparent)
          ) {
            Text(
              text = formatted,
              style = HexByteStyle.copy(fontSize = fontSize, color = color)
            )
          }
        }
        if (settings.showAsciiColumn) {
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "LS1··J~!",
            style = HexAsciiStyle.copy(fontSize = fontSize, color = NeonEmerald)
          )
        }
      }
    }
  }
}
