package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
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
import com.example.model.DeviceManager
import com.example.model.EcmOperationMode
import com.example.model.InterpolationMode
import com.example.model.NumberFormatRadix
import com.example.model.SaveFormat
import com.example.model.TableSelectionRange
import com.example.model.WindowsDownloadArtifact
import com.example.model.WindowsDownloadManager
import com.example.model.WindowsPackageExporter
import com.example.model.WindowsSavedDownload
import com.example.ui.components.AnalyzerView
import com.example.ui.components.Binary3DView
import com.example.ui.components.ByteInspectorSheet
import com.example.ui.components.ByteRangeTranslatorSidePanel
import com.example.ui.components.CalibrationTableEditor
import com.example.ui.components.ChecksumFixerDialog
import com.example.ui.components.CloudSyncDialog
import com.example.ui.components.CompareDialog
import com.example.ui.components.CustomTypeInterpreterDialog
import com.example.ui.components.DevicesDialog
import com.example.ui.components.EcuChecksumSuiteDialog
import com.example.ui.components.EfiLiveNavigator
import com.example.ui.components.FileStructureVisualizer
import com.example.ui.components.FillRangeDialog
import com.example.ui.components.HashChecksumsDialog
import com.example.ui.components.HexGridView
import com.example.ui.components.HexSearchBar
import com.example.ui.components.HptConvertDialog
import com.example.ui.components.HumanInteractionView
import com.example.ui.components.ImportExportHubDialog
import com.example.ui.components.Map3DMode
import com.example.ui.components.NewFileDialog
import com.example.ui.components.ReadWriteDialog
import com.example.ui.components.SamplesDialog
import com.example.ui.components.SearchAndIndexHubDialog
import com.example.ui.components.SearchReplaceDialog
import com.example.ui.components.StructureFieldsView
import com.example.ui.components.TunerProXdfView
import com.example.ui.components.UniversalSaveDialog
import com.example.ui.components.WinOlsStudioView
import com.example.ui.components.WindowsDesktopGuideDialog
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.viewmodel.ActiveTab
import com.example.viewmodel.BinEditorViewModel
import com.example.viewmodel.DesktopShortcutAction
import com.example.viewmodel.SearchMode

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.BatchInputFile
import com.example.model.IndexedMapTableEntry
import com.example.model.MapTableIndexEngine
import com.example.model.MapTableSourceKind
import com.example.model.PlayBillingManager
import com.example.model.PrivacyPolicyCatalog
import com.example.ui.components.BatchMacroDialog
import com.example.ui.components.DependencyFlowchartView
import com.example.ui.components.MapTableWindowDialog
import com.example.ui.components.MapsAndTablesIndexView
import com.example.ui.components.ObdDiagnosticsView
import com.example.ui.components.OverviewDashboardView
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.ProUpgradeDialog
import com.example.ui.components.SnapshotHistoryDialog
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ExtendedMainView {
  OVERVIEW_DASHBOARD,
  MAPS_INDEX,
  SIDE_BY_SIDE,
  WINOLS_STUDIO,
  OBD_DIAGNOSTICS,
  HUMAN_INTERACTION,
  TUNERPRO_XDF,
  MAP_3D,
  TABLES_HISTOGRAMS,
  DEPENDENCY_GRAPH,
  LAYOUT_DIAGRAM,
  EFILIVE_NAVIGATOR,
  ANALYZER,
  SETTINGS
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
  var previousNonSettingsView by remember { mutableStateOf(ExtendedMainView.SIDE_BY_SIDE) }
  var preferred3DMode by remember { mutableStateOf<Map3DMode?>(null) }

  val indexedMapsAndTables = remember(
    uiState.document.data,
    uiState.activeXdfProfile,
    uiState.availableXdfProfiles,
    uiState.winOlsProjectMaps,
    uiState.winOlsPotentialMaps,
  ) {
    MapTableIndexEngine.buildIndex(
      data = uiState.document.data,
      activeXdfProfile = uiState.activeXdfProfile,
      availableXdfProfiles = uiState.availableXdfProfiles,
      projectMaps = uiState.winOlsProjectMaps,
      potentialMaps = uiState.winOlsPotentialMaps,
    )
  }
  var openMapTableWindows by remember { mutableStateOf<List<IndexedMapTableEntry>>(emptyList()) }
  var activeWindowEntryId by remember { mutableStateOf<String?>(null) }
  var showMapTableWindow by remember { mutableStateOf(false) }

  fun openEntryInWindow(entry: IndexedMapTableEntry) {
    openMapTableWindows = (openMapTableWindows.filterNot { it.id == entry.id } + entry).takeLast(10)
    activeWindowEntryId = entry.id
    showMapTableWindow = true
  }

  fun closeMapWindowTab(entryId: String) {
    val remaining = openMapTableWindows.filterNot { it.id == entryId }
    openMapTableWindows = remaining
    if (activeWindowEntryId == entryId) {
      activeWindowEntryId = remaining.lastOrNull()?.id
      if (activeWindowEntryId == null) {
        showMapTableWindow = false
      }
    }
  }

  fun navigateToView(target: ExtendedMainView) {
    if (activeView != ExtendedMainView.SETTINGS) {
      previousNonSettingsView = activeView
    }
    activeView = target
  }

  val lifecycleOwner = LocalLifecycleOwner.current

  LaunchedEffect(context) {
    viewModel.attachSettingsContext(context)
    viewModel.initPlayBilling(context)
  }

  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPlayBilling(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  LaunchedEffect(activeView) {
    if (activeView == ExtendedMainView.OBD_DIAGNOSTICS &&
      !uiState.obdxVerifiedConnected &&
      !uiState.isAutoConnectingObdx
    ) {
      viewModel.findAndAutoConnectObdxProVt(
        context = context,
        triggerBtDiscoveryIfUnfound = false,
        silentIfNone = true,
      )
    }
  }

  BackHandler(enabled = activeView != ExtendedMainView.SIDE_BY_SIDE) {
    activeView = if (activeView == ExtendedMainView.SETTINGS) {
      previousNonSettingsView
    } else {
      ExtendedMainView.SIDE_BY_SIDE
    }
  }

  // Dialog visibility states
  var showNewFileDialog by remember { mutableStateOf(false) }
  var showSearchDialog by remember { mutableStateOf(false) }
  var showSearchAndIndexHubDialog by remember { mutableStateOf(false) }
  var showUniversalSaveDialog by remember { mutableStateOf(false) }
  var showCloudSyncDialog by remember { mutableStateOf(false) }
  var showFillRangeDialog by remember { mutableStateOf(false) }
  var showSamplesDialog by remember { mutableStateOf(false) }
  var showHptDialog by remember { mutableStateOf(false) }
  var showDevicesDialog by remember { mutableStateOf(false) }
  var initialEcmMode by remember { mutableStateOf(EcmOperationMode.READ_ECM) }
  var showImportExportHub by remember { mutableStateOf(false) }
  var showByteInspectorSheet by remember { mutableStateOf(false) }
  var showCompareDialog by remember { mutableStateOf(false) }
  var showTypeInterpreterDialog by remember { mutableStateOf(false) }
  var showChecksumFixerDialog by remember { mutableStateOf(false) }
  var showEcuChecksumSuiteDialog by remember { mutableStateOf(false) }
  var showHashChecksumsDialog by remember { mutableStateOf(false) }
  var showWindowsGuideDialog by remember { mutableStateOf(false) }
  var showReadWriteDialog by remember { mutableStateOf(false) }
  var showBatchMacroDialog by remember { mutableStateOf(false) }
  var showSnapshotHistoryDialog by remember { mutableStateOf(false) }
  var showProUpgradeDialog by remember { mutableStateOf(false) }
  var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
  var showTranslatorSidePanelOnCompact by remember { mutableStateOf(false) }
  var wideSidePanelTab by remember { mutableStateOf(0) }
  var isRangePickMode by remember { mutableStateOf(false) }
  var rangeAnchorOffset by remember { mutableStateOf(0) }

  val handleHexByteClick: (Int) -> Unit = { offset ->
    if (isRangePickMode) {
      val start = minOf(rangeAnchorOffset, offset)
      val end = maxOf(rangeAnchorOffset, offset)
      viewModel.selectByteRange(start, end - start + 1)
      isRangePickMode = false
    } else {
      rangeAnchorOffset = offset
      viewModel.selectOffset(offset)
    }
  }

  var pendingExportFormat by remember { mutableStateOf<SaveFormat?>(null) }
  var pendingCsvExportContent by remember { mutableStateOf<String?>(null) }
  var pendingCsvExportFileName by remember { mutableStateOf("calibration_table_3d_surface.csv") }
  var isDownloadingWindows by remember { mutableStateOf(false) }
  var lastWindowsDownload by remember { mutableStateOf<WindowsSavedDownload?>(null) }
  var windowsDownloadFeedback by remember { mutableStateOf<String?>(null) }
  var windowsDownloadIsError by remember { mutableStateOf(false) }
  var pendingBlockInjectOffset by remember { mutableStateOf(0) }
  var pendingBlockExportBytes by remember { mutableStateOf<ByteArray?>(null) }
  var pickedBatchFiles by remember { mutableStateOf<List<BatchInputFile>>(emptyList()) }
  var pendingBatchZipBytes by remember { mutableStateOf<ByteArray?>(null) }
  var pendingBatchZipFileName by remember { mutableStateOf("hexbin_batch_repaired.zip") }

  // Storage Access Framework File Pickers
  val openDocumentLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    uri?.let {
      viewModel.loadFromUri(context, it)
      navigateToView(ExtendedMainView.SIDE_BY_SIDE)
    }
  }

  val importMapPackLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    uri?.let { selectedUri ->
      try {
        val bytes = context.contentResolver.openInputStream(selectedUri)?.use { it.readBytes() }
        if (bytes != null) {
          val fileName = selectedUri.lastPathSegment?.substringAfterLast('/') ?: "mappack.csv"
          viewModel.importWinOlsMapPack(fileName, bytes)
        }
      } catch (e: Exception) {
        viewModel.showMessage("MapPack import failed: ${e.message}", isError = true)
      }
    }
  }

  val createDocumentLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("*/*")
  ) { uri: Uri? ->
    uri?.let { targetUri ->
      val fmt = pendingExportFormat
      if (fmt != null && fmt != SaveFormat.RAW_BIN) {
        val result = viewModel.universalExport(fmt)
        try {
          val stream = context.contentResolver.openOutputStream(targetUri, "w")
            ?: context.contentResolver.openOutputStream(targetUri)
          stream?.use { it.write(result.byteData); it.flush() }
          viewModel.showMessage("Saved as ${result.suggestedFileName} (${result.byteData.size} bytes)")
        } catch (e: Exception) {
          viewModel.showMessage("Save failed: ${e.message}", isError = true)
        }
        pendingExportFormat = null
      } else {
        viewModel.saveAsNewFile(context, targetUri)
      }
    }
  }

  val exportTableCsvLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("text/csv")
  ) { uri: Uri? ->
    val csvData = pendingCsvExportContent
    if (uri != null && csvData != null) {
      try {
        val bytes = csvData.toByteArray(Charsets.UTF_8)
        val stream = context.contentResolver.openOutputStream(uri, "w")
          ?: context.contentResolver.openOutputStream(uri)
        stream?.use { it.write(bytes); it.flush() }
        viewModel.showMessage("Exported $pendingCsvExportFileName (${bytes.size} bytes)")
      } catch (e: Exception) {
        viewModel.showMessage("CSV export failed: ${e.message}", isError = true)
      }
    }
    pendingCsvExportContent = null
  }

  val exportWindowsPackageLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("*/*")
  ) { uri: Uri? ->
    val artifact = viewModel.pendingWindowsArtifact
      ?: lastWindowsDownload?.artifact
      ?: WindowsPackageExporter.buildWindowsProgramZip(
        activeFileName = uiState.document.fileName,
        activeBinaryData = uiState.document.data,
        maps = uiState.winOlsProjectMaps + uiState.winOlsPotentialMaps,
        stats = uiState.stats
      )
    viewModel.pendingWindowsArtifact = null
    if (uri != null) {
      isDownloadingWindows = true
      scope.launch {
        val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          runCatching { WindowsDownloadManager.saveArtifactToUri(context, artifact, uri) }
        }
        isDownloadingWindows = false
        res.onSuccess { savedRecord ->
          lastWindowsDownload = savedRecord
          windowsDownloadIsError = false
          windowsDownloadFeedback = "Saved ${artifact.fileName} (${artifact.bytes.size} B) to selected folder."
          viewModel.showMessage("Saved Windows copy: ${artifact.fileName} (${artifact.bytes.size} B)")
        }.onFailure { e ->
          windowsDownloadIsError = true
          windowsDownloadFeedback = "Windows save failed: ${e.message}"
          viewModel.showMessage("Windows save failed: ${e.message}", isError = true)
        }
      }
    }
  }

  val injectBlockLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    uri?.let { selectedUri ->
      try {
        val bytes = context.contentResolver.openInputStream(selectedUri)?.use { it.readBytes() }
        if (bytes != null) {
          viewModel.writeBytesAtOffset(pendingBlockInjectOffset, bytes, expandIfNeeded = false)
        }
      } catch (e: Exception) {
        viewModel.showMessage("Block read failed: ${e.message}", isError = true)
      }
    }
  }

  val exportBlockBinLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/octet-stream")
  ) { uri: Uri? ->
    val payload = pendingBlockExportBytes
    if (uri != null && payload != null) {
      try {
        val stream = context.contentResolver.openOutputStream(uri, "w")
          ?: context.contentResolver.openOutputStream(uri)
        stream?.use { it.write(payload); it.flush() }
        viewModel.showMessage("Wrote block extract (${payload.size} B) to disk")
      } catch (e: Exception) {
        viewModel.showMessage("Block write failed: ${e.message}", isError = true)
      }
    }
    pendingBlockExportBytes = null
  }

  val batchMultiOpenLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenMultipleDocuments()
  ) { uris: List<Uri> ->
    if (uris.isNotEmpty()) {
      val loaded = uris.mapIndexedNotNull { idx, uri ->
        runCatching {
          val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
          val name = uri.lastPathSegment?.substringAfterLast('/') ?: "batch_${idx + 1}.bin"
          BatchInputFile(id = "uri_${System.currentTimeMillis()}_$idx", fileName = name, data = bytes)
        }.getOrNull()
      }
      if (loaded.isNotEmpty()) {
        pickedBatchFiles = pickedBatchFiles + loaded
        viewModel.showMessage("Added ${loaded.size} binary file(s) to Batch Queue")
      }
    }
  }

  val exportBatchZipLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/zip")
  ) { uri: Uri? ->
    val zipData = pendingBatchZipBytes
    if (uri != null && zipData != null) {
      try {
        val stream = context.contentResolver.openOutputStream(uri, "w")
          ?: context.contentResolver.openOutputStream(uri)
        stream?.use { it.write(zipData); it.flush() }
        viewModel.showMessage("Exported $pendingBatchZipFileName (${zipData.size} bytes)")
      } catch (e: Exception) {
        viewModel.showMessage("Batch ZIP export failed: ${e.message}", isError = true)
      }
    }
    pendingBatchZipBytes = null
  }

  fun launchCalibrationCsvExport(fileName: String, csvContent: String) {
    pendingCsvExportFileName = fileName
    pendingCsvExportContent = csvContent
    exportTableCsvLauncher.launch(fileName)
  }

  fun launchWindowsArtifactDownload(artifact: WindowsDownloadArtifact) {
    if (isDownloadingWindows) return
    isDownloadingWindows = true
    windowsDownloadFeedback = null
    windowsDownloadIsError = false
    scope.launch {
      val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching { WindowsDownloadManager.saveArtifactToDownloads(context, artifact) }
      }
      isDownloadingWindows = false
      result.onSuccess { saved ->
        lastWindowsDownload = saved
        windowsDownloadIsError = false
        val kbStr = String.format(java.util.Locale.US, "%.1f", artifact.bytes.size / 1024.0)
        windowsDownloadFeedback = "Saved ${artifact.fileName} ($kbStr KB) to ${saved.displayPath}."
        viewModel.showMessage("Downloaded ${artifact.fileName} to ${saved.displayPath}")
      }.onFailure { err ->
        windowsDownloadIsError = true
        windowsDownloadFeedback = "Download error: ${err.message ?: "Unable to write file"}. Use 'Choose Save Folder' below."
        viewModel.showMessage("Windows download failed: ${err.message}", isError = true)
      }
    }
  }

  fun launchWindowsSaveCopyAs(artifact: WindowsDownloadArtifact) {
    viewModel.pendingWindowsArtifact = artifact
    exportWindowsPackageLauncher.launch(artifact.fileName)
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
        DesktopShortcutAction.FindReplace -> viewModel.openFindReplaceBar(withReplace = true)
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
        DesktopShortcutAction.OpenSettings -> navigateToView(ExtendedMainView.SETTINGS)
        DesktopShortcutAction.ToggleTableGraph -> {
          viewModel.toggleTable2DGraph()
          if (activeView != ExtendedMainView.TABLES_HISTOGRAMS && activeView != ExtendedMainView.TUNERPRO_XDF) {
            navigateToView(ExtendedMainView.TABLES_HISTOGRAMS)
          }
        }
        DesktopShortcutAction.InterpolateSelection -> {
          val tableOffset = (uiState.selectedOffset / 64) * 64
          val targetSel = if (uiState.tableSelection.isMultiCell) {
            uiState.tableSelection
          } else {
            TableSelectionRange(0, 0, 7, 7)
          }
          viewModel.applyTableOperation(
            tableStartOffset = tableOffset,
            rows = 8,
            cols = 8,
            selection = targetSel,
            mode = InterpolationMode.BILINEAR_CORNERS
          )
        }
      }
    }
  }

  DisposableEffect(context) {
    val receiver = object : BroadcastReceiver() {
      override fun onReceive(ctx: Context?, intent: Intent?) {
        when (intent?.action) {
          UsbManager.ACTION_USB_DEVICE_ATTACHED,
          DeviceManager.ACTION_USB_PERMISSION -> {
            viewModel.findAndAutoConnectObdxProVt(context, triggerBtDiscoveryIfUnfound = false)
          }
          UsbManager.ACTION_USB_DEVICE_DETACHED -> {
            viewModel.refreshObdAdapters(context)
          }
        }
      }
    }
    val filter = IntentFilter().apply {
      addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
      addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
      addAction(DeviceManager.ACTION_USB_PERMISSION)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
    } else {
      context.registerReceiver(receiver, filter)
    }
    onDispose {
      runCatching { context.unregisterReceiver(receiver) }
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

            // Search & Index Hub
            IconButton(
              onClick = { showSearchAndIndexHubDialog = true },
              modifier = Modifier.testTag("button_search_hub")
            ) {
              Icon(Icons.Default.Search, contentDescription = "Search & Index Hub", tint = CyberCyan)
            }

            // Cloud Firestore Sync
            IconButton(
              onClick = { showCloudSyncDialog = true },
              modifier = Modifier.testTag("button_cloud_sync")
            ) {
              Icon(
                Icons.Default.CloudUpload,
                contentDescription = "Cloud Sync",
                tint = if (uiState.cloudUserEmail != null) NeonEmerald else CyberCyan
              )
            }

            // Universal Save As
            IconButton(
              onClick = { showUniversalSaveDialog = true },
              modifier = Modifier.testTag("button_universal_save")
            ) {
              Icon(Icons.Default.FileDownload, contentDescription = "Save in Any Format", tint = CyberCyan)
            }

            // Save Current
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

            // Preferences & Settings Screen
            IconButton(
              onClick = {
                if (activeView == ExtendedMainView.SETTINGS) {
                  activeView = previousNonSettingsView
                } else {
                  navigateToView(ExtendedMainView.SETTINGS)
                }
              },
              modifier = Modifier.testTag("button_settings")
            ) {
              Icon(
                Icons.Default.Settings,
                contentDescription = "Settings",
                tint = if (activeView == ExtendedMainView.SETTINGS) NeonAmber else CyberCyan
              )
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

          // Indexed Maps & Tables (Open in Window on Top)
          FilledTonalButton(
            onClick = { navigateToView(ExtendedMainView.MAPS_INDEX) },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (activeView == ExtendedMainView.MAPS_INDEX) CyberCyan else CyberCyan.copy(alpha = 0.22f)
            ),
            modifier = Modifier.height(30.dp).testTag("toolbar_maps_tables_index")
          ) {
            Icon(Icons.Default.FormatListNumbered, contentDescription = null, tint = if (activeView == ExtendedMainView.MAPS_INDEX) Color.Black else CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Maps & Tables (${indexedMapsAndTables.size})", fontSize = 11.sp, color = if (activeView == ExtendedMainView.MAPS_INDEX) Color.Black else CyberCyan, fontWeight = FontWeight.Bold)
          }

          // WinOLS ECU Calibration Suite
          FilledTonalButton(
            onClick = { navigateToView(ExtendedMainView.WINOLS_STUDIO) },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (activeView == ExtendedMainView.WINOLS_STUDIO) CyberCyan else CyberCyan.copy(alpha = 0.22f)
            ),
            modifier = Modifier.height(30.dp).testTag("toolbar_winols_suite")
          ) {
            Icon(Icons.Default.Timeline, contentDescription = null, tint = if (activeView == ExtendedMainView.WINOLS_STUDIO) Color.Black else CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("WinOLS Suite", fontSize = 11.sp, color = if (activeView == ExtendedMainView.WINOLS_STUDIO) Color.Black else CyberCyan, fontWeight = FontWeight.Bold)
          }

          // Dedicated ECM Read button
          Button(
            onClick = {
              initialEcmMode = EcmOperationMode.READ_ECM
              showDevicesDialog = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
            modifier = Modifier.height(30.dp).testTag("toolbar_ecm_read")
          ) {
            Icon(Icons.Default.FileDownload, contentDescription = "ECM Read", modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("ECM Read", fontSize = 11.sp, fontWeight = FontWeight.Black)
          }

          // Read & Write ECM I/O Center
          FilledTonalButton(
            onClick = { showReadWriteDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(alpha = 0.22f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_read_write")
          ) {
            Icon(Icons.Default.Memory, contentDescription = null, tint = NeonEmerald, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Read / Write ECM", fontSize = 11.sp, color = NeonEmerald, fontWeight = FontWeight.Bold)
          }

          // Dedicated OBDX Pro VT Diagnostics Workspace
          FilledTonalButton(
            onClick = { navigateToView(ExtendedMainView.OBD_DIAGNOSTICS) },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (activeView == ExtendedMainView.OBD_DIAGNOSTICS) NeonRose else if (uiState.obdxVerifiedConnected) NeonEmerald.copy(alpha = 0.24f) else CyberCyan.copy(alpha = 0.22f)
            ),
            modifier = Modifier.height(30.dp).testTag("toolbar_obdx_diagnostics")
          ) {
            val faultCnt = uiState.obdReadResult?.faults?.size ?: 0
            val activeAccent = when {
              activeView == ExtendedMainView.OBD_DIAGNOSTICS -> Color.White
              uiState.obdxVerifiedConnected -> NeonEmerald
              else -> CyberCyan
            }
            Icon(Icons.Default.Build, contentDescription = null, tint = activeAccent, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text(
              text = if (faultCnt > 0) "OBDX Diagnostics ($faultCnt)" else "OBDX Diagnostics",
              fontSize = 11.sp,
              color = activeAccent,
              fontWeight = FontWeight.Bold
            )
          }

          // TunerPro XDF Parameter Engine
          FilledTonalButton(
            onClick = { navigateToView(ExtendedMainView.TUNERPRO_XDF) },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (activeView == ExtendedMainView.TUNERPRO_XDF) NeonAmber else NeonAmber.copy(alpha = 0.2f)
            ),
            modifier = Modifier.height(30.dp).testTag("toolbar_tunerpro_xdf")
          ) {
            Icon(Icons.Default.Tune, contentDescription = null, tint = if (activeView == ExtendedMainView.TUNERPRO_XDF) Color.Black else NeonAmber, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("TunerPro XDF", fontSize = 11.sp, color = if (activeView == ExtendedMainView.TUNERPRO_XDF) Color.Black else NeonAmber, fontWeight = FontWeight.Bold)
          }

          // Universal Save in Any Format
          FilledTonalButton(
            onClick = { showUniversalSaveDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_save_any_format")
          ) {
            Icon(Icons.Default.Save, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Save As Any Format", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
          }

          // Cloud Sync Button
          FilledTonalButton(
            onClick = { showCloudSyncDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (uiState.cloudUserEmail != null) NeonEmerald.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.height(30.dp).testTag("toolbar_cloud_sync")
          ) {
            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = if (uiState.cloudUserEmail != null) NeonEmerald else CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text(if (uiState.cloudUserEmail != null) "Cloud: Synced" else "Cloud Sync", fontSize = 11.sp, color = if (uiState.cloudUserEmail != null) NeonEmerald else CyberCyan, fontWeight = FontWeight.Bold)
          }

          // Search & Index Hub
          FilledTonalButton(
            onClick = { showSearchAndIndexHubDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_search_index_hub")
          ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Search & Index", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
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

          // File Hashes & Integrity (MD5, SHA-256)
          FilledTonalButton(
            onClick = { showHashChecksumsDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_hashes")
          ) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = NeonEmerald, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("MD5 / SHA-256", fontSize = 11.sp, color = NeonEmerald, fontWeight = FontWeight.Bold)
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

          // ECM Hardware Devices (USB / Bluetooth)
          FilledTonalButton(
            onClick = {
              initialEcmMode = EcmOperationMode.READ_ECM
              showDevicesDialog = true
            },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_devices")
          ) {
            Icon(Icons.Default.Usb, contentDescription = null, tint = NeonEmerald, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("ECM Hardware", fontSize = 11.sp, color = NeonEmerald, fontWeight = FontWeight.Bold)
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
            onClick = { navigateToView(ExtendedMainView.HUMAN_INTERACTION) },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.25f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_human_studio")
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Human Studio", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
          }

          // Find & Replace (Docked Bar + Dialog)
          FilledTonalButton(
            onClick = {
              if (!uiState.searchState.isDockedBarOpen || !uiState.searchState.isInlineReplaceOpen) {
                viewModel.openFindReplaceBar(withReplace = true)
              } else {
                viewModel.setDockedSearchBarVisible(false)
              }
            },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (uiState.searchState.isDockedBarOpen) NeonAmber.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.height(30.dp).testTag("toolbar_search")
          ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = if (uiState.searchState.isDockedBarOpen) NeonAmber else CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Find & Replace", fontSize = 11.sp, fontWeight = if (uiState.searchState.isDockedBarOpen) FontWeight.Bold else FontWeight.Normal)
          }

          // Samples
          FilledTonalButton(
            onClick = { showSamplesDialog = true },
            modifier = Modifier.height(30.dp).testTag("toolbar_samples")
          ) {
            Icon(Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Samples", fontSize = 11.sp)
          }

          // Batch Processing & Macro Recorder
          FilledTonalButton(
            onClick = { showBatchMacroDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (uiState.isRecordingMacro) NeonRose.copy(alpha = 0.25f) else NeonPurple.copy(alpha = 0.2f)
            ),
            modifier = Modifier.height(30.dp).testTag("toolbar_batch_macro")
          ) {
            Icon(
              imageVector = if (uiState.isRecordingMacro) Icons.Default.FiberManualRecord else Icons.Default.AutoFixHigh,
              contentDescription = null,
              tint = if (uiState.isRecordingMacro) NeonRose else NeonPurple,
              modifier = Modifier.height(14.dp).padding(end = 4.dp)
            )
            Text(
              text = if (uiState.isRecordingMacro) "REC Macro (${uiState.recordedMacroSteps.size})" else "Batch & Macros",
              fontSize = 11.sp,
              color = if (uiState.isRecordingMacro) NeonRose else NeonPurple,
              fontWeight = FontWeight.Bold
            )
          }

          // Snapshot History
          FilledTonalButton(
            onClick = { showSnapshotHistoryDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberCyan.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_snapshots")
          ) {
            Icon(Icons.Default.History, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Snapshots (${uiState.calibrationSnapshots.size})", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
          }

          // Windows Program Download & PC Support
          FilledTonalButton(
            onClick = { showWindowsGuideDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(alpha = 0.22f)),
            modifier = Modifier.height(30.dp).testTag("toolbar_windows_desktop")
          ) {
            Icon(Icons.Default.DesktopWindows, contentDescription = null, tint = NeonEmerald, modifier = Modifier.height(14.dp).padding(end = 4.dp))
            Text("Windows Download", fontSize = 11.sp, color = NeonEmerald, fontWeight = FontWeight.Bold)
          }

          // Google Play Pro Upgrade ($10.00)
          val billingSt = uiState.playBillingState
          FilledTonalButton(
            onClick = { showProUpgradeDialog = true },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = if (billingSt.isProUnlocked) NeonEmerald.copy(alpha = 0.26f) else NeonAmber.copy(alpha = 0.25f)
            ),
            modifier = Modifier.height(30.dp).testTag("toolbar_pro_upgrade")
          ) {
            Icon(
              Icons.Default.WorkspacePremium,
              contentDescription = null,
              tint = if (billingSt.isProUnlocked) NeonEmerald else NeonAmber,
              modifier = Modifier.height(14.dp).padding(end = 4.dp)
            )
            Text(
              text = if (billingSt.isProUnlocked) "PRO ACTIVE" else "Pro (${billingSt.formattedPrice ?: PlayBillingManager.TARGET_DISPLAY_PRICE})",
              fontSize = 11.sp,
              color = if (billingSt.isProUnlocked) NeonEmerald else NeonAmber,
              fontWeight = FontWeight.Bold
            )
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
      val isUltraWideScreen = maxWidth >= 1200.dp

      Column(
        modifier = Modifier
          .fillMaxSize()
          .background(MaterialTheme.colorScheme.background)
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
            selected = activeView == ExtendedMainView.OVERVIEW_DASHBOARD,
            onClick = { navigateToView(ExtendedMainView.OVERVIEW_DASHBOARD) },
            label = { Text("Overview", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, tint = NeonEmerald, modifier = Modifier.height(14.dp)) },
            modifier = Modifier.testTag("tab_overview_dashboard")
          )
          FilterChip(
            selected = activeView == ExtendedMainView.MAPS_INDEX,
            onClick = { navigateToView(ExtendedMainView.MAPS_INDEX) },
            label = { Text("Maps & Tables (${indexedMapsAndTables.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Default.FormatListNumbered, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp)) },
            modifier = Modifier.testTag("tab_maps_tables_index")
          )
          FilterChip(
            selected = activeView == ExtendedMainView.WINOLS_STUDIO,
            onClick = { navigateToView(ExtendedMainView.WINOLS_STUDIO) },
            label = { Text("WinOLS Studio (2D Curve & Maps)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Default.Timeline, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp)) },
            modifier = Modifier.testTag("tab_winols_studio")
          )
          FilterChip(
            selected = activeView == ExtendedMainView.OBD_DIAGNOSTICS,
            onClick = { navigateToView(ExtendedMainView.OBD_DIAGNOSTICS) },
            label = {
              val cnt = uiState.obdReadResult?.faults?.size
              val text = if (cnt != null && cnt > 0) "OBDX Diagnostics ($cnt)" else "OBDX Diagnostics"
              Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            },
            leadingIcon = {
              val hasFaults = (uiState.obdReadResult?.faults?.isNotEmpty() == true)
              Icon(
                Icons.Default.Build,
                contentDescription = null,
                tint = if (hasFaults) NeonRose else if (uiState.obdxVerifiedConnected) NeonEmerald else CyberCyan,
                modifier = Modifier.height(14.dp)
              )
            },
            modifier = Modifier.testTag("tab_obd_diagnostics")
          )
          FilterChip(
            selected = activeView == ExtendedMainView.TUNERPRO_XDF,
            onClick = { navigateToView(ExtendedMainView.TUNERPRO_XDF) },
            label = { Text("TunerPro XDF (Scalars & Switches)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, tint = NeonAmber, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.SIDE_BY_SIDE,
            onClick = { navigateToView(ExtendedMainView.SIDE_BY_SIDE) },
            label = { Text("Hex & String Viewer", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Default.ViewStream, contentDescription = null, modifier = Modifier.height(14.dp)) },
            modifier = Modifier.testTag("tab_hex_string_viewer")
          )
          FilterChip(
            selected = activeView == ExtendedMainView.HUMAN_INTERACTION,
            onClick = { navigateToView(ExtendedMainView.HUMAN_INTERACTION) },
            label = { Text("Human Studio (Easy Mode)", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.MAP_3D,
            onClick = { navigateToView(ExtendedMainView.MAP_3D) },
            label = { Text("3D Mapping & Sculptor", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.TABLES_HISTOGRAMS,
            onClick = { navigateToView(ExtendedMainView.TABLES_HISTOGRAMS) },
            label = { Text("2D Calibration Tables", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.DEPENDENCY_GRAPH,
            onClick = { navigateToView(ExtendedMainView.DEPENDENCY_GRAPH) },
            label = { Text("Dependency Flowchart", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Default.AccountTree, contentDescription = null, tint = NeonPurple, modifier = Modifier.height(14.dp)) },
            modifier = Modifier.testTag("tab_dependency_flowchart")
          )
          FilterChip(
            selected = activeView == ExtendedMainView.LAYOUT_DIAGRAM,
            onClick = { navigateToView(ExtendedMainView.LAYOUT_DIAGRAM) },
            label = { Text("File Structure Diagram", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.EFILIVE_NAVIGATOR,
            onClick = { navigateToView(ExtendedMainView.EFILIVE_NAVIGATOR) },
            label = { Text("EFILive & HPT Tree", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.ANALYZER,
            onClick = { navigateToView(ExtendedMainView.ANALYZER) },
            label = { Text("Integrity & Checksums", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.height(14.dp)) }
          )
          FilterChip(
            selected = activeView == ExtendedMainView.SETTINGS,
            onClick = { navigateToView(ExtendedMainView.SETTINGS) },
            label = { Text("Settings", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null, tint = if (activeView == ExtendedMainView.SETTINGS) NeonAmber else CyberCyan, modifier = Modifier.height(14.dp)) },
            modifier = Modifier.testTag("tab_settings")
          )

          Spacer(modifier = Modifier.weight(1f))

          // Bytes per row toggle (8 vs 16)
          TextButton(
            onClick = {
              viewModel.setBytesPerRow(if (uiState.bytesPerRow == 8) 16 else 8)
            }
          ) {
            Text("${uiState.bytesPerRow} B/Row • ${uiState.settings.byteFormat.shortTag}", fontSize = 10.sp, color = CyberCyan)
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // MAIN CONTENT AREA
        when (activeView) {
          ExtendedMainView.OVERVIEW_DASHBOARD -> {
            OverviewDashboardView(
              fileName = uiState.document.fileName,
              data = uiState.document.data,
              baselineData = uiState.originalBaselineData,
              ecuFamily = uiState.detectedEcuFamily,
              checksumReport = uiState.checksumReport,
              indexedParameters = uiState.indexedParameters,
              potentialMapsCount = uiState.winOlsPotentialMaps.size,
              snapshots = uiState.calibrationSnapshots,
              onRepairChecksums = { viewModel.repairAllCurrentChecksums() },
              onOpenBatchMacro = { showBatchMacroDialog = true },
              onOpenAllParamsIndex = { showSearchAndIndexHubDialog = true },
              onOpenDependencyGraph = { navigateToView(ExtendedMainView.DEPENDENCY_GRAPH) },
              onOpen3DSurface = {
                preferred3DMode = Map3DMode.TABLE_SURFACE
                navigateToView(ExtendedMainView.MAP_3D)
              },
              onOpenSnapshots = { showSnapshotHistoryDialog = true },
              onOpenDevices = { showDevicesDialog = true },
              onOpenWindowsDesktop = { showWindowsGuideDialog = true },
              onJumpToSectorOffset = { off ->
                viewModel.selectOffset(off)
                navigateToView(ExtendedMainView.SIDE_BY_SIDE)
              },
              modifier = Modifier.fillMaxSize()
            )
          }

          ExtendedMainView.MAPS_INDEX -> {
            MapsAndTablesIndexView(
              fileName = uiState.document.fileName,
              entries = indexedMapsAndTables,
              openWindows = openMapTableWindows,
              activeWindowId = if (showMapTableWindow) activeWindowEntryId else null,
              isScanningPotentialMaps = uiState.isScanningPotentialMaps,
              onScanPotentialMaps = { viewModel.scanWinOlsPotentialMaps() },
              onOpenInWindow = { entry -> openEntryInWindow(entry) },
              onCloseOpenWindow = { id -> closeMapWindowTab(id) },
              modifier = Modifier.fillMaxSize()
            )
          }

          ExtendedMainView.DEPENDENCY_GRAPH -> {
            DependencyFlowchartView(
              data = uiState.document.data,
              onJumpToOffset = { off ->
                viewModel.selectOffset(off)
                navigateToView(ExtendedMainView.SIDE_BY_SIDE)
              },
              onApplyDelta = { off, newByte, desc ->
                viewModel.updateByte(off, newByte)
                viewModel.showMessage(desc)
              },
              modifier = Modifier.fillMaxSize()
            )
          }

          ExtendedMainView.SIDE_BY_SIDE -> {
            val onSelectSpanLen: (Int) -> Unit = { spanLen ->
              val anchor = uiState.highlightedRange?.first ?: uiState.selectedOffset
              rangeAnchorOffset = anchor
              isRangePickMode = false
              viewModel.selectByteRange(anchor, spanLen)
            }
            val onTogglePickEnd: (Boolean) -> Unit = { enabled ->
              if (enabled) {
                rangeAnchorOffset = uiState.highlightedRange?.first ?: uiState.selectedOffset
              }
              isRangePickMode = enabled
            }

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
                      onClose = { viewModel.setDockedSearchBarVisible(false) },
                      onToggleInlineReplace = { viewModel.toggleInlineReplaceBar() },
                      onReplace = { s, r, mode, repHex, all -> viewModel.replace(s, r, mode, repHex, all) }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                  }

                  HexPaginationBar(
                    currentPage = uiState.currentPage,
                    pageSize = uiState.pageSize,
                    totalBytes = uiState.document.data.size,
                    addressFormat = uiState.settings.addressFormat,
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
                    displayDensity = uiState.settings.displayDensity,
                    byteFormat = uiState.settings.byteFormat,
                    addressFormat = uiState.settings.addressFormat,
                    showAsciiColumn = uiState.settings.showAsciiColumn,
                    hoverHighlightEnabled = uiState.settings.desktopHoverHighlightEnabled,
                    onByteClick = handleHexByteClick,
                    onByteDoubleTap = { offset ->
                      viewModel.selectOffset(offset)
                      showByteInspectorSheet = true
                    },
                    modifier = Modifier.weight(1f)
                  )
                }

                if (isUltraWideScreen) {
                  ByteRangeTranslatorSidePanel(
                    data = uiState.document.data,
                    selectedOffset = uiState.selectedOffset,
                    highlightedRange = uiState.highlightedRange,
                    defaultEndianness = uiState.settings.defaultEndianness,
                    isRangePickMode = isRangePickMode,
                    onToggleRangePickMode = onTogglePickEnd,
                    onSelectRangeLength = onSelectSpanLen,
                    onCopyValue = { value, label -> copyToClipboard(value, label) },
                    modifier = Modifier.weight(0.78f).fillMaxHeight()
                  )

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
                    modifier = Modifier.weight(0.85f),
                    onJumpToRange = { off, len -> viewModel.selectByteRange(off, len) }
                  )
                } else {
                  Column(
                    modifier = Modifier.weight(0.92f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      FilterChip(
                        selected = wideSidePanelTab == 0,
                        onClick = { wideSidePanelTab = 0 },
                        leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.height(14.dp)) },
                        label = { Text("Data Translator", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f).testTag("wide_side_tab_translator")
                      )
                      FilterChip(
                        selected = wideSidePanelTab == 1,
                        onClick = { wideSidePanelTab = 1 },
                        leadingIcon = { Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.height(14.dp)) },
                        label = { Text("Structs & Strings", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f).testTag("wide_side_tab_structs")
                      )
                    }
                    if (wideSidePanelTab == 0) {
                      ByteRangeTranslatorSidePanel(
                        data = uiState.document.data,
                        selectedOffset = uiState.selectedOffset,
                        highlightedRange = uiState.highlightedRange,
                        defaultEndianness = uiState.settings.defaultEndianness,
                        isRangePickMode = isRangePickMode,
                        onToggleRangePickMode = onTogglePickEnd,
                        onSelectRangeLength = onSelectSpanLen,
                        onCopyValue = { value, label -> copyToClipboard(value, label) },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                      )
                    } else {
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
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        onJumpToRange = { off, len -> viewModel.selectByteRange(off, len) }
                      )
                    }
                  }
                }
              }
            } else {
              Box(modifier = Modifier.fillMaxSize()) {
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
                      onClose = { viewModel.setDockedSearchBarVisible(false) },
                      onToggleInlineReplace = { viewModel.toggleInlineReplaceBar() },
                      onReplace = { s, r, mode, repHex, all -> viewModel.replace(s, r, mode, repHex, all) }
                    )
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    FilledTonalButton(
                      onClick = { showTranslatorSidePanelOnCompact = !showTranslatorSidePanelOnCompact },
                      colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (showTranslatorSidePanelOnCompact) CyberCyan.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant
                      ),
                      modifier = Modifier.testTag("toggle_translator_side_panel")
                    ) {
                      Icon(Icons.Default.Translate, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(15.dp).padding(end = 4.dp))
                      Text(
                        text = if (showTranslatorSidePanelOnCompact) "Hide Range Translator" else "Range Translator Side Panel",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyberCyan
                      )
                    }
                    FilterChip(
                      selected = isRangePickMode,
                      onClick = { onTogglePickEnd(!isRangePickMode) },
                      label = { Text(if (isRangePickMode) "Tap End Byte..." else "Pick End Byte", fontSize = 10.sp) },
                      modifier = Modifier.testTag("compact_pick_end_button")
                    )
                  }

                  HexPaginationBar(
                    currentPage = uiState.currentPage,
                    pageSize = uiState.pageSize,
                    totalBytes = uiState.document.data.size,
                    addressFormat = uiState.settings.addressFormat,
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
                    displayDensity = uiState.settings.displayDensity,
                    byteFormat = uiState.settings.byteFormat,
                    addressFormat = uiState.settings.addressFormat,
                    showAsciiColumn = uiState.settings.showAsciiColumn,
                    hoverHighlightEnabled = uiState.settings.desktopHoverHighlightEnabled,
                    onByteClick = handleHexByteClick,
                    onByteDoubleTap = { offset ->
                      viewModel.selectOffset(offset)
                      showByteInspectorSheet = true
                    }
                  )

                  uiState.inspection?.let { ins ->
                    SelectedByteQuickBar(
                      inspection = ins,
                      addressFormat = uiState.settings.addressFormat,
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
                    onAddCustomTemplate = { n, d, fl -> viewModel.addCustomTemplate(n, d, fl) },
                    onJumpToRange = { off, len -> viewModel.selectByteRange(off, len) }
                  )
                }

                if (showTranslatorSidePanelOnCompact) {
                  BackHandler { showTranslatorSidePanelOnCompact = false }
                  Box(
                    modifier = Modifier
                      .fillMaxSize()
                      .background(Color.Black.copy(alpha = 0.35f))
                      .clickable { showTranslatorSidePanelOnCompact = false }
                  )
                }

                androidx.compose.animation.AnimatedVisibility(
                  visible = showTranslatorSidePanelOnCompact,
                  enter = slideInHorizontally(initialOffsetX = { it }),
                  exit = slideOutHorizontally(targetOffsetX = { it }),
                  modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                  ByteRangeTranslatorSidePanel(
                    data = uiState.document.data,
                    selectedOffset = uiState.selectedOffset,
                    highlightedRange = uiState.highlightedRange,
                    defaultEndianness = uiState.settings.defaultEndianness,
                    isRangePickMode = isRangePickMode,
                    onToggleRangePickMode = onTogglePickEnd,
                    onSelectRangeLength = onSelectSpanLen,
                    onCopyValue = { value, label -> copyToClipboard(value, label) },
                    onClosePanel = { showTranslatorSidePanelOnCompact = false },
                    modifier = Modifier
                      .widthIn(min = 260.dp, max = 330.dp)
                      .fillMaxHeight()
                      .padding(vertical = 2.dp)
                  )
                }
              }
            }
          }

          ExtendedMainView.WINOLS_STUDIO -> {
            WinOlsStudioView(
              data = uiState.document.data,
              baselineData = uiState.originalBaselineData,
              selectedOffset = uiState.selectedOffset,
              detectedEcuFamily = uiState.detectedEcuFamily,
              wordFormat = uiState.winOlsWordFormat,
              diffMode = uiState.winOlsDiffMode,
              columnsPerRow = uiState.winOlsColumnsPerRow,
              potentialMaps = uiState.winOlsPotentialMaps,
              projectMaps = uiState.winOlsProjectMaps,
              selectedMapId = uiState.selectedWinOlsMapId,
              isScanningPotentialMaps = uiState.isScanningPotentialMaps,
              ecuChecksums = uiState.winOlsEcuChecksums,
              onSelectOffset = { viewModel.selectOffset(it) },
              onSelectWordFormat = { viewModel.setWinOlsWordFormat(it) },
              onSelectDiffMode = { viewModel.setWinOlsDiffMode(it) },
              onAdjustColumns = { viewModel.adjustWinOlsColumnsPerRow(it) },
              onScanPotentialMaps = { viewModel.scanWinOlsPotentialMaps() },
              onPromotePotentialMap = { viewModel.promotePotentialMap(it) },
              onSelectMap = { viewModel.selectWinOlsMap(it) },
              onUpdateWordAtOffset = { off, v -> viewModel.updateWinOlsWordAtOffset(off, v) },
              onRevertOffsetToOriginal = { off -> viewModel.revertWinOlsOffsetToOriginal(off) },
              onJumpNextDiff = { viewModel.jumpToNextWinOlsDiff() },
              onJumpPrevDiff = { viewModel.jumpToPrevWinOlsDiff() },
              onImportMapPack = { importMapPackLauncher.launch(arrayOf("*/*")) },
              onExportMapPack = {
                val (fileName, csv) = viewModel.exportWinOlsMapPackCsv()
                launchCalibrationCsvExport(fileName, csv)
              },
              onOpenChecksumSuite = { showEcuChecksumSuiteDialog = true },
              onOpenMapIn3D = { map ->
                viewModel.syncActiveWinOlsMapToXdfProfile(map)
                preferred3DMode = Map3DMode.TABLE_SURFACE
                navigateToView(ExtendedMainView.MAP_3D)
              },
              onOpenMapWindow = { map ->
                val matched = indexedMapsAndTables.firstOrNull { it.winOlsMapId == map.id }
                  ?: IndexedMapTableEntry(
                    index = indexedMapsAndTables.size + 1,
                    id = "winols_win_${map.id}",
                    title = map.name,
                    category = map.folder.ifBlank { "WinOLS Maps" },
                    sourceKind = if (map.isPotentialMap) MapTableSourceKind.WINOLS_POTENTIAL else MapTableSourceKind.WINOLS_PROJECT,
                    address = map.address,
                    rows = map.rows.coerceAtLeast(1),
                    cols = map.cols.coerceAtLeast(1),
                    cellSizeBytes = map.wordFormat.byteSize.coerceIn(1, 2),
                    byteLength = map.totalByteLength.coerceAtLeast(1),
                    wordFormatLabel = map.wordFormat.shortLabel,
                    units = map.units,
                    livePreview = "${map.rows}×${map.cols}",
                    confidencePercent = map.confidencePercent,
                    isModified = map.isModifiedFromBaseline,
                    description = map.description,
                    winOlsMapId = map.id,
                    xdfTableSpec = map.toXdfTable(),
                  )
                openEntryInWindow(matched)
              },
              modifier = Modifier.fillMaxSize()
            )
          }

          ExtendedMainView.OBD_DIAGNOSTICS -> {
            ObdDiagnosticsView(
              adapters = uiState.obdAdapters,
              selectedAdapterId = uiState.selectedObdAdapterId,
              isScanningObd = uiState.isScanningObd,
              isDiscoveringBt = uiState.isDiscoveringObdBt,
              isAutoConnectingObdx = uiState.isAutoConnectingObdx,
              obdxVerifiedConnected = uiState.obdxVerifiedConnected,
              obdxAutoConnectBanner = uiState.obdxAutoConnectBanner,
              scanStageLabel = uiState.obdScanStageLabel,
              readResult = uiState.obdReadResult,
              clearResult = uiState.obdClearResult,
              onSelectAdapter = { viewModel.selectObdAdapter(it) },
              onAutoConnectObdx = { viewModel.findAndAutoConnectObdxProVt(context) },
              onRefreshAdapters = { viewModel.refreshObdAdapters(context) },
              onScanNearbyBluetooth = { viewModel.startObdBluetoothDiscovery(context) },
              onReadAllFaults = { viewModel.scanObdxDiagnostics(context) },
              onClearAllFaults = { viewModel.clearAllObdFaults(context) },
              onCopyReport = { copyToClipboard(viewModel.buildObdReportText(), "OBD Diagnostic Report") },
              onReadEcm = {
                initialEcmMode = EcmOperationMode.READ_ECM
                showDevicesDialog = true
              },
              onWriteEcm = {
                initialEcmMode = EcmOperationMode.WRITE_ECM
                showDevicesDialog = true
              },
              isRunningGmClass2 = uiState.isRunningGmClass2,
              gmClass2ProgressText = uiState.gmClass2ProgressText,
              gmClass2LogLines = uiState.gmClass2LogLines,
              onRunGmClass2Sequence = { label, commands ->
                viewModel.runObdCommandSequence(label, commands, context)
              },
              onStopGmClass2Sequence = { viewModel.stopObdCommandSequence() },
              onCopyGmClass2Log = {
                copyToClipboard(uiState.gmClass2LogLines.joinToString("\n"), "GM Class 2 TX/RX Log")
              },
              modifier = Modifier.fillMaxSize()
            )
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
            val tableStart = (uiState.selectedOffset / 64) * 64
            Column(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Binary3DView(
                data = uiState.document.data,
                selectedOffset = uiState.selectedOffset,
                tableStartOffset = tableStart,
                tableRows = 8,
                tableCols = 8,
                tableSelection = uiState.tableSelection,
                xdfProfile = uiState.activeXdfProfile,
                selectedXdfTableId = uiState.selectedXdfTableId,
                preferredMode = preferred3DMode,
                decimalPrecision = uiState.settings.xdfDecimalPrecision,
                onSelectXdfTable = { viewModel.selectXdfTable(it) },
                onSelectTableCell = { r, c ->
                  viewModel.setTableSelection(TableSelectionRange(r, c, r, c))
                },
                onApplyTableOp = { sel, mode ->
                  viewModel.applyTableOperation(
                    tableStartOffset = tableStart,
                    rows = 8,
                    cols = 8,
                    selection = sel,
                    mode = mode
                  )
                },
                onUpdateXdfCell = { tbl, r, c, v ->
                  viewModel.updateXdfTableCell(tbl, r, c, v)
                },
                onApplyXdfTableOp = { tbl, sel, mode, op ->
                  viewModel.applyXdfTableOperation(tbl, sel, mode, op)
                },
                onSelectOffset = { off -> viewModel.selectOffset(off) },
                onUpdateByte = { off, b -> viewModel.updateByte(off, b) },
                onFillRange = { s, e, b -> viewModel.fillRange(s, e, b) },
                onApplyCustomTableOp = { sel, mode, corners, axisWeight, rAxis, cAxis ->
                  viewModel.applyCustomInterpolation(
                    tableStartOffset = tableStart,
                    rows = 8,
                    cols = 8,
                    selection = sel,
                    mode = mode,
                    customCorners = corners,
                    useAxisWeighting = axisWeight,
                    rowAxisValues = rAxis,
                    colAxisValues = cAxis,
                  )
                },
                onApplyCustomXdfOp = { tbl, sel, mode, corners, axisWeight ->
                  viewModel.applyXdfCustomInterpolation(tbl, sel, mode, corners, axisWeight)
                },
                onExportTableCsv = { fileName, csv -> launchCalibrationCsvExport(fileName, csv) }
              )
            }
          }

          ExtendedMainView.TABLES_HISTOGRAMS -> {
            val tableStart = (uiState.selectedOffset / 64) * 64
            Column(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              CalibrationTableEditor(
                data = uiState.document.data,
                tableStartOffset = tableStart,
                rows = 8,
                cols = 8,
                title = "B5913 Base Ignition Advance Table",
                unitLabel = "° Spark",
                baselineData = uiState.originalBaselineData,
                unitMode = uiState.tableUnitMode,
                savedPresets = uiState.savedCalibrationPresets,
                selection = uiState.tableSelection,
                isGraphVisible = uiState.isTable2DGraphVisible,
                sliceAxis = uiState.graphSliceAxis,
                byteFormat = uiState.settings.byteFormat,
                hoverHighlightEnabled = uiState.settings.desktopHoverHighlightEnabled,
                onUnitModeChange = { viewModel.setTableUnitMode(it) },
                onApplyPreset = { viewModel.applyCalibrationPreset(it) },
                onSavePreset = { name, r, c, mode -> viewModel.saveCalibrationPreset(name, r, c, mode) },
                onSelectionChange = { viewModel.setTableSelection(it) },
                onToggleGraph = { viewModel.toggleTable2DGraph() },
                onSliceAxisChange = { viewModel.setGraphSliceAxis(it) },
                onApplyTableOp = { sel, mode, operand ->
                  viewModel.applyTableOperation(
                    tableStartOffset = tableStart,
                    rows = 8,
                    cols = 8,
                    selection = sel,
                    mode = mode,
                    operand = operand
                  )
                },
                onApplyCustomInterpolation = { sel, mode, corners, axisWeight, rAxis, cAxis ->
                  viewModel.applyCustomInterpolation(
                    tableStartOffset = tableStart,
                    rows = 8,
                    cols = 8,
                    selection = sel,
                    mode = mode,
                    customCorners = corners,
                    useAxisWeighting = axisWeight,
                    rowAxisValues = rAxis,
                    colAxisValues = cAxis,
                  )
                },
                onOpen3DView = {
                  viewModel.selectXdfTable(null)
                  preferred3DMode = Map3DMode.TABLE_SURFACE
                  navigateToView(ExtendedMainView.MAP_3D)
                },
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

          ExtendedMainView.TUNERPRO_XDF -> {
            TunerProXdfView(
              activeProfile = uiState.activeXdfProfile,
              availableProfiles = uiState.availableXdfProfiles,
              onSelectProfile = { p -> viewModel.selectXdfProfile(p) },
              onImportXdfXml = { xml -> viewModel.importXdfXml(xml) },
              onUpdateScalar = { sc, v -> viewModel.updateXdfScalar(sc, v) },
              onToggleFlag = { fl, en -> viewModel.toggleXdfFlag(fl, en) },
              onUpdateTableCell = { tb, r, c, v -> viewModel.updateXdfTableCell(tb, r, c, v) },
              onJumpToOffset = { off ->
                viewModel.selectOffset(off)
                activeView = ExtendedMainView.SIDE_BY_SIDE
              },
              onOpenSaveDialog = { showUniversalSaveDialog = true },
              data = uiState.document.data,
              baselineData = uiState.originalBaselineData,
              decimalPrecision = uiState.settings.xdfDecimalPrecision,
              selection = uiState.tableSelection,
              sliceAxis = uiState.graphSliceAxis,
              hoverHighlightEnabled = uiState.settings.desktopHoverHighlightEnabled,
              onSelectionChange = { viewModel.setTableSelection(it) },
              onSliceAxisChange = { viewModel.setGraphSliceAxis(it) },
              onApplyXdfTableOperation = { table, sel, mode, operand ->
                viewModel.applyXdfTableOperation(table, sel, mode, operand)
              },
              onApplyCustomXdfInterpolation = { table, sel, mode, corners, axisWeight ->
                viewModel.applyXdfCustomInterpolation(table, sel, mode, corners, axisWeight)
              },
              onOpen3DSurface = { table ->
                viewModel.selectXdfTable(table.id)
                preferred3DMode = Map3DMode.TABLE_SURFACE
                navigateToView(ExtendedMainView.MAP_3D)
              },
              onExportTableCsv = { fileName, csv -> launchCalibrationCsvExport(fileName, csv) },
              onOpenTableWindow = { table ->
                val prof = uiState.activeXdfProfile
                val matched = indexedMapsAndTables.firstOrNull {
                  it.xdfTableId == table.id && (prof == null || it.xdfProfileId == prof.id)
                } ?: IndexedMapTableEntry(
                  index = indexedMapsAndTables.size + 1,
                  id = "xdf_win_${prof?.id ?: "active"}_${table.id}",
                  title = table.title,
                  category = table.category.ifBlank { "XDF Tables" },
                  sourceKind = MapTableSourceKind.XDF_TABLE,
                  address = (table.address + (prof?.baseOffset ?: 0)).coerceAtLeast(0),
                  rows = table.rows.coerceAtLeast(1),
                  cols = table.cols.coerceAtLeast(1),
                  cellSizeBytes = table.cellSizeBytes.coerceIn(1, 2),
                  byteLength = (table.rows * table.cols * table.cellSizeBytes).coerceAtLeast(1),
                  wordFormatLabel = "${table.cellSizeBytes * 8}b",
                  units = table.units,
                  livePreview = "${table.rows}×${table.cols}",
                  description = table.description,
                  xdfProfileId = prof?.id,
                  xdfTableId = table.id,
                  xdfTableSpec = table,
                )
                openEntryInWindow(matched)
              },
              modifier = Modifier.fillMaxSize()
            )
          }

          ExtendedMainView.ANALYZER -> {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
            ) {
              AnalyzerView(
                stats = uiState.stats,
                fileName = uiState.document.fileName,
                baselineMd5Hex = uiState.baselineMd5Hex,
                baselineSha256Hex = uiState.baselineSha256Hex,
                onSnapshotBaseline = { viewModel.snapshotBaselineHashes() },
                onCopyHash = { copyToClipboard(it) }
              )
            }
          }

          ExtendedMainView.SETTINGS -> {
            SettingsScreen(
              settings = uiState.settings,
              cloudUserEmail = uiState.cloudUserEmail,
              isCloudSyncing = uiState.isCloudSyncing,
              onSetDisplayDensity = { viewModel.setDisplayDensity(it) },
              onSetBytesPerRow = { viewModel.setBytesPerRow(it) },
              onSetShowAsciiColumn = { viewModel.setShowAsciiColumn(it) },
              onSetByteFormat = { viewModel.setByteFormat(it) },
              onSetAddressFormat = { viewModel.setAddressFormat(it) },
              onSetDefaultEndianness = { viewModel.setDefaultEndianness(it) },
              onSetCloudSyncEnabled = { viewModel.setCloudSyncEnabled(it) },
              onSetAutoSyncOnSave = { viewModel.setAutoSyncOnSave(it) },
              onSetSyncBookmarksToCloud = { viewModel.setSyncBookmarksToCloud(it) },
              onSetSyncXdfProfilesToCloud = { viewModel.setSyncXdfProfilesToCloud(it) },
              onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
              onSignOutCloud = { viewModel.signOutCloud(context) },
              onSyncNow = { viewModel.syncActiveBinaryToCloud(context, "Manual sync from Settings") },
              onResetDefaults = { viewModel.resetSettingsToDefaults() },
              onNavigateBack = { activeView = previousNonSettingsView },
              onSetXdfDecimalPrecision = { viewModel.setXdfDecimalPrecision(it) },
              onSetAutoDetectXdfOnLoad = { viewModel.setAutoDetectXdfOnLoad(it) },
              onSetObdxVpw4xEnabled = { viewModel.setObdxVpw4xEnabled(it) },
              onSetObdxMaxBlockBytes = { viewModel.setObdxMaxBlockBytes(it) },
              onSetConfirmBeforeFlashWrite = { viewModel.setConfirmBeforeFlashWrite(it) },
              onSetDesktopHoverHighlightEnabled = { viewModel.setDesktopHoverHighlightEnabled(it) },
              onSetDarkThemeEnabled = { viewModel.setDarkThemeEnabled(it) },
              playBillingState = uiState.playBillingState,
              onOpenProUpgrade = { showProUpgradeDialog = true },
              onRestoreProPurchase = { viewModel.restorePlayPurchases(context) },
              proMemberRecord = uiState.proMemberRecord,
              onSetPrivacyPolicyUrl = { url -> viewModel.setPrivacyPolicyUrl(url) },
              onOpenPrivacyPolicy = { showPrivacyPolicyDialog = true },
              onOpenPrivacyUrlInBrowser = { rawUrl ->
                val validUrl = PrivacyPolicyCatalog.sanitizeHttpUrl(rawUrl)
                if (validUrl == null) {
                  viewModel.showMessage("Invalid Privacy Policy URL.", isError = true)
                } else {
                  runCatching {
                    val intent = android.content.Intent(
                      android.content.Intent.ACTION_VIEW,
                      android.net.Uri.parse(validUrl),
                    )
                    context.startActivity(intent)
                  }.onFailure {
                    viewModel.showMessage("No browser found; copied Privacy Policy URL instead.")
                    copyToClipboard(validUrl)
                  }
                }
              },
              onCopyPrivacyUrl = { url -> copyToClipboard(url) },
              modifier = Modifier.fillMaxSize()
            )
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
        defaultEndianness = uiState.settings.defaultEndianness,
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
      fileName = uiState.document.fileName,
      totalBytes = uiState.document.data.size,
      onSearch = { q, mode -> viewModel.search(q, mode) },
      onNextMatch = { viewModel.nextMatch() },
      onPrevMatch = { viewModel.prevMatch() },
      onSelectMatch = { idx -> viewModel.selectMatchIndex(idx) },
      onReplace = { s, r, mode, repHex, all -> viewModel.replace(s, r, mode, repHex, all) },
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
      ecuFamily = uiState.detectedEcuFamily,
      obdxVpw4xEnabled = uiState.settings.obdxVpw4xEnabled,
      obdxMaxBlockBytes = uiState.settings.obdxMaxBlockBytes,
      confirmBeforeFlashWrite = uiState.settings.confirmBeforeFlashWrite,
      initialOperationMode = initialEcmMode,
      onAutoFixChecksums = { viewModel.repairAllCurrentChecksums() },
      onBinaryReadFromDevice = { bytes, name ->
        viewModel.loadHardwareReadResult(bytes, name)
      },
      onDismiss = { showDevicesDialog = false }
    )
  }

  if (showReadWriteDialog) {
    ReadWriteDialog(
      fileName = uiState.document.fileName,
      data = uiState.document.data,
      selectedOffset = uiState.selectedOffset,
      isModified = uiState.document.isModified,
      onWriteBytesAtOffset = { startOff, bytes, expand ->
        viewModel.writeBytesAtOffset(startOff, bytes, expand)
      },
      onInjectFileAtOffset = { targetOff ->
        pendingBlockInjectOffset = targetOff
        injectBlockLauncher.launch(arrayOf("*/*"))
      },
      onExportRangeToBin = { startOff, endOff, outName ->
        pendingBlockExportBytes = viewModel.extractRangeBytes(startOff, endOff)
        exportBlockBinLauncher.launch(outName)
      },
      onOpenFullFile = { openDocumentLauncher.launch(arrayOf("*/*")) },
      onSaveFullFile = {
        viewModel.saveCurrentFile(context) {
          createDocumentLauncher.launch(uiState.document.fileName)
        }
      },
      onOpenHardwareDevices = {
        initialEcmMode = EcmOperationMode.READ_ECM
        showDevicesDialog = true
      },
      onOpenEcmRead = {
        initialEcmMode = EcmOperationMode.READ_ECM
        showDevicesDialog = true
      },
      onOpenEcmWrite = {
        initialEcmMode = EcmOperationMode.WRITE_ECM
        showDevicesDialog = true
      },
      onJumpToOffset = { off -> viewModel.selectOffset(off) },
      onCopyText = { copyToClipboard(it, "Hex Block") },
      onDismiss = { showReadWriteDialog = false }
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

  if (showEcuChecksumSuiteDialog) {
    EcuChecksumSuiteDialog(
      selectedFamily = uiState.detectedEcuFamily,
      evaluations = uiState.winOlsEcuChecksums,
      onSelectFamily = { viewModel.setWinOlsEcuFamily(it) },
      onFixAll = { rules ->
        viewModel.applyWinOlsEcuChecksumFix(rules)
      },
      onFixSingle = { rule ->
        viewModel.applyWinOlsEcuChecksumFix(listOf(rule))
      },
      onJumpToOffset = { off ->
        viewModel.selectOffset(off)
        showEcuChecksumSuiteDialog = false
      },
      onDismiss = { showEcuChecksumSuiteDialog = false }
    )
  }

  if (showWindowsGuideDialog) {
    WindowsDesktopGuideDialog(
      activeFileName = uiState.document.fileName,
      isDownloadingWindows = isDownloadingWindows,
      lastDownloaded = lastWindowsDownload,
      feedbackMessage = windowsDownloadFeedback,
      feedbackIsError = windowsDownloadIsError,
      onDownloadWindowsZip = {
        val artifact = WindowsPackageExporter.buildWindowsProgramZip(
          activeFileName = uiState.document.fileName,
          activeBinaryData = uiState.document.data,
          maps = uiState.winOlsProjectMaps + uiState.winOlsPotentialMaps,
          stats = uiState.stats
        )
        launchWindowsArtifactDownload(artifact)
      },
      onDownloadWindowsInstallerBat = {
        val artifact = WindowsPackageExporter.buildSingleFileWindowsInstallerBat(
          activeFileName = uiState.document.fileName
        )
        launchWindowsArtifactDownload(artifact)
      },
      onDownloadStandalonePs1 = {
        val artifact = WindowsPackageExporter.buildStandalonePowerShellArtifact(
          activeFileName = uiState.document.fileName
        )
        launchWindowsArtifactDownload(artifact)
      },
      onSaveCopyToFolder = {
        val art = lastWindowsDownload?.artifact ?: WindowsPackageExporter.buildWindowsProgramZip(
          activeFileName = uiState.document.fileName,
          activeBinaryData = uiState.document.data,
          maps = uiState.winOlsProjectMaps + uiState.winOlsPotentialMaps,
          stats = uiState.stats
        )
        launchWindowsSaveCopyAs(art)
      },
      onShareDownloadedToPc = { saved ->
        if (!WindowsDownloadManager.shareDownloadedArtifact(context, saved)) {
          windowsDownloadIsError = true
          windowsDownloadFeedback = "No share handler found on this device for ${saved.artifact.fileName}."
          viewModel.showMessage("No share target available for ${saved.artifact.fileName}", isError = true)
        }
      },
      onOpenDownloaded = { saved ->
        if (!WindowsDownloadManager.openDownloadedArtifact(context, saved)) {
          windowsDownloadIsError = false
          windowsDownloadFeedback = "Saved at ${saved.displayPath}. Use a file manager or 'Share to PC' to transfer."
          viewModel.showMessage("Saved at ${saved.displayPath} (use a file manager or Share to PC)", isError = false)
        }
      },
      onOpenDownloadsFolder = {
        if (!WindowsDownloadManager.openDownloadsFolder(context)) {
          windowsDownloadIsError = false
          windowsDownloadFeedback = "Open your Files app -> Downloads/HexBin/ to find ${lastWindowsDownload?.artifact?.fileName ?: "the package"}."
        }
      },
      onCopyText = {
        copyToClipboard(it, "Windows Command")
        windowsDownloadIsError = false
        windowsDownloadFeedback = "Copied command to clipboard."
      },
      onDismiss = {
        windowsDownloadFeedback = null
        showWindowsGuideDialog = false
      }
    )
  }

  if (showProUpgradeDialog) {
    val hostActivity = remember(context) {
      var ctx: Context = context
      while (ctx is ContextWrapper) {
        if (ctx is Activity) break
        ctx = ctx.baseContext
      }
      ctx as? Activity
    }
    ProUpgradeDialog(
      billingState = uiState.playBillingState,
      onPurchasePro = {
        if (hostActivity != null) {
          viewModel.launchProUpgrade(hostActivity)
        } else {
          viewModel.showMessage("Unable to resolve host Activity for Google Play Billing.", isError = true)
        }
      },
      onRestorePurchase = { viewModel.restorePlayPurchases(context) },
      onRefreshCatalog = { viewModel.refreshPlayBilling(context) },
      onDismiss = { showProUpgradeDialog = false },
      cloudUserEmail = uiState.cloudUserEmail,
      proMemberRecord = uiState.proMemberRecord,
      proMemberRoster = uiState.proMemberRoster,
      isCurrentUserAdmin = uiState.isCurrentUserAdmin,
      isProMemberSyncing = uiState.isProMemberSyncing,
      onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
      onSignOut = { viewModel.signOutCloud(context) },
      onSyncProMember = { username -> viewModel.syncProMemberAccount(context, username) },
      onUpdateProUsername = { username -> viewModel.updateProMemberUsername(context, username) },
      onDeleteProMember = { viewModel.deleteProMemberAccount(context) },
      onOpenPrivacyPolicy = { showPrivacyPolicyDialog = true },
    )
  }

  if (showPrivacyPolicyDialog) {
    PrivacyPolicyDialog(
      privacyPolicyUrl = uiState.settings.privacyPolicyUrl,
      onOpenUrlInBrowser = { rawUrl ->
        val validUrl = PrivacyPolicyCatalog.sanitizeHttpUrl(rawUrl)
        if (validUrl == null) {
          viewModel.showMessage("Invalid Privacy Policy URL.", isError = true)
        } else {
          runCatching {
            val intent = android.content.Intent(
              android.content.Intent.ACTION_VIEW,
              android.net.Uri.parse(validUrl),
            )
            context.startActivity(intent)
          }.onFailure {
            viewModel.showMessage("No browser found; copied Privacy Policy URL instead.")
            copyToClipboard(validUrl)
          }
        }
      },
      onCopyUrl = { url -> copyToClipboard(url) },
      onDismiss = { showPrivacyPolicyDialog = false },
    )
  }

  if (showUniversalSaveDialog) {
    UniversalSaveDialog(
      currentFileName = uiState.document.fileName,
      currentData = uiState.document.data,
      activeProfile = uiState.activeXdfProfile,
      stats = uiState.stats,
      onTriggerSaveAsFilePicker = { suggestedName, format ->
        pendingExportFormat = format
        createDocumentLauncher.launch(suggestedName)
      },
      onCopyClipboard = { text -> copyToClipboard(text) },
      onShareFile = { shareBinaryFile() },
      onDismiss = { showUniversalSaveDialog = false }
    )
  }

  if (showCloudSyncDialog) {
    CloudSyncDialog(
      currentFileName = uiState.document.fileName,
      currentFileSize = uiState.document.data.size,
      stats = uiState.stats,
      activeProfile = uiState.activeXdfProfile,
      isSyncing = uiState.isCloudSyncing,
      cloudUserEmail = uiState.cloudUserEmail,
      onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
      onSyncActiveBinary = { notes -> viewModel.syncActiveBinaryToCloud(context, notes) },
      onSignOut = { viewModel.signOutCloud(context) },
      onDismiss = { showCloudSyncDialog = false },
      onOpenPrivacyPolicy = { showPrivacyPolicyDialog = true },
    )
  }

  if (showSearchAndIndexHubDialog) {
    SearchAndIndexHubDialog(
      currentOffset = uiState.selectedOffset,
      totalBytes = uiState.document.data.size,
      searchState = uiState.searchState,
      activeStructure = uiState.activeStructure,
      extractedStrings = uiState.extractedStrings,
      bookmarks = uiState.bookmarks,
      indexedParameters = uiState.indexedParameters,
      onSearch = { q, mode -> viewModel.search(q, mode) },
      onJumpToOffset = { off -> viewModel.selectOffset(off) },
      onAddBookmark = { off, label, note -> viewModel.addBookmark(off, label, note) },
      onRemoveBookmark = { off -> viewModel.removeBookmark(off) },
      onIndexAllParameters = { viewModel.indexAllSupportedParameters() },
      onJumpToIndexedParameter = { param ->
        val matchingWindow = indexedMapsAndTables.firstOrNull { entry ->
          (param.winOlsMapId != null && entry.winOlsMapId == param.winOlsMapId) ||
            (param.xdfTableId != null && entry.xdfTableId == param.xdfTableId && entry.xdfProfileId == param.xdfProfileId)
        }
        when {
          matchingWindow != null -> {
            openEntryInWindow(matchingWindow)
          }
          param.winOlsMapId != null -> {
            viewModel.selectWinOlsMap(param.winOlsMapId)
            navigateToView(ExtendedMainView.WINOLS_STUDIO)
          }
          param.xdfProfileId != null -> {
            val targetProf = uiState.availableXdfProfiles.find { it.id == param.xdfProfileId }
            if (targetProf != null) viewModel.selectXdfProfile(targetProf)
            if (param.xdfTableId != null) viewModel.selectXdfTable(param.xdfTableId)
            viewModel.selectOffset(param.address)
            navigateToView(ExtendedMainView.TUNERPRO_XDF)
          }
          else -> {
            viewModel.selectOffset(param.address)
            navigateToView(ExtendedMainView.SIDE_BY_SIDE)
          }
        }
      },
      onOpenFindReplace = { showSearchDialog = true },
      onDismiss = { showSearchAndIndexHubDialog = false }
    )
  }

  val activeWindowEntry = activeWindowEntryId?.let { id ->
    indexedMapsAndTables.firstOrNull { it.id == id } ?: openMapTableWindows.firstOrNull { it.id == id }
  }
  if (showMapTableWindow && activeWindowEntry != null) {
    MapTableWindowDialog(
      activeEntry = activeWindowEntry,
      openWindows = openMapTableWindows,
      allIndexedEntries = indexedMapsAndTables,
      data = uiState.document.data,
      baselineData = uiState.originalBaselineData,
      activeXdfProfile = uiState.activeXdfProfile,
      availableXdfProfiles = uiState.availableXdfProfiles,
      decimalPrecision = uiState.settings.xdfDecimalPrecision,
      selection = uiState.tableSelection,
      sliceAxis = uiState.graphSliceAxis,
      hoverHighlightEnabled = uiState.settings.desktopHoverHighlightEnabled,
      onSelectWindowTab = { next -> openEntryInWindow(next) },
      onCloseWindowTab = { id -> closeMapWindowTab(id) },
      onSelectionChange = { viewModel.setTableSelection(it) },
      onSliceAxisChange = { viewModel.setGraphSliceAxis(it) },
      onUpdateTableCell = { prof, tbl, r, c, v -> viewModel.updateProfileTableCell(prof, tbl, r, c, v) },
      onApplyTableOp = { prof, tbl, sel, mode, op -> viewModel.applyProfileTableOperation(prof, tbl, sel, mode, op) },
      onApplyCustomInterpolation = { prof, tbl, sel, mode, corners, weight ->
        viewModel.applyProfileTableCustomInterpolation(prof, tbl, sel, mode, corners, weight)
      },
      onJumpToHex = { off ->
        showMapTableWindow = false
        viewModel.selectOffset(off)
        navigateToView(ExtendedMainView.SIDE_BY_SIDE)
      },
      onOpenFullWorkspace = { entry ->
        showMapTableWindow = false
        when {
          entry.winOlsMapId != null -> {
            viewModel.selectWinOlsMap(entry.winOlsMapId)
            navigateToView(ExtendedMainView.WINOLS_STUDIO)
          }
          entry.xdfProfileId != null -> {
            uiState.availableXdfProfiles.find { it.id == entry.xdfProfileId }?.let { viewModel.selectXdfProfile(it) }
            entry.xdfTableId?.let { viewModel.selectXdfTable(it) }
            navigateToView(ExtendedMainView.TUNERPRO_XDF)
          }
          else -> {
            viewModel.selectOffset(entry.address)
            navigateToView(ExtendedMainView.TABLES_HISTOGRAMS)
          }
        }
      },
      onExportTableCsv = { fileName, csv -> launchCalibrationCsvExport(fileName, csv) },
      onDismiss = { showMapTableWindow = false },
    )
  }

  if (showBatchMacroDialog) {
    BatchMacroDialog(
      currentFileName = uiState.document.fileName,
      currentData = uiState.document.data,
      isRecordingMacro = uiState.isRecordingMacro,
      activeRecordingName = uiState.activeRecordingName,
      recordedSteps = uiState.recordedMacroSteps,
      savedMacroScripts = uiState.savedMacroScripts,
      pickedBatchFiles = pickedBatchFiles,
      onPickMultipleBinFiles = { batchMultiOpenLauncher.launch(arrayOf("*/*")) },
      onAddExternalBatchFiles = { additions ->
        pickedBatchFiles = (pickedBatchFiles + additions).distinctBy { it.fileName + "_" + it.data.size }
      },
      onClearBatchFiles = { pickedBatchFiles = emptyList() },
      onStartMacroRecording = { name -> viewModel.startMacroRecording(name) },
      onStopAndSaveMacroRecording = { viewModel.stopAndSaveMacroRecording() },
      onRunMacroOnCurrentFile = { script ->
        viewModel.runMacroScriptOnCurrentDocument(script)
      },
      onExportBatchZip = { zipName, zipBytes ->
        pendingBatchZipFileName = zipName
        pendingBatchZipBytes = zipBytes
        exportBatchZipLauncher.launch(zipName)
      },
      onLoadResultIntoEditor = { res ->
        viewModel.loadHardwareReadResult(res.processedData, res.fileName)
        showBatchMacroDialog = false
      },
      onDismiss = { showBatchMacroDialog = false }
    )
  }

  if (showSnapshotHistoryDialog) {
    SnapshotHistoryDialog(
      snapshots = uiState.calibrationSnapshots,
      onCreateSnapshot = { note -> viewModel.createCalibrationSnapshot(note) },
      onRestoreSnapshot = { id ->
        viewModel.restoreCalibrationSnapshot(id)
        showSnapshotHistoryDialog = false
      },
      onDismiss = { showSnapshotHistoryDialog = false }
    )
  }

  if (showHashChecksumsDialog) {
    HashChecksumsDialog(
      stats = uiState.stats,
      fileName = uiState.document.fileName,
      baselineMd5Hex = uiState.baselineMd5Hex,
      baselineSha256Hex = uiState.baselineSha256Hex,
      onSnapshotBaseline = { viewModel.snapshotBaselineHashes() },
      onCopyText = { copyToClipboard(it, "File Hash Checksum") },
      onDismiss = { showHashChecksumsDialog = false }
    )
  }
}

@Composable
private fun HexPaginationBar(
  currentPage: Int,
  pageSize: Int,
  totalBytes: Int,
  addressFormat: NumberFormatRadix = NumberFormatRadix.HEX,
  onPrevPage: () -> Unit,
  onNextPage: () -> Unit,
) {
  val totalPages = if (totalBytes == 0) 1 else ((totalBytes - 1) / pageSize) + 1
  val startAddr = currentPage * pageSize
  val endAddr = minOf(startAddr + pageSize - 1, maxOf(0, totalBytes - 1))
  val rangeText = if (addressFormat == NumberFormatRadix.DECIMAL) {
    "Range: %d .. %d (Page %d of %d)".format(startAddr, endAddr, currentPage + 1, totalPages)
  } else {
    "Range: 0x%06X .. 0x%06X (Page %d of %d)".format(startAddr, endAddr, currentPage + 1, totalPages)
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = rangeText,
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
  addressFormat: NumberFormatRadix = NumberFormatRadix.HEX,
  onOpenFullInspector: () -> Unit,
) {
  val offsetLabel = if (addressFormat == NumberFormatRadix.DECIMAL) {
    "%07d:".format(inspection.offset)
  } else {
    "0x%04X:".format(inspection.offset)
  }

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
          text = offsetLabel,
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
