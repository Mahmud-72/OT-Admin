package com.example.model

import androidx.annotation.Keep
import com.example.core.AdminConstants
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

enum class AdminRole(val key: String) {
  SUPER_ADMIN("super_admin"),
  ADMIN("admin"),
  MODERATOR("moderator"),
  VIEWER("viewer");

  companion object {
    val requestableRoles: List<AdminRole> = listOf(ADMIN, MODERATOR, VIEWER)

    fun fromKey(raw: String?): AdminRole =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: VIEWER
  }
}

enum class MemberStatus(val key: String) {
  ACTIVE("active"),
  SUSPENDED("suspended");

  companion object {
    fun fromKey(raw: String?): MemberStatus =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: SUSPENDED
  }
}

enum class AccessRequestStatus(val key: String) {
  PENDING("pending"),
  APPROVED("approved"),
  REJECTED("rejected");

  companion object {
    fun fromKey(raw: String?): AccessRequestStatus =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
  }
}

/**
 * Bounded per-member extra permission toggles granted ONLY by Super Admin.
 * High-risk controls (Force Update, Ad Kill-Switch, Maintenance Mode,
 * Full-Screen Blocking Notice, Delete, Backup Import/Export, Team Management)
 * are intentionally NOT in this enum — they remain strictly locked to Super Admin.
 */
enum class ExtraPermission(val key: String) {
  EDIT_FLAGS("edit_flags"),
  EDIT_ADS_SAFE("edit_ads_safe"),
  EDIT_MAINTENANCE_TEXT("edit_maintenance_text"),
  EDIT_LINKS("edit_links"),
  EDIT_PRESETS("edit_presets"),
  VIEW_AUDIT("view_audit"),
  EXPORT_DATA("export_data"),
  RESTORE_DRAFT("restore_draft");

  companion object {
    fun fromKey(raw: String?): ExtraPermission? =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) }

    fun toggleableForRole(role: AdminRole): List<ExtraPermission> = when (role) {
      AdminRole.SUPER_ADMIN -> emptyList()
      AdminRole.ADMIN -> listOf(EDIT_ADS_SAFE, EDIT_PRESETS, RESTORE_DRAFT, VIEW_AUDIT)
      AdminRole.MODERATOR -> listOf(EDIT_FLAGS, EDIT_MAINTENANCE_TEXT, EDIT_LINKS)
      AdminRole.VIEWER -> listOf(EXPORT_DATA)
    }
  }
}

