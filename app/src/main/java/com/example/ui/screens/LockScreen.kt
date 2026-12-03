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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.UserRole
import com.example.ui.SecurityState
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

@Composable
fun LockScreen(
  securityState: SecurityState,
  onDigitPress: (Char) -> Unit,
  onBackspace: () -> Unit,
  onClear: () -> Unit,
  onQuickDemoUnlock: (UserRole) -> Unit,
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
        .navigationBarsPadding(),
    contentAlignment = Alignment.Center,
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
      contentAlignment = Alignment.Center,
    ) {
      val isWide = maxWidth >= 720.dp
      if (isWide) {
        Row(
          modifier = Modifier.widthIn(max = 940.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(28.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StoreIdentityCard(
            modifier = Modifier.weight(1f),
            lockNotice = securityState.lockNotice,
          )
          PinPadCard(
            modifier = Modifier.weight(1f),
            securityState = securityState,
            shakeX = shakeOffset.value,
            onDigitPress = onDigitPress,
            onBackspace = onBackspace,
            onClear = onClear,
            onQuickDemoUnlock = onQuickDemoUnlock,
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
          StoreIdentityCard(
            modifier = Modifier.fillMaxWidth(),
            lockNotice = securityState.lockNotice,
          )
          PinPadCard(
            modifier = Modifier.fillMaxWidth(),
            securityState = securityState,
            shakeX = shakeOffset.value,
            onDigitPress = onDigitPress,
            onBackspace = onBackspace,
            onClear = onClear,
            onQuickDemoUnlock = onQuickDemoUnlock,
          )
        }
      }
    }
  }
}

@Composable
private fun StoreIdentityCard(
  modifier: Modifier = Modifier,
  lockNotice: String?,
) {
  Card(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column {
      Box(modifier = Modifier.fillMaxWidth().height(132.dp)) {
        Image(
          painter = painterResource(id = R.drawable.pharmacy_hero_banner_1796297216314),
          contentDescription = "Faizan Medical Store pharmacy counter",
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.verticalGradient(
                  listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                  )
                )
              )
        )
        Row(
          modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primary,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Filled.MedicalServices,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(26.dp),
              )
            }
          }
          Column {
            Text(
              text = "Faizan Medical Store",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Offline Inventory & POS Terminal",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.VerifiedUser,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "100% Offline • Auto-locks after 5 min inactivity",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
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
  onQuickDemoUnlock: (UserRole) -> Unit,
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
          text = "Enter 4-Digit Access PIN",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      // 4-dot PIN indicator
      Row(
        modifier = Modifier.offset { IntOffset(shakeX.roundToInt(), 0) }.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        repeat(4) { index ->
          val filled = index < securityState.enteredPin.length
          val isError = securityState.pinError != null
          Box(
            modifier =
              Modifier.size(18.dp)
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

      // Custom 3x4 Keypad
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

      Spacer(modifier = Modifier.height(2.dp))

      // 1-Click Quick Demo Unlock
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "1-Click Quick Demo Unlock",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = { onQuickDemoUnlock(UserRole.OWNER) },
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("quick_unlock_owner"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.AdminPanelSettings,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Owner (${securityState.pinConfig.ownerPin})",
              style = MaterialTheme.typography.labelMedium,
            )
          }

          FilledTonalButton(
            onClick = { onQuickDemoUnlock(UserRole.STAFF) },
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("quick_unlock_staff"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Badge,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Staff (${securityState.pinConfig.staffPin})",
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }
    }
  }
}
