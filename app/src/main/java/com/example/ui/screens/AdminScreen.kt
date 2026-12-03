package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.AuditLogEntity
import com.example.data.local.PinConfig
import com.example.data.model.UserRole
import com.example.data.model.formatShortDate
import com.example.data.remote.CloudSyncState
import com.example.ui.CloudAccountUiState
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun AdminScreen(
  pinConfig: PinConfig,
  auditLogs: List<AuditLogEntity>,
  cloudAccountState: CloudAccountUiState,
  onGoogleSignIn: () -> Unit,
  onGoogleSignOut: () -> Unit,
  onSyncNow: () -> Unit,
  onUpdatePins: (String, String) -> Unit,
  onBackupJson: () -> Unit,
  onRestoreJson: () -> Unit,
  onExportCsv: () -> Unit,
) {
  var ownerPinInput by remember(pinConfig.ownerPin) { mutableStateOf(pinConfig.ownerPin) }
  var staffPinInput by remember(pinConfig.staffPin) { mutableStateOf(pinConfig.staffPin) }
  var roleFilter by remember { mutableStateOf<String?>(null) }

  val visibleLogs =
    remember(auditLogs, roleFilter) {
      if (roleFilter == null) auditLogs
      else auditLogs.filter { it.role.equals(roleFilter, ignoreCase = true) }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Cloud Sync & Google Sign-In Settings Card
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          val user = cloudAccountState.user
          val syncState = cloudAccountState.syncState
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector =
                  when {
                    user == null -> Icons.Filled.CloudOff
                    syncState is CloudSyncState.Syncing -> Icons.Filled.CloudSync
                    else -> Icons.Filled.CloudDone
                  },
                contentDescription = null,
                tint =
                  if (user != null) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text("Cloud Sync & Google Account", style = MaterialTheme.typography.titleMedium)
            }

            Surface(
              color =
                if (user != null) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = if (user != null) "CLOUD ON" else "OFFLINE ONLY",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (user != null) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }

          if (user == null) {
            Text(
              text =
                "The store database runs 100% offline in Room. Sign in with Google to sync medicines, rack locations, and bills with Cloud Firestore.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
              onClick = onGoogleSignIn,
              enabled = !cloudAccountState.isAuthBusy,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("google_sign_in_btn"),
              shape = RoundedCornerShape(12.dp),
            ) {
              if (cloudAccountState.isAuthBusy) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              } else {
                Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
              }
              Spacer(modifier = Modifier.width(8.dp))
              Text("Sign in with Google", style = MaterialTheme.typography.labelLarge)
            }
          } else {
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = user.displayName,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
                if (user.email.isNotBlank()) {
                  Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                val statusLabel =
                  when (syncState) {
                    CloudSyncState.SignedOut -> "Preparing sync..."
                    CloudSyncState.Syncing -> "Syncing medicines, racks & bills with Firestore..."
                    is CloudSyncState.Synced ->
                      "Synced ${syncState.syncedMedicines} medicines & ${syncState.syncedBills} bills • ${formatShortDate(syncState.lastSyncedAt)}"
                    is CloudSyncState.Error -> "Sync notice: ${syncState.message}"
                  }
                Text(
                  text = statusLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (syncState is CloudSyncState.Error) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = onSyncNow,
                enabled = !cloudAccountState.isAuthBusy && syncState !is CloudSyncState.Syncing,
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("cloud_sync_now_btn"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sync Now", style = MaterialTheme.typography.labelMedium)
              }

              OutlinedButton(
                onClick = onGoogleSignOut,
                enabled = !cloudAccountState.isAuthBusy,
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                  ),
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("google_sign_out_btn"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(
                  Icons.AutoMirrored.Filled.Logout,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Logout", style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
      }
    }

    // 1-Click JSON Backup & Restore + CSV Export
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Offline Backup, Restore & Export", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Export full store data (medicines, invoices, audit logs & PINs) as JSON or export inventory to Excel CSV.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onBackupJson,
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("backup_json_btn"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Backup .json", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
              onClick = onRestoreJson,
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("restore_json_btn"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Restore .json", style = MaterialTheme.typography.labelMedium)
            }
          }
          OutlinedButton(
            onClick = onExportCsv,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("admin_export_csv_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Export Inventory Stock to CSV (Excel)", style = MaterialTheme.typography.labelMedium)
          }
        }
      }
    }

    // PIN Management Card
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Security Access PINs (4 Digits)", style = MaterialTheme.typography.titleMedium)
          }

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = ownerPinInput,
              onValueChange = { ownerPinInput = it.filter(Char::isDigit).take(4) },
              label = { Text("Owner PIN") },
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("owner_pin_input"),
            )
            OutlinedTextField(
              value = staffPinInput,
              onValueChange = { staffPinInput = it.filter(Char::isDigit).take(4) },
              label = { Text("Staff Counter PIN") },
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("staff_pin_input"),
            )
          }

          Button(
            onClick = { onUpdatePins(ownerPinInput, staffPinInput) },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_pins_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Text("Save Updated PINs")
          }
        }
      }
    }

    // Audit Log Section Header
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(
            text = "Audit Log (${visibleLogs.size})",
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = roleFilter == null,
            onClick = { roleFilter = null },
            label = { Text("All Roles") },
          )
          FilterChip(
            selected = roleFilter == UserRole.OWNER.badgeLabel,
            onClick = { roleFilter = UserRole.OWNER.badgeLabel },
            label = { Text("Owner") },
          )
          FilterChip(
            selected = roleFilter == UserRole.STAFF.badgeLabel,
            onClick = { roleFilter = UserRole.STAFF.badgeLabel },
            label = { Text("Staff") },
          )
        }
      }
    }

    items(visibleLogs, key = { it.id }) { log ->
      val isOwnerLog = log.role == UserRole.OWNER.badgeLabel
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              Surface(
                color =
                  if (isOwnerLog) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = log.role,
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold,
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (isOwnerLog) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = log.actionType,
                  fontFamily = JetBrainsMonoFamily,
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
            }

            Text(
              text = formatShortDate(log.timestamp),
              fontFamily = JetBrainsMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Text(
            text = log.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }

    item { Spacer(modifier = Modifier.height(24.dp)) }
  }
}