@Keep
@IgnoreExtraProperties
data class AdminMemberProfile(
  @DocumentId val uid: String = "",
  val email: String = "",
  val displayName: String = "",
  val roleKey: String = AdminRole.VIEWER.key,
  val statusKey: String = MemberStatus.ACTIVE.key,
  val extraPermissions: List<String> = emptyList(),
  val approvedByUid: String = "",
  val createdAtEpochMs: Long = 0L,
  val updatedAtEpochMs: Long = 0L,
) {
  val role: AdminRole get() = AdminRole.fromKey(roleKey)
  val status: MemberStatus get() = MemberStatus.fromKey(statusKey)
  val isActive: Boolean get() = status == MemberStatus.ACTIVE
  val isSuperAdmin: Boolean get() = isActive && role == AdminRole.SUPER_ADMIN

  val resolvedExtraPermissions: Set<ExtraPermission>
    get() = extraPermissions.mapNotNull { ExtraPermission.fromKey(it) }.toSet()

  fun toFirestoreMap(isNew: Boolean): Map<String, Any> = buildMap {
    put("uid", uid)
    put("email", email.trim())
    put("display_name", displayName.trim().take(AdminConstants.MAX_DISPLAY_NAME_LENGTH))
    put("role", role.key)
    put("status", status.key)
    put(
      "extra_permissions",
      extraPermissions
        .mapNotNull { ExtraPermission.fromKey(it)?.key }
        .distinct()
        .take(AdminConstants.MAX_EXTRA_PERMISSIONS),
    )
    put("approved_by_uid", approvedByUid)
    if (isNew) {
      put("created_at", FieldValue.serverTimestamp())
    }
    put("updated_at", FieldValue.serverTimestamp())
  }

  fun toJson(): JSONObject = JSONObject().apply {
    put("uid", uid)
    put("email", email)
    put("display_name", displayName)
    put("role", role.key)
    put("status", status.key)
    put("extra_permissions", JSONArray(extraPermissions.distinct()))
    put("approved_by_uid", approvedByUid)
    put("created_at_epoch_ms", createdAtEpochMs)
    put("updated_at_epoch_ms", updatedAtEpochMs)
  }

  companion object {
    fun fromMap(docId: String, data: Map<String, Any?>): AdminMemberProfile {
      val rawPerms = (data["extra_permissions"] as? List<*>)
        ?.mapNotNull { (it as? String)?.trim()?.lowercase(Locale.US) }
        ?.filter { ExtraPermission.fromKey(it) != null }
        ?.distinct()
        ?.take(AdminConstants.MAX_EXTRA_PERMISSIONS)
        .orEmpty()
      return AdminMemberProfile(
        uid = (data["uid"] as? String)?.takeIf { it.isNotBlank() } ?: docId,
        email = (data["email"] as? String).orEmpty(),
        displayName = (data["display_name"] as? String).orEmpty(),
        roleKey = (data["role"] as? String) ?: AdminRole.VIEWER.key,
        statusKey = (data["status"] as? String) ?: MemberStatus.SUSPENDED.key,
        extraPermissions = rawPerms,
        approvedByUid = (data["approved_by_uid"] as? String).orEmpty(),
        createdAtEpochMs = (data["created_at"] as? Timestamp)?.toDate()?.time
          ?: (data["created_at_epoch_ms"] as? Number)?.toLong() ?: 0L,
        updatedAtEpochMs = (data["updated_at"] as? Timestamp)?.toDate()?.time
          ?: (data["updated_at_epoch_ms"] as? Number)?.toLong() ?: 0L,
      )
    }

    fun fromJson(obj: JSONObject): AdminMemberProfile {
      val arr = obj.optJSONArray("extra_permissions") ?: JSONArray()
      val perms = buildList {
        for (i in 0 until arr.length()) {
          val v = arr.optString(i)
          if (ExtraPermission.fromKey(v) != null) add(v)
        }
      }.distinct().take(AdminConstants.MAX_EXTRA_PERMISSIONS)
      return AdminMemberProfile(
        uid = obj.optString("uid"),
        email = obj.optString("email"),
        displayName = obj.optString("display_name"),
        roleKey = obj.optString("role", AdminRole.VIEWER.key),
        statusKey = obj.optString("status", MemberStatus.SUSPENDED.key),
        extraPermissions = perms,
        approvedByUid = obj.optString("approved_by_uid"),
        createdAtEpochMs = obj.optLong("created_at_epoch_ms", 0L),
        updatedAtEpochMs = obj.optLong("updated_at_epoch_ms", 0L),
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class AccessRequestEntry(
  @DocumentId val uid: String = "",
  val email: String = "",
  val displayName: String = "",
  val requestedRoleKey: String = AdminRole.VIEWER.key,
  val note: String = "",
  val statusKey: String = AccessRequestStatus.PENDING.key,
  val createdAtEpochMs: Long = 0L,
  val updatedAtEpochMs: Long = 0L,
) {
  val requestedRole: AdminRole
    get() {
      val parsed = AdminRole.fromKey(requestedRoleKey)
      // Hard invariant: users can never request SUPER_ADMIN.
      return if (parsed == AdminRole.SUPER_ADMIN) AdminRole.VIEWER else parsed
    }

  val status: AccessRequestStatus get() = AccessRequestStatus.fromKey(statusKey)

  fun toCreateMap(): Map<String, Any> = mapOf(
    "uid" to uid,
    "email" to email.trim(),
    "display_name" to displayName.trim().take(AdminConstants.MAX_DISPLAY_NAME_LENGTH),
    "requested_role" to requestedRole.key,
    "note" to note.trim().take(AdminConstants.MAX_REQUEST_NOTE_LENGTH),
    "status" to AccessRequestStatus.PENDING.key,
    "created_at" to FieldValue.serverTimestamp(),
    "updated_at" to FieldValue.serverTimestamp(),
  )

  companion object {
    fun fromMap(docId: String, data: Map<String, Any?>): AccessRequestEntry = AccessRequestEntry(
      uid = (data["uid"] as? String)?.takeIf { it.isNotBlank() } ?: docId,
      email = (data["email"] as? String).orEmpty(),
      displayName = (data["display_name"] as? String).orEmpty(),
      requestedRoleKey = (data["requested_role"] as? String) ?: AdminRole.VIEWER.key,
      note = (data["note"] as? String).orEmpty(),
      statusKey = (data["status"] as? String) ?: AccessRequestStatus.PENDING.key,
      createdAtEpochMs = (data["created_at"] as? Timestamp)?.toDate()?.time ?: 0L,
      updatedAtEpochMs = (data["updated_at"] as? Timestamp)?.toDate()?.time ?: 0L,
    )
  }
}

/**
 * Single capability matrix mirrored 1:1 with Firestore Security Rules.
 */
data class RoleCapabilities(
  val role: AdminRole = AdminRole.VIEWER,
  val isActive: Boolean = false,
  // Navigation tabs
  val canViewOverview: Boolean = false,
  val canViewReleasesTab: Boolean = false,
  val canViewVersionGate: Boolean = false,
  val canViewConfigHistory: Boolean = false,
  val canViewNotices: Boolean = false,
  val canViewBroadcastTab: Boolean = false,
  val canViewControlsTab: Boolean = false,
  val canViewInsightsTab: Boolean = false,
  // Write permissions
  val canEditVersionGate: Boolean = false,
  val canToggleForceUpdate: Boolean = false,
  val canEditFeatureFlags: Boolean = false,
  val canEditAdsSafe: Boolean = false,
  val canToggleAdKillSwitch: Boolean = false,
  val canToggleMaintenanceMode: Boolean = false,
  val canEditMaintenanceText: Boolean = false,
  val canEditSupportLinks: Boolean = false,
  val canEditDomainPresets: Boolean = false,
  val canPublishNotices: Boolean = false,
  val canUseFullscreenBlockingNotice: Boolean = false,
  val canDeleteNotices: Boolean = false,
  val canEditBroadcastDrafts: Boolean = false,
  val canDeleteBroadcastDrafts: Boolean = false,
  val canEditMetrics: Boolean = false,
  val canDeleteMetrics: Boolean = false,
  val canExportMetricsData: Boolean = false,
  val canManageBackupPack: Boolean = false,
  val canRestoreHistoryDraft: Boolean = false,
  val canViewAuditLogs: Boolean = false,
  val canClearCache: Boolean = false,
  val canManageTeam: Boolean = false,
) {
  val isSuperAdmin: Boolean get() = isActive && role == AdminRole.SUPER_ADMIN
  val isReadOnly: Boolean get() = role == AdminRole.VIEWER && !canExportMetricsData

  val canWriteAnyControls: Boolean
    get() = canEditFeatureFlags || canEditAdsSafe || canToggleAdKillSwitch ||
      canToggleMaintenanceMode || canEditMaintenanceText

  val canWriteAnyLinksOrPresets: Boolean
    get() = canEditSupportLinks || canEditDomainPresets
}

object RoleCapabilitiesResolver {
  fun resolve(profile: AdminMemberProfile?): RoleCapabilities {
    if (profile == null || !profile.isActive) return RoleCapabilities()
    val role = profile.role
    val extra = profile.resolvedExtraPermissions

    return when (role) {
      AdminRole.SUPER_ADMIN -> RoleCapabilities(
        role = role,
        isActive = true,
        canViewOverview = true,
        canViewReleasesTab = true,
        canViewVersionGate = true,
        canViewConfigHistory = true,
        canViewNotices = true,
        canViewBroadcastTab = true,
        canViewControlsTab = true,
        canViewInsightsTab = true,
        canEditVersionGate = true,
        canToggleForceUpdate = true,
        canEditFeatureFlags = true,
        canEditAdsSafe = true,
        canToggleAdKillSwitch = true,
        canToggleMaintenanceMode = true,
        canEditMaintenanceText = true,
        canEditSupportLinks = true,
        canEditDomainPresets = true,
        canPublishNotices = true,
        canUseFullscreenBlockingNotice = true,
        canDeleteNotices = true,
        canEditBroadcastDrafts = true,
        canDeleteBroadcastDrafts = true,
        canEditMetrics = true,
        canDeleteMetrics = true,
        canExportMetricsData = true,
        canManageBackupPack = true,
        canRestoreHistoryDraft = true,
        canViewAuditLogs = true,
        canClearCache = true,
        canManageTeam = true,
      )

      AdminRole.ADMIN -> RoleCapabilities(
        role = role,
        isActive = true,
        canViewOverview = true,
        canViewReleasesTab = true,
        canViewVersionGate = true,
        canViewConfigHistory = true,
        canViewNotices = true,
        canViewBroadcastTab = true,
        canViewControlsTab = true,
        canViewInsightsTab = true,
        canEditVersionGate = true,
        canToggleForceUpdate = false, // Strictly Super Admin
        canEditFeatureFlags = true,
        canEditAdsSafe = ExtraPermission.EDIT_ADS_SAFE in extra,
        canToggleAdKillSwitch = false, // Strictly Super Admin
        canToggleMaintenanceMode = false, // Strictly Super Admin
        canEditMaintenanceText = true,
        canEditSupportLinks = true,
        canEditDomainPresets = ExtraPermission.EDIT_PRESETS in extra,
        canPublishNotices = true,
        canUseFullscreenBlockingNotice = false, // Strictly Super Admin
        canDeleteNotices = false, // Strictly Super Admin
        canEditBroadcastDrafts = true,
        canDeleteBroadcastDrafts = false, // Strictly Super Admin
        canEditMetrics = true,
        canDeleteMetrics = false, // Strictly Super Admin
        canExportMetricsData = true,
        canManageBackupPack = false, // Strictly Super Admin
        canRestoreHistoryDraft = ExtraPermission.RESTORE_DRAFT in extra,
        canViewAuditLogs = ExtraPermission.VIEW_AUDIT in extra,
        canClearCache = true,
        canManageTeam = false, // Strictly Super Admin
      )

      AdminRole.MODERATOR -> {
        val canEditFlags = ExtraPermission.EDIT_FLAGS in extra
        val canEditMaintText = ExtraPermission.EDIT_MAINTENANCE_TEXT in extra
        val canEditLinks = ExtraPermission.EDIT_LINKS in extra
        RoleCapabilities(
          role = role,
          isActive = true,
          canViewOverview = true,
          canViewReleasesTab = true, // Shows In-App Notices only!
          canViewVersionGate = false,
          canViewConfigHistory = false,
          canViewNotices = true,
          canViewBroadcastTab = true,
          canViewControlsTab = canEditFlags || canEditMaintText || canEditLinks,
          canViewInsightsTab = true, // Read-only Metrics + Diagnostics
          canEditFeatureFlags = canEditFlags,
          canEditMaintenanceText = canEditMaintText,
          canEditSupportLinks = canEditLinks,
          canPublishNotices = true,
          canUseFullscreenBlockingNotice = false, // Strictly Super Admin
          canDeleteNotices = false,
          canEditBroadcastDrafts = true,
          canDeleteBroadcastDrafts = false,
          canEditMetrics = false,
          canDeleteMetrics = false,
          canExportMetricsData = false,
          canManageBackupPack = false,
          canRestoreHistoryDraft = false,
          canViewAuditLogs = false,
          canClearCache = false,
          canManageTeam = false,
        )
      }

      AdminRole.VIEWER -> RoleCapabilities(
        role = role,
        isActive = true,
        canViewOverview = true,
        canViewReleasesTab = false,
        canViewVersionGate = false,
        canViewConfigHistory = false,
        canViewNotices = false,
        canViewBroadcastTab = false,
        canViewControlsTab = false,
        canViewInsightsTab = true, // Read-only Metrics + Diagnostics
        canExportMetricsData = ExtraPermission.EXPORT_DATA in extra,
        canClearCache = false,
        canManageTeam = false,
      )
    }
  }

  /** High-risk guard helpers shared by UI, ViewModel, and unit tests. */
  fun hasHighRiskVersionControlChange(
    baseline: VersionControlConfig,
    candidate: VersionControlConfig,
  ): Boolean = baseline.forceUpdate != candidate.forceUpdate

  fun hasHighRiskRemoteFlagsChange(
    baseline: RemoteFlagsConfig,
    candidate: RemoteFlagsConfig,
  ): Boolean = baseline.adCrisisKillSwitch != candidate.adCrisisKillSwitch ||
    baseline.maintenanceModeEnabled != candidate.maintenanceModeEnabled

  fun touchesFullscreenBlockingNotice(
    existing: List<InAppNoticeItem>,
    updated: List<InAppNoticeItem>,
  ): Boolean {
    val oldBlocking = existing.filter { it.resolvedDisplayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING }
    val newBlocking = updated.filter { it.resolvedDisplayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING }
    return oldBlocking != newBlocking
  }
}
