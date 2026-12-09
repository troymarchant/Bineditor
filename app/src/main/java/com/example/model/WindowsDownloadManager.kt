package com.example.model

import android.app.DownloadManager
import android.content.ClipData
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

data class WindowsSavedDownload(
  val artifact: WindowsDownloadArtifact,
  val savedUri: Uri?,
  val shareUri: Uri?,
  val displayPath: String,
  val sha256Short: String,
)

/**
 * Performs real binary/script downloads directly into Android's Downloads/HexBin/ folder
 * (via MediaStore.Downloads on API 29+ without storage permissions, or app Downloads fallback),
 * verifies non-zero byte counts on disk after flushing/syncing, and prepares a FileProvider URI
 * with ClipData for reliable Sharing / Sending to a Windows PC.
 */
object WindowsDownloadManager {

  fun saveArtifactToDownloads(
    context: Context,
    artifact: WindowsDownloadArtifact,
  ): WindowsSavedDownload {
    require(artifact.bytes.isNotEmpty()) { "Windows artifact payload is empty" }
    val sha256Short = computeSha256Short(artifact.bytes)

    // 1. Always write and sync a verified shareable copy inside cacheDir/windows_downloads
    val shareDir = File(context.cacheDir, "windows_downloads").apply { mkdirs() }
    val cachedFile = File(shareDir, artifact.fileName)
    writeVerifiedFileBytes(cachedFile, artifact.bytes)
    val shareUri = runCatching {
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cachedFile)
    }.getOrNull()

    // 2. Write and sync an app-scoped external Downloads backup so a verified non-empty file always exists
    val baseDownloads = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    val appOutDir = File(baseDownloads, "HexBin").apply { mkdirs() }
    val appOutFile = File(appOutDir, artifact.fileName)
    writeVerifiedFileBytes(appOutFile, artifact.bytes)

