package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private const val FULL_CATALOG_THRESHOLD = 500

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
  var filtersExpanded by rememberSaveable { mutableStateOf(false) }
  var showMoreMenu by remember { mutableStateOf(false) }

  val hasActiveFilters =
    state.activeFilter != InventoryFilter.ALL ||
      state.selectedLetter != null ||
      state.selectedDosageForm != null ||
      state.selectedCategory != null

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
        if (lastVisible >= pagedMedicines.size - 3 && visibleLimit < state.filteredMedicines.size) {
          visibleLimit = (visibleLimit + INVENTORY_PAGE_SIZE).coerceAtMost(state.filteredMedicines.size)
        }
      }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    // ONLY compact search + action bar pinned at top so LazyColumn spans almost entire screen
    Surface(
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = state.searchQuery,
          onValueChange = onSearchChange,
          placeholder = {
            Text(
              "Search name, salt, rack, form...",
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
            )
          },
          leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = "Search", modifier = Modifier.size(18.dp))
          },
          trailingIcon = {
            if (state.searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Clear, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
              }
            }
          },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyMedium,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("inventory_search_input"),
        )

        FilledTonalIconButton(
          onClick = { filtersExpanded = !filtersExpanded },
          colors =
            IconButtonDefaults.filledTonalIconButtonColors(
              containerColor =
                if (filtersExpanded || hasActiveFilters) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
              contentColor =
                if (filtersExpanded || hasActiveFilters) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
            ),
          modifier = Modifier.size(48.dp).testTag("inventory_filter_icon_btn"),
        ) {
          Icon(
            Icons.Filled.FilterList,
            contentDescription = if (filtersExpanded) "Hide Filters" else "Show Filters",
            modifier = Modifier.size(20.dp),
          )
        }

        if (isOwner) {
          OutlinedButton(
            onClick = onAddNewClick,
            modifier = Modifier.height(48.dp).minimumInteractiveComponentSize().testTag("top_add_medicine_btn"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
          ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Medicine", modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("Add", style = MaterialTheme.typography.labelMedium)
          }
        }

        Box {
          IconButton(
            onClick = { showMoreMenu = true },
            modifier = Modifier.size(48.dp).testTag("inventory_more_menu_btn"),
          ) {
            Icon(Icons.Filled.MoreVert, contentDescription = "More Inventory Actions")
          }
          DropdownMenu(
            expanded = showMoreMenu,
            onDismissRequest = { showMoreMenu = false },
          ) {
            if (isOwner) {
              DropdownMenuItem(
                text = { Text("Import CSV") },
                leadingIcon = { Icon(Icons.Filled.UploadFile, contentDescription = null) },
                onClick = {
                  showMoreMenu = false
                  onImportCsvClick()
                },
                modifier = Modifier.testTag("import_csv_button"),
              )
            }
            DropdownMenuItem(
              text = { Text("Export Backup (CSV)") },
              leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
              onClick = {
                showMoreMenu = false
                onExportCsvClick()
              },
              modifier = Modifier.testTag("export_csv_button"),
            )
            if (isOwner && state.totalMedicinesCount < FULL_CATALOG_THRESHOLD) {
              DropdownMenuItem(
                text = {
                  Text(
                    if (state.isLoadingCatalogToCloud) "Syncing 500+ Medicines..."
                    else "Load 500+ Patent Medicines",
                  )
                },
                leadingIcon = { Icon(Icons.Filled.CloudUpload, contentDescription = null) },
                enabled = !state.isLoadingCatalogToCloud,
                onClick = {
                  showMoreMenu = false
                  onLoadStarterCatalogToCloud()
                },
                modifier = Modifier.testTag("load_500_catalog_btn"),
              )
            }
          }
        }
      }
    }

    if (state.isLoadingCatalogToCloud) {
      LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp))
    }

    // Single full-height vertical LazyColumn: filter bars + medicine cards scroll smoothly together
    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Compact filter toggle bar + active scope summary (scrolls seamlessly with list)
      item(key = "inventory_filter_header", contentType = "filter_header") {
        val activeScope =
          remember(
            state.activeFilter,
            state.selectedLetter,
            state.selectedCategory,
            state.selectedDosageForm,
          ) {
            buildList {
              if (state.activeFilter != InventoryFilter.ALL) add(state.activeFilter.label)
              if (state.selectedLetter != null) add("Letter '${state.selectedLetter}'")
              if (state.selectedCategory != null) add(state.selectedCategory)
              if (state.selectedDosageForm != null) add(state.selectedDosageForm.label)
            }.joinToString(" • ")
          }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text =
                if (activeScope.isBlank()) {
                  "Showing ${pagedMedicines.size} of ${state.filteredMedicines.size} (${state.totalMedicinesCount} A–Z)"
                } else {
                  "Showing ${pagedMedicines.size} of ${state.filteredMedicines.size} • $activeScope"
                },
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              if (hasActiveFilters) {
                TextButton(
                  onClick = {
                    onFilterChange(InventoryFilter.ALL)
                    onLetterSelect(null)
                    onCategorySelect(null)
                    onDosageFormSelect(null)
                  },
                  contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                  modifier = Modifier.height(32.dp),
                ) {
                  Text("Reset", style = MaterialTheme.typography.labelSmall)
                }
              }

              FilterChip(
                selected = filtersExpanded || hasActiveFilters,
                onClick = { filtersExpanded = !filtersExpanded },
                label = {
                  Text(
                    if (filtersExpanded) "Hide Filters" else "Filters",
                    style = MaterialTheme.typography.labelSmall,
                  )
                },
                trailingIcon = {
                  Icon(
                    imageVector = if (filtersExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                modifier = Modifier.height(32.dp).testTag("inventory_filter_toggle"),
              )
            }
          }

          AnimatedVisibility(visible = filtersExpanded) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              // 1. Slim A–Z Filter Bar (32dp)
              LazyRow(
                modifier = Modifier.fillMaxWidth().height(32.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                item(key = "az_all") {
                  FilterChip(
                    selected = state.selectedLetter == null,
                    onClick = { onLetterSelect(null) },
                    label = { Text("A–Z", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(32.dp).testTag("letter_chip_all"),
                  )
                }
                items(('A'..'Z').toList(), key = { "az_$it" }) { ch ->
                  FilterChip(
                    selected = state.selectedLetter == ch,
                    onClick = { onLetterSelect(ch) },
                    label = { Text(ch.toString(), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(32.dp).testTag("letter_chip_${ch.lowercaseChar()}"),
                  )
                }
              }

              // 2. Slim Stock Status & Category Filter Bar (32dp)
              LazyRow(
                modifier = Modifier.fillMaxWidth().height(32.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                items(InventoryFilter.entries, key = { it.name }) { filter ->
                  FilterChip(
                    selected = state.activeFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(32.dp).testTag("inv_filter_${filter.name.lowercase()}"),
                  )
                }
                items(state.availableCategories, key = { "cat_$it" }) { category ->
                  FilterChip(
                    selected = state.selectedCategory.equals(category, ignoreCase = true),
                    onClick = { onCategorySelect(category) },
                    label = { Text(category, style = MaterialTheme.typography.labelSmall) },
                    modifier =
                      Modifier.height(32.dp)
                        .testTag("cat_chip_${category.lowercase().replace(" ", "_")}"),
                  )
                }
              }

              // 3. Slim Dosage Form Filter Bar (32dp)
              LazyRow(
                modifier = Modifier.fillMaxWidth().height(32.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                item(key = "form_all") {
                  FilterChip(
                    selected = state.selectedDosageForm == null,
                    onClick = { onDosageFormSelect(null) },
                    label = { Text("All Forms", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(32.dp),
                  )
                }
                items(DosageForm.entries, key = { it.name }) { form ->
                  FilterChip(
                    selected = state.selectedDosageForm == form,
                    onClick = { onDosageFormSelect(form) },
                    label = { Text(form.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(32.dp).testTag("form_chip_${form.name.lowercase()}"),
                  )
                }
              }
            }
          }
        }
      }

      if (state.filteredMedicines.isEmpty()) {
        item(key = "inventory_empty", contentType = "empty_state") {
          Card(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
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
                text = "Try searching by brand, salt composition, rack (e.g. A-1), or dosage form.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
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
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(
          modifier = Modifier.weight(1f).padding(end = 10.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = medicine.brandName,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.align(Alignment.CenterVertically),
            )
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(6.dp),
              modifier = Modifier.align(Alignment.CenterVertically),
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

        Column(
          horizontalAlignment = Alignment.End,
          modifier = Modifier.widthIn(min = 84.dp),
          verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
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

      // Metadata pills: Rack, Batch, Qty, Expiry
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
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Add to Bill", style = MaterialTheme.typography.labelMedium)
        }

        if (isOwner) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(
              onClick = { onMrpExpiryClick(medicine) },
              contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Text("MRP/Exp", style = MaterialTheme.typography.labelMedium)
            }
            TextButton(
              onClick = { onRestockClick(medicine) },
              contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Text("+Stock", style = MaterialTheme.typography.labelMedium)
            }
            IconButton(
              onClick = { onEditClick(medicine) },
              modifier = Modifier.size(40.dp).minimumInteractiveComponentSize(),
            ) {
              Icon(
                Icons.Filled.Edit,
                contentDescription = "Edit ${medicine.brandName}",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
              )
            }
            IconButton(
              onClick = { onDeleteClick(medicine) },
              modifier = Modifier.size(40.dp).minimumInteractiveComponentSize(),
            ) {
              Icon(
                Icons.Filled.DeleteOutline,
                contentDescription = "Delete ${medicine.brandName}",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }
      }
    }
  }
}
