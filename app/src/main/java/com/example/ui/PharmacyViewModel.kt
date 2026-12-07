package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AuditLogEntity
import com.example.data.local.MedicineEntity
import com.example.data.local.PinConfig
import com.example.data.local.SaleInvoiceEntity
import com.example.data.model.CartItem
import com.example.data.model.DosageForm
import com.example.data.model.ExpiryStatus
import com.example.data.model.InvoiceItem
import com.example.data.model.StockStatus
import com.example.data.model.StoreProfile
import com.example.data.model.UserRole
import com.example.data.model.expiryStatus
import com.example.data.model.isSameDay
import com.example.data.model.matchesQuery
import com.example.data.model.stockStatus
import com.example.data.remote.CloudAuthUser
import com.example.data.remote.CloudSyncState
import com.example.data.remote.FirebaseSafeInitializer
import com.example.data.remote.FirestoreSyncManager
import com.example.data.remote.GoogleAuthManager
import com.example.data.repository.PharmacyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
  DASHBOARD("Dashboard"),
  INVENTORY("Inventory"),
  POS("POS Billing"),
  ADMIN("Settings"),
}

enum class InventoryFilter(val label: String) {
  ALL("All"),
  LOW_OR_OUT("Low / Out of Stock"),
  NEAR_EXPIRY("Near Expiry"),
}

data class SecurityState(
  val isLocked: Boolean = true,
  val activeRole: UserRole? = null,
  val enteredPin: String = "",
  val pinError: String? = null,
  val lockNotice: String? = null,
  val pinConfig: PinConfig = PinConfig(),
  val remainingSeconds: Int = INACTIVITY_TIMEOUT_SECONDS,
) {
  companion object {
    const val INACTIVITY_TIMEOUT_SECONDS = 5 * 60
  }
}

data class CloudAccountUiState(
  val user: CloudAuthUser? = null,
  val syncState: CloudSyncState = CloudSyncState.SignedOut,
  val isAuthBusy: Boolean = false,
  val authError: String? = null,
)

data class DashboardState(
  val totalMedicines: Int = 0,
  val totalStockValue: Double = 0.0,
  val todaySalesTotal: Double = 0.0,
  val todayBillCount: Int = 0,
  val expiryAlerts: List<MedicineEntity> = emptyList(),
  val lowStockAlerts: List<MedicineEntity> = emptyList(),
)

data class InventoryState(
  val allMedicines: List<MedicineEntity> = emptyList(),
  val filteredMedicines: List<MedicineEntity> = emptyList(),
  val searchQuery: String = "",
  val activeFilter: InventoryFilter = InventoryFilter.ALL,
  val selectedDosageForm: DosageForm? = null,
)

data class PosState(
  val searchQuery: String = "",
  val selectedDosageForm: DosageForm? = null,
  val searchResults: List<MedicineEntity> = emptyList(),
  val customerName: String = "",
  val customerMobile: String = "",
  val discountPercentText: String = "0",
  val cartItems: List<CartItem> = emptyList(),
  val invoices: List<SaleInvoiceEntity> = emptyList(),
  val previewInvoice: SaleInvoiceEntity? = null,
) {
  val subtotal: Double
    get() = cartItems.sumOf { it.lineTotal }

  val discountPercent: Double
    get() = (discountPercentText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)

  val discountAmount: Double
    get() = subtotal * (discountPercent / 100.0)

  val grandTotal: Double
    get() = (subtotal - discountAmount).coerceAtLeast(0.0)
}

