package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pinDataStore: DataStore<Preferences> by
  preferencesDataStore(
    name = "faizan_security_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
  )

data class PinConfig(
  val ownerPin: String = DEFAULT_OWNER_PIN,
  val staffPin: String = DEFAULT_STAFF_PIN,
  val legacyPinsReset: Boolean = false,
) {
  companion object {
    const val PIN_LENGTH = 6
    const val DEFAULT_OWNER_PIN = "123456"
    const val DEFAULT_STAFF_PIN = "000000"

    fun isValidPin(pin: String): Boolean =
      pin.length == PIN_LENGTH && pin.all(Char::isDigit)
  }
}

class PinPreferences(private val context: Context) {
  private val ownerPinKey = stringPreferencesKey("owner_pin")
  private val staffPinKey = stringPreferencesKey("staff_pin")
  private val legacyPinsResetKey = booleanPreferencesKey("legacy_pins_reset_v6")
  private val catalogVersionKey = intPreferencesKey("catalog_version")

  val pinConfig: Flow<PinConfig> =
    context.pinDataStore.data
      .catch { err ->
        if (err is IOException) emit(emptyPreferences()) else throw err
      }
      .map { prefs ->
        val rawOwner = prefs[ownerPinKey]
        val rawStaff = prefs[staffPinKey]
        val ownerValid = rawOwner != null && PinConfig.isValidPin(rawOwner)
        val staffValid = rawStaff != null && PinConfig.isValidPin(rawStaff)
        PinConfig(
          ownerPin = if (ownerValid) rawOwner!! else PinConfig.DEFAULT_OWNER_PIN,
          staffPin = if (staffValid) rawStaff!! else PinConfig.DEFAULT_STAFF_PIN,
          legacyPinsReset = prefs[legacyPinsResetKey] ?: false,
        )
      }

  suspend fun getPinConfigOnce(): PinConfig = pinConfig.first()

  suspend fun resetLegacyShortPinsIfNeeded(): Boolean {
    var wasReset = false
    context.pinDataStore.edit { prefs ->
      val rawOwner = prefs[ownerPinKey]
      val rawStaff = prefs[staffPinKey]
      val hasLegacyOwner = rawOwner != null && !PinConfig.isValidPin(rawOwner)
      val hasLegacyStaff = rawStaff != null && !PinConfig.isValidPin(rawStaff)
      if (hasLegacyOwner || hasLegacyStaff) {
        prefs.remove(ownerPinKey)
        prefs.remove(staffPinKey)
        prefs[legacyPinsResetKey] = true
        wasReset = true
      }
    }
    return wasReset
  }

  suspend fun updatePins(ownerPin: String, staffPin: String) {
    require(PinConfig.isValidPin(ownerPin)) { "Owner PIN must be ${PinConfig.PIN_LENGTH} digits" }
    require(PinConfig.isValidPin(staffPin)) { "Staff PIN must be ${PinConfig.PIN_LENGTH} digits" }
    context.pinDataStore.edit { prefs ->
      prefs[ownerPinKey] = ownerPin
      prefs[staffPinKey] = staffPin
      prefs[legacyPinsResetKey] = false
    }
  }

  suspend fun getCatalogVersion(): Int =
    runCatching { context.pinDataStore.data.first()[catalogVersionKey] ?: 1 }.getOrDefault(1)

  suspend fun setCatalogVersion(version: Int) {
    context.pinDataStore.edit { prefs ->
      prefs[catalogVersionKey] = version
    }
  }
}
