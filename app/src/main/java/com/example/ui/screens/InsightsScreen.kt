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
import com.example.core.AdminConstants
import com.example.core.CsvAndBackupHelper
import com.example.model.MetricsSnapshot
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JsonModalDialog
import com.example.ui.components.OpsCard
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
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
  val tabs = listOf("Snapshots", "Audit Logs", "Diagnostics")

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
    Text("Insights & Audit", style = MaterialTheme.typography.headlineMedium)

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

  OpsCard {
    Text("Add / Edit Daily Play Console Snapshot", style = MaterialTheme.typography.titleMedium)
    Text("admin_metrics_snapshots/{yyyy-MM-dd}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (yyyy-MM-dd)") }, singleLine = true, modifier = Modifier.weight(1.2f).testTag("snapshot_date_input"))
      OutlinedTextField(value = marker, onValueChange = { marker = it }, label = { Text("Release Pin") }, placeholder = { Text("v${AdminConstants.CURRENT_VERSION_NAME}") }, singleLine = true, modifier = Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(value = installs, onValueChange = { installs = it.filter(Char::isDigit) }, label = { Text("Installs") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
      OutlinedTextField(value = uninstalls, onValueChange = { uninstalls = it.filter(Char::isDigit) }, label = { Text("Uninstalls") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(value = dau, onValueChange = { dau = it.filter(Char::isDigit) }, label = { Text("DAU") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
      OutlinedTextField(value = mau, onValueChange = { mau = it.filter(Char::isDigit) }, label = { Text("MAU") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
      OutlinedTextField(value = crashFree, onValueChange = { crashFree = it }, label = { Text("Crash-Free %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1.1f))
    }
    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
      Text("Save Snapshot")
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
      Text("Import")
    }
  }

  if (state.snapshots.isEmpty()) {
    EmptyStatePanel(
      icon = Icons.Rounded.Analytics,
      title = "No Daily Snapshots Recorded",
      subtitle = "Log free Play Console metrics above to build trend graphs and calculate DAU/MAU stickiness.",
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
            Icon(Icons.Rounded.Delete, contentDescription = "Delete snapshot ${s.date}", tint = OpsTheme.colors.critical)
          }
        }
        Text(
          "Installs: ${s.totalInstalls} · Net: ${if (s.netGrowth >= 0) "+${s.netGrowth}" else "${s.netGrowth}"} · DAU: ${s.dau} · MAU: ${s.mau} · Stickiness: ${"%.1f".format(Locale.US, s.stickinessPercent)}%",
          style = MaterialTheme.typography.bodySmall,
        )
        Text(
          "Uninstalls: ${s.uninstalls} · Crash-Free: ${"%.2f".format(Locale.US, s.crashFreePercent)}% · Cloud Users: ${s.cloudUsersCount}",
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
        onNotify("Copied $title.")
      },
      onShare = { sharePlainText(context, title, exportModalBody) },
      onDismiss = { exportModalTitle = null },
    )
  }

  if (showCsvImport) {
    AlertDialog(
      onDismissRequest = { showCsvImport = false },
      title = { Text("Import Play Console CSV") },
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
        ) { Text("Import Rows") }
      },
      dismissButton = { TextButton(onClick = { showCsvImport = false }) { Text("Cancel") } },
    )
  }

  pendingDeleteDate?.let { targetDate ->
    ConfirmActionDialog(
      title = "Delete snapshot $targetDate?",
      message = "This permanently removes the Play Console metrics record for $targetDate from Firestore.",
      confirmLabel = "Delete",
      isDestructive = true,
      onConfirm = { onDelete(targetDate) },
      onDismiss = { pendingDeleteDate = null },
    )
  }

  if (showConfirmCsvImport) {
    ConfirmActionDialog(
      title = "Import CSV snapshots?",
      message = "Matching dates will be overwritten in Firestore with the pasted CSV rows. Continue?",
      confirmLabel = "Import Now",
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
  val filters = listOf("ALL", "version_control", "remote_flags", "announcements", "metrics")

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text("admin_audit_logs (Immutable · limit 25)", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    OutlinedButton(onClick = { onLoadLogs(true) }) { Text("Refresh") }
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    filters.forEach { f ->
      val isSelected = filter == f
      FilterChip(
        selected = isSelected,
        onClick = { filter = f },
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
        label = { Text(f, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
      )
    }
  }

  val visible = state.auditLogs.filter { entry ->
    filter == "ALL" || entry.targetPath.contains(filter, ignoreCase = true) || entry.action.contains(filter, ignoreCase = true)
  }

  if (visible.isEmpty()) {
    EmptyStatePanel(
      icon = Icons.Rounded.History,
      title = "No Audit Entries Loaded",
      subtitle = "Every admin write automatically appends an immutable, read-only log entry.",
      actionLabel = "Load Audit Logs",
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
        Text("${entry.targetPath} · ${entry.actorEmail}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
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
        Text("Load More (limit 25)")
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

  OpsCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = OpsTheme.colors.healthy)
      Text("Environment & Security Diagnostics", style = MaterialTheme.typography.titleMedium)
    }
    Text("Project ID: ${state.envStatus.projectId}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
    Text("Database ID: ${state.envStatus.databaseId}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
    Text("Package: ${AdminConstants.ADMIN_PACKAGE_NAME}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
    StatusPill(
      text = "Main App Target: v${AdminConstants.CURRENT_VERSION_NAME} (${AdminConstants.CURRENT_VERSION_CODE})",
      containerColor = OpsTheme.colors.infoContainer,
      contentColor = OpsTheme.colors.info,
    )
    StatusPill(
      text = "Access Control: Server Rules Verified",
      containerColor = OpsTheme.colors.healthyContainer,
      contentColor = OpsTheme.colors.healthy,
      icon = Icons.Rounded.VerifiedUser,
    )
    Text("Cache: ${state.cacheStatsSummary}", style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
    Text(
      "Release Keystore Reminder: Before distributing a Release APK, register its SHA-1 and SHA-256 fingerprints in Firebase Console under ${AdminConstants.ADMIN_PACKAGE_NAME}.",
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
        Text("Ping Firestore")
      }
      OutlinedButton(onClick = { showConfirmClearCache = true }, modifier = Modifier.weight(1f).height(48.dp)) {
        Text("Clear Cache")
      }
    }
  }

  OpsCard {
    Text("Unified Config Backup Pack (SHA-256 Verified)", style = MaterialTheme.typography.titleMedium)
    Text(
      "Exports Version Control, Remote Flags, Support Links, and Domain Presets into a single checksum-protected JSON bundle for disaster recovery.",
      style = MaterialTheme.typography.bodySmall,
      color = OpsTheme.colors.inkMuted,
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(onClick = { showPackExport = true }, modifier = Modifier.weight(1f).height(48.dp)) {
        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Export Pack")
      }
      OutlinedButton(onClick = { showPackImport = true }, modifier = Modifier.weight(1f).height(48.dp)) {
        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Import Pack")
      }
    }
  }

  if (showPackExport) {
    val packJson = remember { onExportBackupPack() }
    JsonModalDialog(
      title = "Unified Admin Backup Pack",
      jsonContent = packJson,
      onCopy = {
        copyToClipboard(context, "OT Admin Backup Pack", packJson)
        onNotify("Copied SHA-256 Backup Pack.")
      },
      onShare = { sharePlainText(context, "ot_admin_backup_pack.json", packJson) },
      onDismiss = { showPackExport = false },
    )
  }

  if (showPackImport) {
    AlertDialog(
      onDismissRequest = { showPackImport = false },
      title = { Text("Import Unified Backup Pack") },
      text = {
        OutlinedTextField(
          value = importRaw,
          onValueChange = { importRaw = it },
          label = { Text("Paste ot_admin_backup_v1 JSON") },
          minLines = 6,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = { showConfirmPackImport = true },
          enabled = importRaw.isNotBlank(),
        ) { Text("Verify & Load Drafts") }
      },
      dismissButton = { TextButton(onClick = { showPackImport = false }) { Text("Cancel") } },
    )
  }

  if (showConfirmClearCache) {
    ConfirmActionDialog(
      title = "Clear local cache?",
      message = "The next refresh will re-fetch data from Firestore and use a few daily reads.",
      confirmLabel = "Clear Cache",
      onConfirm = onClearCache,
      onDismiss = { showConfirmClearCache = false },
    )
  }

  if (showConfirmPackImport) {
    ConfirmActionDialog(
      title = "Overwrite local drafts?",
      message = "Verifying and importing this backup pack will replace your current unsaved drafts across Releases and Controls.",
      confirmLabel = "Verify & Replace",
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
