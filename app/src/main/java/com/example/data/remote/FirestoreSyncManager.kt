package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.local.MedicineEntity
import com.example.data.local.PharmacyDao
import com.example.data.local.SaleInvoiceEntity
import com.example.data.local.StoreProfilePreferences
import com.example.data.model.InvoiceItem
import com.example.data.model.StoreProfile
import com.example.data.remote.FirestoreKeyUtils.hasMedicineContentChanged
import com.example.data.remote.FirestoreKeyUtils.hasProfileContentChanged
import com.example.data.remote.FirestoreKeyUtils.toFirestoreCreateMap
import com.example.data.remote.FirestoreKeyUtils.toFirestoreUpdateMap
import com.example.data.remote.FirestoreKeyUtils.toInvoiceItems
import com.example.data.remote.FirestoreKeyUtils.toLocalEntity
import com.example.data.remote.FirestoreKeyUtils.toLocalProfile
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.util.Collections
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface CloudSyncState {
  data object SignedOut : CloudSyncState

  data object Syncing : CloudSyncState

  data class Synced(
    val lastSyncedAt: Long,
    val syncedMedicines: Int,
    val syncedBills: Int,
  ) : CloudSyncState

  data class Error(val message: String) : CloudSyncState
}

class FirestoreSyncManager(
  private val appContext: Context,
  private val dao: PharmacyDao,
  private val storeProfilePrefs: StoreProfilePreferences,
  private val serializeItems: (List<InvoiceItem>) -> String,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val syncMutex = Mutex()
  private var activeListenersJob: Job? = null
  private var activeUid: String? = null

  private val knownMedicineDocIds = Collections.synchronizedSet(mutableSetOf<String>())
  private val knownBillDocIds = Collections.synchronizedSet(mutableSetOf<String>())
  @Volatile private var hasProfileDocInCloud: Boolean = false

  private val _syncState = MutableStateFlow<CloudSyncState>(CloudSyncState.SignedOut)
  val syncState: StateFlow<CloudSyncState> = _syncState.asStateFlow()

  private val _profilePromptRequiredForUid = MutableStateFlow<String?>(null)
  val profilePromptRequiredForUid: StateFlow<String?> = _profilePromptRequiredForUid.asStateFlow()

  private fun safeFirestore(): FirebaseFirestore? = FirebaseSafeInitializer.safeFirestore(appContext)

  private fun profileDocRef(db: FirebaseFirestore, uid: String) =
    db.collection("users").document(uid).collection("profile").document(FirestoreKeyUtils.STORE_PROFILE_DOC_ID)

  private fun medicinesRef(db: FirebaseFirestore, uid: String) =
    db.collection("users").document(uid).collection("medicines")

  private fun billsRef(db: FirebaseFirestore, uid: String) =
    db.collection("users").document(uid).collection("bills")

  private fun currentUidOrNull(): String? =
    runCatching {
      FirebaseSafeInitializer.safeAuth(appContext)?.currentUser?.uid?.takeIf { it.isNotBlank() }
    }.getOrNull()

  fun dismissProfilePrompt() {
    _profilePromptRequiredForUid.value = null
  }

  suspend fun startSync(uid: String) {
    if (uid.isBlank()) return
    val db = safeFirestore()
    if (db == null) {
      _syncState.value = CloudSyncState.Error("Cloud Firestore unavailable; running offline")
      return
    }
    if (activeUid == uid && activeListenersJob?.isActive == true) {
      syncOnce(uid)
      return
    }
    stopSync()
    activeUid = uid
    syncOnce(uid)
    startRealtimeListeners(db, uid)
  }

  suspend fun stopSync() {
    withContext(NonCancellable) {
      val job = activeListenersJob
      activeListenersJob = null
      activeUid = null
      hasProfileDocInCloud = false
      _profilePromptRequiredForUid.value = null
      if (job != null) {
        runCatching { job.cancelAndJoin() }
      }
      knownMedicineDocIds.clear()
      knownBillDocIds.clear()
      _syncState.value = CloudSyncState.SignedOut
    }
  }

  suspend fun syncOnce(uidOverride: String? = null): Result<Unit> {
    val uid = uidOverride ?: currentUidOrNull()
      ?: return Result.failure(IllegalStateException("Sign in first to sync with Firestore"))
    val db = safeFirestore()
      ?: return Result.failure(IllegalStateException("Cloud Firestore unavailable; running offline"))

    _syncState.value = CloudSyncState.Syncing
    return try {
      syncMutex.withLock {
        // 1. Sync users/{uid}/profile/store
        val profilePath = "users/$uid/profile/${FirestoreKeyUtils.STORE_PROFILE_DOC_ID}"
        val profileSnapshot =
          try {
            profileDocRef(db, uid).get().await()
          } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, profilePath)
          }

        val lastSyncedUid = storeProfilePrefs.getLastSyncedUid()
        val localProfile = storeProfilePrefs.getStoreProfileOnce()
        val cloudProfileObj =
          if (profileSnapshot.exists()) {
            profileSnapshot.toObject(
              FirestoreStoreProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else {
            null
          }
        val cloudProfile = cloudProfileObj?.toLocalProfile()
        hasProfileDocInCloud = cloudProfile != null && cloudProfile.isConfigured

        if (cloudProfile != null && cloudProfile.isConfigured) {
          val switchedUser = lastSyncedUid.isNotBlank() && lastSyncedUid != uid
          if (switchedUser || !localProfile.isConfigured || cloudProfile.updatedAt >= localProfile.updatedAt) {
            if (switchedUser || hasProfileContentChanged(localProfile, cloudProfile)) {
              storeProfilePrefs.saveStoreProfile(cloudProfile, syncedUid = uid)
            } else {
              storeProfilePrefs.setLastSyncedUid(uid)
            }
          } else if (hasProfileContentChanged(localProfile, cloudProfile)) {
            pushProfileInternal(db, uid, localProfile)
            storeProfilePrefs.setLastSyncedUid(uid)
          } else {
            storeProfilePrefs.setLastSyncedUid(uid)
          }
          _profilePromptRequiredForUid.value = null
        } else {
          val switchedUser = lastSyncedUid.isNotBlank() && lastSyncedUid != uid
          if (switchedUser) {
            storeProfilePrefs.clearStoreProfile(newSyncedUid = uid)
            _profilePromptRequiredForUid.value = uid
          } else if (localProfile.isConfigured) {
            pushProfileInternal(db, uid, localProfile)
            storeProfilePrefs.setLastSyncedUid(uid)
            _profilePromptRequiredForUid.value = null
          } else {
            storeProfilePrefs.setLastSyncedUid(uid)
            _profilePromptRequiredForUid.value = uid
          }
        }

        // 2. Sync users/{uid}/medicines
        val medPath = "users/$uid/medicines"
        val medSnapshot =
          try {
            medicinesRef(db, uid).get().await()
          } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, medPath)
          }

        val cloudMeds =
          medSnapshot.documents.mapNotNull { doc ->
            doc.toObject(
              FirestoreMedicine::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }
        knownMedicineDocIds.clear()
        knownMedicineDocIds.addAll(cloudMeds.mapNotNull { it.id.takeIf(String::isNotBlank) })

        val cloudByDocId = cloudMeds.associateBy { it.id }
        val cloudByBrand = cloudMeds.associateBy { it.brandName.trim().lowercase(Locale.ROOT) }
        val localMeds = dao.getAllMedicinesOnce()
        val localByBrand = localMeds.associateBy { it.brandName.trim().lowercase(Locale.ROOT) }

        val toInsertLocal = mutableListOf<MedicineEntity>()
        val toUpdateLocal = mutableListOf<MedicineEntity>()
        for (cloudMed in cloudMeds) {
          if (cloudMed.brandName.isBlank()) continue
          val key = cloudMed.brandName.trim().lowercase(Locale.ROOT)
          val local = localByBrand[key]
          if (local == null) {
            toInsertLocal.add(cloudMed.toLocalEntity(existingId = 0L))
          } else if (cloudMed.updatedAtMillis > local.updatedAt && hasMedicineContentChanged(local, cloudMed)) {
            toUpdateLocal.add(cloudMed.toLocalEntity(existingId = local.id))
          }
        }
        if (toInsertLocal.isNotEmpty()) dao.insertMedicines(toInsertLocal)
        for (med in toUpdateLocal) dao.updateMedicine(med)

        val medsToPush = mutableListOf<MedicineEntity>()
        for (local in localMeds) {
          val docId = FirestoreKeyUtils.medicineDocId(local.brandName)
          val cloud = cloudByBrand[local.brandName.trim().lowercase(Locale.ROOT)] ?: cloudByDocId[docId]
          if (cloud == null || (local.updatedAt > cloud.updatedAtMillis && hasMedicineContentChanged(local, cloud))) {
            medsToPush.add(local)
          }
        }
        if (medsToPush.isNotEmpty()) {
          pushMedicinesInternal(db, uid, medsToPush)
        }

        // 3. Sync users/{uid}/bills
        val billPath = "users/$uid/bills"
        val billSnapshot =
          try {
            billsRef(db, uid).get().await()
          } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, billPath)
          }
        val cloudBills =
          billSnapshot.documents.mapNotNull { doc ->
            doc.toObject(
              FirestoreBill::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }
        knownBillDocIds.clear()
        knownBillDocIds.addAll(cloudBills.mapNotNull { it.id.takeIf(String::isNotBlank) })

        val localInvoices = dao.getAllInvoicesOnce()
        val localBillNumbers = localInvoices.map { it.invoiceNumber.trim() }.toSet()
        val cloudBillNumbers = cloudBills.map { it.invoiceNumber.trim() }.toSet()

        val billsToInsertLocal =
          cloudBills
            .filter { it.invoiceNumber.isNotBlank() && it.invoiceNumber.trim() !in localBillNumbers }
            .map { cloudBill ->
              SaleInvoiceEntity(
                id = 0L,
                invoiceNumber = cloudBill.invoiceNumber,
                customerName = cloudBill.customerName.ifBlank { "Walk-in Customer" },
                customerMobile = cloudBill.customerMobile,
                itemsJson = serializeItems(cloudBill.toInvoiceItems()),
                subtotal = cloudBill.subtotal,
                discountPercent = cloudBill.discountPercent,
                discountAmount = cloudBill.discountAmount,
                grandTotal = cloudBill.grandTotal,
                createdByRole = cloudBill.createdByRole.ifBlank { "STAFF" },
                createdAt =
                  cloudBill.createdAtMillis.takeIf { it > 0L }
                    ?: (cloudBill.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
              )
            }
        if (billsToInsertLocal.isNotEmpty()) {
          dao.insertInvoices(billsToInsertLocal)
        }

        val billsToPush =
          localInvoices.filter { it.invoiceNumber.isNotBlank() && it.invoiceNumber.trim() !in cloudBillNumbers }
        for (invoice in billsToPush) {
          pushBillInternal(db, uid, invoice, emptyList())
        }

        val finalMedCount = dao.countMedicines()
        val finalBillCount = dao.getAllInvoicesOnce().size
        _syncState.value =
          CloudSyncState.Synced(
            lastSyncedAt = System.currentTimeMillis(),
            syncedMedicines = finalMedCount,
            syncedBills = finalBillCount,
          )
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (t: Throwable) {
      Log.e("FirestoreSyncManager", "Initial sync failed", t)
      _syncState.value = CloudSyncState.Error(t.message ?: "Cloud sync failed")
      Result.failure(t)
    }
  }

  private fun startRealtimeListeners(db: FirebaseFirestore, uid: String) {
    activeListenersJob?.cancel()
    activeListenersJob =
      scope.launch {
        // Real-time listener for users/{uid}/profile/store
        launch {
          profileDocRef(db, uid)
            .snapshots()
            .catch { error ->
              val fsError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (fsError == null && error is CancellationException) throw error
              Log.e("FirestoreSyncManager", "Profile listener error", fsError ?: error)
              _syncState.value = CloudSyncState.Error((fsError ?: error).message ?: "Profile sync error")
            }
            .collect { snapshot ->
              if (currentUidOrNull() != uid) return@collect
              if (!snapshot.exists()) return@collect
              val cloudObj =
                snapshot.toObject(
                  FirestoreStoreProfile::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: return@collect
              val cloudProfile = cloudObj.toLocalProfile()
              if (!cloudProfile.isConfigured) return@collect
              syncMutex.withLock {
                hasProfileDocInCloud = true
                val localProfile = storeProfilePrefs.getStoreProfileOnce()
                if (
                  !localProfile.isConfigured ||
                  (cloudProfile.updatedAt > localProfile.updatedAt &&
                    hasProfileContentChanged(localProfile, cloudProfile))
                ) {
                  storeProfilePrefs.saveStoreProfile(cloudProfile, syncedUid = uid)
                  _profilePromptRequiredForUid.value = null
                }
              }
            }
        }

        // Real-time listener for users/{uid}/medicines
        launch {
          medicinesRef(db, uid)
            .snapshots()
            .catch { error ->
              val fsError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (fsError == null && error is CancellationException) throw error
              Log.e("FirestoreSyncManager", "Medicines listener error", fsError ?: error)
              _syncState.value = CloudSyncState.Error((fsError ?: error).message ?: "Medicines sync error")
            }
            .collect { snapshot ->
              if (currentUidOrNull() != uid) return@collect
              syncMutex.withLock {
                val localMeds = dao.getAllMedicinesOnce()
                val localByBrand = localMeds.associateBy { it.brandName.trim().lowercase(Locale.ROOT) }
                val localByDocId = localMeds.associateBy { FirestoreKeyUtils.medicineDocId(it.brandName) }

                for (change in snapshot.documentChanges) {
                  if (change.type == DocumentChange.Type.REMOVED) {
                    val removedId = change.document.id
                    if (!snapshot.metadata.isFromCache && removedId in knownMedicineDocIds) {
                      localByDocId[removedId]?.let { toDelete ->
                        dao.deleteMedicineById(toDelete.id)
                      }
                      knownMedicineDocIds.remove(removedId)
                    }
                  }
                }

                val cloudMeds =
                  snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                      FirestoreMedicine::class.java,
                      DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                  }
                knownMedicineDocIds.addAll(cloudMeds.mapNotNull { it.id.takeIf(String::isNotBlank) })

                val toInsert = mutableListOf<MedicineEntity>()
                val toUpdate = mutableListOf<MedicineEntity>()
                for (cloudMed in cloudMeds) {
                  if (cloudMed.brandName.isBlank()) continue
                  val local = localByBrand[cloudMed.brandName.trim().lowercase(Locale.ROOT)]
                  if (local == null) {
                    toInsert.add(cloudMed.toLocalEntity(existingId = 0L))
                  } else if (
                    cloudMed.updatedAtMillis > local.updatedAt &&
                    hasMedicineContentChanged(local, cloudMed)
                  ) {
                    toUpdate.add(cloudMed.toLocalEntity(existingId = local.id))
                  }
                }
                if (toInsert.isNotEmpty()) dao.insertMedicines(toInsert)
                for (med in toUpdate) dao.updateMedicine(med)

                _syncState.value =
                  CloudSyncState.Synced(
                    lastSyncedAt = System.currentTimeMillis(),
                    syncedMedicines = dao.countMedicines(),
                    syncedBills = dao.getAllInvoicesOnce().size,
                  )
              }
            }
        }

        // Real-time listener for users/{uid}/bills
        launch {
          billsRef(db, uid)
            .snapshots()
            .catch { error ->
              val fsError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (fsError == null && error is CancellationException) throw error
              Log.e("FirestoreSyncManager", "Bills listener error", fsError ?: error)
              _syncState.value = CloudSyncState.Error((fsError ?: error).message ?: "Bills sync error")
            }
            .collect { snapshot ->
              if (currentUidOrNull() != uid) return@collect
              val cloudBills =
                snapshot.documents.mapNotNull { doc ->
                  doc.toObject(
                    FirestoreBill::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                  )
                }
              syncMutex.withLock {
                knownBillDocIds.addAll(cloudBills.mapNotNull { it.id.takeIf(String::isNotBlank) })
                val localNumbers = dao.getAllInvoicesOnce().map { it.invoiceNumber.trim() }.toSet()
                val newBills =
                  cloudBills
                    .filter { it.invoiceNumber.isNotBlank() && it.invoiceNumber.trim() !in localNumbers }
                    .map { cloudBill ->
                      SaleInvoiceEntity(
                        id = 0L,
                        invoiceNumber = cloudBill.invoiceNumber,
                        customerName = cloudBill.customerName.ifBlank { "Walk-in Customer" },
                        customerMobile = cloudBill.customerMobile,
                        itemsJson = serializeItems(cloudBill.toInvoiceItems()),
                        subtotal = cloudBill.subtotal,
                        discountPercent = cloudBill.discountPercent,
                        discountAmount = cloudBill.discountAmount,
                        grandTotal = cloudBill.grandTotal,
                        createdByRole = cloudBill.createdByRole.ifBlank { "STAFF" },
                        createdAt =
                          cloudBill.createdAtMillis.takeIf { it > 0L }
                            ?: (cloudBill.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                      )
                    }
                if (newBills.isNotEmpty()) {
                  dao.insertInvoices(newBills)
                }
                _syncState.value =
                  CloudSyncState.Synced(
                    lastSyncedAt = System.currentTimeMillis(),
                    syncedMedicines = dao.countMedicines(),
                    syncedBills = dao.getAllInvoicesOnce().size,
                  )
              }
            }
        }
      }
  }

  suspend fun pushStoreProfile(profile: StoreProfile) {
    val uid = currentUidOrNull() ?: return
    val db = safeFirestore() ?: return
    if (!profile.isConfigured) return
    _profilePromptRequiredForUid.value = null
    runCatching { pushProfileInternal(db, uid, profile) }
      .onFailure { err ->
        if (err is CancellationException) throw err
        Log.e("FirestoreSyncManager", "Store profile sync failed (kept offline)", err)
      }
  }

  private suspend fun pushProfileInternal(
    db: FirebaseFirestore,
    uid: String,
    profile: StoreProfile,
  ) {
    val docRef = profileDocRef(db, uid)
    val path = "users/$uid/profile/${FirestoreKeyUtils.STORE_PROFILE_DOC_ID}"
    try {
      if (hasProfileDocInCloud) {
        try {
          docRef.update(profile.toFirestoreUpdateMap()).await()
          return
        } catch (e: FirebaseFirestoreException) {
          if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
          hasProfileDocInCloud = false
        }
      }
      docRef.set(profile.toFirestoreCreateMap(uid)).await()
      hasProfileDocInCloud = true
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
    }
  }

  suspend fun pushMedicineUpsert(medicine: MedicineEntity, previousBrandName: String? = null) {
    val uid = currentUidOrNull() ?: return
    val db = safeFirestore() ?: return
    val newDocId = FirestoreKeyUtils.medicineDocId(medicine.brandName)
    if (!previousBrandName.isNullOrBlank()) {
      val oldDocId = FirestoreKeyUtils.medicineDocId(previousBrandName)
      if (oldDocId != newDocId) {
        val oldPath = "users/$uid/medicines/$oldDocId"
        try {
          medicinesRef(db, uid).document(oldDocId).delete().await()
          knownMedicineDocIds.remove(oldDocId)
        } catch (e: CancellationException) {
          throw e
        } catch (t: Throwable) {
          Log.w("FirestoreSyncManager", "Delete old renamed medicine doc skipped: $oldPath", t)
        }
      }
    }
    runCatching { pushMedicinesInternal(db, uid, listOf(medicine)) }
      .onFailure { err ->
        if (err is CancellationException) throw err
        Log.e("FirestoreSyncManager", "Medicine sync skipped (kept offline in Room)", err)
      }
  }

  suspend fun pushMedicinesBatch(medicines: List<MedicineEntity>) {
    val uid = currentUidOrNull() ?: return
    val db = safeFirestore() ?: return
    if (medicines.isEmpty()) return
    runCatching { pushMedicinesInternal(db, uid, medicines) }
      .onFailure { err ->
        if (err is CancellationException) throw err
        Log.e("FirestoreSyncManager", "Batch medicine sync failed (kept offline in Room)", err)
      }
  }

  suspend fun pushMedicineDelete(brandName: String) {
    val uid = currentUidOrNull() ?: return
    val db = safeFirestore() ?: return
    val docId = FirestoreKeyUtils.medicineDocId(brandName)
    val path = "users/$uid/medicines/$docId"
    try {
      medicinesRef(db, uid).document(docId).delete().await()
      knownMedicineDocIds.remove(docId)
    } catch (e: CancellationException) {
      throw e
    } catch (t: Throwable) {
      runCatching { handleFirestoreError(t, OperationType.DELETE, path) }
    }
  }

  suspend fun pushBill(invoice: SaleInvoiceEntity, items: List<InvoiceItem>) {
    val uid = currentUidOrNull() ?: return
    val db = safeFirestore() ?: return
    runCatching { pushBillInternal(db, uid, invoice, items) }
      .onFailure { err ->
        if (err is CancellationException) throw err
        Log.e("FirestoreSyncManager", "Bill sync failed (kept offline in Room)", err)
      }
  }

  private suspend fun pushMedicinesInternal(
    db: FirebaseFirestore,
    uid: String,
    medicines: List<MedicineEntity>,
  ) {
    medicines.chunked(350).forEach { chunk ->
      val batch = db.batch()
      val createdIds = mutableListOf<String>()
      for (med in chunk) {
        val docId = FirestoreKeyUtils.medicineDocId(med.brandName)
        val docRef = medicinesRef(db, uid).document(docId)
        if (docId in knownMedicineDocIds) {
          batch.update(docRef, med.toFirestoreUpdateMap())
        } else {
          batch.set(docRef, med.toFirestoreCreateMap(uid))
          createdIds.add(docId)
        }
      }
      val collectionPath = "users/$uid/medicines"
      try {
        batch.commit().await()
        knownMedicineDocIds.addAll(createdIds)
      } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
          for (med in chunk) {
            upsertSingleMedicine(db, uid, med)
          }
        } else {
          handleFirestoreError(e, OperationType.WRITE, collectionPath)
        }
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, collectionPath)
      }
    }
  }

  private suspend fun upsertSingleMedicine(
    db: FirebaseFirestore,
    uid: String,
    med: MedicineEntity,
  ) {
    val docId = FirestoreKeyUtils.medicineDocId(med.brandName)
    val docRef = medicinesRef(db, uid).document(docId)
    val path = "users/$uid/medicines/$docId"
    try {
      if (docId in knownMedicineDocIds) {
        try {
          docRef.update(med.toFirestoreUpdateMap()).await()
          return
        } catch (e: FirebaseFirestoreException) {
          if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
          knownMedicineDocIds.remove(docId)
        }
      }
      docRef.set(med.toFirestoreCreateMap(uid)).await()
      knownMedicineDocIds.add(docId)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
    }
  }

  private suspend fun pushBillInternal(
    db: FirebaseFirestore,
    uid: String,
    invoice: SaleInvoiceEntity,
    parsedItemsOverride: List<InvoiceItem>,
  ) {
    val docId = FirestoreKeyUtils.billDocId(invoice.invoiceNumber)
    val docRef = billsRef(db, uid).document(docId)
    val path = "users/$uid/bills/$docId"
    try {
      if (docId in knownBillDocIds) return
      val items =
        if (parsedItemsOverride.isNotEmpty()) parsedItemsOverride
        else deserializeItemsFallback(invoice.itemsJson)
      docRef.set(invoice.toFirestoreCreateMap(uid, items)).await()
      knownBillDocIds.add(docId)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
    }
  }

  private fun deserializeItemsFallback(itemsJson: String): List<InvoiceItem> {
    if (itemsJson.isBlank()) return emptyList()
    return runCatching {
      val arr = org.json.JSONArray(itemsJson)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          add(
            InvoiceItem(
              medicineId = obj.optLong("medicineId", 0L),
              brandName = obj.optString("brandName", ""),
              dosageForm = obj.optString("dosageForm", "Tablet"),
              rackLocation = obj.optString("rackLocation", ""),
              batchNo = obj.optString("batchNo", ""),
              mrp = obj.optDouble("mrp", 0.0),
              quantity = obj.optInt("quantity", 0),
              lineTotal = obj.optDouble("lineTotal", 0.0),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }
}
