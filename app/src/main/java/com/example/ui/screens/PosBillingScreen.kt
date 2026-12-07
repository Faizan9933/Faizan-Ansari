package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.MedicineEntity
import com.example.data.local.SaleInvoiceEntity
import com.example.data.model.CartItem
import com.example.data.model.DosageForm
import com.example.data.model.IndexedMedicine
import com.example.data.model.formatInr
import com.example.data.model.formatShortDate
import com.example.ui.PosState
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.flow.distinctUntilChanged

private const val POS_PAGE_SIZE = 30

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosBillingScreen(
  state: PosState,
  onSearchChange: (String) -> Unit,
  onDosageFormSelect: (DosageForm?) -> Unit,
  onCustomerNameChange: (String) -> Unit,
  onCustomerMobileChange: (String) -> Unit,
  onDiscountChange: (String) -> Unit,
  onAddToCart: (MedicineEntity) -> Unit,
  onUpdateCartQuantity: (MedicineEntity, Int) -> Unit,
  onClearCart: () -> Unit,
  onGenerateBill: () -> Unit,
  onOpenInvoice: (SaleInvoiceEntity) -> Unit,
  onPrintInvoice: (SaleInvoiceEntity) -> Unit,
  onCopyWhatsApp: (SaleInvoiceEntity) -> Unit,
) {
  var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }
  val cartTotalQty = remember(state.cartItems) { state.cartItems.sumOf { it.quantity } }

  Column(modifier = Modifier.fillMaxSize()) {
    PrimaryTabRow(selectedTabIndex = selectedSubTab) {
      Tab(
        selected = selectedSubTab == 0,
        onClick = { selectedSubTab = 0 },
        modifier = Modifier.height(44.dp).testTag("pos_tab_new_bill"),
        content = {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Filled.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("New Bill ($cartTotalQty)", style = MaterialTheme.typography.labelLarge)
          }
        },
      )
      Tab(
        selected = selectedSubTab == 1,
        onClick = { selectedSubTab = 1 },
        modifier = Modifier.height(44.dp).testTag("pos_tab_history"),
        content = {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Sales (${state.invoices.size})", style = MaterialTheme.typography.labelLarge)
          }
        },
      )
    }

    if (selectedSubTab == 0) {
      NewBillContent(
        state = state,
        cartTotalQty = cartTotalQty,
        onSearchChange = onSearchChange,
        onDosageFormSelect = onDosageFormSelect,
        onCustomerNameChange = onCustomerNameChange,
        onCustomerMobileChange = onCustomerMobileChange,
        onDiscountChange = onDiscountChange,
        onAddToCart = onAddToCart,
        onUpdateCartQuantity = onUpdateCartQuantity,
        onClearCart = onClearCart,
        onGenerateBill = onGenerateBill,
      )
    } else {
      SalesHistoryContent(
        invoices = state.invoices,
        onOpenInvoice = onOpenInvoice,
        onPrintInvoice = onPrintInvoice,
        onCopyWhatsApp = onCopyWhatsApp,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewBillContent(
  state: PosState,
  cartTotalQty: Int,
  onSearchChange: (String) -> Unit,
  onDosageFormSelect: (DosageForm?) -> Unit,
  onCustomerNameChange: (String) -> Unit,
  onCustomerMobileChange: (String) -> Unit,
  onDiscountChange: (String) -> Unit,
  onAddToCart: (MedicineEntity) -> Unit,
  onUpdateCartQuantity: (MedicineEntity, Int) -> Unit,
  onClearCart: () -> Unit,
  onGenerateBill: () -> Unit,
) {
  val cartMap =
    remember(state.cartItems) {
      state.cartItems.associate { it.medicine.id to it.quantity }
    }
  var visibleLimit by remember(state.filterSignature) { mutableIntStateOf(POS_PAGE_SIZE) }
  val pagedResults =
    remember(state.searchResults, visibleLimit) {
      state.searchResults.take(visibleLimit)
    }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isWide = maxWidth >= 760.dp
    if (isWide) {
      val pickerListState = rememberLazyListState()
      LaunchedEffect(state.filterSignature) {
        if (pickerListState.firstVisibleItemIndex > 0) {
          pickerListState.scrollToItem(0)
        }
      }
      LaunchedEffect(pickerListState, pagedResults.size, state.searchResults.size) {
        if (pagedResults.size >= state.searchResults.size) return@LaunchedEffect
        snapshotFlow { pickerListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
          .distinctUntilChanged()
          .collect { lastVisible ->
            if (lastVisible >= pagedResults.size - 3 && visibleLimit < state.searchResults.size) {
              visibleLimit = (visibleLimit + POS_PAGE_SIZE).coerceAtMost(state.searchResults.size)
            }
          }
      }

      Row(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Left: Pinned Search + full-height scrolling picker list
        Column(
          modifier = Modifier.weight(1.15f).fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search medicine, salt, rack, tab, syrup...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search POS") },
            trailingIcon = {
              if (state.searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }) {
                  Icon(Icons.Filled.Clear, contentDescription = "Clear")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("pos_search_input"),
          )

          LazyColumn(
            state = pickerListState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            item(key = "pos_wide_filters", contentType = "pos_filters") {
              PosDosageFilterBar(
                selectedForm = state.selectedDosageForm,
                showingCount = pagedResults.size,
                matchingCount = state.searchResults.size,
                onDosageFormSelect = onDosageFormSelect,
              )
            }
            items(
              items = pagedResults,
              key = { it.entity.id },
              contentType = { "pos_medicine_row" },
            ) { indexed ->
              PosMedicinePickerRow(
                item = indexed,
                inCartQty = cartMap[indexed.entity.id] ?: 0,
                onAddToCart = onAddToCart,
                onUpdateCartQuantity = onUpdateCartQuantity,
              )
            }
            if (pagedResults.size < state.searchResults.size) {
              item(key = "pos_wide_load_more", contentType = "load_more_footer") {
                PosLoadMoreFooter(
                  shown = pagedResults.size,
                  total = state.searchResults.size,
                  onLoadMore = {
                    visibleLimit = (visibleLimit + POS_PAGE_SIZE).coerceAtMost(state.searchResults.size)
                  },
                )
              }
            }
          }
        }

        // Right: Customer & Cart Summary
        LazyColumn(
          modifier = Modifier.weight(0.85f),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item(key = "pos_wide_customer") {
            CustomerInfoCard(
              customerName = state.customerName,
              customerMobile = state.customerMobile,
              onCustomerNameChange = onCustomerNameChange,
              onCustomerMobileChange = onCustomerMobileChange,
            )
          }
          item(key = "pos_wide_cart") {
            CartSummaryCard(
              state = state,
              onUpdateCartQuantity = onUpdateCartQuantity,
              onDiscountChange = onDiscountChange,
              onClearCart = onClearCart,
              onGenerateBill = onGenerateBill,
            )
          }
        }
      }
    } else {
      // Compact phone layout: pinned search bar ONLY at top, full-height LazyColumn (~80% height),
      // docked non-overlapping Cart Checkout bar at bottom, and modal sheet for editing Cart/Customer/Discount.
      val compactListState = rememberLazyListState()
      var showFilters by rememberSaveable { mutableStateOf(false) }
      var showCartSheet by rememberSaveable { mutableStateOf(false) }

      LaunchedEffect(state.filterSignature) {
        if (compactListState.firstVisibleItemIndex > 0) {
          compactListState.scrollToItem(0)
        }
      }
      LaunchedEffect(compactListState, pagedResults.size, state.searchResults.size) {
        if (pagedResults.size >= state.searchResults.size) return@LaunchedEffect
        snapshotFlow { compactListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
          .distinctUntilChanged()
          .collect { lastVisible ->
            if (lastVisible >= pagedResults.size - 3 && visibleLimit < state.searchResults.size) {
              visibleLimit = (visibleLimit + POS_PAGE_SIZE).coerceAtMost(state.searchResults.size)
            }
          }
      }

      Column(modifier = Modifier.fillMaxSize()) {
        // Pinned compact search + Filter toggle + Customer/Cart button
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
                  "Search medicine, salt, rack, tab, syrup...",
                  style = MaterialTheme.typography.bodySmall,
                  maxLines = 1,
                )
              },
              leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = "Search POS", modifier = Modifier.size(18.dp))
              },
              trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                  IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Clear, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                  }
                }
              },
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyMedium,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).testTag("pos_search_input"),
            )

            FilledTonalIconButton(
              onClick = { showFilters = !showFilters },
              colors =
                IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor =
                    if (showFilters || state.selectedDosageForm != null) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                  contentColor =
                    if (showFilters || state.selectedDosageForm != null) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                ),
              modifier = Modifier.size(48.dp).testTag("pos_filter_toggle_btn"),
            ) {
              Icon(
                Icons.Filled.FilterList,
                contentDescription = if (showFilters) "Hide Form Filters" else "Show Form Filters",
                modifier = Modifier.size(20.dp),
              )
            }

            OutlinedButton(
              onClick = { showCartSheet = true },
              modifier = Modifier.height(48.dp).minimumInteractiveComponentSize().testTag("pos_open_cart_btn"),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
              Icon(Icons.Filled.ShoppingCart, contentDescription = "Bill Cart & Customer", modifier = Modifier.size(18.dp))
              if (cartTotalQty > 0) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(cartTotalQty.toString(), style = MaterialTheme.typography.labelLarge)
              }
            }
          }
        }

        // Full-height scrolling Medicine Picker (filters scroll smoothly at top of LazyColumn)
        LazyColumn(
          state = compactListState,
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item(key = "pos_compact_filters", contentType = "pos_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val formSuffix = state.selectedDosageForm?.let { " • ${it.label}" }.orEmpty()
                Text(
                  text = "Showing ${pagedResults.size} of ${state.searchResults.size} medicines$formSuffix",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.weight(1f),
                )
                FilterChip(
                  selected = showFilters || state.selectedDosageForm != null,
                  onClick = { showFilters = !showFilters },
                  label = {
                    Text(
                      if (showFilters) "Hide Forms" else "Forms",
                      style = MaterialTheme.typography.labelSmall,
                    )
                  },
                  trailingIcon = {
                    Icon(
                      imageVector = if (showFilters) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  modifier = Modifier.height(32.dp),
                )
              }

              AnimatedVisibility(visible = showFilters) {
                PosDosageChipRow(
                  selectedForm = state.selectedDosageForm,
                  onDosageFormSelect = onDosageFormSelect,
                )
              }
            }
          }

          items(
            items = pagedResults,
            key = { "pos_${it.entity.id}" },
            contentType = { "pos_medicine_row" },
          ) { indexed ->
            PosMedicinePickerRow(
              item = indexed,
              inCartQty = cartMap[indexed.entity.id] ?: 0,
              onAddToCart = onAddToCart,
              onUpdateCartQuantity = onUpdateCartQuantity,
            )
          }

          if (pagedResults.size < state.searchResults.size) {
            item(key = "pos_compact_load_more", contentType = "load_more_footer") {
              PosLoadMoreFooter(
                shown = pagedResults.size,
                total = state.searchResults.size,
                onLoadMore = {
                  visibleLimit = (visibleLimit + POS_PAGE_SIZE).coerceAtMost(state.searchResults.size)
                },
              )
            }
          }
        }

        // Docked bottom checkout bar (sits below LazyColumn so it never overlaps cards)
        if (state.cartItems.isNotEmpty()) {
          Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text = "$cartTotalQty item(s) • ${formatInr(state.grandTotal)}",
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                val customerSummary =
                  state.customerName.trim().ifBlank { "Walk-in Customer" } +
                    if (state.discountPercent > 0.0) " • -${state.discountPercent}%" else ""
                Text(
                  text = "$customerSummary • Tap Cart to edit",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )
              }

              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedButton(
                  onClick = { showCartSheet = true },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                  shape = RoundedCornerShape(10.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                  Text("Cart", style = MaterialTheme.typography.labelMedium)
                }

                Button(
                  onClick = onGenerateBill,
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("generate_bill_button"),
                  shape = RoundedCornerShape(10.dp),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                  Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Bill Now", style = MaterialTheme.typography.labelLarge)
                }
              }
            }
          }
        }
      }

      if (showCartSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
          onDismissRequest = { showCartSheet = false },
          sheetState = sheetState,
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CustomerInfoCard(
              customerName = state.customerName,
              customerMobile = state.customerMobile,
              onCustomerNameChange = onCustomerNameChange,
              onCustomerMobileChange = onCustomerMobileChange,
            )
            CartSummaryCard(
              state = state,
              onUpdateCartQuantity = onUpdateCartQuantity,
              onDiscountChange = onDiscountChange,
              onClearCart = onClearCart,
              onGenerateBill = {
                showCartSheet = false
                onGenerateBill()
              },
              generateButtonTag = "sheet_generate_bill_button",
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PosDosageFilterBar(
  selectedForm: DosageForm?,
  showingCount: Int,
  matchingCount: Int,
  onDosageFormSelect: (DosageForm?) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    PosDosageChipRow(selectedForm = selectedForm, onDosageFormSelect = onDosageFormSelect)
    Text(
      text = "Showing $showingCount of $matchingCount medicines",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun PosDosageChipRow(
  selectedForm: DosageForm?,
  onDosageFormSelect: (DosageForm?) -> Unit,
) {
  val quickForms =
    remember {
      listOf(
        DosageForm.TABLET,
        DosageForm.CAPSULE,
        DosageForm.SYRUP,
        DosageForm.INJECTION,
        DosageForm.CREAM,
        DosageForm.DROPS,
        DosageForm.SACHET,
      )
    }

  LazyRow(
    modifier = Modifier.fillMaxWidth().height(32.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    item(key = "pos_form_all") {
      FilterChip(
        selected = selectedForm == null,
        onClick = { onDosageFormSelect(null) },
        label = { Text("All Forms", style = MaterialTheme.typography.labelSmall) },
        modifier = Modifier.height(32.dp),
      )
    }
    items(quickForms, key = { "pos_form_${it.name}" }) { form ->
      FilterChip(
        selected = selectedForm == form,
        onClick = { onDosageFormSelect(form) },
        label = { Text(form.label, style = MaterialTheme.typography.labelSmall) },
        modifier = Modifier.height(32.dp),
      )
    }
  }
}

@Composable
private fun PosLoadMoreFooter(
  shown: Int,
  total: Int,
  onLoadMore: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = "Loaded $shown of $total matching medicines",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedButton(
      onClick = onLoadMore,
      modifier = Modifier.minimumInteractiveComponentSize().testTag("pos_load_more_btn"),
      shape = RoundedCornerShape(12.dp),
    ) {
      Text("Load 30 More")
    }
  }
}

@Composable
private fun CustomerInfoCard(
  customerName: String,
  customerMobile: String,
  onCustomerNameChange: (String) -> Unit,
  onCustomerMobileChange: (String) -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("Customer Details", style = MaterialTheme.typography.titleSmall)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = customerName,
          onValueChange = onCustomerNameChange,
          label = { Text("Customer Name") },
          placeholder = { Text("Walk-in Customer") },
          leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("pos_customer_name"),
        )
        OutlinedTextField(
          value = customerMobile,
          onValueChange = onCustomerMobileChange,
          label = { Text("Mobile") },
          placeholder = { Text("98XXXXXXXX") },
          leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("pos_customer_mobile"),
        )
      }
    }
  }
}

