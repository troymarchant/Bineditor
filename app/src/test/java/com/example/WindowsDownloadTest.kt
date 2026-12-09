package com.example

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.test.core.app.ApplicationProvider
import com.example.model.SampleBinaries
import com.example.model.WindowsDownloadManager
import com.example.model.WindowsPackageExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Base64
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WindowsDownloadTest {

  @Test
  fun `direct windows zip, bat, and ps1 downloads save valid files and compute sha256`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sample = SampleBinaries.list.first()

    val zipArtifact = WindowsPackageExporter.buildWindowsProgramZip(
      activeFileName = sample.name,
      activeBinaryData = sample.data,
      maps = emptyList(),
      stats = null,
    )
    assertEquals("HexBin_v21_Windows_Program.zip", zipArtifact.fileName)
    val savedZip = WindowsDownloadManager.saveArtifactToDownloads(context, zipArtifact)
    assertNotNull("Saved URI must be populated", savedZip.savedUri)
    assertNotNull("Share URI must be populated", savedZip.shareUri)
    assertTrue("SHA256 digest should be 12 uppercase hex chars", savedZip.sha256Short.length == 12)
    val cachedZip = File(context.cacheDir, "windows_downloads/${zipArtifact.fileName}")
    assertTrue("Cached share copy must exist", cachedZip.exists())
    assertEquals(zipArtifact.bytes.size.toLong(), cachedZip.length())

    val ps1Artifact = WindowsPackageExporter.buildStandalonePowerShellArtifact(sample.name)
    val ps1Text = ps1Artifact.bytes.toString(Charsets.UTF_8)
    assertTrue("Bundled Windows GUI must contain Light/Dark theme switch", ps1Text.contains("Light Theme"))
    assertTrue("Bundled Windows GUI must switch to Dark Theme", ps1Text.contains("Dark Theme"))
    assertTrue("v16.0 Windows GUI must launch separate fullscreen windows per tab", ps1Text.contains("Open-FullScreenTabWindow"))
    assertTrue("Fullscreen tab forms must maximize borderlessly", ps1Text.contains("Maximized") && ps1Text.contains("FormBorderStyle"))
    assertTrue("Every tab and fullscreen window must enable scrollbars", ps1Text.contains("AutoScroll = \$true") && ps1Text.contains("ScrollBars = \"Both\""))
    assertTrue("2D curve & panels must configure explicit horizontal/vertical scrollbars", ps1Text.contains("HorizontalScroll.Enabled = \$true") && ps1Text.contains("VerticalScroll.Enabled = \$true"))
    assertTrue("v16.0 Windows GUI must expose Byte Range Translator sidebar", ps1Text.contains("BYTE RANGE TRANSLATOR") && ps1Text.contains("Float32(LE)"))
    assertTrue("v16.0 Windows GUI must expose all 8 tabs including 2D Cal Table, Dependency Graph, and OBDX Diagnostics", ps1Text.contains("\"table2d\"") && ps1Text.contains("\"depgraph\"") && ps1Text.contains("\"obdx\""))
    assertTrue("OBDX tab must probe real Windows COM ports via System.IO.Ports.SerialPort", ps1Text.contains("System.IO.Ports.SerialPort") && ps1Text.contains("Zero-Simulation Policy"))
    assertTrue("OBDX workspace must decode ISO 15031-6 DTCs and require safety confirmation before Clear All", ps1Text.contains("Decode-Iso15031DtcList") && ps1Text.contains("Confirm-ClearAllDtcsSafetyDialog") && ps1Text.contains("Clear All DTCs (Mode 04)") && ps1Text.contains("MessageBoxButtons]::YesNo"))

    val savedPs1 = WindowsDownloadManager.saveArtifactToDownloads(context, ps1Artifact)
    assertTrue(savedPs1.displayPath.contains("HexBin_WinOLS_Desktop.ps1"))
    val cachedPs1 = File(context.cacheDir, "windows_downloads/${ps1Artifact.fileName}")
    assertEquals(ps1Artifact.bytes.size.toLong(), cachedPs1.length())
    assertTrue(cachedPs1.length() > 10_000L)

    // Verify every single entry inside the ZIP is non-empty and readable
    val zipEntries = mutableMapOf<String, Int>()
    ZipInputStream(ByteArrayInputStream(zipArtifact.bytes)).use { zis ->
      while (true) {
        val entry = zis.nextEntry ?: break
        val entryBytes = zis.readBytes()
        zipEntries[entry.name] = entryBytes.size
        assertTrue("ZIP entry ${entry.name} must not be empty", entryBytes.isNotEmpty())
        zis.closeEntry()
      }
    }
    assertTrue((zipEntries["HexBin_WinOLS_Desktop.ps1"] ?: 0) > 10_000)
    assertTrue((zipEntries["Launch_HexBin_Windows.bat"] ?: 0) > 100)
    assertTrue((zipEntries["README_WINDOWS.txt"] ?: 0) > 500)
    assertEquals(sample.data.size, zipEntries[sample.name])

    // Verify self-extracting .bat stays within cmd.exe 8191-char line limit and decodes intact
    val batArtifact = WindowsPackageExporter.buildSingleFileWindowsInstallerBat(sample.name)
    val batText = batArtifact.bytes.toString(Charsets.UTF_8)
    val batLines = batText.split("\r\n")
    assertTrue(
      "Every .bat line must stay well under cmd.exe 8191-char limit",
      batLines.all { it.length < 2000 }
    )
    val markerIdx = batLines.indexOf(":: ===HEXBIN_PAYLOAD_BEGIN===")
    assertTrue("Installer .bat must contain payload marker", markerIdx >= 0)
    val decodedFromBat = Base64.getDecoder().decode(
      batLines.drop(markerIdx + 1).joinToString("")
    ).toString(Charsets.UTF_8)
    assertEquals(ps1Text, decodedFromBat)

    val savedBat = WindowsDownloadManager.saveArtifactToDownloads(context, batArtifact)
    assertNotNull(savedBat.savedUri)
    assertTrue(savedBat.displayPath.contains("HexBin_v21_Windows_Installer.bat"))
    val extBat = File(
      File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "HexBin"),
      batArtifact.fileName
    )
    assertTrue("External Downloads fallback copy must exist", extBat.exists())
    assertEquals(batArtifact.bytes.size.toLong(), extBat.length())

    // Verify saveArtifactToUri writes exact bytes to a file:// URI destination (simulating Choose Save Folder)
    val manualDestFile = File(context.cacheDir, "saf_picked_copy.zip")
    val safFileUri = Uri.fromFile(manualDestFile)
    val safSaved = WindowsDownloadManager.saveArtifactToUri(context, zipArtifact, safFileUri)
    assertEquals(safFileUri, safSaved.savedUri)
    assertEquals(zipArtifact.bytes.size.toLong(), manualDestFile.length())
    assertTrue(manualDestFile.readBytes().contentEquals(zipArtifact.bytes))

    val safUri = Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload%2FHexBin_v21_Windows_Program.zip")
    val safRecord = WindowsDownloadManager.createSavedRecordFromUri(context, zipArtifact, safUri)
    assertEquals(safUri, safRecord.savedUri)
    assertNotNull(safRecord.shareUri)
  }
}
