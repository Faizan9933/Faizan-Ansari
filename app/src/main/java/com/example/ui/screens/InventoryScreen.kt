package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.MedicineEntity
import com.example.data.model.DosageForm
import com.example.data.model.ExpiryStatus
import com.example.data.model.StockStatus
import com.example.data.model.UserRole
import com.example.data.model.expiryStatus
import com.example.data.model.formatInr
import com.example.data.model.stockStatus
import com.example.ui.InventoryFilter
import com.example.ui.InventoryState
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun InventoryScreen(
  state: InventoryState,
  activeRole: UserRole,
  onSearchChange: (String) -> Unit,
  onFilterChange: (InventoryFilter) -> Unit,
  onDosageFormSelect: (DosageForm?) -> Unit,
  onAddNewClick: () -> Unit,
  onEditClick: (MedicineEntity) -> Unit,
  onRestockClick: (MedicineEntity) -> Unit,
  onMrpExpiryClick: (MedicineEntity) -> Unit,
  onDeleteClick: (MedicineEntity) -> Unit,
  onAddToBillClick: (MedicineEntity) -> Unit,
  onImportCsvClick: () -> Unit,
  onExportCsvClick: () -> Unit,
) {
  val isOwner = activeRole == UserRole.OWNER

  Scaffold(
    containerColor = Color.Transparent,
    floatingActionButton = {
      if (isOwner) {
        FloatingActionButton(
          onClick = onAddNewClick,
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("add_medicine_fab"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = "Add New Medicine")
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Spacer(modifier = Modifier.height(4.dp))

      // Search Bar + CSV Export
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = state.searchQuery,
          onValueChange = onSearchChange,
          placeholder = {
            Text(
              "Search name, salt, rack, tablet, syrup, inj...",
              maxLines = 1,
            )
          },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
          trailingIcon = {
            if (state.searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchChange("") }) {
                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).testTag("inventory_search_input"),
        )

        if (isOwner) {
          OutlinedButton(
            onClick = onAddNewClick,
            modifier = Modifier.height(54.dp).minimumInteractiveComponentSize().testTag("top_add_medicine_btn"),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
          ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Medicine", modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add", style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      // Import CSV & Export Backup (CSV) action row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (isOwner) {
          OutlinedButton(
            onClick = onImportCsvClick,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("import_csv_button"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
          ) {
            Icon(Icons.Filled.UploadFile, contentDescription = "Import CSV", modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Import CSV", style = MaterialTheme.typography.labelMedium, maxLines = 1)
          }
        }

        OutlinedButton(
          onClick = onExportCsvClick,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("export_csv_button"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        ) {
          Icon(Icons.Filled.Download, contentDescription = "Export Backup (CSV)", modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Export Backup (CSV)", style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
      }

      // Status Filter Tabs
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        InventoryFilter.entries.forEach { filter ->
          FilterChip(
            selected = state.activeFilter == filter,
            onClick = { onFilterChange(filter) },
            label = { Text(filter.label) },
            modifier = Modifier.testTag("inv_filter_${filter.name.lowercase()}"),
          )
        }
      }

      // Dosage Form Filter Chips
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = state.selectedDosageForm == null,
          onClick = { onDosageFormSelect(null) },
          label = { Text("All Forms") },
        )
        listOf(
          DosageForm.TABLET,
          DosageForm.CAPSULE,
          DosageForm.SYRUP,
          DosageForm.INJECTION,
          DosageForm.SACHET,
          DosageForm.OINTMENT,
          DosageForm.DROPS,
          DosageForm.INHALER,
          DosageForm.LIQUID,
          DosageForm.POWDER,
        ).forEach { form ->
          FilterChip(
            selected = state.selectedDosageForm == form,
            onClick = { onDosageFormSelect(form) },
            label = { Text(form.label + "s") },
            modifier = Modifier.testTag("form_chip_${form.name.lowercase()}"),
          )
        }
      }

      // Result count
      Text(
        text = "Showing ${state.filteredMedicines.size} of ${state.allMedicines.size} medicines (A–Z)",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (state.filteredMedicines.isEmpty()) {
        Card(
          modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Medication,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(40.dp),
            )
            Text("No matching medicines found", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "Try searching by brand, salt composition, rack (e.g. A-1), or dosage form (tabs, syrups, injections).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.weight(1f),
          contentPadding = PaddingValues(bottom = 88.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(state.filteredMedicines, key = { it.id }) { medicine ->
            MedicineCard(
              medicine = medicine,
              isOwner = isOwner,
              onEdit = { onEditClick(medicine) },
              onRestock = { onRestockClick(medicine) },
              onMrpExpiry = { onMrpExpiryClick(medicine) },
              onDelete = { onDeleteClick(medicine) },
              onAddToBill = { onAddToBillClick(medicine) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MedicineCard(
  medicine: MedicineEntity,
  isOwner: Boolean,
  onEdit: () -> Unit,
  onRestock: () -> Unit,
  onMrpExpiry: () -> Unit,
  onDelete: () -> Unit,
  onAddToBill: () -> Unit,
) {
  val stockStatus = medicine.stockStatus()
  val expiryStatus = medicine.expiryStatus()

  val qtyBg =
    when (stockStatus) {
      StockStatus.OUT_OF_STOCK -> MaterialTheme.colorScheme.errorContainer
      StockStatus.LOW_STOCK -> MaterialTheme.colorScheme.tertiaryContainer
      StockStatus.IN_STOCK -> MaterialTheme.colorScheme.primaryContainer
    }
  val qtyFg =
    when (stockStatus) {
      StockStatus.OUT_OF_STOCK -> MaterialTheme.colorScheme.onErrorContainer
      StockStatus.LOW_STOCK -> MaterialTheme.colorScheme.onTertiaryContainer
      StockStatus.IN_STOCK -> MaterialTheme.colorScheme.onPrimaryContainer
    }

  val expBg =
    when (expiryStatus) {
      ExpiryStatus.EXPIRED -> MaterialTheme.colorScheme.errorContainer
      ExpiryStatus.NEAR_EXPIRY -> MaterialTheme.colorScheme.tertiaryContainer
      ExpiryStatus.OK -> MaterialTheme.colorScheme.surfaceVariant
    }
  val expFg =
    when (expiryStatus) {
      ExpiryStatus.EXPIRED -> MaterialTheme.colorScheme.onErrorContainer
      ExpiryStatus.NEAR_EXPIRY -> MaterialTheme.colorScheme.onTertiaryContainer
      ExpiryStatus.OK -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = medicine.brandName,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(6.dp),
            ) {
              Text(
                text = medicine.dosageForm,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
          Text(
            text = medicine.saltComposition,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = formatInr(medicine.mrp),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "MRP / pack",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Metadata pills row: Rack, Batch, Qty, Expiry
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(8.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Icon(
              Icons.Filled.LocationOn,
              contentDescription = "Rack location",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(13.dp),
            )
            Text(
              text = medicine.rackLocation,
              fontFamily = JetBrainsMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = "Batch ${medicine.batchNo}",
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }

        Surface(color = qtyBg, shape = RoundedCornerShape(8.dp)) {
          Text(
            text =
              when (stockStatus) {
                StockStatus.OUT_OF_STOCK -> "Out of Stock (0)"
                StockStatus.LOW_STOCK -> "Low: ${medicine.packQuantity} packs"
                StockStatus.IN_STOCK -> "Qty: ${medicine.packQuantity}"
              },
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = qtyFg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }

        Surface(color = expBg, shape = RoundedCornerShape(8.dp)) {
          Text(
            text =
              when (expiryStatus) {
                ExpiryStatus.EXPIRED -> "EXPIRED ${medicine.expiryMonthYear}"
                ExpiryStatus.NEAR_EXPIRY -> "NEAR EXP ${medicine.expiryMonthYear}"
                ExpiryStatus.OK -> "Exp ${medicine.expiryMonthYear}"
              },
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = expFg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      // Action row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = onAddToBill,
          enabled = medicine.packQuantity > 0,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Add to Bill", style = MaterialTheme.typography.labelMedium)
        }

        if (isOwner) {
          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(onClick = onMrpExpiry, modifier = Modifier.minimumInteractiveComponentSize()) {
              Text("MRP/Exp", style = MaterialTheme.typography.labelMedium)
            }
            TextButton(onClick = onRestock, modifier = Modifier.minimumInteractiveComponentSize()) {
              Text("+Stock", style = MaterialTheme.typography.labelMedium)
            }
            IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(
                Icons.Filled.Edit,
                contentDescription = "Edit ${medicine.brandName}",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }
            IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(
                Icons.Filled.DeleteOutline,
                contentDescription = "Delete ${medicine.brandName}",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }
}
