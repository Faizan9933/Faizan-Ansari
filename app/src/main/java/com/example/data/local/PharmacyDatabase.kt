package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [MedicineEntity::class, SaleInvoiceEntity::class, AuditLogEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class PharmacyDatabase : RoomDatabase() {
  abstract fun pharmacyDao(): PharmacyDao

  companion object {
    @Volatile private var instance: PharmacyDatabase? = null

    fun getInstance(context: Context): PharmacyDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                PharmacyDatabase::class.java,
                "faizan_pharmacy.db",
              )
              .fallbackToDestructiveMigration()
              .build()
              .also { instance = it }
        }
  }
}
