package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.ui.components.AnalyzerView
import com.example.ui.components.Binary3DView
import com.example.ui.components.ByteInspectorSheet
import com.example.ui.components.CalibrationTableEditor
import com.example.ui.components.ChecksumFixerDialog
import com.example.ui.components.CompareDialog
import com.example.ui.components.CustomTypeInterpreterDialog
import com.example.ui.components.DevicesDialog
import com.example.ui.components.EfiLiveNavigator
import com.example.ui.components.FileStructureVisualizer
import com.example.ui.components.FillRangeDialog
import com.example.ui.components.HexGridView
import com.example.ui.components.HexSearchBar
import com.example.ui.components.HptConvertDialog
import com.example.ui.components.HumanInteractionView
import com.example.ui.components.ImportExportHubDialog
import com.example.ui.components.NewFileDialog
import com.example.ui.components.SamplesDialog
import com.example.ui.components.SearchReplaceDialog
import com.example.ui.components.StructureFieldsView
import com.example.ui.components.WindowsDesktopGuideDialog
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DarkBg
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.viewmodel.ActiveTab
import com.example.viewmodel.BinEditorViewModel
import com.example.viewmodel.DesktopShortcutAction
import com.example.viewmodel.SearchMode

enum class ExtendedMainView {
  SIDE_BY_SIDE,
  HUMAN_INTERACTION,
  MAP_3D,
  TABLES_HISTOGRAMS,
  LAYOUT_DIAGRAM,
  EFILIVE_NAVIGATOR,
  ANALYZER
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
  viewModel: BinEditorViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsState()
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var activeView by remember { mutableStateOf(ExtendedMainView.SIDE_BY_SIDE) }

  // Dialog visibility states
  var showNewFileDialog by remember { mutableStateOf(false) }
  var showSearchDialog by remember { mutableStateOf(false) }
  var showFillRangeDialog by remember { mutableStateOf(false) }
  var showSamplesDialog by remember { mutableStateOf(false) }
  var showHptDialog by remember { mutableStateOf(false) }
  var showDevicesDialog by remember { mutableStateOf(false) }
  var showImportExportHub by remember { mutableStateOf(false) }
  var showByteInspectorSheet by remember { mutableStateOf(false) }
  var showCompareDialog by remember { mutableStateOf(false) }
  var showTypeInterpreterDialog by remember { mutableStateOf(false) }
  var showChecksumFixerDialog by remember { mutableStateOf(false) }
  var showWindowsGuideDialog by remember { mutableStateOf(false) }