@Composable
private fun CartSummaryCard(
  state: PosState,
  onUpdateCartQuantity: (MedicineEntity, Int) -> Unit,
  onDiscountChange: (String) -> Unit,
  onClearCart: () -> Unit,
  onGenerateBill: () -> Unit,
  generateButtonTag: String = "generate_bill_button",
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Current Bill Cart (${state.cartItems.size} items)",
          style = MaterialTheme.typography.titleMedium,
        )
        if (state.cartItems.isNotEmpty()) {
          TextButton(onClick = onClearCart) { Text("Clear") }
        }
      }

      if (state.cartItems.isEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Search and tap + Add on medicines to build the bill.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
          )
        }
      } else {
        state.cartItems.forEach { item ->
          CartItemRow(
            item = item,
            onUpdateCartQuantity = onUpdateCartQuantity,
          )
        }

        HorizontalDivider()

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = state.discountPercentText,
            onValueChange = onDiscountChange,
            label = { Text("Discount %") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.width(120.dp).testTag("pos_discount_input"),
          )

          Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
              text = "Subtotal: ${formatInr(state.subtotal)}",
              fontFamily = JetBrainsMonoFamily,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.discountAmount > 0.0) {
              Text(
                text = "Discount: -${formatInr(state.discountAmount)}",
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
              )
            }
            Text(
              text = "Total: ${formatInr(state.grandTotal)}",
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Button(
          onClick = onGenerateBill,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag(generateButtonTag),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(vertical = 14.dp),
        ) {
          Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Generate Bill & Deduct Stock", style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

@Composable
private fun CartItemRow(
  item: CartItem,
  onUpdateCartQuantity: (MedicineEntity, Int) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
      Text(item.medicine.brandName, style = MaterialTheme.typography.titleSmall)
      Text(
        text = "${item.medicine.rackLocation} • ${formatInr(item.medicine.mrp)} each",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        onClick = { onUpdateCartQuantity(item.medicine, item.quantity - 1) },
        modifier = Modifier.size(36.dp),
      ) {
        Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(16.dp))
      }
      Text(
        text = item.quantity.toString(),
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 6.dp),
      )
      IconButton(
        onClick = { onUpdateCartQuantity(item.medicine, item.quantity + 1) },
        enabled = item.quantity < item.medicine.packQuantity,
        modifier = Modifier.size(36.dp),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "Increase quantity", modifier = Modifier.size(16.dp))
      }
    }

    Text(
      text = formatInr(item.lineTotal),
      fontFamily = JetBrainsMonoFamily,
      fontWeight = FontWeight.SemiBold,
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.padding(start = 4.dp),
    )

    IconButton(
      onClick = { onUpdateCartQuantity(item.medicine, 0) },
      modifier = Modifier.size(36.dp),
    ) {
      Icon(
        Icons.Filled.DeleteOutline,
        contentDescription = "Remove item",
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PosMedicinePickerRow(
  item: IndexedMedicine,
  inCartQty: Int,
  onAddToCart: (MedicineEntity) -> Unit,
  onUpdateCartQuantity: (MedicineEntity, Int) -> Unit,
) {
  val medicine = item.entity
  val outOfStock = medicine.packQuantity <= 0
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(
        modifier = Modifier.weight(1f).padding(end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = medicine.brandName,
            style = MaterialTheme.typography.titleSmall,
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
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            )
          }
        }
        Text(
          text = medicine.saltComposition,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
        )
        Text(
          text = "${medicine.rackLocation} • Batch ${medicine.batchNo} • Exp ${medicine.expiryMonthYear} • Stock: ${medicine.packQuantity}",
          fontFamily = JetBrainsMonoFamily,
          style = MaterialTheme.typography.labelSmall,
          color = if (outOfStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "${item.mrpFormatted} • GST ${medicine.gstPercent}%",
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (inCartQty > 0) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          OutlinedButton(
            onClick = { onUpdateCartQuantity(medicine, inCartQty - 1) },
            modifier = Modifier.minimumInteractiveComponentSize(),
            contentPadding = PaddingValues(horizontal = 10.dp),
          ) {
            Text("-")
          }
          Text(
            text = inCartQty.toString(),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp),
          )
          Button(
            onClick = { onUpdateCartQuantity(medicine, inCartQty + 1) },
            enabled = inCartQty < medicine.packQuantity,
            modifier = Modifier.minimumInteractiveComponentSize(),
            contentPadding = PaddingValues(horizontal = 10.dp),
          ) {
            Text("+")
          }
        }
      } else {
        Button(
          onClick = { onAddToCart(medicine) },
          enabled = !outOfStock,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("pos_add_${medicine.id}"),
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
          Text(if (outOfStock) "Out" else "+ Add")
        }
      }
    }
  }
}

