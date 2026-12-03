package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.MedicineEntity
import com.example.data.local.SaleInvoiceEntity
import com.example.data.model.InvoiceItem
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import kotlin.math.abs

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

  fun MedicineEntity.toFirestoreCreateMap(uid: String): Map<String, Any> =
    mapOf(
      "userId" to uid,
      "brandName" to brandName.trim().take(120),
      "saltComposition" to saltComposition.trim().take(240),
      "dosageForm" to dosageForm.trim().take(40),
      "rackLocation" to rackLocation.trim().take(40),
      "batchNo" to batchNo.trim().take(40),
      "packQuantity" to packQuantity.coerceAtLeast(0).toLong(),
      "expiryMonthYear" to expiryMonthYear.trim().take(16),
      "mrp" to mrp.coerceAtLeast(0.0),
      "updatedAtMillis" to updatedAt,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  fun MedicineEntity.toFirestoreUpdateMap(): Map<String, Any> =
    mapOf(
      "brandName" to brandName.trim().take(120),
      "saltComposition" to saltComposition.trim().take(240),
      "dosageForm" to dosageForm.trim().take(40),
      "rackLocation" to rackLocation.trim().take(40),
      "batchNo" to batchNo.trim().take(40),
      "packQuantity" to packQuantity.coerceAtLeast(0).toLong(),
      "expiryMonthYear" to expiryMonthYear.trim().take(16),
      "mrp" to mrp.coerceAtLeast(0.0),
      "updatedAtMillis" to updatedAt,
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
    )

  fun hasMedicineContentChanged(local: MedicineEntity, cloud: FirestoreMedicine): Boolean =
    local.brandName != cloud.brandName ||
      local.saltComposition != cloud.saltComposition ||
      local.dosageForm != cloud.dosageForm ||
      local.rackLocation != cloud.rackLocation ||
      local.batchNo != cloud.batchNo ||
      local.packQuantity != cloud.packQuantity.toInt().coerceAtLeast(0) ||
      local.expiryMonthYear != cloud.expiryMonthYear ||
      abs(local.mrp - cloud.mrp) > 0.001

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
      "invoiceNumber" to invoiceNumber.trim().take(60),
      "customerName" to customerName.trim().take(120),
      "customerMobile" to customerMobile.trim().take(24),
      "items" to itemMaps,
      "subtotal" to subtotal,
      "discountPercent" to discountPercent,
      "discountAmount" to discountAmount,
      "grandTotal" to grandTotal,
      "createdByRole" to createdByRole.trim().take(20),
      "createdAtMillis" to createdAt,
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
