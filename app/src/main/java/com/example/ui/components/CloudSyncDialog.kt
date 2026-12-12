package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BinaryStats
import com.example.model.XdfProfile
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose

/**
 * Cloud Firestore synchronization and Google Sign-In dialog.
 */
@Composable
fun CloudSyncDialog(
  currentFileName: String,
  currentFileSize: Int,
  stats: BinaryStats?,
  activeProfile: XdfProfile?,
  isSyncing: Boolean,
  cloudUserEmail: String?,
  onSignInWithGoogle: () -> Unit,
  onSyncActiveBinary: (notes: String) -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
  onOpenPrivacyPolicy: () -> Unit = {},
) {
  var userNotes by remember { mutableStateOf("") }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .fillMaxHeight(0.85f)
        .padding(16.dp)
        .testTag("dialog_cloud_sync")
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CyberCyan.copy(alpha = 0.2f))
                .padding(8.dp)
            ) {
              Icon(Icons.Default.CloudUpload, contentDescription = null, tint = CyberCyan)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Cloud Firestore Sync",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "Backup calibrations, metadata, hashes, and bookmarks",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
              )
            }
          }

          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close")
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Authentication Card
        ElevatedCard(
          colors = CardDefaults.elevatedCardColors(
            containerColor = if (cloudUserEmail != null) NeonEmerald.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = if (cloudUserEmail != null) Icons.Default.CloudDone else Icons.Default.AccountCircle,
                  contentDescription = null,
                  tint = if (cloudUserEmail != null) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = if (cloudUserEmail != null) "Google Account Connected" else "Not Signed In",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                  )
                  Text(
                    text = cloudUserEmail ?: "Sign in to securely sync your binary calibrations to the cloud",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }

              if (cloudUserEmail != null) {
                TextButton(onClick = onSignOut) {
                  Text("Sign Out", color = NeonRose, fontSize = 11.sp)
                }
              }
            }

            if (cloudUserEmail == null) {
              Spacer(modifier = Modifier.height(10.dp))
              Button(
                onClick = onSignInWithGoogle,
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
                modifier = Modifier.fillMaxWidth().testTag("button_google_signin")
              ) {
                if (isSyncing) {
                  CircularProgressIndicator(modifier = Modifier.height(16.dp).width(16.dp), color = Color.Black, strokeWidth = 2.dp)
                  Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Sign in with Google", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Active File Metadata Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "FILE TO SYNC",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = CyberCyan)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(text = "File Name:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(text = currentFileName, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(text = "Size:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(text = "$currentFileSize bytes (${currentFileSize / 1024.0} KB)", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
            if (stats != null) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "CRC32 / Entropy:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = "${stats.crc32Hex} | %.2f".format(stats.entropy), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = NeonAmber)
              }
            }
            if (activeProfile != null) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "TunerPro XDF:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = activeProfile.name.take(24), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonEmerald)
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Optional User Notes
        OutlinedTextField(
          value = userNotes,
          onValueChange = { userNotes = it },
          label = { Text("Calibration Notes & Comments (Optional)") },
          placeholder = { Text("e.g. LS1 Stage 2 Cam spark curve with VATS disabled...") },
          modifier = Modifier.fillMaxWidth().height(80.dp),
          textStyle = MaterialTheme.typography.bodySmall,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CyberCyan,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
          )
        )

        Spacer(modifier = Modifier.weight(1f))

        // Security notice
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.height(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Zero-trust isolation: Only your account can access this data.",
              style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            )
          }
          TextButton(
            onClick = onOpenPrivacyPolicy,
            modifier = Modifier.testTag("button_cloud_privacy_policy"),
          ) {
            Text("Privacy Policy", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.SemiBold)
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Action Button
        Button(
          onClick = { onSyncActiveBinary(userNotes) },
          enabled = !isSyncing,
          colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("button_cloud_sync_now")
        ) {
          if (isSyncing) {
            CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), color = Color.Black, strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
          } else {
            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.Black, modifier = Modifier.height(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(
            if (cloudUserEmail == null) "Sign in & Sync to Cloud" else "Sync Calibration to Firestore",
            color = Color.Black,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
          )
        }
      }
    }
  }
}
