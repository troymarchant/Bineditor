package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.PrivacyPolicyCatalog
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonEmerald

@Composable
fun PrivacyPolicyDialog(
  privacyPolicyUrl: String,
  onOpenUrlInBrowser: (String) -> Unit,
  onCopyUrl: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val safeUrl = PrivacyPolicyCatalog.sanitizeHttpUrl(privacyPolicyUrl)
    ?: PrivacyPolicyCatalog.DEFAULT_PRIVACY_POLICY_URL

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, CyberCyan),
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .heightIn(max = 680.dp)
        .padding(16.dp)
        .testTag("dialog_privacy_policy"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(CyberCyan.copy(alpha = 0.2f))
                .padding(10.dp),
            ) {
              Icon(
                imageVector = Icons.Default.PrivacyTip,
                contentDescription = "HexBin Privacy Policy",
                tint = CyberCyan,
                modifier = Modifier.size(22.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "HexBin Privacy Policy",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
              Text(
                text = "Effective ${PrivacyPolicyCatalog.EFFECTIVE_DATE} • ${PrivacyPolicyCatalog.PACKAGE_ID}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("button_close_privacy_dialog"),
          ) {
            Icon(Icons.Default.Close, contentDescription = "Close Privacy Policy Dialog")
          }
        }

        // Hosted URL Card for Play Console
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "HOSTED PRIVACY POLICY URL (PLAY CONSOLE)",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = NeonEmerald,
            )
            Text(
              text = safeUrl,
              fontSize = 11.sp,
              fontFamily = FontFamily.Monospace,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("text_privacy_policy_url"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = { onOpenUrlInBrowser(safeUrl) },
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("button_open_privacy_url"),
              ) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open URL", fontWeight = FontWeight.Bold, fontSize = 12.sp)
              }
              OutlinedButton(
                onClick = { onCopyUrl(safeUrl) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("button_copy_privacy_url"),
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy URL", fontWeight = FontWeight.Bold, fontSize = 12.sp)
              }
            }
          }
        }

        // Policy Sections
        PrivacyPolicyCatalog.sections.forEach { section ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = section.heading,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CyberCyan,
              )
              Text(
                text = section.body,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("Close", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
