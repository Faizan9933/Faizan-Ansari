package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.local.PinConfig
import com.example.data.remote.CloudAuthUser

@Composable
fun SecurityPinDotsIndicator(
  enteredCount: Int,
  isError: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(PinConfig.PIN_LENGTH) { index ->
      val filled = index < enteredCount
      Box(
        modifier =
          Modifier.size(11.dp)
            .clip(CircleShape)
            .background(
              when {
                isError -> MaterialTheme.colorScheme.errorContainer
                filled -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surfaceVariant
              }
            )
            .border(
              width = 1.dp,
              color =
                when {
                  isError -> MaterialTheme.colorScheme.error
                  filled -> MaterialTheme.colorScheme.primary
                  else -> MaterialTheme.colorScheme.outline
                },
              shape = CircleShape,
            )
      )
    }
  }
}

@Composable
fun MaskedSixDigitPinField(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  enabled: Boolean = true,
  isError: Boolean = false,
  testTag: String,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    OutlinedTextField(
      value = value,
      onValueChange = { incoming ->
        onValueChange(incoming.filter(Char::isDigit).take(PinConfig.PIN_LENGTH))
      },
      label = { Text(label) },
      placeholder = { Text("••••••") },
      leadingIcon = {
        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
      },
      visualTransformation = PasswordVisualTransformation('\u2022'),
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
      singleLine = true,
      enabled = enabled,
      isError = isError,
      modifier = Modifier.fillMaxWidth().testTag(testTag),
    )
    SecurityPinDotsIndicator(enteredCount = value.length, isError = isError)
  }
}

