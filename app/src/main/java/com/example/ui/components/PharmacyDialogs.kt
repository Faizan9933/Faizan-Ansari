package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.data.local.MedicineEntity
import com.example.data.local.SaleInvoiceEntity
import com.example.data.model.DosageForm
import com.example.data.model.InvoiceItem
import com.example.data.model.StoreProfile
import com.example.data.model.formatDateTime
import com.example.data.model.formatExpiryMmYyInput
import com.example.data.model.formatInr
import com.example.data.model.isValidExpiryMmYy
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun MedicineEditorDialog(
  initialMedicine: MedicineEntity?,
  onDismiss: () -> Unit,
  onSave: (MedicineEntity) -> Unit,
  onDelete: ((MedicineEntity) -> Unit)? = null,
) {
  val isEditing = initialMedicine != null
  var brandName by remember(initialMedicine) { mutableStateOf(initialMedicine?.brandName.orEmpty()) }
  var salt by remember(initialMedicine) { mutableStateOf(initialMedicine?.saltComposition.orEmpty()) }
  var manufacturer by remember(initialMedicine) { mutableStateOf(initialMedicine?.manufacturer.orEmpty()) }
  var category by remember(initialMedicine) { mutableStateOf(initialMedicine?.category.orEmpty()) }
  var dosageForm by remember(initialMedicine) {
    mutableStateOf(DosageForm.fromLabel(initialMedicine?.dosageForm ?: DosageForm.TABLET.label))
  }
  var rack by remember(initialMedicine) { mutableStateOf(initialMedicine?.rackLocation.orEmpty()) }
  var batchNo by remember(initialMedicine) { mutableStateOf(initialMedicine?.batchNo.orEmpty()) }
  var qtyText by remember(initialMedicine) {
    mutableStateOf(initialMedicine?.packQuantity?.toString() ?: "")
  }
  var expiryField by remember(initialMedicine) {
    val init = initialMedicine?.expiryMonthYear.orEmpty()
    mutableStateOf(TextFieldValue(text = init, selection = TextRange(init.length)))
  }
  var mrpText by remember(initialMedicine) {
    mutableStateOf(
      initialMedicine?.mrp?.let {
        if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
      }.orEmpty()
    )
  }
  var purchaseText by remember(initialMedicine) {
    mutableStateOf(
      initialMedicine?.purchasePrice?.takeIf { it > 0.0 }?.let {
        if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
      }.orEmpty()
    )
  }
  var gstPercent by remember(initialMedicine) { mutableStateOf(initialMedicine?.gstPercent ?: 12) }
  var formError by remember { mutableStateOf<String?>(null) }
  var confirmDelete by remember { mutableStateOf(false) }

  if (confirmDelete && initialMedicine != null && onDelete != null) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("Delete Medicine?") },
      text = {
        Text("Remove ${initialMedicine.brandName} (${initialMedicine.batchNo}) from inventory? This action is recorded in the Audit Log.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDelete(initialMedicine)
            confirmDelete = false
            onDismiss()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
      },
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (isEditing) "Update Medicine Stock" else "Add New Medicine",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (formError != null) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = formError.orEmpty(),
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.labelMedium,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        OutlinedTextField(
          value = brandName,
          onValueChange = {
            brandName = it
            formError = null
          },
          label = { Text("Brand Name *") },
          placeholder = { Text("e.g., Dolo 650") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("med_brand_input"),
        )

        OutlinedTextField(
          value = salt,
          onValueChange = {
            salt = it
            formError = null
          },
          label = { Text("Salt / Composition *") },
          placeholder = { Text("e.g., Paracetamol 650mg") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("med_salt_input"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Dosage Form",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            DosageForm.entries.forEach { form ->
              FilterChip(
                selected = dosageForm == form,
                onClick = { dosageForm = form },
                label = { Text(form.label) },
              )
            }
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = rack,
            onValueChange = {
              rack = it
              formError = null
            },
            label = { Text("Storage Rack *") },
            placeholder = { Text("Rack A-1") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("med_rack_input"),
          )
          OutlinedTextField(
            value = batchNo,
            onValueChange = {
              batchNo = it.uppercase()
              formError = null
            },
            label = { Text("Batch No. *") },
            placeholder = { Text("DOL8420") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("med_batch_input"),
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = qtyText,
            onValueChange = { input ->
              qtyText = input.filter { it.isDigit() }
              formError = null
            },
            label = { Text("Pack Qty *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("med_qty_input"),
          )
          OutlinedTextField(
            value = expiryField,
            onValueChange = { incoming ->
              val formatted = formatExpiryMmYyInput(expiryField.text, incoming.text)
              expiryField = TextFieldValue(text = formatted, selection = TextRange(formatted.length))
              formError = null
            },
            label = { Text("Expiry (MM/YY) *") },
            placeholder = { Text("09/27") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("med_expiry_input"),
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = manufacturer,
            onValueChange = {
              manufacturer = it
              formError = null
            },
            label = { Text("Manufacturer") },
            placeholder = { Text("e.g., Cipla") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("med_manufacturer_input"),
          )
          OutlinedTextField(
            value = category,
            onValueChange = {
              category = it
              formError = null
            },
            label = { Text("Category") },
            placeholder = { Text("Fever & Pain") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("med_category_input"),
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = mrpText,
            onValueChange = { input ->
              mrpText = input.filter { it.isDigit() || it == '.' }
              formError = null
            },
            label = { Text("MRP (₹) *") },
            prefix = { Text("₹") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("med_mrp_input"),
          )
          OutlinedTextField(
            value = purchaseText,
            onValueChange = { input ->
              purchaseText = input.filter { it.isDigit() || it == '.' }
              formError = null
            },
            label = { Text("Purchase (₹)") },
            prefix = { Text("₹") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("med_purchase_input"),
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "GST %",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          listOf(5, 12).forEach { pct ->
            FilterChip(
              selected = gstPercent == pct,
              onClick = { gstPercent = pct },
              label = { Text("$pct%") },
            )
          }
        }

        if (isEditing && onDelete != null) {
          OutlinedButton(
            onClick = { confirmDelete = true },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
          ) {
            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Delete Medicine")
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val qty = qtyText.toIntOrNull()
          val mrp = mrpText.toDoubleOrNull()
          when {
            brandName.isBlank() -> formError = "Enter brand name"
            salt.isBlank() -> formError = "Enter salt / composition"
            rack.isBlank() -> formError = "Enter storage rack (e.g., Rack A-1)"
            batchNo.isBlank() -> formError = "Enter batch number"
            qty == null || qty < 0 -> formError = "Enter valid pack quantity (0 or more)"
            !isValidExpiryMmYy(expiryField.text) -> formError = "Expiry must be in MM/YY format (e.g., 08/27)"
            mrp == null || mrp <= 0.0 -> formError = "Enter valid MRP greater than 0"
            else -> {
              val parsedPurchase = purchaseText.toDoubleOrNull()?.coerceAtLeast(0.0)
                ?: ((mrp * 0.78 * 100.0).toInt() / 100.0)
              onSave(
                MedicineEntity(
                  id = initialMedicine?.id ?: 0L,
                  brandName = brandName.trim(),
                  saltComposition = salt.trim(),
                  dosageForm = dosageForm.label,
                  rackLocation = rack.trim(),
                  batchNo = batchNo.trim(),
                  packQuantity = qty,
                  expiryMonthYear = expiryField.text.trim(),
                  mrp = mrp,
                  manufacturer = manufacturer.trim(),
                  category = category.trim(),
                  purchasePrice = parsedPurchase,
                  gstPercent = gstPercent,
                )
              )
              onDismiss()
            }
          }
        },
        modifier = Modifier.testTag("save_medicine_button"),
      ) {
        Text(if (isEditing) "Save Changes" else "Add Medicine")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Back")
      }
    },
  )
}

@Composable
fun QuickRestockDialog(
  medicine: MedicineEntity,
  onDismiss: () -> Unit,
  onConfirmRestock: (Int) -> Unit,
) {
  var qtyText by remember { mutableStateOf("10") }
  val presets = listOf(5, 10, 20, 50)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Quick Restock") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "${medicine.brandName} (${medicine.dosageForm})",
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = "Current stock: ${medicine.packQuantity} packs • ${medicine.rackLocation}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          presets.forEach { preset ->
            FilterChip(
              selected = qtyText == preset.toString(),
              onClick = { qtyText = preset.toString() },
              label = { Text("+$preset") },
            )
          }
        }
        OutlinedTextField(
          value = qtyText,
          onValueChange = { qtyText = it.filter(Char::isDigit) },
          label = { Text("Add Quantity") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("restock_qty_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val qty = qtyText.toIntOrNull() ?: 0
          if (qty > 0) {
            onConfirmRestock(qty)
            onDismiss()
          }
        },
        modifier = Modifier.testTag("confirm_restock_button"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Restock")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Back")
      }
    },
  )
}

@Composable
fun MrpExpiryBackDialog(
  medicine: MedicineEntity,
  onDismiss: () -> Unit,
  onUpdateMrpAndExpiry: (newMrp: Double, newExpiryMmYy: String, newBatchNo: String) -> Unit,
  onReturnExpiryStock: (returnQty: Int, reason: String) -> Unit,
) {
  var mrpText by remember(medicine) {
    mutableStateOf(
      if (medicine.mrp % 1.0 == 0.0) medicine.mrp.toInt().toString() else medicine.mrp.toString()
    )
  }
  var expiryField by remember(medicine) {
    val init = medicine.expiryMonthYear
    mutableStateOf(TextFieldValue(text = init, selection = TextRange(init.length)))
  }
  var batchText by remember(medicine) { mutableStateOf(medicine.batchNo) }
  var returnQtyText by remember(medicine) {
    mutableStateOf(medicine.packQuantity.coerceAtLeast(0).toString())
  }
  var returnReason by remember { mutableStateOf("Supplier expiry return") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column {
        Text("MRP, Expiry & Expiry Back", style = MaterialTheme.typography.titleLarge)
        Text(
          text = "${medicine.brandName} • ${medicine.rackLocation} • Stock: ${medicine.packQuantity}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (errorMsg != null) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = errorMsg.orEmpty(),
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.labelMedium,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        // Section 1: Quick Update MRP & Expiry
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Update MRP, Expiry & Batch", style = MaterialTheme.typography.titleSmall)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = mrpText,
                onValueChange = { input ->
                  mrpText = input.filter { it.isDigit() || it == '.' }
                  errorMsg = null
                },
                label = { Text("MRP (₹)") },
                prefix = { Text("₹") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("quick_mrp_input"),
              )
              OutlinedTextField(
                value = expiryField,
                onValueChange = { incoming ->
                  val formatted = formatExpiryMmYyInput(expiryField.text, incoming.text)
                  expiryField = TextFieldValue(text = formatted, selection = TextRange(formatted.length))
                  errorMsg = null
                },
                label = { Text("Expiry (MM/YY)") },
                placeholder = { Text("09/27") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("quick_expiry_input"),
              )
            }

            OutlinedTextField(
              value = batchText,
              onValueChange = {
                batchText = it.uppercase()
                errorMsg = null
              },
              label = { Text("Batch No.") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("quick_batch_input"),
            )

            Button(
              onClick = {
                val parsedMrp = mrpText.toDoubleOrNull()
                when {
                  parsedMrp == null || parsedMrp <= 0.0 -> errorMsg = "Enter a valid MRP greater than 0"
                  !isValidExpiryMmYy(expiryField.text) -> errorMsg = "Expiry must be in MM/YY format (e.g., 09/27)"
                  batchText.isBlank() -> errorMsg = "Enter batch number"
                  else -> {
                    onUpdateMrpAndExpiry(parsedMrp, expiryField.text.trim(), batchText.trim())
                    onDismiss()
                  }
                }
              },
              modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_mrp_expiry_btn"),
              shape = RoundedCornerShape(10.dp),
            ) {
              Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Save MRP & Expiry")
            }
          }
        }

        // Section 2: Expiry Back (Return Stock to Distributor)
        Surface(
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Expiry Back (Return Stock)",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.error,
            )
            Text(
              text = "Deduct expired/near-expiry packs returned to distributor and log return credit in Audit Log.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = returnQtyText,
                onValueChange = {
                  returnQtyText = it.filter(Char::isDigit)
                  errorMsg = null
                },
                label = { Text("Return Qty") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                enabled = medicine.packQuantity > 0,
                modifier = Modifier.weight(1f).testTag("expiry_back_qty_input"),
              )
              if (medicine.packQuantity > 0) {
                FilterChip(
                  selected = returnQtyText == medicine.packQuantity.toString(),
                  onClick = { returnQtyText = medicine.packQuantity.toString() },
                  label = { Text("All (${medicine.packQuantity})") },
                )
              }
            }

            OutlinedTextField(
              value = returnReason,
              onValueChange = { returnReason = it },
              label = { Text("Note / Distributor") },
              singleLine = true,
              enabled = medicine.packQuantity > 0,
              modifier = Modifier.fillMaxWidth(),
            )

            val previewQty = returnQtyText.toIntOrNull() ?: 0
            if (previewQty > 0 && medicine.packQuantity > 0) {
              Text(
                text = "Return Credit Value: ${formatInr(previewQty.coerceAtMost(medicine.packQuantity) * medicine.mrp)}",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            OutlinedButton(
              onClick = {
                val qty = returnQtyText.toIntOrNull() ?: 0
                if (medicine.packQuantity <= 0) {
                  errorMsg = "No stock left to return"
                } else if (qty <= 0 || qty > medicine.packQuantity) {
                  errorMsg = "Return qty must be between 1 and ${medicine.packQuantity}"
                } else {
                  onReturnExpiryStock(qty, returnReason)
                  onDismiss()
                }
              },
              enabled = medicine.packQuantity > 0,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
              modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("confirm_expiry_back_btn"),
              shape = RoundedCornerShape(10.dp),
            ) {
              Icon(Icons.Filled.AssignmentReturn, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (medicine.packQuantity > 0) "Confirm Expiry Back" else "Out of Stock (0)")
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Back")
      }
    },
  )
}

@Composable
fun InvoicePreviewDialog(
  invoice: SaleInvoiceEntity,
  items: List<InvoiceItem>,
  storeProfile: StoreProfile,
  onDismiss: () -> Unit,
  onPrint: () -> Unit,
  onCopyWhatsApp: () -> Unit,
  onShare: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = storeProfile.storeName.trim().ifBlank { "FA Pharmax" },
          style = MaterialTheme.typography.titleLarge,
        )
        if (storeProfile.storeAddress.isNotBlank()) {
          Text(
            text = storeProfile.storeAddress.trim(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val regDetails = buildList {
          if (storeProfile.phoneNumber.isNotBlank()) add("Ph: ${storeProfile.phoneNumber.trim()}")
          if (storeProfile.dlNumber.isNotBlank()) add("DL: ${storeProfile.dlNumber.trim()}")
          if (storeProfile.gstin.isNotBlank()) add("GSTIN: ${storeProfile.gstin.trim()}")
        }
        if (regDetails.isNotEmpty()) {
          Text(
            text = regDetails.joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = "${invoice.invoiceNumber} • ${formatDateTime(invoice.createdAt)}",
          style = MaterialTheme.typography.bodySmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Customer: ${invoice.customerName}",
              style = MaterialTheme.typography.titleSmall,
            )
            if (invoice.customerMobile.isNotBlank()) {
              Text(
                text = "Mobile: ${invoice.customerMobile}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFamily,
              )
            }
            Text(
              text = "Billed by: ${invoice.createdByRole}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        HorizontalDivider()

        items.forEach { item ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(
                text = item.brandName,
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text = "${item.dosageForm} • ${item.quantity} × ${formatInr(item.mrp)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = formatInr(item.lineTotal),
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.SemiBold,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }

        HorizontalDivider()

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Subtotal", style = MaterialTheme.typography.bodyMedium)
          Text(formatInr(invoice.subtotal), fontFamily = JetBrainsMonoFamily)
        }
        if (invoice.discountPercent > 0.0) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Discount (${invoice.discountPercent}%)", style = MaterialTheme.typography.bodyMedium)
            Text("-${formatInr(invoice.discountAmount)}", fontFamily = JetBrainsMonoFamily)
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(
            "Grand Total",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            formatInr(invoice.grandTotal),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onPrint,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("print_invoice_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Print", style = MaterialTheme.typography.labelMedium)
          }
          OutlinedButton(
            onClick = onCopyWhatsApp,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("copy_whatsapp_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
          }
        }
        OutlinedButton(
          onClick = onShare,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Share Receipt Text", style = MaterialTheme.typography.labelMedium)
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Back")
      }
    },
  )
}

@Composable
fun StoreProfileDialog(
  initialProfile: StoreProfile,
  isFirstTimeSetup: Boolean,
  onDismiss: () -> Unit,
  onSave: (storeName: String, storeAddress: String, phoneNumber: String, dlNumber: String, gstin: String) -> Boolean,
) {
  var storeName by remember(initialProfile) { mutableStateOf(initialProfile.storeName) }
  var storeAddress by remember(initialProfile) { mutableStateOf(initialProfile.storeAddress) }
  var phoneNumber by remember(initialProfile) { mutableStateOf(initialProfile.phoneNumber) }
  var dlNumber by remember(initialProfile) { mutableStateOf(initialProfile.dlNumber) }
  var gstin by remember(initialProfile) { mutableStateOf(initialProfile.gstin) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (isFirstTimeSetup) "Set Up Your Medical Store" else "Edit Store Profile",
          style = MaterialTheme.typography.titleLarge,
        )
        Text(
          text = "Displayed on Dashboard and printed on all POS bills & PDF invoices.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (errorMsg != null) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = errorMsg.orEmpty(),
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.labelMedium,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        OutlinedTextField(
          value = storeName,
          onValueChange = {
            storeName = it
            errorMsg = null
          },
          label = { Text("Medical Store Name *") },
          placeholder = { Text("e.g., CarePlus Medical & Pharmacy") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("dialog_store_name_input"),
        )
        OutlinedTextField(
          value = storeAddress,
          onValueChange = {
            storeAddress = it
            errorMsg = null
          },
          label = { Text("Store Address") },
          placeholder = { Text("Shop No, Street, City, PIN") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("dialog_store_address_input"),
        )
        OutlinedTextField(
          value = phoneNumber,
          onValueChange = {
            phoneNumber = it
            errorMsg = null
          },
          label = { Text("Phone Number") },
          placeholder = { Text("+91 98XXXXXXXX") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("dialog_store_phone_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = dlNumber,
            onValueChange = {
              dlNumber = it.uppercase()
              errorMsg = null
            },
            label = { Text("Drug License (DL No.)") },
            placeholder = { Text("DL-20B/21B") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("dialog_store_dl_input"),
          )
          OutlinedTextField(
            value = gstin,
            onValueChange = {
              gstin = it.uppercase()
              errorMsg = null
            },
            label = { Text("GSTIN") },
            placeholder = { Text("27ABCDE1234F1Z5") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("dialog_store_gstin_input"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (storeName.trim().isEmpty()) {
            errorMsg = "Please enter your Medical Store Name"
          } else if (onSave(storeName, storeAddress, phoneNumber, dlNumber, gstin)) {
            onDismiss()
          }
        },
        modifier = Modifier.testTag("dialog_save_store_profile_btn"),
      ) {
        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Save Store Profile")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(if (isFirstTimeSetup) "Later" else "Cancel")
      }
    },
  )
}
