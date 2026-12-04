package com.example.data.remote

import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
  CREATE,
  UPDATE,
  DELETE,
  LIST,
  GET,
  WRITE,
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String?,
): Nothing {
  if (exception is CancellationException) throw exception
  val user =
    runCatching {
      if (FirebaseApp.getApps(FirebaseApp.getInstance().applicationContext).isNotEmpty()) {
        FirebaseAuth.getInstance().currentUser
      } else {
        null
      }
    }.getOrNull()
  val providerArray = JSONArray().apply {
    user?.providerData?.forEach { info ->
      put(
        JSONObject().apply {
          put("providerId", info.providerId)
          put("displayName", info.displayName ?: "")
          put("email", info.email ?: "")
          put("photoUrl", info.photoUrl?.toString() ?: "")
        }
      )
    }
  }
  val json =
    JSONObject().apply {
      put("error", exception.message ?: exception.toString())
      put("operationType", operationType.name.lowercase())
      put("path", path ?: "")
      put(
        "authInfo",
        JSONObject().apply {
          put("userId", user?.uid ?: "")
          put("email", user?.email ?: "")
          put("emailVerified", user?.isEmailVerified ?: false)
          put("isAnonymous", user?.isAnonymous ?: false)
          put("tenantId", user?.tenantId ?: "")
          put("providerInfo", providerArray)
        },
      )
    }
  Log.e("FirestoreError", "Firestore Error: $json", exception)
  throw exception
}
