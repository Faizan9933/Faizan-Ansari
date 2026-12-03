package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.example.data.model.formatInr
import com.example.data.model.formatShortDate
import com.example.ui.PosState
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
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

  Column(modifier = Modifier.fillMaxSize()) {
    PrimaryTabRow(selectedTabIndex = selectedSubTab) {
      Tab(
        selected = selectedSubTab == 0,
        onClick = { selectedSubTab = 0 },
        text = { Text("New Bill (${state.cartItems.sumOf { it.quantity }})") },
        icon = { Icon(Icons.Filled.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp)) },
        modifier = Modifier.testTag("pos_tab_new_bill"),
      )
      Tab(
        selected = selectedSubTab == 1,
        onClick = { selectedSubTab = 1 },
        text = { Text("Sales History (${state.invoices.size})") },
        icon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
        modifier = Modifier.testTag("pos_tab_history"),
      )
    }

    if (selectedSubTab == 0) {
      NewBillContent(
        state = state,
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

@Composable
private fun NewBillContent(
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
) {
  val cartMap = state.cartItems.associate { it.medicine.id to it.quantity }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isWide = maxWidth >= 760.dp
    if (isWide) {
      Row(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Left: Search & Pick Medicines
        LazyColumn(
          modifier = Modifier.weight(1.15f),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          item {
            SearchMedicineCard(
              query = state.searchQuery,
              selectedForm = state.selectedDosageForm,
              onSearchChange = onSearchChange,
              onDosageFormSelect = onDosageFormSelect,
            )
          }
          items(state.searchResults, key = { it.id }) { med ->
            PosMedicinePickerRow(
              medicine = med,
              inCartQty = cartMap[med.id] ?: 0,
              onAdd = { onAddToCart(med) },
              onUpdateQty = { qty -> onUpdateCartQuantity(med, qty) },
            )
          }
        }

        // Right: Customer & Cart Summary
        LazyColumn(
          modifier = Modifier.weight(0.85f),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item {
            CustomerInfoCard(
              customerName = state.customerName,
              customerMobile = state.customerMobile,
              onCustomerNameChange = onCustomerNameChange,
              onCustomerMobileChange = onCustomerMobileChange,
            )
          }
          item {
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
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          CustomerInfoCard(
            customerName = state.customerName,
            customerMobile = state.customerMobile,
            onCustomerNameChange = onCustomerNameChange,
            onCustomerMobileChange = onCustomerMobileChange,
          )
        }
        item {
          CartSummaryCard(
            state = state,
            onUpdateCartQuantity = onUpdateCartQuantity,
            onDiscountChange = onDiscountChange,
            onClearCart = onClearCart,
            onGenerateBill = onGenerateBill,
          )
        }
        item {
          SearchMedicineCard(
            query = state.searchQuery,
            selectedForm = state.selectedDosageForm,
            onSearchChange = onSearchChange,
            onDosageFormSelect = onDosageFormSelect,
          )
        }
        items(state.searchResults, key = { "pos_${it.id}" }) { med ->
          PosMedicinePickerRow(
            medicine = med,
            inCartQty = cartMap[med.id] ?: 0,
            onAdd = { onAddToCart(med) },
            onUpdateQty = { qty -> onUpdateCartQuantity(med, qty) },
          )
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
      }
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
            text = "Search and tap + Add on medicines below to build the bill.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
          )
        }
      } else {
        state.cartItems.forEach { item ->
          CartItemRow(
            item = item,
            onDecrement = { onUpdateCartQuantity(item.medicine, item.quantity - 1) },
            onIncrement = { onUpdateCartQuantity(item.medicine, item.quantity + 1) },
            onRemove = { onUpdateCartQuantity(item.medicine, 0) },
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
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("generate_bill_button"),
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
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
  onRemove: () -> Unit,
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
      IconButton(onClick = onDecrement, modifier = Modifier.size(36.dp)) {
        Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(16.dp))
      }
      Text(
        text = item.quantity.toString(),
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 6.dp),
      )
      IconButton(
        onClick = onIncrement,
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

    IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
      Icon(
        Icons.Filled.DeleteOutline,
        contentDescription = "Remove item",
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun SearchMedicineCard(
  query: String,
  selectedForm: DosageForm?,
  onSearchChange: (String) -> Unit,
  onDosageFormSelect: (DosageForm?) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedTextField(
      value = query,
      onValueChange = onSearchChange,
      placeholder = { Text("Search medicine, salt, rack, tabs, syrup, inj...") },
      leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search POS") },
      trailingIcon = {
        if (query.isNotEmpty()) {
          IconButton(onClick = { onSearchChange("") }) {
            Icon(Icons.Filled.Clear, contentDescription = "Clear")
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().testTag("pos_search_input"),
    )

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = selectedForm == null,
        onClick = { onDosageFormSelect(null) },
        label = { Text("All") },
      )
      listOf(
        DosageForm.TABLET,
        DosageForm.CAPSULE,
        DosageForm.SYRUP,
        DosageForm.INJECTION,
        DosageForm.SACHET,
      ).forEach { form ->
        FilterChip(
          selected = selectedForm == form,
          onClick = { onDosageFormSelect(form) },
          label = { Text(form.label + "s") },
        )
      }
    }
  }
}

@Composable
private fun PosMedicinePickerRow(
  medicine: MedicineEntity,
  inCartQty: Int,
  onAdd: () -> Unit,
  onUpdateQty: (Int) -> Unit,
) {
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
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(medicine.brandName, style = MaterialTheme.typography.titleSmall)
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(6.dp),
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
          text = "${medicine.rackLocation} • Exp ${medicine.expiryMonthYear} • Stock: ${medicine.packQuantity}",
          fontFamily = JetBrainsMonoFamily,
          style = MaterialTheme.typography.labelSmall,
          color = if (outOfStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = formatInr(medicine.mrp),
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (inCartQty > 0) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          OutlinedButton(
            onClick = { onUpdateQty(inCartQty - 1) },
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
            onClick = { onUpdateQty(inCartQty + 1) },
            enabled = inCartQty < medicine.packQuantity,
            modifier = Modifier.minimumInteractiveComponentSize(),
            contentPadding = PaddingValues(horizontal = 10.dp),
          ) {
            Text("+")
          }
        }
      } else {
        Button(
          onClick = onAdd,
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
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(invoices, key = { it.id }) { invoice ->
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
                  text = "${invoice.invoiceNumber} • ${formatShortDate(invoice.createdAt)}",
                  fontFamily = JetBrainsMonoFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = formatInr(invoice.grandTotal),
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
      item { Spacer(modifier = Modifier.height(24.dp)) }
    }
  }
}
