package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.StoreProfile
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.storeProfileDataStore: DataStore<Preferences> by
  preferencesDataStore(
    name = "fa_pharmax_store_profile_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
  )

class StoreProfilePreferences(private val context: Context) {
  private val storeNameKey = stringPreferencesKey("store_name")
  private val storeAddressKey = stringPreferencesKey("store_address")
  private val phoneNumberKey = stringPreferencesKey("phone_number")
  private val dlNumberKey = stringPreferencesKey("dl_number")
  private val gstinKey = stringPreferencesKey("gstin")
  private val securityPinKey = stringPreferencesKey("security_pin")
  private val updatedAtKey = longPreferencesKey("updated_at")
  private val lastSyncedUidKey = stringPreferencesKey("last_synced_uid")

  val storeProfile: Flow<StoreProfile> =
    context.storeProfileDataStore.data
      .catch { err ->
        if (err is IOException) emit(emptyPreferences()) else throw err
      }
      .map { prefs -> prefs.toStoreProfile() }

  suspend fun getStoreProfileOnce(): StoreProfile = storeProfile.first()

  suspend fun getLastSyncedUid(): String =
    runCatching { context.storeProfileDataStore.data.first()[lastSyncedUidKey].orEmpty() }.getOrDefault("")

  suspend fun setLastSyncedUid(uid: String) {
    context.storeProfileDataStore.edit { prefs ->
      prefs[lastSyncedUidKey] = uid
    }
  }

  suspend fun saveStoreProfile(profile: StoreProfile, syncedUid: String? = null) {
    context.storeProfileDataStore.edit { prefs ->
      prefs[storeNameKey] = profile.storeName.trim()
      prefs[storeAddressKey] = profile.storeAddress.trim()
      prefs[phoneNumberKey] = profile.phoneNumber.trim()
      prefs[dlNumberKey] = profile.dlNumber.trim()
      prefs[gstinKey] = profile.gstin.trim()
      if (profile.securityPin.isNotBlank()) {
        prefs[securityPinKey] = profile.securityPin.trim().take(6)
      }
      prefs[updatedAtKey] = profile.updatedAt
      if (syncedUid != null) {
        prefs[lastSyncedUidKey] = syncedUid
      }
    }
  }

  suspend fun saveSecurityPinOnly(pin: String, updatedAt: Long, syncedUid: String? = null) {
    context.storeProfileDataStore.edit { prefs ->
      prefs[securityPinKey] = pin.trim().take(6)
      val prevUpdated = prefs[updatedAtKey] ?: 0L
      if (updatedAt > prevUpdated) {
        prefs[updatedAtKey] = updatedAt
      }
      if (syncedUid != null) {
        prefs[lastSyncedUidKey] = syncedUid
      }
    }
  }

  suspend fun clearStoreProfile(newSyncedUid: String? = null) {
    context.storeProfileDataStore.edit { prefs ->
      prefs.remove(storeNameKey)
      prefs.remove(storeAddressKey)
      prefs.remove(phoneNumberKey)
      prefs.remove(dlNumberKey)
      prefs.remove(gstinKey)
      prefs.remove(securityPinKey)
      prefs.remove(updatedAtKey)
      if (newSyncedUid != null) {
        prefs[lastSyncedUidKey] = newSyncedUid
      }
    }
  }

  private fun Preferences.toStoreProfile(): StoreProfile =
    StoreProfile(
      storeName = this[storeNameKey].orEmpty(),
      storeAddress = this[storeAddressKey].orEmpty(),
      phoneNumber = this[phoneNumberKey].orEmpty(),
      dlNumber = this[dlNumberKey].orEmpty(),
      gstin = this[gstinKey].orEmpty(),
      securityPin = this[securityPinKey].orEmpty(),
      updatedAt = this[updatedAtKey] ?: 0L,
    )
}
