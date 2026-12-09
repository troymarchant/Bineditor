package com.example.model

import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

sealed class MacroStep {
  abstract val label: String

  data class FindReplaceBytes(
    val findHex: String,
    val replaceHex: String,
    val replaceAll: Boolean = true,
  ) : MacroStep() {
    override val label: String
      get() = "Find/Replace $findHex -> $replaceHex (${if (replaceAll) "All" else "First"})"
  }

  data class WriteBytes(
    val offset: Int,
    val bytesHex: String,
  ) : MacroStep() {
    override val label: String
      get() = "Write [$bytesHex] @ 0x%04X".format(Locale.US, offset)
  }

  data class TableOperation(
    val tableStartOffset: Int,
    val rows: Int,
    val cols: Int,
    val selection: TableSelectionRange,
    val mode: InterpolationMode,
    val operand: Double = 0.0,
  ) : MacroStep() {
    override val label: String
      get() = "${mode.label} (${rows}×${cols} @ 0x%04X, op=${"%.1f".format(Locale.US, operand)})".format(Locale.US, tableStartOffset)
  }

  data class FixEcuChecksums(
    val ecuFamily: EcuFamily? = null, // null = auto-detect per file
  ) : MacroStep() {
    override val label: String
      get() = "Verify & Repair ECU Checksums (${ecuFamily?.shortLabel ?: "Auto-Detect"})"
  }
}

data class MacroScript(
  val id: String,
  val name: String,
  val description: String,
  val steps: List<MacroStep>,
  val createdTimestampMs: Long = System.currentTimeMillis(),
)

data class BatchInputFile(
  val id: String,
  val fileName: String,
  val data: ByteArray,
)

data class BatchFileResult(
  val fileName: String,
  val detectedEcu: EcuFamily,
  val originalBytes: Int,
  val bytesChanged: Int,
  val beforeCrc32: String,
  val afterCrc32: String,
  val verifiedBlocksAfter: Int,
  val mismatchedBlocksAfter: Int,
  val statusMessage: String,
  val processedData: ByteArray,
) {
  val isCleanVerified: Boolean
    get() = mismatchedBlocksAfter == 0
}

/**
 * Reusable Macro Script & Multi-File Batch Processing Engine.
 * Supports executing recorded editing operations and automated checksum verification & correction
 * across multiple selected binary files.
 */
object MacroBatchEngine {

  val builtInScripts: List<MacroScript> = listOf(
    MacroScript(
      id = "macro_auto_checksum_repair",
      name = "Verify & Auto-Fix All ECU Checksums",
      description = "Detects Bosch EDC16/ME7/MED17, GM E38/LS1, Siemens & CRC32 trailers and repairs all mismatched checksum blocks.",
      steps = listOf(MacroStep.FixEcuChecksums(ecuFamily = null))
    ),
    MacroScript(
      id = "macro_smooth_timing_and_crc",
      name = "Smooth 8×8 Calibration Block + Fix Checksums",
      description = "Runs Gaussian smoothing on primary 0x0040 8×8 block, applies +2% fueling trim, and repairs ECU checksums.",
      steps = listOf(
        MacroStep.TableOperation(
          tableStartOffset = 0x0040,
          rows = 8,
          cols = 8,
          selection = TableSelectionRange(0, 0, 7, 7),
          mode = InterpolationMode.SMOOTH_GAUSSIAN,
          operand = 0.0
        ),
        MacroStep.FixEcuChecksums(ecuFamily = null)
      )
    ),
  )

  fun executeMacroOnBinary(
    data: ByteArray,
    script: MacroScript,
    checksumManager: ChecksumManager = ChecksumManager.shared,
    fileName: String = "",
  ): ByteArray {
    var working = data.clone()
    script.steps.forEach { step ->
      working = applyStep(working, step, checksumManager, fileName)
    }
    return working
  }

