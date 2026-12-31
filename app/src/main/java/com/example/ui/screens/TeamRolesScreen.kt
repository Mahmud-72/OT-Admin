package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CsvAndBackupHelper
import com.example.model.AccessRequestEntry
import com.example.model.AccessRequestStatus
import com.example.model.AdminMemberProfile
import com.example.model.AdminRole
import com.example.model.ExtraPermission
import com.example.model.MemberStatus
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LocalPreferredTimezoneId
import com.example.ui.components.OpsCard
import com.example.ui.components.RolePill
import com.example.ui.components.StatusPill
import com.example.ui.components.SuperAdminLockBadge
import com.example.ui.components.lStr
import com.example.ui.components.permissionLabelRes
import com.example.ui.components.roleDescriptionRes
import com.example.ui.components.roleLabelRes
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState

private enum class TeamTab(@androidx.annotation.StringRes val labelRes: Int, val tag: String) {
  PENDING(R.string.team_tab_pending, "team_tab_pending"),
  ACTIVE(R.string.team_tab_active, "team_tab_active"),
  SUSPENDED(R.string.team_tab_suspended, "team_tab_suspended"),
}

@Composable
fun TeamRolesScreen(
  state: AdminUiState,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onApproveRequest: (request: AccessRequestEntry, assignedRole: AdminRole, extraPermissions: List<String>) -> Unit,
  onRejectRequest: (request: AccessRequestEntry) -> Unit,
  onUpdateMember: (existing: AdminMemberProfile, newRole: AdminRole, newStatus: MemberStatus, extraPermissions: List<String>) -> Unit,
) {
  BackHandler(onBack = onBack)

  var selectedTab by remember { mutableStateOf(TeamTab.PENDING) }
  var pendingApprove by remember { mutableStateOf<AccessRequestEntry?>(null) }
  var pendingReject by remember { mutableStateOf<AccessRequestEntry?>(null) }
  var pendingEditMember by remember { mutableStateOf<AdminMemberProfile?>(null) }
  var pendingSuspendMember by remember { mutableStateOf<AdminMemberProfile?>(null) }

  LaunchedEffect(Unit) {
    onRefresh()
  }

  val pendingRequests = remember(state.accessRequests) {
    state.accessRequests.filter { it.status == AccessRequestStatus.PENDING }
  }
  val activeMembers = remember(state.teamMembers) {
    state.teamMembers.filter { it.status == MemberStatus.ACTIVE }
  }
  val suspendedMembers = remember(state.teamMembers) {
    state.teamMembers.filter { it.status == MemberStatus.SUSPENDED }
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.weight(1f),
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("team_back_button"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = lStr(R.string.action_cancel))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(lStr(R.string.team_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
          Text(lStr(R.string.team_subtitle), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
        }
      }
      IconButton(
        onClick = onRefresh,
        enabled = !state.isLoadingTeam,
        modifier = Modifier.testTag("team_refresh_button"),
      ) {
        Icon(Icons.Rounded.Refresh, contentDescription = lStr(R.string.action_refresh))
      }
    }

    if (state.isLoadingTeam) {
      LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      TeamTab.entries.forEachIndexed { idx, tab ->
        val selected = selectedTab == tab
        val count = when (tab) {
          TeamTab.PENDING -> pendingRequests.size
          TeamTab.ACTIVE -> activeMembers.size
          TeamTab.SUSPENDED -> suspendedMembers.size
        }
        SegmentedButton(
          selected = selected,
          onClick = { selectedTab = tab },
          shape = SegmentedButtonDefaults.itemShape(idx, TeamTab.entries.size),
          colors = SegmentedButtonDefaults.colors(
            activeContainerColor = MaterialTheme.colorScheme.primary,
            activeContentColor = MaterialTheme.colorScheme.onPrimary,
          ),
          modifier = Modifier.height(48.dp).testTag(tab.tag),
        ) {
          Text(
            text = "${lStr(tab.labelRes)} ($count)",
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
          )
        }
      }
    }

    Surface(
      shape = RoundedCornerShape(10.dp),
      color = OpsTheme.colors.well,
      border = BorderStroke(1.dp, OpsTheme.colors.border),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Info, contentDescription = null, tint = OpsTheme.colors.inkMuted, modifier = Modifier.size(16.dp))
        Text(
          lStr(R.string.team_cap_note),
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
        )
      }
    }

    when (selectedTab) {
      TeamTab.PENDING -> {
        if (pendingRequests.isEmpty()) {
          EmptyStatePanel(
            icon = Icons.Rounded.HourglassTop,
            title = lStr(R.string.team_empty_pending_title),
            subtitle = lStr(R.string.team_empty_pending_sub),
          )
        } else {
          pendingRequests.forEach { req ->
            PendingRequestCard(
              request = req,
              isBusy = state.isSaving,
              onApprove = { pendingApprove = req },
              onReject = { pendingReject = req },
            )
          }
        }
      }

      TeamTab.ACTIVE -> {
        if (activeMembers.isEmpty()) {
          EmptyStatePanel(
            icon = Icons.Rounded.Group,
            title = lStr(R.string.team_empty_active_title),
            subtitle = lStr(R.string.team_empty_active_sub),
          )
        } else {
          activeMembers.forEach { member ->
            MemberCard(
              member = member,
              isBusy = state.isSaving,
              onEdit = { pendingEditMember = member },
              onToggleSuspend = { pendingSuspendMember = member },
            )
          }
        }
      }

      TeamTab.SUSPENDED -> {
        if (suspendedMembers.isEmpty()) {
          EmptyStatePanel(
            icon = Icons.Rounded.PersonOff,
            title = lStr(R.string.team_empty_suspended_title),
            subtitle = lStr(R.string.team_empty_suspended_sub),
          )
        } else {
          suspendedMembers.forEach { member ->
            MemberCard(
              member = member,
              isBusy = state.isSaving,
              onEdit = { pendingEditMember = member },
              onToggleSuspend = { pendingSuspendMember = member },
            )
          }
        }
      }
    }

    Spacer(Modifier.height(16.dp))
  }

  pendingApprove?.let { req ->
    RoleAssignmentDialog(
      title = lStr(R.string.team_approve_dialog_title),
      displayName = req.displayName.ifBlank { req.email },
      email = req.email,
      initialRole = req.requestedRole,
      initialExtraPerms = emptySet(),
      confirmLabel = lStr(R.string.team_action_approve),
      onConfirm = { role, perms ->
        onApproveRequest(req, role, perms.map { it.key })
        pendingApprove = null
      },
      onDismiss = { pendingApprove = null },
    )
  }

  pendingReject?.let { req ->
    ConfirmActionDialog(
      title = lStr(R.string.team_reject_confirm_title),
      message = lStr(R.string.team_reject_confirm_msg),
      confirmLabel = lStr(R.string.team_action_reject),
      isDestructive = true,
      onConfirm = {
        onRejectRequest(req)
        pendingReject = null
      },
      onDismiss = { pendingReject = null },
    )
  }

  pendingEditMember?.let { member ->
    RoleAssignmentDialog(
      title = lStr(R.string.team_edit_dialog_title),
      displayName = member.displayName.ifBlank { member.email },
      email = member.email,
      initialRole = if (member.role == AdminRole.SUPER_ADMIN) AdminRole.ADMIN else member.role,
      initialExtraPerms = member.resolvedExtraPermissions,
      confirmLabel = lStr(R.string.action_save_draft),
      onConfirm = { role, perms ->
        onUpdateMember(member, role, member.status, perms.map { it.key })
        pendingEditMember = null
      },
      onDismiss = { pendingEditMember = null },
    )
  }

  pendingSuspendMember?.let { member ->
    val isSuspending = member.status == MemberStatus.ACTIVE
    if (isSuspending) {
      ConfirmActionDialog(
        title = lStr(R.string.team_suspend_confirm_title),
        message = lStr(R.string.team_suspend_confirm_msg, member.displayName.ifBlank { member.email }),
        confirmLabel = lStr(R.string.team_action_suspend),
        isDestructive = true,
        onConfirm = {
          onUpdateMember(member, member.role, MemberStatus.SUSPENDED, member.extraPermissions)
          pendingSuspendMember = null
        },
        onDismiss = { pendingSuspendMember = null },
      )
    } else {
      onUpdateMember(member, member.role, MemberStatus.ACTIVE, member.extraPermissions)
      pendingSuspendMember = null
    }
  }
}

