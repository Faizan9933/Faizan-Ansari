package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.MedicineEntity
import com.example.data.local.SaleInvoiceEntity
import com.example.data.model.InvoiceItem
import com.example.data.model.StoreProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import kotlin.math.abs

@Keep
@IgnoreExtraProperties
data class FirestoreStoreProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val storeName: String = "",
  val storeAddress: String = "",
  val phoneNumber: String = "",
  val dlNumber: String = "",
  val gstin: String = "",
  val securityPin: String = "",
  val updatedAtMillis: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreMedicine(
  @DocumentId val id: String = "",
  val userId: String = "",
  val brandName: String = "",
  val saltComposition: String = "",
  val dosageForm: String = "",
  val rackLocation: String = "",
  val batchNo: String = "",
  val packQuantity: Long = 0L,
  val expiryMonthYear: String = "",
  val mrp: Double = 0.0,
  val manufacturer: String = "",
  val category: String = "",
  val purchasePrice: Double = 0.0,
  val gstPercent: Long = 12L,
  val updatedAtMillis: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreBill(
  @DocumentId val id: String = "",
  val userId: String = "",
  val invoiceNumber: String = "",
  val customerName: String = "",
  val customerMobile: String = "",
  val items: List<Map<String, Any>> = emptyList(),
  val subtotal: Double = 0.0,
  val discountPercent: Double = 0.0,
  val discountAmount: Double = 0.0,
  val grandTotal: Double = 0.0,
  val createdByRole: String = "STAFF",
  val createdAtMillis: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

object FirestoreKeyUtils {
  const val STORE_PROFILE_DOC_ID = "store"

  fun medicineDocId(brandName: String): String {
    val slug =
      brandName
        .trim()
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(80)
    return slug.ifEmpty { "medicine_${abs(brandName.hashCode())}" }
  }

  fun billDocId(invoiceNumber: String): String {
    val slug =
      invoiceNumber
        .trim()
        .replace(Regex("[^A-Za-z0-9_-]+"), "_")
        .trim('_')
        .take(80)
    return slug.ifEmpty { "bill_${System.currentTimeMillis()}" }
  }

  fun StoreProfile.toFirestoreCreateMap(uid: String): Map<String, Any> {
    val map =
      mutableMapOf<String, Any>(
        "userId" to uid,
        "storeName" to storeName.trim().take(140).ifBlank { "My Medical Store" },
        "storeAddress" to storeAddress.trim().take(300),
        "phoneNumber" to phoneNumber.trim().take(40),
        "dlNumber" to dlNumber.trim().take(80),
        "gstin" to gstin.trim().take(40),
        "updatedAtMillis" to updatedAt.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    val cleanPin = securityPin.trim().take(6)
    if (cleanPin.isNotBlank()) {
      map["securityPin"] = cleanPin
    }
    return map
  }

  fun StoreProfile.toFirestoreUpdateMap(): Map<String, Any> {
    val map =
      mutableMapOf<String, Any>(
        "storeName" to storeName.trim().take(140).ifBlank { "My Medical Store" },
        "storeAddress" to storeAddress.trim().take(300),
        "phoneNumber" to phoneNumber.trim().take(40),
        "dlNumber" to dlNumber.trim().take(80),
        "gstin" to gstin.trim().take(40),
        "updatedAtMillis" to updatedAt.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    val cleanPin = securityPin.trim().take(6)
    if (cleanPin.isNotBlank()) {
      map["securityPin"] = cleanPin
    }
    return map
  }

  fun toFirestoreSecurityPinMap(uid: String, securityPin: String, updatedAtMillis: Long): Map<String, Any> =
    mapOf(
      "userId" to uid,
      "securityPin" to securityPin.trim().take(6),
      "updatedAtMillis" to updatedAtMillis.coerceAtLeast(0L),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  fun FirestoreStoreProfile.toLocalProfile(): StoreProfile =
    StoreProfile(
      storeName = storeName.trim(),
      storeAddress = storeAddress.trim(),
      phoneNumber = phoneNumber.trim(),
      dlNumber = dlNumber.trim(),
      gstin = gstin.trim(),
      securityPin = securityPin.trim().take(6),
      updatedAt = updatedAtMillis.takeIf { it > 0L } ?: (updatedAt?.toDate()?.time ?: System.currentTimeMillis()),
    )

  fun hasProfileContentChanged(local: StoreProfile, cloud: StoreProfile): Boolean =
    local.storeName.trim() != cloud.storeName.trim() ||
      local.storeAddress.trim() != cloud.storeAddress.trim() ||
      local.phoneNumber.trim() != cloud.phoneNumber.trim() ||
      local.dlNumber.trim() != cloud.dlNumber.trim() ||
      local.gstin.trim() != cloud.gstin.trim() ||
      local.securityPin.trim() != cloud.securityPin.trim()

  fun MedicineEntity.toFirestoreCreateMap(uid: String): Map<String, Any> =
    mapOf(
      "userId" to uid,
      "brandName" to brandName.trim().take(120).ifBlank { "Medicine" },
      "saltComposition" to saltComposition.trim().take(240),
      "dosageForm" to dosageForm.trim().take(40).ifBlank { "Tablet" },
      "rackLocation" to rackLocation.trim().take(40),
      "batchNo" to batchNo.trim().take(40),
      "packQuantity" to packQuantity.coerceAtLeast(0).toLong(),
      "expiryMonthYear" to expiryMonthYear.trim().take(16),
      "mrp" to mrp.coerceAtLeast(0.0),
      "manufacturer" to manufacturer.trim().take(100),
      "category" to category.trim().take(60),
      "purchasePrice" to purchasePrice.coerceAtLeast(0.0),
      "gstPercent" to gstPercent.toLong(),
      "updatedAtMillis" to updatedAt.coerceAtLeast(0L),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  fun MedicineEntity.toFirestoreUpdateMap(): Map<String, Any> =
    mapOf(
      "brandName" to brandName.trim().take(120).ifBlank { "Medicine" },
      "saltComposition" to saltComposition.trim().take(240),
      "dosageForm" to dosageForm.trim().take(40).ifBlank { "Tablet" },
      "rackLocation" to rackLocation.trim().take(40),
      "batchNo" to batchNo.trim().take(40),
      "packQuantity" to packQuantity.coerceAtLeast(0).toLong(),
      "expiryMonthYear" to expiryMonthYear.trim().take(16),
      "mrp" to mrp.coerceAtLeast(0.0),
      "manufacturer" to manufacturer.trim().take(100),
      "category" to category.trim().take(60),
      "purchasePrice" to purchasePrice.coerceAtLeast(0.0),
      "gstPercent" to gstPercent.toLong(),
      "updatedAtMillis" to updatedAt.coerceAtLeast(0L),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  fun FirestoreMedicine.toLocalEntity(existingId: Long = 0L): MedicineEntity =
    MedicineEntity(
      id = existingId,
      brandName = brandName,
      saltComposition = saltComposition,
      dosageForm = dosageForm,
      rackLocation = rackLocation,
      batchNo = batchNo,
      packQuantity = packQuantity.toInt().coerceAtLeast(0),
      expiryMonthYear = expiryMonthYear,
      mrp = mrp.coerceAtLeast(0.0),
      updatedAt = updatedAtMillis.takeIf { it > 0L } ?: (updatedAt?.toDate()?.time ?: System.currentTimeMillis()),
      manufacturer = manufacturer,
      category = category,
      purchasePrice = purchasePrice.coerceAtLeast(0.0),
      gstPercent = gstPercent.toInt().takeIf { it == 5 || it == 12 } ?: 12,
    )

  fun hasMedicineContentChanged(local: MedicineEntity, cloud: FirestoreMedicine): Boolean =
    local.brandName != cloud.brandName ||
      local.saltComposition != cloud.saltComposition ||
      local.dosageForm != cloud.dosageForm ||
      local.rackLocation != cloud.rackLocation ||
      local.batchNo != cloud.batchNo ||
      local.packQuantity != cloud.packQuantity.toInt().coerceAtLeast(0) ||
      local.expiryMonthYear != cloud.expiryMonthYear ||
      abs(local.mrp - cloud.mrp) > 0.001 ||
      local.manufacturer != cloud.manufacturer ||
      local.category != cloud.category ||
      abs(local.purchasePrice - cloud.purchasePrice) > 0.001 ||
      local.gstPercent != cloud.gstPercent.toInt()

  fun SaleInvoiceEntity.toFirestoreCreateMap(
    uid: String,
    parsedItems: List<InvoiceItem>,
  ): Map<String, Any> {
    val itemMaps: List<Map<String, Any>> =
      parsedItems.map { item ->
        mapOf(
          "medicineId" to item.medicineId,
          "brandName" to item.brandName.take(120),
          "dosageForm" to item.dosageForm.take(40),
          "rackLocation" to item.rackLocation.take(40),
          "batchNo" to item.batchNo.take(40),
          "mrp" to item.mrp,
          "quantity" to item.quantity.toLong(),
          "lineTotal" to item.lineTotal,
        )
      }
    return mapOf(
      "userId" to uid,
      "invoiceNumber" to invoiceNumber.trim().take(60).ifBlank { "INV-${System.currentTimeMillis()}" },
      "customerName" to customerName.trim().take(120),
      "customerMobile" to customerMobile.trim().take(24),
      "items" to itemMaps,
      "subtotal" to subtotal.coerceAtLeast(0.0),
      "discountPercent" to discountPercent.coerceIn(0.0, 100.0),
      "discountAmount" to discountAmount.coerceAtLeast(0.0),
      "grandTotal" to grandTotal.coerceAtLeast(0.0),
      "createdByRole" to createdByRole.trim().take(20).ifBlank { "STAFF" },
      "createdAtMillis" to createdAt.coerceAtLeast(0L),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
  }

  fun FirestoreBill.toInvoiceItems(): List<InvoiceItem> =
    items.map { map ->
      InvoiceItem(
        medicineId = (map["medicineId"] as? Number)?.toLong() ?: 0L,
        brandName = map["brandName"] as? String ?: "",
        dosageForm = map["dosageForm"] as? String ?: "Tablet",
        rackLocation = map["rackLocation"] as? String ?: "",
        batchNo = map["batchNo"] as? String ?: "",
        mrp = (map["mrp"] as? Number)?.toDouble() ?: 0.0,
        quantity = (map["quantity"] as? Number)?.toInt() ?: 0,
        lineTotal = (map["lineTotal"] as? Number)?.toDouble() ?: 0.0,
      )
    }
}
