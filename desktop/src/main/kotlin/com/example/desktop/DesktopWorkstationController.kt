package com.example.desktop

import com.example.desktop.hardware.WindowsHardwareBridge
import com.example.desktop.storage.DesktopWorkspacePrefs
import com.example.desktop.storage.WindowsWorkspaceStorage
import com.example.model.BatchFileResult
import com.example.model.BatchInputFile
import com.example.model.BinaryFindReplaceEngine
import com.example.model.BinaryIntegrityReport
import com.example.model.BinarySearchKind
import com.example.model.BinarySearchMatch
import com.example.model.BinaryStats
import com.example.model.CalibrationLogicEngine
import com.example.model.CalibrationMapPreset
import com.example.model.ChecksumHelper
import com.example.model.ChecksumManager
import com.example.model.ConnectedHardwareDevice
import com.example.model.DataInspector
import com.example.model.DecodedInspection
import com.example.model.DetectedSignature
import com.example.model.DeviceConnectionType
import com.example.model.EcmFlashProtocol
import com.example.model.EcmTargetProfile
import com.example.model.EcuFamily
import com.example.model.ExportResult
import com.example.model.ExtractedString
import com.example.model.FlashProgress
import com.example.model.IndexedMapTableEntry
import com.example.model.IndexedParameterItem
import com.example.model.InterpolationMode
import com.example.model.MacroBatchEngine
import com.example.model.MacroScript
import com.example.model.MacroStep
import com.example.model.MapTableIndexEngine
import com.example.model.ObdClearResult
import com.example.model.ObdFaultEngine
import com.example.model.ObdReadResult
import com.example.model.ParameterIndexEngine
import com.example.model.PhysicalUnitMode
import com.example.model.SampleBinaries
import com.example.model.SampleBinaryItem
import com.example.model.SaveFormat
import com.example.model.StructureDetector
import com.example.model.TableMathEngine
import com.example.model.TableSelectionRange
import com.example.model.TunerProXdfEngine
import com.example.model.UniversalExporter
import com.example.model.WinOlsEngine
import com.example.model.WinOlsMapEntry
import com.example.model.WinOlsWordFormat
import com.example.model.XdfProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.ArrayDeque
import java.util.Locale

enum class DesktopCenterTab(val label: String) {
  OVERVIEW("Overview"),
  HEX_GRID("Hex & Diff Grid"),
  TABLE_2D("Calibration Table"),
  WINOLS_CURVE("WinOLS 2D Curve"),
  DEPENDENCY_GRAPH("Dependency Graph"),
  OBD_DIAGNOSTICS("VCX Nano / OBD"),
}

data class DesktopSnapshot(
  val id: String,
  val timestampMs: Long,
  val note: String,
  val crc32Hex: String,
  val bytesChanged: Int,
  val data: ByteArray,
)

data class DesktopWorkstationState(
  val fileName: String = "untitled.bin",
  val filePath: String? = null,
  val data: ByteArray = ByteArray(0),
  val baselineData: ByteArray = ByteArray(0),
  val isModified: Boolean = false,
  val selectedOffset: Int = 0,
  val highlightedRange: IntRange? = null,
  val inspection: DecodedInspection? = null,
  val ecuFamily: EcuFamily = EcuFamily.GENERIC,
  val checksumReport: BinaryIntegrityReport? = null,
  val activeXdfProfile: XdfProfile? = null,
  val availableXdfProfiles: List<XdfProfile> = TunerProXdfEngine.builtInProfiles,
  val winOlsProjectMaps: List<WinOlsMapEntry> = emptyList(),
  val winOlsPotentialMaps: List<WinOlsMapEntry> = emptyList(),
  val selectedWinOlsMapId: String? = null,
  val winOlsWordFormat: WinOlsWordFormat = WinOlsWordFormat.UBYTE,
  val winOlsColumnsPerRow: Int = 16,
  val indexedParameters: List<IndexedParameterItem> = emptyList(),
  val indexedMapsAndTables: List<IndexedMapTableEntry> = emptyList(),
  val openMapTableWindows: List<IndexedMapTableEntry> = emptyList(),
  val extractedStrings: List<ExtractedString> = emptyList(),
  val detectedSignatures: List<DetectedSignature> = emptyList(),
  val tableSelection: TableSelectionRange = TableSelectionRange(0, 0, 7, 7),
  val tableUnitMode: PhysicalUnitMode = PhysicalUnitMode.RAW_HEX,
  val savedPresets: List<CalibrationMapPreset> = CalibrationLogicEngine.builtInPresets,
  val snapshots: List<DesktopSnapshot> = emptyList(),
  val isRecordingMacro: Boolean = false,
  val recordedMacroSteps: List<MacroStep> = emptyList(),
  val savedMacroScripts: List<MacroScript> = MacroBatchEngine.builtInScripts,
  val hardwareDevices: List<ConnectedHardwareDevice> = emptyList(),
  val selectedHardwareId: String? = null,
  val selectedEcmProfile: EcmTargetProfile = EcmTargetProfile.AUTO_UDS,
  val ecmStartAddress: Int = 0x0000,
  val ecmReadLengthBytes: Int = 4096,
  val isScanningHardware: Boolean = false,
  val flashProgress: FlashProgress? = null,
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val recentFiles: List<String> = emptyList(),
  val isDarkTheme: Boolean = true,
  val statusMessage: String = "HexBin v42.0 Windows Workstation ready",
  val centerTab: DesktopCenterTab = DesktopCenterTab.OVERVIEW,
  val openTabWindows: Set<DesktopCenterTab> = emptySet(),
  val isPopout3DOpen: Boolean = false,
  val isPopoutFlowchartOpen: Boolean = false,
  val isScanningObd: Boolean = false,
  val isAutoConnectingObdx: Boolean = false,
  val obdxVerifiedConnected: Boolean = false,
  val obdxAutoConnectBanner: String = "",
  val obdScanStageLabel: String = "",
  val obdReadResult: ObdReadResult? = null,
  val obdClearResult: ObdClearResult? = null,
  val activeComPortName: String? = null,
  val activeComPortBaud: Int? = null,
  val isOpeningComPort: Boolean = false,
  val lastComAtResponse: String = "",
  val isRunningAtSequence: Boolean = false,
  val atSequenceProgressText: String = "",
  val atSequenceLogLines: List<String> = emptyList(),
  val searchQuery: String = "",
  val searchKind: BinarySearchKind = BinarySearchKind.HEX_PATTERN,
  val searchMatches: List<BinarySearchMatch> = emptyList(),
  val activeSearchIndex: Int = -1,
)

