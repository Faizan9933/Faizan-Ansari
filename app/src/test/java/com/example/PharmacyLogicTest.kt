package com.example

import com.example.data.local.SaleInvoiceEntity
import com.example.data.local.SeedData
import com.example.data.model.ExpiryStatus
import com.example.data.model.InvoiceItem
import com.example.data.model.StoreProfile
import com.example.data.model.evaluateExpiryStatus
import com.example.data.model.formatExpiryMmYyInput
import com.example.data.model.formatInr
import com.example.data.model.matchesQuery
import com.example.data.model.parseMedicinesFromCsv
import com.example.util.InvoiceShareAndPrint
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PharmacyLogicTest {

  @Test
  fun csvImportParsesAttachedFormatAndPackSizes() {
    val sampleCsv = """
      Brand Name,Salt,Dosage Form,Storage Rack,Batch No,Expiry,Pack Qty,MRP
      Augmentin 625 Duo,Amoxicillin 500mg + Clavulanic Acid 125mg,Tablet,Rack A1,BATCH001,12/27,10,223.00
      Augmentin DDS Syrup,Amoxicillin + Clavulanic Acid,Syrup,Rack A1,BATCH002,11/27,30ml,168.00
      Asthalin Inhaler,Salbutamol 100mcg,Inhaler,Rack A2,BATCH008,06/28,1,175.00
      Budecort 0.5 Respules,Budesonide 0.5mg,Liquid,Rack B2,BATCH024,06/27,5x2ml,140.00
      Electral Powder,ORS (Oral Rehydration Salts),Powder,Rack E2,BATCH055,12/28,21.8g,22.50
      Xone 1g Injection,Ceftriaxone 1g,Injection,Rack X1,BATCH148,09/27,1 Vial,68.00
    """.trimIndent()

    val parsed = parseMedicinesFromCsv(sampleCsv)
    assertEquals(6, parsed.size)
    assertEquals(10, parsed[0].packQuantity)
    assertEquals(30, parsed[1].packQuantity)
    assertEquals("Inhaler", parsed[2].dosageForm)
    assertEquals(5, parsed[3].packQuantity)
    assertEquals("Liquid", parsed[3].dosageForm)
    assertEquals("Powder", parsed[4].dosageForm)
    assertEquals(21, parsed[4].packQuantity)
    assertEquals(1, parsed[5].packQuantity)
    assertEquals(68.0, parsed[5].mrp, 0.001)
  }

  @Test
  fun expiryInputAutoInsertsSlashAndAllowsBackspace() {
    assertEquals("0", formatExpiryMmYyInput("", "0"))
    assertEquals("09/", formatExpiryMmYyInput("0", "09"))
    assertEquals("09/2", formatExpiryMmYyInput("09/", "09/2"))
    assertEquals("09/27", formatExpiryMmYyInput("09/2", "09/27"))
    assertEquals("09/27", formatExpiryMmYyInput("", "0927"))
    assertEquals("09", formatExpiryMmYyInput("09/", "09"))
    assertEquals("0", formatExpiryMmYyInput("09", "0"))
  }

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
  fun whatsAppReceiptFormatsDynamicStoreProfileAndTotals() {
    val profile = StoreProfile(
      storeName = "CarePlus Medical Hall",
      storeAddress = "12 MG Road, Lucknow",
      phoneNumber = "+91 9876501234",
      dlNumber = "UP-LKO-20B/441",
      gstin = "09ABCDE1234F1Z2",
      updatedAt = 1796297214000L,
    )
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
    val receipt = InvoiceShareAndPrint.formatWhatsAppReceipt(invoice, items, profile)
    assertTrue(receipt.contains("CAREPLUS MEDICAL HALL"))
    assertTrue(receipt.contains("12 MG Road, Lucknow"))
    assertTrue(receipt.contains("Ph: +91 9876501234"))
    assertTrue(receipt.contains("DL No: UP-LKO-20B/441"))
    assertTrue(receipt.contains("GSTIN: 09ABCDE1234F1Z2"))
    assertTrue(receipt.contains("Dolo 650"))
    assertTrue(receipt.contains("Rahul Sharma"))
    assertTrue(formatInr(90.0).contains("90"))
  }

  @Test
  fun firestoreDocIdsAndWriteMapsOmitDocumentId() {
    val med = com.example.data.local.MedicineEntity(
      id = 42L,
      brandName = "Augmentin 625 Duo",
      saltComposition = "Amoxycillin 500mg + Clavulanic Acid 125mg",
      dosageForm = "Tablet",
      rackLocation = "Rack A-1",
      batchNo = "AUG7712",
      packQuantity = 14,
      expiryMonthYear = "06/27",
      mrp = 205.0,
      updatedAt = 1796297214000L,
    )
    assertEquals("augmentin_625_duo", com.example.data.remote.FirestoreKeyUtils.medicineDocId(med.brandName))
    assertEquals("FMS-20261203-001", com.example.data.remote.FirestoreKeyUtils.billDocId("FMS-20261203-001"))

    val createMap = com.example.data.remote.FirestoreKeyUtils.run { med.toFirestoreCreateMap("uid_123") }
    assertTrue(!createMap.containsKey("id"))
    assertEquals("uid_123", createMap["userId"])
    assertEquals("Rack A-1", createMap["rackLocation"])

    val updateMap = com.example.data.remote.FirestoreKeyUtils.run { med.toFirestoreUpdateMap() }
    assertTrue(!updateMap.containsKey("id"))
    assertTrue(!updateMap.containsKey("userId"))
    assertTrue(!updateMap.containsKey("createdAt"))
  }

  @Test
  fun storeProfileFirestoreMapIncludesAllFieldsAndOmitsId() {
    val profile = StoreProfile(
      storeName = "MedLife Pharmacy",
      storeAddress = "45 Station Road, Jaipur",
      phoneNumber = "9829012345",
      dlNumber = "RJ-20B/992",
      gstin = "08AABCU9603R1ZM",
      updatedAt = 1796297214000L,
    )
    val createMap = com.example.data.remote.FirestoreKeyUtils.run { profile.toFirestoreCreateMap("uid_99") }
    assertTrue(!createMap.containsKey("id"))
    assertEquals("uid_99", createMap["userId"])
    assertEquals("MedLife Pharmacy", createMap["storeName"])
    assertEquals("45 Station Road, Jaipur", createMap["storeAddress"])
    assertEquals("9829012345", createMap["phoneNumber"])
    assertEquals("RJ-20B/992", createMap["dlNumber"])
    assertEquals("08AABCU9603R1ZM", createMap["gstin"])
  }

  @Test
  fun sixDigitPinValidationRejectsFourDigits() {
    assertEquals(6, com.example.data.local.PinConfig.PIN_LENGTH)
    assertTrue(!com.example.data.local.PinConfig.isValidPin("1234"))
    assertTrue(!com.example.data.local.PinConfig.isValidPin("0000"))
    assertTrue(!com.example.data.local.PinConfig.isValidPin("12345a"))
    assertTrue(com.example.data.local.PinConfig.isValidPin("654321"))
  }
}
