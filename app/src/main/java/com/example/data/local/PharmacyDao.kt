package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PharmacyDao {
  @Query("SELECT * FROM medicines ORDER BY brandName COLLATE NOCASE ASC")
  fun observeMedicines(): Flow<List<MedicineEntity>>

  @Query("SELECT * FROM medicines ORDER BY brandName COLLATE NOCASE ASC")
  suspend fun getAllMedicinesOnce(): List<MedicineEntity>

  @Query("SELECT COUNT(*) FROM medicines")
  suspend fun countMedicines(): Int

  @Query("SELECT * FROM medicines WHERE id = :id LIMIT 1")
  suspend fun getMedicineById(id: Long): MedicineEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMedicine(medicine: MedicineEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMedicines(medicines: List<MedicineEntity>)

  @Update
  suspend fun updateMedicine(medicine: MedicineEntity)

  @Query("DELETE FROM medicines WHERE id = :id")
  suspend fun deleteMedicineById(id: Long)

  @Query("DELETE FROM medicines")
  suspend fun clearMedicines()

  @Query("SELECT * FROM sale_invoices ORDER BY createdAt DESC")
  fun observeInvoices(): Flow<List<SaleInvoiceEntity>>

  @Query("SELECT * FROM sale_invoices ORDER BY createdAt DESC")
  suspend fun getAllInvoicesOnce(): List<SaleInvoiceEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertInvoice(invoice: SaleInvoiceEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertInvoices(invoices: List<SaleInvoiceEntity>)

  @Query("DELETE FROM sale_invoices")
  suspend fun clearInvoices()

  @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
  fun observeAuditLogs(): Flow<List<AuditLogEntity>>

  @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
  suspend fun getAllAuditLogsOnce(): List<AuditLogEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAuditLog(log: AuditLogEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAuditLogs(logs: List<AuditLogEntity>)

  @Query("DELETE FROM audit_logs")
  suspend fun clearAuditLogs()

  @Transaction
  suspend fun completeSaleTransaction(
    deductions: Map<Long, Int>,
    invoice: SaleInvoiceEntity,
    auditLog: AuditLogEntity,
  ): Long {
    val now = System.currentTimeMillis()
    for ((medId, soldQty) in deductions) {
      val current = getMedicineById(medId)
        ?: throw IllegalStateException("Medicine #$medId no longer exists")
      if (current.packQuantity < soldQty) {
        throw IllegalStateException("Insufficient stock for ${current.brandName}")
      }
      updateMedicine(current.copy(packQuantity = current.packQuantity - soldQty, updatedAt = now))
    }
    val invoiceId = insertInvoice(invoice)
    insertAuditLog(auditLog)
    return invoiceId
  }

  @Transaction
  suspend fun restoreBackupTransaction(
    medicines: List<MedicineEntity>,
    invoices: List<SaleInvoiceEntity>,
    auditLogs: List<AuditLogEntity>,
    restoreAudit: AuditLogEntity,
  ) {
    clearMedicines()
    clearInvoices()
    clearAuditLogs()
    if (medicines.isNotEmpty()) insertMedicines(medicines)
    if (invoices.isNotEmpty()) insertInvoices(invoices)
    if (auditLogs.isNotEmpty()) insertAuditLogs(auditLogs)
    insertAuditLog(restoreAudit)
  }
}
