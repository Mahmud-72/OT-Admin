package com.example.core

import android.util.Log
import androidx.annotation.StringRes
import com.example.BuildConfig
import com.example.R

/**
 * Central sanitization boundary ensuring internal Firebase paths, admin emails,
 * project identifiers, and raw exception strings never leak into user-facing UI
 * or release Logcat output.
 */
object DisplaySanitizer {
  const val ADMIN_ROLE_LABEL = "Admin"

  fun friendlySectionName(rawPath: String): String = when {
    rawPath.contains(AdminConstants.DOC_VERSION_CONTROL, ignoreCase = true) -> "Version & Update Gate"
    rawPath.contains(AdminConstants.DOC_REMOTE_FLAGS, ignoreCase = true) -> "Live Ads & Feature Flags"
    rawPath.contains(AdminConstants.DOC_IN_APP_NOTICES, ignoreCase = true) -> "In-App Notices"
    rawPath.contains(AdminConstants.DOC_SUPPORT_LINKS, ignoreCase = true) -> "Support & Legal Links"
    rawPath.contains(AdminConstants.DOC_DOMAIN_PRESETS, ignoreCase = true) -> "App Presets"
    rawPath.contains(AdminConstants.DOC_SYNC_MANIFEST, ignoreCase = true) -> "Live Sync Status"
    rawPath.contains(AdminConstants.PATH_ANNOUNCEMENTS, ignoreCase = true) -> "Broadcast Drafts"
    rawPath.contains(AdminConstants.PATH_METRICS_SNAPSHOTS, ignoreCase = true) -> "Daily Metrics"
    rawPath.contains(AdminConstants.PATH_CONFIG_HISTORY, ignoreCase = true) -> "Version History"
    rawPath.contains(AdminConstants.PATH_AUDIT_LOGS, ignoreCase = true) -> "Activity Log"
    rawPath.contains(AdminConstants.PATH_ADMIN_SECURITY, ignoreCase = true) -> "Security Settings"
    rawPath.contains(AdminConstants.PATH_ADMIN_MEMBERS, ignoreCase = true) -> "Team & Roles"
    rawPath.contains(AdminConstants.PATH_ADMIN_ACCESS_REQUESTS, ignoreCase = true) -> "Access Requests"
    rawPath.contains(AdminConstants.PATH_USERS, ignoreCase = true) -> "Cloud Users"
    else -> "App Configuration"
  }

  fun friendlyRoleLabel(roleKey: String?): String = when (roleKey?.trim()?.lowercase()) {
    "super_admin" -> "Super Admin"
    "admin" -> "Admin"
    "moderator" -> "Moderator"
    "viewer" -> "Data Viewer"
    else -> ADMIN_ROLE_LABEL
  }

  @StringRes
  fun friendlySectionRes(rawPath: String): Int = when {
    rawPath.contains(AdminConstants.DOC_VERSION_CONTROL, ignoreCase = true) -> R.string.section_version_control
    rawPath.contains(AdminConstants.DOC_REMOTE_FLAGS, ignoreCase = true) -> R.string.section_remote_flags
    rawPath.contains(AdminConstants.DOC_IN_APP_NOTICES, ignoreCase = true) -> R.string.section_in_app_notices
    rawPath.contains(AdminConstants.DOC_SUPPORT_LINKS, ignoreCase = true) -> R.string.section_support_links
    rawPath.contains(AdminConstants.DOC_DOMAIN_PRESETS, ignoreCase = true) -> R.string.section_domain_presets
    rawPath.contains(AdminConstants.DOC_SYNC_MANIFEST, ignoreCase = true) -> R.string.section_sync_status
    rawPath.contains(AdminConstants.PATH_ANNOUNCEMENTS, ignoreCase = true) -> R.string.section_broadcast_drafts
    rawPath.contains(AdminConstants.PATH_METRICS_SNAPSHOTS, ignoreCase = true) -> R.string.section_daily_metrics
    rawPath.contains(AdminConstants.PATH_CONFIG_HISTORY, ignoreCase = true) -> R.string.section_version_history
    rawPath.contains(AdminConstants.PATH_AUDIT_LOGS, ignoreCase = true) -> R.string.section_activity_log
    rawPath.contains(AdminConstants.PATH_ADMIN_SECURITY, ignoreCase = true) -> R.string.section_security_settings
    rawPath.contains(AdminConstants.PATH_ADMIN_MEMBERS, ignoreCase = true) -> R.string.section_team_members
    rawPath.contains(AdminConstants.PATH_ADMIN_ACCESS_REQUESTS, ignoreCase = true) -> R.string.section_access_requests
    else -> R.string.section_app_config
  }

  fun safeLogWarn(tag: String, message: String, throwable: Throwable? = null) {
    if (!BuildConfig.DEBUG) return
    if (throwable != null) Log.w(tag, message, throwable) else Log.w(tag, message)
  }

  fun safeLogError(tag: String, message: String, throwable: Throwable? = null) {
    if (!BuildConfig.DEBUG) return
    if (throwable != null) Log.e(tag, message, throwable) else Log.e(tag, message)
  }
}
