package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.CloudAccountUiState

@Composable
fun AuthGateScreen(
  cloudAccountState: CloudAccountUiState,
  onSignInWithEmail: (String, String) -> Unit,
  onSignUpWithEmail: (String, String) -> Unit,
  onSendPasswordReset: (String) -> Unit,
  onSignInWithGoogle: () -> Unit,
  onClearAuthError: () -> Unit = {},
) {
  var emailInput by remember { mutableStateOf("") }
  var passwordInput by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var isSignUpMode by remember { mutableStateOf(false) }

  val bgBrush =
    Brush.verticalGradient(
      colors =
        listOf(
          MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
          MaterialTheme.colorScheme.background,
          MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        )
    )

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(bgBrush)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("auth_gate_screen"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 460.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shadowElevation = 2.dp,
          ) {
            Image(
              painter = painterResource(id = R.drawable.fa_pharmax_logo),
              contentDescription = "FA Pharmax logo",
              modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp).height(76.dp),
              contentScale = ContentScale.Fit,
            )
          }

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Text(
              text = "FA Pharmax",
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Smart Pharmacy Management",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Medicine Stock • Expiry • Inventory & Bills",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }

          Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Sign in to access your store, 6-digit PIN lock, and real-time Cloud Firestore backup.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = !isSignUpMode,
              onClick = {
                isSignUpMode = false
                onClearAuthError()
              },
              label = { Text("Sign In") },
              modifier = Modifier.weight(1f).testTag("auth_mode_signin"),
            )
            FilterChip(
              selected = isSignUpMode,
              onClick = {
                isSignUpMode = true
                onClearAuthError()
              },
              label = { Text("Create Account") },
              modifier = Modifier.weight(1f).testTag("auth_mode_signup"),
            )
          }

          OutlinedTextField(
            value = emailInput,
            onValueChange = {
              emailInput = it
              if (!cloudAccountState.authError.isNullOrBlank()) onClearAuthError()
            },
            label = { Text("Email Address") },
            leadingIcon = {
              Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_email_input"),
          )

          OutlinedTextField(
            value = passwordInput,
            onValueChange = {
              passwordInput = it
              if (!cloudAccountState.authError.isNullOrBlank()) onClearAuthError()
            },
            label = { Text("Password (min 6 chars)") },
            leadingIcon = {
              Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(
                  imageVector =
                    if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = if (passwordVisible) "Hide password" else "Show password",
                )
              }
            },
            visualTransformation =
              if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation('\u2022'),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
          )

          val authErr = cloudAccountState.authError
          if (!authErr.isNullOrBlank()) {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().testTag("auth_error_box"),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = authErr,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                if (!isSignUpMode && authErr.contains("Create Account", ignoreCase = true)) {
                  TextButton(
                    onClick = {
                      isSignUpMode = true
                      onClearAuthError()
                    },
                    modifier = Modifier.align(Alignment.End).testTag("auth_switch_signup_helper"),
                  ) {
                    Text(
                      text = "Switch to Create Account",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onErrorContainer,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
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
                .testTag("auth_email_submit_btn"),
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
              text = if (isSignUpMode) "Create Account & Continue" else "Sign In with Email",
              style = MaterialTheme.typography.labelLarge,
            )
          }

          if (!isSignUpMode) {
            TextButton(
              onClick = { onSendPasswordReset(emailInput) },
              enabled = !cloudAccountState.isAuthBusy,
              modifier = Modifier.align(Alignment.End).testTag("auth_forgot_password_btn"),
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
            Text(
              text = "OR",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
          }

          OutlinedButton(
            onClick = onSignInWithGoogle,
            enabled = !cloudAccountState.isAuthBusy,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("auth_google_sign_in_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sign in with Google", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}
