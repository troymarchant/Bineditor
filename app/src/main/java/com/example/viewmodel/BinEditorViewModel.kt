package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AppSettingsState
import com.example.model.BinaryDocument
import com.example.model.BinaryFindReplaceEngine
import com.example.model.BinaryIntegrityReport
import com.example.model.BinarySearchKind
import com.example.model.BinarySearchMatch
import com.example.model.BinaryStats
import com.example.model.CalibrationLogicEngine
import com.example.model.CalibrationMapPreset
import com.example.model.ChecksumEvaluation
import com.example.model.ChecksumFixer
import com.example.model.ChecksumHelper
import com.example.model.ChecksumManager
import com.example.model.ChecksumRule
import com.example.model.CloudSyncManager
import com.example.model.ConnectedHardwareDevice
import com.example.model.DataInspector
import com.example.model.DecodedInspection
import com.example.model.DetectedSignature
import com.example.model.DeviceConnectionType
import com.example.model.DeviceManager
import com.example.model.DisplayDensity
import com.example.model.EcuFamily
import com.example.model.EndiannessPreference
import com.example.model.ExportFormat
import com.example.model.ExportResult
import com.example.model.ExtractedString
import com.example.model.GraphSliceAxis
import com.example.model.HptConverter
import com.example.model.IndexedParameterItem
import com.example.model.InterpolationCorners
import com.example.model.InterpolationMode
import com.example.model.MacroBatchEngine
import com.example.model.MacroScript
import com.example.model.MacroStep
import com.example.model.NumberFormatRadix
import com.example.model.ObdClearResult
import com.example.model.ObdFaultEngine
import com.example.model.ObdReadResult
import com.example.model.ParameterIndexEngine
import com.example.model.ParameterSourceKind
import com.example.model.ParsedStructField
import com.example.model.ParsedStructure
import com.example.model.PhysicalUnitMode
import com.example.model.PlayBillingManager
import com.example.model.PlayBillingUiState
import com.example.model.PrivacyPolicyCatalog
import com.example.model.ProMemberRecord
import com.example.model.SampleBinaries
import com.example.model.SampleBinaryItem
import com.example.model.SaveFormat
import com.example.model.SettingsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import com.example.model.StructFieldDefinition
import com.example.model.StructTemplate
import com.example.model.StructureDetector
import com.example.model.TableMathEngine
import com.example.model.TableSelectionRange
import com.example.model.TunerProXdfEngine
import com.example.model.UniversalExporter
import com.example.model.WinOlsDiffDisplayMode
import com.example.model.WinOlsEngine
import com.example.model.WinOlsMapEntry
import com.example.model.WinOlsWordFormat
import com.example.model.XdfFlag
import com.example.model.XdfProfile
import com.example.model.XdfScalar
import com.example.model.XdfTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.ArrayDeque
import java.util.Locale
import kotlin.random.Random

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharedFlow

sealed class DesktopShortcutAction {
  object OpenFile : DesktopShortcutAction()
  object SaveFile : DesktopShortcutAction()
  object NewFile : DesktopShortcutAction()
  object FindReplace : DesktopShortcutAction()
  object ChecksumFixer : DesktopShortcutAction()
  object Devices : DesktopShortcutAction()
  object HptConvert : DesktopShortcutAction()
  object TypeInterpreter : DesktopShortcutAction()
  object CopyByte : DesktopShortcutAction()
  object PasteByte : DesktopShortcutAction()
  object OpenWindowsGuide : DesktopShortcutAction()
  object OpenSettings : DesktopShortcutAction()
  object ToggleTableGraph : DesktopShortcutAction()
  object InterpolateSelection : DesktopShortcutAction()
}

enum class NewFileFillMode {
  ZEROES,
  ONES,
  RANDOM,
  TEXT_ASCII
}

enum class ActiveTab {
  HEX_EDITOR,
  STRUCTURES,
  MAP_3D,
  ANALYZER
}

enum class SearchMode {
  HEX_PATTERN,            // Hex byte sequences with optional wildcards (e.g. 48 ?? 6C)
  ASCII_CASE_INSENSITIVE, // Plain text search ignoring case
  ASCII_EXACT,            // Plain text search case-sensitive
  BYTE_VALUE;             // Numeric / byte value

  fun toSharedKind(): BinarySearchKind = when (this) {
    HEX_PATTERN -> BinarySearchKind.HEX_PATTERN
    ASCII_CASE_INSENSITIVE -> BinarySearchKind.ASCII_CASE_INSENSITIVE
    ASCII_EXACT -> BinarySearchKind.ASCII_EXACT
    BYTE_VALUE -> BinarySearchKind.BYTE_VALUE
  }
}

data class FileBookmark(
  val offset: Int,
  val label: String,
  val note: String = "",
  val timestamp: Long = System.currentTimeMillis(),
)

data class SearchMatchItem(
  val offset: Int,
  val length: Int,
  val hexPreview: String,
  val asciiPreview: String,
) {
  fun toSharedMatch(): BinarySearchMatch = BinarySearchMatch(
    offset = offset,
    length = length,
    hexPreview = hexPreview,
    asciiPreview = asciiPreview,
  )
}

data class SearchState(
  val query: String = "",
  val replaceQuery: String = "",
  val searchMode: SearchMode = SearchMode.HEX_PATTERN,
  val isHex: Boolean = true,
  val replaceIsHex: Boolean = true,
  val isInlineReplaceOpen: Boolean = false,
  val matches: List<SearchMatchItem> = emptyList(),
  val activeIndex: Int = -1,
  val isSearching: Boolean = false,
  val isDockedBarOpen: Boolean = false,
  val isMatchListOpen: Boolean = false,
) {
  fun isOffsetMatched(offset: Int): Boolean {
    return matches.any { offset in it.offset until (it.offset + it.length) }
  }

  fun isActiveMatch(offset: Int): Boolean {
    if (activeIndex !in matches.indices) return false
    val active = matches[activeIndex]
    return offset in active.offset until (active.offset + active.length)
  }

  val activeMatch: SearchMatchItem?
    get() = if (activeIndex in matches.indices) matches[activeIndex] else null
}

data class UiMessage(
  val text: String,
  val isError: Boolean = false,
  val timestamp: Long = System.currentTimeMillis()
)

data class CalibrationSnapshot(
  val id: String,
  val timestampMs: Long,
  val note: String,
  val crc32Hex: String,
  val bytesChangedFromBaseline: Int,
  val data: ByteArray,
)

data class BinEditorUiState(
  val document: BinaryDocument = BinaryDocument(),
  val activeTab: ActiveTab = ActiveTab.HEX_EDITOR,
  val isSideBySideView: Boolean = true, // Side-by-side raw hex + structured fields!
  val selectedOffset: Int = 0,
  val highlightedRange: IntRange? = null, // Range of bytes highlighted when a struct field is selected
  val inspection: DecodedInspection? = null,
  val stats: BinaryStats? = null,
  val baselineMd5Hex: String? = null,
  val baselineSha256Hex: String? = null,
  val searchState: SearchState = SearchState(),
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val bytesPerRow: Int = 8, // 8 bytes is optimal for mobile side-by-side; 16 for wide
  val currentPage: Int = 0,
  val pageSize: Int = 512,
  val uiMessage: UiMessage? = null,
  val isSavingOrLoading: Boolean = false,
  // Bookmarks
  val bookmarks: List<FileBookmark> = emptyList(),
  // Structured interpretation state
  val availableTemplates: List<StructTemplate> = StructureDetector.builtInTemplates,
  val activeTemplate: StructTemplate? = StructureDetector.builtInTemplates.firstOrNull(),
  val activeStructure: ParsedStructure? = null,
  val structStartOffset: Int = 0,
  val selectedStructFieldIndex: Int = -1,
  val detectedSignatures: List<DetectedSignature> = emptyList(),
  val extractedStrings: List<ExtractedString> = emptyList(),
  // TunerPro XDF engine state (Scalars, Tables, Flags)
  val availableXdfProfiles: List<XdfProfile> = TunerProXdfEngine.builtInProfiles,
  val activeXdfProfile: XdfProfile? = null,
  val selectedXdfScalarIndex: Int = -1,
  val selectedXdfTableId: String? = null,
  // Cloud Firestore Sync state
  val isCloudSyncing: Boolean = false,
  val cloudUserEmail: String? = null,
  // Pro Members Database state (Firestore /pro_members/{userId})
  val proMemberRecord: ProMemberRecord? = null,
  val proMemberRoster: List<ProMemberRecord> = emptyList(),
  val isProMemberSyncing: Boolean = false,
  val isCurrentUserAdmin: Boolean = false,
  val proMemberErrorMessage: String? = null,
  // User Preferences & App Settings
  val settings: AppSettingsState = AppSettingsState(),
  // 2D/3D Table Selection & Graphing State
  val tableSelection: TableSelectionRange = TableSelectionRange(),
  val isTable2DGraphVisible: Boolean = true,
  val graphSliceAxis: GraphSliceAxis = GraphSliceAxis.ROWS,
  val tableUnitMode: PhysicalUnitMode = PhysicalUnitMode.RAW_HEX,
  val savedCalibrationPresets: List<CalibrationMapPreset> = CalibrationLogicEngine.builtInPresets,
  // WinOLS Studio State
  val originalBaselineData: ByteArray = ByteArray(0),
  val detectedEcuFamily: EcuFamily = EcuFamily.GENERIC,
  val winOlsWordFormat: WinOlsWordFormat = WinOlsWordFormat.UBYTE,
  val winOlsDiffMode: WinOlsDiffDisplayMode = WinOlsDiffDisplayMode.VALUE,
  val winOlsColumnsPerRow: Int = 12,
  val winOlsPotentialMaps: List<WinOlsMapEntry> = emptyList(),
  val winOlsProjectMaps: List<WinOlsMapEntry> = emptyList(),
  val selectedWinOlsMapId: String? = null,
  val isScanningPotentialMaps: Boolean = false,
  val winOlsEcuChecksums: List<ChecksumEvaluation> = emptyList(),
  // ChecksumManager, Parameter Index, Versioning & Macro Recorder State
  val checksumReport: BinaryIntegrityReport? = null,
  val indexedParameters: List<IndexedParameterItem> = emptyList(),
  val calibrationSnapshots: List<CalibrationSnapshot> = emptyList(),
  val isRecordingMacro: Boolean = false,
  val activeRecordingName: String = "Custom Batch Macro",
  val recordedMacroSteps: List<MacroStep> = emptyList(),
  val savedMacroScripts: List<MacroScript> = MacroBatchEngine.builtInScripts,
  // OBD-II Diagnostics & Fault Clearing State
  val obdAdapters: List<ConnectedHardwareDevice> = emptyList(),
  val selectedObdAdapterId: String = "",
  val isScanningObd: Boolean = false,
  val isDiscoveringObdBt: Boolean = false,
  val isAutoConnectingObdx: Boolean = false,
  val obdxVerifiedConnected: Boolean = false,
  val obdxAutoConnectBanner: String = "",
  val obdScanStageLabel: String = "",
  val obdReadResult: ObdReadResult? = null,
  val obdClearResult: ObdClearResult? = null,
  val isRunningGmClass2: Boolean = false,
  val gmClass2ProgressText: String = "",
  val gmClass2LogLines: List<String> = emptyList(),
  val playBillingState: PlayBillingUiState = PlayBillingUiState(),
)

class BinEditorViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(BinEditorUiState())
  val uiState: StateFlow<BinEditorUiState> = _uiState.asStateFlow()

  private val _shortcutActionFlow = MutableSharedFlow<DesktopShortcutAction>(extraBufferCapacity = 5)
  val shortcutActionFlow: SharedFlow<DesktopShortcutAction> = _shortcutActionFlow.asSharedFlow()

  private val undoStack = ArrayDeque<ByteArray>(25)
  private val redoStack = ArrayDeque<ByteArray>(25)
  private var appContext: Context? = null
  private var settingsAttached = false
  private var obdBtDiscoveryJob: Job? = null
  private var gmClass2Job: Job? = null
  private var proMemberObserverJob: Job? = null
  private var proRosterObserverJob: Job? = null
  private var playBillingManager: PlayBillingManager? = null
  var pendingWindowsArtifact: com.example.model.WindowsDownloadArtifact? = null

  fun attachSettingsContext(context: Context) {
    appContext = context.applicationContext
    if (settingsAttached) return
    settingsAttached = true

    // Restore authenticated email if Firebase Auth session already exists
    runCatching {
      val syncManager = CloudSyncManager(context.applicationContext)
      syncManager.currentUser?.let { user ->
        _uiState.update {
          it.copy(
            cloudUserEmail = user.email ?: user.displayName ?: "Connected",
            isCurrentUserAdmin = syncManager.isCurrentUserVerifiedAdmin,
          )
        }
        startProMemberObservers(context.applicationContext)
      }
    }

    viewModelScope.launch {
      SettingsRepository.observeSettings(context.applicationContext).collect { loadedSettings ->
        _uiState.update {
          it.copy(
            settings = loadedSettings,
            bytesPerRow = loadedSettings.bytesPerRow,
          )
        }
      }
    }

    val liveUsb = DeviceManager.scanUsbDevices(context.applicationContext)
    val liveBt = DeviceManager.scanBluetoothDevices(context.applicationContext)
    val liveMerged = (liveUsb + liveBt).distinctBy { it.id }
    if (liveMerged.isNotEmpty()) {
      _uiState.update { state ->
        state.copy(
          obdAdapters = liveMerged,
          selectedObdAdapterId = state.selectedObdAdapterId.ifBlank { liveMerged.first().id }
        )
      }
      findAndAutoConnectObdxProVt(
        context = context.applicationContext,
        triggerBtDiscoveryIfUnfound = false,
        silentIfNone = true,
      )
    }
  }

  private fun updateSettings(transform: (AppSettingsState) -> AppSettingsState) {
    val updated = transform(_uiState.value.settings)
    _uiState.update {
      it.copy(
        settings = updated,
        bytesPerRow = updated.bytesPerRow,
      )
    }
    val ctx = appContext
    if (ctx != null) {
      viewModelScope.launch {
        runCatching { SettingsRepository.saveSettings(ctx, updated) }
      }
    }
  }

  fun setDarkThemeEnabled(enabled: Boolean) {
    updateSettings { it.copy(darkThemeEnabled = enabled) }
  }

  fun setDisplayDensity(density: DisplayDensity) {
    updateSettings { it.copy(displayDensity = density) }
  }

  fun setShowAsciiColumn(show: Boolean) {
    updateSettings { it.copy(showAsciiColumn = show) }
  }

  fun setByteFormat(radix: NumberFormatRadix) {
    updateSettings { it.copy(byteFormat = radix) }
  }

  fun setAddressFormat(radix: NumberFormatRadix) {
    updateSettings { it.copy(addressFormat = radix) }
  }

  fun setDefaultEndianness(endianness: EndiannessPreference) {
    updateSettings { it.copy(defaultEndianness = endianness) }
  }

  fun setCloudSyncEnabled(enabled: Boolean) {
    updateSettings { it.copy(cloudSyncEnabled = enabled) }
  }

  fun setAutoSyncOnSave(enabled: Boolean) {
    updateSettings {
      it.copy(
        cloudSyncEnabled = if (enabled) true else it.cloudSyncEnabled,
        autoSyncOnSave = enabled
      )
    }
  }

  fun setSyncBookmarksToCloud(enabled: Boolean) {
    updateSettings { it.copy(syncBookmarksToCloud = enabled) }
  }

  fun setSyncXdfProfilesToCloud(enabled: Boolean) {
    updateSettings { it.copy(syncXdfProfilesToCloud = enabled) }
  }

  fun setXdfDecimalPrecision(decimals: Int) {
    updateSettings { it.copy(xdfDecimalPrecision = decimals.coerceIn(0, 3)) }
  }

  fun setAutoDetectXdfOnLoad(enabled: Boolean) {
    updateSettings { it.copy(autoDetectXdfOnLoad = enabled) }
  }

  fun setObdxVpw4xEnabled(enabled: Boolean) {
    updateSettings { it.copy(obdxVpw4xEnabled = enabled) }
  }

  fun setObdxMaxBlockBytes(bytes: Int) {
    updateSettings { it.copy(obdxMaxBlockBytes = bytes.coerceIn(512, 4096)) }
  }

  fun setConfirmBeforeFlashWrite(enabled: Boolean) {
    updateSettings { it.copy(confirmBeforeFlashWrite = enabled) }
  }

  fun setDesktopHoverHighlightEnabled(enabled: Boolean) {
    updateSettings { it.copy(desktopHoverHighlightEnabled = enabled) }
  }

  fun setPrivacyPolicyUrl(rawUrl: String): Boolean {
    val sanitized = PrivacyPolicyCatalog.sanitizeHttpUrl(rawUrl)
    if (sanitized == null) {
      showMessage("Enter a valid https:// or http:// Privacy Policy URL.", isError = true)
      return false
    }
    updateSettings { it.copy(privacyPolicyUrl = sanitized) }
    showMessage("Privacy Policy URL updated")
    return true
  }

  fun setTableSelection(selection: TableSelectionRange) {
    _uiState.update { it.copy(tableSelection = selection) }
  }

  fun toggleTable2DGraph() {
    _uiState.update { it.copy(isTable2DGraphVisible = !it.isTable2DGraphVisible) }
  }

  fun setGraphSliceAxis(axis: GraphSliceAxis) {
    _uiState.update { it.copy(graphSliceAxis = axis) }
  }

  fun resetSettingsToDefaults() {
    val defaults = AppSettingsState()
    updateSettings { defaults }
    showMessage("Settings restored to factory defaults")
  }

  fun triggerShortcut(action: DesktopShortcutAction) {
    _shortcutActionFlow.tryEmit(action)
  }

  fun navigateOffset(delta: Int) {
    val cur = _uiState.value.selectedOffset
    val total = _uiState.value.document.data.size
    if (total > 0) {
      val target = (cur + delta).coerceIn(0, total - 1)
      selectOffset(target)
    }
  }

  fun onPhysicalKeyDown(keyCode: Int, isCtrl: Boolean, isShift: Boolean): Boolean {
    if (isCtrl) {
      when (keyCode) {
        android.view.KeyEvent.KEYCODE_Z -> {
          if (isShift) redo() else undo()
          return true
        }
        android.view.KeyEvent.KEYCODE_Y -> {
          redo()
          return true
        }
        android.view.KeyEvent.KEYCODE_O -> {
          triggerShortcut(DesktopShortcutAction.OpenFile)
          return true
        }
        android.view.KeyEvent.KEYCODE_S -> {
          triggerShortcut(DesktopShortcutAction.SaveFile)
          return true
        }
        android.view.KeyEvent.KEYCODE_N -> {
          triggerShortcut(DesktopShortcutAction.NewFile)
          return true
        }
        android.view.KeyEvent.KEYCODE_F -> {
          triggerShortcut(DesktopShortcutAction.FindReplace)
          return true
        }
        android.view.KeyEvent.KEYCODE_K -> {
          triggerShortcut(DesktopShortcutAction.ChecksumFixer)
          return true
        }
        android.view.KeyEvent.KEYCODE_D -> {
          if (isShift) {
            jumpToNextWinOlsDiff()
          } else {
            triggerShortcut(DesktopShortcutAction.Devices)
          }
          return true
        }
        android.view.KeyEvent.KEYCODE_H -> {
          triggerShortcut(DesktopShortcutAction.HptConvert)
          return true
        }
        android.view.KeyEvent.KEYCODE_I -> {
          if (isShift) {
            triggerShortcut(DesktopShortcutAction.InterpolateSelection)
          } else {
            triggerShortcut(DesktopShortcutAction.TypeInterpreter)
          }
          return true
        }
        android.view.KeyEvent.KEYCODE_G -> {
          triggerShortcut(DesktopShortcutAction.ToggleTableGraph)
          return true
        }
        android.view.KeyEvent.KEYCODE_C -> {
          triggerShortcut(DesktopShortcutAction.CopyByte)
          return true
        }
        android.view.KeyEvent.KEYCODE_V -> {
          triggerShortcut(DesktopShortcutAction.PasteByte)
          return true
        }
        android.view.KeyEvent.KEYCODE_COMMA -> {
          triggerShortcut(DesktopShortcutAction.OpenSettings)
          return true
        }
      }
    } else {
      when (keyCode) {
        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
          navigateOffset(-1)
          return true
        }
        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
          navigateOffset(1)
          return true
        }
        android.view.KeyEvent.KEYCODE_DPAD_UP -> {
          navigateOffset(-_uiState.value.bytesPerRow)
          return true
        }
        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
          navigateOffset(_uiState.value.bytesPerRow)
          return true
        }
        android.view.KeyEvent.KEYCODE_PAGE_UP -> {
          setPage(_uiState.value.currentPage - 1)
          return true
        }
        android.view.KeyEvent.KEYCODE_PAGE_DOWN -> {
          setPage(_uiState.value.currentPage + 1)
          return true
        }
        android.view.KeyEvent.KEYCODE_F1 -> {
          triggerShortcut(DesktopShortcutAction.OpenWindowsGuide)
          return true
        }
        android.view.KeyEvent.KEYCODE_M -> {
          adjustWinOlsColumnsPerRow(-1)
          return true
        }
        android.view.KeyEvent.KEYCODE_W -> {
          adjustWinOlsColumnsPerRow(1)
          return true
        }
      }
    }
    return false
  }

  init {
    // Start with the initial firmware sample so the user immediately sees a working binary
    val initialSample = SampleBinaries.list.first()
    loadSample(initialSample)
  }

  fun setTab(tab: ActiveTab) {
    _uiState.update { it.copy(activeTab = tab) }
  }

  fun toggleSideBySide() {
    _uiState.update { it.copy(isSideBySideView = !it.isSideBySideView) }
  }

  fun setBytesPerRow(count: Int) {
    if (count == 8 || count == 16) {
      updateSettings { it.copy(bytesPerRow = count) }
    }
  }

  fun setPage(page: Int) {
    val totalBytes = _uiState.value.document.data.size
    val maxPage = if (totalBytes == 0) 0 else (totalBytes - 1) / _uiState.value.pageSize
    val clampedPage = page.coerceIn(0, maxPage)
    _uiState.update { it.copy(currentPage = clampedPage) }
  }

  fun selectOffset(offset: Int) {
    val data = _uiState.value.document.data
    if (data.isEmpty()) {
      _uiState.update { it.copy(selectedOffset = 0, inspection = null) }
      return
    }
    val clamped = offset.coerceIn(0, data.size - 1)
    val page = clamped / _uiState.value.pageSize
    val decoded = DataInspector.inspect(data, clamped)

    // Check if this offset falls inside any parsed struct field
    val activeStruct = _uiState.value.activeStructure
    var matchedFieldIndex = -1
    var matchedRange: IntRange? = null
    if (activeStruct != null) {
      activeStruct.fields.forEachIndexed { index, field ->
        if (clamped >= field.offset && clamped < field.offset + field.length) {
          matchedFieldIndex = index
          matchedRange = field.offset until (field.offset + field.length)
        }
      }
    }

    _uiState.update {
      it.copy(
        selectedOffset = clamped,
        currentPage = page,
        inspection = decoded,
        selectedStructFieldIndex = matchedFieldIndex,
        highlightedRange = matchedRange ?: (clamped..clamped),
      )
    }
  }

  fun selectStructField(index: Int) {
    val struct = _uiState.value.activeStructure ?: return
    if (index !in struct.fields.indices) return

    val field = struct.fields[index]
    val page = field.offset / _uiState.value.pageSize
    val decoded = DataInspector.inspect(_uiState.value.document.data, field.offset)

    _uiState.update {
      it.copy(
        selectedStructFieldIndex = index,
        selectedOffset = field.offset,
        currentPage = page,
        highlightedRange = field.offset until (field.offset + field.length),
        inspection = decoded,
      )
    }
  }

  fun selectByteRange(startOffset: Int, length: Int) {
    val data = _uiState.value.document.data
    if (data.isEmpty()) return
    val clampedStart = startOffset.coerceIn(0, data.size - 1)
    val safeLen = length.coerceAtLeast(1)
    val endExclusive = (clampedStart + safeLen).coerceAtMost(data.size)
    val page = clampedStart / _uiState.value.pageSize
    val decoded = DataInspector.inspect(data, clampedStart)

    _uiState.update {
      it.copy(
        selectedOffset = clampedStart,
        currentPage = page,
        highlightedRange = clampedStart until endExclusive,
        inspection = decoded,
      )
    }
  }

  fun clearMessage() {
    _uiState.update { it.copy(uiMessage = null) }
  }

  fun showMessage(msg: String, isError: Boolean = false) {
    _uiState.update { it.copy(uiMessage = UiMessage(msg, isError)) }
  }

  fun loadSample(sample: SampleBinaryItem) {
    val clonedData = sample.data.clone()
    undoStack.clear()
    redoStack.clear()
    applyDataUpdate(clonedData, fileName = sample.name, uri = null, isModified = false)
    showMessage("Loaded sample: ${sample.name}")
  }

  fun createNewFile(
    name: String,
    size: Int,
    fillMode: NewFileFillMode,
    customText: String = "",
  ) {
    val safeSize = size.coerceIn(1, 1024 * 1024) // up to 1MB
    val data = ByteArray(safeSize)

    when (fillMode) {
      NewFileFillMode.ZEROES -> data.fill(0x00.toByte())
      NewFileFillMode.ONES -> data.fill(0xFF.toByte())
      NewFileFillMode.RANDOM -> Random.nextBytes(data)
      NewFileFillMode.TEXT_ASCII -> {
        val textBytes = customText.toByteArray(Charsets.UTF_8)
        val copyLen = minOf(textBytes.size, safeSize)
        System.arraycopy(textBytes, 0, data, 0, copyLen)
      }
    }

    val finalName = if (name.endsWith(".bin", ignoreCase = true)) name else "$name.bin"
    undoStack.clear()
    redoStack.clear()

    applyDataUpdate(data, fileName = finalName, uri = null, isModified = true)
    showMessage("Created new binary file ($safeSize bytes)")
  }

  fun loadFromUri(context: Context, uri: Uri) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingOrLoading = true) }
      try {
        val result = withContext(Dispatchers.IO) {
          var name = "file.bin"
          context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1 && cursor.moveToFirst()) {
              name = cursor.getString(nameIndex) ?: name
            }
          }

          context.contentResolver.openInputStream(uri)?.use { stream ->
            val bytes = stream.readBytes()
            Pair(name, bytes)
          } ?: throw IllegalStateException("Could not open file stream")
        }

        val (fileName, bytes) = result
        undoStack.clear()
        redoStack.clear()

        applyDataUpdate(bytes, fileName = fileName, uri = uri, isModified = false)
        _uiState.update { it.copy(isSavingOrLoading = false) }
        showMessage("Opened $fileName (${bytes.size} bytes)")
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isSavingOrLoading = false,
            uiMessage = UiMessage("Failed to open file: ${e.message}", isError = true),
          )
        }
      }
    }
  }

  fun saveCurrentFile(context: Context, onRequireSaveAs: () -> Unit) {
    val doc = _uiState.value.document
    val uri = doc.uri
    if (uri == null) {
      onRequireSaveAs()
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isSavingOrLoading = true) }
      try {
        withContext(Dispatchers.IO) {
          val stream = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: context.contentResolver.openOutputStream(uri, "rwt")
            ?: context.contentResolver.openOutputStream(uri)
          stream?.use { out ->
            out.write(doc.data)
            out.flush()
          } ?: throw IllegalStateException("Failed to open writable output stream")
        }

        val savedStats = ChecksumHelper.calculateStats(doc.data)
        _uiState.update {
          it.copy(
            document = it.document.copy(isModified = false),
            baselineMd5Hex = savedStats.md5Hex,
            baselineSha256Hex = savedStats.sha256Hex,
            isSavingOrLoading = false,
            uiMessage = UiMessage("Saved to ${doc.fileName} (${doc.data.size} bytes)"),
          )
        }
        val currentSettings = _uiState.value.settings
        if (currentSettings.cloudSyncEnabled && currentSettings.autoSyncOnSave && _uiState.value.cloudUserEmail != null) {
          syncActiveBinaryToCloud(context, "Auto-synced on save")
        }
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isSavingOrLoading = false,
            uiMessage = UiMessage("Overwrite failed (${e.message}). Try Save As.", isError = true),
          )
        }
        onRequireSaveAs()
      }
    }
  }

  fun saveAsNewFile(context: Context, newUri: Uri) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingOrLoading = true) }
      try {
        var name = _uiState.value.document.fileName
        val bytes = _uiState.value.document.data

        withContext(Dispatchers.IO) {
          context.contentResolver.query(newUri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1 && cursor.moveToFirst()) {
              name = cursor.getString(nameIndex) ?: name
            }
          }
          context.contentResolver.openOutputStream(newUri, "wt")?.use { stream ->
            stream.write(bytes)
            stream.flush()
          } ?: throw IllegalStateException("Cannot write to target URI")
        }

        val savedStats = ChecksumHelper.calculateStats(bytes)
        _uiState.update {
          it.copy(
            document = it.document.copy(uri = newUri, fileName = name, isModified = false),
            baselineMd5Hex = savedStats.md5Hex,
            baselineSha256Hex = savedStats.sha256Hex,
            isSavingOrLoading = false,
            uiMessage = UiMessage("Successfully saved as $name (${bytes.size} bytes)"),
          )
        }
        val currentSettings = _uiState.value.settings
        if (currentSettings.cloudSyncEnabled && currentSettings.autoSyncOnSave && _uiState.value.cloudUserEmail != null) {
          syncActiveBinaryToCloud(context, "Auto-synced on Save As")
        }
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isSavingOrLoading = false,
            uiMessage = UiMessage("Save As failed: ${e.message}", isError = true),
          )
        }
      }
    }
  }

  private fun pushUndo(data: ByteArray) {
    if (undoStack.size >= 25) {
      undoStack.removeLast()
    }
    undoStack.push(data.clone())
    redoStack.clear()
    _uiState.update { it.copy(canUndo = true, canRedo = false) }
  }

  fun undo() {
    if (undoStack.isEmpty()) return
    val current = _uiState.value.document.data
    redoStack.push(current.clone())
    val prev = undoStack.pop()

    applyNewData(prev, isModified = true)
    _uiState.update {
      it.copy(
        canUndo = undoStack.isNotEmpty(),
        canRedo = true,
        uiMessage = UiMessage("Undo performed"),
      )
    }
  }

  fun redo() {
    if (redoStack.isEmpty()) return
    val current = _uiState.value.document.data
    undoStack.push(current.clone())
    val next = redoStack.pop()

    applyNewData(next, isModified = true)
    _uiState.update {
      it.copy(
        canUndo = true,
        canRedo = redoStack.isNotEmpty(),
        uiMessage = UiMessage("Redo performed"),
      )
    }
  }

  fun updateByte(offset: Int, newByte: Byte) {
    val current = _uiState.value.document.data
    if (offset !in current.indices) return
    if (current[offset] == newByte) return

    pushUndo(current)
    val updated = current.clone()
    updated[offset] = newByte
    recordMacroStep(MacroStep.WriteBytes(offset, "%02X".format(Locale.US, newByte.toInt() and 0xFF)))
    applyNewData(updated, isModified = true)
  }

  fun toggleBit(offset: Int, bitIndex: Int) {
    val current = _uiState.value.document.data
    if (offset !in current.indices || bitIndex !in 0..7) return

    pushUndo(current)
    val updated = current.clone()
    val mask = 1 shl bitIndex
    val newVal = (updated[offset].toInt() xor mask).toByte()
    updated[offset] = newVal
    applyNewData(updated, isModified = true)
  }

  fun fillRange(startOffset: Int, endOffset: Int, fillByte: Byte) {
    val current = _uiState.value.document.data
    if (current.isEmpty()) return
    val start = startOffset.coerceIn(0, current.size - 1)
    val end = endOffset.coerceIn(start, current.size - 1)

    pushUndo(current)
    val updated = current.clone()
    for (i in start..end) {
      updated[i] = fillByte
    }
    applyNewData(updated, isModified = true)
    showMessage("Filled ${end - start + 1} bytes with 0x%02X".format(fillByte.toInt() and 0xFF))
  }

  fun insertBytes(offset: Int, count: Int, fillByte: Byte) {
    val current = _uiState.value.document.data
    val safeOffset = offset.coerceIn(0, current.size)
    val safeCount = count.coerceIn(1, 4096)

    pushUndo(current)
    val newArray = ByteArray(current.size + safeCount)
    System.arraycopy(current, 0, newArray, 0, safeOffset)
    for (i in 0 until safeCount) {
      newArray[safeOffset + i] = fillByte
    }
    System.arraycopy(current, safeOffset, newArray, safeOffset + safeCount, current.size - safeOffset)

    applyNewData(newArray, isModified = true)
    showMessage("Inserted $safeCount bytes at 0x%04X".format(safeOffset))
  }

  fun deleteBytes(offset: Int, count: Int) {
    val current = _uiState.value.document.data
    if (current.isEmpty() || offset !in current.indices) return
    val safeCount = count.coerceIn(1, current.size - offset)

    pushUndo(current)
    val newArray = ByteArray(current.size - safeCount)
    System.arraycopy(current, 0, newArray, 0, offset)
    System.arraycopy(current, offset + safeCount, newArray, offset, current.size - (offset + safeCount))

    applyNewData(newArray, isModified = true)
    showMessage("Deleted $safeCount bytes from 0x%04X".format(offset))
  }

  /**
   * Direct Memory & File Block Write: overwrites or expands binary buffer with arbitrary byte array at target offset.
   */
  fun writeBytesAtOffset(startOffset: Int, bytesToWrite: ByteArray, expandIfNeeded: Boolean = false) {
    if (bytesToWrite.isEmpty()) {
      showMessage("No bytes provided to write", isError = true)
      return
    }
    val current = _uiState.value.document.data
    val safeStart = startOffset.coerceAtLeast(0)
    if (!expandIfNeeded && safeStart >= current.size) {
      showMessage("Start offset 0x%04X exceeds file size (${current.size} B)".format(safeStart), isError = true)
      return
    }

    pushUndo(current)
    val requiredSize = if (expandIfNeeded) maxOf(current.size, safeStart + bytesToWrite.size) else current.size
    val updated = ByteArray(requiredSize)
    System.arraycopy(current, 0, updated, 0, current.size)

    val writeCount = minOf(bytesToWrite.size, requiredSize - safeStart)
    if (writeCount > 0) {
      System.arraycopy(bytesToWrite, 0, updated, safeStart, writeCount)
    }

    applyNewData(updated, isModified = true)
    selectOffset(safeStart)
    showMessage("Wrote $writeCount byte(s) at 0x%04X".format(safeStart))
  }

  /**
   * Direct Memory & File Block Read: reads/extracts an inclusive address range for inspection or partial .bin export.
   */
  fun extractRangeBytes(startOffset: Int, endOffsetInclusive: Int): ByteArray {
    val current = _uiState.value.document.data
    if (current.isEmpty()) return ByteArray(0)
    val start = startOffset.coerceIn(0, current.size - 1)
    val end = endOffsetInclusive.coerceIn(start, current.size - 1)
    return current.copyOfRange(start, end + 1)
  }

  /**
   * Loads a binary dump read directly from hardware or disk cleanly as a new baseline document.
   */
  fun loadHardwareReadResult(bytes: ByteArray, fileName: String) {
    undoStack.clear()
    redoStack.clear()
    applyDataUpdate(bytes.clone(), fileName = fileName, uri = null, isModified = false)
    showMessage("Read ${bytes.size} bytes into $fileName")
  }

  // --- STRUCTURE PARSING & INTERPRETATION ---

  fun applyStructTemplate(template: StructTemplate, startOffset: Int = 0) {
    val data = _uiState.value.document.data
    if (data.isEmpty()) return

    val safeOffset = startOffset.coerceIn(0, maxOf(0, data.size - 1))
    val parsed = StructureDetector.parseStructure(data, template, safeOffset)

    _uiState.update {
      it.copy(
        activeTemplate = template,
        activeStructure = parsed,
        structStartOffset = safeOffset,
        selectedStructFieldIndex = if (parsed.fields.isNotEmpty()) 0 else -1,
        highlightedRange = if (parsed.fields.isNotEmpty()) {
          val f = parsed.fields[0]
          f.offset until (f.offset + f.length)
        } else null,
      )
    }
  }

  fun updateStructFieldValue(field: ParsedStructField, newHumanValue: String) {
    val encodedBytes = StructureDetector.encodeValue(
      field.definition.type,
      field.definition.customLength,
      newHumanValue
    )
    if (encodedBytes == null) {
      showMessage("Invalid value format for ${field.definition.name}", isError = true)
      return
    }

    val current = _uiState.value.document.data
    if (field.offset + encodedBytes.size > current.size) {
      showMessage("Value exceeds available byte length", isError = true)
      return
    }

    pushUndo(current)
    val updated = current.clone()
    System.arraycopy(encodedBytes, 0, updated, field.offset, encodedBytes.size)

    applyNewData(updated, isModified = true)
    showMessage("Updated '${field.definition.name}' to $newHumanValue")
  }

  fun addCustomTemplate(name: String, description: String, fields: List<StructFieldDefinition>) {
    val newTemplate = StructTemplate(
      id = "custom_${System.currentTimeMillis()}",
      name = name,
      description = description,
      fields = fields,
      isBuiltIn = false,
    )
    _uiState.update {
      it.copy(availableTemplates = it.availableTemplates + newTemplate)
    }
    applyStructTemplate(newTemplate, _uiState.value.selectedOffset)
    showMessage("Custom structure '$name' created and applied")
  }

  private fun applyDataUpdate(
    bytes: ByteArray,
    fileName: String,
    uri: Uri?,
    isModified: Boolean,
  ) {
    val inspection = if (bytes.isNotEmpty()) DataInspector.inspect(bytes, 0) else null
    val stats = ChecksumHelper.calculateStats(bytes)
    val signatures = StructureDetector.detectSignatures(bytes)
    val extractedStrings = StructureDetector.extractStrings(bytes)

    // Select the best matching template or first available
    val template = signatures.firstOrNull()?.associatedTemplate
      ?: _uiState.value.activeTemplate
      ?: StructureDetector.builtInTemplates.first()

    val parsedStruct = StructureDetector.parseStructure(bytes, template, signatures.firstOrNull()?.matchedOffset ?: 0)
    val xdf = if (_uiState.value.settings.autoDetectXdfOnLoad || _uiState.value.activeXdfProfile == null) {
      TunerProXdfEngine.autoDetectProfile(fileName, bytes)
    } else {
      TunerProXdfEngine.populateProfile(_uiState.value.activeXdfProfile!!, bytes)
    }

    val ecuFamily = WinOlsEngine.detectEcuFamily(bytes, fileName)
    val baselineCopy = bytes.clone()
    val defaultMaps = WinOlsEngine.buildDefaultProjectMaps(xdf, ecuFamily, bytes, baselineCopy)
    val potentialMaps = WinOlsEngine.scanPotentialMaps(bytes, baselineCopy)
    val integrityReport = ChecksumManager.shared.verifyBinary(bytes, ecuFamily)
    val ecuChecksums = integrityReport.ecuEvaluations
    val fullIndex = ParameterIndexEngine.buildFullParameterIndex(
      data = bytes,
      activeXdfProfile = xdf,
      availableXdfProfiles = _uiState.value.availableXdfProfiles,
      projectMaps = defaultMaps,
      potentialMaps = potentialMaps,
      activeStructure = parsedStruct,
      extractedStrings = extractedStrings,
    )
    val initialSnapshot = CalibrationSnapshot(
      id = "snap_init_${System.currentTimeMillis()}",
      timestampMs = System.currentTimeMillis(),
      note = "Baseline Load ($fileName)",
      crc32Hex = integrityReport.crc32Hex,
      bytesChangedFromBaseline = 0,
      data = baselineCopy,
    )

    _uiState.update {
      it.copy(
        document = BinaryDocument(
          uri = uri,
          fileName = fileName,
          data = bytes,
          isModified = isModified,
        ),
        selectedOffset = 0,
        currentPage = 0,
        inspection = inspection,
        stats = stats,
        baselineMd5Hex = stats.md5Hex,
        baselineSha256Hex = stats.sha256Hex,
        detectedSignatures = signatures,
        extractedStrings = extractedStrings,
        activeTemplate = template,
        activeStructure = parsedStruct,
        structStartOffset = parsedStruct.startOffset,
        selectedStructFieldIndex = if (parsedStruct.fields.isNotEmpty()) 0 else -1,
        highlightedRange = if (parsedStruct.fields.isNotEmpty()) {
          val f = parsedStruct.fields[0]
          f.offset until (f.offset + f.length)
        } else null,
        activeXdfProfile = xdf,
        originalBaselineData = baselineCopy,
        detectedEcuFamily = ecuFamily,
        winOlsWordFormat = if (ecuFamily == EcuFamily.BOSCH_EDC16 || ecuFamily == EcuFamily.BOSCH_ME7 || ecuFamily == EcuFamily.BOSCH_MED9_17) WinOlsWordFormat.UWORD_LE else WinOlsWordFormat.UBYTE,
        winOlsPotentialMaps = potentialMaps,
        winOlsProjectMaps = defaultMaps,
        selectedWinOlsMapId = (defaultMaps.firstOrNull() ?: potentialMaps.firstOrNull())?.id,
        winOlsEcuChecksums = ecuChecksums,
        checksumReport = integrityReport,
        indexedParameters = fullIndex,
        calibrationSnapshots = listOf(initialSnapshot),
      )
    }
  }

  private fun applyNewData(newData: ByteArray, isModified: Boolean) {
    val offset = _uiState.value.selectedOffset.coerceIn(0, maxOf(0, newData.size - 1))
    val decoded = if (newData.isNotEmpty()) DataInspector.inspect(newData, offset) else null
    val stats = ChecksumHelper.calculateStats(newData)
    val signatures = StructureDetector.detectSignatures(newData)
    val extractedStrings = StructureDetector.extractStrings(newData)

    val currentTemplate = _uiState.value.activeTemplate ?: StructureDetector.builtInTemplates.first()
    val parsedStruct = StructureDetector.parseStructure(newData, currentTemplate, _uiState.value.structStartOffset)

    val updatedXdf = _uiState.value.activeXdfProfile?.let { TunerProXdfEngine.populateProfile(it, newData) }
      ?: TunerProXdfEngine.autoDetectProfile(_uiState.value.document.fileName, newData)

    val baseline = _uiState.value.originalBaselineData
    val updatedProjectMaps = _uiState.value.winOlsProjectMaps.map { m ->
      m.copy(isModifiedFromBaseline = WinOlsEngine.isRangeModified(baseline, newData, m.address, m.totalByteLength))
    }
    val updatedPotentialMaps = _uiState.value.winOlsPotentialMaps.map { m ->
      m.copy(isModifiedFromBaseline = WinOlsEngine.isRangeModified(baseline, newData, m.address, m.totalByteLength))
    }
    val integrityReport = ChecksumManager.shared.verifyBinary(newData, _uiState.value.detectedEcuFamily)
    val updatedChecksums = integrityReport.ecuEvaluations
    val updatedIndex = ParameterIndexEngine.buildFullParameterIndex(
      data = newData,
      activeXdfProfile = updatedXdf,
      availableXdfProfiles = _uiState.value.availableXdfProfiles,
      projectMaps = updatedProjectMaps,
      potentialMaps = updatedPotentialMaps,
      activeStructure = parsedStruct,
      extractedStrings = extractedStrings,
    )

    _uiState.update {
      it.copy(
        document = it.document.copy(data = newData, isModified = isModified),
        selectedOffset = offset,
        inspection = decoded,
        stats = stats,
        detectedSignatures = signatures,
        extractedStrings = extractedStrings,
        activeStructure = parsedStruct,
        activeXdfProfile = updatedXdf,
        winOlsProjectMaps = updatedProjectMaps,
        winOlsPotentialMaps = updatedPotentialMaps,
        winOlsEcuChecksums = updatedChecksums,
        checksumReport = integrityReport,
        indexedParameters = updatedIndex,
      )
    }
  }

  // --- ADVANCED SEARCH & HUMAN INTERACTION ---

  fun toggleDockedSearchBar() {
    val current = _uiState.value.searchState.isDockedBarOpen
    _uiState.update { it.copy(searchState = it.searchState.copy(isDockedBarOpen = !current)) }
  }

  fun setDockedSearchBarVisible(visible: Boolean) {
    _uiState.update { it.copy(searchState = it.searchState.copy(isDockedBarOpen = visible)) }
  }

  fun openFindReplaceBar(withReplace: Boolean = true) {
    _uiState.update {
      it.copy(
        searchState = it.searchState.copy(
          isDockedBarOpen = true,
          isInlineReplaceOpen = withReplace,
        )
      )
    }
  }

  fun toggleInlineReplaceBar() {
    val current = _uiState.value.searchState.isInlineReplaceOpen
    _uiState.update {
      it.copy(searchState = it.searchState.copy(isInlineReplaceOpen = !current))
    }
  }

  fun updateReplaceInput(replaceQuery: String, replaceIsHex: Boolean) {
    _uiState.update {
      it.copy(
        searchState = it.searchState.copy(
          replaceQuery = replaceQuery,
          replaceIsHex = replaceIsHex,
        )
      )
    }
  }

  fun toggleMatchListVisible() {
    val current = _uiState.value.searchState.isMatchListOpen
    _uiState.update { it.copy(searchState = it.searchState.copy(isMatchListOpen = !current)) }
  }

  fun selectMatchIndex(index: Int) {
    val matches = _uiState.value.searchState.matches
    if (index !in matches.indices) return
    val match = matches[index]
    _uiState.update { it.copy(searchState = it.searchState.copy(activeIndex = index)) }
    selectOffset(match.offset)
  }

  fun search(query: String, isHex: Boolean) {
    val mode = if (isHex) SearchMode.HEX_PATTERN else SearchMode.ASCII_CASE_INSENSITIVE
    search(query, mode)
  }

  fun search(query: String, mode: SearchMode) {
    executeSearch(
      query = query,
      mode = mode,
      autoSelectOffset = true,
      showStatusToast = true,
    )
  }

  private fun executeSearch(
    query: String,
    mode: SearchMode,
    autoSelectOffset: Boolean,
    showStatusToast: Boolean,
    preferredOffset: Int? = null,
  ): List<SearchMatchItem> {
    if (query.isBlank()) {
      _uiState.update {
        it.copy(
          searchState = it.searchState.copy(
            query = "",
            searchMode = mode,
            isHex = mode == SearchMode.HEX_PATTERN,
            matches = emptyList(),
            activeIndex = -1,
          )
        )
      }
      return emptyList()
    }

    val data = _uiState.value.document.data
    if (data.isEmpty()) return emptyList()

    val sharedKind = mode.toSharedKind()
    val preview = BinaryFindReplaceEngine.previewInput(query, sharedKind, allowWildcards = true)
    if (!preview.isValid) {
      _uiState.update {
        it.copy(
          searchState = it.searchState.copy(
            query = query,
            searchMode = mode,
            isHex = mode == SearchMode.HEX_PATTERN,
            matches = emptyList(),
            activeIndex = -1,
          ),
          uiMessage = if (showStatusToast) {
            UiMessage(preview.errorMessage ?: "Invalid search pattern", isError = true)
          } else {
            it.uiMessage
          }
        )
      }
      return emptyList()
    }

    val matches = BinaryFindReplaceEngine.findMatches(data, query, sharedKind).map { m ->
      SearchMatchItem(
        offset = m.offset,
        length = m.length,
        hexPreview = m.hexPreview,
        asciiPreview = m.asciiPreview,
      )
    }

    val activeIdx = if (matches.isEmpty()) {
      -1
    } else if (preferredOffset != null) {
      matches.indexOfFirst { it.offset >= preferredOffset }.let { idx -> if (idx >= 0) idx else 0 }
    } else {
      0
    }

    _uiState.update {
      it.copy(
        searchState = it.searchState.copy(
          query = query,
          searchMode = mode,
          isHex = mode == SearchMode.HEX_PATTERN,
          matches = matches,
          activeIndex = activeIdx,
        ),
        uiMessage = if (showStatusToast) {
          if (matches.isEmpty()) UiMessage("No matches found for '$query'") else UiMessage("Found ${matches.size} match(es)")
        } else {
          it.uiMessage
        },
      )
    }

    if (autoSelectOffset && activeIdx in matches.indices) {
      selectOffset(matches[activeIdx].offset)
    }
    return matches
  }

  fun nextMatch() {
    val s = _uiState.value.searchState
    if (s.matches.isEmpty()) return
    val nextIdx = (s.activeIndex + 1) % s.matches.size
    _uiState.update { it.copy(searchState = s.copy(activeIndex = nextIdx)) }
    selectOffset(s.matches[nextIdx].offset)
  }

  fun prevMatch() {
    val s = _uiState.value.searchState
    if (s.matches.isEmpty()) return
    val prevIdx = if (s.activeIndex - 1 < 0) s.matches.size - 1 else s.activeIndex - 1
    _uiState.update { it.copy(searchState = s.copy(activeIndex = prevIdx)) }
    selectOffset(s.matches[prevIdx].offset)
  }

  fun replace(searchQuery: String, replaceQuery: String, isHex: Boolean, replaceAll: Boolean) {
    val mode = if (isHex) SearchMode.HEX_PATTERN else SearchMode.ASCII_CASE_INSENSITIVE
    replace(
      searchQuery = searchQuery,
      replaceQuery = replaceQuery,
      searchMode = mode,
      replaceIsHex = isHex,
      replaceAll = replaceAll,
    )
  }

  fun replace(
    searchQuery: String,
    replaceQuery: String,
    searchMode: SearchMode,
    replaceIsHex: Boolean,
    replaceAll: Boolean,
  ) {
    if (searchQuery.isBlank()) {
      showMessage("Enter a hex or ASCII sequence to find", isError = true)
      return
    }

    val replacementBytes = if (replaceIsHex) {
      BinaryFindReplaceEngine.parseHexExact(replaceQuery)
    } else {
      replaceQuery.toByteArray(Charsets.UTF_8)
    }

    if (replacementBytes == null || replacementBytes.isEmpty()) {
      showMessage(
        if (replaceIsHex) "Invalid replacement hex bytes (e.g. 4E 4F 50)" else "Enter replacement ASCII bytes",
        isError = true
      )
      return
    }

    _uiState.update {
      it.copy(
        searchState = it.searchState.copy(
          replaceQuery = replaceQuery,
          replaceIsHex = replaceIsHex,
        )
      )
    }

    // Ensure matches are synchronized with the requested search query and mode
    val existingState = _uiState.value.searchState
    val matches = if (existingState.query != searchQuery || existingState.searchMode != searchMode) {
      executeSearch(searchQuery, searchMode, autoSelectOffset = false, showStatusToast = false)
    } else {
      existingState.matches
    }

    if (matches.isEmpty()) {
      showMessage("No matches found for '$searchQuery'", isError = true)
      return
    }

    val current = _uiState.value.document.data
    pushUndo(current)

    val replaceHex = replacementBytes.joinToString(" ") { "%02X".format(Locale.US, it.toInt() and 0xFF) }

    if (replaceAll) {
      val result = BinaryFindReplaceEngine.replaceAll(
        data = current,
        matches = matches.map { it.toSharedMatch() },
        replacementBytes = replacementBytes,
      )
      if (result.replacedCount == 0) {
        showMessage("No non-overlapping matches to replace", isError = true)
        return
      }

      val findPreview = BinaryFindReplaceEngine.previewInput(searchQuery, searchMode.toSharedKind(), allowWildcards = true)
      if (findPreview.concreteBytes != null) {
        val findHex = findPreview.concreteBytes!!.joinToString(" ") { "%02X".format(Locale.US, it.toInt() and 0xFF) }
        recordMacroStep(MacroStep.FindReplaceBytes(findHex, replaceHex, replaceAll = true))
      } else {
        recordMacroStep(MacroStep.WriteBytes(result.firstReplacedOffset, replaceHex))
      }
      recordSnapshotAuto("Replace All (${searchQuery.take(18)})")
      applyNewData(result.updatedData, isModified = true)

      // Refresh search matches quietly so state stays synced without stale offsets
      executeSearch(
        query = searchQuery,
        mode = searchMode,
        autoSelectOffset = false,
        showStatusToast = false,
        preferredOffset = result.firstReplacedOffset,
      )
      if (result.updatedData.isNotEmpty()) {
        selectOffset(result.firstReplacedOffset.coerceIn(0, result.updatedData.lastIndex))
      }
      showMessage("Replaced ${result.replacedCount} occurrence(s)")
    } else {
      val activeIdx = _uiState.value.searchState.activeIndex.coerceIn(0, matches.lastIndex)
      val match = matches[activeIdx]
      val result = BinaryFindReplaceEngine.replaceSingle(
        data = current,
        match = match.toSharedMatch(),
        replacementBytes = replacementBytes,
      )

      recordMacroStep(MacroStep.WriteBytes(match.offset, replaceHex))
      applyNewData(result.updatedData, isModified = true)

      val remaining = executeSearch(
        query = searchQuery,
        mode = searchMode,
        autoSelectOffset = false,
        showStatusToast = false,
        preferredOffset = result.nextCursorOffset,
      )
      val nextIdx = _uiState.value.searchState.activeIndex
      if (nextIdx in remaining.indices) {
        selectOffset(remaining[nextIdx].offset)
      } else if (result.updatedData.isNotEmpty()) {
        selectOffset(match.offset.coerceIn(0, result.updatedData.lastIndex))
      }
      val suffix = if (remaining.isNotEmpty()) " (${remaining.size} remaining)" else " (no more matches)"
      showMessage("Replaced match at 0x%04X$suffix".format(Locale.US, match.offset))
    }
  }

  // --- HUMAN INTERACTION & CONVERSION TOOLS ---

  fun convertBinaryToHumanSummary(): String {
    val doc = _uiState.value.document
    val sigs = _uiState.value.detectedSignatures
    val strings = _uiState.value.extractedStrings
    val struct = _uiState.value.activeStructure
    val stats = _uiState.value.stats

    val sb = StringBuilder()
    sb.append("FILE SUMMARY: ${doc.fileName}\n")
    sb.append("Size: ${doc.data.size} bytes (${doc.data.size / 1024.0} KB)\n")

    val fileTypeDesc = if (sigs.isNotEmpty()) {
      sigs.joinToString(", ") { "${it.name} (${it.category})" }
    } else if (doc.fileName.endsWith(".hpt", ignoreCase = true)) {
      "HP Tuners Vehicle Calibration Container"
    } else {
      "Raw Binary / Firmware Image"
    }
    sb.append("Identified Type: $fileTypeDesc\n")
    if (stats != null) {
      sb.append("Entropy: %.2f / 8.0 (%s)\n".format(stats.entropy, if (stats.entropy > 7.2) "Encrypted or Compressed" else "Structured Code/Data"))
      sb.append("CRC32: %s | SHA-256: %s\n".format(stats.crc32Hex, stats.sha256Hex.take(16) + "..."))
    }

    if (struct != null && struct.fields.isNotEmpty()) {
      sb.append("\nINTERPRETED FIELDS:\n")
      struct.fields.forEach { field ->
        sb.append(" • %s (0x%04X): %s\n".format(field.definition.name, field.offset, field.humanReadableValue))
      }
    }

    if (strings.isNotEmpty()) {
      sb.append("\nREADABLE TEXT LABELS (First 10):\n")
      strings.take(10).forEach { str ->
        sb.append(" • 0x%04X: \"%s\"\n".format(str.offset, str.text))
      }
    }

    return sb.toString()
  }

  fun convertBinaryToHumanJson(): String {
    val doc = _uiState.value.document
    val struct = _uiState.value.activeStructure
    val strings = _uiState.value.extractedStrings
    val stats = _uiState.value.stats

    val sb = StringBuilder()
    sb.append("{\n")
    sb.append("  \"fileName\": \"${doc.fileName}\",\n")
    sb.append("  \"fileSizeBytes\": ${doc.data.size},\n")
    sb.append("  \"isModified\": ${doc.isModified},\n")
    if (stats != null) {
      sb.append("  \"crc32\": \"${stats.crc32Hex}\",\n")
      sb.append("  \"entropy\": %.3f,\n".format(stats.entropy))
    }
    sb.append("  \"fields\": [\n")
    if (struct != null) {
      struct.fields.forEachIndexed { i, f ->
        sb.append("    {\n")
        sb.append("      \"name\": \"${f.definition.name}\",\n")
        sb.append("      \"offset\": ${f.offset},\n")
        sb.append("      \"type\": \"${f.definition.type.name}\",\n")
        val escapedVal = f.humanReadableValue.replace("\"", "\\\"")
        sb.append("      \"value\": \"$escapedVal\"\n")
        sb.append("    }${if (i < struct.fields.size - 1) "," else ""}\n")
      }
    }
    sb.append("  ],\n")
    sb.append("  \"extractedStrings\": [\n")
    strings.take(20).forEachIndexed { i, s ->
      val escaped = s.text.replace("\"", "\\\"").replace("\n", "\\n")
      sb.append("    {\"offset\": ${s.offset}, \"text\": \"$escaped\"}${if (i < minOf(20, strings.size) - 1) "," else ""}\n")
    }
    sb.append("  ]\n")
    sb.append("}\n")
    return sb.toString()
  }

  fun updateFieldDirectly(offset: Int, type: com.example.model.StructFieldType, customLength: Int, newHumanValue: String) {
    val encoded = StructureDetector.encodeValue(type, customLength, newHumanValue)
    if (encoded == null) {
      showMessage("Invalid format for value: $newHumanValue", isError = true)
      return
    }
    val current = _uiState.value.document.data
    if (offset + encoded.size > current.size) {
      showMessage("Value exceeds file boundary", isError = true)
      return
    }
    pushUndo(current)
    val updated = current.clone()
    System.arraycopy(encoded, 0, updated, offset, encoded.size)
    applyNewData(updated, isModified = true)
    showMessage("Updated field to '$newHumanValue'")
  }

  fun generateExportString(format: ExportFormat): String {
    val data = _uiState.value.document.data
    val name = _uiState.value.document.fileName.substringBeforeLast(".").replace(Regex("[^a-zA-Z0-9_]"), "_")

    return when (format) {
      ExportFormat.C_ARRAY -> {
        val sb = StringBuilder()
        sb.append("// Exported from HexBin Editor (${data.size} bytes)\n")
        sb.append("const uint8_t ${name}_data[${data.size}] = {\n  ")
        for (i in data.indices) {
          sb.append("0x%02X".format(data[i].toInt() and 0xFF))
          if (i != data.size - 1) {
            sb.append(", ")
            if ((i + 1) % 12 == 0) sb.append("\n  ")
          }
        }
        sb.append("\n};\n")
        sb.toString()
      }
      ExportFormat.HEX_STRING -> {
        data.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
      }
      ExportFormat.HEX_DUMP -> {
        val sb = StringBuilder()
        for (i in data.indices step 16) {
          sb.append("%08X:  ".format(i))
          for (j in 0 until 16) {
            if (i + j < data.size) {
              sb.append("%02X ".format(data[i + j].toInt() and 0xFF))
            } else {
              sb.append("   ")
            }
            if (j == 7) sb.append(" ")
          }
          sb.append(" |")
          for (j in 0 until 16) {
            if (i + j < data.size) {
              val u = data[i + j].toInt() and 0xFF
              sb.append(if (u in 32..126) u.toChar() else '.')
            }
          }
          sb.append("|\n")
        }
        sb.toString()
      }
      ExportFormat.BASE64 -> Base64.encodeToString(data, Base64.DEFAULT)
      ExportFormat.ASSEMBLY -> {
        val sb = StringBuilder()
        sb.append("; Binary export (${data.size} bytes)\n${name}_bin:\n")
        for (i in data.indices step 8) {
          sb.append("  .byte ")
          val row = (0 until 8).mapNotNull { if (i + it < data.size) "0x%02X".format(data[i + it].toInt() and 0xFF) else null }
          sb.append(row.joinToString(", ")).append("\n")
        }
        sb.toString()
      }
    }
  }

  fun exportToCacheFile(context: Context): File {
    val doc = _uiState.value.document
    val exportDir = File(context.cacheDir, "bin_exports")
    if (!exportDir.exists()) exportDir.mkdirs()
    val file = File(exportDir, doc.fileName)
    FileOutputStream(file).use { it.write(doc.data) }
    return file
  }

  fun convertHptToBin() {
    val current = _uiState.value.document.data
    val result = HptConverter.convertHptToBin(current)
    if (result.success) {
      pushUndo(current)
      val newName = _uiState.value.document.fileName.replace(Regex("\\.hpt$", RegexOption.IGNORE_CASE), "") + ".bin"
      applyDataUpdate(result.convertedData, fileName = newName, uri = null, isModified = true)
      showMessage(result.message)
    } else {
      showMessage(result.message, isError = true)
    }
  }

  fun convertBinToHpt(controller: String, osId: String, vin: String) {
    val current = _uiState.value.document.data
    val result = HptConverter.convertBinToHpt(current, controller, osId, vin)
    if (result.success) {
      pushUndo(current)
      val newName = _uiState.value.document.fileName.replace(Regex("\\.bin$", RegexOption.IGNORE_CASE), "") + ".hpt"
      applyDataUpdate(result.convertedData, fileName = newName, uri = null, isModified = true)
      showMessage(result.message)
    } else {
      showMessage(result.message, isError = true)
    }
  }

  // --- BOOKMARKS MANAGEMENT ---

  fun addBookmark(offset: Int, label: String, note: String = "") {
    val bm = FileBookmark(offset = offset, label = label, note = note)
    val updated = _uiState.value.bookmarks.filter { it.offset != offset } + bm
    _uiState.update { it.copy(bookmarks = updated) }
    showMessage("Bookmark saved for 0x%04X: $label".format(offset))

    val currentSettings = _uiState.value.settings
    val ctx = appContext
    if (ctx != null && currentSettings.cloudSyncEnabled && currentSettings.syncBookmarksToCloud && _uiState.value.cloudUserEmail != null) {
      viewModelScope.launch {
        runCatching {
          CloudSyncManager(ctx).syncBookmark(_uiState.value.document.fileName, offset, label, note)
        }
      }
    }
  }

  fun removeBookmark(offset: Int) {
    val updated = _uiState.value.bookmarks.filter { it.offset != offset }
    _uiState.update { it.copy(bookmarks = updated) }
    showMessage("Removed bookmark at 0x%04X".format(offset))
  }

  // --- TUNERPRO XDF CALIBRATION ENGINE ---

  fun selectXdfProfile(profile: XdfProfile) {
    val populated = TunerProXdfEngine.populateProfile(profile, _uiState.value.document.data)
    _uiState.update {
      it.copy(
        activeXdfProfile = populated,
        selectedXdfTableId = populated.tables.firstOrNull()?.id
      )
    }
    showMessage("Applied TunerPro definition: ${profile.name}")
  }

  fun selectXdfTable(tableId: String?) {
    _uiState.update { it.copy(selectedXdfTableId = tableId) }
  }

  fun importXdfXml(xmlText: String) {
    val parsed = TunerProXdfEngine.parseXdfXml(xmlText)
    val populated = TunerProXdfEngine.populateProfile(parsed, _uiState.value.document.data)
    _uiState.update {
      it.copy(
        availableXdfProfiles = it.availableXdfProfiles + populated,
        activeXdfProfile = populated
      )
    }
    showMessage("Imported TunerPro XDF: ${populated.name} (${populated.scalars.size} scalars, ${populated.flags.size} flags)")
  }

  fun updateXdfScalar(scalar: XdfScalar, newHumanValue: Double) {
    val profile = _uiState.value.activeXdfProfile ?: return
    val current = _uiState.value.document.data
    pushUndo(current)
    val updatedData = TunerProXdfEngine.updateScalarInBinary(current, profile, scalar, newHumanValue)
    applyNewData(updatedData, isModified = true)
    showMessage("Updated scalar '${scalar.title}' to %.2f %s".format(newHumanValue, scalar.units))
  }

  fun toggleXdfFlag(flag: XdfFlag, enable: Boolean) {
    val profile = _uiState.value.activeXdfProfile ?: return
    val current = _uiState.value.document.data
    pushUndo(current)
    val updatedData = TunerProXdfEngine.updateFlagInBinary(current, profile, flag, enable)
    applyNewData(updatedData, isModified = true)
    val status = if (enable) "Enabled" else "Disabled"
    showMessage("$status switch '${flag.title}'")
  }

  fun updateXdfTableCell(table: XdfTable, row: Int, col: Int, newHumanValue: Double) {
    val profile = _uiState.value.activeXdfProfile ?: return
    val current = _uiState.value.document.data
    pushUndo(current)
    val updatedData = TunerProXdfEngine.updateTableCellInBinary(current, profile, table, row, col, newHumanValue)
    applyNewData(updatedData, isModified = true)
    showMessage("Updated ${table.title} cell [$row, $col] to %.2f".format(newHumanValue))
  }

  fun applyTableOperation(
    tableStartOffset: Int,
    rows: Int,
    cols: Int,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    operand: Double = 0.0,
  ) {
    val current = _uiState.value.document.data
    if (current.isEmpty()) return
    pushUndo(current)
    recordSnapshotAuto("Before ${mode.label}")
    val updated = TableMathEngine.applyOperation(
      data = current,
      tableStartOffset = tableStartOffset,
      rows = rows,
      cols = cols,
      selection = selection,
      mode = mode,
      operand = operand
    )
    recordMacroStep(MacroStep.TableOperation(tableStartOffset, rows, cols, selection, mode, operand))
    applyNewData(updated, isModified = true)
    showMessage("${mode.label} applied across ${selection.cellCount} cell(s)")
  }

  fun applyXdfTableOperation(
    table: XdfTable,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    operand: Double = 0.0,
  ) {
    val profile = _uiState.value.activeXdfProfile ?: return
    val current = _uiState.value.document.data
    if (current.isEmpty()) return
    pushUndo(current)
    val updated = TableMathEngine.applyXdfTableOperation(
      data = current,
      profile = profile,
      table = table,
      selection = selection,
      mode = mode,
      operand = operand
    )
    val absTableOffset = table.address + profile.baseOffset
    recordMacroStep(MacroStep.TableOperation(absTableOffset, table.rows, table.cols, selection, mode, operand))
    recordSnapshotAuto("XDF ${table.title.take(24)} (${mode.label})")
    applyNewData(updated, isModified = true)
    showMessage("${mode.label} applied to ${table.title} (${selection.cellCount} cells)")
  }

  fun applyCustomInterpolation(
    tableStartOffset: Int,
    rows: Int,
    cols: Int,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    customCorners: InterpolationCorners?,
    useAxisWeighting: Boolean,
    rowAxisValues: List<Double> = emptyList(),
    colAxisValues: List<Double> = emptyList(),
  ) {
    val current = _uiState.value.document.data
    if (current.isEmpty()) return
    pushUndo(current)
    val updated = TableMathEngine.applyInterpolatedValuesToBinary(
      data = current,
      tableStartOffset = tableStartOffset,
      rows = rows,
      cols = cols,
      selection = selection,
      mode = mode,
      customCorners = customCorners,
      rowAxisValues = rowAxisValues,
      colAxisValues = colAxisValues,
      useAxisWeighting = useAxisWeighting,
    )
    applyNewData(updated, isModified = true)
    setTableSelection(selection)
    val weightNote = if (useAxisWeighting) " (axis-weighted)" else ""
    showMessage("${mode.label}$weightNote applied across ${selection.cellCount} cells")
  }

  fun applyXdfCustomInterpolation(
    table: XdfTable,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    customCorners: InterpolationCorners?,
    useAxisWeighting: Boolean,
  ) {
    val profile = _uiState.value.activeXdfProfile ?: return
    val current = _uiState.value.document.data
    if (current.isEmpty()) return
    pushUndo(current)
    val updated = TableMathEngine.applyInterpolatedValuesToXdf(
      data = current,
      profile = profile,
      table = table,
      selection = selection,
      mode = mode,
      customCorners = customCorners,
      useAxisWeighting = useAxisWeighting,
    )
    applyNewData(updated, isModified = true)
    setTableSelection(selection)
    val weightNote = if (useAxisWeighting) " (axis-weighted)" else ""
    showMessage("${mode.label}$weightNote applied to ${table.title} (${selection.cellCount} cells)")
  }

  fun updateProfileTableCell(profile: XdfProfile, table: XdfTable, row: Int, col: Int, newHumanValue: Double) {
    val current = _uiState.value.document.data
    if (current.isEmpty()) return
    pushUndo(current)
    val updatedData = TunerProXdfEngine.updateTableCellInBinary(current, profile, table, row, col, newHumanValue)
    applyNewData(updatedData, isModified = true)
    showMessage("Updated ${table.title} cell [$row, $col] to %.2f".format(newHumanValue))
  }

  fun applyProfileTableOperation(
    profile: XdfProfile,
    table: XdfTable,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    operand: Double = 0.0,
  ) {
    val current = _uiState.value.document.data
    if (current.isEmpty()) return
    pushUndo(current)
    val updated = TableMathEngine.applyXdfTableOperation(
      data = current,
      profile = profile,
      table = table,
      selection = selection,
      mode = mode,
      operand = operand,
    )
    val absTableOffset = table.address + profile.baseOffset
    recordMacroStep(MacroStep.TableOperation(absTableOffset, table.rows, table.cols, selection, mode, operand))
    recordSnapshotAuto("Window ${table.title.take(24)} (${mode.label})")
    applyNewData(updated, isModified = true)
    showMessage("${mode.label} applied to ${table.title} (${selection.cellCount} cells)")
  }

  fun applyProfileTableCustomInterpolation(
    profile: XdfProfile,
    table: XdfTable,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    customCorners: InterpolationCorners?,
    useAxisWeighting: Boolean,
  ) {
    val current = _uiState.value.document.data
    if (current.isEmpty()) return
    pushUndo(current)
    val updated = TableMathEngine.applyInterpolatedValuesToXdf(
      data = current,
      profile = profile,
      table = table,
      selection = selection,
      mode = mode,
      customCorners = customCorners,
      useAxisWeighting = useAxisWeighting,
    )
    applyNewData(updated, isModified = true)
    setTableSelection(selection)
    val weightNote = if (useAxisWeighting) " (axis-weighted)" else ""
    showMessage("${mode.label}$weightNote applied to ${table.title} (${selection.cellCount} cells)")
  }

  fun snapshotBaselineHashes() {
    val stats = _uiState.value.stats ?: return
    val currentData = _uiState.value.document.data.clone()
    _uiState.update {
      it.copy(
        baselineMd5Hex = stats.md5Hex,
        baselineSha256Hex = stats.sha256Hex,
        originalBaselineData = currentData,
        winOlsProjectMaps = it.winOlsProjectMaps.map { m -> m.copy(isModifiedFromBaseline = false) },
        winOlsPotentialMaps = it.winOlsPotentialMaps.map { m -> m.copy(isModifiedFromBaseline = false) },
        uiMessage = UiMessage("Integrity & WinOLS Original baseline updated")
      )
    }
  }

  // --- WINOLS ECU CALIBRATION STUDIO ACTIONS ---

  fun setWinOlsWordFormat(format: WinOlsWordFormat) {
    _uiState.update { it.copy(winOlsWordFormat = format) }
  }

  fun setWinOlsDiffMode(mode: WinOlsDiffDisplayMode) {
    _uiState.update { it.copy(winOlsDiffMode = mode) }
  }

  fun setWinOlsEcuFamily(family: EcuFamily) {
    val evals = ChecksumFixer.evaluateEcuSuite(_uiState.value.document.data, family)
    _uiState.update {
      it.copy(
        detectedEcuFamily = family,
        winOlsEcuChecksums = evals,
        uiMessage = UiMessage("Switched ECU Checksum Family to ${family.label}")
      )
    }
  }

  fun adjustWinOlsColumnsPerRow(delta: Int) {
    val updated = (_uiState.value.winOlsColumnsPerRow + delta).coerceIn(4, 32)
    _uiState.update { it.copy(winOlsColumnsPerRow = updated) }
  }

  fun scanWinOlsPotentialMaps() {
    if (_uiState.value.isScanningPotentialMaps) return
    val bytes = _uiState.value.document.data
    val baseline = _uiState.value.originalBaselineData
    _uiState.update { it.copy(isScanningPotentialMaps = true) }
    viewModelScope.launch(Dispatchers.Default) {
      val discovered = WinOlsEngine.scanPotentialMaps(bytes, baseline)
      _uiState.update {
        it.copy(
          isScanningPotentialMaps = false,
          winOlsPotentialMaps = discovered,
          selectedWinOlsMapId = discovered.firstOrNull()?.id ?: it.selectedWinOlsMapId,
          uiMessage = UiMessage(
            if (discovered.isNotEmpty()) "Potential Maps Scan: found ${discovered.size} map candidate(s)"
            else "Potential Maps Scan: no new descriptors detected"
          )
        )
      }
    }
  }

  fun promotePotentialMap(mapId: String, customFolder: String = "My Calibration Maps") {
    val candidate = _uiState.value.winOlsPotentialMaps.find { it.id == mapId } ?: return
    val promoted = candidate.copy(
      id = "my_${candidate.id}",
      folder = customFolder,
      isPotentialMap = false,
      discoveryMethod = "Promoted from Potential Scan"
    )
    _uiState.update { state ->
      val dedupedProject = state.winOlsProjectMaps.filterNot { it.address == promoted.address && it.rows == promoted.rows && it.cols == promoted.cols } + promoted
      val remainingPotential = state.winOlsPotentialMaps.filterNot { it.id == mapId }
      state.copy(
        winOlsProjectMaps = dedupedProject,
        winOlsPotentialMaps = remainingPotential,
        selectedWinOlsMapId = promoted.id,
        uiMessage = UiMessage("Promoted '${promoted.name}' to '$customFolder'")
      )
    }
  }

  fun selectWinOlsMap(mapId: String?) {
    val map = (_uiState.value.winOlsProjectMaps + _uiState.value.winOlsPotentialMaps).find { it.id == mapId }
    _uiState.update { state ->
      state.copy(
        selectedWinOlsMapId = mapId,
        winOlsColumnsPerRow = map?.cols?.coerceIn(4, 32) ?: state.winOlsColumnsPerRow,
        winOlsWordFormat = map?.wordFormat ?: state.winOlsWordFormat,
      )
    }
    if (map != null) {
      selectOffset(map.address)
    }
  }

  fun updateWinOlsWordAtOffset(offset: Int, rawNumericValue: Double) {
    val current = _uiState.value.document.data
    val fmt = _uiState.value.winOlsWordFormat
    if (offset < 0 || offset + fmt.byteSize > current.size) return
    pushUndo(current)
    val updated = WinOlsEngine.writeWordRaw(current, offset, fmt, rawNumericValue)
    applyNewData(updated, isModified = true)
    showMessage("Updated ${fmt.shortLabel} @ 0x%04X".format(offset))
  }

  fun revertWinOlsOffsetToOriginal(offset: Int) {
    val current = _uiState.value.document.data
    val orig = _uiState.value.originalBaselineData
    val fmt = _uiState.value.winOlsWordFormat
    val len = fmt.byteSize
    if (offset < 0 || offset + len > current.size || offset + len > orig.size) return
    pushUndo(current)
    val updated = current.clone()
    System.arraycopy(orig, offset, updated, offset, len)
    applyNewData(updated, isModified = true)
    showMessage("Reverted 0x%04X ($len B) to Original baseline".format(offset))
  }

  fun jumpToNextWinOlsDiff() {
    val current = _uiState.value.document.data
    val orig = _uiState.value.originalBaselineData
    val step = _uiState.value.winOlsWordFormat.byteSize
    val nextOff = WinOlsEngine.findNextDiffOffset(orig, current, _uiState.value.selectedOffset, step)
    if (nextOff != null) {
      selectOffset(nextOff)
      showMessage("Next Diff @ 0x%04X".format(nextOff))
    } else {
      showMessage("No differences vs Original baseline")
    }
  }

  fun jumpToPrevWinOlsDiff() {
    val current = _uiState.value.document.data
    val orig = _uiState.value.originalBaselineData
    val step = _uiState.value.winOlsWordFormat.byteSize
    val prevOff = WinOlsEngine.findPrevDiffOffset(orig, current, _uiState.value.selectedOffset, step)
    if (prevOff != null) {
      selectOffset(prevOff)
      showMessage("Prev Diff @ 0x%04X".format(prevOff))
    } else {
      showMessage("No differences vs Original baseline")
    }
  }

  fun importWinOlsMapPack(fileName: String, rawBytes: ByteArray) {
    val current = _uiState.value.document.data
    val baseline = _uiState.value.originalBaselineData
    val pack = WinOlsEngine.parseMapPackFile(fileName, rawBytes, _uiState.value.detectedEcuFamily)
    if (pack.maps.isEmpty()) {
      showMessage(pack.importNotice ?: "No maps imported from $fileName", isError = true)
      return
    }
    val marked = pack.maps.map { m ->
      m.copy(isModifiedFromBaseline = WinOlsEngine.isRangeModified(baseline, current, m.address, m.totalByteLength))
    }
    _uiState.update { state ->
      state.copy(
        winOlsProjectMaps = (state.winOlsProjectMaps + marked).distinctBy { "${it.address}_${it.rows}_${it.cols}" },
        selectedWinOlsMapId = marked.firstOrNull()?.id ?: state.selectedWinOlsMapId,
        uiMessage = UiMessage("Imported ${marked.size} maps from MapPack '$fileName'")
      )
    }
  }

  fun exportWinOlsMapPackCsv(): Pair<String, String> {
    val maps = (_uiState.value.winOlsProjectMaps + _uiState.value.winOlsPotentialMaps)
    val csv = WinOlsEngine.exportMapPackCsv(maps)
    val baseName = _uiState.value.document.fileName.substringBeforeLast(".").ifBlank { "winols_project" }
    return "${baseName}_mappack.csv" to csv
  }

  fun applyWinOlsEcuChecksumFix(rules: List<ChecksumRule>) {
    if (rules.isEmpty()) return
    val current = _uiState.value.document.data
    pushUndo(current)
    recordSnapshotAuto("Before ECU Checksum Repair")
    val fixed = ChecksumFixer.fixAllChecksums(current, rules)
    recordMacroStep(MacroStep.FixEcuChecksums(_uiState.value.detectedEcuFamily))
    applyNewData(fixed, isModified = true)
    showMessage("Repaired ${rules.size} ${_uiState.value.detectedEcuFamily.shortLabel} checksum block(s)")
  }

  fun repairAllCurrentChecksums() {
    val current = _uiState.value.document.data
    if (current.isEmpty()) return
    pushUndo(current)
    recordSnapshotAuto("Before Auto-Fix Checksums")
    val (repaired, postReport) = ChecksumManager.shared.verifyAndRepairBinary(
      data = current,
      ecuFamilyOverride = _uiState.value.detectedEcuFamily,
      fileName = _uiState.value.document.fileName,
    )
    recordMacroStep(MacroStep.FixEcuChecksums(_uiState.value.detectedEcuFamily))
    applyNewData(repaired, isModified = true)
    showMessage("ChecksumManager verified & repaired ${postReport.verifiedBlockCount} block(s) • CRC32 ${postReport.crc32Hex}")
  }

  // --- PARAMETER INDEXING, PRESETS, VERSIONING SNAPSHOTS & MACRO RECORDER ---

  fun indexAllSupportedParameters() {
    val state = _uiState.value
    val data = state.document.data
    val baseline = state.originalBaselineData
    val discovered = WinOlsEngine.scanPotentialMaps(data, baseline)
    val mergedPotential = (state.winOlsPotentialMaps + discovered)
      .distinctBy { "${it.address}_${it.rows}_${it.cols}" }
    val fullIndex = ParameterIndexEngine.buildFullParameterIndex(
      data = data,
      activeXdfProfile = state.activeXdfProfile,
      availableXdfProfiles = state.availableXdfProfiles,
      projectMaps = state.winOlsProjectMaps,
      potentialMaps = mergedPotential,
      activeStructure = state.activeStructure,
      extractedStrings = state.extractedStrings,
    )
    _uiState.update {
      it.copy(
        winOlsPotentialMaps = mergedPotential,
        indexedParameters = fullIndex,
        uiMessage = UiMessage("Indexed ${fullIndex.size} supported parameters across XDF, WinOLS, EFILive & HP Tuners")
      )
    }
  }

  fun setTableUnitMode(mode: PhysicalUnitMode) {
    _uiState.update { it.copy(tableUnitMode = mode) }
  }

  fun saveCalibrationPreset(name: String, rows: Int, cols: Int, mode: PhysicalUnitMode) {
    if (name.isBlank()) return
    val newPreset = CalibrationMapPreset(
      id = "preset_user_${System.currentTimeMillis()}",
      name = name.trim(),
      description = "${rows}×${cols} ${mode.label}",
      rows = rows.coerceIn(1, 24),
      cols = cols.coerceIn(1, 24),
      unitMode = mode,
    )
    _uiState.update {
      it.copy(
        savedCalibrationPresets = it.savedCalibrationPresets + newPreset,
        uiMessage = UiMessage("Saved calibration preset '${newPreset.name}'")
      )
    }
  }

  fun applyCalibrationPreset(preset: CalibrationMapPreset) {
    _uiState.update {
      it.copy(
        tableUnitMode = preset.unitMode,
        tableSelection = TableSelectionRange(0, 0, (preset.rows - 1).coerceAtLeast(0), (preset.cols - 1).coerceAtLeast(0)),
        uiMessage = UiMessage("Applied preset '${preset.name}' (${preset.unitMode.label})")
      )
    }
  }

  fun createCalibrationSnapshot(note: String = "Manual Calibration Snapshot") {
    val current = _uiState.value.document.data
    val baseline = _uiState.value.originalBaselineData
    val crc = ChecksumManager.shared.computeCrc32Hex(current)
    val diffCount = current.indices.count { i -> i < baseline.size && current[i] != baseline[i] }
    val snap = CalibrationSnapshot(
      id = "snap_${System.currentTimeMillis()}_${_uiState.value.calibrationSnapshots.size}",
      timestampMs = System.currentTimeMillis(),
      note = note.ifBlank { "Snapshot #${_uiState.value.calibrationSnapshots.size + 1}" },
      crc32Hex = crc,
      bytesChangedFromBaseline = diffCount,
      data = current.clone(),
    )
    _uiState.update {
      it.copy(
        calibrationSnapshots = (listOf(snap) + it.calibrationSnapshots).take(20),
        uiMessage = UiMessage("Saved version snapshot '${snap.note}' (CRC32 $crc)")
      )
    }
  }

  private fun recordSnapshotAuto(note: String) {
    val current = _uiState.value.document.data
    val baseline = _uiState.value.originalBaselineData
    val crc = ChecksumManager.shared.computeCrc32Hex(current)
    val topExisting = _uiState.value.calibrationSnapshots.firstOrNull()
    if (topExisting?.crc32Hex == crc) return
    val diffCount = current.indices.count { i -> i < baseline.size && current[i] != baseline[i] }
    val snap = CalibrationSnapshot(
      id = "snap_${System.currentTimeMillis()}_${_uiState.value.calibrationSnapshots.size}",
      timestampMs = System.currentTimeMillis(),
      note = note,
      crc32Hex = crc,
      bytesChangedFromBaseline = diffCount,
      data = current.clone(),
    )
    _uiState.update {
      it.copy(calibrationSnapshots = (listOf(snap) + it.calibrationSnapshots).take(20))
    }
  }

  fun restoreCalibrationSnapshot(snapshotId: String) {
    val snap = _uiState.value.calibrationSnapshots.find { it.id == snapshotId } ?: return
    pushUndo(_uiState.value.document.data)
    applyNewData(snap.data.clone(), isModified = true)
    showMessage("Restored version '${snap.note}' (CRC32 ${snap.crc32Hex})")
  }

  fun startMacroRecording(name: String) {
    _uiState.update {
      it.copy(
        isRecordingMacro = true,
        activeRecordingName = name.ifBlank { "Recorded Macro ${it.savedMacroScripts.size + 1}" },
        recordedMacroSteps = emptyList(),
        uiMessage = UiMessage("Macro recording started — edits are now recorded")
      )
    }
  }

  fun stopAndSaveMacroRecording() {
    val state = _uiState.value
    if (!state.isRecordingMacro) return
    val steps = state.recordedMacroSteps
    val newScript = if (steps.isNotEmpty()) {
      MacroScript(
        id = "macro_user_${System.currentTimeMillis()}",
        name = state.activeRecordingName,
        description = "Recorded ${steps.size} step(s): ${steps.joinToString(" → ") { it.label }.take(100)}",
        steps = steps,
      )
    } else null

    _uiState.update {
      it.copy(
        isRecordingMacro = false,
        recordedMacroSteps = emptyList(),
        savedMacroScripts = if (newScript != null) it.savedMacroScripts + newScript else it.savedMacroScripts,
        uiMessage = UiMessage(
          if (newScript != null) "Saved macro '${newScript.name}' (${steps.size} steps)"
          else "Macro recording stopped (0 steps recorded)"
        )
      )
    }
  }

  private fun recordMacroStep(step: MacroStep) {
    if (_uiState.value.isRecordingMacro) {
      _uiState.update {
        it.copy(recordedMacroSteps = it.recordedMacroSteps + step)
      }
    }
  }

  fun runMacroScriptOnCurrentDocument(script: MacroScript) {
    val current = _uiState.value.document.data
    if (current.isEmpty()) return
    pushUndo(current)
    recordSnapshotAuto("Before Macro '${script.name}'")
    val result = MacroBatchEngine.executeMacroOnBinary(
      data = current,
      script = script,
      checksumManager = ChecksumManager.shared,
      fileName = _uiState.value.document.fileName,
    )
    applyNewData(result, isModified = true)
    showMessage("Executed macro '${script.name}' (${script.steps.size} steps)")
  }

  fun syncActiveWinOlsMapToXdfProfile(map: WinOlsMapEntry): String {
    val xdfTbl = map.toXdfTable()
    val currentProfile = _uiState.value.activeXdfProfile
    val targetProfile = if (currentProfile != null) {
      val updatedTables = currentProfile.tables.filterNot { it.id == xdfTbl.id } + xdfTbl
      TunerProXdfEngine.populateProfile(currentProfile.copy(tables = updatedTables), _uiState.value.document.data)
    } else {
      val custom = XdfProfile(
        id = "winols_dynamic",
        name = "WinOLS Active Maps",
        author = "WinOLS Studio",
        description = "Live maps promoted from WinOLS scanner & mappack",
        ecmFamily = _uiState.value.detectedEcuFamily.label,
        tables = listOf(xdfTbl),
      )
      TunerProXdfEngine.populateProfile(custom, _uiState.value.document.data)
    }
    _uiState.update { state ->
      val updatedAvailable = state.availableXdfProfiles.filterNot { it.id == targetProfile.id } + targetProfile
      state.copy(
        availableXdfProfiles = updatedAvailable,
        activeXdfProfile = targetProfile,
        selectedXdfTableId = xdfTbl.id,
      )
    }
    return xdfTbl.id
  }

  fun selectXdfScalar(index: Int) {
    val profile = _uiState.value.activeXdfProfile ?: return
    if (index in profile.scalars.indices) {
      val sc = profile.scalars[index]
      selectOffset(sc.address + profile.baseOffset)
      _uiState.update { it.copy(selectedXdfScalarIndex = index) }
    }
  }

  // --- UNIVERSAL EXPORT IN ANY FORMAT ---

  fun universalExport(format: SaveFormat): ExportResult {
    val doc = _uiState.value.document
    val profile = _uiState.value.activeXdfProfile
    val stats = _uiState.value.stats
    return UniversalExporter.export(format, doc.fileName, doc.data, profile, stats)
  }

  // --- CLOUD FIRESTORE SYNC & AUTHENTICATION ---

  fun signInWithGoogle(context: Context) {
    viewModelScope.launch {
      _uiState.update { it.copy(isCloudSyncing = true, proMemberErrorMessage = null) }
      val syncManager = CloudSyncManager(context)
      val result = syncManager.signInWithGoogle()
      result.onSuccess { user ->
        _uiState.update {
          it.copy(
            isCloudSyncing = false,
            cloudUserEmail = user.email ?: user.displayName ?: "Connected",
            isCurrentUserAdmin = syncManager.isCurrentUserVerifiedAdmin,
            uiMessage = UiMessage("Signed in with Google as ${user.email ?: "Account"}")
          )
        }
        startProMemberObservers(context.applicationContext)
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isCloudSyncing = false,
            uiMessage = UiMessage("Sign-in cancelled or failed: ${err.message ?: "Cancelled"}", isError = true)
          )
        }
      }
    }
  }

  private fun startProMemberObservers(context: Context) {
    proMemberObserverJob?.cancel()
    proRosterObserverJob?.cancel()
    val syncManager = CloudSyncManager(context.applicationContext)
    val user = syncManager.currentUser ?: return

    proMemberObserverJob = viewModelScope.launch {
      syncManager.observeOwnProMemberRecord()
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val rootMsg = (firestoreError ?: error).localizedMessage ?: "Failed to load Pro member profile"
          _uiState.update { it.copy(proMemberErrorMessage = rootMsg) }
        }
        .collect { record ->
          _uiState.update {
            it.copy(
              proMemberRecord = record,
              proMemberErrorMessage = null,
            )
          }
        }
    }

    if (syncManager.isCurrentUserVerifiedAdmin) {
      proRosterObserverJob = viewModelScope.launch {
        syncManager.observeAllProMembersForAdmin()
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootMsg = (firestoreError ?: error).localizedMessage ?: "Failed to load Pro roster"
            _uiState.update { it.copy(proMemberErrorMessage = rootMsg) }
          }
          .collect { roster ->
            _uiState.update { it.copy(proMemberRoster = roster) }
          }
      }
    } else {
      _uiState.update { it.copy(proMemberRoster = emptyList()) }
    }
  }

  fun syncProMemberAccount(context: Context, usernameInput: String) {
    val cleanUsername = usernameInput.trim()
    if (!CloudSyncManager.isValidProUsername(cleanUsername)) {
      showMessage("Username must be 3-30 chars (letters, digits, '_', '.', '-').", isError = true)
      return
    }
    val billing = _uiState.value.playBillingState
    val orderId = billing.purchaseOrderId
    val tokenHash = billing.purchaseTokenHash
    if (!billing.isProUnlocked || orderId.isNullOrBlank() || tokenHash.isNullOrBlank()) {
      showMessage(
        "Complete or restore the Google Play Pro unlock first to register your Pro member account.",
        isError = true
      )
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isProMemberSyncing = true, proMemberErrorMessage = null) }
      val syncManager = CloudSyncManager(context.applicationContext)
      if (syncManager.currentUser == null) {
        _uiState.update { it.copy(isProMemberSyncing = false) }
        showMessage("Sign in with Google first to save your Pro member record.", isError = true)
        return@launch
      }
      val res = syncManager.syncProMemberRecord(
        username = cleanUsername,
        orderId = orderId,
        purchaseTokenHash = tokenHash,
        purchasedAtMs = billing.purchaseTimeMs ?: System.currentTimeMillis(),
        productId = billing.productId,
      )
      res.onSuccess { saved ->
        _uiState.update {
          it.copy(
            isProMemberSyncing = false,
            proMemberRecord = saved,
            proMemberErrorMessage = null,
            uiMessage = UiMessage("Pro member '@${saved.username}' synced to Firestore database")
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isProMemberSyncing = false,
            proMemberErrorMessage = err.message,
            uiMessage = UiMessage("Pro member sync failed: ${err.message}", isError = true)
          )
        }
      }
    }
  }

  fun updateProMemberUsername(context: Context, usernameInput: String) {
    val cleanUsername = usernameInput.trim()
    if (!CloudSyncManager.isValidProUsername(cleanUsername)) {
      showMessage("Username must be 3-30 chars (letters, digits, '_', '.', '-').", isError = true)
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isProMemberSyncing = true, proMemberErrorMessage = null) }
      val res = CloudSyncManager(context.applicationContext).updateProMemberUsername(cleanUsername)
      res.onSuccess {
        _uiState.update {
          it.copy(
            isProMemberSyncing = false,
            proMemberRecord = it.proMemberRecord?.copy(username = cleanUsername),
            uiMessage = UiMessage("Updated Pro member handle to @$cleanUsername")
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isProMemberSyncing = false,
            proMemberErrorMessage = err.message,
            uiMessage = UiMessage("Username update failed: ${err.message}", isError = true)
          )
        }
      }
    }
  }

  fun deleteProMemberAccount(context: Context) {
    viewModelScope.launch {
      _uiState.update { it.copy(isProMemberSyncing = true, proMemberErrorMessage = null) }
      val res = CloudSyncManager(context.applicationContext).deleteOwnProMemberRecord()
      res.onSuccess {
        _uiState.update {
          it.copy(
            isProMemberSyncing = false,
            proMemberRecord = null,
            uiMessage = UiMessage("Deleted Pro member database record")
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isProMemberSyncing = false,
            proMemberErrorMessage = err.message,
            uiMessage = UiMessage("Failed to delete Pro member record: ${err.message}", isError = true)
          )
        }
      }
    }
  }

  fun syncActiveBinaryToCloud(context: Context, notes: String = "") {
    viewModelScope.launch {
      _uiState.update { it.copy(isCloudSyncing = true) }
      val syncManager = CloudSyncManager(context)
      val user = syncManager.currentUser
      if (user == null) {
        signInWithGoogle(context)
        return@launch
      }

      val doc = _uiState.value.document
      val stats = _uiState.value.stats
      val profile = if (_uiState.value.settings.syncXdfProfilesToCloud) _uiState.value.activeXdfProfile else null

      val res = syncManager.syncBinaryMetadata(doc.fileName, doc.data, stats, profile, notes)
      res.onSuccess {
        _uiState.update {
          it.copy(
            isCloudSyncing = false,
            settings = it.settings.copy(cloudSyncEnabled = true),
            uiMessage = UiMessage("Synced ${doc.fileName} to Firestore cloud successfully")
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isCloudSyncing = false,
            uiMessage = UiMessage("Cloud Sync failed: ${err.message}", isError = true)
          )
        }
      }
    }
  }

  fun signOutCloud(context: Context) {
    proMemberObserverJob?.cancel()
    proRosterObserverJob?.cancel()
    proMemberObserverJob = null
    proRosterObserverJob = null
    val syncManager = CloudSyncManager(context.applicationContext)
    viewModelScope.launch {
      syncManager.signOutSafely()
      _uiState.update {
        it.copy(
          cloudUserEmail = null,
          proMemberRecord = null,
          proMemberRoster = emptyList(),
          isCurrentUserAdmin = false,
          proMemberErrorMessage = null,
          uiMessage = UiMessage("Signed out of Google Cloud sync")
        )
      }
    }
  }

  // --- OBD-II DIAGNOSTICS, READINESS MONITORS & DTC CLEARING ---

  fun selectObdAdapter(adapterId: String) {
    _uiState.update { it.copy(selectedObdAdapterId = adapterId) }
  }

  fun refreshObdAdapters(context: Context? = appContext) {
    val liveUsb = if (context != null) DeviceManager.scanUsbDevices(context) else emptyList()
    val liveBt = if (context != null) DeviceManager.scanBluetoothDevices(context) else emptyList()
    val merged = (liveUsb + liveBt).distinctBy { it.id }
    _uiState.update { state ->
      val keepId = if (merged.any { it.id == state.selectedObdAdapterId }) {
        state.selectedObdAdapterId
      } else {
        merged.firstOrNull()?.id ?: ""
      }
      state.copy(
        obdAdapters = merged,
        selectedObdAdapterId = keepId,
        uiMessage = if (merged.isEmpty()) {
          UiMessage("No live USB OTG or paired Bluetooth OBD-II adapters found.", isError = true)
        } else {
          UiMessage("Detected ${merged.size} live hardware adapter(s) (${liveUsb.size} USB, ${liveBt.size} BT)")
        }
      )
    }
  }

  fun startObdBluetoothDiscovery(context: Context) {
    obdBtDiscoveryJob?.cancel()
    obdBtDiscoveryJob = viewModelScope.launch {
      _uiState.update { it.copy(isDiscoveringObdBt = true) }
      DeviceManager.discoverBluetoothDevicesFlow(context).collect { (discovered, stillScanning) ->
        _uiState.update { state ->
          val nonBt = state.obdAdapters.filter { it.type != DeviceConnectionType.BLUETOOTH }
          val merged = (nonBt + discovered).distinctBy { it.addressOrPath }
          val keepId = if (merged.any { it.id == state.selectedObdAdapterId }) {
            state.selectedObdAdapterId
          } else {
            merged.firstOrNull()?.id ?: ""
          }
          state.copy(
            obdAdapters = merged,
            selectedObdAdapterId = keepId,
            isDiscoveringObdBt = stillScanning,
          )
        }
      }
      _uiState.update { it.copy(isDiscoveringObdBt = false) }
    }
  }

  fun findAndAutoConnectObdxProVt(
    context: Context? = appContext,
    triggerBtDiscoveryIfUnfound: Boolean = true,
    silentIfNone: Boolean = false,
  ) {
    if (context == null) {
      if (!silentIfNone) {
        showMessage("Android context unavailable for OBDX Pro VT scan.", isError = true)
      }
      return
    }
    if (_uiState.value.isAutoConnectingObdx) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isAutoConnectingObdx = true,
          obdScanStageLabel = if (silentIfNone) it.obdScanStageLabel else "Searching USB OTG & Bluetooth for OBDX Pro VT..."
        )
      }
      val result = DeviceManager.findAndAutoConnectObdxProVt(context)
      _uiState.update { state ->
        val nextSelected = result.connectedDevice?.id
          ?: state.selectedObdAdapterId.takeIf { id -> result.foundDevices.any { it.id == id } }
          ?: result.foundDevices.firstOrNull()?.id
          ?: ""
        state.copy(
          isAutoConnectingObdx = false,
          obdAdapters = result.foundDevices,
          selectedObdAdapterId = nextSelected,
          obdxVerifiedConnected = result.isLiveConnected,
          obdxAutoConnectBanner = result.firmwareBanner,
          obdScanStageLabel = if (!silentIfNone || result.isLiveConnected) result.statusMessage else state.obdScanStageLabel,
          uiMessage = if (!silentIfNone || result.isLiveConnected) {
            UiMessage(result.statusMessage, isError = result.isError)
          } else {
            state.uiMessage
          }
        )
      }
      if (!result.isLiveConnected && triggerBtDiscoveryIfUnfound && result.foundDevices.isEmpty()) {
        startObdBluetoothDiscovery(context)
      }
    }
  }

  /**
   * Dedicated OBDX Pro VT workspace scan: auto-connects to OBDX Pro VT over USB OTG / BT SPP
   * if not yet handshaked, then scans SAE Modes 01/02/03/07/0A strictly over live hardware.
   */
  fun scanObdxDiagnostics(context: Context? = appContext): Job? {
    val ctx = context ?: appContext
    if (ctx == null) {
      showMessage("Android context unavailable for OBDX Pro VT diagnostics.", isError = true)
      return null
    }
    val state = _uiState.value
    if (state.isScanningObd || state.isAutoConnectingObdx) return null

    return viewModelScope.launch {
      var activeAdapter = state.obdAdapters.find { it.id == state.selectedObdAdapterId }
        ?: state.obdAdapters.firstOrNull { it.isPhysicalLiveDevice }

      if (!state.obdxVerifiedConnected || activeAdapter == null || !activeAdapter.isPhysicalLiveDevice) {
        _uiState.update {
          it.copy(
            isAutoConnectingObdx = true,
            isScanningObd = true,
            obdScanStageLabel = "Locating & handshaking OBDX Pro VT (USB OTG / Bluetooth SPP)..."
          )
        }
        val autoRes = DeviceManager.findAndAutoConnectObdxProVt(ctx)
        activeAdapter = autoRes.connectedDevice
          ?: autoRes.foundDevices.firstOrNull { it.isPhysicalLiveDevice }

        _uiState.update { st ->
          val nextSelected = activeAdapter?.id
            ?: st.selectedObdAdapterId.takeIf { id -> autoRes.foundDevices.any { it.id == id } }
            ?: autoRes.foundDevices.firstOrNull()?.id
            ?: ""
          st.copy(
            isAutoConnectingObdx = false,
            obdAdapters = autoRes.foundDevices,
            selectedObdAdapterId = nextSelected,
            obdxVerifiedConnected = autoRes.isLiveConnected,
            obdxAutoConnectBanner = autoRes.firmwareBanner,
            obdScanStageLabel = autoRes.statusMessage,
          )
        }

        if (!autoRes.isLiveConnected && (activeAdapter == null || !activeAdapter.isPhysicalLiveDevice)) {
          _uiState.update {
            it.copy(
              isScanningObd = false,
              obdReadResult = ObdReadResult(
                faults = emptyList(),
                milOn = false,
                rawFramesHex = emptyList(),
                protocolUsed = "OBDX Pro VT Offline",
                statusSummary = autoRes.statusMessage,
                isError = true,
              ),
              uiMessage = UiMessage(autoRes.statusMessage, isError = true)
            )
          }
          return@launch
        }
      } else {
        _uiState.update {
          it.copy(
            isScanningObd = true,
            obdScanStageLabel = "Scanning OBDX Pro VT (${activeAdapter.name})..."
          )
        }
      }

      val targetAdapter = activeAdapter!!
      val result = DeviceManager.readAllObdFaults(
        device = targetAdapter,
        context = ctx,
        onStage = { stage -> _uiState.update { it.copy(obdScanStageLabel = stage) } }
      )
      _uiState.update {
        it.copy(
          isScanningObd = false,
          isAutoConnectingObdx = false,
          obdScanStageLabel = result.statusSummary,
          obdReadResult = result,
          uiMessage = UiMessage(result.statusSummary, isError = result.isError)
        )
      }
    }
  }

  fun readAllObdFaults(context: Context? = appContext) {
    val state = _uiState.value
    if (state.isScanningObd) return
    val adapter = state.obdAdapters.find { it.id == state.selectedObdAdapterId } ?: state.obdAdapters.firstOrNull()
    if (adapter == null || !adapter.isPhysicalLiveDevice) {
      val msg = "No live USB OTG or Bluetooth OBD-II adapter connected. Attach hardware and tap Refresh USB/BT."
      _uiState.update {
        it.copy(
          obdScanStageLabel = msg,
          uiMessage = UiMessage(msg, isError = true)
        )
      }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isScanningObd = true,
          obdScanStageLabel = "Connecting to ${adapter.name}..."
        )
      }
      val result = DeviceManager.readAllObdFaults(
        device = adapter,
        context = context ?: appContext,
        onStage = { stage -> _uiState.update { it.copy(obdScanStageLabel = stage) } }
      )
      _uiState.update {
        it.copy(
          isScanningObd = false,
          obdScanStageLabel = result.statusSummary,
          obdReadResult = result,
          uiMessage = UiMessage(result.statusSummary, isError = result.isError)
        )
      }
    }
  }

  fun clearAllObdFaults(context: Context? = appContext) {
    val state = _uiState.value
    if (state.isScanningObd) return
    val adapter = state.obdAdapters.find { it.id == state.selectedObdAdapterId } ?: state.obdAdapters.firstOrNull()
    if (adapter == null || !adapter.isPhysicalLiveDevice) {
      val msg = "No live USB OTG or Bluetooth OBD-II adapter connected. Attach hardware and tap Refresh USB/BT."
      _uiState.update {
        it.copy(
          obdScanStageLabel = msg,
          uiMessage = UiMessage(msg, isError = true)
        )
      }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isScanningObd = true,
          obdScanStageLabel = "Preparing SAE Mode 04 + UDS 0x14 ClearDTC..."
        )
      }
      val clearRes = DeviceManager.clearAllObdFaults(
        device = adapter,
        context = context ?: appContext,
        onStage = { stage -> _uiState.update { it.copy(obdScanStageLabel = stage) } }
      )
      val postRead = if (clearRes.rawResponseHex.isNotBlank()) {
        DeviceManager.readAllObdFaults(
          device = adapter,
          context = context ?: appContext,
          onStage = { stage -> _uiState.update { it.copy(obdScanStageLabel = stage) } }
        )
      } else {
        null
      }
      _uiState.update {
        it.copy(
          isScanningObd = false,
          obdScanStageLabel = clearRes.message,
          obdClearResult = clearRes,
          obdReadResult = postRead ?: it.obdReadResult,
          uiMessage = UiMessage(clearRes.message, isError = !clearRes.success)
        )
      }
    }
  }

  fun buildObdReportText(): String {
    val state = _uiState.value
    val adapterName = state.obdAdapters.find { it.id == state.selectedObdAdapterId }?.name ?: "OBD Adapter"
    val res = state.obdReadResult ?: return "No OBD scan has been run yet on $adapterName."
    return ObdFaultEngine.formatDiagnosticReport(res, adapterName)
  }

  fun runObdCommandSequence(
    label: String,
    commands: List<String>,
    context: Context? = appContext,
  ) {
    val state = _uiState.value
    if (state.isScanningObd || state.isRunningGmClass2) return
    val adapter = state.obdAdapters.find { it.id == state.selectedObdAdapterId } ?: state.obdAdapters.firstOrNull()
    if (adapter == null || !adapter.isPhysicalLiveDevice) {
      val msg = "No live USB OTG or Bluetooth OBD-II adapter connected. Attach hardware and tap Refresh USB/BT."
      _uiState.update {
        it.copy(
          gmClass2ProgressText = msg,
          uiMessage = UiMessage(msg, isError = true)
        )
      }
      return
    }
    gmClass2Job?.cancel()
    gmClass2Job = viewModelScope.launch {
      _uiState.update {
        it.copy(
          isRunningGmClass2 = true,
          gmClass2ProgressText = "$label: 0/${commands.size}...",
          gmClass2LogLines = emptyList(),
        )
      }
      val res = DeviceManager.sendAtCommandSequence(
        device = adapter,
        commands = commands,
        context = context ?: appContext,
        onProgress = { idx, total, cmd, reply ->
          _uiState.update { curr ->
            curr.copy(
              gmClass2ProgressText = "$label: $idx/$total ($cmd)",
              gmClass2LogLines = (curr.gmClass2LogLines + "TX> $cmd -> RX< $reply").takeLast(300),
            )
          }
        }
      )
      res.onSuccess { lines ->
        val msg = "$label complete (${lines.size} command(s) sent over ${adapter.name})"
        _uiState.update {
          it.copy(
            isRunningGmClass2 = false,
            gmClass2ProgressText = msg,
            gmClass2LogLines = lines.takeLast(300),
            uiMessage = UiMessage(msg, isError = false),
          )
        }
      }.onFailure { err ->
        val msg = err.message ?: "$label failed"
        _uiState.update {
          it.copy(
            isRunningGmClass2 = false,
            gmClass2ProgressText = msg,
            uiMessage = UiMessage(msg, isError = true),
          )
        }
      }
    }
  }

  fun stopObdCommandSequence() {
    gmClass2Job?.cancel()
    gmClass2Job = null
    _uiState.update {
      it.copy(
        isRunningGmClass2 = false,
        gmClass2ProgressText = "GM Class 2 sequence stopped",
      )
    }
  }

  private fun getOrCreatePlayBillingManager(context: Context): PlayBillingManager {
    playBillingManager?.let { return it }
    val manager = PlayBillingManager(
      context = context.applicationContext,
      scope = viewModelScope,
      onUserFeedback = { message, isError -> showMessage(message, isError = isError) },
    )
    playBillingManager = manager
    viewModelScope.launch {
      manager.state.collect { billingState ->
        _uiState.update { it.copy(playBillingState = billingState) }
      }
    }
    return manager
  }

  fun initPlayBilling(context: Context) {
    getOrCreatePlayBillingManager(context).initializeAndRefresh()
  }

  fun refreshPlayBilling(context: Context) {
    getOrCreatePlayBillingManager(context).refreshPurchasesAndCatalog(showFeedback = false)
  }

  fun restorePlayPurchases(context: Context) {
    getOrCreatePlayBillingManager(context).refreshPurchasesAndCatalog(showFeedback = true)
  }

  fun launchProUpgrade(activity: Activity) {
    getOrCreatePlayBillingManager(activity).launchProPurchase(activity)
  }

  override fun onCleared() {
    playBillingManager?.endConnection()
    playBillingManager = null
    super.onCleared()
  }
}
