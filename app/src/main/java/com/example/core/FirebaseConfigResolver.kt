package com.example.core

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException

data class FirebaseEnvironmentStatus(
  val isFirebaseInitialized: Boolean,
  val hasWebClientId: Boolean,
  val projectId: String,
  val databaseId: String,
  val webClientId: String?,
) {
  val isFullyConfigured: Boolean get() = isFirebaseInitialized && hasWebClientId
}

object FirebaseConfigResolver {
  @SuppressLint("DiscouragedApi")
  fun inspect(context: Context): FirebaseEnvironmentStatus {
    val app = FirebaseApp.getApps(context).firstOrNull()
    val webClientResId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    val webClientId = if (webClientResId != 0) {
      runCatching { context.getString(webClientResId) }.getOrNull()?.takeIf { it.isNotBlank() }
    } else null

    val dbResId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
    val dbId = if (dbResId != 0) {
      runCatching { context.getString(dbResId) }.getOrNull()?.takeIf { it.isNotBlank() } ?: "(default)"
    } else "(default)"

    return FirebaseEnvironmentStatus(
      isFirebaseInitialized = app != null,
      hasWebClientId = webClientId != null,
      projectId = app?.options?.projectId ?: "unconfigured",
      databaseId = dbId,
      webClientId = webClientId,
    )
  }

  fun getFirestoreOrNull(context: Context): FirebaseFirestore? {
    val status = inspect(context)
    if (!status.isFirebaseInitialized) return null
    return runCatching {
      if (status.databaseId == "(default)") {
        FirebaseFirestore.getInstance()
      } else {
        FirebaseFirestore.getInstance(status.databaseId)
      }
    }.getOrNull()
  }

  fun formatFirestoreError(error: Throwable, operation: String, path: String): String {
    if (error is FirebaseFirestoreException) {
      return when (error.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
          "Access denied on $path. Please verify Firestore rules and sign in with an authorized account."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
          "Network unavailable while reaching $path. Cached data remains visible."
        FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
          "Firestore index or precondition missing for $path: ${error.localizedMessage}"
        else -> "${error.code.name} on $path: ${error.localizedMessage ?: "Unknown error"}"
      }
    }
    return error.localizedMessage ?: "Operation $operation failed on $path."
  }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
