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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.core.WorldTimeHelper
import com.example.model.MetricsSnapshot
import com.example.model.RoleCapabilities
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.JsonModalDialog
import com.example.ui.components.LocalPreferredTimezoneId
import com.example.ui.components.OpsCard
import com.example.ui.components.ReadOnlyBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.components.lStr
import com.example.ui.components.sharePlainText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState
import java.util.Locale

private enum class InsightsSubTab(@androidx.annotation.StringRes val labelRes: Int) {
  SNAPSHOTS(R.string.insights_tab_snapshots),
  AUDIT(R.string.insights_tab_audit),
  DIAGNOSTICS(R.string.insights_tab_diagnostics),
}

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
  val caps = state.roleCapabilities
  val visibleTabs = remember(caps.canViewAuditLogs) {
    buildList {
      add(InsightsSubTab.SNAPSHOTS)
      if (caps.canViewAuditLogs) add(InsightsSubTab.AUDIT)
      add(InsightsSubTab.DIAGNOSTICS)
    }
  }
  val requestedTab = when (initialSubTab) {
    1 -> if (caps.canViewAuditLogs) InsightsSubTab.AUDIT else InsightsSubTab.SNAPSHOTS
    2 -> InsightsSubTab.DIAGNOSTICS
    else -> InsightsSubTab.SNAPSHOTS
  }
  var activeTab by remember(requestedTab, visibleTabs) { mutableStateOf(requestedTab) }

  LaunchedEffect(activeTab) {
    if (activeTab == InsightsSubTab.AUDIT && state.auditLogs.isEmpty()) onLoadAuditLogs(true)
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
      visibleTabs.forEachIndexed { idx, tab ->
        val selected = activeTab == tab
        SegmentedButton(
          selected = selected,
          onClick = { activeTab = tab },
          shape = SegmentedButtonDefaults.itemShape(idx, visibleTabs.size),
          colors = SegmentedButtonDefaults.colors(
            activeContainerColor = MaterialTheme.colorScheme.primary,
            activeContentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        ) { Text(lStr(tab.labelRes), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
      }
    }

    when (activeTab) {
      InsightsSubTab.SNAPSHOTS -> SnapshotsPane(state, caps, onUpsertSnapshot, onDeleteSnapshot, onImportCsv, onNotify)
      InsightsSubTab.AUDIT -> AuditLogsPane(state, onLoadAuditLogs)
      InsightsSubTab.DIAGNOSTICS -> DiagnosticsPane(state, caps, onRunPing, onExportBackupPack, onImportBackupPack, onClearCache, onNotify)
    }
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun SnapshotsPane(
  state: AdminUiState,
  caps: RoleCapabilities,
  onUpsert: (MetricsSnapshot) -> Unit,
  onDelete: (String) -> Unit,
  onImportCsv: (String) -> Unit,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current
  val preferredTzId = LocalPreferredTimezoneId.current

  var exportModalTitle by remember { mutableStateOf<String?>(null) }
  var exportModalBody by remember { mutableStateOf("") }
  var showCsvImport by remember { mutableStateOf(false) }
  var csvText by remember { mutableStateOf("") }
  var pendingDeleteDate by remember { mutableStateOf<String?>(null) }
  var showConfirmCsvImport by remember { mutableStateOf(false) }
  var showSnapshotSheet by remember { mutableStateOf(false) }
  var wasSaving by remember { mutableStateOf(false) }

  LaunchedEffect(state.isSaving) {
    if (wasSaving && !state.isSaving && state.errorBanner.isNullOrBlank()) {
      showSnapshotSheet = false
    }
    wasSaving = state.isSaving
  }

  val contextRes = context.resources

  if (caps.canEditMetrics) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(lStr(R.string.section_daily_metrics), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(lStr(R.string.insights_add_snapshot_title), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
      }
      Button(
        onClick = { showSnapshotSheet = true },
        modifier = Modifier.height(48.dp).testTag("log_snapshot_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(lStr(R.string.btn_log_snapshot), fontWeight = FontWeight.Bold, maxLines = 1)
      }
    }
  } else {
    ReadOnlyBadge()
  }

  if (showSnapshotSheet) {
    SnapshotEditorModalSheet(
      preferredTzId = preferredTzId,
      cloudUsersCount = (state.cloudUsersCount ?: 0L).toInt(),
      isSaving = state.isSaving,
      onSave = onUpsert,
      onDismiss = { showSnapshotSheet = false },
    )
  }

  if (caps.canExportMetricsData || caps.canEditMetrics) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      if (caps.canExportMetricsData) {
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
      }
      if (caps.canEditMetrics) {
        OutlinedButton(onClick = { showCsvImport = true }, modifier = Modifier.weight(1f)) {
          Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text(lStr(R.string.action_import))
        }
      }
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
          if (caps.canDeleteMetrics) {
            IconButton(onClick = { pendingDeleteDate = s.date }) {
              Icon(Icons.Rounded.Delete, contentDescription = lStr(R.string.insights_cd_delete_snapshot, s.date), tint = OpsTheme.colors.critical)
            }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SnapshotEditorModalSheet(
  preferredTzId: String,
  cloudUsersCount: Int,
  isSaving: Boolean,
  onSave: (MetricsSnapshot) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var date by remember(preferredTzId) { mutableStateOf(WorldTimeHelper.formatDateInTz(tzId = preferredTzId)) }
  var installs by remember { mutableStateOf("") }
  var dau by remember { mutableStateOf("") }
  var mau by remember { mutableStateOf("") }
  var uninstalls by remember { mutableStateOf("") }
  var crashFree by remember { mutableStateOf("99.6") }
  var marker by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }
  var showDiscardConfirm by remember { mutableStateOf(false) }

  val isDirty = installs.isNotBlank() || dau.isNotBlank() || mau.isNotBlank() || uninstalls.isNotBlank() || marker.isNotBlank() || notes.isNotBlank()

  fun requestClose() {
    if (isDirty) showDiscardConfirm = true else onDismiss()
  }

  ModalBottomSheet(
    onDismissRequest = ::requestClose,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    shape = MaterialTheme.shapes.extraLarge,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .imePadding()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          lStr(R.string.insights_add_snapshot_title),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = ::requestClose, modifier = Modifier.height(48.dp)) {
          Text(lStr(R.string.action_cancel))
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IsoDatePickerField(
          dateIso = date,
          onDateSelected = { date = it },
          label = lStr(R.string.insights_date_label),
          modifier = Modifier.weight(1.2f),
          testTag = "snapshot_date_input",
        )
        OutlinedTextField(
          value = marker,
          onValueChange = { marker = it },
          label = { Text(lStr(R.string.insights_release_pin_label)) },
          placeholder = { Text("v${AdminConstants.CURRENT_VERSION_NAME}") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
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

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = ::requestClose, modifier = Modifier.weight(1f).height(48.dp)) {
          Text(lStr(R.string.action_cancel))
        }
        Button(
          onClick = {
            onSave(
              MetricsSnapshot(
                date = date.trim(),
                totalInstalls = installs.toIntOrNull() ?: 0,
                dau = dau.toIntOrNull() ?: 0,
                mau = mau.toIntOrNull() ?: 0,
                uninstalls = uninstalls.toIntOrNull() ?: 0,
                crashFreePercent = crashFree.toDoubleOrNull() ?: 0.0,
                cloudUsersCount = cloudUsersCount,
                releaseMarker = marker.trim(),
                notes = notes.trim(),
              ),
            )
          },
          enabled = !isSaving,
          modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_snapshot_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(lStr(R.string.insights_save_snapshot))
        }
      }
    }
  }

  if (showDiscardConfirm) {
    ConfirmActionDialog(
      title = lStr(R.string.dialog_discard_unsaved_title),
      message = lStr(R.string.dialog_discard_sheet_msg),
      confirmLabel = lStr(R.string.action_discard),
      isDestructive = true,
      onConfirm = {
        showDiscardConfirm = false
        onDismiss()
      },
      onDismiss = { showDiscardConfirm = false },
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
          Text(CsvAndBackupHelper.formatTimestampShort(entry.createdAtEpochMs, LocalPreferredTimezoneId.current), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
        }
        Text(entry.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Text("${lStr(DisplaySanitizer.friendlySectionRes(entry.targetPath))} · ${DisplaySanitizer.friendlyRoleLabel(entry.actorRole)}", style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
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
  caps: RoleCapabilities,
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
      if (caps.canClearCache) {
        OutlinedButton(onClick = { showConfirmClearCache = true }, modifier = Modifier.weight(1f).height(48.dp)) {
          Text(lStr(R.string.action_clear_cache))
        }
      }
    }
  }

  if (caps.canManageBackupPack) {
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