class DesktopWorkstationController(
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
  private val _state = MutableStateFlow(DesktopWorkstationState())
  val state: StateFlow<DesktopWorkstationState> = _state.asStateFlow()

  private val undoStack = ArrayDeque<ByteArray>(32)
  private val redoStack = ArrayDeque<ByteArray>(32)
  private var btScanJob: Job? = null
  private var atSequenceJob: Job? = null

  init {
    val prefs = WindowsWorkspaceStorage.loadPreferences()
    _state.update { it.copy(recentFiles = prefs.recentFiles, isDarkTheme = prefs.settings.darkThemeEnabled) }
    loadSample(SampleBinaries.list.first())
    refreshHardwareDevices(autoConnectObdx = false)
  }

  fun setCenterTab(tab: DesktopCenterTab) {
    _state.update { it.copy(centerTab = tab) }
  }

  fun openTabWindow(tab: DesktopCenterTab) {
    _state.update {
      it.copy(
        centerTab = tab,
        openTabWindows = it.openTabWindows + tab,
        statusMessage = "Opened ${tab.label} in separate full-screen window (Esc to close)"
      )
    }
  }

  fun closeTabWindow(tab: DesktopCenterTab) {
    _state.update { it.copy(openTabWindows = it.openTabWindows - tab) }
  }

  fun openMapTableWindow(entry: IndexedMapTableEntry) {
    _state.update { st ->
      val nextWindows = if (st.openMapTableWindows.any { it.id == entry.id }) {
        st.openMapTableWindows.map { if (it.id == entry.id) entry else it }
      } else {
        st.openMapTableWindows + entry
      }
      st.copy(
        openMapTableWindows = nextWindows,
        selectedOffset = if (entry.address in st.data.indices) entry.address else st.selectedOffset,
        statusMessage = "Opened ${entry.formattedIndex} ${entry.title} in floating window on top (Esc to close)"
      )
    }
    if (entry.winOlsMapId != null) {
      selectWinOlsMap(entry.winOlsMapId!!)
    } else if (entry.address in _state.value.data.indices) {
      selectOffset(entry.address)
    }
  }

  fun closeMapTableWindow(entryId: String) {
    _state.update { st ->
      st.copy(openMapTableWindows = st.openMapTableWindows.filterNot { it.id == entryId })
    }
  }

  fun stepMapTableWindow(currentId: String, delta: Int) {
    val st = _state.value
    val list = st.indexedMapsAndTables
    if (list.isEmpty()) return
    val curIdx = list.indexOfFirst { it.id == currentId }
    val nextIdx = if (curIdx < 0) 0 else (curIdx + delta + list.size) % list.size
    val nextEntry = list[nextIdx]
    _state.update { cur ->
      val replaced = cur.openMapTableWindows.map { if (it.id == currentId) nextEntry else it }
        .distinctBy { it.id }
      cur.copy(
        openMapTableWindows = replaced,
        statusMessage = "Switched floating window to ${nextEntry.formattedIndex} ${nextEntry.title}"
      )
    }
    if (nextEntry.address in st.data.indices) selectOffset(nextEntry.address)
  }

  fun toggleDarkTheme() {
    setDarkThemeEnabled(!_state.value.isDarkTheme)
  }

  fun setDarkThemeEnabled(enabled: Boolean) {
    _state.update { it.copy(isDarkTheme = enabled) }
    val prefs = WindowsWorkspaceStorage.loadPreferences()
    WindowsWorkspaceStorage.savePreferences(
      prefs.copy(settings = prefs.settings.copy(darkThemeEnabled = enabled))
    )
  }

  fun setPopout3DOpen(open: Boolean) {
    _state.update { it.copy(isPopout3DOpen = open) }
  }

  fun setPopoutFlowchartOpen(open: Boolean) {
    _state.update { it.copy(isPopoutFlowchartOpen = open) }
  }

  fun setTableUnitMode(mode: PhysicalUnitMode) {
    _state.update { it.copy(tableUnitMode = mode) }
  }

  fun setTableSelection(selection: TableSelectionRange) {
    _state.update { it.copy(tableSelection = selection) }
  }

  fun adjustWinOlsColumns(delta: Int) {
    _state.update { it.copy(winOlsColumnsPerRow = (it.winOlsColumnsPerRow + delta).coerceIn(4, 32)) }
  }

  fun loadSample(sample: SampleBinaryItem) {
    undoStack.clear()
    redoStack.clear()
    applyLoadedData(sample.data.clone(), sample.name, null, isModified = false)
    setStatus("Loaded sample: ${sample.name}")
  }

  fun createNewBinary(fileName: String, sizeBytes: Int, fillByte: Byte = 0x00) {
    val safeSize = sizeBytes.coerceIn(16, 4 * 1024 * 1024)
    val safeName = if (fileName.endsWith(".bin", ignoreCase = true)) fileName else "${fileName.ifBlank { "new_ecu" }}.bin"
    val bytes = ByteArray(safeSize) { fillByte }
    undoStack.clear()
    redoStack.clear()
    applyLoadedData(bytes, safeName, null, isModified = true)
    setStatus("Created new binary '$safeName' ($safeSize B)")
  }

  fun findInBinary(
    query: String,
    kind: BinarySearchKind = _state.value.searchKind,
    autoSelectOffset: Boolean = true,
  ): List<BinarySearchMatch> {
    if (query.isBlank()) {
      _state.update {
        it.copy(
          searchQuery = "",
          searchKind = kind,
          searchMatches = emptyList(),
          activeSearchIndex = -1,
        )
      }
      return emptyList()
    }
    val preview = BinaryFindReplaceEngine.previewInput(query, kind, allowWildcards = true)
    if (!preview.isValid) {
      _state.update {
        it.copy(
          searchQuery = query,
          searchKind = kind,
          searchMatches = emptyList(),
          activeSearchIndex = -1,
          statusMessage = preview.errorMessage ?: "Invalid search pattern",
        )
      }
      return emptyList()
    }
    val matches = BinaryFindReplaceEngine.findMatches(_state.value.data, query, kind)
    val activeIdx = if (matches.isNotEmpty()) 0 else -1
    _state.update {
      it.copy(
        searchQuery = query,
        searchKind = kind,
        searchMatches = matches,
        activeSearchIndex = activeIdx,
        statusMessage = if (matches.isEmpty()) "No matches found for '$query'" else "Found ${matches.size} match(es)",
      )
    }
    if (autoSelectOffset && matches.isNotEmpty()) {
      selectOffset(matches[0].offset)
    }
    return matches
  }

  fun nextSearchMatch() {
    val matches = _state.value.searchMatches
    if (matches.isEmpty()) return
    val nextIdx = (_state.value.activeSearchIndex + 1) % matches.size
    _state.update { it.copy(activeSearchIndex = nextIdx) }
    selectOffset(matches[nextIdx].offset)
  }

  fun prevSearchMatch() {
    val matches = _state.value.searchMatches
    if (matches.isEmpty()) return
    val prevIdx = if (_state.value.activeSearchIndex - 1 < 0) matches.size - 1 else _state.value.activeSearchIndex - 1
    _state.update { it.copy(activeSearchIndex = prevIdx) }
    selectOffset(matches[prevIdx].offset)
  }

  fun replaceInBinary(
    searchQuery: String,
    replaceQuery: String,
    searchKind: BinarySearchKind,
    replaceIsHex: Boolean,
    replaceAll: Boolean,
  ) {
    if (searchQuery.isBlank()) {
      setStatus("Enter a hex or ASCII sequence to find")
      return
    }
    val replacementBytes = if (replaceIsHex) {
      BinaryFindReplaceEngine.parseHexExact(replaceQuery)
    } else {
      replaceQuery.toByteArray(Charsets.UTF_8)
    }
    if (replacementBytes == null || replacementBytes.isEmpty()) {
      setStatus(if (replaceIsHex) "Invalid replacement hex sequence" else "Enter replacement ASCII bytes")
      return
    }
    val matches = if (_state.value.searchQuery != searchQuery || _state.value.searchKind != searchKind) {
      findInBinary(searchQuery, searchKind, autoSelectOffset = false)
    } else {
      _state.value.searchMatches
    }
    if (matches.isEmpty()) {
      setStatus("No matches found for '$searchQuery'")
      return
    }

    val current = _state.value.data
    pushUndo(current)
    val repHex = replacementBytes.joinToString(" ") { "%02X".format(Locale.US, it.toInt() and 0xFF) }

    if (replaceAll) {
      val result = BinaryFindReplaceEngine.replaceAll(current, matches, replacementBytes)
      val findPrev = BinaryFindReplaceEngine.previewInput(searchQuery, searchKind, allowWildcards = true)
      if (findPrev.concreteBytes != null) {
        val fHex = findPrev.concreteBytes!!.joinToString(" ") { "%02X".format(Locale.US, it.toInt() and 0xFF) }
        recordMacro(MacroStep.FindReplaceBytes(fHex, repHex, replaceAll = true))
      } else {
        recordMacro(MacroStep.WriteBytes(result.firstReplacedOffset, repHex))
      }
      applyModifiedData(result.updatedData)
      recordSnapshotAuto("Replace All ($repHex)")
      findInBinary(searchQuery, searchKind, autoSelectOffset = false)
      if (result.updatedData.isNotEmpty()) {
        selectOffset(result.firstReplacedOffset.coerceIn(0, result.updatedData.lastIndex))
      }
      setStatus("Replaced ${result.replacedCount} occurrence(s)")
    } else {
      val idx = _state.value.activeSearchIndex.coerceIn(0, matches.lastIndex)
      val match = matches[idx]
      val result = BinaryFindReplaceEngine.replaceSingle(current, match, replacementBytes)
      recordMacro(MacroStep.WriteBytes(match.offset, repHex))
      applyModifiedData(result.updatedData)
      val remaining = findInBinary(searchQuery, searchKind, autoSelectOffset = false)
      if (remaining.isNotEmpty()) {
        val nextIdx = remaining.indexOfFirst { it.offset >= result.nextCursorOffset }.let { if (it >= 0) it else 0 }
        _state.update { it.copy(activeSearchIndex = nextIdx) }
        selectOffset(remaining[nextIdx].offset)
      } else if (result.updatedData.isNotEmpty()) {
        selectOffset(match.offset.coerceIn(0, result.updatedData.lastIndex))
      }
      setStatus("Replaced match at 0x%04X (${remaining.size} remaining)".format(Locale.US, match.offset))
    }
  }

  fun exportUniversalFormat(format: SaveFormat): ExportResult {
    val st = _state.value
    val stats = ChecksumHelper.calculateStats(st.data)
    return UniversalExporter.export(
      format = format,
      baseFileName = st.fileName,
      data = st.data,
      activeProfile = st.activeXdfProfile,
      stats = stats,
    )
  }

  fun saveWindowDimensions(widthDp: Int, heightDp: Int) {
    val prefs = WindowsWorkspaceStorage.loadPreferences()
    WindowsWorkspaceStorage.savePreferences(
      prefs.copy(
        windowWidthDp = widthDp.coerceIn(960, 3840),
        windowHeightDp = heightDp.coerceIn(640, 2160),
      )
    )
  }

  fun openFile(file: File) {
    runCatching {
      val name = file.name
      if (name.endsWith(".xdf", ignoreCase = true)) {
        val xml = file.readText(Charsets.UTF_8)
        val parsed = TunerProXdfEngine.parseXdfXml(xml)
        val curData = _state.value.data
        val populated = TunerProXdfEngine.populateProfile(parsed, curData)
        _state.update { s ->
          s.copy(
            availableXdfProfiles = s.availableXdfProfiles + populated,
            activeXdfProfile = populated,
            statusMessage = "Loaded XDF definition: ${populated.name}"
          )
        }
        rebuildParameterIndex()
        return
      }
      if (name.endsWith(".csv", ignoreCase = true) || name.endsWith(".kp", ignoreCase = true)) {
        val pack = WinOlsEngine.parseMapPackFile(name, file.readBytes(), _state.value.ecuFamily)
        _state.update { s ->
          s.copy(
            winOlsProjectMaps = (s.winOlsProjectMaps + pack.maps).distinctBy { "${it.address}_${it.rows}_${it.cols}" },
            statusMessage = pack.importNotice ?: "Imported ${pack.maps.size} maps from $name"
          )
        }
        rebuildParameterIndex()
        return
      }

      val bytes = file.readBytes()
      undoStack.clear()
      redoStack.clear()
      applyLoadedData(bytes, file.name, file.absolutePath, isModified = false)
      val prefs = WindowsWorkspaceStorage.loadPreferences()
      val updatedRecents = (listOf(file.absolutePath) + prefs.recentFiles).distinct().take(10)
      WindowsWorkspaceStorage.savePreferences(prefs.copy(recentFiles = updatedRecents))
      _state.update { it.copy(recentFiles = updatedRecents) }
      setStatus("Opened ${file.absolutePath} (${bytes.size} bytes)")
    }.onFailure { err ->
      setStatus("Failed to open ${file.name}: ${err.message}")
    }
  }

  fun saveToFile(targetFile: File? = null): Boolean {
    val st = _state.value
    val dest = targetFile ?: st.filePath?.let { File(it) } ?: return false
    return runCatching {
      dest.writeBytes(st.data)
      _state.update {
        it.copy(
          fileName = dest.name,
          filePath = dest.absolutePath,
          isModified = false,
          statusMessage = "Saved ${dest.absolutePath} (${st.data.size} B)"
        )
      }
      true
    }.getOrElse { err ->
      setStatus("Save failed: ${err.message}")
      false
    }
  }

  fun selectOffset(offset: Int) {
    val data = _state.value.data
    if (data.isEmpty()) return
    val clamped = offset.coerceIn(0, data.size - 1)
    _state.update {
      it.copy(
        selectedOffset = clamped,
        highlightedRange = clamped..clamped,
        inspection = DataInspector.inspect(data, clamped)
      )
    }
  }

  fun selectByteRange(startOffset: Int, length: Int) {
    val data = _state.value.data
    if (data.isEmpty()) return
    val clampedStart = startOffset.coerceIn(0, data.size - 1)
    val endExclusive = (clampedStart + length.coerceAtLeast(1)).coerceAtMost(data.size)
    _state.update {
      it.copy(
        selectedOffset = clampedStart,
        highlightedRange = clampedStart until endExclusive,
        inspection = DataInspector.inspect(data, clampedStart)
      )
    }
  }

  fun selectWinOlsMap(mapId: String) {
    val all = _state.value.winOlsProjectMaps + _state.value.winOlsPotentialMaps
    val target = all.find { it.id == mapId } ?: return
    _state.update {
      it.copy(
        selectedWinOlsMapId = mapId,
        winOlsColumnsPerRow = target.cols.coerceIn(4, 32),
        winOlsWordFormat = target.wordFormat,
      )
    }
    selectOffset(target.address)
  }

  fun updateByte(offset: Int, newByte: Byte) {
    val cur = _state.value.data
    if (offset !in cur.indices || cur[offset] == newByte) return
    pushUndo(cur)
    val next = cur.clone()
    next[offset] = newByte
    recordMacro(MacroStep.WriteBytes(offset, "%02X".format(Locale.US, newByte.toInt() and 0xFF)))
    applyModifiedData(next)
  }

  fun applyTableOperation(
    tableStartOffset: Int,
    rows: Int,
    cols: Int,
    selection: TableSelectionRange,
    mode: InterpolationMode,
    operand: Double = 0.0,
  ) {
    val cur = _state.value.data
    if (cur.isEmpty()) return
    pushUndo(cur)
    recordSnapshotAuto("Before ${mode.label}")
    val updated = TableMathEngine.applyOperation(cur, tableStartOffset, rows, cols, selection, mode, operand)
    recordMacro(MacroStep.TableOperation(tableStartOffset, rows, cols, selection, mode, operand))
    applyModifiedData(updated)
    setStatus("${mode.label} applied to ${selection.cellCount} cells")
  }

  fun scanPotentialMaps() {
    val st = _state.value
    val found = WinOlsEngine.scanPotentialMaps(st.data, st.baselineData)
    val merged = (st.winOlsPotentialMaps + found).distinctBy { "${it.address}_${it.rows}_${it.cols}" }
    _state.update { it.copy(winOlsPotentialMaps = merged, statusMessage = "Identified ${merged.size} potential maps") }
    rebuildParameterIndex()
  }

  fun indexAllSupportedParameters() {
    scanPotentialMaps()
    rebuildParameterIndex()
    setStatus("Indexed ${_state.value.indexedParameters.size} EFILive, HP Tuners, XDF & WinOLS parameters")
  }

  fun repairAllChecksums() {
    val cur = _state.value.data
    if (cur.isEmpty()) return
    pushUndo(cur)
    recordSnapshotAuto("Before Checksum Repair")
    val (repaired, report) = ChecksumManager.shared.verifyAndRepairBinary(
      data = cur,
      ecuFamilyOverride = _state.value.ecuFamily,
      fileName = _state.value.fileName
    )
    recordMacro(MacroStep.FixEcuChecksums(_state.value.ecuFamily))
    applyModifiedData(repaired)
    setStatus("ChecksumManager verified ${report.verifiedBlockCount} block(s) • CRC32 0x${report.crc32Hex}")
  }

  fun jumpToNextDiff() {
    val st = _state.value
    val nextOff = WinOlsEngine.findNextDiffOffset(st.baselineData, st.data, st.selectedOffset, 1)
    if (nextOff != null) {
      selectOffset(nextOff)
      setStatus("Next Difference @ 0x%04X".format(Locale.US, nextOff))
    } else {
      setStatus("Binary matches original baseline (0 differences)")
    }
  }

  fun undo() {
    if (undoStack.isEmpty()) return
    val cur = _state.value.data
    redoStack.push(cur.clone())
    val prev = undoStack.pop()
    applyModifiedData(prev)
    _state.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = true, statusMessage = "Undo performed") }
  }

  fun redo() {
    if (redoStack.isEmpty()) return
    val cur = _state.value.data
    undoStack.push(cur.clone())
    val next = redoStack.pop()
    applyModifiedData(next)
    _state.update { it.copy(canUndo = true, canRedo = redoStack.isNotEmpty(), statusMessage = "Redo performed") }
  }

  fun createSnapshot(note: String) {
    val st = _state.value
    val crc = ChecksumManager.shared.computeCrc32Hex(st.data)
    val changed = st.data.indices.count { i -> i < st.baselineData.size && st.data[i] != st.baselineData[i] }
    val snap = DesktopSnapshot(
      id = "snap_${System.currentTimeMillis()}_${st.snapshots.size}",
      timestampMs = System.currentTimeMillis(),
      note = note.ifBlank { "Snapshot #${st.snapshots.size + 1}" },
      crc32Hex = crc,
      bytesChanged = changed,
      data = st.data.clone()
    )
    _state.update {
      it.copy(
        snapshots = (listOf(snap) + it.snapshots).take(24),
        statusMessage = "Saved snapshot '${snap.note}'"
      )
    }
  }

  fun restoreSnapshot(snapshotId: String) {
    val snap = _state.value.snapshots.find { it.id == snapshotId } ?: return
    pushUndo(_state.value.data)
    applyModifiedData(snap.data.clone())
    setStatus("Restored snapshot '${snap.note}' (CRC32 ${snap.crc32Hex})")
  }

  fun startMacroRecording() {
    _state.update { it.copy(isRecordingMacro = true, recordedMacroSteps = emptyList(), statusMessage = "Recording macro edits...") }
  }

  fun stopAndSaveMacroRecording(name: String) {
    val st = _state.value
    if (!st.isRecordingMacro) return
    val steps = st.recordedMacroSteps
    val script = if (steps.isNotEmpty()) {
      MacroScript(
        id = "macro_win_${System.currentTimeMillis()}",
        name = name.ifBlank { "Windows Macro ${st.savedMacroScripts.size + 1}" },
        description = "${steps.size} recorded step(s)",
        steps = steps
      )
    } else null
    _state.update {
      it.copy(
        isRecordingMacro = false,
        recordedMacroSteps = emptyList(),
        savedMacroScripts = if (script != null) it.savedMacroScripts + script else it.savedMacroScripts,
        statusMessage = if (script != null) "Saved macro '${script.name}'" else "Stopped macro recording (0 steps)"
      )
    }
  }

  fun runMacroOnCurrent(script: MacroScript) {
    val cur = _state.value.data
    if (cur.isEmpty()) return
    pushUndo(cur)
    recordSnapshotAuto("Before Macro '${script.name}'")
    val result = MacroBatchEngine.executeMacroOnBinary(cur, script, ChecksumManager.shared, _state.value.fileName)
    applyModifiedData(result)
    setStatus("Executed macro '${script.name}'")
  }

  fun refreshHardwareDevices(autoConnectObdx: Boolean = true) {
    scope.launch {
      _state.update { it.copy(isScanningHardware = true) }
      if (autoConnectObdx) {
        val autoRes = WindowsHardwareBridge.findAndAutoConnectObdxProVt()
        _state.update { st ->
          val nextId = autoRes.connectedDevice?.id
            ?: st.selectedHardwareId?.takeIf { id -> autoRes.foundDevices.any { it.id == id } }
            ?: autoRes.foundDevices.firstOrNull()?.id
          st.copy(
            hardwareDevices = autoRes.foundDevices,
            selectedHardwareId = nextId,
            isScanningHardware = false,
            obdxVerifiedConnected = autoRes.isLiveConnected,
            obdxAutoConnectBanner = autoRes.firmwareBanner,
            statusMessage = if (autoRes.isLiveConnected) autoRes.statusMessage
            else "Detected ${autoRes.foundDevices.size} Windows adapter(s) (J2534 / COM / BT)"
          )
        }
      } else {
        val devices = WindowsHardwareBridge.enumerateAllDevices()
        _state.update {
          it.copy(
            hardwareDevices = devices,
            selectedHardwareId = it.selectedHardwareId ?: devices.firstOrNull()?.id,
            isScanningHardware = false,
            statusMessage = "Detected ${devices.size} Windows adapter(s) (J2534 / COM / BT)"
          )
        }
      }
    }
  }

  fun findAndAutoConnectObdxProVt(): Job? {
    if (_state.value.isAutoConnectingObdx) return null
    return scope.launch {
      _state.update {
        it.copy(
          isAutoConnectingObdx = true,
          isScanningHardware = true,
          obdScanStageLabel = "Probing Windows J2534, COM & BT SPP for VXDIAG VCX Nano / OBDX..."
        )
      }
      val autoRes = WindowsHardwareBridge.findAndAutoConnectObdxProVt()
      _state.update { st ->
        val nextId = autoRes.connectedDevice?.id
          ?: st.selectedHardwareId?.takeIf { id -> autoRes.foundDevices.any { it.id == id } }
          ?: autoRes.foundDevices.firstOrNull()?.id
        st.copy(
          hardwareDevices = autoRes.foundDevices,
          selectedHardwareId = nextId,
          isScanningHardware = false,
          isAutoConnectingObdx = false,
          obdxVerifiedConnected = autoRes.isLiveConnected,
          obdxAutoConnectBanner = autoRes.firmwareBanner,
          obdScanStageLabel = autoRes.statusMessage,
          statusMessage = autoRes.statusMessage,
        )
      }
    }
  }

  fun openWindowsComPort(
    portName: String,
    baudRate: Int? = null,
    runAtHandshake: Boolean = true,
  ): Job? {
    if (_state.value.isOpeningComPort) return null
    return scope.launch {
      _state.update {
        it.copy(
          isOpeningComPort = true,
          obdScanStageLabel = "Opening Windows COM port ${portName.trim()}...",
          statusMessage = "Opening Windows COM port ${portName.trim()}..."
        )
      }
      val res = WindowsHardwareBridge.openComPortSession(
        portName = portName,
        baudRate = baudRate,
        runAtHandshake = runAtHandshake,
      )
      if (res.isSuccess) {
        val session = res.getOrThrow()
        _state.update { st ->
          val merged = listOf(session.device) + st.hardwareDevices.filterNot {
            it.id == session.device.id || it.addressOrPath.equals(session.device.addressOrPath, ignoreCase = true)
          }
          st.copy(
            hardwareDevices = merged,
            selectedHardwareId = session.device.id,
            activeComPortName = session.device.addressOrPath,
            activeComPortBaud = session.baudRate,
            isOpeningComPort = false,
            obdxVerifiedConnected = session.atHandshakeVerified,
            obdxAutoConnectBanner = session.firmwareBanner,
            lastComAtResponse = session.firmwareBanner,
            obdScanStageLabel = session.statusMessage,
            statusMessage = session.statusMessage,
          )
        }
      } else {
        val errMsg = res.exceptionOrNull()?.message ?: "Failed to open COM port $portName"
        _state.update {
          it.copy(
            isOpeningComPort = false,
            lastComAtResponse = errMsg,
            obdScanStageLabel = errMsg,
            statusMessage = errMsg,
          )
        }
      }
    }
  }

  fun closeWindowsComPort() {
    val prev = _state.value.activeComPortName
    WindowsHardwareBridge.closeActiveComPort()
    val msg = if (prev != null) "Closed Windows COM port $prev" else "No active COM port to close"
    _state.update {
      it.copy(
        activeComPortName = null,
        activeComPortBaud = null,
        obdxVerifiedConnected = false,
        obdxAutoConnectBanner = "",
        lastComAtResponse = msg,
        obdScanStageLabel = msg,
        statusMessage = msg,
      )
    }
  }

  fun sendComAtCommand(command: String): Job? {
    val trimmed = command.trim()
    if (trimmed.isEmpty()) return null
    return scope.launch {
      val res = WindowsHardwareBridge.sendAtCommandOnActivePort(trimmed)
      val text = res.getOrElse { it.message ?: "AT command failed" }
      _state.update {
        it.copy(
          lastComAtResponse = text,
          statusMessage = text,
        )
      }
    }
  }

  fun runAtCommandSequence(label: String, commands: List<String>): Job? {
    if (commands.isEmpty() || _state.value.isRunningAtSequence) return null
    atSequenceJob?.cancel()
    atSequenceJob = scope.launch {
      _state.update {
        it.copy(
          isRunningAtSequence = true,
          atSequenceProgressText = "$label: 0/${commands.size}...",
          atSequenceLogLines = emptyList(),
        )
      }
      val res = WindowsHardwareBridge.sendAtCommandSequenceOnActivePort(
        commands = commands,
        onProgress = { idx, total, cmd, reply ->
          _state.update { curr ->
            curr.copy(
              atSequenceProgressText = "$label: $idx/$total ($cmd)",
              lastComAtResponse = "TX> $cmd -> RX< $reply",
              atSequenceLogLines = (curr.atSequenceLogLines + "TX> $cmd -> RX< $reply").takeLast(300),
            )
          }
        }
      )
      res.onSuccess { lines ->
        val msg = "$label complete (${lines.size} command(s))"
        _state.update {
          it.copy(
            isRunningAtSequence = false,
            atSequenceProgressText = msg,
            atSequenceLogLines = lines.takeLast(300),
            statusMessage = msg,
          )
        }
      }.onFailure { err ->
        val msg = err.message ?: "$label failed"
        _state.update {
          it.copy(
            isRunningAtSequence = false,
            atSequenceProgressText = msg,
            lastComAtResponse = msg,
            statusMessage = msg,
          )
        }
      }
    }
    return atSequenceJob
  }

  fun stopAtCommandSequence() {
    atSequenceJob?.cancel()
    atSequenceJob = null
    _state.update {
      it.copy(
        isRunningAtSequence = false,
        atSequenceProgressText = "AT sequence stopped",
        statusMessage = "AT sequence stopped",
      )
    }
  }

  fun startBluetoothDiscoveryScan() {
    btScanJob?.cancel()
    btScanJob = scope.launch {
      _state.update { it.copy(isScanningHardware = true, statusMessage = "Scanning Windows Bluetooth RFCOMM adapters...") }
      WindowsHardwareBridge.discoverBluetoothDevicesFlow().collect { btList ->
        _state.update { st ->
          val nonBt = st.hardwareDevices.filter { it.type != DeviceConnectionType.BLUETOOTH }
          st.copy(
            hardwareDevices = (nonBt + btList).distinctBy { it.id },
            statusMessage = "Windows Bluetooth scan: ${btList.size} adapter(s)"
          )
        }
      }
      _state.update { it.copy(isScanningHardware = false) }
    }
  }

  fun selectHardwareDevice(id: String) {
    _state.update { it.copy(selectedHardwareId = id) }
  }

  fun selectEcmProfile(profile: EcmTargetProfile) {
    _state.update {
      it.copy(
        selectedEcmProfile = profile,
        ecmStartAddress = profile.defaultStartAddress,
        ecmReadLengthBytes = profile.defaultReadLength,
        statusMessage = "ECM target: ${profile.label}"
      )
    }
  }

  fun setEcmRange(startAddress: Int, readLengthBytes: Int) {
    _state.update {
      it.copy(
        ecmStartAddress = startAddress.coerceAtLeast(0),
        ecmReadLengthBytes = readLengthBytes.coerceIn(64, 4 * 1024 * 1024),
      )
    }
  }

  fun readFromSelectedHardware(
    profile: EcmTargetProfile = _state.value.selectedEcmProfile,
    startAddress: Int = _state.value.ecmStartAddress,
    totalBytes: Int = _state.value.ecmReadLengthBytes,
  ) {
    val st = _state.value
    val dev = st.hardwareDevices.find { it.id == st.selectedHardwareId }
    if (dev == null || !dev.isPhysicalLiveDevice) {
      setStatus("Connect and select a live Windows J2534, COM, or Bluetooth adapter first.")
      return
    }
    scope.launch {
      WindowsHardwareBridge.readBinaryStream(
        device = dev,
        totalBytes = totalBytes,
        startAddress = startAddress,
        ecmProfile = profile,
      ).collect { (prog, bytes) ->
        _state.update { it.copy(flashProgress = prog) }
        if (prog.isError) {
          setStatus(prog.statusText)
        } else if (prog.isComplete && bytes != null) {
          undoStack.clear()
          redoStack.clear()
          val cleanTag = profile.shortTag.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
          applyLoadedData(bytes, "ECM_${cleanTag}.bin", null, isModified = false)
          setStatus(prog.statusText)
        }
      }
    }
  }

  fun flashToSelectedHardware(
    profile: EcmTargetProfile = _state.value.selectedEcmProfile,
    startAddress: Int = _state.value.ecmStartAddress,
  ) {
    val st = _state.value
    val dev = st.hardwareDevices.find { it.id == st.selectedHardwareId }
    if (dev == null || !dev.isPhysicalLiveDevice) {
      setStatus("Connect and select a live Windows J2534, COM, or Bluetooth adapter first.")
      return
    }
    scope.launch {
      WindowsHardwareBridge.writeBinaryStream(
        device = dev,
        binaryData = st.data,
        startAddress = startAddress,
        ecmProfile = profile,
      ).collect { prog ->
        _state.update { it.copy(flashProgress = prog) }
        if (prog.isComplete || prog.isError) {
          setStatus(prog.statusText)
        }
      }
    }
  }

  fun readAllObdFaults() {
    val st = _state.value
    if (st.isScanningObd) return
    val dev = st.hardwareDevices.find { it.id == st.selectedHardwareId }
      ?: st.hardwareDevices.firstOrNull { it.isPhysicalLiveDevice }
    if (dev == null || !dev.isPhysicalLiveDevice) {
      val msg = "No live Windows J2534, COM serial, or Bluetooth OBD adapter connected."
      _state.update { it.copy(obdScanStageLabel = msg, statusMessage = msg) }
      return
    }
    scope.launch {
      _state.update { it.copy(isScanningObd = true, obdScanStageLabel = "Scanning OBD Modes 01/02/03/07/0A via ${dev.name}...") }
      val result = WindowsHardwareBridge.readAllObdFaults(
        device = dev,
        onStage = { stage -> _state.update { it.copy(obdScanStageLabel = stage) } }
      )
      _state.update {
        it.copy(
          isScanningObd = false,
          obdScanStageLabel = result.statusSummary,
          obdReadResult = result,
          statusMessage = result.statusSummary
        )
      }
    }
  }

  fun scanObdxDiagnostics(): Job? {
    val st = _state.value
    if (st.isScanningObd || st.isAutoConnectingObdx) return null
    return scope.launch {
      var dev = st.hardwareDevices.find { it.id == st.selectedHardwareId }
        ?: st.hardwareDevices.firstOrNull { it.isPhysicalLiveDevice }

      if (!st.obdxVerifiedConnected || dev == null || !dev.isPhysicalLiveDevice) {
        _state.update {
          it.copy(
            isAutoConnectingObdx = true,
            isScanningObd = true,
            obdScanStageLabel = "Probing Windows J2534, COM & BT SPP for VXDIAG VCX Nano / OBDX..."
          )
        }
        val autoRes = WindowsHardwareBridge.findAndAutoConnectObdxProVt()
        dev = autoRes.connectedDevice ?: autoRes.foundDevices.firstOrNull { it.isPhysicalLiveDevice }
        _state.update { cur ->
          val nextId = dev?.id
            ?: cur.selectedHardwareId?.takeIf { id -> autoRes.foundDevices.any { it.id == id } }
            ?: autoRes.foundDevices.firstOrNull()?.id
          cur.copy(
            hardwareDevices = autoRes.foundDevices,
            selectedHardwareId = nextId,
            isAutoConnectingObdx = false,
            obdxVerifiedConnected = autoRes.isLiveConnected,
            obdxAutoConnectBanner = autoRes.firmwareBanner,
            obdScanStageLabel = autoRes.statusMessage,
            statusMessage = autoRes.statusMessage
          )
        }
        if (!autoRes.isLiveConnected && (dev == null || !dev.isPhysicalLiveDevice)) {
          _state.update {
            it.copy(
              isScanningObd = false,
              obdReadResult = ObdReadResult(
                faults = emptyList(),
                milOn = false,
                rawFramesHex = emptyList(),
                protocolUsed = "VXDIAG VCX Nano Offline",
                statusSummary = autoRes.statusMessage,
                isError = true,
              )
            )
          }
          return@launch
        }
      } else {
        _state.update {
          it.copy(
            isScanningObd = true,
            obdScanStageLabel = "Scanning ${dev.name}..."
          )
        }
      }

      val target = dev!!
      val result = WindowsHardwareBridge.readAllObdFaults(
        device = target,
        onStage = { stage -> _state.update { it.copy(obdScanStageLabel = stage) } }
      )
      _state.update {
        it.copy(
          isScanningObd = false,
          isAutoConnectingObdx = false,
          obdScanStageLabel = result.statusSummary,
          obdReadResult = result,
          statusMessage = result.statusSummary
        )
      }
    }
  }

  fun clearAllObdFaults() {
    val st = _state.value
    if (st.isScanningObd) return
    val dev = st.hardwareDevices.find { it.id == st.selectedHardwareId }
      ?: st.hardwareDevices.firstOrNull { it.isPhysicalLiveDevice }
    if (dev == null || !dev.isPhysicalLiveDevice) {
      val msg = "No live Windows J2534, COM serial, or Bluetooth OBD adapter connected."
      _state.update { it.copy(obdScanStageLabel = msg, statusMessage = msg) }
      return
    }
    scope.launch {
      _state.update { it.copy(isScanningObd = true, obdScanStageLabel = "Sending SAE Mode 04 + UDS 0x14 ClearDTC via ${dev.name}...") }
      val clearRes = WindowsHardwareBridge.clearAllObdFaults(
        device = dev,
        onStage = { stage -> _state.update { it.copy(obdScanStageLabel = stage) } }
      )
      val postRead = if (clearRes.rawResponseHex.isNotBlank()) {
        WindowsHardwareBridge.readAllObdFaults(
          device = dev,
          onStage = { stage -> _state.update { it.copy(obdScanStageLabel = stage) } }
        )
      } else {
        null
      }
      _state.update {
        it.copy(
          isScanningObd = false,
          obdScanStageLabel = clearRes.message,
          obdClearResult = clearRes,
          obdReadResult = postRead ?: it.obdReadResult,
          statusMessage = clearRes.message
        )
      }
    }
  }

  fun buildObdReportText(): String {
    val st = _state.value
    val devName = st.hardwareDevices.find { it.id == st.selectedHardwareId }?.name ?: "Windows OBD Adapter"
    val res = st.obdReadResult ?: return "No OBD scan run yet on $devName."
    return ObdFaultEngine.formatDiagnosticReport(res, devName)
  }

  private fun pushUndo(data: ByteArray) {
    if (undoStack.size >= 32) undoStack.removeLast()
    undoStack.push(data.clone())
    redoStack.clear()
    _state.update { it.copy(canUndo = true, canRedo = false) }
  }

  private fun recordMacro(step: MacroStep) {
    if (_state.value.isRecordingMacro) {
      _state.update { it.copy(recordedMacroSteps = it.recordedMacroSteps + step) }
    }
  }

  private fun recordSnapshotAuto(note: String) {
    val st = _state.value
    val crc = ChecksumManager.shared.computeCrc32Hex(st.data)
    if (st.snapshots.firstOrNull()?.crc32Hex == crc) return
    val changed = st.data.indices.count { i -> i < st.baselineData.size && st.data[i] != st.baselineData[i] }
    val snap = DesktopSnapshot(
      id = "snap_auto_${System.currentTimeMillis()}_${st.snapshots.size}",
      timestampMs = System.currentTimeMillis(),
      note = note,
      crc32Hex = crc,
      bytesChanged = changed,
      data = st.data.clone()
    )
    _state.update { it.copy(snapshots = (listOf(snap) + it.snapshots).take(24)) }
  }

  private fun applyLoadedData(bytes: ByteArray, fileName: String, filePath: String?, isModified: Boolean) {
    val baseline = bytes.clone()
    val ecu = WinOlsEngine.detectEcuFamily(bytes, fileName)
    val xdf = TunerProXdfEngine.autoDetectProfile(fileName, bytes)
    val projMaps = WinOlsEngine.buildDefaultProjectMaps(xdf, ecu, bytes, baseline)
    val potMaps = WinOlsEngine.scanPotentialMaps(bytes, baseline)
    val report = ChecksumManager.shared.verifyBinary(bytes, ecu)
    val strings = StructureDetector.extractStrings(bytes)
    val sigs = StructureDetector.detectSignatures(bytes)
    val index = ParameterIndexEngine.buildFullParameterIndex(
      data = bytes,
      activeXdfProfile = xdf,
      availableXdfProfiles = _state.value.availableXdfProfiles,
      projectMaps = projMaps,
      potentialMaps = potMaps,
      activeStructure = null,
      extractedStrings = strings,
    )
    val mapTableIndex = MapTableIndexEngine.buildIndex(
      data = bytes,
      activeXdfProfile = xdf,
      availableXdfProfiles = _state.value.availableXdfProfiles,
      projectMaps = projMaps,
      potentialMaps = potMaps,
      includeSuiteCatalog = true,
    )
    val initSnap = DesktopSnapshot(
      id = "snap_init_${System.currentTimeMillis()}",
      timestampMs = System.currentTimeMillis(),
      note = "Baseline Load ($fileName)",
      crc32Hex = report.crc32Hex,
      bytesChanged = 0,
      data = baseline,
    )
    _state.update {
      it.copy(
        fileName = fileName,
        filePath = filePath,
        data = bytes,
        baselineData = baseline,
        isModified = isModified,
        selectedOffset = 0,
        highlightedRange = if (bytes.isNotEmpty()) 0..0 else null,
        inspection = if (bytes.isNotEmpty()) DataInspector.inspect(bytes, 0) else null,
        ecuFamily = ecu,
        selectedEcmProfile = EcmFlashProtocol.suggestEcmProfile(ecu, bytes.size),
        checksumReport = report,
        activeXdfProfile = xdf,
        winOlsProjectMaps = projMaps,
        winOlsPotentialMaps = potMaps,
        selectedWinOlsMapId = (projMaps.firstOrNull() ?: potMaps.firstOrNull())?.id,
        indexedParameters = index,
        indexedMapsAndTables = mapTableIndex,
        extractedStrings = strings,
        detectedSignatures = sigs,
        snapshots = listOf(initSnap),
        canUndo = false,
        canRedo = false,
      )
    }
  }

  private fun applyModifiedData(newData: ByteArray) {
    val st = _state.value
    val baseline = st.baselineData
    val xdf = st.activeXdfProfile?.let { TunerProXdfEngine.populateProfile(it, newData) }
    val projMaps = st.winOlsProjectMaps.map { m ->
      m.copy(isModifiedFromBaseline = WinOlsEngine.isRangeModified(baseline, newData, m.address, m.totalByteLength))
    }
    val potMaps = st.winOlsPotentialMaps.map { m ->
      m.copy(isModifiedFromBaseline = WinOlsEngine.isRangeModified(baseline, newData, m.address, m.totalByteLength))
    }
    val report = ChecksumManager.shared.verifyBinary(newData, st.ecuFamily)
    val strings = StructureDetector.extractStrings(newData)
    val sigs = StructureDetector.detectSignatures(newData)
    val index = ParameterIndexEngine.buildFullParameterIndex(
      data = newData,
      activeXdfProfile = xdf,
      availableXdfProfiles = st.availableXdfProfiles,
      projectMaps = projMaps,
      potentialMaps = potMaps,
      activeStructure = null,
      extractedStrings = strings,
    )
    val mapTableIndex = MapTableIndexEngine.buildIndex(
      data = newData,
      activeXdfProfile = xdf,
      availableXdfProfiles = st.availableXdfProfiles,
      projectMaps = projMaps,
      potentialMaps = potMaps,
      includeSuiteCatalog = true,
    )
    val safeOffset = st.selectedOffset.coerceIn(0, (newData.size - 1).coerceAtLeast(0))
    _state.update {
      it.copy(
        data = newData,
        isModified = true,
        selectedOffset = safeOffset,
        inspection = if (newData.isNotEmpty()) DataInspector.inspect(newData, safeOffset) else null,
        checksumReport = report,
        activeXdfProfile = xdf,
        winOlsProjectMaps = projMaps,
        winOlsPotentialMaps = potMaps,
        indexedParameters = index,
        indexedMapsAndTables = mapTableIndex,
        extractedStrings = strings,
        detectedSignatures = sigs,
        canUndo = undoStack.isNotEmpty(),
      )
    }
  }

  private fun rebuildParameterIndex() {
    val st = _state.value
    val index = ParameterIndexEngine.buildFullParameterIndex(
      data = st.data,
      activeXdfProfile = st.activeXdfProfile,
      availableXdfProfiles = st.availableXdfProfiles,
      projectMaps = st.winOlsProjectMaps,
      potentialMaps = st.winOlsPotentialMaps,
      activeStructure = null,
      extractedStrings = st.extractedStrings,
    )
    val mapTableIndex = MapTableIndexEngine.buildIndex(
      data = st.data,
      activeXdfProfile = st.activeXdfProfile,
      availableXdfProfiles = st.availableXdfProfiles,
      projectMaps = st.winOlsProjectMaps,
      potentialMaps = st.winOlsPotentialMaps,
      includeSuiteCatalog = true,
    )
    _state.update { it.copy(indexedParameters = index, indexedMapsAndTables = mapTableIndex) }
  }

  fun setStatus(msg: String) {
    _state.update { it.copy(statusMessage = msg) }
  }
}
