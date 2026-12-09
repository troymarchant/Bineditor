package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BinaryIntegrityReport
import com.example.model.EcuFamily
import com.example.model.IndexedParameterItem
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.viewmodel.CalibrationSnapshot
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverviewDashboardView(
  fileName: String,
  data: ByteArray,
  baselineData: ByteArray,
  ecuFamily: EcuFamily,
  checksumReport: BinaryIntegrityReport?,
  indexedParameters: List<IndexedParameterItem>,
  potentialMapsCount: Int,
  snapshots: List<CalibrationSnapshot>,
  onRepairChecksums: () -> Unit,
  onOpenBatchMacro: () -> Unit,
  onOpenAllParamsIndex: () -> Unit,
  onOpenDependencyGraph: () -> Unit,
  onOpen3DSurface: () -> Unit,
  onOpenSnapshots: () -> Unit,
  onOpenDevices: () -> Unit,
  onOpenWindowsDesktop: () -> Unit,
  onJumpToSectorOffset: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val modifiedByteCount = remember(data, baselineData) {
    val len = minOf(data.size, baselineData.size)
    var count = 0
    for (i in 0 until len) {
      if (data[i] != baselineData[i]) count++
    }
    count + kotlin.math.abs(data.size - baselineData.size)
  }

  // 32-sector modification density ratios for heatmap
  val sectorDensities = remember(data, baselineData) {
    val sectorCount = 32
    if (data.isEmpty()) {
      List(sectorCount) { 0f }
    } else {
      val sectorSize = (data.size / sectorCount).coerceAtLeast(1)
      List(sectorCount) { sIdx ->
        val start = sIdx * sectorSize
        val end = if (sIdx == sectorCount - 1) data.size else minOf(data.size, start + sectorSize)
        var changed = 0
        var nonZero = 0
        for (i in start until end) {
          if (i >= baselineData.size || data[i] != baselineData[i]) changed++
          if (data[i].toInt() != 0 && data[i].toInt() != -1) nonZero++
        }
        val span = (end - start).coerceAtLeast(1).toFloat()
        if (changed > 0) 0.5f + 0.5f * (changed / span) else 0.35f * (nonZero / span)
      }
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(8.dp)
      .testTag("view_overview_dashboard"),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // Active Session Hero Telemetry Card
    ElevatedCard(
      colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "HEXBIN CALIBRATION WORKBENCH • ${ecuFamily.shortLabel}",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = CyberCyan,
              fontFamily = FontFamily.Monospace
            )
            Text(
              text = fileName.ifBlank { "Untitled Binary" },
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace
            )
          }
          val isClean = checksumReport?.allValid ?: true
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(if (isClean) NeonEmerald.copy(alpha = 0.2f) else NeonRose.copy(alpha = 0.2f))
              .padding(horizontal = 10.dp, vertical = 6.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = if (isClean) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (isClean) NeonEmerald else NeonRose
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = if (isClean) "CRC VERIFIED" else "${checksumReport?.mismatchedBlockCount ?: 0} CRC ISSUE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isClean) NeonEmerald else NeonRose
              )
            }
          }
        }

        // KPI Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OverviewMetricTile("Size", "${data.size} B", CyberCyan, Modifier.weight(1f))
          OverviewMetricTile("Diffs vs Orig", "$modifiedByteCount B", if (modifiedByteCount > 0) NeonAmber else NeonEmerald, Modifier.weight(1f))
          OverviewMetricTile("Indexed Params", "${indexedParameters.size}", NeonPurple, Modifier.weight(1f))
          OverviewMetricTile("Potential Maps", "$potentialMapsCount", NeonEmerald, Modifier.weight(1f))
        }

        checksumReport?.let { rep ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(MaterialTheme.colorScheme.background)
              .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "CRC32: 0x${rep.crc32Hex}  |  Verified: ${rep.verifiedBlockCount}/${rep.verifiedBlockCount + rep.mismatchedBlockCount} blocks",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = if (rep.allValid) NeonEmerald else NeonRose
              )
              Text(
                text = "MD5: ${rep.md5Hex.take(24)}...",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            if (!rep.allValid) {
              Button(
                onClick = onRepairChecksums,
                colors = ButtonDefaults.buttonColors(containerColor = NeonRose, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_overview_repair_crc")
              ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Repair All", fontWeight = FontWeight.Bold, fontSize = 11.sp)
              }
            }
          }
        }
      }
    }

    // 32-Sector Memory Map & Modification Heatmap
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "32-Sector Binary Entropy & Modification Map",
          fontWeight = FontWeight.Bold,
          fontSize = 12.sp,
          color = CyberCyan
        )
        val emptyBarColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.background)
            .clickable { onJumpToSectorOffset(0) }
        ) {
          val n = sectorDensities.size.coerceAtLeast(1)
          val gap = 3f
          val barW = (size.width - gap * (n + 1)) / n
          sectorDensities.forEachIndexed { idx, ratio ->
            val x = gap + idx * (barW + gap)
            val color = when {
              ratio >= 0.5f -> NeonAmber
              ratio >= 0.15f -> CyberCyan
              else -> emptyBarColor
            }
            val barH = (size.height * (0.25f + 0.75f * ratio)).coerceIn(6f, size.height)
            drawRoundRect(
              color = color,
              topLeft = Offset(x, size.height - barH),
              size = Size(barW.coerceAtLeast(2f), barH),
              cornerRadius = CornerRadius(3f, 3f)
            )
          }
        }
        Text(
          text = "Amber = Modified sectors vs original baseline • Cyan = Dense calibration map data",
          fontSize = 10.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    // Quick-Launch Workstation Grid
    Text(
      text = "Workstation Quick Launchers",
      fontWeight = FontWeight.Bold,
      fontSize = 13.sp,
      color = CyberCyan
    )

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      QuickLaunchCard(
        title = "All Parameters Index",
        subtitle = "${indexedParameters.size} EFILive, HPT & XDF items",
        icon = Icons.Default.Search,
        accent = CyberCyan,
        testTag = "card_launch_all_params",
        onClick = onOpenAllParamsIndex
      )
      QuickLaunchCard(
        title = "Batch Checksum & Macros",
        subtitle = "Multi-file repair & ZIP export",
        icon = Icons.Default.AutoFixHigh,
        accent = NeonEmerald,
        testTag = "card_launch_batch_macro",
        onClick = onOpenBatchMacro
      )
      QuickLaunchCard(
        title = "Dependency Flowchart",
        subtitle = "Interactive map ripple graph",
        icon = Icons.Default.AccountTree,
        accent = NeonPurple,
        testTag = "card_launch_dependency_graph",
        onClick = onOpenDependencyGraph
      )
      QuickLaunchCard(
        title = "3D Surface Map",
        subtitle = "Live rotate, zoom & cell edit",
        icon = Icons.Default.ViewInAr,
        accent = NeonAmber,
        testTag = "card_launch_3d_surface",
        onClick = onOpen3DSurface
      )
      QuickLaunchCard(
        title = "Snapshots (${snapshots.size})",
        subtitle = "Version history & rollback",
        icon = Icons.Default.History,
        accent = CyberCyan,
        testTag = "card_launch_snapshots",
        onClick = onOpenSnapshots
      )
      QuickLaunchCard(
        title = "ECU Hardware & BT",
        subtitle = "Search BT/USB/J2534 & flash",
        icon = Icons.Default.Usb,
        accent = NeonEmerald,
        testTag = "card_launch_devices",
        onClick = onOpenDevices
      )
      QuickLaunchCard(
        title = "Windows Workstation",
        subtitle = "Compose Desktop & MSI bundle",
        icon = Icons.Default.DesktopWindows,
        accent = NeonPurple,
        testTag = "card_launch_windows",
        onClick = onOpenWindowsDesktop
      )
    }
  }
}

@Composable
private fun OverviewMetricTile(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(MaterialTheme.colorScheme.background)
      .padding(8.dp)
  ) {
    Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
      text = value,
      fontSize = 13.sp,
      fontWeight = FontWeight.Bold,
      fontFamily = FontFamily.Monospace,
      color = accent
    )
  }
}

@Composable
private fun QuickLaunchCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  OutlinedButton(
    onClick = onClick,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier
      .width(172.dp)
      .heightIn(min = 56.dp)
      .testTag(testTag)
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = accent)
        Spacer(modifier = Modifier.width(6.dp))
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
      }
      Text(subtitle, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
  }
}