    var savedUri: Uri? = null
    var displayPath = "Downloads/HexBin/${artifact.fileName}"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val resolver = context.contentResolver
      // Remove any previous app-owned copy or stale 0-byte row with the same name in Downloads/HexBin
      cleanupExistingDownloadRows(resolver, artifact.fileName)

      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, artifact.fileName)
        put(MediaStore.Downloads.MIME_TYPE, resolveMediaStoreMime(artifact))
        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/HexBin")
        put(MediaStore.MediaColumns.SIZE, artifact.bytes.size.toLong())
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
      val insertedUri = runCatching {
        resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
      }.getOrNull()

      if (insertedUri != null) {
        val wrote = runCatching {
          writeBytesToUriReliably(resolver, insertedUri, artifact.bytes)
          val publishValues = ContentValues().apply {
            put(MediaStore.Downloads.IS_PENDING, 0)
            put(MediaStore.MediaColumns.SIZE, artifact.bytes.size.toLong())
          }
          resolver.update(insertedUri, publishValues, null, null)

          val verifiedCount = measureUriByteCount(resolver, insertedUri)
          if (verifiedCount < artifact.bytes.size.toLong()) {
            throw IOException(
              "MediaStore verification failed for ${artifact.fileName}: wrote ${artifact.bytes.size} B, read back $verifiedCount B"
            )
          }
          triggerMediaScanIfPathAvailable(context, resolver, insertedUri)
          true
        }.getOrElse {
          // Clean up broken 0-byte or IS_PENDING=1 row so empty files are never left in Downloads/HexBin
          runCatching { resolver.delete(insertedUri, null, null) }
          false
        }

        if (wrote) {
          savedUri = insertedUri
          displayPath = "Downloads/HexBin/${artifact.fileName}"
        }
      }
    }

    // 3. Fallback when MediaStore.Downloads is unavailable or fails verification (e.g. older API or restricted FUSE)
    if (savedUri == null) {
      savedUri = runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", appOutFile)
      }.getOrElse { Uri.fromFile(appOutFile) }
      displayPath = appOutFile.absolutePath
    }

    return WindowsSavedDownload(
      artifact = artifact,
      savedUri = savedUri,
      shareUri = shareUri ?: savedUri,
      displayPath = displayPath,
      sha256Short = sha256Short,
    )
  }

  /**
   * Writes [artifact] bytes cleanly to a user-selected SAF URI (from CreateDocument),
   * flushes and syncs the descriptor, and verifies that the written byte count matches [artifact.bytes.size].
   */
  fun saveArtifactToUri(
    context: Context,
    artifact: WindowsDownloadArtifact,
    targetUri: Uri,
  ): WindowsSavedDownload {
    require(artifact.bytes.isNotEmpty()) { "Windows artifact payload is empty" }
    val resolver = context.contentResolver
    writeBytesToUriReliably(resolver, targetUri, artifact.bytes)
    val verifiedBytes = measureUriByteCount(resolver, targetUri)
    if (verifiedBytes in 0 until artifact.bytes.size.toLong()) {
      throw IOException("Destination file only received $verifiedBytes of ${artifact.bytes.size} bytes")
    }
    return createSavedRecordFromUri(context, artifact, targetUri)
  }

  fun createSavedRecordFromUri(
    context: Context,
    artifact: WindowsDownloadArtifact,
    targetUri: Uri,
  ): WindowsSavedDownload {
    val shareDir = File(context.cacheDir, "windows_downloads").apply { mkdirs() }
    val cachedFile = File(shareDir, artifact.fileName)
    writeVerifiedFileBytes(cachedFile, artifact.bytes)
    val shareUri = runCatching {
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cachedFile)
    }.getOrNull()
    val prettyName = resolveUriDisplayName(context.contentResolver, targetUri)
      ?: targetUri.lastPathSegment?.substringAfterLast('/')
      ?: artifact.fileName
    return WindowsSavedDownload(
      artifact = artifact,
      savedUri = targetUri,
      shareUri = shareUri ?: targetUri,
      displayPath = prettyName,
      sha256Short = computeSha256Short(artifact.bytes),
    )
  }

  private fun resolveMediaStoreMime(artifact: WindowsDownloadArtifact): String {
    return when {
      artifact.fileName.endsWith(".zip", ignoreCase = true) -> "application/zip"
      artifact.fileName.endsWith(".ps1", ignoreCase = true) -> "text/plain"
      artifact.fileName.endsWith(".bat", ignoreCase = true) -> "text/plain"
      else -> artifact.mimeType
    }
  }

  private fun cleanupExistingDownloadRows(resolver: ContentResolver, fileName: String) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    runCatching {
      val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
      val args = arrayOf(fileName, "%${Environment.DIRECTORY_DOWNLOADS}/HexBin%")
      resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, selection, args)
    }
  }

  private fun writeVerifiedFileBytes(file: File, bytes: ByteArray) {
    FileOutputStream(file, false).use { fos ->
      fos.write(bytes)
      fos.flush()
      runCatching { fos.fd.sync() }
    }
    if (file.length() != bytes.size.toLong()) {
      throw IOException("Failed writing ${file.name}: expected ${bytes.size} B, got ${file.length()} B")
    }
  }

  private fun writeBytesToUriReliably(
    resolver: ContentResolver,
    uri: Uri,
    bytes: ByteArray,
  ) {
    // Prefer "rw" / "w" ParcelFileDescriptor with explicit channel truncate + fd.sync()
    // Avoids Android FUSE / DocumentsProvider "wt" mode bugs that can leave 0-byte files.
    val pfdWritten = runCatching {
      val pfd = resolver.openFileDescriptor(uri, "rw")
        ?: resolver.openFileDescriptor(uri, "w")
        ?: return@runCatching false
      pfd.use { descriptor ->
        FileOutputStream(descriptor.fileDescriptor).use { fos ->
          runCatching {
            fos.channel.truncate(0L)
            fos.channel.position(0L)
          }
          fos.write(bytes)
          fos.flush()
          runCatching { fos.fd.sync() }
        }
      }
      true
    }.getOrDefault(false)

    if (pfdWritten) return

    val stream = runCatching { resolver.openOutputStream(uri, "w") }.getOrNull()
      ?: runCatching { resolver.openOutputStream(uri) }.getOrNull()
      ?: throw IOException("Unable to open writable output stream for $uri")
    stream.use { out ->
      out.write(bytes)
      out.flush()
    }
  }

  private fun measureUriByteCount(resolver: ContentResolver, uri: Uri): Long {
    // 1. Try actual stream read-back first so cached/empty FUSE writes are immediately caught
    val streamCount = runCatching {
      resolver.openInputStream(uri)?.use { input ->
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
          val read = input.read(buf)
          if (read <= 0) break
          total += read
        }
        total
      }
    }.getOrNull()
    if (streamCount != null) return streamCount

    // 2. Fallback to ParcelFileDescriptor.statSize or OpenableColumns.SIZE only when stream could not be opened
    val statSize = runCatching {
      resolver.openFileDescriptor(uri, "r")?.use { it.statSize }
    }.getOrNull()
    if (statSize != null && statSize >= 0L) return statSize

    val queriedSize = runCatching {
      resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val col = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (col >= 0 && !cursor.isNull(col)) cursor.getLong(col) else null
        } else null
      }
    }.getOrNull()
    return queriedSize ?: -1L
  }

  private fun resolveUriDisplayName(resolver: ContentResolver, uri: Uri): String? {
    return runCatching {
      resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) cursor.getString(idx) else null
        } else null
      }
    }.getOrNull()
  }

  @Suppress("DEPRECATION")
  private fun triggerMediaScanIfPathAvailable(context: Context, resolver: ContentResolver, uri: Uri) {
    runCatching {
      resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val col = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
          val filePath = if (col >= 0) cursor.getString(col) else null
          if (!filePath.isNullOrBlank()) {
            MediaScannerConnection.scanFile(context, arrayOf(filePath), null, null)
          }
        }
      }
    }
  }

  fun shareDownloadedArtifact(context: Context, saved: WindowsSavedDownload): Boolean {
    val targetUri = saved.shareUri ?: saved.savedUri ?: return false
    return runCatching {
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = resolveMediaStoreMime(saved.artifact)
        putExtra(Intent.EXTRA_STREAM, targetUri)
        putExtra(Intent.EXTRA_SUBJECT, saved.artifact.fileName)
        putExtra(
          Intent.EXTRA_TEXT,
          "HexBin Windows 10/11 package (${saved.artifact.fileName}). Transfer to your Windows PC to run."
        )
        clipData = ClipData.newRawUri(saved.artifact.fileName, targetUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      val chooser = Intent.createChooser(intent, "Send ${saved.artifact.fileName} to Windows PC").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(chooser)
      true
    }.getOrDefault(false)
  }

  fun openDownloadedArtifact(context: Context, saved: WindowsSavedDownload): Boolean {
    val targetUri = saved.shareUri ?: saved.savedUri ?: return false
    val candidateMime = when {
      saved.artifact.fileName.endsWith(".zip", ignoreCase = true) -> "application/zip"
      saved.artifact.fileName.endsWith(".ps1", ignoreCase = true) ||
        saved.artifact.fileName.endsWith(".bat", ignoreCase = true) -> "text/plain"
      else -> saved.artifact.mimeType
    }

    val directOpened = runCatching {
      val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(targetUri, candidateMime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
      true
    }.getOrDefault(false)

    return if (directOpened) true else openDownloadsFolder(context)
  }

  fun openDownloadsFolder(context: Context): Boolean {
    return runCatching {
      val downloadsIntent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(downloadsIntent)
      true
    }.getOrDefault(false)
  }

  private fun computeSha256Short(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.take(6).joinToString("") { "%02x".format(it) }.uppercase()
  }
}
