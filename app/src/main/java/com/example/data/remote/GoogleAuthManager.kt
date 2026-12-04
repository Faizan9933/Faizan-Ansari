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
  private fun safeCredentialManager(): CredentialManager? =
    try {
      CredentialManager.create(appContext)
    } catch (t: Throwable) {
      Log.w("GoogleAuthManager", "CredentialManager unavailable on device", t)
      null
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
          "Firebase Auth listener failed (${t.localizedMessage ?: "offline"}). Running offline."
        )
      }
    awaitClose { runCatching { auth.removeAuthStateListener(listener) } }
  }

  fun currentUser(): CloudAuthUser? =
    runCatching { safeAuth()?.currentUser?.toCloudAuthUser() }.getOrNull()

  private fun webClientId(): String =
    runCatching {
      val resId = appContext.resources.getIdentifier("default_web_client_id", "string", appContext.packageName)
      if (resId != 0) appContext.getString(resId) else ""
    }.getOrDefault("")

  suspend fun attemptAutoSignIn(activityContext: Context): Result<CloudAuthUser?> {
    val auth = safeAuth() ?: return Result.success(null)
    val existing = runCatching { auth.currentUser }.getOrNull()
    if (existing != null) {
      return Result.success(existing.toCloudAuthUser())
    }
    val clientId = webClientId()
    if (clientId.isBlank()) {
      return Result.success(null)
    }
    val credManager = safeCredentialManager() ?: return Result.success(null)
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
      safeAuth()
        ?: return Result.failure(
          IllegalStateException("Firebase Auth is unavailable on this device or offline.")
        )
    val credManager =
      safeCredentialManager()
        ?: return Result.failure(
          IllegalStateException("Google Credential Manager is unavailable on this device.")
        )
    val clientId = webClientId()
    if (clientId.isBlank()) {
      return Result.failure(
        IllegalStateException(
          "Missing default_web_client_id from google-services.json. Rebuild after placing google-services.json."
        )
      )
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
      Result.failure(Exception("Google Sign-In was cancelled."))
    } catch (e: NoCredentialException) {
      Log.w("GoogleAuthManager", "No Google account available on device", e)
      Result.failure(
        Exception(
          "No Google account credential available. Ensure a Google account is signed in on this device and the app SHA-1 is added in Firebase Console."
        )
      )
    } catch (e: GetCredentialException) {
      Log.e("GoogleAuthManager", "Credential Manager error: ${e.message}", e)
      Result.failure(Exception(e.message ?: "Google Sign-In failed"))
    } catch (t: Throwable) {
      Log.e("GoogleAuthManager", "Firebase Google auth failed", t)
      Result.failure(Exception(t.localizedMessage ?: "Google Sign-In failed"))
    }
  }

  suspend fun signOut(beforeSignOutCleanup: suspend () -> Unit) {
    withContext(NonCancellable) {
      runCatching { beforeSignOutCleanup() }
      runCatching {
        safeCredentialManager()?.clearCredentialState(ClearCredentialStateRequest())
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
