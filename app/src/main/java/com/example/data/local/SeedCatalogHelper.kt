package com.example.data.local

import kotlin.math.abs
import kotlin.math.roundToInt

internal object SeedCatalogHelper {
  private val expMonths = listOf("03/27", "05/27", "07/27", "09/27", "11/27", "02/28", "04/28", "06/28", "08/28", "10/28", "12/28")

  fun m(
    brand: String,
    salt: String,
    mfr: String,
    cat: String,
    form: String,
    mrp: Double,
    gst: Int = 12,
    rackSlot: Int = 1,
    now: Long = SeedData.SEED_BASELINE_MILLIS,
  ): MedicineEntity {
    val cleanBrand = brand.trim()
    val firstLetter = cleanBrand.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: 'A'
    val hash = abs(cleanBrand.hashCode())
    val slot = ((rackSlot - 1).coerceIn(0, 3) + (hash % 4)) % 4 + 1
    val rack = "Rack $firstLetter$slot"
    val batchPrefix = cleanBrand.filter { it.isLetter() }.uppercase().take(3).padEnd(3, 'X')
    val batchNum = 1000 + (hash % 8999)
    val qty = 20 + (hash % 31) // 20..50
    val expiry = expMonths[hash % expMonths.size]
    val marginFactor = if (gst == 5) 0.78 else 0.76
    val purchase = ((mrp * marginFactor) * 100.0).roundToInt() / 100.0
    return MedicineEntity(
      brandName = cleanBrand,
      saltComposition = salt.trim(),
      dosageForm = form,
      rackLocation = rack,
      batchNo = "$batchPrefix$batchNum",
      packQuantity = qty,
      expiryMonthYear = expiry,
      mrp = mrp,
      updatedAt = now,
      manufacturer = mfr.trim(),
      category = cat,
      purchasePrice = purchase,
      gstPercent = gst,
    )
  }
}
