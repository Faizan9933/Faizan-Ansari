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
  SYRUP("Syrup", "Syp", listOf("syp", "syrup", "syrups", "liquid", "suspension", "gel")),
  INJECTION("Injection", "Inj", listOf("inj", "injection", "injections", "iv", "im", "vial")),
  SACHET("Sachet", "Sach", listOf("sach", "sachet", "sachets", "ors", "powder")),
  OINTMENT("Ointment", "Oint", listOf("oint", "ointment", "cream", "gel")),
  DROPS("Drops", "Drop", listOf("drop", "drops", "eye", "ear"));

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
data class PharmacyBackupPayload(
  val version: Int = 1,
  val exportedAt: Long,
  val ownerPin: String,
  val staffPin: String,
  val medicines: List<MedicineEntity>,
  val invoices: List<SaleInvoiceEntity>,
  val auditLogs: List<AuditLogEntity>,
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
