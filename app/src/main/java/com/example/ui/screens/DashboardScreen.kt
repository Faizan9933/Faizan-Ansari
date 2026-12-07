package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.MedicineEntity
import com.example.data.model.ExpiryStatus
import com.example.data.model.StockStatus
import com.example.data.model.StoreProfile
import com.example.data.model.UserRole
import com.example.data.model.formatInr
import com.example.ui.DashboardState
import com.example.ui.InventoryFilter
import com.example.ui.theme.JetBrainsMonoFamily

private const val DASHBOARD_ALERT_PREVIEW_LIMIT = 15

@Composable
fun DashboardScreen(
  dashboard: DashboardState,
  storeProfile: StoreProfile,
  activeRole: UserRole,
  onEditStoreProfileClick: () -> Unit,
  onQuickRestockClick: (MedicineEntity) -> Unit,
  onMrpExpiryBackClick: (MedicineEntity) -> Unit,
  onOpenPos: () -> Unit,
  onOpenInventory: (InventoryFilter) -> Unit,
) {
  val isOwner = activeRole == UserRole.OWNER
  val previewExpiryAlerts =
    remember(dashboard.expiryAlerts) { dashboard.expiryAlerts.take(DASHBOARD_ALERT_PREVIEW_LIMIT) }
  val previewLowStockAlerts =
    remember(dashboard.lowStockAlerts) { dashboard.lowStockAlerts.take(DASHBOARD_ALERT_PREVIEW_LIMIT) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Store Hero Summary Card
    item(key = "dash_hero") {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                Brush.horizontalGradient(
                  listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                  )
                )
              )
              .padding(16.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text = storeProfile.storeName.trim().ifBlank { "Set Up Your Medical Store" },
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (storeProfile.isConfigured) {
                  val subDetails =
                    remember(storeProfile) {
                      buildList {
                        if (storeProfile.storeAddress.isNotBlank()) add(storeProfile.storeAddress.trim())
                        if (storeProfile.phoneNumber.isNotBlank()) add("Ph: ${storeProfile.phoneNumber.trim()}")
                        if (storeProfile.dlNumber.isNotBlank()) add("DL: ${storeProfile.dlNumber.trim()}")
                        if (storeProfile.gstin.isNotBlank()) add("GSTIN: ${storeProfile.gstin.trim()}")
                      }.joinToString(" • ")
                    }
                  if (subDetails.isNotEmpty()) {
                    Text(
                      text = subDetails,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                Text(
                  text =
                    if (isOwner) "Owner Command Center • Full Financial & Stock Control"
                    else "Staff Counter Terminal • Stock Lookup & Billing",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
              }

              if (isOwner || !storeProfile.isConfigured) {
                FilledTonalButton(
                  onClick = onEditStoreProfileClick,
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("dash_store_profile_btn"),
                  shape = RoundedCornerShape(10.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                  Icon(
                    imageVector = if (storeProfile.isConfigured) Icons.Filled.Edit else Icons.Filled.Storefront,
                    contentDescription = "Store Profile",
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = if (storeProfile.isConfigured) "Store" else "Setup Store",
                    style = MaterialTheme.typography.labelMedium,
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = onOpenPos,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("dash_pos_cta"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Bill", style = MaterialTheme.typography.labelLarge)
              }
              FilledTonalButton(
                onClick = { onOpenInventory(InventoryFilter.ALL) },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("dash_search_cta"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Find Stock", style = MaterialTheme.typography.labelLarge)
              }
            }
          }
        }
      }
    }

    // KPI Cards
    item(key = "dash_kpis") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isOwner) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            MetricTile(
              modifier = Modifier.weight(1f),
              title = "Total Stock Value",
              value = remember(dashboard.totalStockValue) { formatInr(dashboard.totalStockValue) },
              subtitle = "${dashboard.totalMedicines} SKUs in store",
              icon = Icons.Filled.CurrencyRupee,
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            MetricTile(
              modifier = Modifier.weight(1f),
              title = "Today's Sales",
              value = remember(dashboard.todaySalesTotal) { formatInr(dashboard.todaySalesTotal) },
              subtitle = "${dashboard.todayBillCount} bills today",
              icon = Icons.Filled.ReceiptLong,
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        } else {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Staff Counter Mode: Total stock value & revenue metrics are restricted to Owner PIN.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          MetricTile(
            modifier = Modifier.weight(1f),
            title = "Total Medicines",
            value = dashboard.totalMedicines.toString(),
            subtitle = "A–Z catalog",
            icon = Icons.Filled.Inventory2,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = { onOpenInventory(InventoryFilter.ALL) },
          )
          MetricTile(
            modifier = Modifier.weight(1f),
            title = "Low / Out Stock",
            value = dashboard.lowStockAlerts.size.toString(),
            subtitle = "Qty ≤ 5 packs",
            icon = Icons.Filled.WarningAmber,
            containerColor =
              if (dashboard.lowStockAlerts.isNotEmpty()) MaterialTheme.colorScheme.tertiaryContainer
              else MaterialTheme.colorScheme.surface,
            contentColor =
              if (dashboard.lowStockAlerts.isNotEmpty()) MaterialTheme.colorScheme.onTertiaryContainer
              else MaterialTheme.colorScheme.onSurface,
            onClick = { onOpenInventory(InventoryFilter.LOW_OR_OUT) },
          )
          MetricTile(
            modifier = Modifier.weight(1f),
            title = "Expiry Alerts",
            value = dashboard.expiryAlerts.size.toString(),
            subtitle = "≤ 90 days",
            icon = Icons.Filled.EventBusy,
            containerColor =
              if (dashboard.expiryAlerts.isNotEmpty()) MaterialTheme.colorScheme.errorContainer
              else MaterialTheme.colorScheme.surface,
            contentColor =
              if (dashboard.expiryAlerts.isNotEmpty()) MaterialTheme.colorScheme.onErrorContainer
              else MaterialTheme.colorScheme.onSurface,
            onClick = { onOpenInventory(InventoryFilter.NEAR_EXPIRY) },
          )
        }
      }
    }

    // Near Expiry / Expired Alerts Section
    item(key = "dash_expiry_header") {
      SectionHeader(
        title = "Near Expiry & Expired Alerts (≤ 90 days)",
        count = dashboard.expiryAlerts.size,
        actionLabel = "View All",
        onAction = { onOpenInventory(InventoryFilter.NEAR_EXPIRY) },
      )
    }

    if (dashboard.expiryAlerts.isEmpty()) {
      item(key = "dash_expiry_empty") {
        EmptyAlertCard("No medicines expiring within the next 90 days.")
      }
    } else {
      items(
        items = previewExpiryAlerts,
        key = { "exp_${it.entity.id}" },
        contentType = { "alert_row" },
      ) { item ->
        val med = item.entity
        val isExpired = item.expiryStatus == ExpiryStatus.EXPIRED
        AlertRowCard(
          brandName = med.brandName,
          detail = "${med.dosageForm} • Batch ${med.batchNo} • ${med.rackLocation} • Qty ${med.packQuantity}",
          badgeText = if (isExpired) "EXPIRED (${med.expiryMonthYear})" else "EXP ${med.expiryMonthYear}",
          isCritical = isExpired,
          trailingAction =
            if (isOwner) {
              {
                FilledTonalButton(
                  onClick = { onMrpExpiryBackClick(med) },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("expiry_back_btn_${med.id}"),
                  shape = RoundedCornerShape(10.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                  Text("Expiry Back", style = MaterialTheme.typography.labelMedium)
                }
              }
            } else null,
        )
      }
      if (dashboard.expiryAlerts.size > DASHBOARD_ALERT_PREVIEW_LIMIT) {
        item(key = "dash_expiry_more") {
          TextButton(
            onClick = { onOpenInventory(InventoryFilter.NEAR_EXPIRY) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("View All ${dashboard.expiryAlerts.size} Expiry Alerts in Inventory")
          }
        }
      }
    }

    // Out of Stock / Low Stock Alerts Section
    item(key = "dash_low_stock_header") {
      Spacer(modifier = Modifier.height(4.dp))
      SectionHeader(
        title = "Out of Stock & Low Stock Alerts (Qty ≤ 5)",
        count = dashboard.lowStockAlerts.size,
        actionLabel = "View All",
        onAction = { onOpenInventory(InventoryFilter.LOW_OR_OUT) },
      )
    }

    if (dashboard.lowStockAlerts.isEmpty()) {
      item(key = "dash_low_stock_empty") {
        EmptyAlertCard("All medicines are well-stocked above 5 packs.")
      }
    } else {
      items(
        items = previewLowStockAlerts,
        key = { "low_${it.entity.id}" },
        contentType = { "alert_row" },
      ) { item ->
        val med = item.entity
        val isOut = item.stockStatus == StockStatus.OUT_OF_STOCK
        AlertRowCard(
          brandName = med.brandName,
          detail = "${med.dosageForm} • ${med.rackLocation} • MRP ${item.mrpFormatted}",
          badgeText = if (isOut) "OUT OF STOCK" else "LOW: ${med.packQuantity} left",
          isCritical = isOut,
          trailingAction =
            if (isOwner) {
              {
                FilledTonalButton(
                  onClick = { onQuickRestockClick(med) },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("restock_btn_${med.id}"),
                  shape = RoundedCornerShape(10.dp),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Restock", style = MaterialTheme.typography.labelMedium)
                }
              }
            } else null,
        )
      }
      if (dashboard.lowStockAlerts.size > DASHBOARD_ALERT_PREVIEW_LIMIT) {
        item(key = "dash_low_stock_more") {
          TextButton(
            onClick = { onOpenInventory(InventoryFilter.LOW_OR_OUT) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("View All ${dashboard.lowStockAlerts.size} Stock Alerts in Inventory")
          }
        }
      }
    }

    item(key = "dash_bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
  }
}

@Composable
private fun MetricTile(
  modifier: Modifier = Modifier,
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  containerColor: Color,
  contentColor: Color,
  onClick: (() -> Unit)? = null,
) {
  Card(
    modifier = modifier,
    onClick = onClick ?: {},
    enabled = onClick != null,
    shape = MaterialTheme.shapes.medium,
    colors =
      CardDefaults.cardColors(
        containerColor = containerColor,
        disabledContainerColor = containerColor,
        contentColor = contentColor,
        disabledContentColor = contentColor,
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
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
          text = title,
          style = MaterialTheme.typography.labelSmall,
          color = contentColor.copy(alpha = 0.85f),
          maxLines = 1,
        )
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = contentColor.copy(alpha = 0.85f),
          modifier = Modifier.size(16.dp),
        )
      }
      Text(
        text = value,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleLarge,
        color = contentColor,
        maxLines = 1,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor.copy(alpha = 0.75f),
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun SectionHeader(
  title: String,
  count: Int,
  actionLabel: String,
  onAction: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.weight(1f),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(999.dp),
      ) {
        Text(
          text = count.toString(),
          fontFamily = JetBrainsMonoFamily,
          style = MaterialTheme.typography.labelSmall,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
      }
    }
    TextButton(onClick = onAction) {
      Text(actionLabel, style = MaterialTheme.typography.labelMedium)
    }
  }
}

@Composable
private fun AlertRowCard(
  brandName: String,
  detail: String,
  badgeText: String,
  isCritical: Boolean,
  trailingAction: (@Composable () -> Unit)?,
) {
  val container =
    if (isCritical) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
    else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
  val badgeBg =
    if (isCritical) MaterialTheme.colorScheme.error
    else MaterialTheme.colorScheme.tertiary
  val badgeFg = Color.White

  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border =
      BorderStroke(
        1.dp,
        if (isCritical) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f),
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().background(container.copy(alpha = 0.2f)).padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = brandName,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          color = badgeBg,
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = badgeText,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = badgeFg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
      if (trailingAction != null) {
        trailingAction()
      }
    }
  }
}

@Composable
private fun EmptyAlertCard(message: String) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.fillMaxWidth().padding(14.dp),
    )
  }
}
