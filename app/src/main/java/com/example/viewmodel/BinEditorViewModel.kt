package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.BinaryDocument
import com.example.model.BinaryStats
import com.example.model.ChecksumHelper
import com.example.model.DataInspector
import com.example.model.DecodedInspection
import com.example.model.DetectedSignature
import com.example.model.ExportFormat
import com.example.model.ExtractedString
import com.example.model.HptConverter
import com.example.model.ParsedStructField
import com.example.model.ParsedStructure
import com.example.model.SampleBinaries
import com.example.model.SampleBinaryItem
import com.example.model.StructFieldDefinition
import com.example.model.StructTemplate
import com.example.model.StructureDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.ArrayDeque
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
  BYTE_VALUE              // Numeric / byte value
}

data class SearchMatchItem(
  val offset: Int,
  val length: Int,
  val hexPreview: String,
  val asciiPreview: String,
)

data class SearchState(
  val query: String = "",
  val searchMode: SearchMode = SearchMode.HEX_PATTERN,
  val isHex: Boolean = true,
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

data class BinEditorUiState(
  val document: BinaryDocument = BinaryDocument(),
  val activeTab: ActiveTab = ActiveTab.HEX_EDITOR,
  val isSideBySideView: Boolean = true, // Side-by-side raw hex + structured fields!
  val selectedOffset: Int = 0,
  val highlightedRange: IntRange? = null, // Range of bytes highlighted when a struct field is selected
  val inspection: DecodedInspection? = null,
  val stats: BinaryStats? = null,
  val searchState: SearchState = SearchState(),
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val bytesPerRow: Int = 8, // 8 bytes is optimal for mobile side-by-side; 16 for wide
  val currentPage: Int = 0,
  val pageSize: Int = 512,
  val uiMessage: UiMessage? = null,
  val isSavingOrLoading: Boolean = false,
  // Structured interpretation state
  val availableTemplates: List<StructTemplate> = StructureDetector.builtInTemplates,
  val activeTemplate: StructTemplate? = StructureDetector.builtInTemplates.firstOrNull(),
  val activeStructure: ParsedStructure? = null,
  val structStartOffset: Int = 0,
  val selectedStructFieldIndex: Int = -1,
  val detectedSignatures: List<DetectedSignature> = emptyList(),
  val extractedStrings: List<ExtractedString> = emptyList(),
)

class BinEditorViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(BinEditorUiState())
  val uiState: StateFlow<BinEditorUiState> = _uiState.asStateFlow()

  private val _shortcutActionFlow = MutableSharedFlow<DesktopShortcutAction>(extraBufferCapacity = 5)
  val shortcutActionFlow: SharedFlow<DesktopShortcutAction> = _shortcutActionFlow.asSharedFlow()

  private val undoStack = ArrayDeque<ByteArray>(25)
  private val redoStack = ArrayDeque<ByteArray>(25)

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
          triggerShortcut(DesktopShortcutAction.Devices)
          return true
        }
        android.view.KeyEvent.KEYCODE_H -> {
          triggerShortcut(DesktopShortcutAction.HptConvert)
          return true
        }
        android.view.KeyEvent.KEYCODE_I -> {
          triggerShortcut(DesktopShortcutAction.TypeInterpreter)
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
      _uiState.update { it.copy(bytesPerRow = count) }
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
          context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
            stream.write(doc.data)
            stream.flush()
          } ?: throw IllegalStateException("Failed to open output stream")
        }

        _uiState.update {
          it.copy(
            document = it.document.copy(isModified = false),
            isSavingOrLoading = false,
            uiMessage = UiMessage("Saved to ${doc.fileName} (${doc.data.size} bytes)"),
          )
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

        _uiState.update {
          it.copy(
            document = it.document.copy(uri = newUri, fileName = name, isModified = false),
            isSavingOrLoading = false,
            uiMessage = UiMessage("Successfully saved as $name (${bytes.size} bytes)"),
          )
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

    _uiState.update {
      it.copy(
        document = it.document.copy(data = newData, isModified = isModified),
        selectedOffset = offset,
        inspection = decoded,
        stats = stats,
        detectedSignatures = signatures,
        extractedStrings = extractedStrings,
        activeStructure = parsedStruct,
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
    if (query.isBlank()) {
      _uiState.update { it.copy(searchState = it.searchState.copy(query = "", matches = emptyList(), activeIndex = -1)) }
      return
    }

    val data = _uiState.value.document.data
    if (data.isEmpty()) return

    val matches = mutableListOf<SearchMatchItem>()

    when (mode) {
      SearchMode.HEX_PATTERN -> {
        val pattern = parseHexWithWildcards(query)
        if (pattern == null || pattern.isEmpty()) {
          _uiState.update {
            it.copy(
              searchState = it.searchState.copy(query = query, searchMode = mode, isHex = true),
              uiMessage = UiMessage("Invalid hex pattern. Use e.g. '48 65 6C' or '48 ?? 6C'", isError = true)
            )
          }
          return
        }

        val patternLen = pattern.size
        val maxIndex = data.size - patternLen
        for (i in 0..maxIndex) {
          var matched = true
          for (j in 0 until patternLen) {
            val expected = pattern[j]
            if (expected != null) {
              val actual = data[i + j].toInt() and 0xFF
              if (actual != expected) {
                matched = false
                break
              }
            }
          }
          if (matched) {
            matches.add(createMatchItem(data, i, patternLen))
          }
        }
      }

      SearchMode.ASCII_CASE_INSENSITIVE -> {
        val lowerQuery = query.lowercase()
        val queryLen = lowerQuery.length
        val maxIndex = data.size - queryLen
        for (i in 0..maxIndex) {
          var matched = true
          for (j in 0 until queryLen) {
            val actualChar = (data[i + j].toInt() and 0xFF).toChar().lowercaseChar()
            if (actualChar != lowerQuery[j]) {
              matched = false
              break
            }
          }
          if (matched) {
            matches.add(createMatchItem(data, i, queryLen))
          }
        }
      }

      SearchMode.ASCII_EXACT -> {
        val targetBytes = query.toByteArray(Charsets.UTF_8)
        val queryLen = targetBytes.size
        val maxIndex = data.size - queryLen
        for (i in 0..maxIndex) {
          var matched = true
          for (j in 0 until queryLen) {
            if (data[i + j] != targetBytes[j]) {
              matched = false
              break
            }
          }
          if (matched) {
            matches.add(createMatchItem(data, i, queryLen))
          }
        }
      }

      SearchMode.BYTE_VALUE -> {
        val intVal = query.trim().toIntOrNull()
        if (intVal != null && intVal in 0..255) {
          val b = intVal.toByte()
          for (i in data.indices) {
            if (data[i] == b) {
              matches.add(createMatchItem(data, i, 1))
            }
          }
        } else {
          _uiState.update {
            it.copy(
              searchState = it.searchState.copy(query = query, searchMode = mode),
              uiMessage = UiMessage("Enter a valid byte value (0 - 255)", isError = true)
            )
          }
          return
        }
      }
    }

    val firstMatch = if (matches.isNotEmpty()) 0 else -1
    _uiState.update {
      it.copy(
        searchState = it.searchState.copy(
          query = query,
          searchMode = mode,
          isHex = mode == SearchMode.HEX_PATTERN,
          matches = matches,
          activeIndex = firstMatch,
        ),
        uiMessage = if (matches.isEmpty()) UiMessage("No matches found for '$query'") else UiMessage("Found ${matches.size} match(es)"),
      )
    }

    if (matches.isNotEmpty()) {
      selectOffset(matches[0].offset)
    }
  }

  private fun createMatchItem(data: ByteArray, offset: Int, length: Int): SearchMatchItem {
    val previewEnd = minOf(offset + length, minOf(offset + 8, data.size))
    val hexTokens = mutableListOf<String>()
    val asciiChars = StringBuilder()
    for (idx in offset until previewEnd) {
      val u = data[idx].toInt() and 0xFF
      hexTokens.add("%02X".format(u))
      asciiChars.append(if (u in 32..126) u.toChar() else '.')
    }
    val hexPreview = hexTokens.joinToString(" ") + if (length > 8) "..." else ""
    val asciiPreview = asciiChars.toString() + if (length > 8) "..." else ""

    return SearchMatchItem(
      offset = offset,
      length = length,
      hexPreview = hexPreview,
      asciiPreview = asciiPreview
    )
  }

  private fun parseHexWithWildcards(query: String): List<Int?>? {
    val clean = query.trim().replace("0x", "", ignoreCase = true).replace(",", " ")
    val tokens = clean.split("\\s+".toRegex()).filter { it.isNotBlank() }

    val result = mutableListOf<Int?>()

    // If spaces were provided (e.g. "48 ?? 6C" or "48 65 6C")
    if (tokens.size > 1 || tokens.any { it == "??" || it == "?" || it == "*" }) {
      for (tok in tokens) {
        if (tok == "??" || tok == "?" || tok == "*" || tok.equals("XX", ignoreCase = true)) {
          result.add(null)
        } else {
          val parsed = tok.toIntOrNull(16) ?: return null
          if (parsed !in 0..255) return null
          result.add(parsed)
        }
      }
      return result
    }

    // Single unbroken string like "48656C6C6F" or "48??6C"
    val single = tokens.firstOrNull() ?: return null
    if (single.length % 2 != 0) return null
    for (i in 0 until single.length step 2) {
      val pair = single.substring(i, i + 2)
      if (pair == "??" || pair.equals("XX", ignoreCase = true)) {
        result.add(null)
      } else {
        val parsed = pair.toIntOrNull(16) ?: return null
        result.add(parsed)
      }
    }
    return result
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
    val targetBytes = if (isHex) parseHexQuery(searchQuery) else searchQuery.toByteArray(Charsets.UTF_8)
    val replacementBytes = if (isHex) parseHexQuery(replaceQuery) else replaceQuery.toByteArray(Charsets.UTF_8)

    if (targetBytes == null || replacementBytes == null || targetBytes.isEmpty()) {
      showMessage("Invalid search or replace pattern", isError = true)
      return
    }

    val current = _uiState.value.document.data
    val matches = _uiState.value.searchState.matches

    if (matches.isEmpty()) {
      showMessage("No matches to replace", isError = true)
      return
    }

    pushUndo(current)

    if (replaceAll) {
      var modified = current
      for (match in matches.reversed()) {
        val offset = match.offset
        val before = modified.copyOfRange(0, offset)
        val after = modified.copyOfRange(offset + match.length, modified.size)
        modified = before + replacementBytes + after
      }
      applyNewData(modified, isModified = true)
      _uiState.update { it.copy(searchState = SearchState()) }
      showMessage("Replaced ${matches.size} occurrence(s)")
    } else {
      val activeIdx = _uiState.value.searchState.activeIndex.coerceAtLeast(0)
      val match = matches[activeIdx]
      val offset = match.offset
      val before = current.copyOfRange(0, offset)
      val after = current.copyOfRange(offset + match.length, current.size)
      val modified = before + replacementBytes + after

      applyNewData(modified, isModified = true)
      showMessage("Replaced match at 0x%04X".format(offset))
      search(searchQuery, isHex)
    }
  }

  private fun parseHexQuery(hex: String): ByteArray? {
    val clean = hex.replace("0x", "", ignoreCase = true).replace(" ", "").replace(",", "")
    if (clean.length % 2 != 0) return null
    return try {
      val bytes = ByteArray(clean.length / 2)
      for (i in bytes.indices) {
        val byteStr = clean.substring(i * 2, i * 2 + 2)
        bytes[i] = byteStr.toInt(16).toByte()
      }
      bytes
    } catch (_: Exception) {
      null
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
}
