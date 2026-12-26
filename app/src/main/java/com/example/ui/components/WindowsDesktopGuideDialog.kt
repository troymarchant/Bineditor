package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.WindowsSavedDownload
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WindowsDesktopGuideDialog(
  activeFileName: String = "calibration.bin",
  isDownloadingWindows: Boolean = false,
  lastDownloaded: WindowsSavedDownload? = null,
  feedbackMessage: String? = null,
  feedbackIsError: Boolean = false,
  onDownloadWindowsZip: () -> Unit = {},
  onDownloadWindowsInstallerBat: () -> Unit = {},
  onDownloadStandalonePs1: () -> Unit = {},
  onSaveCopyToFolder: () -> Unit = {},
  onShareDownloadedToPc: (WindowsSavedDownload) -> Unit = {},
  onOpenDownloaded: (WindowsSavedDownload) -> Unit = {},
  onOpenDownloadsFolder: () -> Unit = {},
  onCopyText: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .padding(16.dp)
        .testTag("dialog_windows_desktop")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.DesktopWindows, contentDescription = null, tint = CyberCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "Windows v41.0 Full Program Download & PC Support",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "v41.0: Read/Write ECM + all 8 scrollable tabs + separate full-screen windows + VXDIAG VCX Nano primary & OBDX Pro VT + Byte Translator (zero simulations)",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close")
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        ScrollableTabRow(
          selectedTabIndex = selectedTab,
          containerColor = MaterialTheme.colorScheme.surfaceVariant,
          edgePadding = 4.dp
        ) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("Windows Download", fontSize = 12.sp) },
            icon = { Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.height(16.dp)) },
            modifier = Modifier.testTag("tab_windows_download")
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("Keyboard Shortcuts", fontSize = 12.sp) },
            icon = { Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.height(16.dp)) }
          )
          Tab(
            selected = selectedTab == 2,
            onClick = { selectedTab = 2 },
            text = { Text("Windows 11 WSA Setup", fontSize = 12.sp) },
            icon = { Icon(Icons.Default.Laptop, contentDescription = null, modifier = Modifier.height(16.dp)) }
          )
          Tab(
            selected = selectedTab == 3,
            onClick = { selectedTab = 3 },
            text = { Text("Mouse & Desktop", fontSize = 12.sp) },
            icon = { Icon(Icons.Default.Mouse, contentDescription = null, modifier = Modifier.height(16.dp)) }
          )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          when (selectedTab) {
            0 -> {
              Text(
                text = "Direct Windows 10 / 11 v41.0 Full Program Downloads",
                style = MaterialTheme.typography.labelLarge.copy(color = NeonEmerald, fontWeight = FontWeight.Bold)
              )

              if (feedbackMessage != null) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = if (feedbackIsError) MaterialTheme.colorScheme.errorContainer else CyberCyan.copy(alpha = 0.14f),
                  border = BorderStroke(1.dp, if (feedbackIsError) MaterialTheme.colorScheme.error else CyberCyan),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("windows_download_feedback_banner")
                ) {
                  Text(
                    text = feedbackMessage,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (feedbackIsError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                  )
                }
              }

              if (lastDownloaded != null) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = NeonEmerald.copy(alpha = 0.12f),
                  border = BorderStroke(1.dp, NeonEmerald),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("windows_download_completed_card")
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Icon(Icons.Default.CheckCircle, contentDescription = "Downloaded", tint = NeonEmerald)
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = "Downloaded: ${lastDownloaded.artifact.fileName}",
                          fontWeight = FontWeight.Bold,
                          fontSize = 13.sp,
                          color = NeonEmerald
                        )
                        Text(
                          text = "Saved to ${lastDownloaded.displayPath} (${String.format(Locale.US, "%.1f", lastDownloaded.artifact.bytes.size / 1024.0)} KB • SHA-256: ${lastDownloaded.sha256Short})",
                          fontSize = 11.sp,
                          fontFamily = FontFamily.Monospace,
                          color = MaterialTheme.colorScheme.onSurface
                        )
                      }
                    }

                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      Button(
                        onClick = { onShareDownloadedToPc(lastDownloaded) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 42.dp).testTag("button_share_windows_pc")
                      ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share to PC", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                      }
                      OutlinedButton(
                        onClick = { onOpenDownloaded(lastDownloaded) },
                        modifier = Modifier.heightIn(min = 42.dp).testTag("button_open_windows_download")
                      ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                      }
                      OutlinedButton(
                        onClick = onSaveCopyToFolder,
                        modifier = Modifier.heightIn(min = 42.dp).testTag("button_save_copy_windows")
                      ) {
                        Icon(Icons.Default.SaveAs, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Copy As...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                      }
                      OutlinedButton(
                        onClick = onOpenDownloadsFolder,
                        modifier = Modifier.heightIn(min = 42.dp).testTag("button_open_downloads_folder")
                      ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Downloads Folder", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                }
              }

              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Portable Windows v41.0 Full Program Bundle (.ZIP)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NeonEmerald
                  )
                  Text(
                    text = "Saves directly to Downloads/HexBin/. Includes Launch_HexBin_Windows.bat, zero-dependency .NET WinForms GUI with scrollbars on EVERY tab & full-screen window (Overview, Hex & Diff, 2D Cal Table, 2D Curve Plot, Dependency Graph, Strings, Checksums, OBDX Pro VT Diagnostics + DTC Clear Safety Dialog), Byte Range Translator sidebar, active file '$activeFileName', and MapPack CSV.",
                    fontSize = 12.sp
                  )
                  Button(
                    onClick = onDownloadWindowsZip,
                    enabled = !isDownloadingWindows,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .testTag("button_download_windows_zip")
                  ) {
                    if (isDownloadingWindows) {
                      CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                    } else {
                      Icon(Icons.Default.Download, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = if (isDownloadingWindows) "Saving to Downloads..." else "Download HexBin_v41_Windows_Program.zip",
                      fontWeight = FontWeight.Bold
                    )
                  }
                  OutlinedButton(
                    onClick = onSaveCopyToFolder,
                    enabled = !isDownloadingWindows,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                  ) {
                    Icon(Icons.Default.SaveAs, contentDescription = null, tint = CyberCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Choose Save Folder (.ZIP via Files Picker)...", color = CyberCyan, fontWeight = FontWeight.Bold)
                  }
                }
              }

              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "1-File Windows v41.0 Installer (.BAT) & Script (.PS1)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NeonAmber
                  )
                  Text(
                    text = "Single self-extracting Windows v41.0 batch installer. Saves directly to Downloads/HexBin/ — copy to Windows 10/11 and double-click to install into %LOCALAPPDATA%\\HexBin_v41 with a Desktop shortcut.",
                    fontSize = 12.sp
                  )
                  OutlinedButton(
                    onClick = onDownloadWindowsInstallerBat,
                    enabled = !isDownloadingWindows,
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .testTag("button_download_windows_bat")
                  ) {
                    Icon(Icons.Default.DesktopWindows, contentDescription = null, tint = NeonAmber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Download HexBin_v41_Windows_Installer.bat", color = NeonAmber, fontWeight = FontWeight.Bold)
                  }
                  OutlinedButton(
                    onClick = onDownloadStandalonePs1,
                    enabled = !isDownloadingWindows,
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .testTag("button_download_windows_ps1")
                  ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = CyberCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Download Standalone HexBin_WinOLS_Desktop.ps1", color = CyberCyan, fontWeight = FontWeight.Bold)
                  }
                }
              }

              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Build Full Kotlin Desktop Installer (.MSI / .EXE on Windows PC)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = CyberCyan
                  )
                  Text(
                    text = "For full JVM Compose Desktop workstation (:desktop + :shared): 3-pane WinOLS studio, Pop-out 3D Surface window, Batch Macro utility, and J2534/COM/Bluetooth hardware.",
                    fontSize = 12.sp
                  )
                  val msiCmd = "gradle :desktop:run\ngradle :desktop:packageMsi"
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(6.dp))
                      .background(MaterialTheme.colorScheme.background)
                      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                      .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = msiCmd,
                      fontFamily = FontFamily.Monospace,
                      fontSize = 11.sp,
                      color = CyberCyan
                    )
                    IconButton(onClick = { onCopyText(msiCmd) }) {
                      Icon(Icons.Default.ContentCopy, contentDescription = "Copy Windows MSI command", tint = CyberCyan)
                    }
                  }
                }
              }
            }

            1 -> {
              Text(
                text = "Supported Physical Keyboard Shortcuts",
                style = MaterialTheme.typography.labelLarge.copy(color = CyberCyan, fontWeight = FontWeight.Bold)
              )

              val shortcuts = listOf(
                ShortcutItem("Ctrl + O", "Open any file (Storage Access Framework)", "File"),
                ShortcutItem("Ctrl + S", "Save current binary file", "File"),
                ShortcutItem("Ctrl + N", "Create new binary file", "File"),
                ShortcutItem("Ctrl + Z", "Undo last edit", "Edit"),
                ShortcutItem("Ctrl + Y / Ctrl+Shift+Z", "Redo last undone edit", "Edit"),
                ShortcutItem("Ctrl + C", "Copy selected byte as Hex", "Edit"),
                ShortcutItem("Ctrl + V", "Paste Hex or ASCII string at offset", "Edit"),
                ShortcutItem("Ctrl + F", "Find and Replace (Hex/ASCII)", "Search"),
                ShortcutItem("Ctrl + K", "Open Auto Checksum Fixer", "Tools"),
                ShortcutItem("Ctrl + D", "Open USB & Bluetooth Hardware Devices", "Tools"),
                ShortcutItem("Ctrl + Shift + D", "Jump to Next Diff vs Original (WinOLS)", "WinOLS"),
                ShortcutItem("M / W", "WinOLS Column Width -1 / +1", "WinOLS"),
                ShortcutItem("Ctrl + H", "Open .HPT <-> .BIN Conversion Tool", "Tools"),
                ShortcutItem("Ctrl + I", "Open Custom Type Interpreter", "Tools"),
                ShortcutItem("Ctrl + G", "Toggle 2D Table Graph Panel", "Table"),
                ShortcutItem("Ctrl + Shift + I", "Bilinear Interpolate Table Selection", "Table"),
                ShortcutItem("Ctrl + ,", "Open Preferences & Settings", "Tools"),
                ShortcutItem("Arrow Keys", "Navigate byte selection (Left/Right/Up/Down)", "Nav"),
                ShortcutItem("Page Up / Down", "Navigate previous/next page (256B-1KB)", "Nav"),
                ShortcutItem("Enter / Space", "Open 8-Bit Interactive Flipper & Inspector", "Edit")
              )

              shortcuts.forEach { item ->
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                      modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(CyberCyan.copy(alpha = 0.2f))
                        .border(1.dp, CyberCyan, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                      Text(
                        text = item.shortcut,
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontFamily = FontFamily.Monospace,
                          fontWeight = FontWeight.Bold,
                          color = CyberCyan
                        )
                      )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                      text = item.description,
                      style = MaterialTheme.typography.bodySmall
                    )
                  }

                  Text(
                    text = item.category,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 10.sp,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  )
                }
              }
            }

            2 -> {
              Text(
                text = "Running Full Android Compose APK on Windows 11",
                style = MaterialTheme.typography.labelLarge.copy(color = NeonEmerald, fontWeight = FontWeight.Bold)
              )

              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Method 1: Windows Subsystem for Android (WSA)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NeonEmerald
                  )
                  Text(
                    text = "1. Export the APK from the AI Studio project menu (Settings -> Generate APK).\n" +
                        "2. Enable 'Windows Subsystem for Android' with Developer Mode in Windows 11.\n" +
                        "3. In Windows Terminal run (or use Install_WSA_Android_App.bat inside the ZIP):",
                    fontSize = 12.sp
                  )

                  val cmd = "adb connect 127.0.0.1:58526\nadb install -r HexBin.apk"
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(6.dp))
                      .background(MaterialTheme.colorScheme.background)
                      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                      .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = cmd,
                      fontFamily = FontFamily.Monospace,
                      fontSize = 11.sp,
                      color = CyberCyan
                    )
                    IconButton(onClick = { onCopyText(cmd) }) {
                      Icon(Icons.Default.ContentCopy, contentDescription = "Copy command", tint = CyberCyan)
                    }
                  }
                }
              }

              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Method 2: Android Studio Desktop Emulator / BlueStacks 5",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NeonAmber
                  )
                  Text(
                    text = "• Direct APK drag-and-drop into emulator window.\n" +
                        "• Shared Windows folders for instant .bin/.csv/.kp file loading.",
                    fontSize = 12.sp
                  )
                }
              }
            }

            3 -> {
              Text(
                text = "Desktop Mouse & Windowing Features",
                style = MaterialTheme.typography.labelLarge.copy(color = NeonPurple, fontWeight = FontWeight.Bold)
              )

              val features = listOf(
                DesktopFeature(
                  title = "Adaptive Multi-Window & Freeform Resizing",
                  description = "HexBin dynamically adapts from phone portrait up to 4K Ultrawide desktop monitors. When the window width is >= 840dp, layouts automatically split into dual panes (WinOLS Map Tree beside Synchronized 2D Curve + Word Dump)."
                ),
                DesktopFeature(
                  title = "Full Mouse & Trackpad Precision",
                  description = "Scroll wheel zooms the WinOLS 2D Hex-Curve horizontally; click/drag scrubs offsets synchronously. In 3D Mapping & Sculptor, click-and-drag rotates and tilts the calibration terrain."
                ),
                DesktopFeature(
                  title = "Clipboard Synchronization",
                  description = "Seamlessly copy and paste between Windows host clipboard and HexBin. Supports formatted hex strings and plain ASCII text."
                ),
                DesktopFeature(
                  title = "Hardware Pass-through (USB & BT)",
                  description = "In WSA or supported desktop environments, USB Serial FTDI/CP2102 and Bluetooth OBD devices pass through for vehicle flashing and bin dumping."
                )
              )

              features.forEach { feat ->
                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Column(modifier = Modifier.padding(10.dp)) {
                    Text(text = feat.title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberCyan)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = feat.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan)
          ) {
            Text("Close", color = Color.Black, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

private data class ShortcutItem(
  val shortcut: String,
  val description: String,
  val category: String
)

private data class DesktopFeature(
  val title: String,
  val description: String
)
