package com.example.data.remote

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object FirebaseSafeInitializer {
  private const val TAG = "FirebaseSafeInit"

  private val _startupNotice = MutableStateFlow<String?>(null)
  val startupNotice: StateFlow<String?> = _startupNotice.asStateFlow()

  fun recordNotice(message: String) {
    if (message.isNotBlank()) {
      _startupNotice.value = message
    }
  }

  fun clearNotice() {
    _startupNotice.value = null
  }

  fun ensureInitialized(context: Context): FirebaseApp? {
    return try {
      val appCtx = context.applicationContext ?: context
      if (FirebaseApp.getApps(appCtx).isEmpty()) {
        FirebaseApp.initializeApp(appCtx)
      } else {
        FirebaseApp.getInstance()
      }
    } catch (t: Throwable) {
      Log.e(TAG, "FirebaseApp.initializeApp failed safely; continuing offline", t)
      recordNotice("Cloud services unavailable (${t.localizedMessage ?: "Firebase init error"}). Running 100% offline.")
      null
    }
  }

  fun safeAuth(context: Context): FirebaseAuth? {
    return try {
      ensureInitialized(context) ?: return null
      FirebaseAuth.getInstance()
    } catch (t: Throwable) {
      Log.e(TAG, "FirebaseAuth.getInstance failed safely; continuing offline", t)
      recordNotice("Google Sign-In unavailable (${t.localizedMessage ?: "Auth init error"}). Running 100% offline.")
      null
    }
  }

  fun safeFirestore(context: Context): FirebaseFirestore? {
    return try {
      ensureInitialized(context) ?: return null
      val appCtx = context.applicationContext ?: context
      val dbIdRes = appCtx.resources.getIdentifier("firestore_database_id", "string", appCtx.packageName)
      if (dbIdRes != 0) {
        val dbId = appCtx.getString(dbIdRes)
        if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else FirebaseFirestore.getInstance()
      } else {
        FirebaseFirestore.getInstance()
      }
    } catch (t: Throwable) {
      Log.e(TAG, "FirebaseFirestore.getInstance failed safely; continuing offline", t)
      recordNotice("Cloud Firestore unavailable (${t.localizedMessage ?: "Firestore init error"}). Running 100% offline.")
      null
    }
  }
}
