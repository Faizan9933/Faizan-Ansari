package com.example.data.repository

import com.example.data.local.AuditLogEntity
import com.example.data.local.MedicineEntity
import com.example.data.local.PharmacyDao
import com.example.data.local.PinConfig
import com.example.data.local.PinPreferences
import com.example.data.local.SaleInvoiceEntity
import com.example.data.local.SeedData
import com.example.data.local.StoreProfilePreferences
import com.example.data.model.CartItem
import com.example.data.model.InvoiceItem
import com.example.data.model.PharmacyBackupPayload
import com.example.data.model.StoreProfile
import com.example.data.model.UserRole
import com.example.data.model.formatInr
import com.example.data.remote.FirestoreSyncManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PharmacyRepository(
  private val dao: PharmacyDao,
  private val pinPreferences: PinPreferences,
  private val storeProfilePreferences: StoreProfilePreferences,
  private val syncManager: FirestoreSyncManager? = null,
) {
  private val seedMutex = Mutex()
  private val moshi = Moshi.Builder().build()
  private val itemListType = Types.newParameterizedType(List::class.java, InvoiceItem::class.java)
  private val invoiceItemsAdapter = moshi.adapter<List<InvoiceItem>>(itemListType)
  private val backupAdapter = moshi.adapter(PharmacyBackupPayload::class.java).indent("  ")

  val medicines: Flow<List<MedicineEntity>> = dao.observeMedicines()
  val invoices: Flow<List<SaleInvoiceEntity>> = dao.observeInvoices()
  val auditLogs: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()
  val pinConfig: Flow<PinConfig> = pinPreferences.pinConfig
  val storeProfile: Flow<StoreProfile> = storeProfilePreferences.storeProfile

  fun serializeInvoiceItems(items: List<InvoiceItem>): String = invoiceItemsAdapter.toJson(items)

  suspend fun ensureSeeded() {
    seedMutex.withLock {
      val now = System.currentTimeMillis()
      if (pinPreferences.resetLegacyShortPinsIfNeeded()) {
        dao.insertAuditLog(
          AuditLogEntity(
            actionType = "PIN_RESET_6_DIGIT",
            description = "Automatically reset legacy 4-digit PINs for 6-digit PIN upgrade",
            role = UserRole.OWNER.badgeLabel,
            timestamp = now,
          )
        )
      }
      val existingCount = dao.countMedicines()
      if (existingCount == 0) {
        val allSeed = SeedData.initialMedicines(SeedData.SEED_BASELINE_MILLIS)
        dao.insertMedicines(allSeed)
        pinPreferences.setCatalogVersion(CURRENT_CATALOG_VERSION)
        dao.insertAuditLog(
          AuditLogEntity(
            actionType = "SYSTEM_INIT",
            description = "Initialized ${allSeed.size} Indian patent & branded medicines offline",
            role = UserRole.OWNER.badgeLabel,
            timestamp = now,
          )
        )
      } else if (existingCount < 100 || pinPreferences.getCatalogVersion() < CURRENT_CATALOG_VERSION) {
        val existingNames =
          dao.getAllMedicinesOnce().map { it.brandName.trim().lowercase(Locale.ROOT) }.toSet()
        val missing =
          SeedData.initialMedicines(SeedData.SEED_BASELINE_MILLIS).filter {
            it.brandName.trim().lowercase(Locale.ROOT) !in existingNames
          }
        if (missing.isNotEmpty()) {
          dao.insertMedicines(missing)
          dao.insertAuditLog(
            AuditLogEntity(
              actionType = "CATALOG_EXPANDED",
              description = "Merged ${missing.size} Indian patent & branded medicines into inventory",
              role = UserRole.OWNER.badgeLabel,
              timestamp = now,
            )
          )
        }
        pinPreferences.setCatalogVersion(CURRENT_CATALOG_VERSION)
      }
    }
  }

  suspend fun loadStarterCatalogToCloud(role: UserRole): Result<String> = runCatching {
    val now = System.currentTimeMillis()
    val seedCatalog = SeedData.initialMedicines(now)
    var addedCount = 0
    seedMutex.withLock {
      val existingNames =
        dao.getAllMedicinesOnce().map { it.brandName.trim().lowercase(Locale.ROOT) }.toSet()
      val missing =
        seedCatalog.filter {
          it.brandName.trim().lowercase(Locale.ROOT) !in existingNames
        }
      if (missing.isNotEmpty()) {
        dao.insertMedicines(missing)
        addedCount = missing.size
      }
      pinPreferences.setCatalogVersion(CURRENT_CATALOG_VERSION)
    }

    val allMedicines = dao.getAllMedicinesOnce()
    syncManager?.pushMedicinesBatch(allMedicines)

    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "CATALOG_CLOUD_SYNC",
        description =
          "Loaded 500+ Patent Medicines catalog ($addedCount new added, ${allMedicines.size} total synced to Cloud)",
        role = role.badgeLabel,
        timestamp = now,
      )
    )
    "Loaded ${allMedicines.size} medicines ($addedCount new added) & synced to Cloud"
  }

  companion object {
    private const val CURRENT_CATALOG_VERSION = 3
    private val invoiceStampFormatter: ThreadLocal<SimpleDateFormat> =
      ThreadLocal.withInitial { SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US) }
  }

  suspend fun saveMedicine(medicine: MedicineEntity, role: UserRole) {
    val isNew = medicine.id == 0L
    val previousBrand = if (!isNew) dao.getMedicineById(medicine.id)?.brandName else null
    val now = System.currentTimeMillis()
    val updated = medicine.copy(updatedAt = now)
    if (isNew) {
      val insertedId = dao.insertMedicine(updated)
      dao.insertAuditLog(
        AuditLogEntity(
          actionType = "STOCK_ADDED",
          description =
            "Added ${updated.brandName} (${updated.dosageForm}, Qty ${updated.packQuantity}, ${updated.rackLocation}, MRP ${formatInr(updated.mrp)})",
          role = role.badgeLabel,
          timestamp = now,
        )
      )
      syncManager?.pushMedicineUpsert(updated.copy(id = insertedId))
    } else {
      dao.updateMedicine(updated)
      dao.insertAuditLog(
        AuditLogEntity(
          actionType = "STOCK_UPDATED",
          description =
            "Updated ${updated.brandName} (Qty ${updated.packQuantity}, ${updated.rackLocation}, Exp ${updated.expiryMonthYear}, MRP ${formatInr(updated.mrp)})",
          role = role.badgeLabel,
          timestamp = now,
        )
      )
      syncManager?.pushMedicineUpsert(updated, previousBrandName = previousBrand)
    }
  }

  suspend fun restockMedicine(medicine: MedicineEntity, addQuantity: Int, role: UserRole) {
    if (addQuantity <= 0) return
    val now = System.currentTimeMillis()
    val newQty = medicine.packQuantity + addQuantity
    val updated = medicine.copy(packQuantity = newQty, updatedAt = now)
    dao.updateMedicine(updated)
    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "STOCK_RESTOCKED",
        description = "Restocked ${medicine.brandName}: +$addQuantity packs (Total: $newQty)",
        role = role.badgeLabel,
        timestamp = now,
      )
    )
    syncManager?.pushMedicineUpsert(updated)
  }

  suspend fun updateMrpAndExpiry(
    medicine: MedicineEntity,
    newMrp: Double,
    newExpiryMmYy: String,
    newBatchNo: String,
    role: UserRole,
  ) {
    val now = System.currentTimeMillis()
    val updated =
      medicine.copy(
        mrp = newMrp,
        expiryMonthYear = newExpiryMmYy.trim(),
        batchNo = newBatchNo.trim(),
        updatedAt = now,
      )
    dao.updateMedicine(updated)
    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "MRP_EXPIRY_UPDATED",
        description =
          "Updated ${updated.brandName}: MRP ${formatInr(updated.mrp)}, Exp ${updated.expiryMonthYear}, Batch ${updated.batchNo}",
        role = role.badgeLabel,
        timestamp = now,
      )
    )
    syncManager?.pushMedicineUpsert(updated)
  }

  suspend fun returnExpiryStock(
    medicine: MedicineEntity,
    returnQty: Int,
    reason: String,
    role: UserRole,
  ) {
    if (returnQty <= 0 || medicine.packQuantity <= 0) return
    val actualReturn = returnQty.coerceAtMost(medicine.packQuantity)
    val now = System.currentTimeMillis()
    val remainingQty = medicine.packQuantity - actualReturn
    val updated = medicine.copy(packQuantity = remainingQty, updatedAt = now)
    dao.updateMedicine(updated)
    val creditValue = actualReturn * medicine.mrp
    val note = reason.trim().ifEmpty { "Supplier expiry return" }
    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "EXPIRY_BACK_RETURN",
        description =
          "Expiry Back: Returned $actualReturn packs of ${medicine.brandName} (Exp ${medicine.expiryMonthYear}, Credit ${formatInr(creditValue)}) • $note",
        role = role.badgeLabel,
        timestamp = now,
      )
    )
    syncManager?.pushMedicineUpsert(updated)
  }

  suspend fun deleteMedicine(medicine: MedicineEntity, role: UserRole) {
    val now = System.currentTimeMillis()
    dao.deleteMedicineById(medicine.id)
    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "STOCK_DELETED",
        description = "Deleted ${medicine.brandName} (${medicine.dosageForm}, Batch ${medicine.batchNo})",
        role = role.badgeLabel,
        timestamp = now,
      )
    )
    syncManager?.pushMedicineDelete(medicine.brandName)
  }

  suspend fun createBill(
    customerName: String,
    customerMobile: String,
    cartItems: List<CartItem>,
    discountPercent: Double,
    role: UserRole,
  ): SaleInvoiceEntity {
    val now = System.currentTimeMillis()
    val cleanDiscount = discountPercent.coerceIn(0.0, 100.0)
    val subtotal = cartItems.sumOf { it.lineTotal }
    val discountAmount = subtotal * (cleanDiscount / 100.0)
    val grandTotal = (subtotal - discountAmount).coerceAtLeast(0.0)

    val invoiceItems =
      cartItems.map { item ->
        InvoiceItem(
          medicineId = item.medicine.id,
          brandName = item.medicine.brandName,
          dosageForm = item.medicine.dosageForm,
          rackLocation = item.medicine.rackLocation,
          batchNo = item.medicine.batchNo,
          mrp = item.medicine.mrp,
          quantity = item.quantity,
          lineTotal = item.lineTotal,
        )
      }

    val stamp = invoiceStampFormatter.get()?.format(Date(now)) ?: now.toString()
    val invoiceNo = "FMS-$stamp"
    val cleanCustomer = customerName.trim().ifEmpty { "Walk-in Customer" }
    val cleanMobile = customerMobile.trim()

    val invoice =
      SaleInvoiceEntity(
        invoiceNumber = invoiceNo,
        customerName = cleanCustomer,
        customerMobile = cleanMobile,
        itemsJson = invoiceItemsAdapter.toJson(invoiceItems),
        subtotal = subtotal,
        discountPercent = cleanDiscount,
        discountAmount = discountAmount,
        grandTotal = grandTotal,
        createdByRole = role.badgeLabel,
        createdAt = now,
      )

    val deductions = cartItems.associate { it.medicine.id to it.quantity }
    val audit =
      AuditLogEntity(
        actionType = "BILL_CREATED",
        description =
          "Bill $invoiceNo for $cleanCustomer • ${cartItems.sumOf { it.quantity }} items • Total ${formatInr(grandTotal)}",
        role = role.badgeLabel,
        timestamp = now,
      )
    val insertedId = dao.completeSaleTransaction(deductions, invoice, audit)
    val savedInvoice = invoice.copy(id = insertedId)

    syncManager?.let { sync ->
      sync.pushBill(savedInvoice, invoiceItems)
      val updatedMeds =
        cartItems.map { item ->
          item.medicine.copy(
            packQuantity = (item.medicine.packQuantity - item.quantity).coerceAtLeast(0),
            updatedAt = now,
          )
        }
      sync.pushMedicinesBatch(updatedMeds)
    }

    return savedInvoice
  }

  fun parseInvoiceItems(itemsJson: String): List<InvoiceItem> =
    runCatching { invoiceItemsAdapter.fromJson(itemsJson) ?: emptyList() }.getOrDefault(emptyList())

  suspend fun updatePins(newOwnerPin: String, newStaffPin: String, role: UserRole) {
    val now = System.currentTimeMillis()
    pinPreferences.updatePins(newOwnerPin, newStaffPin, updatedAtMillis = now)
    storeProfilePreferences.saveSecurityPinOnly(newOwnerPin, now)
    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "PIN_CHANGED",
        description = "Updated 6-digit security PINs for Owner and Staff access",
        role = role.badgeLabel,
        timestamp = now,
      )
    )
    syncManager?.pushSecurityPin(newOwnerPin, now)
  }

  suspend fun changeOwnerSecurityPin(
    newPin: String,
    role: UserRole,
    auditDescription: String,
  ): Result<Unit> = runCatching {
    require(PinConfig.isValidPin(newPin)) { "Security PIN must be exactly ${PinConfig.PIN_LENGTH} digits" }
    val currentConfig = pinPreferences.getPinConfigOnce()
    if (newPin == currentConfig.staffPin) {
      throw IllegalArgumentException("Security PIN cannot match your Staff Counter PIN. Choose a different 6-digit PIN.")
    }
    val now = System.currentTimeMillis()
    pinPreferences.updateOwnerPin(newPin, updatedAtMillis = now)
    storeProfilePreferences.saveSecurityPinOnly(newPin, now)
    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "PIN_CHANGED",
        description = auditDescription,
        role = role.badgeLabel,
        timestamp = now,
      )
    )
    syncManager?.pushSecurityPin(newPin, now)
  }

  suspend fun saveStoreProfile(
    storeName: String,
    storeAddress: String,
    phoneNumber: String,
    dlNumber: String,
    gstin: String,
    role: UserRole,
    activeUid: String?,
  ): StoreProfile {
    val now = System.currentTimeMillis()
    val existing = storeProfilePreferences.getStoreProfileOnce()
    val currentPin = existing.securityPin.ifBlank { pinPreferences.getPinConfigOnce().ownerPin }
    val profile =
      StoreProfile(
        storeName = storeName.trim(),
        storeAddress = storeAddress.trim(),
        phoneNumber = phoneNumber.trim(),
        dlNumber = dlNumber.trim(),
        gstin = gstin.trim(),
        securityPin = currentPin,
        updatedAt = now,
      )
    storeProfilePreferences.saveStoreProfile(profile, syncedUid = activeUid)
    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "STORE_PROFILE_UPDATED",
        description = "Updated store profile: ${profile.storeName}",
        role = role.badgeLabel,
        timestamp = now,
      )
    )
    syncManager?.pushStoreProfile(profile)
    return profile
  }

  suspend fun exportCsvContent(role: UserRole): String {
    val list = dao.getAllMedicinesOnce()
    val sb = StringBuilder()
    sb.appendLine("Brand Name,Salt,Dosage Form,Storage Rack,Batch No,Expiry,Pack Qty,MRP,Manufacturer,Category,Purchase Price,GST %")
    for (med in list) {
      sb.appendLine(
        listOf(
            csvEscape(med.brandName),
            csvEscape(med.saltComposition),
            csvEscape(med.dosageForm),
            csvEscape(med.rackLocation),
            csvEscape(med.batchNo),
            csvEscape(med.expiryMonthYear),
            med.packQuantity.toString(),
            String.format(Locale.US, "%.2f", med.mrp),
            csvEscape(med.manufacturer),
            csvEscape(med.category),
            String.format(Locale.US, "%.2f", med.purchasePrice),
            med.gstPercent.toString(),
          )
          .joinToString(",")
      )
    }
    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "CSV_EXPORTED",
        description = "Exported ${list.size} medicines to CSV backup",
        role = role.badgeLabel,
        timestamp = System.currentTimeMillis(),
      )
    )
    return sb.toString()
  }

  suspend fun importCsvMedicines(csvText: String, role: UserRole): Result<String> = runCatching {
    val now = System.currentTimeMillis()
    val imported = com.example.data.model.parseMedicinesFromCsv(csvText, now)
    if (imported.isEmpty()) {
      throw IllegalArgumentException("No valid medicine rows found in CSV file")
    }
    val existingByBrand =
      dao.getAllMedicinesOnce().associateBy { it.brandName.trim().lowercase(Locale.ROOT) }
    var addedCount = 0
    var updatedCount = 0
    val toInsert = mutableListOf<MedicineEntity>()
    val toUpdate = mutableListOf<MedicineEntity>()

    for (med in imported) {
      val existing = existingByBrand[med.brandName.trim().lowercase(Locale.ROOT)]
      if (existing != null) {
        toUpdate.add(med.copy(id = existing.id, updatedAt = now))
        updatedCount++
      } else {
        toInsert.add(med)
        addedCount++
      }
    }

    if (toInsert.isNotEmpty()) {
      dao.insertMedicines(toInsert)
    }
    for (med in toUpdate) {
      dao.updateMedicine(med)
    }

    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "CSV_IMPORTED",
        description =
          "Imported ${imported.size} medicines from CSV ($addedCount added, $updatedCount updated)",
        role = role.badgeLabel,
        timestamp = now,
      )
    )
    syncManager?.pushMedicinesBatch(toInsert + toUpdate)
    "Imported ${imported.size} medicines ($addedCount new, $updatedCount updated)"
  }

  suspend fun exportJsonBackup(role: UserRole): String {
    val now = System.currentTimeMillis()
    val pins = pinPreferences.getPinConfigOnce()
    val profile = storeProfilePreferences.getStoreProfileOnce()
    val payload =
      PharmacyBackupPayload(
        version = 1,
        exportedAt = now,
        ownerPin = pins.ownerPin,
        staffPin = pins.staffPin,
        medicines = dao.getAllMedicinesOnce(),
        invoices = dao.getAllInvoicesOnce(),
        auditLogs = dao.getAllAuditLogsOnce(),
        storeProfile = profile.takeIf { it.isConfigured },
      )
    dao.insertAuditLog(
      AuditLogEntity(
        actionType = "BACKUP_EXPORTED",
        description =
          "Created full JSON backup (${payload.medicines.size} meds, ${payload.invoices.size} bills)",
        role = role.badgeLabel,
        timestamp = now,
      )
    )
    return backupAdapter.toJson(payload)
  }

  suspend fun restoreJsonBackup(jsonText: String, role: UserRole): Result<String> = runCatching {
    val payload =
      backupAdapter.fromJson(jsonText)
        ?: throw IllegalArgumentException("Invalid JSON backup format")
    val ownerPin =
      payload.ownerPin.takeIf { PinConfig.isValidPin(it) }
        ?: PinConfig.DEFAULT_OWNER_PIN
    val staffPin =
      payload.staffPin.takeIf { PinConfig.isValidPin(it) }
        ?: PinConfig.DEFAULT_STAFF_PIN
    if (ownerPin == staffPin) {
      throw IllegalArgumentException("Backup contains identical Owner & Staff PINs")
    }
    val now = System.currentTimeMillis()
    val restoreAudit =
      AuditLogEntity(
        actionType = "DATA_RESTORED",
        description =
          "Restored JSON backup (${payload.medicines.size} medicines, ${payload.invoices.size} bills)",
        role = role.badgeLabel,
        timestamp = now,
      )
    val stampedMeds = payload.medicines.map { it.copy(updatedAt = now) }
    dao.restoreBackupTransaction(
      medicines = stampedMeds,
      invoices = payload.invoices,
      auditLogs = payload.auditLogs,
      restoreAudit = restoreAudit,
    )
    pinPreferences.updatePins(ownerPin, staffPin)
    val restoredProfile = payload.storeProfile?.takeIf { it.isConfigured }?.copy(updatedAt = now)
    if (restoredProfile != null) {
      storeProfilePreferences.saveStoreProfile(restoredProfile)
    }
    syncManager?.let { sync ->
      if (restoredProfile != null) {
        sync.pushStoreProfile(restoredProfile)
      }
      sync.pushMedicinesBatch(stampedMeds)
      for (invoice in payload.invoices) {
        sync.pushBill(invoice, parseInvoiceItems(invoice.itemsJson))
      }
    }
    "Restored ${payload.medicines.size} medicines & ${payload.invoices.size} bills"
  }

  private fun csvEscape(value: String): String {
    val escaped = value.replace("\"", "\"\"")
    return "\"$escaped\""
  }
}
