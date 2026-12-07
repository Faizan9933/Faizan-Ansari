package com.example.data.model

import com.example.data.local.AuditLogEntity
import com.example.data.local.MedicineEntity
import com.example.data.local.SaleInvoiceEntity
import com.squareup.moshi.JsonClass
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class UserRole(val displayName: String, val badgeLabel: String) {
  OWNER("Owner Mode", "OWNER"),
  STAFF("Staff Counter", "STAFF"),
}

enum class DosageForm(val label: String, val shortCode: String, val searchAliases: List<String>) {
  TABLET("Tablet", "Tab", listOf("tab", "tabs", "tablet", "tablets")),
  CAPSULE("Capsule", "Cap", listOf("cap", "caps", "capsule", "capsules")),
  SYRUP("Syrup", "Syp", listOf("syp", "syrup", "syrups", "suspension", "gel")),
  INJECTION("Injection", "Inj", listOf("inj", "injection", "injections", "iv", "im", "vial")),
  SACHET("Sachet", "Sach", listOf("sach", "sachet", "sachets", "ors")),
  OINTMENT("Ointment", "Oint", listOf("oint", "ointment", "cream", "gel")),
  DROPS("Drops", "Drop", listOf("drop", "drops", "eye", "ear")),
  INHALER("Inhaler", "Inh", listOf("inh", "inhaler", "inhalers", "puff")),
  LIQUID("Liquid", "Liq", listOf("liq", "liquid", "liquids", "gargle", "respules", "solution", "shampoo")),
  POWDER("Powder", "Pwd", listOf("pwd", "powder", "powders", "churna", "ors"));

  companion object {
    fun fromLabel(label: String): DosageForm =
      entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) } ?: TABLET
  }
}

enum class ExpiryStatus {
  EXPIRED,
  NEAR_EXPIRY,
  OK,
}

enum class StockStatus {
  OUT_OF_STOCK,
  LOW_STOCK,
  IN_STOCK,
}

@JsonClass(generateAdapter = true)
data class InvoiceItem(
  val medicineId: Long,
  val brandName: String,
  val dosageForm: String,
  val rackLocation: String,
  val batchNo: String,
  val mrp: Double,
  val quantity: Int,
  val lineTotal: Double,
)

@JsonClass(generateAdapter = true)
data class StoreProfile(
  val storeName: String = "",
  val storeAddress: String = "",
  val phoneNumber: String = "",
  val dlNumber: String = "",
  val gstin: String = "",
  val updatedAt: Long = 0L,
) {
  val isConfigured: Boolean
    get() = storeName.isNotBlank()

  fun displayStoreName(): String = storeName.trim().ifBlank { "My Medical Store" }
}

@JsonClass(generateAdapter = true)
data class PharmacyBackupPayload(
  val version: Int = 1,
  val exportedAt: Long,
  val ownerPin: String,
  val staffPin: String,
  val medicines: List<MedicineEntity>,
  val invoices: List<SaleInvoiceEntity>,
  val auditLogs: List<AuditLogEntity>,
  val storeProfile: StoreProfile? = null,
)

data class CartItem(
  val medicine: MedicineEntity,
  val quantity: Int,
) {
  val lineTotal: Double
    get() = medicine.mrp * quantity
}

fun MedicineEntity.stockStatus(): StockStatus =
  when {
    packQuantity <= 0 -> StockStatus.OUT_OF_STOCK
    packQuantity <= 5 -> StockStatus.LOW_STOCK
    else -> StockStatus.IN_STOCK
  }

fun MedicineEntity.expiryStatus(nowMillis: Long = System.currentTimeMillis()): ExpiryStatus =
  evaluateExpiryStatus(expiryMonthYear, nowMillis)

fun evaluateExpiryStatus(expiryMmYy: String, nowMillis: Long = System.currentTimeMillis()): ExpiryStatus {
  val parts = expiryMmYy.trim().split("/")
  if (parts.size != 2) return ExpiryStatus.OK
  val month = parts[0].toIntOrNull() ?: return ExpiryStatus.OK
  val yearShort = parts[1].toIntOrNull() ?: return ExpiryStatus.OK
  if (month !in 1..12) return ExpiryStatus.OK
  val fullYear = 2000 + yearShort

  val expiryCal = Calendar.getInstance().apply {
    clear()
    set(Calendar.YEAR, fullYear)
    set(Calendar.MONTH, month - 1)
    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
    set(Calendar.HOUR_OF_DAY, 23)
    set(Calendar.MINUTE, 59)
    set(Calendar.SECOND, 59)
  }

  val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
  if (expiryCal.timeInMillis < nowCal.timeInMillis) {
    return ExpiryStatus.EXPIRED
  }

  val ninetyDaysLater = Calendar.getInstance().apply {
    timeInMillis = nowMillis
    add(Calendar.DAY_OF_YEAR, 90)
  }
  return if (expiryCal.timeInMillis <= ninetyDaysLater.timeInMillis) {
    ExpiryStatus.NEAR_EXPIRY
  } else {
    ExpiryStatus.OK
  }
}

fun isValidExpiryMmYy(input: String): Boolean {
  val regex = Regex("^(0[1-9]|1[0-2])/([0-9]{2})$")
  return regex.matches(input.trim())
}

fun formatExpiryMmYyInput(previous: String, incoming: String): String {
  val isDeleting = incoming.length < previous.length
  val digits = incoming.filter(Char::isDigit).take(4)
  return when {
    digits.length > 2 -> "${digits.take(2)}/${digits.drop(2)}"
    digits.length == 2 -> if (isDeleting) digits else "$digits/"
    else -> digits
  }
}