@Composable
private fun PendingRequestCard(
  request: AccessRequestEntry,
  isBusy: Boolean,
  onApprove: () -> Unit,
  onReject: () -> Unit,
) {
  OpsCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          request.displayName.ifBlank { request.email },
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          request.email,
          style = MaterialTheme.typography.bodySmall,
          color = OpsTheme.colors.inkMuted,
        )
      }
      RolePill(role = request.requestedRole)
    }
    Text(
      lStr(R.string.team_requested_role, lStr(roleLabelRes(request.requestedRole))),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.primary,
    )
    if (request.note.isNotBlank()) {
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = OpsTheme.colors.well,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          request.note,
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.padding(10.dp),
        )
      }
    }
    if (request.createdAtEpochMs > 0L) {
      Text(
        CsvAndBackupHelper.formatTimestampShort(request.createdAtEpochMs, LocalPreferredTimezoneId.current),
        style = MaterialTheme.typography.labelSmall,
        color = OpsTheme.colors.inkMuted,
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedButton(
        onClick = onReject,
        enabled = !isBusy,
        modifier = Modifier.weight(1f).height(48.dp),
      ) {
        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = OpsTheme.colors.critical)
        Spacer(Modifier.width(4.dp))
        Text(lStr(R.string.team_action_reject), color = OpsTheme.colors.critical)
      }
      Button(
        onClick = onApprove,
        enabled = !isBusy,
        modifier = Modifier.weight(1.2f).height(48.dp),
      ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(lStr(R.string.team_action_approve))
      }
    }
  }
}

