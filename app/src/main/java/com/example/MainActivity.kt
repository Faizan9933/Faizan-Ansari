package com.example

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.MedicineEntity
import com.example.data.local.PharmacyDatabase
import com.example.data.local.PinPreferences
import com.example.data.local.StoreProfilePreferences
import com.example.data.model.InvoiceItem
import com.example.data.model.UserRole
import com.example.data.remote.FirebaseSafeInitializer
import com.example.data.remote.FirestoreSyncManager
import com.example.data.remote.GoogleAuthManager
import com.example.data.repository.PharmacyRepository
import com.example.ui.AppTab
import com.example.ui.PharmacyViewModel
import com.example.ui.PharmacyViewModelFactory
import com.example.ui.components.ChangeSixDigitPinDialog
import com.example.ui.components.ForgotSixDigitPinDialog
import com.example.ui.components.InvoicePreviewDialog
import com.example.ui.components.MedicineEditorDialog
import com.example.ui.components.MrpExpiryBackDialog
import com.example.ui.components.QuickRestockDialog
import com.example.ui.components.StoreProfileDialog
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.PosBillingScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.FaizanPharmacyTheme
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.InvoiceShareAndPrint
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    var fatalStartupError: String? = null
    var factory: PharmacyViewModelFactory? = null

    try {
      FirebaseSafeInitializer.ensureInitialized(applicationContext)

      val database = PharmacyDatabase.getInstance(applicationContext)
      val dao = database.pharmacyDao()
      val pinPrefs = PinPreferences(applicationContext)
      val storeProfilePrefs = StoreProfilePreferences(applicationContext)
      val moshi = Moshi.Builder().build()
      val itemsAdapter =
        moshi.adapter<List<InvoiceItem>>(
          Types.newParameterizedType(List::class.java, InvoiceItem::class.java)
        )
      val syncManager =
        runCatching {
            FirestoreSyncManager(
              appContext = applicationContext,
              dao = dao,
              storeProfilePrefs = storeProfilePrefs,
              pinPrefs = pinPrefs,
              serializeItems = { items -> itemsAdapter.toJson(items) },
            )
          }
          .onFailure { t ->
            Log.e("MainActivity", "FirestoreSyncManager init failed safely", t)
            FirebaseSafeInitializer.recordNotice(
              "FirestoreSyncManager error: ${t::class.java.simpleName}: ${t.message ?: t.toString()}"
            )
          }
          .getOrNull()

      val googleAuthManager =
        runCatching { GoogleAuthManager(applicationContext) }
          .onFailure { t ->
            Log.e("MainActivity", "GoogleAuthManager init failed safely", t)
            FirebaseSafeInitializer.recordNotice(
              "GoogleAuthManager error: ${t::class.java.simpleName}: ${t.message ?: t.toString()}"
            )
          }
          .getOrNull()

      val repository = PharmacyRepository(dao, pinPrefs, storeProfilePrefs, syncManager)
      factory = PharmacyViewModelFactory(repository, googleAuthManager, syncManager)
    } catch (t: Throwable) {
      Log.e("MainActivity", "Fatal startup failure caught safely", t)
      fatalStartupError = t.localizedMessage ?: t.javaClass.simpleName
    }

    setContent {
      FaizanPharmacyTheme {
        val activeFactory = factory
        if (activeFactory == null || fatalStartupError != null) {
          StartupFallbackScreen(
            errorMessage =
              fatalStartupError ?: "Unable to initialize local storage. Please restart the app."
          )
        } else {
          val viewModel: PharmacyViewModel = viewModel(factory = activeFactory)
          FaizanPharmacyApp(viewModel = viewModel)
        }
      }
    }
  }
}

@Composable
private fun StartupFallbackScreen(errorMessage: String) {
  Surface(
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
    color = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(20.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      StartupErrorBanner(
        message = "Startup Error: $errorMessage",
        onDismiss = null,
      )
    }
  }
}

@Composable
private fun StartupErrorBanner(
  message: String,
  onDismiss: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).testTag("startup_error_banner"),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.WarningAmber,
        contentDescription = "Startup warning",
        tint = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.weight(1f),
      )
      if (onDismiss != null) {
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("dismiss_startup_error_btn"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Dismiss error banner",
            tint = MaterialTheme.colorScheme.onErrorContainer,
          )
        }
      }
    }
  }
}

