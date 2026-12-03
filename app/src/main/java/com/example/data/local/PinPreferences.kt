package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pinDataStore: DataStore<Preferences> by preferencesDataStore(name = "faizan_security_prefs")

data class PinConfig(
  val ownerPin: String = DEFAULT_OWNER_PIN,
  val staffPin: String = DEFAULT_STAFF_PIN,
) {
  companion object {
    const val DEFAULT_OWNER_PIN = "1234"
    const val DEFAULT_STAFF_PIN = "0000"
  }
}

class PinPreferences(private val context: Context) {
  private val ownerPinKey = stringPreferencesKey("owner_pin")
  private val staffPinKey = stringPreferencesKey("staff_pin")
  private val catalogVersionKey = intPreferencesKey("catalog_version")

  val pinConfig: Flow<PinConfig> =
    context.pinDataStore.data.map { prefs ->
      PinConfig(
        ownerPin = prefs[ownerPinKey] ?: PinConfig.DEFAULT_OWNER_PIN,
        staffPin = prefs[staffPinKey] ?: PinConfig.DEFAULT_STAFF_PIN,
      )
    }

  suspend fun getPinConfigOnce(): PinConfig = pinConfig.first()

  suspend fun updatePins(ownerPin: String, staffPin: String) {
    context.pinDataStore.edit { prefs ->
      prefs[ownerPinKey] = ownerPin
      prefs[staffPinKey] = staffPin
    }
  }

  suspend fun getCatalogVersion(): Int =
    context.pinDataStore.data.first()[catalogVersionKey] ?: 1

  suspend fun setCatalogVersion(version: Int) {
    context.pinDataStore.edit { prefs ->
      prefs[catalogVersionKey] = version
    }
  }
}