@Composable
private fun MemberCard(
  member: AdminMemberProfile,
  isBusy: Boolean,
  onEdit: () -> Unit,
  onToggleSuspend: () -> Unit,
) {
  val extraCount = member.resolvedExtraPermissions.size
  OpsCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          member.displayName.ifBlank { member.email },
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          member.email,
          style = MaterialTheme.typography.bodySmall,
          color = OpsTheme.colors.inkMuted,
        )
      }
      RolePill(role = member.role)
    }
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StatusPill(
        text = if (extraCount > 0) lStr(R.string.team_extra_count, extraCount) else lStr(R.string.team_default_perms),
        containerColor = OpsTheme.colors.well,
        contentColor = if (extraCount > 0) MaterialTheme.colorScheme.primary else OpsTheme.colors.inkMuted,
      )
      if (member.updatedAtEpochMs > 0L) {
        Text(
          CsvAndBackupHelper.formatTimestampShort(member.updatedAtEpochMs, LocalPreferredTimezoneId.current),
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
        )
      }
    }
    if (member.role == AdminRole.SUPER_ADMIN) {
      SuperAdminLockBadge()
    } else {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = onEdit,
          enabled = !isBusy,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(lStr(R.string.team_action_edit))
        }
        val isActive = member.status == MemberStatus.ACTIVE
        OutlinedButton(
          onClick = onToggleSuspend,
          enabled = !isBusy,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(
            imageVector = if (isActive) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (isActive) OpsTheme.colors.critical else OpsTheme.colors.healthy,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text(
            text = lStr(if (isActive) R.string.team_action_suspend else R.string.team_action_reactivate),
            color = if (isActive) OpsTheme.colors.critical else OpsTheme.colors.healthy,
          )
        }
      }
    }
  }
}

@Composable
private fun RoleAssignmentDialog(
  title: String,
  displayName: String,
  email: String,
  initialRole: AdminRole,
  initialExtraPerms: Set<ExtraPermission>,
  confirmLabel: String,
  onConfirm: (AdminRole, Set<ExtraPermission>) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedRole by remember { mutableStateOf(if (initialRole == AdminRole.SUPER_ADMIN) AdminRole.ADMIN else initialRole) }
  var selectedPerms by remember(selectedRole) {
    val allowed = ExtraPermission.toggleableForRole(selectedRole).toSet()
    mutableStateOf(initialExtraPerms.intersect(allowed))
  }
  val toggleable = remember(selectedRole) { ExtraPermission.toggleableForRole(selectedRole) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
          Text(email, style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
        }
        HorizontalDivider(color = OpsTheme.colors.border)
        Text(lStr(R.string.auth_request_role_label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        AdminRole.requestableRoles.forEach { role ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { selectedRole = role }
              .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(selected = selectedRole == role, onClick = { selectedRole = role })
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(lStr(roleLabelRes(role)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              Text(lStr(roleDescriptionRes(role)), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
            }
          }
        }
        if (toggleable.isNotEmpty()) {
          HorizontalDivider(color = OpsTheme.colors.border)
          Text(lStr(R.string.team_extra_perms_label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
          toggleable.forEach { perm ->
            val checked = perm in selectedPerms
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  selectedPerms = if (checked) selectedPerms - perm else selectedPerms + perm
                }
                .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = checked,
                onCheckedChange = { next ->
                  selectedPerms = if (next) selectedPerms + perm else selectedPerms - perm
                },
              )
              Spacer(Modifier.width(4.dp))
              Text(lStr(permissionLabelRes(perm)), style = MaterialTheme.typography.bodySmall)
            }
          }
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = OpsTheme.colors.well,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = OpsTheme.colors.inkMuted, modifier = Modifier.size(16.dp))
            Text(
              lStr(R.string.team_high_risk_lock_note),
              style = MaterialTheme.typography.labelSmall,
              color = OpsTheme.colors.inkMuted,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(selectedRole, selectedPerms) }) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(lStr(R.string.action_cancel))
      }
    },
  )
}
