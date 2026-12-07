package com.example.data.local

import java.util.Locale

object SeedData {
  const val SEED_BASELINE_MILLIS = 1_700_000_000_000L

  fun initialMedicines(now: Long = SEED_BASELINE_MILLIS): List<MedicineEntity> {
    val combined =
      SeedCatalogAtoD.items(now) +
        SeedCatalogEtoL.items(now) +
        SeedCatalogMtoR.items(now) +
        SeedCatalogStoZ.items(now)

    return combined
      .distinctBy { it.brandName.trim().lowercase(Locale.ROOT) }
      .sortedBy { it.brandName.lowercase(Locale.ROOT) }
  }
}
