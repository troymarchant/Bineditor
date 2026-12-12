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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.model.BillingConnectionStatus
import com.example.model.CloudSyncManager
import com.example.model.PlayBillingManager
import com.example.model.PlayBillingUiState
import com.example.model.ProMemberRecord
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import java.text.DateFormat
import java.util.Date

@Composable
fun ProUpgradeDialog(
  billingState: PlayBillingUiState,
  onPurchasePro: () -> Unit,
  onRestorePurchase: () -> Unit,
  onRefreshCatalog: () -> Unit,
  onDismiss: () -> Unit,
  cloudUserEmail: String? = null,
  proMemberRecord: ProMemberRecord? = null,
  proMemberRoster: List<ProMemberRecord> = emptyList(),
  isCurrentUserAdmin: Boolean = false,
  isProMemberSyncing: Boolean = false,
  onSignInWithGoogle: () -> Unit = {},
  onSignOut: () -> Unit = {},
  onSyncProMember: (String) -> Unit = {},
  onUpdateProUsername: (String) -> Unit = {},
  onDeleteProMember: () -> Unit = {},
  onOpenPrivacyPolicy: () -> Unit = {},
) {
  var showConsoleGuide by remember { mutableStateOf(!billingState.productAvailableInPlayStore && !billingState.isProUnlocked) }
  var usernameInput by remember {
    mutableStateOf(
      proMemberRecord?.username
        ?: CloudSyncManager.defaultUsernameFromEmail(cloudUserEmail, "member")
    )
  }
  LaunchedEffect(proMemberRecord?.username, cloudUserEmail) {
    val preferred = proMemberRecord?.username
    if (!preferred.isNullOrBlank()) {
      usernameInput = preferred
    } else if (usernameInput.isBlank() || usernameInput == "member") {
      usernameInput = CloudSyncManager.defaultUsernameFromEmail(cloudUserEmail, "member")
    }
  }
  val displayPrice = billingState.formattedPrice ?: PlayBillingManager.TARGET_DISPLAY_PRICE

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(
        1.dp,
        if (billingState.isProUnlocked) NeonEmerald else CyberCyan,
      ),
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .padding(16.dp)
        .testTag("dialog_pro_upgrade"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Header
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
                .background(
                  if (billingState.isProUnlocked) NeonEmerald.copy(alpha = 0.2f)
                  else NeonAmber.copy(alpha = 0.2f),
                )
                .padding(10.dp),
            ) {
              Icon(
                imageVector = if (billingState.isProUnlocked) Icons.Default.Verified else Icons.Default.WorkspacePremium,
                contentDescription = "HexBin Pro License",
                tint = if (billingState.isProUnlocked) NeonEmerald else NeonAmber,
                modifier = Modifier.size(24.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = billingState.productTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
              Text(
                text = if (billingState.isProUnlocked) {
                  "PRO ACTIVE • Google Play Verified"
                } else if (billingState.isPurchasePending) {
                  "PAYMENT PENDING • Google Play"
                } else {
                  "One-Time Unlock ($displayPrice via Google Play)"
                },
                style = MaterialTheme.typography.labelMedium.copy(
                  color = when {
                    billingState.isProUnlocked -> NeonEmerald
                    billingState.isPurchasePending -> NeonAmber
                    else -> CyberCyan
                  },
                  fontWeight = FontWeight.Bold,
                ),
              )
            }
          }

          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("button_close_pro_dialog"),
          ) {
            Icon(Icons.Default.Close, contentDescription = "Close Pro Upgrade Dialog")
          }
        }

        // Live Google Play Connection & Status Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          border = BorderStroke(
            1.dp,
            when {
              billingState.isProUnlocked -> NeonEmerald.copy(alpha = 0.6f)
              billingState.lastError != null -> NeonRose.copy(alpha = 0.6f)
              else -> MaterialTheme.colorScheme.outline
            },
          ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Play Service: ${billingState.connectionStatus.label}",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = when (billingState.connectionStatus) {
                  BillingConnectionStatus.CONNECTED -> NeonEmerald
                  BillingConnectionStatus.CONNECTING -> CyberCyan
                  BillingConnectionStatus.UNAVAILABLE -> NeonRose
                  BillingConnectionStatus.DISCONNECTED -> NeonAmber
                },
              )
              Text(
                text = "SKU: ${billingState.productId}",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            Text(
              text = billingState.statusMessage,
              fontSize = 12.sp,
              color = MaterialTheme.colorScheme.onSurface,
            )

            if (billingState.isProUnlocked) {
              billingState.purchaseOrderId?.let { orderId ->
                Text(
                  text = "Order ID: $orderId • ${if (billingState.isAcknowledged) "Acknowledged" else "Processing"}",
                  fontSize = 11.sp,
                  fontFamily = FontFamily.Monospace,
                  color = NeonEmerald,
                )
              }
              billingState.purchaseTimeMs?.let { ts ->
                Text(
                  text = "Purchased: ${DateFormat.getDateTimeInstance().format(Date(ts))}",
                  fontSize = 11.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // Included Pro Capabilities Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "Included in HexBin Pro Plan ($displayPrice One-Time)",
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
              color = CyberCyan,
            )
            listOf(
              "Full Windows 10/11 Desktop Bundle (.ZIP, .BAT Installer & WinForms Studio)",
              "Dedicated OBD-II & J2534 Diagnostics Workspace (DTC Scanner & Safety Clear)",
              "Live ECU Calibration 2D/3D Surface Sculptor, Diff Tracking & Checksum Repair",
              "Pro Members Cloud Database Profile linked to your Google Play order receipt",
            ).forEach { bullet ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.CheckCircle,
                  contentDescription = null,
                  tint = NeonEmerald,
                  modifier = Modifier.size(16.dp),
                )
                Text(text = bullet, fontSize = 12.sp)
              }
            }
          }
        }

        // Primary Billing Actions
        if (!billingState.isProUnlocked) {
          Button(
            onClick = onPurchasePro,
            enabled = !billingState.isBusy && !billingState.isPurchasePending,
            colors = ButtonDefaults.buttonColors(
              containerColor = NeonEmerald,
              contentColor = Color.Black,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("button_purchase_pro"),
          ) {
            if (billingState.isBusy) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = Color.Black,
              )
            } else {
              Icon(Icons.Default.ShoppingCart, contentDescription = null)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = if (billingState.isPurchasePending) {
                "Waiting for Google Play Payment..."
              } else {
                "Unlock Pro via Google Play ($displayPrice)"
              },
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onRestorePurchase,
            enabled = !billingState.isBusy,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("button_restore_purchase"),
          ) {
            Icon(Icons.Default.Restore, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Restore", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberCyan)
          }
          OutlinedButton(
            onClick = onRefreshCatalog,
            enabled = !billingState.isBusy,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("button_refresh_billing"),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Refresh Price", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NeonPurple)
          }
        }

        // Pro Members Cloud Database & Account Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          border = BorderStroke(1.dp, if (proMemberRecord != null) NeonEmerald.copy(alpha = 0.6f) else CyberCyan.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth().testTag("card_pro_member_database"),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                  imageVector = Icons.Default.AccountCircle,
                  contentDescription = null,
                  tint = if (cloudUserEmail != null) NeonEmerald else CyberCyan,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = "PRO MEMBERS DATABASE ACCOUNT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CyberCyan,
                  )
                  Text(
                    text = cloudUserEmail ?: "Sign in with Google to save your Pro member handle & order record",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (cloudUserEmail != null) {
                TextButton(
                  onClick = onSignOut,
                  modifier = Modifier.heightIn(min = 48.dp).testTag("button_pro_member_signout"),
                ) {
                  Text("Sign Out", color = NeonRose, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }
            }

            if (cloudUserEmail == null) {
              Button(
                onClick = onSignInWithGoogle,
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("button_pro_member_signin"),
              ) {
                Text("Sign in with Google (Pro Account)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
              }
              Text(
                text = "Google Sign-In handles passwords and 2FA securely so no plaintext passwords are stored in Firestore. Additional Email/Password auth can be enabled in Firebase Console.",
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              OutlinedTextField(
                value = usernameInput,
                onValueChange = { usernameInput = it },
                label = { Text("Pro Member Username (3-30 chars)") },
                placeholder = { Text("e.g. tuner_alex") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_pro_member_username"),
              )

              if (proMemberRecord != null) {
                Text(
                  text = "Active Record: @${proMemberRecord.username} • Order ${proMemberRecord.orderId}",
                  fontSize = 11.sp,
                  fontFamily = FontFamily.Monospace,
                  color = NeonEmerald,
                )
              }

              if (billingState.isProUnlocked) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Button(
                    onClick = {
                      if (proMemberRecord != null) onUpdateProUsername(usernameInput)
                      else onSyncProMember(usernameInput)
                    },
                    enabled = !isProMemberSyncing,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color.Black),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("button_sync_pro_member"),
                  ) {
                    Text(
                      text = if (proMemberRecord != null) "Update Handle" else "Save to Pro Database",
                      fontWeight = FontWeight.Bold,
                      fontSize = 12.sp,
                    )
                  }
                  if (proMemberRecord != null) {
                    OutlinedButton(
                      onClick = onDeleteProMember,
                      enabled = !isProMemberSyncing,
                      modifier = Modifier.heightIn(min = 48.dp).testTag("button_delete_pro_member"),
                    ) {
                      Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Pro Member Record", tint = NeonRose, modifier = Modifier.size(18.dp))
                    }
                  }
                }
              } else {
                Text(
                  text = "Complete or restore your $displayPrice Google Play Pro purchase above before saving a Pro membership record.",
                  fontSize = 11.sp,
                  color = NeonAmber,
                )
              }

              if (isCurrentUserAdmin) {
                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                  border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.5f)),
                  modifier = Modifier.fillMaxWidth().testTag("card_admin_pro_roster"),
                ) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = "ADMIN PRO MEMBERS ROSTER (${proMemberRoster.size})",
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = NeonPurple,
                    )
                    if (proMemberRoster.isEmpty()) {
                      Text(
                        text = "No paid Pro members synced to Firestore yet.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    } else {
                      proMemberRoster.take(8).forEach { member ->
                        Text(
                          text = "@${member.username} (${member.email}) • ${member.orderId}",
                          fontSize = 10.sp,
                          fontFamily = FontFamily.Monospace,
                          color = MaterialTheme.colorScheme.onSurface,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }

        // Play Console Developer Setup Instructions
        OutlinedButton(
          onClick = { showConsoleGuide = !showConsoleGuide },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Text(
            text = "Play Console Setup Guide (Payout to Your Bank)",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
          )
          Icon(
            imageVector = if (showConsoleGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
          )
        }

        if (showConsoleGuide) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "1. Open Google Play Console -> Setup -> Payments profile and link your bank account.\n" +
                  "2. Select app package: com.aistudio.bineditor.zqmvxr\n" +
                  "3. Go to Monetize -> Products -> In-app products -> Create product.\n" +
                  "4. Set Product ID = ${PlayBillingManager.PRO_PRODUCT_ID}, Price = \$10.00 USD, and Activate.\n" +
                  "5. All Google Play purchases will then charge \$10.00 and route payouts directly to your Merchant profile.",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = onOpenPrivacyPolicy,
            modifier = Modifier.heightIn(min = 48.dp).testTag("button_pro_privacy_policy"),
          ) {
            Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Privacy Policy", color = CyberCyan, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
          }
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
