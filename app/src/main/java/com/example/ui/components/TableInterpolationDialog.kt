package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.InterpolationCorners
import com.example.model.InterpolationMode
import com.example.model.TableMathEngine
import com.example.model.TableSelectionRange
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import java.util.Locale

/**
 * Interactive Linear & Bilinear Interpolation Tool Dialog.
 * Lets users adjust selection boundaries, pick Linear (1D) or Bilinear (2D) interpolation,
 * toggle axis-breakpoint weighting, customize endpoint/corner targets, and preview the smooth transition
 * before committing atomically.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TableInterpolationDialog(
  tableTitle: String,
  matrix: List<List<Double>>,
  rowLabels: List<String>,
  colLabels: List<String>,
  rowAxisValues: List<Double> = emptyList(),
  colAxisValues: List<Double> = emptyList(),
  unitLabel: String = "",
  initialSelection: TableSelectionRange,
  decimalPrecision: Int = 2,
  quantizeToByte: Boolean = false,
  onDismiss: () -> Unit,
  onApply: (
    selection: TableSelectionRange,
    mode: InterpolationMode,
    customCorners: InterpolationCorners?,
    useAxisWeighting: Boolean,
  ) -> Unit,
) {
  val totalRows = matrix.size.coerceAtLeast(1)
  val totalCols = (matrix.firstOrNull()?.size ?: 1).coerceAtLeast(1)
  val prec = decimalPrecision.coerceIn(0, 3)

  var r0 by remember { mutableIntStateOf(initialSelection.rowRange.first.coerceIn(0, totalRows - 1)) }
  var c0 by remember { mutableIntStateOf(initialSelection.colRange.first.coerceIn(0, totalCols - 1)) }
  var r1 by remember {
    mutableIntStateOf(
      if (initialSelection.isMultiCell) initialSelection.rowRange.last.coerceIn(0, totalRows - 1)
      else (initialSelection.rowRange.first + 1).coerceAtMost(totalRows - 1)
    )
  }
  var c1 by remember {
    mutableIntStateOf(
      if (initialSelection.isMultiCell) initialSelection.colRange.last.coerceIn(0, totalCols - 1)
      else (initialSelection.colRange.first + 1).coerceAtMost(totalCols - 1)
    )
  }

  val safeR0 = minOf(r0, r1).coerceIn(0, totalRows - 1)
  val safeR1 = maxOf(r0, r1).coerceIn(safeR0, totalRows - 1)
  val safeC0 = minOf(c0, c1).coerceIn(0, totalCols - 1)
  val safeC1 = maxOf(c0, c1).coerceIn(safeC0, totalCols - 1)
  val activeSelection = TableSelectionRange(safeR0, safeC0, safeR1, safeC1)

  val defaultMode = remember {
    when {
      safeR0 == safeR1 && safeC1 > safeC0 -> InterpolationMode.LINEAR_HORIZONTAL
      safeC0 == safeC1 && safeR1 > safeR0 -> InterpolationMode.LINEAR_VERTICAL
      else -> InterpolationMode.BILINEAR_CORNERS
    }
  }
  var selectedMode by remember { mutableStateOf(defaultMode) }
  val hasAxisValues = rowAxisValues.size >= totalRows || colAxisValues.size >= totalCols
  var useAxisWeighting by remember { mutableStateOf(false) }

  fun readCell(r: Int, c: Int): Double = matrix.getOrNull(r)?.getOrNull(c) ?: 0.0
  fun fmtVal(v: Double): String = "%.${prec}f".format(Locale.US, v)

  var topLeftText by remember(safeR0, safeC0) { mutableStateOf(fmtVal(readCell(safeR0, safeC0))) }
  var topRightText by remember(safeR0, safeC1) { mutableStateOf(fmtVal(readCell(safeR0, safeC1))) }
  var bottomLeftText by remember(safeR1, safeC0) { mutableStateOf(fmtVal(readCell(safeR1, safeC0))) }
  var bottomRightText by remember(safeR1, safeC1) { mutableStateOf(fmtVal(readCell(safeR1, safeC1))) }

  fun resetCornersToTable() {
    topLeftText = fmtVal(readCell(safeR0, safeC0))
    topRightText = fmtVal(readCell(safeR0, safeC1))
    bottomLeftText = fmtVal(readCell(safeR1, safeC0))
    bottomRightText = fmtVal(readCell(safeR1, safeC1))
  }

  val customCorners = if (selectedMode == InterpolationMode.SMOOTH_GAUSSIAN) {
    null
  } else {
    InterpolationCorners(
      topLeft = topLeftText.toDoubleOrNull() ?: readCell(safeR0, safeC0),
      topRight = topRightText.toDoubleOrNull() ?: readCell(safeR0, safeC1),
      bottomLeft = bottomLeftText.toDoubleOrNull() ?: readCell(safeR1, safeC0),
      bottomRight = bottomRightText.toDoubleOrNull() ?: readCell(safeR1, safeC1),
    )
  }

  val preview = remember(
    matrix,
    safeR0,
    safeR1,
    safeC0,
    safeC1,
    selectedMode,
    customCorners,
    useAxisWeighting,
    quantizeToByte
  ) {
    TableMathEngine.computeInterpolationPreview(
      matrix = matrix,
      selection = activeSelection,
      mode = selectedMode,
      customCorners = customCorners,
      rowAxisValues = rowAxisValues,
      colAxisValues = colAxisValues,
      useAxisWeighting = useAxisWeighting,
      quantizeToByte = quantizeToByte,
    )
  }

  val minVal = remember(preview) { preview.afterValues.flatten().minOrNull() ?: 0.0 }
  val maxVal = remember(preview) { preview.afterValues.flatten().maxOrNull() ?: 1.0 }
  val spanVal = (maxVal - minVal).takeIf { it > 1e-6 } ?: 1.0

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .padding(vertical = 12.dp)
        .testTag("table_interpolation_dialog"),
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = androidx.compose.foundation.BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f))
    ) {
      Column(
        modifier = Modifier
          .padding(14.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Tune, contentDescription = null, tint = CyberCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "INTERPOLATION & TRANSITION TOOL",
                style = MaterialTheme.typography.labelSmall.copy(
                  color = CyberCyan,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 1.sp
                )
              )
              Text(
                text = tableTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close Interpolation Tool")
          }
        }

        // Selection Bounds & Quick Scope Pills
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "SELECTED BLOCK: [$safeR0..$safeR1, $safeC0..$safeC1] (${activeSelection.cellCount} cells)",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = NeonAmber
              )
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              FilterChip(
                selected = safeR0 == safeR1 && safeC0 == 0 && safeC1 == totalCols - 1,
                onClick = {
                  r1 = r0
                  c0 = 0
                  c1 = totalCols - 1
                  selectedMode = InterpolationMode.LINEAR_HORIZONTAL
                },
                label = { Text("Row $safeR0 (Linear H)", fontSize = 10.sp) },
                modifier = Modifier.height(30.dp)
              )
              FilterChip(
                selected = safeC0 == safeC1 && safeR0 == 0 && safeR1 == totalRows - 1,
                onClick = {
                  c1 = c0
                  r0 = 0
                  r1 = totalRows - 1
                  selectedMode = InterpolationMode.LINEAR_VERTICAL
                },
                label = { Text("Col $safeC0 (Linear V)", fontSize = 10.sp) },
                modifier = Modifier.height(30.dp)
              )
              FilterChip(
                selected = safeR0 == 0 && safeR1 == totalRows - 1 && safeC0 == 0 && safeC1 == totalCols - 1,
                onClick = {
                  r0 = 0; c0 = 0; r1 = totalRows - 1; c1 = totalCols - 1
                  selectedMode = InterpolationMode.BILINEAR_CORNERS
                },
                label = { Text("Full Table (${totalRows}×${totalCols})", fontSize = 10.sp) },
                modifier = Modifier.height(30.dp).testTag("interp_scope_full_table")
              )
            }

            // Start & End cell index steppers
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              IndexStepperChip(
                label = "Start Row",
                value = safeR0,
                displayLabel = rowLabels.getOrElse(safeR0) { "$safeR0" },
                onDec = { if (r0 > 0) r0-- },
                onInc = { if (r0 < totalRows - 1) r0++ },
                modifier = Modifier.weight(1f)
              )
              IndexStepperChip(
                label = "End Row",
                value = safeR1,
                displayLabel = rowLabels.getOrElse(safeR1) { "$safeR1" },
                onDec = { if (r1 > 0) r1-- },
                onInc = { if (r1 < totalRows - 1) r1++ },
                modifier = Modifier.weight(1f)
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              IndexStepperChip(
                label = "Start Col",
                value = safeC0,
                displayLabel = colLabels.getOrElse(safeC0) { "$safeC0" },
                onDec = { if (c0 > 0) c0-- },
                onInc = { if (c0 < totalCols - 1) c0++ },
                modifier = Modifier.weight(1f)
              )
              IndexStepperChip(
                label = "End Col",
                value = safeC1,
                displayLabel = colLabels.getOrElse(safeC1) { "$safeC1" },
                onDec = { if (c1 > 0) c1-- },
                onInc = { if (c1 < totalCols - 1) c1++ },
                modifier = Modifier.weight(1f)
              )
            }
          }
        }

        // Interpolation Algorithm Picker
        Text(
          text = "INTERPOLATION METHOD",
          style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = CyberCyan
          )
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          listOf(
            InterpolationMode.LINEAR_HORIZONTAL to "Linear Horizontal",
            InterpolationMode.LINEAR_VERTICAL to "Linear Vertical",
            InterpolationMode.BILINEAR_CORNERS to "Bilinear 2D",
            InterpolationMode.SMOOTH_GAUSSIAN to "Gaussian Smooth"
          ).forEach { (modeItem, title) ->
            FilterChip(
              selected = selectedMode == modeItem,
              onClick = { selectedMode = modeItem },
              label = { Text(title, fontSize = 11.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = if (modeItem == InterpolationMode.BILINEAR_CORNERS) NeonAmber.copy(alpha = 0.25f) else CyberCyan.copy(alpha = 0.25f)
              ),
              modifier = Modifier.testTag("interp_mode_${modeItem.name.lowercase()}")
            )
          }
        }

        // Axis-Breakpoint Weighting Option
        if (hasAxisValues && selectedMode != InterpolationMode.SMOOTH_GAUSSIAN) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Weight by Axis Breakpoints",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
              )
              Text(
                text = "Scale transitions using physical RPM / Load step intervals instead of uniform index.",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = useAxisWeighting,
              onCheckedChange = { useAxisWeighting = it },
              colors = SwitchDefaults.colors(checkedThumbColor = CyberCyan),
              modifier = Modifier.testTag("interp_switch_axis_weight")
            )
          }
        }

        // Corner / Endpoint Targets Editor
        if (selectedMode != InterpolationMode.SMOOTH_GAUSSIAN) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = when (selectedMode) {
                    InterpolationMode.LINEAR_HORIZONTAL -> "LEFT → RIGHT ENDPOINTS ($unitLabel)"
                    InterpolationMode.LINEAR_VERTICAL -> "TOP → BOTTOM ENDPOINTS ($unitLabel)"
                    else -> "4-CORNER ANCHOR TARGETS ($unitLabel)"
                  },
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = NeonEmerald
                )
                TextButton(onClick = { resetCornersToTable() }) {
                  Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.height(14.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Match Cells", fontSize = 10.sp)
                }
              }

              val showAllFour = selectedMode == InterpolationMode.BILINEAR_CORNERS ||
                  (selectedMode == InterpolationMode.LINEAR_HORIZONTAL && safeR1 > safeR0) ||
                  (selectedMode == InterpolationMode.LINEAR_VERTICAL && safeC1 > safeC0)

              if (showAllFour) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  AnchorValueField(
                    label = "Top-Left [$safeR0,$safeC0]",
                    value = topLeftText,
                    onValueChange = { topLeftText = it },
                    modifier = Modifier.weight(1f).testTag("interp_corner_tl")
                  )
                  AnchorValueField(
                    label = "Top-Right [$safeR0,$safeC1]",
                    value = topRightText,
                    onValueChange = { topRightText = it },
                    modifier = Modifier.weight(1f).testTag("interp_corner_tr")
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  AnchorValueField(
                    label = "Bot-Left [$safeR1,$safeC0]",
                    value = bottomLeftText,
                    onValueChange = { bottomLeftText = it },
                    modifier = Modifier.weight(1f).testTag("interp_corner_bl")
                  )
                  AnchorValueField(
                    label = "Bot-Right [$safeR1,$safeC1]",
                    value = bottomRightText,
                    onValueChange = { bottomRightText = it },
                    modifier = Modifier.weight(1f).testTag("interp_corner_br")
                  )
                }
              } else if (selectedMode == InterpolationMode.LINEAR_HORIZONTAL) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  AnchorValueField(
                    label = "Start Left [$safeR0,$safeC0]",
                    value = topLeftText,
                    onValueChange = {
                      topLeftText = it
                      bottomLeftText = it
                    },
                    modifier = Modifier.weight(1f).testTag("interp_corner_tl")
                  )
                  AnchorValueField(
                    label = "End Right [$safeR0,$safeC1]",
                    value = topRightText,
                    onValueChange = {
                      topRightText = it
                      bottomRightText = it
                    },
                    modifier = Modifier.weight(1f).testTag("interp_corner_tr")
                  )
                }
              } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  AnchorValueField(
                    label = "Top Anchor [$safeR0,$safeC0]",
                    value = topLeftText,
                    onValueChange = {
                      topLeftText = it
                      topRightText = it
                    },
                    modifier = Modifier.weight(1f).testTag("interp_corner_tl")
                  )
                  AnchorValueField(
                    label = "Bottom Anchor [$safeR1,$safeC0]",
                    value = bottomLeftText,
                    onValueChange = {
                      bottomLeftText = it
                      bottomRightText = it
                    },
                    modifier = Modifier.weight(1f).testTag("interp_corner_bl")
                  )
                }
              }
            }
          }
        }

        // Live Transition Preview Heatmap Grid
        Text(
          text = "LIVE TRANSITION PREVIEW (BEFORE → AFTER)",
          style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = NeonAmber
          )
        )
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF070B14))
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
            .horizontalScroll(rememberScrollState())
            .padding(8.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = "R \\ C",
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                color = CyberCyan,
                modifier = Modifier.width(38.dp)
              )
              for (c in preview.colRange) {
                Box(modifier = Modifier.width(56.dp), contentAlignment = Alignment.Center) {
                  Text(
                    text = colLabels.getOrElse(c) { "C$c" },
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    color = CyberCyan
                  )
                }
              }
            }

            preview.afterValues.forEachIndexed { localR, rowAfter ->
              val absR = preview.rowRange.first + localR
              Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = rowLabels.getOrElse(absR) { "R$absR" },
                  fontSize = 9.sp,
                  fontFamily = FontFamily.Monospace,
                  color = CyberCyan,
                  modifier = Modifier.width(38.dp)
                )
                rowAfter.forEachIndexed { localC, afterVal ->
                  val beforeVal = preview.beforeValues.getOrNull(localR)?.getOrNull(localC) ?: afterVal
                  val norm = ((afterVal - minVal) / spanVal).toFloat().coerceIn(0f, 1f)
                  val cellTint = when {
                    norm < 0.25f -> Color(0xFF0284C7)
                    norm < 0.5f -> Color(0xFF10B981)
                    norm < 0.75f -> Color(0xFFF59E0B)
                    else -> Color(0xFFEF4444)
                  }
                  Column(
                    modifier = Modifier
                      .width(56.dp)
                      .clip(RoundedCornerShape(4.dp))
                      .background(cellTint.copy(alpha = 0.28f))
                      .border(0.75.dp, cellTint.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                      .padding(vertical = 3.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                  ) {
                    Text(
                      text = fmtVal(afterVal),
                      fontSize = 10.sp,
                      fontFamily = FontFamily.Monospace,
                      fontWeight = FontWeight.Bold,
                      color = Color.White
                    )
                    val delta = afterVal - beforeVal
                    val deltaStr = if (kotlin.math.abs(delta) < 0.005) "=" else {
                      val sign = if (delta > 0) "+" else ""
                      "$sign${fmtVal(delta)}"
                    }
                    Text(
                      text = deltaStr,
                      fontSize = 8.sp,
                      fontFamily = FontFamily.Monospace,
                      color = if (kotlin.math.abs(delta) < 0.005) Color(0xFF94A3B8) else NeonAmber
                    )
                  }
                }
              }
            }
          }
        }

        // Action Buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
          OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text("Cancel")
          }
          Button(
            onClick = {
              onApply(activeSelection, selectedMode, customCorners, useAxisWeighting)
              onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_apply_interpolation_dialog")
          ) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = Color.Black, modifier = Modifier.height(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Apply Transition", color = Color.Black, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun IndexStepperChip(
  label: String,
  value: Int,
  displayLabel: String,
  onDec: () -> Unit,
  onInc: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(MaterialTheme.colorScheme.surface)
      .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
      .padding(horizontal = 6.dp, vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    TextButton(
      onClick = onDec,
      modifier = Modifier.width(34.dp).height(34.dp)
    ) {
      Text("-", fontWeight = FontWeight.Bold)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(label, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text("$value ($displayLabel)", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    }
    TextButton(
      onClick = onInc,
      modifier = Modifier.width(34.dp).height(34.dp)
    ) {
      Text("+", fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
private fun AnchorValueField(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label, fontSize = 10.sp) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    textStyle = MaterialTheme.typography.bodySmall.copy(
      fontFamily = FontFamily.Monospace,
      fontWeight = FontWeight.Bold
    ),
    modifier = modifier
  )
}