@Composable
fun FaizanPharmacyApp(viewModel: PharmacyViewModel) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val securityState by viewModel.securityState.collectAsStateWithLifecycle()
  val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
  val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
  val inventoryState by viewModel.inventoryState.collectAsStateWithLifecycle()
  val posState by viewModel.posState.collectAsStateWithLifecycle()
  val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
  val cloudAccountState by viewModel.cloudAccountState.collectAsStateWithLifecycle()
  val storeProfile by viewModel.storeProfile.collectAsStateWithLifecycle()
  val showFirstSignInProfileSetup by viewModel.showFirstSignInProfileSetup.collectAsStateWithLifecycle()
  val startupError by viewModel.startupError.collectAsStateWithLifecycle()

  var showSplash by rememberSaveable { mutableStateOf(true) }
  var showAddEditor by remember { mutableStateOf(false) }
  var showStoreProfileEditor by remember { mutableStateOf(false) }
  var showChangePinDialog by remember { mutableStateOf(false) }
  var showForgotPinDialog by remember { mutableStateOf(false) }
  var editingMedicine by remember { mutableStateOf<MedicineEntity?>(null) }
  var restockingMedicine by remember { mutableStateOf<MedicineEntity?>(null) }
  var mrpExpiryMedicine by remember { mutableStateOf<MedicineEntity?>(null) }
  var deletingMedicine by remember { mutableStateOf<MedicineEntity?>(null) }

  LaunchedEffect(Unit) {
    runCatching { viewModel.attemptAutoSignIn(context) }
    viewModel.messages.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  // Storage Access Framework launchers (Zero storage permissions required)
  val csvExportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
      if (uri != null) {
        scope.launch {
          val csv = viewModel.buildCsvExport() ?: return@launch
          runCatching {
              withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                  out.write(csv.toByteArray(Charsets.UTF_8))
                }
              }
            }
            .onSuccess { viewModel.notifyMessage("Inventory exported to CSV") }
            .onFailure { viewModel.notifyMessage("CSV export failed: ${it.message}") }
        }
      }
    }

  val csvImportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        scope.launch {
          runCatching {
              withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                  ?: throw IllegalStateException("Could not read CSV file")
              }
            }
            .onSuccess { csvText -> viewModel.importCsvMedicines(csvText) }
            .onFailure { viewModel.notifyMessage("CSV import failed: ${it.message}") }
        }
      }
    }

  val jsonBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
      if (uri != null) {
        scope.launch {
          val json = viewModel.buildJsonBackup() ?: return@launch
          runCatching {
              withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                  out.write(json.toByteArray(Charsets.UTF_8))
                }
              }
            }
            .onSuccess { viewModel.notifyMessage("Full JSON backup saved") }
            .onFailure { viewModel.notifyMessage("Backup failed: ${it.message}") }
        }
      }
    }

  val jsonRestoreLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        scope.launch {
          runCatching {
              withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                  ?: throw IllegalStateException("Could not read file")
              }
            }
            .onSuccess { json -> viewModel.restoreJsonBackup(json) }
            .onFailure { viewModel.notifyMessage("Restore failed: ${it.message}") }
        }
      }
    }

  // Root interaction tracker resets 5-minute auto-lock timer on any touch
  Box(
    modifier =
      Modifier.fillMaxSize().pointerInput(securityState.isLocked) {
        if (!securityState.isLocked) {
          awaitPointerEventScope {
            while (true) {
              awaitPointerEvent(pass = PointerEventPass.Initial)
              viewModel.recordUserActivity()
            }
          }
        }
      }
  ) {
    if (showSplash) {
      SplashScreen(onFinished = { showSplash = false })
    } else if (cloudAccountState.user == null) {
      Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
          AnimatedVisibility(visible = startupError != null) {
            StartupErrorBanner(
              message = startupError.orEmpty(),
              onDismiss = viewModel::dismissStartupError,
              modifier = Modifier.statusBarsPadding(),
            )
          }
          Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AuthGateScreen(
              cloudAccountState = cloudAccountState,
              onSignInWithEmail = viewModel::signInWithEmail,
              onSignUpWithEmail = viewModel::signUpWithEmail,
              onSendPasswordReset = viewModel::sendPasswordReset,
              onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
              onClearAuthError = viewModel::clearAuthError,
            )
          }
        }
        SnackbarHost(
          hostState = snackbarHostState,
          modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        )
      }
    } else if (securityState.isLocked || securityState.activeRole == null) {
      Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
          AnimatedVisibility(visible = startupError != null) {
            StartupErrorBanner(
              message = startupError.orEmpty(),
              onDismiss = viewModel::dismissStartupError,
              modifier = Modifier.statusBarsPadding(),
            )
          }
          Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LockScreen(
              securityState = securityState,
              storeProfile = storeProfile,
              cloudAccountState = cloudAccountState,
              onDigitPress = viewModel::onPinDigitPressed,
              onBackspace = viewModel::onPinBackspace,
              onClear = viewModel::onPinClear,
              onForgotPinClick = { showForgotPinDialog = true },
              onSignOutCloud = viewModel::signOutGoogle,
            )
          }
        }
        SnackbarHost(
          hostState = snackbarHostState,
          modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        )
      }

      if (showForgotPinDialog) {
        ForgotSixDigitPinDialog(
          user = cloudAccountState.user,
          onDismiss = { showForgotPinDialog = false },
          onSubmitWithPasswordReauth = viewModel::resetOwnerPinWithPassword,
          onSubmitWithGoogleReauth = { newPin, confirmPin, onOk, onErr ->
            viewModel.resetOwnerPinWithGoogle(context, newPin, confirmPin, onOk, onErr)
          },
          onSuccessMessage = { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
          },
        )
      }
    } else {
      val role = securityState.activeRole ?: UserRole.STAFF
      val visibleTabs =
        if (role == UserRole.OWNER) AppTab.entries
        else listOf(AppTab.DASHBOARD, AppTab.INVENTORY, AppTab.POS)

      // BackHandler returns to Dashboard from secondary tabs
      BackHandler(enabled = activeTab != AppTab.DASHBOARD) {
        viewModel.selectTab(AppTab.DASHBOARD)
      }

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
          topBar = {
            FaPharmaxTopBar(
              role = role,
              remainingSeconds = securityState.remainingSeconds,
              showBack = activeTab != AppTab.DASHBOARD,
              onBackClick = { viewModel.selectTab(AppTab.DASHBOARD) },
              onLockClick = { viewModel.lockApp() },
            )
          },
          bottomBar = {
            if (!useRail) {
              NavigationBar {
                visibleTabs.forEach { tab ->
                  val selected = activeTab == tab
                  NavigationBarItem(
                    selected = selected,
                    onClick = { viewModel.selectTab(tab) },
                    icon = {
                      Icon(
                        imageVector = tabIcon(tab, selected),
                        contentDescription = tab.label,
                      )
                    },
                    label = { Text(tab.label, maxLines = 1) },
                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                  )
                }
              }
            }
          },
        ) { innerPadding ->
          Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            AnimatedVisibility(visible = startupError != null) {
              StartupErrorBanner(
                message = startupError.orEmpty(),
                onDismiss = viewModel::dismissStartupError,
              )
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
              if (useRail) {
                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                  visibleTabs.forEach { tab ->
                    val selected = activeTab == tab
                    NavigationRailItem(
                      selected = selected,
                      onClick = { viewModel.selectTab(tab) },
                      icon = {
                        Icon(
                          imageVector = tabIcon(tab, selected),
                          contentDescription = tab.label,
                        )
                      },
                      label = { Text(tab.label) },
                      modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                    )
                  }
                }
              }

              Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when (activeTab) {
                  AppTab.DASHBOARD -> {
                    DashboardScreen(
                      dashboard = dashboardState,
                      storeProfile = storeProfile,
                      activeRole = role,
                      onEditStoreProfileClick = { showStoreProfileEditor = true },
                      onQuickRestockClick = { restockingMedicine = it },
                      onMrpExpiryBackClick = { mrpExpiryMedicine = it },
                      onOpenPos = { viewModel.selectTab(AppTab.POS) },
                      onOpenInventory = { filter -> viewModel.openInventoryWithFilter(filter) },
                    )
                  }
                  AppTab.INVENTORY -> {
                    InventoryScreen(
                      state = inventoryState,
                      activeRole = role,
                      onSearchChange = viewModel::setInventoryQuery,
                      onFilterChange = viewModel::setInventoryFilter,
                      onDosageFormSelect = viewModel::setInventoryDosageForm,
                      onLetterSelect = viewModel::setInventoryLetter,
                      onCategorySelect = viewModel::setInventoryCategory,
                      onLoadStarterCatalogToCloud = viewModel::loadStarterCatalogToCloud,
                      onAddNewClick = { showAddEditor = true },
                      onEditClick = { editingMedicine = it },
                      onRestockClick = { restockingMedicine = it },
                      onMrpExpiryClick = { mrpExpiryMedicine = it },
                      onDeleteClick = { deletingMedicine = it },
                      onAddToBillClick = { med ->
                        viewModel.addToCart(med)
                        viewModel.selectTab(AppTab.POS)
                      },
                      onImportCsvClick = {
                        csvImportLauncher.launch(
                          arrayOf(
                            "text/csv",
                            "text/comma-separated-values",
                            "application/csv",
                            "text/plain",
                            "*/*",
                          )
                        )
                      },
                      onExportCsvClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        csvExportLauncher.launch("fa_pharmax_stock_$stamp.csv")
                      },
                    )
                  }
                  AppTab.POS -> {
                    PosBillingScreen(
                      state = posState,
                      onSearchChange = viewModel::setPosQuery,
                      onDosageFormSelect = viewModel::setPosDosageForm,
                      onCustomerNameChange = viewModel::setCustomerName,
                      onCustomerMobileChange = viewModel::setCustomerMobile,
                      onDiscountChange = viewModel::setDiscountPercent,
                      onAddToCart = viewModel::addToCart,
                      onUpdateCartQuantity = viewModel::updateCartQuantity,
                      onClearCart = viewModel::clearCart,
                      onGenerateBill = viewModel::generateBill,
                      onOpenInvoice = viewModel::openInvoicePreview,
                      onPrintInvoice = { invoice ->
                        val items = viewModel.parseInvoiceItems(invoice)
                        InvoiceShareAndPrint.printInvoice(context, invoice, items, storeProfile)
                      },
                      onCopyWhatsApp = { invoice ->
                        val items = viewModel.parseInvoiceItems(invoice)
                        val text = InvoiceShareAndPrint.formatWhatsAppReceipt(invoice, items, storeProfile)
                        InvoiceShareAndPrint.copyToClipboard(context, "WhatsApp Bill", text)
                        viewModel.notifyMessage("Bill copied for WhatsApp")
                      },
                    )
                  }
                  AppTab.ADMIN -> {
                    AdminScreen(
                      pinConfig = securityState.pinConfig,
                      storeProfile = storeProfile,
                      auditLogs = auditLogs,
                      cloudAccountState = cloudAccountState,
                      isLoadingCatalogToCloud = inventoryState.isLoadingCatalogToCloud,
                      onSaveStoreProfile = viewModel::saveStoreProfile,
                      onSignInWithEmail = viewModel::signInWithEmail,
                      onSignUpWithEmail = viewModel::signUpWithEmail,
                      onSendPasswordReset = viewModel::sendPasswordReset,
                      onGoogleSignIn = { viewModel.signInWithGoogle(context) },
                      onGoogleSignOut = viewModel::signOutGoogle,
                      onSyncNow = viewModel::syncNow,
                      onLoadStarterCatalogToCloud = viewModel::loadStarterCatalogToCloud,
                      onOpenChangePinDialog = { showChangePinDialog = true },
                      onUpdateStaffPin = viewModel::updateStaffPin,
                      onBackupJson = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        jsonBackupLauncher.launch("fa_pharmax_backup_$stamp.json")
                      },
                      onRestoreJson = {
                        jsonRestoreLauncher.launch(arrayOf("application/json", "*/*"))
                      },
                      onExportCsv = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        csvExportLauncher.launch("fa_pharmax_stock_$stamp.csv")
                      },
                    )
                  }
                }
              }
            }
          }
        }
      }

      if (showFirstSignInProfileSetup || showStoreProfileEditor) {
        StoreProfileDialog(
          initialProfile = storeProfile,
          isFirstTimeSetup = showFirstSignInProfileSetup && !storeProfile.isConfigured,
          onDismiss = {
            showStoreProfileEditor = false
            viewModel.dismissStoreProfileSetup()
          },
          onSave = viewModel::saveStoreProfile,
        )
      }

      if (showChangePinDialog) {
        ChangeSixDigitPinDialog(
          user = cloudAccountState.user,
          onDismiss = { showChangePinDialog = false },
          onSubmitWithCurrentPin = viewModel::changeOwnerPinWithCurrentPin,
          onSubmitWithPasswordReauth = viewModel::resetOwnerPinWithPassword,
          onSubmitWithGoogleReauth = { newPin, confirmPin, onOk, onErr ->
            viewModel.resetOwnerPinWithGoogle(context, newPin, confirmPin, onOk, onErr)
          },
          onSuccessMessage = { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
          },
        )
      }

      if (showAddEditor) {
        MedicineEditorDialog(
          initialMedicine = null,
          onDismiss = { showAddEditor = false },
          onSave = { med -> viewModel.saveMedicine(med) },
        )
      }

      editingMedicine?.let { med ->
        MedicineEditorDialog(
          initialMedicine = med,
          onDismiss = { editingMedicine = null },
          onSave = { updated -> viewModel.saveMedicine(updated) },
          onDelete = { toDelete -> viewModel.deleteMedicine(toDelete) },
        )
      }

      restockingMedicine?.let { med ->
        QuickRestockDialog(
          medicine = med,
          onDismiss = { restockingMedicine = null },
          onConfirmRestock = { qty -> viewModel.restockMedicine(med, qty) },
        )
      }

      mrpExpiryMedicine?.let { med ->
        MrpExpiryBackDialog(
          medicine = med,
          onDismiss = { mrpExpiryMedicine = null },
          onUpdateMrpAndExpiry = { newMrp, newExp, newBatch ->
            viewModel.updateMrpAndExpiry(med, newMrp, newExp, newBatch)
          },
          onReturnExpiryStock = { qty, reason ->
            viewModel.returnExpiryStock(med, qty, reason)
          },
        )
      }

      deletingMedicine?.let { med ->
        androidx.compose.material3.AlertDialog(
          onDismissRequest = { deletingMedicine = null },
          title = { Text("Delete Medicine?") },
          text = {
            Text("Remove ${med.brandName} (${med.batchNo}) from inventory? This will be logged in the Audit Log.")
          },
          confirmButton = {
            androidx.compose.material3.Button(
              onClick = {
                viewModel.deleteMedicine(med)
                deletingMedicine = null
              },
              colors =
                androidx.compose.material3.ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.error
                ),
            ) {
              Text("Delete")
            }
          },
          dismissButton = {
            androidx.compose.material3.TextButton(onClick = { deletingMedicine = null }) {
              Text("Cancel")
            }
          },
        )
      }

      posState.previewInvoice?.let { invoice ->
        val items = viewModel.parseInvoiceItems(invoice)
        InvoicePreviewDialog(
          invoice = invoice,
          items = items,
          storeProfile = storeProfile,
          onDismiss = viewModel::dismissInvoicePreview,
          onPrint = { InvoiceShareAndPrint.printInvoice(context, invoice, items, storeProfile) },
          onCopyWhatsApp = {
            val text = InvoiceShareAndPrint.formatWhatsAppReceipt(invoice, items, storeProfile)
            InvoiceShareAndPrint.copyToClipboard(context, "WhatsApp Bill", text)
            viewModel.notifyMessage("Bill copied for WhatsApp")
          },
          onShare = {
            val text = InvoiceShareAndPrint.formatWhatsAppReceipt(invoice, items, storeProfile)
            InvoiceShareAndPrint.shareReceiptText(context, text)
          },
        )
      }
    }
  }
}

