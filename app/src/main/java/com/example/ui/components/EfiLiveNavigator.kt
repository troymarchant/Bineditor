package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple

data class EfiLiveCalibrationItem(
  val id: String,
  val code: String, // e.g. "B5913"
  val title: String,
  val category: String,
  val offset: Int,
  val length: Int,
  val icon: ImageVector,
)

@Composable
fun EfiLiveNavigator(
  selectedItemId: String?,
  onSelectItem: (EfiLiveCalibrationItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val items = remember {
    listOf(
      // File / Container
      EfiLiveCalibrationItem("hdr_magic", "F0101", "Container Header & Magic", "Header", 0, 16, Icons.Default.Folder),
      EfiLiveCalibrationItem("hdr_os", "F0102", "OS Part & VIN Allocation", "Header", 16, 32, Icons.Default.DirectionsCar),
      // Engine / Calibration
      EfiLiveCalibrationItem("cal_spark_high", "B5913", "High Octane Spark Advance", "Engine", 48, 32, Icons.Default.Tune),
      EfiLiveCalibrationItem("cal_spark_low", "B5914", "Low Octane Spark Advance", "Engine", 80, 32, Icons.Default.Tune),
      EfiLiveCalibrationItem("cal_ve", "B0101", "Main Volumetric Efficiency", "Engine", 112, 32, Icons.Default.TableChart),
      EfiLiveCalibrationItem("cal_rev_limit", "B0104", "Rev & Speed Governor", "Engine", 144, 16, Icons.Default.Speed),
      // Transmission & Hardware
      EfiLiveCalibrationItem("cal_shift", "D0901", "Part Throttle Upshift Pattern", "Trans", 160, 16, Icons.Default.Memory),
      EfiLiveCalibrationItem("cal_torque", "D0801", "Engine Torque Management", "Trans", 176, 16, Icons.Default.Memory),
    )
  }

  var expandedCategory by remember { mutableStateOf("All") }

  Surface(
    modifier = modifier.testTag("efilive_navigator_pane"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(8.dp)) {
      // EFILive Parameter Navigator Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(Icons.Default.Tune, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "EFILIVE PARAMETER EXPLORER",
          style = MaterialTheme.typography.labelSmall.copy(
            color = CyberCyan,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            fontSize = 10.sp
          )
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      LazyColumn(
        modifier = Modifier.height(280.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        val grouped = items.groupBy { it.category }
        grouped.forEach { (cat, catItems) ->
          item {
            CategoryHeader(
              title = when (cat) {
                "Header" -> "{F} File & Identification"
                "Engine" -> "{B} Engine Calibration"
                else -> "{D} Transmission & Hardware"
              },
              color = when (cat) {
                "Header" -> NeonPurple
                "Engine" -> NeonEmerald
                else -> NeonAmber
              }
            )
          }

          items(catItems.size) { idx ->
            val item = catItems[idx]
            val isSelected = item.id == selectedItemId
            CalibrationRow(
              item = item,
              isSelected = isSelected,
              onClick = { onSelectItem(item) }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CategoryHeader(title: String, color: Color) {
  Text(
    text = title,
    style = MaterialTheme.typography.labelSmall.copy(
      color = color,
      fontWeight = FontWeight.Bold,
      fontSize = 9.sp
    ),
    modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
  )
}

@Composable
private fun CalibrationRow(
  item: EfiLiveCalibrationItem,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  val bgColor = if (isSelected) CyberCyan.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
  val borderColor = if (isSelected) CyberCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(6.dp))
      .background(bgColor)
      .border(1.dp, borderColor, RoundedCornerShape(6.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(3.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .padding(horizontal = 4.dp, vertical = 1.dp)
      ) {
        Text(
          text = item.code,
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = CyberCyan
          )
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      Column {
        Text(
          text = item.title,
          style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 11.sp
          ),
          maxLines = 1
        )
        Text(
          text = "0x%04X (%d B)".format(item.offset, item.length),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        )
      }
    }
    Icon(
      Icons.Default.ChevronRight,
      contentDescription = null,
      tint = if (isSelected) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.height(14.dp)
    )
  }
}
