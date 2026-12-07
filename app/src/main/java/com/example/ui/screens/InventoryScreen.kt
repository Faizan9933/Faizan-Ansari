package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.MedicineEntity
import com.example.data.model.DosageForm
import com.example.data.model.ExpiryStatus
import com.example.data.model.IndexedMedicine
import com.example.data.model.StockStatus
import com.example.data.model.UserRole
import com.example.ui.InventoryFilter
import com.example.ui.InventoryState
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.flow.distinctUntilChanged

private const val INVENTORY_PAGE_SIZE = 30

@Composable
fun InventoryScreen(
  state: InventoryState,
  activeRole: UserRole,
  onSearchChange: (String) -> Unit,
  onFilterChange: (InventoryFilter) -> Unit,
  onDosageFormSelect: (DosageForm?) -> Unit,
  onLetterSelect: (Char?) -> Unit,
  onCategorySelect: (String?) -> Unit,
  onLoadStarterCatalogToCloud: () -> Unit,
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
  val listState = rememberLazyListState()
  var visibleLimit by remember(state.filterSignature) { mutableIntStateOf(INVENTORY_PAGE_SIZE) }

  val pagedMedicines =
    remember(state.filteredMedicines, visibleLimit) {
      state.filteredMedicines.take(visibleLimit)
    }

  LaunchedEffect(state.filterSignature) {
    if (listState.firstVisibleItemIndex > 0) {
      listState.scrollToItem(0)
    }
  }

  LaunchedEffect(listState, pagedMedicines.size, state.filteredMedicines.size) {
    if (pagedMedicines.size >= state.filteredMedicines.size) return@LaunchedEffect
    snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
      .distinctUntilChanged()
      .collect { lastVisible ->
        if (lastVisible >= pagedMedicines.lastIndex - 4 && visibleLimit < state.filteredMedicines.size) {
          visibleLimit = (visibleLimit + INVENTORY_PAGE_SIZE).coerceAtMost(state.filteredMedicines.size)
        }
      }
  }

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

      // Search Bar + Quick Add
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

      // One-tap Starter Catalog Cloud Loader (Owner)
      if (isOwner) {
        FilledTonalButton(
          onClick = onLoadStarterCatalogToCloud,
          enabled = !state.isLoadingCatalogToCloud,
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("load_500_catalog_btn"),
          shape = RoundedCornerShape(12.dp),
        ) {
          if (state.isLoadingCatalogToCloud) {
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

      // A–Z Alphabetical Filter Bar
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilterChip(
          selected = state.selectedLetter == null,
          onClick = { onLetterSelect(null) },
          label = { Text("A–Z") },
          modifier = Modifier.testTag("letter_chip_all"),
        )
        ('A'..'Z').forEach { ch ->
          FilterChip(
            selected = state.selectedLetter == ch,
            onClick = { onLetterSelect(ch) },
            label = { Text(ch.toString()) },
            modifier = Modifier.testTag("letter_chip_${ch.lowercaseChar()}"),
          )
        }
      }

      // Status & Category Filter Tabs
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
        state.availableCategories.forEach { category ->
          FilterChip(
            selected = state.selectedCategory.equals(category, ignoreCase = true),
            onClick = { onCategorySelect(category) },
            label = { Text(category) },
            modifier = Modifier.testTag("cat_chip_${category.lowercase().replace(" ", "_")}"),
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
        DosageForm.entries.forEach { form ->
          FilterChip(
            selected = state.selectedDosageForm == form,
            onClick = { onDosageFormSelect(form) },
            label = { Text(form.label) },
            modifier = Modifier.testTag("form_chip_${form.name.lowercase()}"),
          )
        }
      }

      // Result count
      val activeScope =
        remember(state.selectedLetter, state.selectedCategory, state.selectedDosageForm) {
          buildList {
            if (state.selectedLetter != null) add("Letter '${state.selectedLetter}'")
            if (state.selectedCategory != null) add(state.selectedCategory)
            if (state.selectedDosageForm != null) add(state.selectedDosageForm.label)
          }.joinToString(" • ")
        }
      Text(
        text =
          if (activeScope.isBlank()) {
            "Showing ${pagedMedicines.size} of ${state.filteredMedicines.size} (${state.totalMedicinesCount} total A–Z)"
          } else {
            "Showing ${pagedMedicines.size} of ${state.filteredMedicines.size} (${state.totalMedicinesCount} total) • $activeScope"
          },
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
          state = listState,
          modifier = Modifier.weight(1f),
          contentPadding = PaddingValues(bottom = 88.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(
            items = pagedMedicines,
            key = { it.entity.id },
            contentType = { "medicine_card" },
          ) { indexed ->
            MedicineCard(
              item = indexed,
              isOwner = isOwner,
              onEditClick = onEditClick,
              onRestockClick = onRestockClick,
              onMrpExpiryClick = onMrpExpiryClick,
              onDeleteClick = onDeleteClick,
              onAddToBillClick = onAddToBillClick,
            )
          }

          if (pagedMedicines.size < state.filteredMedicines.size) {
            item(key = "inventory_load_more", contentType = "load_more_footer") {
              Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "Loaded ${pagedMedicines.size} of ${state.filteredMedicines.size} matching medicines",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                  onClick = {
                    visibleLimit = (visibleLimit + INVENTORY_PAGE_SIZE).coerceAtMost(state.filteredMedicines.size)
                  },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("inventory_load_more_btn"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Text("Load 30 More")
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicineCard(
  item: IndexedMedicine,
  isOwner: Boolean,
  onEditClick: (MedicineEntity) -> Unit,
  onRestockClick: (MedicineEntity) -> Unit,
  onMrpExpiryClick: (MedicineEntity) -> Unit,
  onDeleteClick: (MedicineEntity) -> Unit,
  onAddToBillClick: (MedicineEntity) -> Unit,
) {
  val medicine = item.entity
  val stockStatus = item.stockStatus
  val expiryStatus = item.expiryStatus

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
          if (item.mfrAndCat.isNotEmpty()) {
            Text(
              text = item.mfrAndCat,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = item.mrpFormatted,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "MRP • GST ${medicine.gstPercent}%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (isOwner && item.ptrFormatted.isNotEmpty()) {
            Text(
              text = "PTR ${item.ptrFormatted}",
              fontFamily = JetBrainsMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Lightweight FlowRow metadata pills (no nested ScrollState per card)
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
          onClick = { onAddToBillClick(medicine) },
          enabled = medicine.packQuantity > 0,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Add to Bill", style = MaterialTheme.typography.labelMedium)
        }

        if (isOwner) {
          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(
              onClick = { onMrpExpiryClick(medicine) },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Text("MRP/Exp", style = MaterialTheme.typography.labelMedium)
            }
            TextButton(
              onClick = { onRestockClick(medicine) },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Text("+Stock", style = MaterialTheme.typography.labelMedium)
            }
            IconButton(
              onClick = { onEditClick(medicine) },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(
                Icons.Filled.Edit,
                contentDescription = "Edit ${medicine.brandName}",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }
            IconButton(
              onClick = { onDeleteClick(medicine) },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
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
