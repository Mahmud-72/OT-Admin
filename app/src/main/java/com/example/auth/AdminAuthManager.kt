package com.example.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.core.AdminConstants
import com.example.core.DisplaySanitizer
import com.example.core.FirebaseConfigResolver
import com.example.core.findActivity
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface AdminAuthState {
  data object Checking : AdminAuthState
  data object SetupRequired : AdminAuthState
  data object SignedOut : AdminAuthState
  data object Unauthorized : AdminAuthState
  data class Authorized(val user: FirebaseUser) : AdminAuthState
  data class Error(val message: String) : AdminAuthState
}

/**
 * Zero hardcoded emails — authorization is enforced strictly by Firestore Security Rules.
 * After Google Sign-In succeeds, a lightweight 1-read probe verifies admin rule access.
 * Any PERMISSION_DENIED immediately signs out and clears credentials.
 */
class AdminAuthManager(private val context: Context) {
  private val credentialManager = CredentialManager.create(context)

  private suspend fun verifyAdminViaFirestoreRules(user: FirebaseUser): AdminAuthState {
    val db = FirebaseConfigResolver.getFirestoreOrNull(context) ?: return AdminAuthState.SetupRequired
    return try {
      db.collection(AdminConstants.PATH_AUDIT_LOGS)
        .limit(1L)
        .get()
        .await()
      AdminAuthState.Authorized(user = user)
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: FirebaseFirestoreException) {
      if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        signOut()
        AdminAuthState.Unauthorized
      } else {
        // Offline / transient network error on already signed-in Firebase session:
        // Allow session to open with cached Read-Saver data (server rules still guard every write/read).
        DisplaySanitizer.safeLogWarn("Auth", "Rule probe deferred due to network")
        AdminAuthState.Authorized(user = user)
      }
    } catch (e: Exception) {
      DisplaySanitizer.safeLogWarn("Auth", "Rule probe deferred")
      AdminAuthState.Authorized(user = user)
    }
  }

  suspend fun attemptSilentSignIn(): AdminAuthState {
    val env = FirebaseConfigResolver.inspect(context)
    if (!env.isFullyConfigured || env.webClientId == null) {
      return AdminAuthState.SetupRequired
    }
    val existing = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    if (existing != null) {
      return verifyAdminViaFirestoreRules(existing)
    }
    val activity = context.findActivity() ?: return AdminAuthState.SignedOut
    return try {
      val option = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(env.webClientId)
        .setAutoSelectEnabled(false)
        .build()
      val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
      val response = credentialManager.getCredential(activity, request)
      handleCredential(response.credential)
    } catch (ce: CancellationException) {
      throw ce
    } catch (_: NoCredentialException) {
      AdminAuthState.SignedOut
    } catch (e: GetCredentialCancellationException) {
      DisplaySanitizer.safeLogWarn("Auth", "Silent sign-in cancelled", e)
      AdminAuthState.SignedOut
    } catch (e: Exception) {
      DisplaySanitizer.safeLogWarn("Auth", "Silent sign-in skipped")
      AdminAuthState.SignedOut
    }
  }

  suspend fun signInInteractive(hostContext: Context): AdminAuthState {
    val env = FirebaseConfigResolver.inspect(hostContext)
    if (!env.isFullyConfigured || env.webClientId == null) {
      return AdminAuthState.SetupRequired
    }
    val activity = hostContext.findActivity()
      ?: return AdminAuthState.Error("Unable to open sign-in dialog right now.")

    return try {
      val option = GetSignInWithGoogleOption.Builder(env.webClientId).build()
      val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
      val response = credentialManager.getCredential(activity, request)
      handleCredential(response.credential)
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: GetCredentialCancellationException) {
      DisplaySanitizer.safeLogWarn("Auth", "Interactive Google Sign-In cancelled", e)
      AdminAuthState.SignedOut
    } catch (e: GetCredentialException) {
      DisplaySanitizer.safeLogWarn("Auth", "Credential Manager error", e)
      AdminAuthState.Error("Sign-in could not be completed. Please try again.")
    } catch (e: Exception) {
      DisplaySanitizer.safeLogError("Auth", "Unexpected Google Sign-In failure", e)
      AdminAuthState.Error("Sign-in failed. Please try again.")
    }
  }

  /**
   * Used by Forgot PIN recovery: re-verifies ownership via Google Sign-In
   * and confirms the returned Firebase UID matches the currently active admin UID.
   */
  suspend fun reverifyCurrentUser(hostContext: Context, expectedUid: String): Result<Unit> {
    val env = FirebaseConfigResolver.inspect(hostContext)
    if (!env.isFullyConfigured || env.webClientId == null) {
      return Result.failure(IllegalStateException("Google Sign-In is not configured."))
    }
    val activity = hostContext.findActivity()
      ?: return Result.failure(IllegalStateException("Unable to open Google verification."))
    return try {
      val option = GetSignInWithGoogleOption.Builder(env.webClientId).build()
      val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
      val response = credentialManager.getCredential(activity, request)
      val cred = response.credential
      if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        return Result.failure(SecurityException("Invalid Google credential."))
      }
      val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
      val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
      val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCred).await()
      val uid = authResult.user?.uid.orEmpty()
      if (uid != expectedUid) {
        signOut()
        return Result.failure(SecurityException("Selected account does not match the active session."))
      }
      Result.success(Unit)
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: GetCredentialCancellationException) {
      DisplaySanitizer.safeLogWarn("Auth", "Re-verification cancelled", e)
      Result.failure(Exception("Verification cancelled."))
    } catch (e: Exception) {
      Result.failure(Exception("Google verification failed. Please try again."))
    }
  }

  private suspend fun handleCredential(credential: androidx.credentials.Credential): AdminAuthState {
    if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
      return AdminAuthState.Error("Unexpected credential returned.")
    }
    val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
    val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
    val result = FirebaseAuth.getInstance().signInWithCredential(firebaseCred).await()
    val user = result.user ?: return AdminAuthState.Error("Sign-in returned an empty session.")
    return verifyAdminViaFirestoreRules(user)
  }

  suspend fun signOut() {
    withContext(NonCancellable) {
      runCatching { FirebaseAuth.getInstance().signOut() }
      runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
    }
  }
}
