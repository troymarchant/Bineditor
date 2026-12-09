package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.model.EfiHptParameterCatalog
import com.example.model.TuningSuiteOrigin
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import java.util.Locale

data class EfiLiveCalibrationItem(
  val id: String,
  val code: String, // e.g. "B5913" or "HPT-SP01"
  val title: String,
  val category: String,
  val offset: Int,
  val length: Int,
  val icon: ImageVector,
  val suite: TuningSuiteOrigin = TuningSuiteOrigin.EFILIVE,
  val units: String = "",
  val description: String = "",
)

@Composable
fun EfiLiveNavigator(
  selectedItemId: String?,
  onSelectItem: (EfiLiveCalibrationItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val items = remember {
    EfiHptParameterCatalog.allParameters.map { p ->
      val icon = when (p.category) {
        "System & OS" -> Icons.Default.DirectionsCar
        "Airflow", "Fuel" -> Icons.Default.TableChart
        "Limiters" -> Icons.Default.Speed
        "Transmission", "Torque Mgmt" -> Icons.Default.Memory
        else -> Icons.Default.Tune
      }
      EfiLiveCalibrationItem(
        id = p.id,
        code = p.code,
        title = p.title,
        category = p.category,
        offset = p.offset,
        length = p.length,
        icon = icon,
        suite = p.suite,
        units = p.units,
        description = p.description,
      )
    }
  }

  var searchQuery by remember { mutableStateOf("") }
  var selectedSuite by remember { mutableStateOf<TuningSuiteOrigin?>(null) }

  val filteredItems = remember(items, searchQuery, selectedSuite) {
    items.filter { item ->
      val suiteOk = selectedSuite == null || item.suite == selectedSuite
      val q = searchQuery.trim()
      val queryOk = if (q.isBlank()) true else {
        item.code.contains(q, ignoreCase = true) ||
          item.title.contains(q, ignoreCase = true) ||
          item.category.contains(q, ignoreCase = true) ||
          item.description.contains(q, ignoreCase = true) ||
          "0x%04X".format(Locale.US, item.offset).contains(q, ignoreCase = true)
      }
      suiteOk && queryOk
    }
  }

  Surface(
    modifier = modifier.testTag("efilive_navigator_pane"),
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Tune, contentDescription = null, tint = CyberCyan, modifier = Modifier.height(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "EFILIVE & HP TUNERS VCM EXPLORER (${filteredItems.size}/${items.size})",
            style = MaterialTheme.typography.labelSmall.copy(
              color = CyberCyan,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.8.sp,
              fontSize = 10.sp
            )
          )
        }
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan) },
        placeholder = { Text("Search EFILive (B5913, B0101, D0901) or HP Tuners (HPT-, COT, VVE)...") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("efilive_hpt_search_input")
      )

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        FilterChip(
          selected = selectedSuite == null,
          onClick = { selectedSuite = null },
          label = { Text("All (${items.size})", fontSize = 10.sp) }
        )
        FilterChip(
          selected = selectedSuite == TuningSuiteOrigin.EFILIVE,
          onClick = { selectedSuite = TuningSuiteOrigin.EFILIVE },
          label = { Text("EFILive (${items.count { it.suite == TuningSuiteOrigin.EFILIVE }})", fontSize = 10.sp) }
        )
        FilterChip(
          selected = selectedSuite == TuningSuiteOrigin.HP_TUNERS,
          onClick = { selectedSuite = TuningSuiteOrigin.HP_TUNERS },
          label = { Text("HP Tuners VCM (${items.count { it.suite == TuningSuiteOrigin.HP_TUNERS }})", fontSize = 10.sp) }
        )
      }

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(min = 300.dp, max = 560.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        val grouped = filteredItems.groupBy { it.category }
        grouped.forEach { (cat, catItems) ->
          item(key = "cat_$cat") {
            CategoryHeader(
              title = "$cat (${catItems.size})",
              color = when (cat) {
                "System & OS" -> NeonPurple
                "Airflow", "Fuel", "Spark" -> NeonEmerald
                else -> NeonAmber
              }
            )
          }

          items(catItems, key = { it.id }) { item ->
            CalibrationRow(
              item = item,
              isSelected = item.id == selectedItemId,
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
      fontSize = 10.sp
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
  val suiteColor = if (item.suite == TuningSuiteOrigin.EFILIVE) CyberCyan else NeonAmber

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
          .background(suiteColor.copy(alpha = 0.18f))
          .padding(horizontal = 5.dp, vertical = 2.dp)
      ) {
        Text(
          text = item.code,
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = suiteColor
          )
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      Column {
        Text(
          text = item.title,
          style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 11.sp
          ),
          maxLines = 1
        )
        Text(
          text = "${item.suite.badge} • 0x%04X (%d B)".format(Locale.US, item.offset, item.length) +
            if (item.units.isNotBlank()) " • ${item.units}" else "",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          ),
          maxLines = 1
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
