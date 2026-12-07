package com.example.data.remote

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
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

  private fun readResString(context: Context, resName: String): String =
    runCatching {
      val resId = context.resources.getIdentifier(resName, "string", context.packageName)
      if (resId != 0) context.getString(resId).trim() else ""
    }.getOrDefault("")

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

      val resourceOptions = FirebaseOptions.fromResource(appCtx)
      if (resourceOptions != null) {
        return Result.success(FirebaseApp.initializeApp(appCtx, resourceOptions))
      }

      val appId = readResString(appCtx, "google_app_id")
      val apiKey = readResString(appCtx, "google_api_key")
      if (appId.isBlank() || apiKey.isBlank()) {
        val msg = "Missing Firebase config (google_app_id / google_api_key) from google-services.json"
        lastErrorDetail = msg
        recordNotice(msg)
        return Result.failure(IllegalStateException(msg))
      }

      val builder =
        FirebaseOptions.Builder()
          .setApplicationId(appId)
          .setApiKey(apiKey)

      val projectId = readResString(appCtx, "project_id")
      if (projectId.isNotBlank()) builder.setProjectId(projectId)

      val senderId = readResString(appCtx, "gcm_defaultSenderId")
      if (senderId.isNotBlank()) builder.setGcmSenderId(senderId)

      val storageBucket = readResString(appCtx, "google_storage_bucket")
      if (storageBucket.isNotBlank()) builder.setStorageBucket(storageBucket)

      val manualApp = FirebaseApp.initializeApp(appCtx, builder.build())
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
    val app = ensureInitializedResult(context).getOrElse { err ->
      return Result.failure(err)
    }
    return try {
      Result.success(FirebaseAuth.getInstance(app))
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
    val app = ensureInitializedResult(context).getOrElse { err ->
      return Result.failure(err)
    }
    return try {
      val appCtx = context.applicationContext ?: context
      val dbId = readResString(appCtx, "firestore_database_id")
      val firestore =
        if (dbId.isNotBlank()) {
          FirebaseFirestore.getInstance(app, dbId)
        } else {
          FirebaseFirestore.getInstance(app)
        }
      runCatching {
        val settings =
          FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(
              PersistentCacheSettings.newBuilder()
                .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                .build()
            )
            .build()
        firestore.firestoreSettings = settings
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
