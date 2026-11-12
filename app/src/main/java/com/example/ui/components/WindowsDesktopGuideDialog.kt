package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple

@Composable
fun WindowsDesktopGuideDialog(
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
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.DesktopWindows, contentDescription = null, tint = CyberCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "Android & Windows Dual Support",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "Native desktop experience with full keyboard, mouse, and multi-window",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close")
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TabRow(
          selectedTabIndex = selectedTab,
          containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("Keyboard Shortcuts", fontSize = 12.sp) },
            icon = { Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.height(16.dp)) }
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("Windows 11 WSA Setup", fontSize = 12.sp) },
            icon = { Icon(Icons.Default.Laptop, contentDescription = null, modifier = Modifier.height(16.dp)) }
          )
          Tab(
            selected = selectedTab == 2,
            onClick = { selectedTab = 2 },
            text = { Text("Mouse & Desktop Features", fontSize = 12.sp) },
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
              // Keyboard Shortcuts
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
                ShortcutItem("Ctrl + H", "Open .HPT ↔ .BIN Conversion Tool", "Tools"),
                ShortcutItem("Ctrl + I", "Open Custom Type Interpreter", "Tools"),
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
                  Row(verticalAlignment = Alignment.CenterVertically) {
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

            1 -> {
              // Windows 11 WSA Setup
              Text(
                text = "Running HexBin natively on Windows 11",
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
                    text = "1. Enable 'Windows Subsystem for Android' with Developer Mode in Windows Settings.\n" +
                        "2. Note your WSA IP address (typically 127.0.0.1:58526).\n" +
                        "3. In Windows Terminal / Command Prompt run:",
                    fontSize = 12.sp
                  )

                  val cmd = "adb connect 127.0.0.1:58526\nadb install -r HexBin.apk"
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(6.dp))
                      .background(Color.Black)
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

                  Text(
                    text = "Alternatively, install WSA-Pacman on Windows to double-click and install the APK directly into Windows 11 Start Menu.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }

              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Method 2: Google Play Games for PC / Emulators",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NeonAmber
                  )
                  Text(
                    text = "• Compatible with Google Play Games for PC.\n" +
                        "• Compatible with Android Studio Desktop Emulator, BlueStacks 5, and LDPlayer.\n" +
                        "• Direct file drag-and-drop into Windows shared folders.",
                    fontSize = 12.sp
                  )
                }
              }
            }

            2 -> {
              // Mouse & Desktop features
              Text(
                text = "Desktop Mouse & Windowing Features",
                style = MaterialTheme.typography.labelLarge.copy(color = NeonPurple, fontWeight = FontWeight.Bold)
              )

              val features = listOf(
                DesktopFeature(
                  title = "Adaptive Multi-Window & Freeform Resizing",
                  description = "HexBin dynamically adapts from phone portrait up to 4K Ultrawide desktop monitors. When the window width is >= 840dp, the layout automatically splits into dual panes with Hex Editor and Structured Fields side-by-side."
                ),
                DesktopFeature(
                  title = "Full Mouse & Trackpad Precision",
                  description = "Click any byte to instantly target its offset. Double-click to expand the 8-bit flipper sheet. In 3D Mapping & Sculptor, click-and-drag with mouse to rotate and tilt the calibration terrain."
                ),
                DesktopFeature(
                  title = "Clipboard Synchronization",
                  description = "Seamlessly copy and paste between Windows host clipboard and HexBin. Supports formatted hex strings (e.g. '0x12 0x34', '12 34 FF', or plain ASCII text)."
                ),
                DesktopFeature(
                  title = "Hardware Pass-through (USB & BT)",
                  description = "In WSA or supported desktop environments, USB Serial FTDI/CP2102 and Bluetooth OBD devices (OBDLink, ELM327, FlashScan) pass through for vehicle flashing and bin dumping."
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
            Text("Got It", color = Color.Black, fontWeight = FontWeight.Bold)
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
