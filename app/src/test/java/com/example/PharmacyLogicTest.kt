package com.example

import com.example.data.local.SaleInvoiceEntity
import com.example.data.local.SeedData
import com.example.data.model.ExpiryStatus
import com.example.data.model.InvoiceItem
import com.example.data.model.evaluateExpiryStatus
import com.example.data.model.formatInr
import com.example.data.model.matchesQuery
import com.example.util.InvoiceShareAndPrint
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PharmacyLogicTest {

  @Test
  fun seedDataHas20AlphabeticalMedicinesAndDosageSearchWorks() {
    val meds = SeedData.initialMedicines()
    assertEquals(45, meds.size)

    val sortedNames = meds.map { it.brandName }.sortedBy { it.lowercase() }
    assertEquals(sortedNames, meds.map { it.brandName })

    assertTrue(meds.any { it.matchesQuery("tabs") })
    assertTrue(meds.any { it.matchesQuery("injections") })
    assertTrue(meds.any { it.matchesQuery("syrup") })
    assertTrue(meds.any { it.matchesQuery("capsule") })
    assertTrue(meds.any { it.matchesQuery("sachet") })
    assertTrue(meds.any { it.matchesQuery("Rack A-1") })
    assertTrue(meds.any { it.matchesQuery("Paracetamol") })
  }

  @Test
  fun expiryStatusDetectsExpiredNearExpiryAndOk() {
    val dec2026 = Calendar.getInstance().apply {
      clear()
      set(2026, Calendar.DECEMBER, 3, 12, 0, 0)
    }.timeInMillis

    assertEquals(ExpiryStatus.EXPIRED, evaluateExpiryStatus("11/26", dec2026))
    assertEquals(ExpiryStatus.NEAR_EXPIRY, evaluateExpiryStatus("01/27", dec2026))
    assertEquals(ExpiryStatus.OK, evaluateExpiryStatus("09/28", dec2026))
  }

  @Test
  fun whatsAppReceiptFormatsStoreAndTotals() {
    val invoice = SaleInvoiceEntity(
      id = 1L,
      invoiceNumber = "FMS-20261203-001",
      customerName = "Rahul Sharma",
      customerMobile = "9876543210",
      itemsJson = "[]",
      subtotal = 100.0,
      discountPercent = 10.0,
      discountAmount = 10.0,
      grandTotal = 90.0,
      createdByRole = "STAFF",
      createdAt = 1796297214000L,
    )
    val items = listOf(
      InvoiceItem(
        medicineId = 1L,
        brandName = "Dolo 650",
        dosageForm = "Tablet",
        rackLocation = "Rack A-1",
        batchNo = "DOL8420",
        mrp = 50.0,
        quantity = 2,
        lineTotal = 100.0,
      )
    )
    val receipt = InvoiceShareAndPrint.formatWhatsAppReceipt(invoice, items)
    assertTrue(receipt.contains("FAIZAN MEDICAL STORE"))
    assertTrue(receipt.contains("Dolo 650"))
    assertTrue(receipt.contains("Rahul Sharma"))
    assertTrue(formatInr(90.0).contains("90"))
  }
}