@Composable
private fun FaPharmaxTopBar(
  role: UserRole,
  remainingSeconds: Int,
  showBack: Boolean,
  onBackClick: () -> Unit,
  onLockClick: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().statusBarsPadding(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (showBack) {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("top_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Dashboard",
            )
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Surface(
            modifier = Modifier.widthIn(max = 172.dp),
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          ) {
            Image(
              painter = painterResource(id = R.drawable.fa_pharmax_logo),
              contentDescription = "FA Pharmax logo",
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).height(32.dp),
              contentScale = ContentScale.Fit,
            )
          }
          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
              text = "FA Pharmax",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Smart Pharmacy Management",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Medicine Stock • Expiry • Inventory & Bills",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Column(
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilledTonalButton(
            onClick = onLockClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("lock_app_button"),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Icon(
              Icons.Filled.Lock,
              contentDescription = "Lock App",
              modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Lock", style = MaterialTheme.typography.labelMedium)
          }

          val mins = remainingSeconds / 60
          val secs = remainingSeconds % 60
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Surface(
              color =
                if (role == UserRole.OWNER) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(6.dp),
            ) {
              Text(
                text = role.badgeLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color =
                  if (role == UserRole.OWNER) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
              )
            }
            Text(
              text = String.format(Locale.US, "%d:%02d", mins, secs),
              fontFamily = JetBrainsMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
  }
}

private fun tabIcon(tab: AppTab, selected: Boolean) =
  when (tab) {
    AppTab.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
    AppTab.INVENTORY -> if (selected) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2
    AppTab.POS -> if (selected) Icons.Filled.PointOfSale else Icons.Outlined.PointOfSale
    AppTab.ADMIN -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
  }
