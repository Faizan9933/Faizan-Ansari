package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
@Entity(tableName = "medicines")
data class MedicineEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val brandName: String,
  val saltComposition: String,
  val dosageForm: String,
  val rackLocation: String,
  val batchNo: String,
  val packQuantity: Int,
  val expiryMonthYear: String,
  val mrp: Double,
  val updatedAt: Long = System.currentTimeMillis(),
  val manufacturer: String = "",
  val category: String = "",
  val purchasePrice: Double = 0.0,
  val gstPercent: Int = 12,
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "sale_invoices")
data class SaleInvoiceEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val invoiceNumber: String,
  val customerName: String,
  val customerMobile: String,
  val itemsJson: String,
  val subtotal: Double,
  val discountPercent: Double,
  val discountAmount: Double,
  val grandTotal: Double,
  val createdByRole: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "audit_logs")
data class AuditLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val actionType: String,
  val description: String,
  val role: String,
  val timestamp: Long = System.currentTimeMillis(),
)