@Composable
private fun SalesHistoryContent(
  invoices: List<SaleInvoiceEntity>,
  onOpenInvoice: (SaleInvoiceEntity) -> Unit,
  onPrintInvoice: (SaleInvoiceEntity) -> Unit,
  onCopyWhatsApp: (SaleInvoiceEntity) -> Unit,
) {
  if (invoices.isEmpty()) {
    Column(
      modifier = Modifier.fillMaxSize().padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        Icons.Filled.ReceiptLong,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(44.dp),
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text("No bills generated yet", style = MaterialTheme.typography.titleMedium)
      Text(
        text = "Generated invoices will appear here for reprint and WhatsApp sharing.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  } else {
    val historyListState = rememberLazyListState()
    var visibleBillsLimit by remember(invoices.size) { mutableIntStateOf(POS_PAGE_SIZE) }
    val pagedInvoices =
      remember(invoices, visibleBillsLimit) {
        invoices.take(visibleBillsLimit)
      }

    LaunchedEffect(historyListState, pagedInvoices.size, invoices.size) {
      if (pagedInvoices.size >= invoices.size) return@LaunchedEffect
      snapshotFlow { historyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
        .distinctUntilChanged()
        .collect { lastVisible ->
          if (lastVisible >= pagedInvoices.lastIndex - 4 && visibleBillsLimit < invoices.size) {
            visibleBillsLimit = (visibleBillsLimit + POS_PAGE_SIZE).coerceAtMost(invoices.size)
          }
        }
    }

    LazyColumn(
      state = historyListState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(
        items = pagedInvoices,
        key = { it.id },
        contentType = { "invoice_card" },
      ) { invoice ->
        val formattedDate = remember(invoice.createdAt) { formatShortDate(invoice.createdAt) }
        val formattedTotal = remember(invoice.grandTotal) { formatInr(invoice.grandTotal) }
        Card(
          onClick = { onOpenInvoice(invoice) },
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(invoice.customerName, style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "${invoice.invoiceNumber} • $formattedDate",
                  fontFamily = JetBrainsMonoFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = formattedTotal,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = "By ${invoice.createdByRole}",
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { onCopyWhatsApp(invoice) }) {
                  Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = { onPrintInvoice(invoice) }) {
                  Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Print", style = MaterialTheme.typography.labelMedium)
                }
              }
            }
          }
        }
      }

      if (pagedInvoices.size < invoices.size) {
        item(key = "history_load_more", contentType = "load_more_footer") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "Showing ${pagedInvoices.size} of ${invoices.size} bills",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = {
                visibleBillsLimit = (visibleBillsLimit + POS_PAGE_SIZE).coerceAtMost(invoices.size)
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("history_load_more_btn"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Load 30 More Bills")
            }
          }
        }
      }

      item(key = "history_bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
    }
  }
}