fun MedicineEntity.matchesQuery(rawQuery: String): Boolean {
  val q = rawQuery.trim().lowercase(Locale.ROOT)
  if (q.isEmpty()) return true
  val form = DosageForm.fromLabel(dosageForm)
  val formAliasMatch = form.searchAliases.any { alias -> alias.contains(q) || q.contains(alias) && q.length >= 3 }
  return brandName.lowercase(Locale.ROOT).contains(q) ||
    saltComposition.lowercase(Locale.ROOT).contains(q) ||
    rackLocation.lowercase(Locale.ROOT).contains(q) ||
    batchNo.lowercase(Locale.ROOT).contains(q) ||
    dosageForm.lowercase(Locale.ROOT).contains(q) ||
    formAliasMatch
}

fun formatInr(amount: Double): String {
  val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
  formatter.maximumFractionDigits = 2
  formatter.minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
  return formatter.format(amount)
}

fun formatDateTime(millis: Long): String {
  val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
  return sdf.format(Date(millis))
}

fun formatShortDate(millis: Long): String {
  val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
  return sdf.format(Date(millis))
}

fun isSameDay(millisA: Long, millisB: Long = System.currentTimeMillis()): Boolean {
  val calA = Calendar.getInstance().apply { timeInMillis = millisA }
  val calB = Calendar.getInstance().apply { timeInMillis = millisB }
  return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
    calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}

fun parseCsvRow(line: String): List<String> {
  val result = mutableListOf<String>()
  val current = StringBuilder()
  var inQuotes = false
  var i = 0
  while (i < line.length) {
    val ch = line[i]
    when {
      ch == '"' -> {
        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
          current.append('"')
          i++
        } else {
          inQuotes = !inQuotes
        }
      }
      ch == ',' && !inQuotes -> {
        result.add(current.toString().trim())
        current.clear()
      }
      else -> current.append(ch)
    }
    i++
  }
  result.add(current.toString().trim())
  return result
}

fun parsePackQuantityInt(rawQty: String): Int {
  val trimmed = rawQty.trim()
  if (trimmed.isEmpty()) return 1
  trimmed.toIntOrNull()?.let { return it.coerceAtLeast(0) }
  val leadingDigits = Regex("^(\\d+)").find(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()
  return leadingDigits?.coerceAtLeast(0) ?: 1
}

fun parseMedicinesFromCsv(csvText: String, now: Long = System.currentTimeMillis()): List<MedicineEntity> {
  val cleaned = csvText.removePrefix("\uFEFF")
  val lines = cleaned.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
  if (lines.isEmpty()) return emptyList()

  val firstCols = parseCsvRow(lines.first())
  val lowerCols = firstCols.map { it.lowercase(Locale.ROOT) }
  val hasHeader = lowerCols.any { it.contains("brand") || it.contains("salt") || it.contains("mrp") }

  val brandIdx = lowerCols.indexOfFirst { it.contains("brand") || it.contains("name") }.takeIf { it >= 0 } ?: 0
  val saltIdx = lowerCols.indexOfFirst { it.contains("salt") || it.contains("composition") }.takeIf { it >= 0 } ?: 1
  val formIdx = lowerCols.indexOfFirst { it.contains("dosage") || it.contains("form") }.takeIf { it >= 0 } ?: 2
  val rackIdx = lowerCols.indexOfFirst { it.contains("rack") || it.contains("shelf") }.takeIf { it >= 0 } ?: 3
  val batchIdx = lowerCols.indexOfFirst { it.contains("batch") }.takeIf { it >= 0 } ?: 4
  val expiryIdx = lowerCols.indexOfFirst { it.contains("expiry") || it.contains("exp") }.takeIf { it >= 0 } ?: 5
  val qtyIdx = lowerCols.indexOfFirst { it.contains("qty") || it.contains("pack") || it.contains("quantity") }.takeIf { it >= 0 } ?: 6
  val mrpIdx = lowerCols.indexOfFirst { it.contains("mrp") || it.contains("price") }.takeIf { it >= 0 } ?: 7

  val dataLines = if (hasHeader) lines.drop(1) else lines
  val parsed = mutableListOf<MedicineEntity>()

  for (line in dataLines) {
    val cols = parseCsvRow(line)
    val brand = cols.getOrNull(brandIdx)?.trim().orEmpty()
    if (brand.isEmpty()) continue

    val salt = cols.getOrNull(saltIdx)?.trim().orEmpty().ifEmpty { "Standard Composition" }
    val rawForm = cols.getOrNull(formIdx)?.trim().orEmpty()
    val dosageForm = if (rawForm.isNotEmpty()) DosageForm.fromLabel(rawForm).let {
      if (it == DosageForm.TABLET && !rawForm.equals("Tablet", ignoreCase = true) && !rawForm.equals("Tab", ignoreCase = true)) {
        rawForm.replaceFirstChar { ch -> ch.uppercaseChar() }
      } else {
        it.label
      }
    } else DosageForm.TABLET.label

    val rack = cols.getOrNull(rackIdx)?.trim().orEmpty().ifEmpty { "Rack A-1" }
    val batch = cols.getOrNull(batchIdx)?.trim().orEmpty().ifEmpty { "BATCH01" }
    val expiry = cols.getOrNull(expiryIdx)?.trim().orEmpty().ifEmpty { "12/27" }
    val qty = parsePackQuantityInt(cols.getOrNull(qtyIdx).orEmpty())
    val mrpRaw = cols.getOrNull(mrpIdx).orEmpty().replace("₹", "").replace(",", "").trim()
    val mrp = mrpRaw.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    parsed.add(
      MedicineEntity(
        brandName = brand,
        saltComposition = salt,
        dosageForm = dosageForm,
        rackLocation = rack,
        batchNo = batch,
        packQuantity = qty,
        expiryMonthYear = expiry,
        mrp = mrp,
        updatedAt = now,
      )
    )
  }
  return parsed
}
