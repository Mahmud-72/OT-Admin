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
import com.example.data.AdminCacheAndQuotaStore
import com.example.model.AccessRequestEntry
import com.example.model.AccessRequestStatus
import com.example.model.AdminMemberProfile
import com.example.model.AdminRole
import com.example.model.MemberStatus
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
  data class RequestAccessNeeded(val user: FirebaseUser) : AdminAuthState
  data class PendingApproval(val user: FirebaseUser, val request: AccessRequestEntry) : AdminAuthState
  data class AccessRejected(val user: FirebaseUser, val request: AccessRequestEntry) : AdminAuthState
  data object Suspended : AdminAuthState
  data object Unauthorized : AdminAuthState
  data class Authorized(
    val user: FirebaseUser,
    val memberProfile: AdminMemberProfile,
  ) : AdminAuthState
  data class Error(val message: String) : AdminAuthState
}

/**
 * Zero hardcoded emails or UIDs — authorization & roles are enforced strictly by
 * Firestore Security Rules and the authoritative /admin_members/{uid} document.
 */
class AdminAuthManager(
  private val context: Context,
  private val cacheStore: AdminCacheAndQuotaStore,
) {
  private val credentialManager = CredentialManager.create(context)

  suspend fun verifyRoleViaFirestoreRules(user: FirebaseUser): AdminAuthState {
    if (!user.isEmailVerified || user.email.isNullOrBlank()) {
      signOut()
      return AdminAuthState.Unauthorized
    }
    val db = FirebaseConfigResolver.getFirestoreOrNull(context) ?: return AdminAuthState.SetupRequired

    return try {
      // 1. Check authoritative /admin_members/{uid} document (1 read).
      val memberSnap = db.collection(AdminConstants.PATH_ADMIN_MEMBERS)
        .document(user.uid)
        .get()
        .await()
      cacheStore.recordReads(1L)

      if (memberSnap.exists()) {
        val profile = AdminMemberProfile.fromMap(memberSnap.id, memberSnap.data.orEmpty())
        return if (profile.isActive) {
          cacheStore.saveCurrentMemberProfile(profile)
          AdminAuthState.Authorized(user = user, memberProfile = profile)
        } else {
          signOut()
          AdminAuthState.Suspended
        }
      }

      // 2. No member doc yet: probe Super Admin list permission on /admin_access_requests (1 read).
      val isSuperAdminVerified = try {
        db.collection(AdminConstants.PATH_ADMIN_ACCESS_REQUESTS)
          .limit(1L)
          .get()
          .await()
        cacheStore.recordReads(1L)
        true
      } catch (ce: CancellationException) {
        throw ce
      } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) false else throw e
      }

      if (isSuperAdminVerified) {
        val superProfile = AdminMemberProfile(
          uid = user.uid,
          email = user.email.orEmpty(),
          displayName = user.displayName?.takeIf { it.isNotBlank() }?.take(AdminConstants.MAX_DISPLAY_NAME_LENGTH) ?: "Super Admin",
          roleKey = AdminRole.SUPER_ADMIN.key,
          statusKey = MemberStatus.ACTIVE.key,
          extraPermissions = emptyList(),
          approvedByUid = user.uid,
        )
        cacheStore.saveCurrentMemberProfile(superProfile)
        return AdminAuthState.Authorized(user = user, memberProfile = superProfile)
      }

      // 3. Regular verified Google account: check existing own request doc (1 read).
      val reqSnap = db.collection(AdminConstants.PATH_ADMIN_ACCESS_REQUESTS)
        .document(user.uid)
        .get()
        .await()
      cacheStore.recordReads(1L)

      if (reqSnap.exists()) {
        val entry = AccessRequestEntry.fromMap(reqSnap.id, reqSnap.data.orEmpty())
        when (entry.status) {
          AccessRequestStatus.REJECTED -> AdminAuthState.AccessRejected(user = user, request = entry)
          AccessRequestStatus.PENDING, AccessRequestStatus.APPROVED -> AdminAuthState.PendingApproval(user = user, request = entry)
        }
      } else {
        AdminAuthState.RequestAccessNeeded(user = user)
      }
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: FirebaseFirestoreException) {
      if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        signOut()
        AdminAuthState.Unauthorized
      } else {
        // Transient/offline: allow cached active profile matching THIS exact UID.
        val cached = cacheStore.readCurrentMemberProfile()?.value
        if (cached != null && cached.uid == user.uid && cached.isActive) {
          DisplaySanitizer.safeLogWarn("Auth", "Role probe deferred; using cached active profile")
          AdminAuthState.Authorized(user = user, memberProfile = cached)
        } else {
          AdminAuthState.Error("Could not verify account status. Please try again.")
        }
      }
    } catch (e: Exception) {
      val cached = cacheStore.readCurrentMemberProfile()?.value
      if (cached != null && cached.uid == user.uid && cached.isActive) {
        DisplaySanitizer.safeLogWarn("Auth", "Role probe deferred")
        AdminAuthState.Authorized(user = user, memberProfile = cached)
      } else {
        AdminAuthState.Error("Could not verify account status. Please try again.")
      }
    }
  }

  suspend fun submitAccessRequest(
    user: FirebaseUser,
    displayName: String,
    requestedRole: AdminRole,
    note: String,
  ): Result<AccessRequestEntry> {
    val db = FirebaseConfigResolver.getFirestoreOrNull(context)
      ?: return Result.failure(IllegalStateException("Cloud service is not configured yet."))
    val safeRole = if (requestedRole == AdminRole.SUPER_ADMIN) AdminRole.VIEWER else requestedRole
    val cleanName = displayName.trim().take(AdminConstants.MAX_DISPLAY_NAME_LENGTH)
      .ifBlank { user.displayName?.take(AdminConstants.MAX_DISPLAY_NAME_LENGTH).orEmpty().ifBlank { "Team Member" } }
    val entry = AccessRequestEntry(
      uid = user.uid,
      email = user.email.orEmpty(),
      displayName = cleanName,
      requestedRoleKey = safeRole.key,
      note = note.trim().take(AdminConstants.MAX_REQUEST_NOTE_LENGTH),
      statusKey = AccessRequestStatus.PENDING.key,
    )
    return try {
      db.collection(AdminConstants.PATH_ADMIN_ACCESS_REQUESTS)
        .document(user.uid)
        .set(entry.toCreateMap())
        .await()
      cacheStore.recordWrites(1L)
      Result.success(entry)
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: Exception) {
      DisplaySanitizer.safeLogError("Auth", "Access request submission failed", e)
      Result.failure(Exception(FirebaseConfigResolver.formatFirestoreError(e, "create", AdminConstants.PATH_ADMIN_ACCESS_REQUESTS)))
    }
  }

  suspend fun attemptSilentSignIn(): AdminAuthState {
    val env = FirebaseConfigResolver.inspect(context)
    if (!env.isFullyConfigured || env.webClientId == null) {
      return AdminAuthState.SetupRequired
    }
    val existing = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    if (existing != null) {
      return verifyRoleViaFirestoreRules(existing)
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
    } catch (_: Exception) {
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
    } catch (_: Exception) {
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
    return verifyRoleViaFirestoreRules(user)
  }

  suspend fun signOut() {
    withContext(NonCancellable) {
      cacheStore.clearCurrentMemberProfile()
      runCatching { FirebaseAuth.getInstance().signOut() }
      runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
    }
  }
}
