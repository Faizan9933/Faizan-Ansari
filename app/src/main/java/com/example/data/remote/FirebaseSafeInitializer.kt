package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object FirebaseSafeInitializer {
  private const val TAG = "FirebaseSafeInit"

  private val _startupNotice = MutableStateFlow<String?>(null)
  val startupNotice: StateFlow<String?> = _startupNotice.asStateFlow()

  @Volatile var lastErrorDetail: String? = null
    private set

  fun recordNotice(message: String) {
    if (message.isNotBlank()) {
      _startupNotice.value = message
    }
  }

  fun clearNotice() {
    _startupNotice.value = null
  }

  private fun formatThrowable(t: Throwable): String {
    val causePart = t.cause?.let { " (cause: ${it::class.java.simpleName}: ${it.message})" }.orEmpty()
    return "${t::class.java.simpleName}: ${t.message ?: t.localizedMessage ?: "Unknown error"}$causePart"
  }

  fun ensureInitializedResult(context: Context): Result<FirebaseApp> {
    return try {
      val appCtx = context.applicationContext ?: context
      val existing = FirebaseApp.getApps(appCtx).firstOrNull()
      if (existing != null) {
        return Result.success(existing)
      }

      val initialized = FirebaseApp.initializeApp(appCtx)
      if (initialized != null) {
        return Result.success(initialized)
      }

      // Fallback explicit FirebaseOptions built from google-services generated resources
      val appId = appCtx.getString(R.string.google_app_id)
      val apiKey = appCtx.getString(R.string.google_api_key)
      val projectId = appCtx.getString(R.string.project_id)
      val senderId = appCtx.getString(R.string.gcm_defaultSenderId)
      val storageBucket = appCtx.getString(R.string.google_storage_bucket)

      val options =
        FirebaseOptions.Builder()
          .setApplicationId(appId)
          .setApiKey(apiKey)
          .setProjectId(projectId)
          .setGcmSenderId(senderId)
          .setStorageBucket(storageBucket)
          .build()

      val manualApp = FirebaseApp.initializeApp(appCtx, options)
      Result.success(manualApp)
    } catch (t: Throwable) {
      val detail = formatThrowable(t)
      lastErrorDetail = detail
      Log.e(TAG, "FirebaseApp.initializeApp failed: $detail", t)
      recordNotice("Firebase init error: $detail")
      Result.failure(IllegalStateException(detail, t))
    }
  }

  fun ensureInitialized(context: Context): FirebaseApp? =
    ensureInitializedResult(context).getOrNull()

  fun safeAuthResult(context: Context): Result<FirebaseAuth> {
    val appResult = ensureInitializedResult(context)
    if (appResult.isFailure) {
      val err = appResult.exceptionOrNull()
        ?: IllegalStateException("FirebaseApp initialization failed")
      return Result.failure(err)
    }
    return try {
      Result.success(FirebaseAuth.getInstance())
    } catch (t: Throwable) {
      val detail = formatThrowable(t)
      lastErrorDetail = detail
      Log.e(TAG, "FirebaseAuth.getInstance failed: $detail", t)
      recordNotice("FirebaseAuth error: $detail")
      Result.failure(IllegalStateException(detail, t))
    }
  }

  fun safeAuth(context: Context): FirebaseAuth? =
    safeAuthResult(context).getOrNull()

  fun safeFirestoreResult(context: Context): Result<FirebaseFirestore> {
    val appResult = ensureInitializedResult(context)
    if (appResult.isFailure) {
      val err = appResult.exceptionOrNull()
        ?: IllegalStateException("FirebaseApp initialization failed")
      return Result.failure(err)
    }
    return try {
      val appCtx = context.applicationContext ?: context
      val dbIdRes = appCtx.resources.getIdentifier("firestore_database_id", "string", appCtx.packageName)
      val firestore =
        if (dbIdRes != 0) {
          val dbId = appCtx.getString(dbIdRes)
          if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else FirebaseFirestore.getInstance()
        } else {
          FirebaseFirestore.getInstance()
        }
      Result.success(firestore)
    } catch (t: Throwable) {
      val detail = formatThrowable(t)
      lastErrorDetail = detail
      Log.e(TAG, "FirebaseFirestore.getInstance failed: $detail", t)
      recordNotice("Firestore error: $detail")
      Result.failure(IllegalStateException(detail, t))
    }
  }

  fun safeFirestore(context: Context): FirebaseFirestore? =
    safeFirestoreResult(context).getOrNull()
}
