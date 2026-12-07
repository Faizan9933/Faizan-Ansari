package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.AuditLogEntity
import com.example.data.local.PinConfig
import com.example.data.model.StoreProfile
import com.example.data.model.UserRole
import com.example.data.model.formatShortDate
import com.example.data.remote.CloudSyncState
import com.example.ui.CloudAccountUiState
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun AdminScreen(
  pinConfig: PinConfig,
  storeProfile: StoreProfile,
  auditLogs: List<AuditLogEntity>,
  cloudAccountState: CloudAccountUiState,
  isLoadingCatalogToCloud: Boolean,
  onSaveStoreProfile: (String, String, String, String, String) -> Boolean,
  onSignInWithEmail: (String, String) -> Unit,
  onSignUpWithEmail: (String, String) -> Unit,
  onSendPasswordReset: (String) -> Unit,
  onGoogleSignIn: () -> Unit,
  onGoogleSignOut: () -> Unit,
  onSyncNow: () -> Unit,
  onLoadStarterCatalogToCloud: () -> Unit,
  onOpenChangePinDialog: () -> Unit,
  onUpdateStaffPin: (String) -> Boolean,
  onBackupJson: () -> Unit,
  onRestoreJson: () -> Unit,
  onExportCsv: () -> Unit,
) {
  var storeNameInput by remember(storeProfile) { mutableStateOf(storeProfile.storeName) }
  var storeAddressInput by remember(storeProfile) { mutableStateOf(storeProfile.storeAddress) }
  var phoneInput by remember(storeProfile) { mutableStateOf(storeProfile.phoneNumber) }
  var dlInput by remember(storeProfile) { mutableStateOf(storeProfile.dlNumber) }
  var gstinInput by remember(storeProfile) { mutableStateOf(storeProfile.gstin) }

  var emailInput by remember { mutableStateOf("") }
  var passwordInput by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var isSignUpMode by remember { mutableStateOf(false) }

  var staffPinInput by remember { mutableStateOf("") }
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
    // Store Profile Settings Card
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Filled.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text("Store Profile", style = MaterialTheme.typography.titleMedium)
            }
            Surface(
              color =
                if (storeProfile.isConfigured) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.tertiaryContainer,
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = if (storeProfile.isConfigured) "CONFIGURED" else "SETUP NEEDED",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (storeProfile.isConfigured) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }

          Text(
            text = "Your Medical Store Name, address, phone, and DL / GST details appear on the Dashboard and every printed or shared POS invoice.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          OutlinedTextField(
            value = storeNameInput,
            onValueChange = { storeNameInput = it },
            label = { Text("Medical Store Name *") },
            placeholder = { Text("Enter your medical store name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_store_name_input"),
          )

          OutlinedTextField(
            value = storeAddressInput,
            onValueChange = { storeAddressInput = it },
            label = { Text("Store Address") },
            placeholder = { Text("Shop No, Street, City, PIN") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("settings_store_address_input"),
          )

          OutlinedTextField(
            value = phoneInput,
            onValueChange = { phoneInput = it },
            label = { Text("Phone Number") },
            placeholder = { Text("+91 98XXXXXXXX") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_store_phone_input"),
          )

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = dlInput,
              onValueChange = { dlInput = it.uppercase() },
              label = { Text("DL No.") },
              placeholder = { Text("DL-20B/21B") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("settings_store_dl_input"),
            )
            OutlinedTextField(
              value = gstinInput,
              onValueChange = { gstinInput = it.uppercase() },
              label = { Text("GSTIN") },
              placeholder = { Text("27ABCDE1234F1Z5") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("settings_store_gstin_input"),
            )
          }

          Button(
            onClick = {
              onSaveStoreProfile(
                storeNameInput,
                storeAddressInput,
                phoneInput,
                dlInput,
                gstinInput,
              )
            },
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("settings_save_store_profile_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save Store Profile", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    // Cross-Device Cloud Sync & Login Settings Card (Email & Password + Google)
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
              Text("Cross-Device Cloud Sync", style = MaterialTheme.typography.titleMedium)
            }

            val badgeText =
              when {
                user == null -> "SIGNED OUT"
                syncState is CloudSyncState.Synced -> "SYNCED TO CLOUD"
                syncState is CloudSyncState.Syncing -> "SYNCING..."
                syncState is CloudSyncState.Error -> "OFFLINE CACHED"
                else -> "CONNECTING"
              }
            Surface(
              color =
                when {
                  user == null -> MaterialTheme.colorScheme.surfaceVariant
                  syncState is CloudSyncState.Error -> MaterialTheme.colorScheme.tertiaryContainer
                  else -> MaterialTheme.colorScheme.primaryContainer
                },
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = badgeText,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall,
                color =
                  when {
                    user == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    syncState is CloudSyncState.Error -> MaterialTheme.colorScheme.onTertiaryContainer
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                  },
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }

          if (user == null) {
            Text(
              text =
                "Store data runs 100% offline in Room. Sign in with Email & Password or Google to sync your Store Profile, medicines, and bills in real time across phones and laptops.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = !isSignUpMode,
                onClick = { isSignUpMode = false },
                label = { Text("Sign In") },
                modifier = Modifier.testTag("settings_auth_signin_tab"),
              )
              FilterChip(
                selected = isSignUpMode,
                onClick = { isSignUpMode = true },
                label = { Text("Create Account") },
                modifier = Modifier.testTag("settings_auth_signup_tab"),
              )
            }

            OutlinedTextField(
              value = emailInput,
              onValueChange = { emailInput = it },
              label = { Text("Email Address") },
              leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp)) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("settings_email_input"),
            )

            OutlinedTextField(
              value = passwordInput,
              onValueChange = { passwordInput = it },
              label = { Text("Password (min 6 chars)") },
              leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
              trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                  Icon(
                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                  )
                }
              },
              visualTransformation =
                if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation('\u2022'),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("settings_password_input"),
            )

            val authError = cloudAccountState.authError
            if (!authError.isNullOrBlank()) {
              Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("google_auth_error_box"),
              ) {
                Text(
                  text = authError,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
              }
            }

            Button(
              onClick = {
                if (isSignUpMode) onSignUpWithEmail(emailInput, passwordInput)
                else onSignInWithEmail(emailInput, passwordInput)
              },
              enabled = !cloudAccountState.isAuthBusy,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("email_sign_in_btn"),
              shape = RoundedCornerShape(12.dp),
            ) {
              if (cloudAccountState.isAuthBusy) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text(
                text = if (isSignUpMode) "Create Account with Email" else "Sign In with Email",
                style = MaterialTheme.typography.labelLarge,
              )
            }

            if (!isSignUpMode) {
              TextButton(
                onClick = { onSendPasswordReset(emailInput) },
                enabled = !cloudAccountState.isAuthBusy,
                modifier = Modifier.align(Alignment.End),
              ) {
                Text("Forgot Password?", style = MaterialTheme.typography.labelMedium)
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              HorizontalDivider(modifier = Modifier.weight(1f))
              Text("OR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              HorizontalDivider(modifier = Modifier.weight(1f))
            }

            OutlinedButton(
              onClick = onGoogleSignIn,
              enabled = !cloudAccountState.isAuthBusy,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("google_sign_in_btn"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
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
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp),
                  ) {
                    Text(
                      text = user.providerLabel,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
                if (user.email.isNotBlank()) {
                  Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                val statusLabel =
                  when (syncState) {
                    CloudSyncState.SignedOut -> "Connecting to Cloud Firestore..."
                    CloudSyncState.Syncing -> "Syncing profile, medicines & bills to Cloud..."
                    is CloudSyncState.Synced ->
                      "Synced to Cloud • ${syncState.syncedMedicines} meds & ${syncState.syncedBills} bills • ${formatShortDate(syncState.lastSyncedAt)}"
                    is CloudSyncState.Error -> "Offline cached (Room + Firestore) • ${syncState.message}"
                  }
                Text(
                  text = statusLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (syncState is CloudSyncState.Error) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.testTag("cloud_sync_status_text"),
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

            OutlinedButton(
              onClick = onLoadStarterCatalogToCloud,
              enabled = !isLoadingCatalogToCloud && syncState !is CloudSyncState.Syncing,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("settings_load_500_catalog_btn"),
              shape = RoundedCornerShape(12.dp),
            ) {
              if (isLoadingCatalogToCloud) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Syncing 500+ Medicines to Cloud...", style = MaterialTheme.typography.labelLarge)
              } else {
                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Load 500+ Patent Medicines to Cloud", style = MaterialTheme.typography.labelLarge)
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
            text = "Export full store data (profile, medicines, invoices, audit logs & PINs) as JSON or export inventory to Excel CSV.",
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

    // Security & 6-Digit PIN Card
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.testTag("security_pin_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text("Security & 6-Digit PIN", style = MaterialTheme.typography.titleMedium)
            }
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = "••••••",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }

          Text(
            text = "Protect your store with a hidden 6-digit security PIN. Changes sync immediately to Cloud Firestore so your new PIN works on every phone or laptop.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          if (pinConfig.legacyPinsReset) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "Old 4-digit PINs were automatically reset. Tap 'Change 6-Digit PIN' below to set a new 6-digit PIN.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              )
            }
          }

          Button(
            onClick = onOpenChangePinDialog,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("open_change_pin_dialog_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Change 6-Digit PIN", style = MaterialTheme.typography.labelLarge)
          }

          HorizontalDivider()

          Text(
            text = "Staff Counter Access PIN (6 Digits)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              OutlinedTextField(
                value = staffPinInput,
                onValueChange = { staffPinInput = it.filter(Char::isDigit).take(PinConfig.PIN_LENGTH) },
                label = { Text("New Staff PIN") },
                placeholder = { Text("••••••") },
                visualTransformation = PasswordVisualTransformation('\u2022'),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("staff_pin_input"),
              )
              PinDotsIndicator(enteredCount = staffPinInput.length)
            }

            OutlinedButton(
              onClick = {
                if (onUpdateStaffPin(staffPinInput)) {
                  staffPinInput = ""
                }
              },
              modifier =
                Modifier.padding(top = 6.dp)
                  .minimumInteractiveComponentSize()
                  .testTag("save_staff_pin_btn"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Save Staff")
            }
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

@Composable
private fun PinDotsIndicator(enteredCount: Int) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(PinConfig.PIN_LENGTH) { index ->
      val filled = index < enteredCount
      Box(
        modifier =
          Modifier.size(10.dp)
            .clip(CircleShape)
            .background(
              if (filled) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
              width = 1.dp,
              color =
                if (filled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline,
              shape = CircleShape,
            )
      )
    }
  }
}
