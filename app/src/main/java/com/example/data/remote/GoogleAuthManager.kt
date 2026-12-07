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
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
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
  val providerLabel: String = "Email",
  val hasPasswordProvider: Boolean = false,
  val hasGoogleProvider: Boolean = false,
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
      val clientId = FirebaseSafeInitializer.resolveWebClientId(appContext)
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
          "Failed to resolve default_web_client_id: ${t::class.java.simpleName}: ${t.message}",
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

  suspend fun signInWithEmail(email: String, password: String): Result<CloudAuthUser> {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
      return Result.failure(IllegalArgumentException("Enter a valid email address"))
    }
    if (password.length < 6) {
      return Result.failure(IllegalArgumentException("Password must be at least 6 characters"))
    }
    val auth =
      FirebaseSafeInitializer.safeAuthResult(appContext).getOrElse { err ->
        return Result.failure(err)
      }
    return try {
      val result = auth.signInWithEmailAndPassword(cleanEmail, password).await()
      val user = result.user ?: throw IllegalStateException("Firebase user missing after sign-in")
      Result.success(user.toCloudAuthUser())
    } catch (e: CancellationException) {
      throw e
    } catch (e: FirebaseAuthException) {
      Result.failure(Exception(formatFirebaseAuthError(e), e))
    } catch (t: Throwable) {
      val detail = "${t::class.java.simpleName}: ${t.message ?: t.localizedMessage ?: t.toString()}"
      Result.failure(Exception(detail, t))
    }
  }

  suspend fun signUpWithEmail(email: String, password: String): Result<CloudAuthUser> {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
      return Result.failure(IllegalArgumentException("Enter a valid email address"))
    }
    if (password.length < 6) {
      return Result.failure(IllegalArgumentException("Password must be at least 6 characters"))
    }
    val auth =
      FirebaseSafeInitializer.safeAuthResult(appContext).getOrElse { err ->
        return Result.failure(err)
      }
    return try {
      val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
      val user = result.user ?: throw IllegalStateException("Firebase user missing after account creation")
      Result.success(user.toCloudAuthUser())
    } catch (e: CancellationException) {
      throw e
    } catch (e: FirebaseAuthException) {
      Result.failure(Exception(formatFirebaseAuthError(e), e))
    } catch (t: Throwable) {
      val detail = "${t::class.java.simpleName}: ${t.message ?: t.localizedMessage ?: t.toString()}"
      Result.failure(Exception(detail, t))
    }
  }

  suspend fun sendPasswordReset(email: String): Result<Unit> {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
      return Result.failure(IllegalArgumentException("Enter your email address first to reset password"))
    }
    val auth =
      FirebaseSafeInitializer.safeAuthResult(appContext).getOrElse { err ->
        return Result.failure(err)
      }
    return try {
      auth.sendPasswordResetEmail(cleanEmail).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: FirebaseAuthException) {
      Result.failure(Exception(formatFirebaseAuthError(e), e))
    } catch (t: Throwable) {
      val detail = "${t::class.java.simpleName}: ${t.message ?: t.localizedMessage ?: t.toString()}"
      Result.failure(Exception(detail, t))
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
      val credential =
        try {
          val signInOption = GetSignInWithGoogleOption.Builder(clientId).build()
          val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
          credManager.getCredential(activityContext, request).credential
        } catch (primaryErr: NoCredentialException) {
          Log.w("GoogleAuthManager", "GetSignInWithGoogleOption found no credential; trying GetGoogleIdOption", primaryErr)
          val fallbackOption =
            GetGoogleIdOption.Builder()
              .setFilterByAuthorizedAccounts(false)
              .setServerClientId(clientId)
              .build()
          val fallbackRequest = GetCredentialRequest.Builder().addCredentialOption(fallbackOption).build()
          credManager.getCredential(activityContext, fallbackRequest).credential
        }
      val firebaseUser = exchangeGoogleCredential(auth, credential)
      Result.success(firebaseUser.toCloudAuthUser())
    } catch (e: CancellationException) {
      throw e
    } catch (e: GetCredentialCancellationException) {
      Log.w("GoogleAuthManager", "Google Sign-In cancelled by user", e)
      Result.failure(Exception("Google Sign-In cancelled.", e))
    } catch (e: NoCredentialException) {
      Log.e("GoogleAuthManager", "NoCredentialException during Google Sign-In", e)
      Result.failure(
        Exception(
          "No Google account available on this device or SHA-1 fingerprint not registered (${e.message ?: "NoCredentialException"}). Please use Email & Password Sign-In above.",
          e,
        )
      )
    } catch (e: GetCredentialException) {
      Log.e("GoogleAuthManager", "Credential Manager error: ${e::class.java.simpleName}: ${e.message}", e)
      val raw = e.message ?: e.toString()
      val hint =
        if (raw.contains("10") || raw.contains("DEVELOPER_ERROR", ignoreCase = true) || raw.contains("reauth", ignoreCase = true)) {
          " • Verify SHA-1 in Firebase Console or use Email & Password Sign-In."
        } else {
          ""
        }
      Result.failure(Exception("Google Sign-In failed (${e.type}): $raw$hint", e))
    } catch (t: Throwable) {
      val detail = "${t::class.java.simpleName}: ${t.message ?: t.localizedMessage ?: t.toString()}"
      Log.e("GoogleAuthManager", "Firebase Google auth failed: $detail", t)
      Result.failure(Exception(detail, t))
    }
  }

  suspend fun reauthenticateWithPassword(password: String): Result<Unit> {
    if (password.isBlank()) {
      return Result.failure(IllegalArgumentException("Enter your account password to verify."))
    }
    val auth =
      FirebaseSafeInitializer.safeAuthResult(appContext).getOrElse { err ->
        return Result.failure(err)
      }
    val user =
      auth.currentUser
        ?: return Result.failure(IllegalStateException("No signed-in account found. Please sign in first."))
    val email =
      user.email?.trim()?.takeIf { it.isNotBlank() }
        ?: return Result.failure(
          IllegalStateException("No email address linked to this account. Verify using Google Sign-In instead.")
        )
    return try {
      val credential = EmailAuthProvider.getCredential(email, password)
      user.reauthenticate(credential).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: FirebaseAuthException) {
      val msg =
        if (e.errorCode in setOf("ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD")) {
          "Incorrect account password. Please try again."
        } else {
          formatFirebaseAuthError(e)
        }
      Result.failure(Exception(msg, e))
    } catch (t: Throwable) {
      val detail = "${t::class.java.simpleName}: ${t.message ?: t.localizedMessage ?: t.toString()}"
      Result.failure(Exception(detail, t))
    }
  }

  suspend fun reauthenticateWithGoogle(activityContext: Context): Result<Unit> {
    val auth =
      FirebaseSafeInitializer.safeAuthResult(appContext).getOrElse { err ->
        return Result.failure(err)
      }
    val user =
      auth.currentUser
        ?: return Result.failure(IllegalStateException("No signed-in account found. Please sign in first."))
    val credManager =
      safeCredentialManagerResult().getOrElse { err ->
        return Result.failure(err)
      }
    val clientId =
      webClientIdResult().getOrElse { err ->
        return Result.failure(err)
      }
    return try {
      val credential =
        try {
          val signInOption = GetSignInWithGoogleOption.Builder(clientId).build()
          val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
          credManager.getCredential(activityContext, request).credential
        } catch (primaryErr: NoCredentialException) {
          Log.w("GoogleAuthManager", "GetSignInWithGoogleOption found no credential; trying GetGoogleIdOption", primaryErr)
          val fallbackOption =
            GetGoogleIdOption.Builder()
              .setFilterByAuthorizedAccounts(false)
              .setServerClientId(clientId)
              .build()
          val fallbackRequest = GetCredentialRequest.Builder().addCredentialOption(fallbackOption).build()
          credManager.getCredential(activityContext, fallbackRequest).credential
        }
      if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        user.reauthenticate(firebaseCredential).await()
        Result.success(Unit)
      } else {
        Result.failure(IllegalStateException("Unexpected credential type: ${credential.type}"))
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: GetCredentialCancellationException) {
      Result.failure(Exception("Google verification cancelled.", e))
    } catch (e: FirebaseAuthException) {
      Result.failure(Exception(formatFirebaseAuthError(e), e))
    } catch (e: GetCredentialException) {
      Result.failure(Exception("Google verification failed (${e.type}): ${e.message ?: e.toString()}", e))
    } catch (t: Throwable) {
      val detail = "${t::class.java.simpleName}: ${t.message ?: t.localizedMessage ?: t.toString()}"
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

  private fun formatFirebaseAuthError(e: FirebaseAuthException): String {
    return when (e.errorCode) {
      "ERROR_OPERATION_NOT_ALLOWED" ->
        "Email/Password sign-in is disabled in Firebase Console. Enable it under Authentication -> Sign-in method."
      "ERROR_INVALID_CREDENTIAL",
      "ERROR_WRONG_PASSWORD",
      "ERROR_USER_NOT_FOUND" ->
        "Incorrect email or password, or no account exists yet for this email. Switch to 'Create Account' above to register, or tap 'Forgot Password?'."
      "ERROR_INVALID_EMAIL" ->
        "Please enter a valid email address."
      "ERROR_EMAIL_ALREADY_IN_USE" ->
        "An account with this email already exists. Switch to 'Sign In' above."
      "ERROR_WEAK_PASSWORD" ->
        "Password is too weak. Please enter at least 6 characters."
      "ERROR_NETWORK_REQUEST_FAILED" ->
        "Network unavailable. Check your internet connection and try again."
      "ERROR_TOO_MANY_REQUESTS" ->
        "Too many failed sign-in attempts. Please wait a moment or tap 'Forgot Password?'."
      "ERROR_USER_MISMATCH" ->
        "The selected account does not match the currently signed-in account."
      else -> "${e.errorCode}: ${e.message ?: e.localizedMessage ?: "Authentication failed"}"
    }
  }

  private fun FirebaseUser.toCloudAuthUser(): CloudAuthUser {
    val isGoogle = providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }
    val isPassword = providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
    return CloudAuthUser(
      uid = uid,
      displayName = displayName?.takeIf { it.isNotBlank() } ?: (email ?: "Store Account"),
      email = email.orEmpty(),
      providerLabel = when {
        isGoogle && isPassword -> "Google + Email"
        isGoogle -> "Google"
        else -> "Email"
      },
      hasPasswordProvider = isPassword || (!isGoogle && !email.isNullOrBlank()),
      hasGoogleProvider = isGoogle,
    )
  }
}