  private fun applyStep(
    data: ByteArray,
    step: MacroStep,
    checksumManager: ChecksumManager,
    fileName: String,
  ): ByteArray {
    return when (step) {
      is MacroStep.FindReplaceBytes -> {
        val findBytes = parseHexBytes(step.findHex)
        val replaceBytes = parseHexBytes(step.replaceHex)
        if (findBytes.isEmpty() || replaceBytes.isEmpty() || findBytes.size > data.size) {
          data
        } else {
          val copy = data.clone()
          var i = 0
          while (i <= copy.size - findBytes.size) {
            var matched = true
            for (k in findBytes.indices) {
              if (copy[i + k] != findBytes[k]) {
                matched = false
                break
              }
            }
            if (matched) {
              val len = minOf(replaceBytes.size, copy.size - i)
              System.arraycopy(replaceBytes, 0, copy, i, len)
              if (!step.replaceAll) break
              i += maxOf(1, len)
            } else {
              i++
            }
          }
          copy
        }
      }

      is MacroStep.WriteBytes -> {
        val writeBytes = parseHexBytes(step.bytesHex)
        if (writeBytes.isEmpty() || step.offset !in data.indices) {
          data
        } else {
          val copy = data.clone()
          val count = minOf(writeBytes.size, copy.size - step.offset)
          System.arraycopy(writeBytes, 0, copy, step.offset, count)
          copy
        }
      }

      is MacroStep.TableOperation -> {
        if (step.tableStartOffset + (step.rows * step.cols) <= data.size) {
          TableMathEngine.applyOperation(
            data = data,
            tableStartOffset = step.tableStartOffset,
            rows = step.rows,
            cols = step.cols,
            selection = step.selection,
            mode = step.mode,
            operand = step.operand,
          )
        } else {
          data
        }
      }

      is MacroStep.FixEcuChecksums -> {
        val (fixed, _) = checksumManager.verifyAndRepairBinary(data, step.ecuFamily, fileName)
        fixed
      }
    }
  }

  fun runBatch(
    files: List<BatchInputFile>,
    selectedScript: MacroScript?,
    enforceChecksumRepair: Boolean = true,
    ecuFamilyOverride: EcuFamily? = null,
    checksumManager: ChecksumManager = ChecksumManager.shared,
  ): List<BatchFileResult> {
    return files.map { file ->
      val detectedEcu = ecuFamilyOverride ?: WinOlsEngine.detectEcuFamily(file.data, file.fileName)
      val beforeCrc = checksumManager.computeCrc32Hex(file.data)
      var working = if (selectedScript != null) {
        executeMacroOnBinary(file.data, selectedScript, checksumManager, file.fileName)
      } else {
        file.data.clone()
      }

      val finalReport = if (enforceChecksumRepair) {
        val (repaired, report) = checksumManager.verifyAndRepairBinary(working, detectedEcu, file.fileName)
        working = repaired
        report
      } else {
        checksumManager.verifyBinary(working, detectedEcu)
      }

      val changedBytes = file.data.indices.count { idx ->
        idx < working.size && file.data[idx] != working[idx]
      }
      val statusMsg = when {
        finalReport.allValid && changedBytes > 0 -> "Modified $changedBytes B • All ECU checksums VERIFIED"
        finalReport.allValid -> "No changes needed • Checksums VERIFIED"
        else -> "${finalReport.mismatchedBlockCount} checksum block(s) still mismatched"
      }

      BatchFileResult(
        fileName = file.fileName,
        detectedEcu = detectedEcu,
        originalBytes = file.data.size,
        bytesChanged = changedBytes,
        beforeCrc32 = beforeCrc,
        afterCrc32 = finalReport.crc32Hex,
        verifiedBlocksAfter = finalReport.verifiedBlockCount,
        mismatchedBlocksAfter = finalReport.mismatchedBlockCount,
        statusMessage = statusMsg,
        processedData = working,
      )
    }
  }

  fun buildBatchZipBytes(results: List<BatchFileResult>): ByteArray {
    val bos = ByteArrayOutputStream()
    ZipOutputStream(bos).use { zos ->
      val manifest = buildString {
        appendLine("HexBin Batch Processing Integrity Report")
        appendLine("Files Processed: ${results.size}")
        appendLine("----------------------------------------")
        results.forEach { res ->
          appendLine("${res.fileName} | ECU=${res.detectedEcu.shortLabel} | BeforeCRC=${res.beforeCrc32} -> AfterCRC=${res.afterCrc32} | Changed=${res.bytesChanged}B | Verified=${res.verifiedBlocksAfter} Mismatched=${res.mismatchedBlocksAfter}")
        }
      }.toByteArray(Charsets.UTF_8)
      zos.putNextEntry(ZipEntry("BATCH_INTEGRITY_REPORT.txt"))
      zos.write(manifest)
      zos.closeEntry()

      results.forEachIndexed { idx, res ->
        val safeName = res.fileName.ifBlank { "processed_${idx + 1}.bin" }
        zos.putNextEntry(ZipEntry(safeName))
        zos.write(res.processedData)
        zos.closeEntry()
      }
    }
    return bos.toByteArray()
  }

  fun parseHexBytes(hex: String): ByteArray {
    val tokens = hex.trim().split(Regex("[\\s,]+")).filter { it.isNotBlank() }
    if (tokens.size == 1 && tokens[0].length > 2 && tokens[0].length % 2 == 0) {
      val clean = tokens[0]
      return ByteArray(clean.length / 2) { i ->
        clean.substring(i * 2, i * 2 + 2).toIntOrNull(16)?.toByte() ?: 0
      }
    }
    return tokens.mapNotNull { t ->
      t.removePrefix("0x").removePrefix("0X").toIntOrNull(16)?.toByte()
    }.toByteArray()
  }
}
