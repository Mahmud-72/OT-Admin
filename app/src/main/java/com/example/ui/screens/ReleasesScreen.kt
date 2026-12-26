package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NewLabel
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.AdminConstants
import com.example.core.CsvAndBackupHelper
import com.example.core.SupportedLanguage
import com.example.model.ConfigHistoryEntry
import com.example.model.InAppNoticeItem
import com.example.model.VersionControlConfig
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JsonModalDialog
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.LiveBadge
import com.example.ui.components.OpsCard
import com.example.ui.components.ReservedBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.WarningBanner
import com.example.ui.components.copyToClipboard
import com.example.ui.components.sharePlainText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState

@Composable
fun ReleasesScreen(
  state: AdminUiState,
  onUpdateDraft: ((VersionControlConfig) -> VersionControlConfig) -> Unit,
  onResetDraft: () -> Unit,
  onRequestSave: () -> Unit,
  onImportJson: (String) -> Unit,
  onLoadHistory: (Boolean) -> Unit,
  onRestoreHistory: (ConfigHistoryEntry) -> Unit,
  onLoadNotices: () -> Unit,
  onSaveNotices: (List<InAppNoticeItem>) -> Unit,
  onNotify: (String) -> Unit,
) {
  var subTab by remember { mutableIntStateOf(0) }
  val tabs = listOf("Version Gate", "Rollback", "Notices")

  LaunchedEffect(subTab) {
    if (subTab == 1 && state.configHistory.isEmpty()) onLoadHistory(true)
    if (subTab == 2 && state.inAppNotices.isEmpty()) onLoadNotices()
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text("Releases & Prompts", style = MaterialTheme.typography.headlineMedium)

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
      0 -> VersionGateEditor(state, onUpdateDraft, onResetDraft, onRequestSave, onImportJson, onNotify)
      1 -> ConfigHistoryPane(state, onLoadHistory) { entry ->
        onRestoreHistory(entry)
        subTab = 0
      }
      2 -> InAppNoticesPane(state.inAppNotices, state.isSaving, onSaveNotices, onNotify)
    }
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun VersionGateEditor(
  state: AdminUiState,
  onUpdateDraft: ((VersionControlConfig) -> VersionControlConfig) -> Unit,
  onResetDraft: () -> Unit,
  onRequestSave: () -> Unit,
  onImportJson: (String) -> Unit,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current
  val draft = state.versionDraft
  var selectedLang by remember { mutableStateOf(SupportedLanguage.EN) }
  var showExport by remember { mutableStateOf(false) }
  var showImport by remember { mutableStateOf(false) }
  var importText by remember { mutableStateOf("") }
  var showConfirmRevert by remember { mutableStateOf(false) }
  var showConfirmImport by remember { mutableStateOf(false) }

  LiveBadge()

  Surface(
    shape = MaterialTheme.shapes.small,
    color = OpsTheme.colors.infoContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Info, contentDescription = null, tint = OpsTheme.colors.info, modifier = Modifier.size(18.dp))
      Text(
        "Main app checks every 2 hours online and snoozes optional updates for 24 hours. Current Play APK: v${AdminConstants.CURRENT_VERSION_NAME} (versionCode ${AdminConstants.CURRENT_VERSION_CODE}).",
        style = MaterialTheme.typography.bodySmall,
        color = OpsTheme.colors.info,
      )
    }
  }

  AnimatedVisibility(visible = draft.forceUpdate || draft.minVersionCode > AdminConstants.CURRENT_VERSION_CODE) {
    WarningBanner(
      isCritical = true,
      message = buildString {
        if (draft.forceUpdate) append("CAUTION: force_update blocks users below min_version_code. ")
        if (draft.minVersionCode > AdminConstants.CURRENT_VERSION_CODE) {
          append("WARNING: min_version_code (${draft.minVersionCode}) > live #${AdminConstants.CURRENT_VERSION_CODE} — verify Play Store rollout first!")
        }
      },
    )
  }

  OpsCard {
    Text("app_config/version_control", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = draft.minVersionCode.toString(),
        onValueChange = { v -> onUpdateDraft { it.copy(minVersionCode = v.filter(Char::isDigit).toIntOrNull() ?: 0) } },
        label = { Text("min_version_code") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("min_version_input"),
      )
      OutlinedTextField(
        value = draft.latestVersionCode.toString(),
        onValueChange = { v -> onUpdateDraft { it.copy(latestVersionCode = v.filter(Char::isDigit).toIntOrNull() ?: 0) } },
        label = { Text("latest_version_code") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("latest_version_input"),
      )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = draft.recommendedVersionCode.toString(),
        onValueChange = { v -> onUpdateDraft { it.copy(recommendedVersionCode = v.filter(Char::isDigit).toIntOrNull() ?: 0) } },
        label = { Text("recommended (Reserved)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = draft.reviewPromptMinSessions.toString(),
        onValueChange = { v -> onUpdateDraft { it.copy(reviewPromptMinSessions = v.filter(Char::isDigit).toIntOrNull() ?: 1) } },
        label = { Text("review sessions (Reserved)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
    }
    ReservedBadge("Reserved · recommended_version_code & review_prompt_*")

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("force_update", style = MaterialTheme.typography.titleSmall)
        Text("Removes dismiss button for users below min_version_code.", style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
      }
      Switch(
        checked = draft.forceUpdate,
        onCheckedChange = { checked -> onUpdateDraft { it.copy(forceUpdate = checked) } },
        modifier = Modifier.testTag("force_update_switch"),
      )
    }

    OutlinedTextField(
      value = draft.updateUrl,
      onValueChange = { v -> onUpdateDraft { it.copy(updateUrl = v) } },
      label = { Text("update_url (https:// or market://)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = draft.playStoreUrl,
      onValueChange = { v -> onUpdateDraft { it.copy(playStoreUrl = v) } },
      label = { Text("play_store_url (https:// or market://)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
  }

  // 5-Language Localized Copy Editor
  OpsCard {
    Text("5-Language Update Dialog Copy", style = MaterialTheme.typography.titleMedium)
    LanguageSelectorRow(selected = selectedLang, onSelect = { selectedLang = it })

    val tag = selectedLang.tag
    val dir = if (selectedLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = draft.titles[tag].orEmpty(),
          onValueChange = { v -> onUpdateDraft { it.copy(titles = it.titles + (tag to v)) } },
          label = { Text("update_title_$tag") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = draft.descriptions[tag].orEmpty(),
          onValueChange = { v -> onUpdateDraft { it.copy(descriptions = it.descriptions + (tag to v)) } },
          label = { Text("update_desc_$tag") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = draft.updateButtonTexts[tag].orEmpty(),
            onValueChange = { v -> onUpdateDraft { it.copy(updateButtonTexts = it.updateButtonTexts + (tag to v)) } },
            label = { Text("update_btn_text_$tag") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = draft.dismissButtonTexts[tag].orEmpty(),
            onValueChange = { v -> onUpdateDraft { it.copy(dismissButtonTexts = it.dismissButtonTexts + (tag to v)) } },
            label = { Text("dismiss_btn_text_$tag") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }

  // Live Android Dialog Preview (Force / Optional + true RTL for Arabic)
  OpsCard(borderColor = if (draft.forceUpdate) OpsTheme.colors.critical.copy(alpha = 0.5f) else OpsTheme.colors.healthy.copy(alpha = 0.45f)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Live Dialog Preview (${selectedLang.nativeLabel})", style = MaterialTheme.typography.titleMedium)
      StatusPill(
        text = if (draft.forceUpdate) "FORCE" else "OPTIONAL",
        containerColor = if (draft.forceUpdate) OpsTheme.colors.criticalContainer else OpsTheme.colors.healthyContainer,
        contentColor = if (draft.forceUpdate) OpsTheme.colors.critical else OpsTheme.colors.healthy,
      )
    }

    val dir = if (selectedLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = OpsTheme.colors.well,
        border = BorderStroke(1.dp, OpsTheme.colors.borderStrong),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
              text = draft.titles[selectedLang.tag].orEmpty().ifBlank { "Update Available" },
              style = MaterialTheme.typography.titleLarge,
            )
          }
          Text(
            text = draft.descriptions[selectedLang.tag].orEmpty().ifBlank { "New improvements are ready." },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!draft.forceUpdate) {
              TextButton(onClick = {}) {
                Text(draft.dismissButtonTexts[selectedLang.tag].orEmpty().ifBlank { "Later" })
              }
            }
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = {},
              colors = if (draft.forceUpdate) ButtonDefaults.buttonColors(containerColor = OpsTheme.colors.critical) else ButtonDefaults.buttonColors(),
            ) {
              Text(draft.updateButtonTexts[selectedLang.tag].orEmpty().ifBlank { "Update Now" })
            }
          }
        }
      }
    }
  }

  // Action Strip: Export / Import JSON / Revert / Save with Diff Confirm
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(onClick = { showExport = true }, modifier = Modifier.weight(1f)) {
      Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text("Export JSON")
    }
    OutlinedButton(onClick = { showImport = true }, modifier = Modifier.weight(1f)) {
      Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text("Import JSON")
    }
  }
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    OutlinedButton(onClick = { showConfirmRevert = true }, modifier = Modifier.weight(1f).height(48.dp)) {
      Text("Revert Draft")
    }
    Button(
      onClick = onRequestSave,
      modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_version_control_button"),
    ) {
      Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text("Review Diff & Publish")
    }
  }

  if (showExport) {
    val jsonStr = remember(draft) { draft.toJson().toString(2) }
    JsonModalDialog(
      title = "Version Control Backup JSON",
      jsonContent = jsonStr,
      onCopy = {
        copyToClipboard(context, "Version Control JSON", jsonStr)
        onNotify("Copied Version Control JSON.")
      },
      onShare = { sharePlainText(context, "version_control.json", jsonStr) },
      onDismiss = { showExport = false },
    )
  }

  if (showImport) {
    AlertDialog(
      onDismissRequest = { showImport = false },
      title = { Text("Import Version Control JSON") },
      text = {
        OutlinedTextField(
          value = importText,
          onValueChange = { importText = it },
          label = { Text("Paste exported JSON") },
          minLines = 5,
          maxLines = 10,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = { showConfirmImport = true },
          enabled = importText.isNotBlank(),
        ) { Text("Load Draft") }
      },
      dismissButton = { TextButton(onClick = { showImport = false }) { Text("Cancel") } },
    )
  }

  if (showConfirmRevert) {
    ConfirmActionDialog(
      title = "Revert unsaved changes?",
      message = "All edits in this Version Gate draft will be reset back to the currently published baseline.",
      confirmLabel = "Revert Draft",
      isDestructive = true,
      onConfirm = onResetDraft,
      onDismiss = { showConfirmRevert = false },
    )
  }

  if (showConfirmImport) {
    ConfirmActionDialog(
      title = "Import JSON into draft?",
      message = "This will replace your current Version Gate draft fields with the pasted JSON values.",
      confirmLabel = "Replace Draft",
      onConfirm = {
        onImportJson(importText)
        importText = ""
        showImport = false
      },
      onDismiss = { showConfirmImport = false },
    )
  }
}

@Composable
private fun ConfigHistoryPane(
  state: AdminUiState,
  onLoadHistory: (Boolean) -> Unit,
  onRestore: (ConfigHistoryEntry) -> Unit,
) {
  var pendingRestore by remember { mutableStateOf<ConfigHistoryEntry?>(null) }

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text("Immutable Config Revisions", style = MaterialTheme.typography.titleMedium)
    OutlinedButton(onClick = { onLoadHistory(true) }) { Text("Refresh") }
  }
  if (state.configHistory.isEmpty()) {
    EmptyStatePanel(
      icon = Icons.Rounded.History,
      title = "No Revision Snapshots Loaded",
      subtitle = "Every config publish automatically stores an immutable snapshot here for 1-tap rollback.",
      actionLabel = "Load History",
      onAction = { onLoadHistory(true) },
    )
  } else {
    state.configHistory.forEach { entry ->
      OpsCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(entry.targetPath, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
          Text(CsvAndBackupHelper.formatTimestampShort(entry.createdAtEpochMs), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
        }
        Text(entry.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(entry.actorEmail, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
          OutlinedButton(onClick = { pendingRestore = entry }) {
            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Restore Draft")
          }
        }
      }
    }
    if (state.configHistoryHasMore) {
      OutlinedButton(onClick = { onLoadHistory(false) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Text("Load More (limit 25)")
      }
    }
  }

  pendingRestore?.let { entry ->
    ConfirmActionDialog(
      title = "Restore revision into draft?",
      message = "Current unsaved edits for ${entry.targetPath} will be replaced with the snapshot from ${CsvAndBackupHelper.formatTimestampShort(entry.createdAtEpochMs)}.",
      confirmLabel = "Restore Draft",
      onConfirm = { onRestore(entry) },
      onDismiss = { pendingRestore = null },
    )
  }
}

@Composable
private fun InAppNoticesPane(
  notices: List<InAppNoticeItem>,
  isSaving: Boolean,
  onSaveNotices: (List<InAppNoticeItem>) -> Unit,
  onNotify: (String) -> Unit,
) {
  var localItems by remember(notices) { mutableStateOf(notices) }
  var previewLang by remember { mutableStateOf(SupportedLanguage.EN) }
  var editingId by remember { mutableStateOf<String?>(null) }
  var newTitle by remember { mutableStateOf("") }
  var newBody by remember { mutableStateOf("") }
  var newSeverity by remember { mutableStateOf("info") }
  var newDismissible by remember { mutableStateOf(true) }
  var newMinVersion by remember { mutableStateOf(AdminConstants.CURRENT_VERSION_CODE.toString()) }
  var newMaxVersion by remember { mutableStateOf(AdminConstants.DEFAULT_NOTICE_MAX_VERSION.toString()) }
  var newStartUtc by remember { mutableStateOf("") }
  var newEndUtc by remember { mutableStateOf("") }
  var newCtaLabel by remember { mutableStateOf("") }
  var newCtaUrl by remember { mutableStateOf("") }
  var pendingDeleteNotice by remember { mutableStateOf<InAppNoticeItem?>(null) }

  LiveBadge("LIVE · in_app_notices (syncs ~4h)")
  LanguageSelectorRow(selected = previewLang, onSelect = { previewLang = it })

  OpsCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        if (editingId == null) "Add In-App Notice / Known Issue" else "Edit Notice ($editingId)",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.weight(1f),
      )
      if (editingId != null) {
        TextButton(onClick = {
          editingId = null
          newTitle = ""
          newBody = ""
          newStartUtc = ""
          newEndUtc = ""
          newCtaLabel = ""
          newCtaUrl = ""
          newMinVersion = AdminConstants.CURRENT_VERSION_CODE.toString()
          newMaxVersion = AdminConstants.DEFAULT_NOTICE_MAX_VERSION.toString()
        }) { Text("Cancel") }
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      listOf("info", "warning", "critical").forEach { sev ->
        val selected = newSeverity == sev
        if (selected) {
          Button(
            onClick = { newSeverity = sev },
            colors = ButtonDefaults.buttonColors(
              containerColor = when (sev) {
                "critical" -> OpsTheme.colors.critical
                "warning" -> OpsTheme.colors.warning
                else -> MaterialTheme.colorScheme.primary
              },
            ),
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Text(sev.replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Bold)
          }
        } else {
          OutlinedButton(
            onClick = { newSeverity = sev },
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Text(sev.replaceFirstChar { it.uppercase() })
          }
        }
      }
    }
    OutlinedTextField(
      value = newTitle,
      onValueChange = { newTitle = it },
      label = { Text("Notice title (${previewLang.tag})") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = newBody,
      onValueChange = { newBody = it },
      label = { Text("Notice body (${previewLang.tag})") },
      minLines = 2,
      modifier = Modifier.fillMaxWidth(),
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = newMinVersion,
        onValueChange = { newMinVersion = it.filter(Char::isDigit) },
        label = { Text("target_min_version") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = newMaxVersion,
        onValueChange = { newMaxVersion = it.filter(Char::isDigit) },
        label = { Text("target_max_version") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = newStartUtc,
        onValueChange = { newStartUtc = it },
        label = { Text("start_utc (optional)") },
        placeholder = { Text("2026-12-26T00:00:00Z") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = newEndUtc,
        onValueChange = { newEndUtc = it },
        label = { Text("end_utc (optional)") },
        placeholder = { Text("2026-12-31T23:59:59Z") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = newCtaLabel,
        onValueChange = { newCtaLabel = it },
        label = { Text("cta_label (optional)") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = newCtaUrl,
        onValueChange = { newCtaUrl = it },
        label = { Text("cta_url (https://)") },
        singleLine = true,
        modifier = Modifier.weight(1.3f),
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("Dismissible", style = MaterialTheme.typography.titleSmall)
        Text("Allow users to close this notice card.", style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
      }
      Switch(checked = newDismissible, onCheckedChange = { newDismissible = it })
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      if (editingId != null) {
        OutlinedButton(
          onClick = {
            editingId = InAppNoticeItem.newNoticeId()
            onNotify("Assigned new Notice ID so dismissed users will see this update.")
          },
          modifier = Modifier.weight(1f).height(48.dp).testTag("create_new_notice_id_button"),
        ) {
          Icon(Icons.Rounded.NewLabel, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Create New ID")
        }
      }
      Button(
        onClick = {
          val canAdd = editingId != null || localItems.size < AdminConstants.MAX_IN_APP_NOTICES
          if (newTitle.isNotBlank() && canAdd) {
            val minV = newMinVersion.toIntOrNull() ?: 1
            val maxV = newMaxVersion.toIntOrNull() ?: AdminConstants.DEFAULT_NOTICE_MAX_VERSION
            val existing = editingId?.let { id -> localItems.find { it.id == id } }
            val updated = InAppNoticeItem(
              id = editingId ?: InAppNoticeItem.newNoticeId(),
              severity = newSeverity,
              enabled = existing?.enabled ?: true,
              dismissible = newDismissible,
              targetMinVersion = minV,
              targetMaxVersion = maxV,
              startUtc = newStartUtc.trim(),
              endUtc = newEndUtc.trim(),
              titles = (existing?.titles.orEmpty()) + (previewLang.tag to newTitle.trim()),
              bodies = (existing?.bodies.orEmpty()) + (previewLang.tag to newBody.trim()),
              ctaLabel = newCtaLabel.trim(),
              ctaUrl = newCtaUrl.trim(),
            )
            localItems = if (existing != null) {
              localItems.map { if (it.id == existing.id) updated else it }
            } else {
              listOf(updated) + localItems
            }
            editingId = null
            newTitle = ""
            newBody = ""
            newStartUtc = ""
            newEndUtc = ""
            newCtaLabel = ""
            newCtaUrl = ""
            newMinVersion = AdminConstants.CURRENT_VERSION_CODE.toString()
            newMaxVersion = AdminConstants.DEFAULT_NOTICE_MAX_VERSION.toString()
          } else if (localItems.size >= AdminConstants.MAX_IN_APP_NOTICES && editingId == null) {
            onNotify("Maximum ${AdminConstants.MAX_IN_APP_NOTICES} notices reached.")
          }
        },
        modifier = Modifier.weight(1.2f).height(48.dp),
      ) {
        Icon(if (editingId == null) Icons.Rounded.Add else Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
          if (editingId == null) "Add Notice (${localItems.size}/${AdminConstants.MAX_IN_APP_NOTICES})" else "Save to List",
        )
      }
    }
  }

  localItems.forEach { item ->
    val dir = if (previewLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
      OpsCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusPill(
              text = item.severity.uppercase(),
              containerColor = when (item.severity) {
                "critical" -> OpsTheme.colors.criticalContainer
                "warning" -> OpsTheme.colors.warningContainer
                else -> OpsTheme.colors.infoContainer
              },
              contentColor = when (item.severity) {
                "critical" -> OpsTheme.colors.critical
                "warning" -> OpsTheme.colors.warning
                else -> OpsTheme.colors.info
              },
            )
            StatusPill(
              text = "v${item.targetMinVersion}–${item.targetMaxVersion}",
              containerColor = OpsTheme.colors.well,
              contentColor = OpsTheme.colors.inkMuted,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
              checked = item.enabled,
              onCheckedChange = { on -> localItems = localItems.map { if (it.id == item.id) it.copy(enabled = on) else it } },
            )
            IconButton(onClick = { pendingDeleteNotice = item }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete notice", tint = OpsTheme.colors.critical)
            }
          }
        }
        Text(item.id, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
        Text(item.titles[previewLang.tag].orEmpty().ifBlank { item.titles.values.firstOrNull { it.isNotBlank() }.orEmpty() }, style = MaterialTheme.typography.titleSmall)
        Text(item.bodies[previewLang.tag].orEmpty().ifBlank { item.bodies.values.firstOrNull { it.isNotBlank() }.orEmpty() }, style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
        if (item.startUtc.isNotBlank() || item.endUtc.isNotBlank()) {
          Text("Window: ${item.startUtc.ifBlank { "now" }} → ${item.endUtc.ifBlank { "open" }}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = {
              editingId = item.id
              newSeverity = item.severity
              newDismissible = item.dismissible
              newMinVersion = item.targetMinVersion.toString()
              newMaxVersion = item.targetMaxVersion.toString()
              newStartUtc = item.startUtc
              newEndUtc = item.endUtc
              newCtaLabel = item.ctaLabel
              newCtaUrl = item.ctaUrl
              newTitle = item.titles[previewLang.tag].orEmpty()
              newBody = item.bodies[previewLang.tag].orEmpty()
            },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Edit")
          }
          OutlinedButton(
            onClick = {
              val freshId = InAppNoticeItem.newNoticeId()
              localItems = localItems.map { if (it.id == item.id) it.copy(id = freshId) else it }
              onNotify("New ID assigned ($freshId). Publish to notify previously dismissed users.")
            },
            modifier = Modifier.weight(1.2f),
          ) {
            Icon(Icons.Rounded.NewLabel, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Create New Notice ID")
          }
        }
      }
    }
  }

  HorizontalDivider(color = OpsTheme.colors.border)
  Button(
    onClick = { onSaveNotices(localItems) },
    enabled = !isSaving,
    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("publish_in_app_notices_button"),
  ) {
    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text(if (isSaving) "Publishing..." else "Review Diff & Publish Notices")
  }

  pendingDeleteNotice?.let { target ->
    ConfirmActionDialog(
      title = "Delete notice card?",
      message = "This removes the notice from the local list. Remember to tap Review Diff & Publish Notices to save changes.",
      confirmLabel = "Delete",
      isDestructive = true,
      onConfirm = {
        localItems = localItems.filterNot { it.id == target.id }
        if (editingId == target.id) editingId = null
      },
      onDismiss = { pendingDeleteNotice = null },
    )
  }
}