@Composable
fun ChangeSixDigitPinDialog(
  user: CloudAuthUser?,
  onDismiss: () -> Unit,
  onSubmitWithCurrentPin: (
    currentPin: String,
    newPin: String,
    confirmPin: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
  ) -> Unit,
  onSubmitWithPasswordReauth: (
    password: String,
    newPin: String,
    confirmPin: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
  ) -> Unit,
  onSubmitWithGoogleReauth: (
    newPin: String,
    confirmPin: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
  ) -> Unit,
  onSuccessMessage: (String) -> Unit,
) {
  var useReauthBypass by remember { mutableStateOf(false) }
  var currentPin by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var newPin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }
  var isBusy by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    icon = { Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
    title = {
      Text(
        text = if (useReauthBypass) "Verify Account & Reset PIN" else "Change 6-Digit PIN",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (!useReauthBypass) {
          Text(
            text = "Enter your current 6-digit PIN and choose a new 6-digit security PIN. It will sync to Cloud across all your devices.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          MaskedSixDigitPinField(
            label = "Current 6-Digit PIN",
            value = currentPin,
            onValueChange = {
              currentPin = it
              errorText = null
            },
            enabled = !isBusy,
            testTag = "dialog_current_pin_input",
          )

          TextButton(
            onClick = {
              useReauthBypass = true
              errorText = null
            },
            enabled = !isBusy,
            modifier =
              Modifier.align(Alignment.End)
                .minimumInteractiveComponentSize()
                .testTag("dialog_forgot_pin_bypass_btn"),
          ) {
            Text(
              text = "Forgot PIN? Verify with Account Password / Re-authenticate",
              style = MaterialTheme.typography.labelMedium,
            )
          }

          HorizontalDivider()
        } else {
          AccountIdentityBanner(user = user)
          Text(
            text = "Re-authenticate your account below to set a new 6-digit PIN without losing any store data.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          val showPassword = user == null || user.hasPasswordProvider || !user.hasGoogleProvider
          if (showPassword) {
            OutlinedTextField(
              value = password,
              onValueChange = {
                password = it
                errorText = null
              },
              label = { Text("Account Password") },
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
              enabled = !isBusy,
              modifier = Modifier.fillMaxWidth().testTag("dialog_reauth_password_input"),
            )
          }

          TextButton(
            onClick = {
              useReauthBypass = false
              errorText = null
            },
            enabled = !isBusy,
            modifier = Modifier.align(Alignment.End),
          ) {
            Text("Use Current 6-Digit PIN instead", style = MaterialTheme.typography.labelMedium)
          }
        }

        MaskedSixDigitPinField(
          label = "New 6-Digit PIN",
          value = newPin,
          onValueChange = {
            newPin = it
            errorText = null
          },
          enabled = !isBusy,
          testTag = "dialog_new_pin_input",
        )

        MaskedSixDigitPinField(
          label = "Confirm New 6-Digit PIN",
          value = confirmPin,
          onValueChange = {
            confirmPin = it
            errorText = null
          },
          enabled = !isBusy,
          testTag = "dialog_confirm_pin_input",
        )

        if (!errorText.isNullOrBlank()) {
          ErrorNoticeBanner(text = errorText.orEmpty())
        }

        if (useReauthBypass && user?.hasGoogleProvider == true) {
          OutlinedButton(
            onClick = {
              isBusy = true
              errorText = null
              onSubmitWithGoogleReauth(
                newPin,
                confirmPin,
                { msg ->
                  isBusy = false
                  onSuccessMessage(msg)
                  onDismiss()
                },
                { err ->
                  isBusy = false
                  errorText = err
                },
              )
            },
            enabled = !isBusy,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("dialog_reauth_google_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Verify with Google Sign-In & Save PIN")
          }
        }
      }
    },
    confirmButton = {
      val showPrimaryPasswordBtn =
        !useReauthBypass || user == null || user.hasPasswordProvider || !user.hasGoogleProvider
      if (showPrimaryPasswordBtn) {
        Button(
          onClick = {
            isBusy = true
            errorText = null
            if (!useReauthBypass) {
              onSubmitWithCurrentPin(
                currentPin,
                newPin,
                confirmPin,
                { msg ->
                  isBusy = false
                  onSuccessMessage(msg)
                  onDismiss()
                },
                { err ->
                  isBusy = false
                  errorText = err
                },
              )
            } else {
              onSubmitWithPasswordReauth(
                password,
                newPin,
                confirmPin,
                { msg ->
                  isBusy = false
                  onSuccessMessage(msg)
                  onDismiss()
                },
                { err ->
                  isBusy = false
                  errorText = err
                },
              )
            }
          },
          enabled = !isBusy,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("dialog_save_pin_btn"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(if (useReauthBypass) "Verify Password & Save PIN" else "Update 6-Digit PIN")
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !isBusy,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun ForgotSixDigitPinDialog(
  user: CloudAuthUser?,
  onDismiss: () -> Unit,
  onSubmitWithPasswordReauth: (
    password: String,
    newPin: String,
    confirmPin: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
  ) -> Unit,
  onSubmitWithGoogleReauth: (
    newPin: String,
    confirmPin: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
  ) -> Unit,
  onSuccessMessage: (String) -> Unit,
) {
  var password by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var newPin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }
  var isBusy by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val showPassword = user == null || user.hasPasswordProvider || !user.hasGoogleProvider

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    icon = { Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
    title = { Text("Forgot 6-Digit PIN?", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        AccountIdentityBanner(user = user)
        Text(
          text = "Verify your account to set a new 6-digit security PIN. All your store medicines, profile, and bills stay completely intact and sync to Cloud.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (showPassword) {
          OutlinedTextField(
            value = password,
            onValueChange = {
              password = it
              errorText = null
            },
            label = { Text("Account Password") },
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
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth().testTag("forgot_pin_password_input"),
          )
        }

        MaskedSixDigitPinField(
          label = "New 6-Digit PIN",
          value = newPin,
          onValueChange = {
            newPin = it
            errorText = null
          },
          enabled = !isBusy,
          testTag = "forgot_pin_new_input",
        )

        MaskedSixDigitPinField(
          label = "Confirm New 6-Digit PIN",
          value = confirmPin,
          onValueChange = {
            confirmPin = it
            errorText = null
          },
          enabled = !isBusy,
          testTag = "forgot_pin_confirm_input",
        )

        if (!errorText.isNullOrBlank()) {
          ErrorNoticeBanner(text = errorText.orEmpty())
        }

        if (user?.hasGoogleProvider == true) {
          OutlinedButton(
            onClick = {
              isBusy = true
              errorText = null
              onSubmitWithGoogleReauth(
                newPin,
                confirmPin,
                { msg ->
                  isBusy = false
                  onSuccessMessage(msg)
                  onDismiss()
                },
                { err ->
                  isBusy = false
                  errorText = err
                },
              )
            },
            enabled = !isBusy,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("forgot_pin_google_verify_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Verify with Google Sign-In & Reset PIN")
          }
        }
      }
    },
    confirmButton = {
      if (showPassword) {
        Button(
          onClick = {
            isBusy = true
            errorText = null
            onSubmitWithPasswordReauth(
              password,
              newPin,
              confirmPin,
              { msg ->
                isBusy = false
                onSuccessMessage(msg)
                onDismiss()
              },
              { err ->
                isBusy = false
                errorText = err
              },
            )
          },
          enabled = !isBusy,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("forgot_pin_save_btn"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text("Verify & Reset PIN")
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !isBusy,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Text("Cancel")
      }
    },
  )
}

@Composable
private fun AccountIdentityBanner(user: CloudAuthUser?) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = user?.email?.ifBlank { user.displayName } ?: "Signed-in Account",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Provider: ${user?.providerLabel ?: "Email"}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun ErrorNoticeBanner(text: String) {
  Surface(
    color = MaterialTheme.colorScheme.errorContainer,
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("pin_dialog_error_banner"),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onErrorContainer,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
    )
  }
}
