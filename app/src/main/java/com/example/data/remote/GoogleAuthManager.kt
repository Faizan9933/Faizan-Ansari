package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class CloudAuthUser(
  val uid: String,
  val displayName: String,
  val email: String,
)

class GoogleAuthManager(private val appContext: Context) {
  private fun safeCredentialManagerResult(): Result<CredentialManager> =
    try {
      Result.success(CredentialManager.create(appContext))
    } catch (t: Throwable) {
      Log.e("GoogleAuthManager", "CredentialManager.create failed", t)
      Result.failure(
        IllegalStateException("${t::class.java.simpleName}: ${t.message ?: t.toString()}", t)
      )
    }

  private fun safeAuth(): FirebaseAuth? = FirebaseSafeInitializer.safeAuth(appContext)

  val authState: Flow<CloudAuthUser?> = callbackFlow {
    val auth = safeAuth()
    if (auth == null) {
      trySend(null)
      close()
      return@callbackFlow
    }
    val listener =
      FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = runCatching { firebaseAuth.currentUser?.toCloudAuthUser() }.getOrNull()
        trySend(user)
      }
    trySend(runCatching { auth.currentUser?.toCloudAuthUser() }.getOrNull())
    runCatching { auth.addAuthStateListener(listener) }
      .onFailure { t ->
        Log.e("GoogleAuthManager", "Failed to attach AuthStateListener", t)
        FirebaseSafeInitializer.recordNotice(
          "AuthStateListener error: ${t::class.java.simpleName}: ${t.message ?: t.toString()}"
        )
      }
    awaitClose { runCatching { auth.removeAuthStateListener(listener) } }
  }

  fun currentUser(): CloudAuthUser? =
    runCatching { safeAuth()?.currentUser?.toCloudAuthUser() }.getOrNull()

  private fun webClientIdResult(): Result<String> =
    try {
      val resId =
        appContext.resources.getIdentifier("default_web_client_id", "string", appContext.packageName)
      val clientId = if (resId != 0) appContext.getString(resId).trim() else ""
      if (clientId.isBlank()) {
        Result.failure(
          IllegalStateException("default_web_client_id is missing or empty. Check google-services.json.")
        )
      } else {
        Result.success(clientId)
      }
    } catch (t: Throwable) {
      Result.failure(
        IllegalStateException(
          "Failed to read default_web_client_id: ${t::class.java.simpleName}: ${t.message}",
          t,
        )
      )
    }

  suspend fun attemptAutoSignIn(activityContext: Context): Result<CloudAuthUser?> {
    val auth = safeAuth() ?: return Result.success(null)
    val existing = runCatching { auth.currentUser }.getOrNull()
    if (existing != null) {
      return Result.success(existing.toCloudAuthUser())
    }
    val clientId = webClientIdResult().getOrNull() ?: return Result.success(null)
    val credManager = safeCredentialManagerResult().getOrNull() ?: return Result.success(null)
    return try {
      val googleIdOption =
        GetGoogleIdOption.Builder()
          .setFilterByAuthorizedAccounts(true)
          .setServerClientId(clientId)
          .setAutoSelectEnabled(true)
          .build()

      val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
      val result = credManager.getCredential(activityContext, request)
      val firebaseUser = exchangeGoogleCredential(auth, result.credential)
      Result.success(firebaseUser.toCloudAuthUser())
    } catch (e: CancellationException) {
      throw e
    } catch (e: NoCredentialException) {
      Log.d("GoogleAuthManager", "No previously authorized Google credential found for silent sign-in", e)
      Result.success(null)
    } catch (e: GetCredentialCancellationException) {
      Log.w("GoogleAuthManager", "Auto sign-in cancelled", e)
      Result.success(null)
    } catch (t: Throwable) {
      Log.w("GoogleAuthManager", "Silent auto sign-in skipped", t)
      Result.success(null)
    }
  }

  suspend fun signInWithGoogle(activityContext: Context): Result<CloudAuthUser> {
    val auth =
      FirebaseSafeInitializer.safeAuthResult(appContext).getOrElse { err ->
        return Result.failure(err)
      }
    val credManager =
      safeCredentialManagerResult().getOrElse { err ->
        return Result.failure(err)
      }
    val clientId =
      webClientIdResult().getOrElse { err ->
        return Result.failure(err)
      }
    return try {
      val signInOption = GetSignInWithGoogleOption.Builder(clientId).build()
      val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
      val result = credManager.getCredential(activityContext, request)
      val firebaseUser = exchangeGoogleCredential(auth, result.credential)
      Result.success(firebaseUser.toCloudAuthUser())
    } catch (e: CancellationException) {
      throw e
    } catch (e: GetCredentialCancellationException) {
      Log.w("GoogleAuthManager", "Google Sign-In cancelled by user", e)
      Result.failure(Exception("${e::class.java.simpleName}: ${e.message ?: "Sign-In cancelled"}", e))
    } catch (e: GetCredentialException) {
      Log.e("GoogleAuthManager", "Credential Manager error: ${e::class.java.simpleName}: ${e.message}", e)
      Result.failure(Exception("${e::class.java.simpleName} (${e.type}): ${e.message ?: e.toString()}", e))
    } catch (t: Throwable) {
      val detail = "${t::class.java.simpleName}: ${t.message ?: t.localizedMessage ?: t.toString()}"
      Log.e("GoogleAuthManager", "Firebase Google auth failed: $detail", t)
      Result.failure(Exception(detail, t))
    }
  }

  suspend fun signOut(beforeSignOutCleanup: suspend () -> Unit) {
    withContext(NonCancellable) {
      runCatching { beforeSignOutCleanup() }
      runCatching {
        safeCredentialManagerResult().getOrNull()?.clearCredentialState(ClearCredentialStateRequest())
      }.onFailure { err ->
        Log.w("GoogleAuthManager", "Failed to clear Credential Manager state", err)
      }
      runCatching { safeAuth()?.signOut() }
    }
  }

  private suspend fun exchangeGoogleCredential(
    auth: FirebaseAuth,
    credential: Credential,
  ): FirebaseUser {
    if (credential is CustomCredential &&
      credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
      val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
      val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
      val authResult = auth.signInWithCredential(firebaseCredential).await()
      return authResult.user ?: throw IllegalStateException("Firebase user missing after Google Sign-In")
    }
    throw IllegalStateException("Unexpected credential type: ${credential.type}")
  }

  private fun FirebaseUser.toCloudAuthUser(): CloudAuthUser =
    CloudAuthUser(
      uid = uid,
      displayName = displayName?.takeIf { it.isNotBlank() } ?: (email ?: "Store Account"),
      email = email.orEmpty(),
    )
}