class PharmacyViewModel(
  private val repository: PharmacyRepository,
  private val googleAuthManager: GoogleAuthManager? = null,
  private val syncManager: FirestoreSyncManager? = null,
) : ViewModel() {

  private val _securityState = MutableStateFlow(SecurityState())
  val securityState: StateFlow<SecurityState> = _securityState.asStateFlow()

  private val _activeTab = MutableStateFlow(AppTab.DASHBOARD)
  val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

  private val _isAuthBusy = MutableStateFlow(false)
  private val _authUser = MutableStateFlow<CloudAuthUser?>(runCatching { googleAuthManager?.currentUser() }.getOrNull())
  private val _authError = MutableStateFlow<String?>(null)
  private val _localStartupError = MutableStateFlow<String?>(null)

  val startupError: StateFlow<String?> =
    combine(_localStartupError, FirebaseSafeInitializer.startupNotice) { localErr, firebaseNotice ->
        localErr ?: firebaseNotice
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val cloudAccountState: StateFlow<CloudAccountUiState> =
    combine(
        _authUser,
        syncManager?.syncState ?: MutableStateFlow(CloudSyncState.SignedOut),
        _isAuthBusy,
        _authError,
      ) { user, sync, busy, authErr ->
        CloudAccountUiState(user = user, syncState = sync, isAuthBusy = busy, authError = authErr)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CloudAccountUiState())

  val storeProfile: StateFlow<StoreProfile> =
    repository.storeProfile
      .catch { err ->
        if (err is CancellationException) throw err
        emit(StoreProfile())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StoreProfile())

  val showFirstSignInProfileSetup: StateFlow<Boolean> =
    combine(
        _authUser,
        storeProfile,
        syncManager?.profilePromptRequiredForUid ?: MutableStateFlow(null),
      ) { user, profile, promptUid ->
        user != null && promptUid == user.uid && !profile.isConfigured
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  private val _inventoryQuery = MutableStateFlow("")
  private val _inventoryFilter = MutableStateFlow(InventoryFilter.ALL)
  private val _inventoryDosageForm = MutableStateFlow<DosageForm?>(null)

  private val _posQuery = MutableStateFlow("")
  private val _posDosageForm = MutableStateFlow<DosageForm?>(null)
  private val _customerName = MutableStateFlow("")
  private val _customerMobile = MutableStateFlow("")
  private val _discountPercentText = MutableStateFlow("0")
  private val _cartQuantities = MutableStateFlow<Map<Long, Int>>(emptyMap())
  private val _previewInvoice = MutableStateFlow<SaleInvoiceEntity?>(null)

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val messages: SharedFlow<String> = _messages.asSharedFlow()

  @Volatile private var lastActivityMillis: Long = System.currentTimeMillis()
  private var inactivityJob: Job? = null
  private val seedJob: Job

  private val medicinesFlow =
    repository.medicines.catch { err ->
      if (err is CancellationException) throw err
      _localStartupError.value =
        "Local database read error: ${err.localizedMessage ?: "Please restart or restore backup"}"
      emit(emptyList())
    }
  private val invoicesFlow =
    repository.invoices.catch { err ->
      if (err is CancellationException) throw err
      _localStartupError.value =
        "Billing history error: ${err.localizedMessage ?: "Local DB error"}"
      emit(emptyList())
    }
  val auditLogs: StateFlow<List<AuditLogEntity>> =
    repository.auditLogs
      .catch { err ->
        if (err is CancellationException) throw err
        emit(emptyList())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val dashboardState: StateFlow<DashboardState> =
    combine(medicinesFlow, invoicesFlow) { meds, invoices ->
        val now = System.currentTimeMillis()
        val stockValue = meds.sumOf { it.mrp * it.packQuantity.coerceAtLeast(0) }
        val todayInvoices = invoices.filter { isSameDay(it.createdAt, now) }
        val expiryAlerts =
          meds
            .filter {
              val status = it.expiryStatus(now)
              status == ExpiryStatus.EXPIRED || status == ExpiryStatus.NEAR_EXPIRY
            }
            .sortedBy { it.expiryStatus(now).ordinal }
        val lowStockAlerts =
          meds
            .filter {
              val s = it.stockStatus()
              s == StockStatus.OUT_OF_STOCK || s == StockStatus.LOW_STOCK
            }
            .sortedBy { it.packQuantity }

        DashboardState(
          totalMedicines = meds.size,
          totalStockValue = stockValue,
          todaySalesTotal = todayInvoices.sumOf { it.grandTotal },
          todayBillCount = todayInvoices.size,
          expiryAlerts = expiryAlerts,
          lowStockAlerts = lowStockAlerts,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardState())

  val inventoryState: StateFlow<InventoryState> =
    combine(medicinesFlow, _inventoryQuery, _inventoryFilter, _inventoryDosageForm) {
        meds,
        query,
        filter,
        dosageForm ->
        val now = System.currentTimeMillis()
        val filtered =
          meds.filter { med ->
            val matchesSearch = med.matchesQuery(query)
            val matchesFilter =
              when (filter) {
                InventoryFilter.ALL -> true
                InventoryFilter.LOW_OR_OUT -> med.packQuantity <= 5
                InventoryFilter.NEAR_EXPIRY -> {
                  val exp = med.expiryStatus(now)
                  exp == ExpiryStatus.EXPIRED || exp == ExpiryStatus.NEAR_EXPIRY
                }
              }
            val matchesForm =
              dosageForm == null || med.dosageForm.equals(dosageForm.label, ignoreCase = true)
            matchesSearch && matchesFilter && matchesForm
          }

        InventoryState(
          allMedicines = meds,
          filteredMedicines = filtered,
          searchQuery = query,
          activeFilter = filter,
          selectedDosageForm = dosageForm,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InventoryState())

  private data class PosDraftInputs(
    val query: String,
    val dosageForm: DosageForm?,
    val customerName: String,
    val customerMobile: String,
    val discountText: String,
    val cartMap: Map<Long, Int>,
    val previewInvoice: SaleInvoiceEntity?,
  )

  private val posDraftFlow =
    combine(
      combine(_posQuery, _posDosageForm, _customerName, _customerMobile) { q, form, name, mobile ->
        listOf<Any?>(q, form, name, mobile)
      },
      combine(_discountPercentText, _cartQuantities, _previewInvoice) { disc, cart, preview ->
        Triple(disc, cart, preview)
      },
    ) { left, right ->
      PosDraftInputs(
        query = left[0] as String,
        dosageForm = left[1] as DosageForm?,
        customerName = left[2] as String,
        customerMobile = left[3] as String,
        discountText = right.first,
        cartMap = right.second,
        previewInvoice = right.third,
      )
    }

  val posState: StateFlow<PosState> =
    combine(medicinesFlow, invoicesFlow, posDraftFlow) { meds, invoices, draft ->
        val results =
          meds.filter { med ->
            val matchesQuery = med.matchesQuery(draft.query)
            val matchesForm =
              draft.dosageForm == null ||
                med.dosageForm.equals(draft.dosageForm.label, ignoreCase = true)
            matchesQuery && matchesForm
          }
        val medMap = meds.associateBy { it.id }
        val cartItems =
          draft.cartMap.mapNotNull { (id, qty) ->
            val med = medMap[id] ?: return@mapNotNull null
            if (med.packQuantity <= 0) return@mapNotNull null
            CartItem(medicine = med, quantity = qty.coerceIn(1, med.packQuantity))
          }

        PosState(
          searchQuery = draft.query,
          selectedDosageForm = draft.dosageForm,
          searchResults = results,
          customerName = draft.customerName,
          customerMobile = draft.customerMobile,
          discountPercentText = draft.discountText,
          cartItems = cartItems,
          invoices = invoices,
          previewInvoice = draft.previewInvoice,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PosState())

  init {
    seedJob =
      viewModelScope.launch {
        try {
          repository.ensureSeeded()
        } catch (e: CancellationException) {
          throw e
        } catch (t: Throwable) {
          _localStartupError.value =
            "Inventory initialization issue: ${t.localizedMessage ?: "Local DB error"}"
        }
      }
    viewModelScope.launch {
      repository.pinConfig
        .catch { err ->
          if (err is CancellationException) throw err
          _localStartupError.value =
            "PIN preferences issue: ${err.localizedMessage ?: "Using default PINs"}"
          emit(PinConfig())
        }
        .collect { config -> _securityState.update { it.copy(pinConfig = config) } }
    }
    googleAuthManager?.let { auth ->
      viewModelScope.launch {
        auth.authState
          .catch { err ->
            if (err is CancellationException) throw err
            val detail = "${err::class.java.simpleName}: ${err.message ?: err.toString()}"
            _authError.value = detail
            _localStartupError.value = detail
          }
          .collect { user ->
            _authUser.value = user
            if (user != null) {
              _authError.value = null
              runCatching {
                seedJob.join()
                syncManager?.startSync(user.uid)
              }.onFailure { err ->
                if (err is CancellationException) throw err
                val detail = "${err::class.java.simpleName}: ${err.message ?: err.toString()}"
                _localStartupError.value = detail
              }
            } else {
              runCatching { syncManager?.stopSync() }
              if (!_securityState.value.isLocked || _securityState.value.activeRole != null) {
                lockApp("Sign in required to access FA Pharmax")
              }
            }
          }
      }
    }
  }

  fun dismissStartupError() {
    _localStartupError.value = null
    FirebaseSafeInitializer.clearNotice()
  }

  fun attemptAutoSignIn(activityContext: Context) {
    val auth = googleAuthManager ?: return
    if (_authUser.value != null) return
    viewModelScope.launch {
      auth.attemptAutoSignIn(activityContext)
    }
  }

  fun signInWithGoogle(activityContext: Context) {
    recordUserActivity()
    val auth = googleAuthManager
    if (auth == null) {
      val msg = FirebaseSafeInitializer.lastErrorDetail ?: "Firebase Auth was not initialized."
      _authError.value = msg
      emitMessage(msg)
      return
    }
    if (_isAuthBusy.value) return
    viewModelScope.launch {
      _isAuthBusy.value = true
      _authError.value = null
      try {
        auth
          .signInWithGoogle(activityContext)
          .onSuccess { user ->
            _authError.value = null
            emitMessage("Signed in as ${user.email.ifBlank { user.displayName }} • Real-time sync active")
          }
          .onFailure { err ->
            val exactMsg = err.message ?: "${err::class.java.simpleName}: ${err.toString()}"
            _authError.value = exactMsg
            emitMessage(exactMsg)
          }
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        val exactMsg = "${t::class.java.simpleName}: ${t.message ?: t.toString()}"
        _authError.value = exactMsg
        emitMessage(exactMsg)
      } finally {
        _isAuthBusy.value = false
      }
    }
  }

  fun signInWithEmail(email: String, password: String) {
    recordUserActivity()
    val auth = googleAuthManager
    if (auth == null) {
      val msg = FirebaseSafeInitializer.lastErrorDetail ?: "Firebase Auth was not initialized."
      _authError.value = msg
      emitMessage(msg)
      return
    }
    if (_isAuthBusy.value) return
    viewModelScope.launch {
      _isAuthBusy.value = true
      _authError.value = null
      try {
        auth
          .signInWithEmail(email, password)
          .onSuccess { user ->
            _authError.value = null
            emitMessage("Signed in as ${user.email} • Real-time sync active")
          }
          .onFailure { err ->
            val exactMsg = err.message ?: "${err::class.java.simpleName}: ${err.toString()}"
            _authError.value = exactMsg
            emitMessage(exactMsg)
          }
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        val exactMsg = "${t::class.java.simpleName}: ${t.message ?: t.toString()}"
        _authError.value = exactMsg
        emitMessage(exactMsg)
      } finally {
        _isAuthBusy.value = false
      }
    }
  }

  fun signUpWithEmail(email: String, password: String) {
    recordUserActivity()
    val auth = googleAuthManager
    if (auth == null) {
      val msg = FirebaseSafeInitializer.lastErrorDetail ?: "Firebase Auth was not initialized."
      _authError.value = msg
      emitMessage(msg)
      return
    }
    if (_isAuthBusy.value) return
    viewModelScope.launch {
      _isAuthBusy.value = true
      _authError.value = null
      try {
        auth
          .signUpWithEmail(email, password)
          .onSuccess { user ->
            _authError.value = null
            emitMessage("Account created for ${user.email} • Enter your Medical Store Profile")
          }
          .onFailure { err ->
            val exactMsg = err.message ?: "${err::class.java.simpleName}: ${err.toString()}"
            _authError.value = exactMsg
            emitMessage(exactMsg)
          }
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        val exactMsg = "${t::class.java.simpleName}: ${t.message ?: t.toString()}"
        _authError.value = exactMsg
        emitMessage(exactMsg)
      } finally {
        _isAuthBusy.value = false
      }
    }
  }

  fun sendPasswordReset(email: String) {
    recordUserActivity()
    val auth = googleAuthManager ?: return
    if (_isAuthBusy.value) return
    viewModelScope.launch {
      _isAuthBusy.value = true
      _authError.value = null
      try {
        auth
          .sendPasswordReset(email)
          .onSuccess {
            emitMessage("Password reset email sent to ${email.trim()}")
          }
          .onFailure { err ->
            val exactMsg = err.message ?: "${err::class.java.simpleName}: ${err.toString()}"
            _authError.value = exactMsg
            emitMessage(exactMsg)
          }
      } catch (e: CancellationException) {
        throw e
      } finally {
        _isAuthBusy.value = false
      }
    }
  }

  fun clearAuthError() {
    _authError.value = null
  }

  fun dismissStoreProfileSetup() {
    syncManager?.dismissProfilePrompt()
  }

  fun saveStoreProfile(
    storeName: String,
    storeAddress: String,
    phoneNumber: String,
    dlNumber: String,
    gstin: String,
  ): Boolean {
    recordUserActivity()
    val role = _securityState.value.activeRole ?: UserRole.OWNER
    if (role != UserRole.OWNER && storeProfile.value.isConfigured) {
      emitMessage("Only Owner Mode can edit Store Profile")
      return false
    }
    if (storeName.trim().isEmpty()) {
      emitMessage("Please enter your Medical Store Name")
      return false
    }
    val uid = _authUser.value?.uid
    viewModelScope.launch {
      repository.saveStoreProfile(
        storeName = storeName,
        storeAddress = storeAddress,
        phoneNumber = phoneNumber,
        dlNumber = dlNumber,
        gstin = gstin,
        role = role,
        activeUid = uid,
      )
      syncManager?.dismissProfilePrompt()
      emitMessage("Store profile saved: ${storeName.trim()}")
    }
    return true
  }

  fun syncNow() {
    recordUserActivity()
    val sync = syncManager ?: return
    if (_authUser.value == null) {
      emitMessage("Sign in first to sync with Firestore")
      return
    }
    viewModelScope.launch {
      sync
        .syncOnce()
        .onSuccess { emitMessage("Cloud Firestore sync completed") }
        .onFailure { err -> emitMessage("Sync failed: ${err.message ?: "Check network & rules"}") }
    }
  }

  fun signOutGoogle() {
    recordUserActivity()
    val auth = googleAuthManager ?: return
    if (_isAuthBusy.value) return
    viewModelScope.launch {
      _isAuthBusy.value = true
      try {
        auth.signOut {
          syncManager?.stopSync()
        }
        lockApp("Signed out. Sign in to access FA Pharmax.")
        emitMessage("Signed out of Cloud Sync. Offline Room data preserved.")
      } finally {
        _isAuthBusy.value = false
      }
    }
  }

  fun onPinDigitPressed(digit: Char) {
    if (_authUser.value == null) return
    val current = _securityState.value
    if (!current.isLocked || current.enteredPin.length >= PinConfig.PIN_LENGTH) return
    val nextPin = current.enteredPin + digit
    _securityState.update { it.copy(enteredPin = nextPin, pinError = null, lockNotice = null) }
    if (nextPin.length == PinConfig.PIN_LENGTH) {
      verifyPin(nextPin)
    }
  }

  fun onPinBackspace() {
    _securityState.update {
      if (it.enteredPin.isEmpty()) it
      else it.copy(enteredPin = it.enteredPin.dropLast(1), pinError = null)
    }
  }

  fun onPinClear() {
    _securityState.update { it.copy(enteredPin = "", pinError = null) }
  }

  private fun verifyPin(pin: String) {
    if (_authUser.value == null) return
    val config = _securityState.value.pinConfig
    when (pin) {
      config.ownerPin -> unlockAs(UserRole.OWNER)
      config.staffPin -> unlockAs(UserRole.STAFF)
      else -> {
        _securityState.update {
          it.copy(enteredPin = "", pinError = "Incorrect ${PinConfig.PIN_LENGTH}-digit PIN. Please try again.")
        }
      }
    }
  }

  private fun unlockAs(role: UserRole) {
    lastActivityMillis = System.currentTimeMillis()
    _securityState.update {
      it.copy(
        isLocked = false,
        activeRole = role,
        enteredPin = "",
        pinError = null,
        lockNotice = null,
        remainingSeconds = SecurityState.INACTIVITY_TIMEOUT_SECONDS,
      )
    }
    if (role == UserRole.STAFF && _activeTab.value == AppTab.ADMIN) {
      _activeTab.value = AppTab.POS
    }
    startInactivityMonitor()
  }

  fun lockApp(notice: String? = null) {
    inactivityJob?.cancel()
    inactivityJob = null
    _securityState.update {
      it.copy(
        isLocked = true,
        activeRole = null,
        enteredPin = "",
        pinError = null,
        lockNotice = notice,
        remainingSeconds = SecurityState.INACTIVITY_TIMEOUT_SECONDS,
      )
    }
  }

  fun recordUserActivity() {
    if (_securityState.value.isLocked) return
    lastActivityMillis = System.currentTimeMillis()
    _securityState.update {
      it.copy(remainingSeconds = SecurityState.INACTIVITY_TIMEOUT_SECONDS)
    }
  }

  private fun startInactivityMonitor() {
    inactivityJob?.cancel()
    inactivityJob =
      viewModelScope.launch {
        while (true) {
          delay(1000L)
          if (_securityState.value.isLocked) break
          val elapsedSec = ((System.currentTimeMillis() - lastActivityMillis) / 1000L).toInt()
          val remaining = (SecurityState.INACTIVITY_TIMEOUT_SECONDS - elapsedSec).coerceAtLeast(0)
          _securityState.update { it.copy(remainingSeconds = remaining) }
          if (remaining <= 0) {
            lockApp("Auto-locked after 5 minutes of inactivity")
            break
          }
        }
      }
  }

  fun selectTab(tab: AppTab) {
    recordUserActivity()
    val role = _securityState.value.activeRole ?: return
    if (tab == AppTab.ADMIN && role != UserRole.OWNER) {
      emitMessage("Owner access required for Settings & Cloud Sync")
      return
    }
    _activeTab.value = tab
  }

  fun setInventoryQuery(query: String) {
    recordUserActivity()
    _inventoryQuery.value = query
  }

  fun setInventoryFilter(filter: InventoryFilter) {
    recordUserActivity()
    _inventoryFilter.value = filter
  }

  fun setInventoryDosageForm(form: DosageForm?) {
    recordUserActivity()
    _inventoryDosageForm.value = if (_inventoryDosageForm.value == form) null else form
  }

  fun openInventoryWithFilter(filter: InventoryFilter) {
    recordUserActivity()
    _inventoryFilter.value = filter
    _activeTab.value = AppTab.INVENTORY
  }

  fun saveMedicine(medicine: MedicineEntity) {
    recordUserActivity()
    val role = _securityState.value.activeRole
    if (role != UserRole.OWNER) {
      emitMessage("Only Owner Mode can add or edit medicines")
      return
    }
    viewModelScope.launch {
      repository.saveMedicine(medicine, role)
      emitMessage(
        if (medicine.id == 0L) "Added ${medicine.brandName}"
        else "Updated ${medicine.brandName}"
      )
    }
  }

  fun restockMedicine(medicine: MedicineEntity, addQty: Int) {
    recordUserActivity()
    val role = _securityState.value.activeRole
    if (role != UserRole.OWNER) {
      emitMessage("Only Owner Mode can restock inventory")
      return
    }
    if (addQty <= 0) {
      emitMessage("Enter a positive restock quantity")
      return
    }
    viewModelScope.launch {
      repository.restockMedicine(medicine, addQty, role)
      emitMessage("Restocked ${medicine.brandName} (+$addQty)")
    }
  }

  fun updateMrpAndExpiry(
    medicine: MedicineEntity,
    newMrp: Double,
    newExpiryMmYy: String,
    newBatchNo: String,
  ) {
    recordUserActivity()
    val role = _securityState.value.activeRole
    if (role != UserRole.OWNER) {
      emitMessage("Only Owner Mode can edit MRP & Expiry")
      return
    }
    viewModelScope.launch {
      repository.updateMrpAndExpiry(medicine, newMrp, newExpiryMmYy, newBatchNo, role)
      emitMessage("Updated MRP & Expiry for ${medicine.brandName}")
    }
  }

  fun returnExpiryStock(medicine: MedicineEntity, returnQty: Int, reason: String) {
    recordUserActivity()
    val role = _securityState.value.activeRole
    if (role != UserRole.OWNER) {
      emitMessage("Only Owner Mode can process Expiry Back returns")
      return
    }
    if (returnQty <= 0 || returnQty > medicine.packQuantity) {
      emitMessage("Enter a valid return quantity (1 to ${medicine.packQuantity})")
      return
    }
    viewModelScope.launch {
      repository.returnExpiryStock(medicine, returnQty, reason, role)
      emitMessage("Expiry Back processed: -$returnQty packs of ${medicine.brandName}")
    }
  }

  fun deleteMedicine(medicine: MedicineEntity) {
    recordUserActivity()
    val role = _securityState.value.activeRole
    if (role != UserRole.OWNER) {
      emitMessage("Only Owner Mode can delete stock")
      return
    }
    viewModelScope.launch {
      repository.deleteMedicine(medicine, role)
      _cartQuantities.update { it - medicine.id }
      emitMessage("Deleted ${medicine.brandName}")
    }
  }

  fun setPosQuery(query: String) {
    recordUserActivity()
    _posQuery.value = query
  }

  fun setPosDosageForm(form: DosageForm?) {
    recordUserActivity()
    _posDosageForm.value = if (_posDosageForm.value == form) null else form
  }

  fun setCustomerName(name: String) {
    recordUserActivity()
    _customerName.value = name
  }

  fun setCustomerMobile(mobile: String) {
    recordUserActivity()
    _customerMobile.value = mobile.filter { it.isDigit() || it == '+' || it == ' ' }.take(15)
  }

  fun setDiscountPercent(text: String) {
    recordUserActivity()
    val filtered = text.filter { it.isDigit() || it == '.' }
    val num = filtered.toDoubleOrNull()
    if (filtered.isEmpty() || (num != null && num <= 100.0)) {
      _discountPercentText.value = filtered
    }
  }

  fun addToCart(medicine: MedicineEntity) {
    recordUserActivity()
    if (medicine.packQuantity <= 0) {
      emitMessage("${medicine.brandName} is out of stock")
      return
    }
    val currentQty = _cartQuantities.value[medicine.id] ?: 0
    if (currentQty >= medicine.packQuantity) {
      emitMessage("Max available stock (${medicine.packQuantity}) reached for ${medicine.brandName}")
      return
    }
    _cartQuantities.update { it + (medicine.id to (currentQty + 1)) }
  }

  fun updateCartQuantity(medicine: MedicineEntity, newQty: Int) {
    recordUserActivity()
    if (newQty <= 0) {
      _cartQuantities.update { it - medicine.id }
    } else {
      val clamped = newQty.coerceAtMost(medicine.packQuantity)
      _cartQuantities.update { it + (medicine.id to clamped) }
    }
  }

  fun clearCart() {
    recordUserActivity()
    _cartQuantities.value = emptyMap()
    _customerName.value = ""
    _customerMobile.value = ""
    _discountPercentText.value = "0"
  }

  fun generateBill() {
    recordUserActivity()
    val role = _securityState.value.activeRole ?: return
    val currentPos = posState.value
    if (currentPos.cartItems.isEmpty()) {
      emitMessage("Add at least one medicine to generate a bill")
      return
    }
    viewModelScope.launch {
      runCatching {
          repository.createBill(
            customerName = currentPos.customerName,
            customerMobile = currentPos.customerMobile,
            cartItems = currentPos.cartItems,
            discountPercent = currentPos.discountPercent,
            role = role,
          )
        }
        .onSuccess { invoice ->
          _cartQuantities.value = emptyMap()
          _customerName.value = ""
          _customerMobile.value = ""
          _discountPercentText.value = "0"
          _previewInvoice.value = invoice
          emitMessage("Invoice ${invoice.invoiceNumber} generated")
        }
        .onFailure { err -> emitMessage(err.message ?: "Failed to generate bill") }
    }
  }

  fun openInvoicePreview(invoice: SaleInvoiceEntity) {
    recordUserActivity()
    _previewInvoice.value = invoice
  }

  fun dismissInvoicePreview() {
    recordUserActivity()
    _previewInvoice.value = null
  }

  fun parseInvoiceItems(invoice: SaleInvoiceEntity): List<InvoiceItem> =
    repository.parseInvoiceItems(invoice.itemsJson)

  fun updatePins(newOwnerPin: String, newStaffPin: String): Boolean {
    recordUserActivity()
    val role = _securityState.value.activeRole
    if (role != UserRole.OWNER) {
      emitMessage("Only Owner Mode can change PINs")
      return false
    }
    if (!PinConfig.isValidPin(newOwnerPin)) {
      emitMessage("Owner PIN must be exactly ${PinConfig.PIN_LENGTH} digits")
      return false
    }
    if (!PinConfig.isValidPin(newStaffPin)) {
      emitMessage("Staff PIN must be exactly ${PinConfig.PIN_LENGTH} digits")
      return false
    }
    if (newOwnerPin == newStaffPin) {
      emitMessage("Owner PIN and Staff PIN must be different")
      return false
    }
    viewModelScope.launch {
      repository.updatePins(newOwnerPin, newStaffPin, role)
      emitMessage("6-digit security PINs updated")
    }
    return true
  }

  suspend fun buildCsvExport(): String? {
    recordUserActivity()
    val role = _securityState.value.activeRole ?: return null
    return repository.exportCsvContent(role)
  }

  fun importCsvMedicines(csvText: String) {
    recordUserActivity()
    val role = _securityState.value.activeRole
    if (role != UserRole.OWNER) {
      emitMessage("Only Owner Mode can import CSV medicines")
      return
    }
    viewModelScope.launch {
      repository
        .importCsvMedicines(csvText, role)
        .onSuccess { summary -> emitMessage(summary) }
        .onFailure { err -> emitMessage("CSV import failed: ${err.message ?: "Invalid CSV"}") }
    }
  }

  suspend fun buildJsonBackup(): String? {
    recordUserActivity()
    val role = _securityState.value.activeRole
    if (role != UserRole.OWNER) {
      emitMessage("Only Owner Mode can export full backup")
      return null
    }
    return repository.exportJsonBackup(role)
  }

  fun restoreJsonBackup(jsonText: String) {
    recordUserActivity()
    val role = _securityState.value.activeRole
    if (role != UserRole.OWNER) {
      emitMessage("Only Owner Mode can restore backup")
      return
    }
    viewModelScope.launch {
      repository
        .restoreJsonBackup(jsonText, role)
        .onSuccess { summary -> emitMessage(summary) }
        .onFailure { err -> emitMessage("Restore failed: ${err.message ?: "Invalid file"}") }
    }
  }

  fun notifyMessage(message: String) {
    emitMessage(message)
  }

  private fun emitMessage(message: String) {
    _messages.tryEmit(message)
  }

  override fun onCleared() {
    super.onCleared()
    inactivityJob?.cancel()
  }
}

class PharmacyViewModelFactory(
  private val repository: PharmacyRepository,
  private val googleAuthManager: GoogleAuthManager? = null,
  private val syncManager: FirestoreSyncManager? = null,
) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    if (modelClass.isAssignableFrom(PharmacyViewModel::class.java)) {
      return PharmacyViewModel(repository, googleAuthManager, syncManager) as T
    }
    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
  }
}
