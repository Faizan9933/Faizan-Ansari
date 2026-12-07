package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
  val ownerPinUpdatedAt: Long = 0L,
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
  private val pinUpdatedAtKey = longPreferencesKey("owner_pin_updated_at")
  private val catalogVersionKey = intPreferencesKey("catalog_version")

  val pinConfig: Flow<PinConfig> =
    context.pinDataStore.data
      .catch { err ->
        if (err is IOException) emit(emptyPreferences()) else throw err
      }
      .map { prefs ->
        val rawOwner = prefs[ownerPinKey]
        val rawStaff = prefs[staffPinKey]
        PinConfig(
          ownerPin = if (rawOwner != null && PinConfig.isValidPin(rawOwner)) rawOwner else PinConfig.DEFAULT_OWNER_PIN,
          staffPin = if (rawStaff != null && PinConfig.isValidPin(rawStaff)) rawStaff else PinConfig.DEFAULT_STAFF_PIN,
          legacyPinsReset = prefs[legacyPinsResetKey] ?: false,
          ownerPinUpdatedAt = prefs[pinUpdatedAtKey] ?: 0L,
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
        prefs.remove(pinUpdatedAtKey)
        prefs[legacyPinsResetKey] = true
        wasReset = true
      }
    }
    return wasReset
  }

  suspend fun updatePins(
    ownerPin: String,
    staffPin: String,
    updatedAtMillis: Long = System.currentTimeMillis(),
  ) {
    require(PinConfig.isValidPin(ownerPin)) { "Owner PIN must be ${PinConfig.PIN_LENGTH} digits" }
    require(PinConfig.isValidPin(staffPin)) { "Staff PIN must be ${PinConfig.PIN_LENGTH} digits" }
    context.pinDataStore.edit { prefs ->
      prefs[ownerPinKey] = ownerPin
      prefs[staffPinKey] = staffPin
      prefs[legacyPinsResetKey] = false
      prefs[pinUpdatedAtKey] = updatedAtMillis
    }
  }

  suspend fun updateOwnerPin(
    ownerPin: String,
    updatedAtMillis: Long = System.currentTimeMillis(),
  ) {
    require(PinConfig.isValidPin(ownerPin)) { "Owner PIN must be ${PinConfig.PIN_LENGTH} digits" }
    context.pinDataStore.edit { prefs ->
      prefs[ownerPinKey] = ownerPin
      prefs[legacyPinsResetKey] = false
      prefs[pinUpdatedAtKey] = updatedAtMillis
    }
  }

  suspend fun applyCloudSecurityPin(
    cloudPin: String,
    cloudUpdatedAtMillis: Long,
  ) {
    if (!PinConfig.isValidPin(cloudPin)) return
    context.pinDataStore.edit { prefs ->
      prefs[ownerPinKey] = cloudPin
      val currentStaff = prefs[staffPinKey] ?: PinConfig.DEFAULT_STAFF_PIN
      if (currentStaff == cloudPin) {
        prefs[staffPinKey] = if (cloudPin == "999999") "888888" else "999999"
      }
      prefs[legacyPinsResetKey] = false
      prefs[pinUpdatedAtKey] = cloudUpdatedAtMillis
    }
  }

  suspend fun resetToDefaultsForAccountSwitch() {
    context.pinDataStore.edit { prefs ->
      prefs.remove(ownerPinKey)
      prefs.remove(staffPinKey)
      prefs.remove(pinUpdatedAtKey)
      prefs.remove(legacyPinsResetKey)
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
