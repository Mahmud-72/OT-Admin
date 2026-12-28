package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.model.AdminRole
import com.example.model.ExtraPermission
import com.example.ui.theme.OpsTheme

@StringRes
fun roleLabelRes(role: AdminRole): Int = when (role) {
  AdminRole.SUPER_ADMIN -> R.string.role_super_admin
  AdminRole.ADMIN -> R.string.role_admin
  AdminRole.MODERATOR -> R.string.role_moderator
  AdminRole.VIEWER -> R.string.role_viewer
}

@StringRes
fun roleShortLabelRes(role: AdminRole): Int = when (role) {
  AdminRole.SUPER_ADMIN -> R.string.role_super_admin_short
  AdminRole.ADMIN -> R.string.role_admin_short
  AdminRole.MODERATOR -> R.string.role_moderator_short
  AdminRole.VIEWER -> R.string.role_viewer_short
}

@StringRes
fun roleDescriptionRes(role: AdminRole): Int = when (role) {
  AdminRole.SUPER_ADMIN -> R.string.role_desc_admin
  AdminRole.ADMIN -> R.string.role_desc_admin
  AdminRole.MODERATOR -> R.string.role_desc_moderator
  AdminRole.VIEWER -> R.string.role_desc_viewer
}

@StringRes
fun permissionLabelRes(permission: ExtraPermission): Int = when (permission) {
  ExtraPermission.EDIT_FLAGS -> R.string.perm_edit_flags
  ExtraPermission.EDIT_ADS_SAFE -> R.string.perm_edit_ads_safe
  ExtraPermission.EDIT_MAINTENANCE_TEXT -> R.string.perm_edit_maintenance_text
  ExtraPermission.EDIT_LINKS -> R.string.perm_edit_links
  ExtraPermission.EDIT_PRESETS -> R.string.perm_edit_presets
  ExtraPermission.VIEW_AUDIT -> R.string.perm_view_audit
  ExtraPermission.EXPORT_DATA -> R.string.perm_export_data
  ExtraPermission.RESTORE_DRAFT -> R.string.perm_restore_draft
}

@Composable
fun RolePill(
  role: AdminRole,
  modifier: Modifier = Modifier,
) {
  val (bg: Color, fg: Color) = when (role) {
    AdminRole.SUPER_ADMIN -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    AdminRole.ADMIN -> OpsTheme.colors.infoContainer to OpsTheme.colors.info
    AdminRole.MODERATOR -> OpsTheme.colors.warningContainer to OpsTheme.colors.warning
    AdminRole.VIEWER -> OpsTheme.colors.well to MaterialTheme.colorScheme.onSurfaceVariant
  }
  StatusPill(
    text = lStr(roleShortLabelRes(role)),
    containerColor = bg,
    contentColor = fg,
    icon = if (role == AdminRole.SUPER_ADMIN) Icons.Rounded.Shield else null,
    modifier = modifier,
  )
}

@Composable
fun SuperAdminLockBadge(modifier: Modifier = Modifier) {
  StatusPill(
    text = lStr(R.string.role_locked_super_admin),
    containerColor = OpsTheme.colors.well,
    contentColor = OpsTheme.colors.inkMuted,
    icon = Icons.Rounded.Lock,
    modifier = modifier,
  )
}

@Composable
fun ReadOnlyBadge(modifier: Modifier = Modifier) {
  StatusPill(
    text = lStr(R.string.role_read_only_badge),
    containerColor = OpsTheme.colors.well,
    contentColor = OpsTheme.colors.inkMuted,
    icon = Icons.Rounded.Visibility,
    modifier = modifier,
  )
}