  // Storage Access Framework File Pickers
  val openDocumentLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    uri?.let { viewModel.loadFromUri(context, it) }
  }

  val createDocumentLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/octet-stream")
  ) { uri: Uri? ->
    uri?.let { viewModel.saveAsNewFile(context, it) }
  }

  // Handle ViewModel snackbars
  LaunchedEffect(uiState.uiMessage) {
    uiState.uiMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg.text)
      viewModel.clearMessage()
    }
  }

  fun copyToClipboard(text: String, label: String = "HexBin Copy") {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    viewModel.showMessage("Copied to clipboard")
  }

  fun pasteFromClipboard() {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = cm.primaryClip
    if (clip != null && clip.itemCount > 0) {
      val text = clip.getItemAt(0).text?.toString() ?: ""
      val clean = text.replace(" ", "").replace(",", "").replace("0x", "")
      if (clean.length >= 2 && clean.length % 2 == 0 && clean.all { it in "0123456789abcdefABCDEF" }) {
        val bytes = ByteArray(clean.length / 2)
        for (i in bytes.indices) {
          bytes[i] = clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        val currentOffset = uiState.selectedOffset
        for (i in bytes.indices) {
          if (currentOffset + i < uiState.document.data.size) {
            viewModel.updateByte(currentOffset + i, bytes[i])
          }
        }
        viewModel.showMessage("Pasted ${bytes.size} bytes at 0x%04X".format(currentOffset))
      } else {
        // Plain text bytes
        val textBytes = text.toByteArray(Charsets.UTF_8)
        val currentOffset = uiState.selectedOffset
        for (i in textBytes.indices) {
          if (currentOffset + i < uiState.document.data.size) {
            viewModel.updateByte(currentOffset + i, textBytes[i])
          }
        }
        viewModel.showMessage("Pasted ${textBytes.size} ASCII chars at 0x%04X".format(currentOffset))
      }
    } else {
      viewModel.showMessage("Clipboard is empty", isError = true)
    }
  }

  // Handle physical desktop and Windows keyboard shortcuts
  LaunchedEffect(Unit) {
    viewModel.shortcutActionFlow.collect { action ->
      when (action) {
        DesktopShortcutAction.OpenFile -> openDocumentLauncher.launch(arrayOf("*/*"))
        DesktopShortcutAction.SaveFile -> {
          viewModel.saveCurrentFile(context) {
            createDocumentLauncher.launch(uiState.document.fileName)
          }
        }
        DesktopShortcutAction.NewFile -> showNewFileDialog = true
        DesktopShortcutAction.FindReplace -> viewModel.setDockedSearchBarVisible(true)
        DesktopShortcutAction.ChecksumFixer -> showChecksumFixerDialog = true
        DesktopShortcutAction.Devices -> showDevicesDialog = true
        DesktopShortcutAction.HptConvert -> showHptDialog = true
        DesktopShortcutAction.TypeInterpreter -> showTypeInterpreterDialog = true
        DesktopShortcutAction.CopyByte -> {
          val current = uiState.document.data
          val offset = uiState.selectedOffset
          if (offset < current.size) {
            val b = current[offset].toInt() and 0xFF
            copyToClipboard("%02X".format(b), "Hex Byte")
          }
        }
        DesktopShortcutAction.PasteByte -> pasteFromClipboard()
        DesktopShortcutAction.OpenWindowsGuide -> showWindowsGuideDialog = true
      }
    }
  }

  fun shareBinaryFile() {
    try {
      val file = viewModel.exportToCacheFile(context)
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/octet-stream"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(shareIntent, "Share .bin file"))
    } catch (e: Exception) {
      viewModel.showMessage("Share failed: ${e.message}", isError = true)
    }
  }

  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      // EFILive Signature Top Ribbon
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surface)
          .border(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        TopAppBar(
          title = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
              // EFILive Brand Tag
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(4.dp))
                  .background(CyberCyan)
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "EFILIVE",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Black,
                    color = Color.Black,
                    letterSpacing = 1.sp
                  )
                )
              }

              Spacer(modifier = Modifier.width(8.dp))

              // File name
              Text(
                text = uiState.document.fileName,
                style = MaterialTheme.typography.titleMedium.copy(
                  fontWeight = FontWeight.Bold,
                  fontFamily = FontFamily.Monospace
                ),
                maxLines = 1
              )

              if (uiState.document.isModified) {
                Text(
                  text = "*",
                  style = MaterialTheme.typography.titleLarge.copy(color = NeonAmber, fontWeight = FontWeight.Bold),
                  modifier = Modifier.padding(start = 2.dp)
                )
              }

              Spacer(modifier = Modifier.width(8.dp))

              // Size badge
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(4.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant)
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "${uiState.document.data.size} B",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                )
              }
            }
          },
          actions = {
            // Copy & Paste
            IconButton(
              onClick = {
                val current = uiState.document.data
                val offset = uiState.selectedOffset
                if (offset < current.size) {
                  val b = current[offset].toInt() and 0xFF
                  copyToClipboard("%02X".format(b), "Hex Byte")
                }
              },
              modifier = Modifier.testTag("button_copy_byte")
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy Byte")
            }
            IconButton(
              onClick = { pasteFromClipboard() },
              modifier = Modifier.testTag("button_paste_byte")
            ) {
              Icon(Icons.Default.ContentPaste, contentDescription = "Paste at Offset")
            }

            // Undo & Redo
            IconButton(
              onClick = { viewModel.undo() },
              enabled = uiState.canUndo,
              modifier = Modifier.testTag("button_undo")
            ) {
              Icon(Icons.Default.Undo, contentDescription = "Undo")
            }
            IconButton(
              onClick = { viewModel.redo() },
              enabled = uiState.canRedo,
              modifier = Modifier.testTag("button_redo")
            ) {
              Icon(Icons.Default.Redo, contentDescription = "Redo")
            }

            // Save
            IconButton(
              onClick = {
                viewModel.saveCurrentFile(context) {
                  createDocumentLauncher.launch(uiState.document.fileName)
                }
              },
              modifier = Modifier.testTag("button_save")
            ) {
              Icon(Icons.Default.Save, contentDescription = "Save File", tint = if (uiState.document.isModified) NeonAmber else CyberCyan)
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )

        // EFILive Sub-Ribbon Quick Toolbar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Open any file
          FilledTonalButton(
            onClick = { openDocumentLauncher.launch(arrayOf("*/*")) },
            modifier = Modifier.height(30.dp).testTag("toolbar_open_file")
          ) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Open Any File", fontSize = 11.sp)
          }

          // New binary file
          FilledTonalButton(
            onClick = { showNewFileDialog = true },
            modifier = Modifier.height(30.dp).testTag("toolbar_new_file")
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("New .BIN", fontSize = 11.sp)
          }

          // Compare files
          FilledTonalButton(
            onClick = { showCompareDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonAmber.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_compare")
          ) {
            Icon(Icons.Default.Compare, contentDescription = null, tint = NeonAmber, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Compare / Diff", fontSize = 11.sp, color = NeonAmber, fontWeight = FontWeight.Bold)
          }

          // Auto Checksum Fixer
          FilledTonalButton(
            onClick = { showChecksumFixerDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonRose.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_checksum_fixer")
          ) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = NeonRose, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Checksum Fixer", fontSize = 11.sp, color = NeonRose, fontWeight = FontWeight.Bold)
          }

          // Type Interpreter tool
          FilledTonalButton(
            onClick = { showTypeInterpreterDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_type_interpreter")
          ) {
            Icon(Icons.Default.Pin, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Type Interpreter", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
          }

          // .HPT <-> .BIN Conversion
          FilledTonalButton(
            onClick = { showHptDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonPurple.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_hpt_convert")
          ) {
            Icon(Icons.Default.SyncAlt, contentDescription = null, tint = NeonPurple, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text(".HPT ↔ .BIN", fontSize = 11.sp, color = NeonPurple, fontWeight = FontWeight.Bold)
          }

          // Hardware Devices (USB / Bluetooth)
          FilledTonalButton(
            onClick = { showDevicesDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_devices")
          ) {
            Icon(Icons.Default.Usb, contentDescription = null, tint = NeonEmerald, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("USB & BT Devices", fontSize = 11.sp, color = NeonEmerald, fontWeight = FontWeight.Bold)
          }

          // Import & Export Hub
          FilledTonalButton(
            onClick = { showImportExportHub = true },
            modifier = Modifier.height(30.dp).testTag("toolbar_import_export")
          ) {
            Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Import / Export", fontSize = 11.sp)
          }

          // Human Studio (Easy Interaction)
          FilledTonalButton(
            onClick = { activeView = ExtendedMainView.HUMAN_INTERACTION },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.25f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_human_studio")
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Human Studio", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
          }

          // Search & Replace (Docked Search Bar)
          FilledTonalButton(
            onClick = { viewModel.toggleDockedSearchBar() },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (uiState.searchState.isDockedBarOpen) NeonAmber.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.height(30.dp).testTag("toolbar_search")
          ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = if (uiState.searchState.isDockedBarOpen) NeonAmber else CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Find & Search", fontSize = 11.sp, fontWeight = if (uiState.searchState.isDockedBarOpen) FontWeight.Bold else FontWeight.Normal)
          }

          // Samples
          FilledTonalButton(
            onClick = { showSamplesDialog = true },
            modifier = Modifier.height(30.dp).testTag("toolbar_samples")
          ) {
            Icon(Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Samples", fontSize = 11.sp)
          }

          // Windows & Desktop Guide
          FilledTonalButton(
            onClick = { showWindowsGuideDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.25f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_windows_desktop")
          ) {
            Icon(Icons.Default.DesktopWindows, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Windows & Desktop", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
          }
        }
      }
    },
    modifier = modifier.fillMaxSize()
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    ) {
      val isWideScreen = maxWidth >= 840.dp

      Column(
        modifier = Modifier
          .fillMaxSize()
          .background(DarkBg)
          .padding(8.dp)
      ) {
        // EFILive View Mode Tabs
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          FilterChip(
            selected = activeView == ExtendedMainView.SIDE_BY_SIDE,
            onClick = { activeView = ExtendedMainView.SIDE_BY_SIDE },
            label = { Text("Side-by-Side (Hex & Struct)", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.ViewStream, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.HUMAN_INTERACTION,
            onClick = { activeView = ExtendedMainView.HUMAN_INTERACTION },
            label = { Text("Human Studio (Easy Mode)", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.MAP_3D,
            onClick = { activeView = ExtendedMainView.MAP_3D },
            label = { Text("3D Mapping & Sculptor", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.TABLES_HISTOGRAMS,
            onClick = { activeView = ExtendedMainView.TABLES_HISTOGRAMS },
            label = { Text("2D Calibration Tables", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.LAYOUT_DIAGRAM,
            onClick = { activeView = ExtendedMainView.LAYOUT_DIAGRAM },
            label = { Text("File Structure Diagram", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.EFILIVE_NAVIGATOR,
            onClick = { activeView = ExtendedMainView.EFILIVE_NAVIGATOR },
            label = { Text("EFILive Parameter Tree", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.ANALYZER,
            onClick = { activeView = ExtendedMainView.ANALYZER },
            label = { Text("Integrity & Checksums", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )

          Spacer(modifier = Modifier.weight(1f))

          // Bytes per row toggle (8 vs 16)
          TextButton(
            onClick = {
              viewModel.setBytesPerRow(if (uiState.bytesPerRow == 8) 16 else 8)
            }
          ) {
            Text("${uiState.bytesPerRow} B/Row", fontSize = 10.sp, color = CyberCyan)
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // MAIN CONTENT AREA
        when (activeView) {
          ExtendedMainView.SIDE_BY_SIDE -> {
            if (isWideScreen) {
              Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                // Left: Hex Grid Editor with Docked Search Bar
                Column(modifier = Modifier.weight(1.1f)) {
                  if (uiState.searchState.isDockedBarOpen) {
                    HexSearchBar(
                      searchState = uiState.searchState,
                      onSearch = { q, mode -> viewModel.search(q, mode) },
                      onNextMatch = { viewModel.nextMatch() },
                      onPrevMatch = { viewModel.prevMatch() },
                      onSelectMatch = { idx -> viewModel.selectMatchIndex(idx) },
                      onToggleMatchList = { viewModel.toggleMatchListVisible() },
                      onOpenAdvancedDialog = { showSearchDialog = true },
                      onClose = { viewModel.setDockedSearchBarVisible(false) }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                  }

                  HexPaginationBar(
                    currentPage = uiState.currentPage,
                    pageSize = uiState.pageSize,
                    totalBytes = uiState.document.data.size,
                    onPrevPage = { viewModel.setPage(uiState.currentPage - 1) },
                    onNextPage = { viewModel.setPage(uiState.currentPage + 1) }
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  HexGridView(
                    data = uiState.document.data,
                    selectedOffset = uiState.selectedOffset,
                    highlightedRange = uiState.highlightedRange,
                    bytesPerRow = uiState.bytesPerRow,
                    pageStartOffset = uiState.currentPage * uiState.pageSize,
                    pageLength = minOf(uiState.pageSize, maxOf(0, uiState.document.data.size - (uiState.currentPage * uiState.pageSize))),
                    searchState = uiState.searchState,
                    onByteClick = { offset -> viewModel.selectOffset(offset) },
                    onByteDoubleTap = { offset ->
                      viewModel.selectOffset(offset)
                      showByteInspectorSheet = true
                    },
                    modifier = Modifier.weight(1f)
                  )
                }

                // Right: Interpreted Structured Fields Side-by-Side
                StructureFieldsView(
                  activeStructure = uiState.activeStructure,
                  availableTemplates = uiState.availableTemplates,
                  activeTemplate = uiState.activeTemplate,
                  detectedSignatures = uiState.detectedSignatures,
                  extractedStrings = uiState.extractedStrings,
                  selectedFieldIndex = uiState.selectedStructFieldIndex,
                  onSelectField = { index -> viewModel.selectStructField(index) },
                  onApplyTemplate = { tmpl, off -> viewModel.applyStructTemplate(tmpl, off) },
                  onUpdateFieldValue = { f, v -> viewModel.updateStructFieldValue(f, v) },
                  onJumpToOffset = { off -> viewModel.selectOffset(off) },
                  onAddCustomTemplate = { n, d, fl -> viewModel.addCustomTemplate(n, d, fl) },
                  modifier = Modifier.weight(0.9f)
                )
              }
            } else {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                if (uiState.searchState.isDockedBarOpen) {
                  HexSearchBar(
                    searchState = uiState.searchState,
                    onSearch = { q, mode -> viewModel.search(q, mode) },
                    onNextMatch = { viewModel.nextMatch() },
                    onPrevMatch = { viewModel.prevMatch() },
                    onSelectMatch = { idx -> viewModel.selectMatchIndex(idx) },
                    onToggleMatchList = { viewModel.toggleMatchListVisible() },
                    onOpenAdvancedDialog = { showSearchDialog = true },
                    onClose = { viewModel.setDockedSearchBarVisible(false) }
                  )
                }

                HexPaginationBar(
                  currentPage = uiState.currentPage,
                  pageSize = uiState.pageSize,
                  totalBytes = uiState.document.data.size,
                  onPrevPage = { viewModel.setPage(uiState.currentPage - 1) },
                  onNextPage = { viewModel.setPage(uiState.currentPage + 1) }
                )

                HexGridView(
                  data = uiState.document.data,
                  selectedOffset = uiState.selectedOffset,
                  highlightedRange = uiState.highlightedRange,
                  bytesPerRow = uiState.bytesPerRow,
                  pageStartOffset = uiState.currentPage * uiState.pageSize,
                  pageLength = minOf(uiState.pageSize, maxOf(0, uiState.document.data.size - (uiState.currentPage * uiState.pageSize))),
                  searchState = uiState.searchState,
                  onByteClick = { offset -> viewModel.selectOffset(offset) },
                  onByteDoubleTap = { offset ->
                    viewModel.selectOffset(offset)
                    showByteInspectorSheet = true
                  }
                )

                uiState.inspection?.let { ins ->
                  SelectedByteQuickBar(
                    inspection = ins,
                    onOpenFullInspector = { showByteInspectorSheet = true }
                  )
                }

                StructureFieldsView(
                  activeStructure = uiState.activeStructure,
                  availableTemplates = uiState.availableTemplates,
                  activeTemplate = uiState.activeTemplate,
                  detectedSignatures = uiState.detectedSignatures,
                  extractedStrings = uiState.extractedStrings,
                  selectedFieldIndex = uiState.selectedStructFieldIndex,
                  onSelectField = { index -> viewModel.selectStructField(index) },
                  onApplyTemplate = { tmpl, off -> viewModel.applyStructTemplate(tmpl, off) },
                  onUpdateFieldValue = { f, v -> viewModel.updateStructFieldValue(f, v) },
                  onJumpToOffset = { off -> viewModel.selectOffset(off) },
                  onAddCustomTemplate = { n, d, fl -> viewModel.addCustomTemplate(n, d, fl) }
                )
              }
            }
          }

          ExtendedMainView.HUMAN_INTERACTION -> {
            HumanInteractionView(
              fileName = uiState.document.fileName,
              totalBytes = uiState.document.data.size,
              activeStructure = uiState.activeStructure,
              extractedStrings = uiState.extractedStrings,
              humanSummaryText = viewModel.convertBinaryToHumanSummary(),
              humanJsonText = viewModel.convertBinaryToHumanJson(),
              onUpdateField = { f, v -> viewModel.updateStructFieldValue(f, v) },
              onUpdateStringAtOffset = { off, newStr ->
                val bytes = newStr.toByteArray(Charsets.UTF_8)
                for (i in bytes.indices) {
                  if (off + i < uiState.document.data.size) {
                    viewModel.updateByte(off + i, bytes[i])
                  }
                }
                viewModel.showMessage("Updated string at 0x%04X".format(off))
              },
              onJumpToOffset = { off ->
                viewModel.selectOffset(off)
                activeView = ExtendedMainView.SIDE_BY_SIDE
              },
              onCopyText = { txt, label -> copyToClipboard(txt, label) }
            )
          }

          ExtendedMainView.MAP_3D -> {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Binary3DView(
                data = uiState.document.data,
                selectedOffset = uiState.selectedOffset,
                onSelectOffset = { off -> viewModel.selectOffset(off) },
                onUpdateByte = { off, b -> viewModel.updateByte(off, b) },
                onFillRange = { s, e, b -> viewModel.fillRange(s, e, b) }
              )
            }
          }

          ExtendedMainView.TABLES_HISTOGRAMS -> {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              CalibrationTableEditor(
                data = uiState.document.data,
                tableStartOffset = (uiState.selectedOffset / 64) * 64,
                rows = 8,
                cols = 8,
                title = "B5913 Base Ignition Advance Table",
                unitLabel = "° Spark",
                onUpdateByte = { off, b -> viewModel.updateByte(off, b) },
                onFillRange = { s, e, b -> viewModel.fillRange(s, e, b) },
                onCopyTable = { copyToClipboard(it, "Calibration Table CSV") }
              )
            }
          }

          ExtendedMainView.LAYOUT_DIAGRAM -> {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              FileStructureVisualizer(
                activeStructure = uiState.activeStructure,
                totalFileBytes = uiState.document.data.size,
                selectedFieldIndex = uiState.selectedStructFieldIndex,
                onSelectField = { index -> viewModel.selectStructField(index) },
                onAddFieldDefinition = { fieldDef ->
                  val currentFields = uiState.activeStructure?.fields?.map { it.definition } ?: emptyList()
                  viewModel.addCustomTemplate(
                    name = "Custom Layout",
                    description = "User specified file structure",
                    fields = currentFields + fieldDef
                  )
                },
                onJumpToOffset = { off ->
                  viewModel.selectOffset(off)
                  activeView = ExtendedMainView.SIDE_BY_SIDE
                }
              )
            }
          }

          ExtendedMainView.EFILIVE_NAVIGATOR -> {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              EfiLiveNavigator(
                selectedItemId = null,
                onSelectItem = { item ->
                  viewModel.selectOffset(item.offset)
                  activeView = ExtendedMainView.SIDE_BY_SIDE
                  viewModel.showMessage("Jumped to ${item.code} at 0x%04X".format(item.offset))
                }
              )
            }
          }

          ExtendedMainView.ANALYZER -> {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
            ) {
              AnalyzerView(
                stats = uiState.stats,
                onCopyHash = { copyToClipboard(it) }
              )
            }
          }
        }
      }
    }
  }

  // DIALOGS & SHEETS

  if (showByteInspectorSheet) {
    androidx.compose.material3.ModalBottomSheet(
      onDismissRequest = { showByteInspectorSheet = false }
    ) {
      ByteInspectorSheet(
        inspection = uiState.inspection,
        onUpdateByte = { off, b -> viewModel.updateByte(off, b) },
        onToggleBit = { off, bit -> viewModel.toggleBit(off, bit) },
        onInsertByte = { off -> viewModel.insertBytes(off, 1, 0x00.toByte()) },
        onDeleteByte = { off -> viewModel.deleteBytes(off, 1) },
        onFillRangeRequest = {
          showByteInspectorSheet = false
          showFillRangeDialog = true
        },
        onDismiss = { showByteInspectorSheet = false }
      )
    }
  }

  if (showTypeInterpreterDialog) {
    CustomTypeInterpreterDialog(
      currentOffset = uiState.selectedOffset,
      totalBytes = uiState.document.data.size,
      data = uiState.document.data,
      onSelectOffset = { off ->
        viewModel.selectOffset(off)
      },
      onUpdateByteSequence = { offset, bytes ->
        for (i in bytes.indices) {
          viewModel.updateByte(offset + i, bytes[i])
        }
        viewModel.showMessage("Wrote ${bytes.size} bytes at 0x%04X".format(offset))
      },
      onDismiss = { showTypeInterpreterDialog = false }
    )
  }

  if (showCompareDialog) {
    CompareDialog(
      currentFileName = uiState.document.fileName,
      currentData = uiState.document.data,
      onApplySingleDiff = { off, newByte ->
        viewModel.updateByte(off, newByte)
        viewModel.showMessage("Applied byte 0x%02X at 0x%04X".format(newByte.toInt() and 0xFF, off))
      },
      onApplyAllDiffs = { diffs ->
        diffs.forEach { diff ->
          viewModel.updateByte(diff.offset, diff.comparedByte)
        }
        viewModel.showMessage("Merged ${diffs.size} differences into active binary")
        showCompareDialog = false
      },
      onLaunchOpenFileToCompare = {
        openDocumentLauncher.launch(arrayOf("*/*"))
      },
      onDismiss = { showCompareDialog = false }
    )
  }

  if (showNewFileDialog) {
    NewFileDialog(
      onCreate = { name, size, fillMode, text ->
        viewModel.createNewFile(name, size, fillMode, text)
        showNewFileDialog = false
      },
      onDismiss = { showNewFileDialog = false }
    )
  }

  if (showSearchDialog) {
    SearchReplaceDialog(
      searchState = uiState.searchState,
      onSearch = { q, isHex -> viewModel.search(q, isHex) },
      onNextMatch = { viewModel.nextMatch() },
      onPrevMatch = { viewModel.prevMatch() },
      onReplace = { s, r, isHex, all -> viewModel.replace(s, r, isHex, all) },
      onDismiss = { showSearchDialog = false }
    )
  }

  if (showFillRangeDialog) {
    FillRangeDialog(
      currentOffset = uiState.selectedOffset,
      totalBytes = uiState.document.data.size,
      onFill = { s, e, b ->
        viewModel.fillRange(s, e, b)
        showFillRangeDialog = false
      },
      onDismiss = { showFillRangeDialog = false }
    )
  }

  if (showSamplesDialog) {
    SamplesDialog(
      onSelectSample = { sample ->
        viewModel.loadSample(sample)
        showSamplesDialog = false
      },
      onDismiss = { showSamplesDialog = false }
    )
  }

  if (showHptDialog) {
    HptConvertDialog(
      currentFileName = uiState.document.fileName,
      currentData = uiState.document.data,
      onConvertHptToBin = {
        viewModel.convertHptToBin()
        showHptDialog = false
      },
      onConvertBinToHpt = { controller, osId, vin ->
        viewModel.convertBinToHpt(controller, osId, vin)
        showHptDialog = false
      },
      onDismiss = { showHptDialog = false }
    )
  }

  if (showDevicesDialog) {
    DevicesDialog(
      currentBinaryData = uiState.document.data,
      onBinaryReadFromDevice = { bytes, name ->
        viewModel.createNewFile(name, bytes.size, com.example.viewmodel.NewFileFillMode.ZEROES)
        for (i in bytes.indices) {
          viewModel.updateByte(i, bytes[i])
        }
        viewModel.showMessage("Loaded dump from hardware: $name (${bytes.size} bytes)")
      },
      onDismiss = { showDevicesDialog = false }
    )
  }

  if (showImportExportHub) {
    ImportExportHubDialog(
      currentFileName = uiState.document.fileName,
      currentData = uiState.document.data,
      onLaunchOpenFilePicker = { openDocumentLauncher.launch(arrayOf("*/*")) },
      onLaunchSaveAsPicker = { name -> createDocumentLauncher.launch(name) },
      onImportRawBytes = { bytes, name ->
        viewModel.createNewFile(name, bytes.size, com.example.viewmodel.NewFileFillMode.ZEROES)
        for (i in bytes.indices) viewModel.updateByte(i, bytes[i])
        viewModel.showMessage("Imported $name (${bytes.size} bytes)")
      },
      onOpenHptConvert = { showHptDialog = true },
      onOpenDevices = { showDevicesDialog = true },
      onCopyClipboard = { copyToClipboard(it) },
      onShareFile = { shareBinaryFile() },
      onDismiss = { showImportExportHub = false }
    )
  }

  if (showChecksumFixerDialog) {
    ChecksumFixerDialog(
      data = uiState.document.data,
      onApplyFixedBytes = { fixedBytes, msg ->
        for (i in fixedBytes.indices) {
          if (uiState.document.data[i] != fixedBytes[i]) {
            viewModel.updateByte(i, fixedBytes[i])
          }
        }
        viewModel.showMessage(msg)
      },
      onDismiss = { showChecksumFixerDialog = false }
    )
  }

  if (showWindowsGuideDialog) {
    WindowsDesktopGuideDialog(
      onCopyText = { copyToClipboard(it, "Windows Command") },
      onDismiss = { showWindowsGuideDialog = false }
    )
  }
}

@Composable
private fun HexPaginationBar(
  currentPage: Int,
  pageSize: Int,
  totalBytes: Int,
  onPrevPage: () -> Unit,
  onNextPage: () -> Unit,
) {
  val totalPages = if (totalBytes == 0) 1 else ((totalBytes - 1) / pageSize) + 1
  val startAddr = currentPage * pageSize
  val endAddr = minOf(startAddr + pageSize - 1, maxOf(0, totalBytes - 1))

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = "Range: 0x%06X .. 0x%06X (Page %d of %d)".format(startAddr, endAddr, currentPage + 1, totalPages),
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        color = CyberCyan
      )
    )

    Row {
      TextButton(
        onClick = onPrevPage,
        enabled = currentPage > 0
      ) {
        Text("◀ Prev", fontSize = 11.sp)
      }
      TextButton(
        onClick = onNextPage,
        enabled = currentPage < totalPages - 1
      ) {
        Text("Next ▶", fontSize = 11.sp)
      }
    }
  }
}

@Composable
private fun SelectedByteQuickBar(
  inspection: com.example.model.DecodedInspection,
  onOpenFullInspector: () -> Unit,
) {
  ElevatedCard(
    shape = RoundedCornerShape(8.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onOpenFullInspector)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = "0x%04X:".format(inspection.offset),
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = inspection.hexValue,
          style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = CyberCyan)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Dec: ${inspection.uint8}",
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Char: '${inspection.asciiChar}'",
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, color = NeonEmerald)
        )
      }
      Text(
        text = "Tap for 8-bit flipper & edit ▶",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = CyberCyan)
      )
    }
  }
}
