package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminConstants
import com.example.core.CsvAndBackupHelper
import com.example.core.DisplaySanitizer
import com.example.model.MetricsSnapshot
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JsonModalDialog
import com.example.ui.components.OpsCard
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.components.lStr
import com.example.ui.components.sharePlainText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState
import java.util.Locale

@Composable
fun InsightsScreen(
  state: AdminUiState,
  initialSubTab: Int = 0,
  onUpsertSnapshot: (MetricsSnapshot) -> Unit,
  onDeleteSnapshot: (String) -> Unit,
  onImportCsv: (String) -> Unit,
  onLoadAuditLogs: (Boolean) -> Unit,
  onRunPing: () -> Unit,
  onExportBackupPack: () -> String,
  onImportBackupPack: (String) -> Unit,
  onClearCache: () -> Unit,
  onNotify: (String) -> Unit,
) {
  var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }
  val tabs = listOf(lStr(R.string.insights_tab_snapshots), lStr(R.string.insights_tab_audit), lStr(R.string.insights_tab_diagnostics))

  LaunchedEffect(subTab) {
    if (subTab == 1 && state.auditLogs.isEmpty()) onLoadAuditLogs(true)
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(lStr(R.string.insights_title), style = MaterialTheme.typography.headlineMedium)

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      tabs.forEachIndexed { idx, label ->
        val selected = subTab == idx
        SegmentedButton(
          selected = selected,
          onClick = { subTab = idx },
          shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
          colors = SegmentedButtonDefaults.colors(
            activeContainerColor = MaterialTheme.colorScheme.primary,
            activeContentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        ) { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
      }
    }

    when (subTab) {
      0 -> SnapshotsPane(state, onUpsertSnapshot, onDeleteSnapshot, onImportCsv, onNotify)
      1 -> AuditLogsPane(state, onLoadAuditLogs)
      2 -> DiagnosticsPane(state, onRunPing, onExportBackupPack, onImportBackupPack, onClearCache, onNotify)
    }
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun SnapshotsPane(
  state: AdminUiState,
  onUpsert: (MetricsSnapshot) -> Unit,
  onDelete: (String) -> Unit,
  onImportCsv: (String) -> Unit,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current
  var date by remember { mutableStateOf(CsvAndBackupHelper.utcDateToday()) }
  var installs by remember { mutableStateOf("") }
  var dau by remember { mutableStateOf("") }
  var mau by remember { mutableStateOf("") }
  var uninstalls by remember { mutableStateOf("") }
  var crashFree by remember { mutableStateOf("99.6") }
  var marker by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }

  var exportModalTitle by remember { mutableStateOf<String?>(null) }
  var exportModalBody by remember { mutableStateOf("") }
  var showCsvImport by remember { mutableStateOf(false) }
  var csvText by remember { mutableStateOf("") }
  var pendingDeleteDate by remember { mutableStateOf<String?>(null) }
  var showConfirmCsvImport by remember { mutableStateOf(false) }

  val contextRes = context.resources

  OpsCard {
    Text(lStr(R.string.insights_add_snapshot_title), style = MaterialTheme.typography.titleMedium)
    Text(lStr(R.string.section_daily_metrics), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text(lStr(R.string.insights_date_label)) }, singleLine = true, modifier = Modifier.weight(1.2f).testTag("snapshot_date_input"))
      OutlinedTextField(value = marker, onValueChange = { marker = it }, label = { Text(lStr(R.string.insights_release_pin_label)) }, placeholder = { Text("v${AdminConstants.CURRENT_VERSION_NAME}") }, singleLine = true, modifier = Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(value = installs, onValueChange = { installs = it.filter(Char::isDigit) }, label = { Text(lStr(R.string.insights_installs_label)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
      OutlinedTextField(value = uninstalls, onValueChange = { uninstalls = it.filter(Char::isDigit) }, label = { Text(lStr(R.string.insights_uninstalls_label)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(value = dau, onValueChange = { dau = it.filter(Char::isDigit) }, label = { Text("DAU") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
      OutlinedTextField(value = mau, onValueChange = { mau = it.filter(Char::isDigit) }, label = { Text("MAU") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
      OutlinedTextField(value = crashFree, onValueChange = { crashFree = it }, label = { Text(lStr(R.string.insights_crash_free_label)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1.1f))
    }
    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(lStr(R.string.insights_notes_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(
      onClick = {
        onUpsert(
          MetricsSnapshot(
            date = date.trim(),
            totalInstalls = installs.toIntOrNull() ?: 0,
            dau = dau.toIntOrNull() ?: 0,
            mau = mau.toIntOrNull() ?: 0,
            uninstalls = uninstalls.toIntOrNull() ?: 0,
            crashFreePercent = crashFree.toDoubleOrNull() ?: 0.0,
            cloudUsersCount = (state.cloudUsersCount ?: 0L).toInt(),
            releaseMarker = marker.trim(),
            notes = notes.trim(),
          ),
        )
      },
      enabled = !state.isSaving,
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_snapshot_button"),
    ) {
      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(R.string.insights_save_snapshot))
    }
  }

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(onClick = {
      exportModalTitle = "Metrics CSV Export"
      exportModalBody = CsvAndBackupHelper.snapshotsToCsv(state.snapshots)
    }, modifier = Modifier.weight(1f)) {
      Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
      Spacer(Modifier.width(4.dp))
      Text("CSV")
    }
    OutlinedButton(onClick = {
      exportModalTitle = "Metrics JSON Export"
      exportModalBody = CsvAndBackupHelper.snapshotsToJson(state.snapshots)
    }, modifier = Modifier.weight(1f)) {
      Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(15.dp))
      Spacer(Modifier.width(4.dp))
      Text("JSON")
    }
    OutlinedButton(onClick = { showCsvImport = true }, modifier = Modifier.weight(1f)) {
      Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
      Spacer(Modifier.width(4.dp))
      Text(lStr(R.string.action_import))
    }
  }

  if (state.snapshots.isEmpty()) {
    EmptyStatePanel(
      icon = Icons.Rounded.Analytics,
      title = lStr(R.string.insights_empty_snapshots_title),
      subtitle = lStr(R.string.insights_empty_snapshots_sub),
    )
  } else {
    state.snapshots.sortedByDescending { it.date }.forEach { s ->
      OpsCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(s.date, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (s.releaseMarker.isNotBlank()) {
              StatusPill(text = s.releaseMarker, containerColor = OpsTheme.colors.warningContainer, contentColor = OpsTheme.colors.warning)
            }
          }
          IconButton(onClick = { pendingDeleteDate = s.date }) {
            Icon(Icons.Rounded.Delete, contentDescription = lStr(R.string.insights_cd_delete_snapshot, s.date), tint = OpsTheme.colors.critical)
          }
        }
        Text(
          lStr(
            R.string.insights_snapshot_row1,
            s.totalInstalls,
            if (s.netGrowth >= 0) "+${s.netGrowth}" else "${s.netGrowth}",
            s.dau,
            s.mau,
            "%.1f".format(Locale.US, s.stickinessPercent),
          ),
          style = MaterialTheme.typography.bodySmall,
        )
        Text(
          lStr(
            R.string.insights_snapshot_row2,
            s.uninstalls,
            "%.2f".format(Locale.US, s.crashFreePercent),
            s.cloudUsersCount,
          ),
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
        )
        if (s.notes.isNotBlank()) Text(s.notes, style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
      }
    }
  }

  exportModalTitle?.let { title ->
    JsonModalDialog(
      title = title,
      jsonContent = exportModalBody,
      onCopy = {
        copyToClipboard(context, title, exportModalBody)
        onNotify(com.example.core.AppLocaleHelper.formatLocalized(contextRes, R.string.msg_copied, title))
      },
      onShare = { sharePlainText(context, title, exportModalBody) },
      onDismiss = { exportModalTitle = null },
    )
  }

  if (showCsvImport) {
    AlertDialog(
      onDismissRequest = { showCsvImport = false },
      title = { Text(lStr(R.string.insights_csv_import_title)) },
      text = {
        OutlinedTextField(
          value = csvText,
          onValueChange = { csvText = it },
          label = { Text("date,total_installs,dau,mau,uninstalls,crash_free_percent") },
          minLines = 5,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = { showConfirmCsvImport = true },
          enabled = csvText.isNotBlank(),
        ) { Text(lStr(R.string.insights_import_rows)) }
      },
      dismissButton = { TextButton(onClick = { showCsvImport = false }) { Text(lStr(R.string.action_cancel)) } },
    )
  }

  pendingDeleteDate?.let { targetDate ->
    ConfirmActionDialog(
      title = lStr(R.string.insights_delete_snapshot_title, targetDate),
      message = lStr(R.string.insights_delete_snapshot_msg, targetDate),
      confirmLabel = lStr(R.string.action_delete),
      isDestructive = true,
      onConfirm = { onDelete(targetDate) },
      onDismiss = { pendingDeleteDate = null },
    )
  }

  if (showConfirmCsvImport) {
    ConfirmActionDialog(
      title = lStr(R.string.insights_import_csv_confirm_title),
      message = lStr(R.string.insights_import_csv_confirm_msg),
      confirmLabel = lStr(R.string.insights_import_now),
      onConfirm = {
        onImportCsv(csvText)
        csvText = ""
        showCsvImport = false
      },
      onDismiss = { showConfirmCsvImport = false },
    )
  }
}

@Composable
private fun AuditLogsPane(
  state: AdminUiState,
  onLoadLogs: (Boolean) -> Unit,
) {
  var filter by remember { mutableStateOf("ALL") }
  val filters = listOf(
    "ALL" to lStr(R.string.insights_filter_all),
    "version_control" to lStr(R.string.insights_filter_versions),
    "remote_flags" to lStr(R.string.insights_filter_flags),
    "announcements" to lStr(R.string.insights_filter_broadcast),
    "metrics" to lStr(R.string.insights_filter_metrics),
  )

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(lStr(R.string.section_activity_log), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    OutlinedButton(onClick = { onLoadLogs(true) }) { Text(lStr(R.string.action_refresh)) }
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    filters.forEach { (filterKey, filterLabel) ->
      val isSelected = filter == filterKey
      FilterChip(
        selected = isSelected,
        onClick = { filter = filterKey },
        colors = FilterChipDefaults.filterChipColors(
          selectedContainerColor = MaterialTheme.colorScheme.primary,
          selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
        border = FilterChipDefaults.filterChipBorder(
          enabled = true,
          selected = isSelected,
          borderColor = OpsTheme.colors.borderStrong,
          selectedBorderColor = MaterialTheme.colorScheme.primary,
        ),
        label = { Text(filterLabel, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
      )
    }
  }

  val visible = state.auditLogs.filter { entry ->
    filter == "ALL" || entry.targetPath.contains(filter, ignoreCase = true) || entry.action.contains(filter, ignoreCase = true)
  }

  if (visible.isEmpty()) {
    EmptyStatePanel(
      icon = Icons.Rounded.History,
      title = lStr(R.string.insights_audit_empty_title),
      subtitle = lStr(R.string.insights_audit_empty_sub),
      actionLabel = lStr(R.string.insights_audit_load_btn),
      onAction = { onLoadLogs(true) },
    )
  } else {
    visible.forEach { entry ->
      var expanded by remember { mutableStateOf(false) }
      OpsCard(modifier = Modifier.clickable { expanded = !expanded }) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          StatusPill(text = entry.action, containerColor = OpsTheme.colors.well, contentColor = MaterialTheme.colorScheme.onSurface)
          Text(CsvAndBackupHelper.formatTimestampShort(entry.createdAtEpochMs), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
        }
        Text(entry.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Text("${lStr(DisplaySanitizer.friendlySectionRes(entry.targetPath))} · ${lStr(R.string.role_admin_label)}", style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
        AnimatedVisibility(visible = expanded && (entry.diffSummary.isNotBlank() || entry.changedFields.isNotBlank())) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = OpsTheme.colors.well,
            border = BorderStroke(1.dp, OpsTheme.colors.border),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = entry.diffSummary.ifBlank { entry.changedFields },
              fontFamily = JetBrainsMonoFontFamily,
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    }
    if (state.auditLogsHasMore) {
      OutlinedButton(
        onClick = { onLoadLogs(false) },
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("audit_load_more_button"),
      ) {
        Text(lStr(R.string.action_load_more))
      }
    }
  }
}

@Composable
private fun DiagnosticsPane(
  state: AdminUiState,
  onRunPing: () -> Unit,
  onExportBackupPack: () -> String,
  onImportBackupPack: (String) -> Unit,
  onClearCache: () -> Unit,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current
  var showPackExport by remember { mutableStateOf(false) }
  var showPackImport by remember { mutableStateOf(false) }
  var importRaw by remember { mutableStateOf("") }
  var showConfirmClearCache by remember { mutableStateOf(false) }
  var showConfirmPackImport by remember { mutableStateOf(false) }

  val copiedBackupMsg = lStr(R.string.msg_copied, "SHA-256 Backup Pack")

  OpsCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = OpsTheme.colors.healthy)
      Text(lStr(R.string.insights_diag_title), style = MaterialTheme.typography.titleMedium)
    }
    Text(
      lStr(if (state.envStatus.isFullyConfigured) R.string.insights_diag_project else R.string.insights_diag_db),
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.Medium,
    )
    Text(lStr(R.string.insights_diag_pkg), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
    StatusPill(
      text = lStr(R.string.badge_target_version, AdminConstants.CURRENT_VERSION_NAME, AdminConstants.CURRENT_VERSION_CODE),
      containerColor = OpsTheme.colors.infoContainer,
      contentColor = OpsTheme.colors.info,
    )
    StatusPill(
      text = lStr(R.string.insights_diag_rules_ok),
      containerColor = OpsTheme.colors.healthyContainer,
      contentColor = OpsTheme.colors.healthy,
      icon = Icons.Rounded.VerifiedUser,
    )
    Text(lStr(R.string.insights_diag_cache, state.cacheStatsSummary), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
    Text(
      lStr(R.string.insights_diag_release_reminder),
      style = MaterialTheme.typography.bodySmall,
      color = OpsTheme.colors.warning,
    )
    if (!state.diagnosticsMessage.isNullOrBlank()) {
      StatusPill(
        text = state.diagnosticsMessage,
        containerColor = OpsTheme.colors.infoContainer,
        contentColor = OpsTheme.colors.info,
        icon = Icons.Rounded.CloudDone,
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(onClick = onRunPing, modifier = Modifier.weight(1f).height(48.dp)) {
        Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.insights_diag_ping))
      }
      OutlinedButton(onClick = { showConfirmClearCache = true }, modifier = Modifier.weight(1f).height(48.dp)) {
        Text(lStr(R.string.action_clear_cache))
      }
    }
  }

  OpsCard {
    Text(lStr(R.string.insights_backup_title), style = MaterialTheme.typography.titleMedium)
    Text(
      lStr(R.string.insights_backup_desc),
      style = MaterialTheme.typography.bodySmall,
      color = OpsTheme.colors.inkMuted,
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(onClick = { showPackExport = true }, modifier = Modifier.weight(1f).height(48.dp)) {
        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.insights_backup_export))
      }
      OutlinedButton(onClick = { showPackImport = true }, modifier = Modifier.weight(1f).height(48.dp)) {
        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.insights_backup_import))
      }
    }
  }

  if (showPackExport) {
    val packJson = remember { onExportBackupPack() }
    JsonModalDialog(
      title = lStr(R.string.insights_backup_export_title),
      jsonContent = packJson,
      onCopy = {
        copyToClipboard(context, "OT Admin Backup Pack", packJson)
        onNotify(copiedBackupMsg)
      },
      onShare = { sharePlainText(context, "ot_admin_backup_pack.json", packJson) },
      onDismiss = { showPackExport = false },
    )
  }

  if (showPackImport) {
    AlertDialog(
      onDismissRequest = { showPackImport = false },
      title = { Text(lStr(R.string.insights_backup_import_title)) },
      text = {
        OutlinedTextField(
          value = importRaw,
          onValueChange = { importRaw = it },
          label = { Text(lStr(R.string.insights_backup_import_label)) },
          minLines = 6,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = { showConfirmPackImport = true },
          enabled = importRaw.isNotBlank(),
        ) { Text(lStr(R.string.insights_backup_verify_load)) }
      },
      dismissButton = { TextButton(onClick = { showPackImport = false }) { Text(lStr(R.string.action_cancel)) } },
    )
  }

  if (showConfirmClearCache) {
    ConfirmActionDialog(
      title = lStr(R.string.confirm_clear_cache_title),
      message = lStr(R.string.insights_clear_cache_msg),
      confirmLabel = lStr(R.string.action_clear_cache),
      onConfirm = onClearCache,
      onDismiss = { showConfirmClearCache = false },
    )
  }

  if (showConfirmPackImport) {
    ConfirmActionDialog(
      title = lStr(R.string.insights_backup_confirm_title),
      message = lStr(R.string.insights_backup_confirm_msg),
      confirmLabel = lStr(R.string.insights_backup_verify_replace),
      isDestructive = true,
      onConfirm = {
        onImportBackupPack(importRaw)
        importRaw = ""
        showPackImport = false
      },
      onDismiss = { showConfirmPackImport = false },
    )
  }
}
