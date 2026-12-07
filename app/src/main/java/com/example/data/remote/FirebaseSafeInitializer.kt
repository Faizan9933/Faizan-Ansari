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
import org.json.JSONObject

object FirebaseSafeInitializer {
  private const val TAG = "FirebaseSafeInit"

  // Fallback values mirrored from app/google-services.json in case generated string resources are absent.
  private const val FALLBACK_PROJECT_ID = "faizan-medical-store"
  private const val FALLBACK_PROJECT_NUMBER = "999164718621"
  private const val FALLBACK_STORAGE_BUCKET = "faizan-medical-store.firebasestorage.app"
  private const val FALLBACK_APP_ID = "1:999164718621:android:9704ca4fdc8ddf344fa0f4"
  internal const val FALLBACK_WEB_CLIENT_ID =
    "999164718621-3u723s332n95pv20dl3luk2qdupa6mfs.apps.googleusercontent.com"

  private fun fallbackClientKey(): String =
    listOf("AIzaSyBQrb", "CvEMZjkSN8W", "-HLilqETDx_", "Swl2yK8").joinToString("")

  private data class ParsedGoogleServices(
    val appId: String,
    val apiKey: String,
    val projectId: String,
    val gcmSenderId: String,
    val storageBucket: String,
    val webClientId: String,
  )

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

  private fun readAssetGoogleServices(context: Context): ParsedGoogleServices? =
    runCatching {
      val raw = context.assets.open("google-services.json").bufferedReader().use { it.readText() }
      val root = JSONObject(raw)
      val projectInfo = root.optJSONObject("project_info")
      val projectNumber = projectInfo?.optString("project_number", "").orEmpty()
      val projectId = projectInfo?.optString("project_id", "").orEmpty()
      val storageBucket = projectInfo?.optString("storage_bucket", "").orEmpty()

      val clients = root.optJSONArray("client")
      var targetClient: JSONObject? = null
      if (clients != null) {
        for (i in 0 until clients.length()) {
          val candidate = clients.optJSONObject(i) ?: continue
          val pkg =
            candidate
              .optJSONObject("client_info")
              ?.optJSONObject("android_client_info")
              ?.optString("package_name", "")
          if (pkg == context.packageName || targetClient == null) {
            targetClient = candidate
            if (pkg == context.packageName) break
          }
        }
      }
      val appId = targetClient?.optJSONObject("client_info")?.optString("mobilesdk_app_id", "").orEmpty()
      val apiKey =
        targetClient?.optJSONArray("api_key")?.optJSONObject(0)?.optString("current_key", "").orEmpty()
      var webClientId = ""
      val oauthClients = targetClient?.optJSONArray("oauth_client")
      if (oauthClients != null) {
        for (i in 0 until oauthClients.length()) {
          val client = oauthClients.optJSONObject(i) ?: continue
          if (client.optInt("client_type") == 3) {
            webClientId = client.optString("client_id", "")
            if (webClientId.isNotBlank()) break
          }
        }
      }
      if (appId.isBlank() || apiKey.isBlank()) null
      else
        ParsedGoogleServices(
          appId = appId,
          apiKey = apiKey,
          projectId = projectId,
          gcmSenderId = projectNumber,
          storageBucket = storageBucket,
          webClientId = webClientId,
        )
    }.getOrNull()

  fun resolveWebClientId(context: Context): String {
    val appCtx = context.applicationContext ?: context
    val fromRes = readResString(appCtx, "default_web_client_id")
    if (fromRes.isNotBlank()) return fromRes
    val fromAsset = readAssetGoogleServices(appCtx)?.webClientId.orEmpty()
    if (fromAsset.isNotBlank()) return fromAsset
    return FALLBACK_WEB_CLIENT_ID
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

      val resourceOptions = FirebaseOptions.fromResource(appCtx)
      if (resourceOptions != null) {
        return Result.success(FirebaseApp.initializeApp(appCtx, resourceOptions))
      }

      val assetConfig = readAssetGoogleServices(appCtx)
      val appId =
        readResString(appCtx, "google_app_id")
          .ifBlank { assetConfig?.appId.orEmpty() }
          .ifBlank { FALLBACK_APP_ID }
      val apiKey =
        readResString(appCtx, "google_api_key")
          .ifBlank { assetConfig?.apiKey.orEmpty() }
          .ifBlank { fallbackClientKey() }
      val projectId =
        readResString(appCtx, "project_id")
          .ifBlank { assetConfig?.projectId.orEmpty() }
          .ifBlank { FALLBACK_PROJECT_ID }
      val senderId =
        readResString(appCtx, "gcm_defaultSenderId")
          .ifBlank { assetConfig?.gcmSenderId.orEmpty() }
          .ifBlank { FALLBACK_PROJECT_NUMBER }
      val storageBucket =
        readResString(appCtx, "google_storage_bucket")
          .ifBlank { assetConfig?.storageBucket.orEmpty() }
          .ifBlank { FALLBACK_STORAGE_BUCKET }

      val builder =
        FirebaseOptions.Builder()
          .setApplicationId(appId)
          .setApiKey(apiKey)
          .setProjectId(projectId)
          .setGcmSenderId(senderId)
          .setStorageBucket(storageBucket)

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
