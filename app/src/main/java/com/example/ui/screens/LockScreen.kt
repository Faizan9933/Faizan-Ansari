package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.PinConfig
import com.example.data.model.StoreProfile
import com.example.data.remote.CloudSyncState
import com.example.ui.CloudAccountUiState
import com.example.ui.SecurityState
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

@Composable
fun LockScreen(
  securityState: SecurityState,
  storeProfile: StoreProfile,
  cloudAccountState: CloudAccountUiState,
  onDigitPress: (Char) -> Unit,
  onBackspace: () -> Unit,
  onClear: () -> Unit,
  onForgotPinClick: () -> Unit,
  onSignOutCloud: () -> Unit,
) {
  val shakeOffset = remember { Animatable(0f) }

  LaunchedEffect(securityState.pinError) {
    if (securityState.pinError != null) {
      val sequence = listOf(-18f, 18f, -14f, 14f, -8f, 8f, 0f)
      for (target in sequence) {
        shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 45))
      }
    }
  }

  val bgBrush =
    Brush.verticalGradient(
      colors =
        listOf(
          MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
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
        .testTag("pin_lock_screen"),
    contentAlignment = Alignment.Center,
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
      contentAlignment = Alignment.Center,
    ) {
      val isWide = maxWidth >= 760.dp
      if (isWide) {
        Row(
          modifier = Modifier.widthIn(max = 960.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(24.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            LockBrandAndSessionCard(
              lockNotice = securityState.lockNotice,
              storeProfile = storeProfile,
              cloudAccountState = cloudAccountState,
              onSignOutCloud = onSignOutCloud,
            )
          }
          PinPadCard(
            modifier = Modifier.weight(1f),
            securityState = securityState,
            shakeX = shakeOffset.value,
            onDigitPress = onDigitPress,
            onBackspace = onBackspace,
            onClear = onClear,
            onForgotPinClick = onForgotPinClick,
          )
        }
      } else {
        Column(
          modifier =
            Modifier.widthIn(max = 460.dp)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          LockBrandAndSessionCard(
            modifier = Modifier.fillMaxWidth(),
            lockNotice = securityState.lockNotice,
            storeProfile = storeProfile,
            cloudAccountState = cloudAccountState,
            onSignOutCloud = onSignOutCloud,
          )
          PinPadCard(
            modifier = Modifier.fillMaxWidth(),
            securityState = securityState,
            shakeX = shakeOffset.value,
            onDigitPress = onDigitPress,
            onBackspace = onBackspace,
            onClear = onClear,
            onForgotPinClick = onForgotPinClick,
          )
        }
      }
    }
  }
}

@Composable
private fun LockBrandAndSessionCard(
  modifier: Modifier = Modifier,
  lockNotice: String?,
  storeProfile: StoreProfile,
  cloudAccountState: CloudAccountUiState,
  onSignOutCloud: () -> Unit,
) {
  Card(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
      ) {
        Image(
          painter = painterResource(id = R.drawable.fa_pharmax_logo),
          contentDescription = "FA Pharmax logo",
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(60.dp),
          contentScale = ContentScale.Fit,
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "FA Pharmax",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "Smart Pharmacy Management",
          style = MaterialTheme.typography.labelLarge,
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

      if (storeProfile.isConfigured) {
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
              imageVector = Icons.Filled.Storefront,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = storeProfile.storeName,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      AnimatedVisibility(visible = lockNotice != null) {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = lockNotice.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }

      val user = cloudAccountState.user
      val syncState = cloudAccountState.syncState
      if (user != null) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Filled.CloudDone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Column {
                Text(
                  text = user.email.ifBlank { user.displayName },
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                val syncStatusText =
                  when (syncState) {
                    is CloudSyncState.Synced ->
                      "Synced to Cloud • ${syncState.syncedMedicines} meds, ${syncState.syncedBills} bills"
                    CloudSyncState.Syncing -> "Syncing to Cloud..."
                    is CloudSyncState.Error -> syncState.message
                    CloudSyncState.SignedOut -> "Connecting..."
                  }
                Text(
                  text = syncStatusText,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            TextButton(
              onClick = onSignOutCloud,
              enabled = !cloudAccountState.isAuthBusy,
              modifier = Modifier.testTag("lock_logout_btn"),
            ) {
              Icon(
                Icons.AutoMirrored.Filled.Logout,
                contentDescription = "Logout cloud",
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("Logout", style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PinPadCard(
  modifier: Modifier = Modifier,
  securityState: SecurityState,
  shakeX: Float,
  onDigitPress: (Char) -> Unit,
  onBackspace: () -> Unit,
  onClear: () -> Unit,
  onForgotPinClick: () -> Unit,
) {
  Card(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = "Locked",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "Enter 6-Digit Access PIN",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      AnimatedVisibility(visible = securityState.pinConfig.legacyPinsReset) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Security upgraded to 6-digit PINs. Set new 6-digit PINs in Settings.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }

      // 6-dot circular PIN indicator (all digits masked)
      Row(
        modifier = Modifier.offset { IntOffset(shakeX.roundToInt(), 0) }.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        repeat(PinConfig.PIN_LENGTH) { index ->
          val filled = index < securityState.enteredPin.length
          val isError = securityState.pinError != null
          Box(
            modifier =
              Modifier.size(16.dp)
                .clip(CircleShape)
                .background(
                  when {
                    isError -> MaterialTheme.colorScheme.errorContainer
                    filled -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                  }
                )
                .border(
                  width = 1.5.dp,
                  color =
                    when {
                      isError -> MaterialTheme.colorScheme.error
                      filled -> MaterialTheme.colorScheme.primary
                      else -> MaterialTheme.colorScheme.outline
                    },
                  shape = CircleShape,
                )
                .testTag("pin_dot_$index")
          )
        }
      }

      AnimatedVisibility(visible = securityState.pinError != null) {
        Text(
          text = securityState.pinError.orEmpty(),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.error,
          textAlign = TextAlign.Center,
        )
      }

      val rows =
        listOf(
          listOf("1", "2", "3"),
          listOf("4", "5", "6"),
          listOf("7", "8", "9"),
          listOf("CLR", "0", "DEL"),
        )

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rows.forEach { row ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            row.forEach { key ->
              when (key) {
                "CLR" -> {
                  OutlinedButton(
                    onClick = onClear,
                    modifier =
                      Modifier.weight(1f)
                        .height(54.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("pin_clear"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(0.dp),
                  ) {
                    Text(
                      text = "CLR",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                "DEL" -> {
                  OutlinedButton(
                    onClick = onBackspace,
                    modifier =
                      Modifier.weight(1f)
                        .height(54.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("pin_backspace"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(0.dp),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.Backspace,
                      contentDescription = "Backspace",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                else -> {
                  FilledTonalButton(
                    onClick = { onDigitPress(key.first()) },
                    modifier =
                      Modifier.weight(1f)
                        .height(54.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("pin_key_$key"),
                    shape = RoundedCornerShape(14.dp),
                    colors =
                      ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                      ),
                    contentPadding = PaddingValues(0.dp),
                  ) {
                    Text(
                      text = key,
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 20.sp,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }
        }
      }

      TextButton(
        onClick = onForgotPinClick,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("forgot_pin_link"),
      ) {
        Text(
          text = "Forgot 6-Digit PIN?",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}
