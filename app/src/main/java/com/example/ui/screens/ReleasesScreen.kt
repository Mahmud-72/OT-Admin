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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Build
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
import androidx.compose.material.icons.rounded.Visibility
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
import com.example.R
import com.example.core.AdminConstants
import com.example.core.CsvAndBackupHelper
import com.example.core.DisplaySanitizer
import com.example.core.SupportedLanguage
import com.example.core.WorldTimeHelper
import com.example.model.ConfigHistoryEntry
import com.example.model.InAppNoticeItem
import com.example.model.NoticeDisplayMode
import com.example.model.RoleCapabilities
import com.example.model.VersionControlConfig
import com.example.ui.components.CollapsibleOpsCard
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JsonModalDialog
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.LiveBadge
import com.example.ui.components.LocalPreferredTimezoneId
import com.example.ui.components.NoticePreviewDialog
import com.example.ui.components.OpsCard
import com.example.ui.components.UtcTimeWindowPickerCard
import com.example.ui.components.ReservedBadge
import com.example.ui.components.SuperAdminLockBadge
import com.example.ui.components.SwitchConfirmDialog
import com.example.ui.components.SwitchConfirmRequest
import com.example.ui.components.SwitchRiskLevel
import com.example.ui.components.StatusPill
import com.example.ui.components.WarningBanner
import com.example.ui.components.copyToClipboard
import com.example.ui.components.lStr
import com.example.ui.components.sharePlainText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState

private enum class ReleaseSubTab(@androidx.annotation.StringRes val labelRes: Int) {
  GATE(R.string.releases_tab_gate),
  HISTORY(R.string.releases_tab_rollback),
  NOTICES(R.string.releases_tab_notices),
}

private enum class VersionCardKey { GATE, COPY }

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
  onRepairLegacyNotices: () -> Unit,
  onNotify: (String) -> Unit,
) {
  val caps = state.roleCapabilities
  val visibleTabs = remember(caps.canViewVersionGate, caps.canViewConfigHistory, caps.canViewNotices) {
    buildList {
      if (caps.canViewVersionGate) add(ReleaseSubTab.GATE)
      if (caps.canViewConfigHistory) add(ReleaseSubTab.HISTORY)
      if (caps.canViewNotices) add(ReleaseSubTab.NOTICES)
    }
  }
  var activeTab by remember(visibleTabs) { mutableStateOf(visibleTabs.firstOrNull() ?: ReleaseSubTab.NOTICES) }

  LaunchedEffect(activeTab) {
    if (activeTab == ReleaseSubTab.HISTORY && state.configHistory.isEmpty()) onLoadHistory(true)
    if (activeTab == ReleaseSubTab.NOTICES && state.inAppNotices.isEmpty()) onLoadNotices()
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      if (visibleTabs.size == 1 && visibleTabs.first() == ReleaseSubTab.NOTICES) {
        lStr(R.string.releases_tab_notices)
      } else {
        lStr(R.string.releases_title)
      },
      style = MaterialTheme.typography.headlineMedium,
    )

    if (visibleTabs.size > 1) {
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
    }

    when (activeTab) {
      ReleaseSubTab.GATE -> VersionGateEditor(state, caps, onUpdateDraft, onResetDraft, onRequestSave, onImportJson, onNotify)
      ReleaseSubTab.HISTORY -> ConfigHistoryPane(state, caps, onLoadHistory) { entry ->
        onRestoreHistory(entry)
        if (ReleaseSubTab.GATE in visibleTabs) activeTab = ReleaseSubTab.GATE
      }
      ReleaseSubTab.NOTICES -> InAppNoticesPane(
        notices = state.inAppNotices,
        legacyNoticesWarning = state.legacyNoticesWarning,
        caps = caps,
        syncNoticesRev = state.syncManifest.inAppNoticesRev,
        isSaving = state.isSaving,
        onSaveNotices = onSaveNotices,
        onRepairLegacyNotices = onRepairLegacyNotices,
        onNotify = onNotify,
      )
    }
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun VersionGateEditor(
  state: AdminUiState,
  caps: RoleCapabilities,
  onUpdateDraft: ((VersionControlConfig) -> VersionControlConfig) -> Unit,
  onResetDraft: () -> Unit,
  onRequestSave: () -> Unit,
  onImportJson: (String) -> Unit,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current
  val baseline = state.versionBaseline
  val draft = state.versionDraft
  var expandedCard by remember { mutableStateOf<VersionCardKey?>(null) }
  var selectedLang by remember { mutableStateOf(SupportedLanguage.EN) }
  var showExport by remember { mutableStateOf(false) }
  var showImport by remember { mutableStateOf(false) }
  var importText by remember { mutableStateOf("") }
  var showConfirmRevert by remember { mutableStateOf(false) }
  var showConfirmImport by remember { mutableStateOf(false) }
  var pendingForceSwitch by remember { mutableStateOf<SwitchConfirmRequest?>(null) }

  // Auto-fold safely only when a publish/save confirms and updates baseline.
  LaunchedEffect(baseline) {
    expandedCard = null
  }

  val gateModified = baseline.minVersionCode != draft.minVersionCode ||
    baseline.latestVersionCode != draft.latestVersionCode ||
    baseline.recommendedVersionCode != draft.recommendedVersionCode ||
    baseline.reviewPromptMinSessions != draft.reviewPromptMinSessions ||
    baseline.forceUpdate != draft.forceUpdate ||
    baseline.updateUrl != draft.updateUrl ||
    baseline.playStoreUrl != draft.playStoreUrl
  val copyModified = baseline.titles != draft.titles ||
    baseline.descriptions != draft.descriptions ||
    baseline.updateButtonTexts != draft.updateButtonTexts ||
    baseline.dismissButtonTexts != draft.dismissButtonTexts
  val anyModified = gateModified || copyModified
  val filledLangCount = SupportedLanguage.entries.count { lang ->
    !draft.titles[lang.tag].isNullOrBlank() || !draft.descriptions[lang.tag].isNullOrBlank()
  }

  LiveBadge()

  val copiedVcJsonMsg = lStr(R.string.msg_copied, "Version Control JSON")
  val forceOnImpact = lStr(R.string.switch_impact_force_update_on)
  val defaultDraftImpact = lStr(R.string.switch_impact_default_draft)

  Surface(
    shape = MaterialTheme.shapes.small,
    color = OpsTheme.colors.infoContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Info, contentDescription = null, tint = OpsTheme.colors.info, modifier = Modifier.size(18.dp))
      Text(
        lStr(R.string.releases_sync_note, AdminConstants.CURRENT_VERSION_NAME, AdminConstants.CURRENT_VERSION_CODE),
        style = MaterialTheme.typography.bodySmall,
        color = OpsTheme.colors.info,
      )
    }
  }

  AnimatedVisibility(visible = draft.forceUpdate || draft.minVersionCode > AdminConstants.CURRENT_VERSION_CODE) {
    val forceCaution = lStr(R.string.releases_force_caution)
    val minWarning = lStr(R.string.releases_min_warning, draft.minVersionCode, AdminConstants.CURRENT_VERSION_CODE)
    WarningBanner(
      isCritical = true,
      message = buildString {
        if (draft.forceUpdate) append(forceCaution)
        if (draft.minVersionCode > AdminConstants.CURRENT_VERSION_CODE) {
          append(minWarning)
        }
      },
    )
  }

  CollapsibleOpsCard(
    title = lStr(R.string.section_version_control),
    subtitle = lStr(
      R.string.summary_vc_gate,
      draft.minVersionCode,
      draft.latestVersionCode,
      lStr(if (draft.forceUpdate) R.string.badge_force else R.string.badge_optional),
    ),
    icon = Icons.Rounded.SystemUpdate,
    statusText = lStr(if (draft.forceUpdate) R.string.badge_force else R.string.status_saved),
    statusContainerColor = if (draft.forceUpdate) OpsTheme.colors.criticalContainer else OpsTheme.colors.healthyContainer,
    statusContentColor = if (draft.forceUpdate) OpsTheme.colors.critical else OpsTheme.colors.healthy,
    isModified = gateModified,
    canExpand = caps.canEditVersionGate,
    expanded = expandedCard == VersionCardKey.GATE,
    onToggleExpand = {
      expandedCard = if (expandedCard == VersionCardKey.GATE) null else VersionCardKey.GATE
    },
    toggleTag = "toggle_version_gate_card",
  ) {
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
    ReservedBadge(lStr(R.string.releases_reserved_badge))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("force_update", style = MaterialTheme.typography.titleSmall)
        Text(lStr(R.string.releases_force_desc), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
        if (!caps.canToggleForceUpdate) {
          SuperAdminLockBadge()
        }
      }
      Switch(
        checked = draft.forceUpdate,
        enabled = caps.canToggleForceUpdate,
        onCheckedChange = { checked ->
          pendingForceSwitch = SwitchConfirmRequest(
            keyName = "force_update",
            title = "force_update",
            newValue = checked,
            impactMessage = if (checked) forceOnImpact else defaultDraftImpact,
            riskLevel = if (checked) SwitchRiskLevel.HIGH_RISK else SwitchRiskLevel.STANDARD,
            onConfirm = { onUpdateDraft { it.copy(forceUpdate = checked) } },
          )
        },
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
    OutlinedButton(
      onClick = { expandedCard = null },
      modifier = Modifier.fillMaxWidth().height(48.dp),
    ) {
      Text(lStr(R.string.action_fold_close))
    }
  }

  // 5-Language Localized Copy Editor (Folded Summary Card)
  CollapsibleOpsCard(
    title = lStr(R.string.releases_copy_editor_title),
    subtitle = lStr(R.string.summary_langs_filled, filledLangCount),
    icon = Icons.Rounded.Edit,
    statusText = lStr(if (filledLangCount > 0) R.string.status_set else R.string.status_empty),
    statusContainerColor = if (filledLangCount > 0) OpsTheme.colors.healthyContainer else OpsTheme.colors.well,
    statusContentColor = if (filledLangCount > 0) OpsTheme.colors.healthy else OpsTheme.colors.inkMuted,
    isModified = copyModified,
    canExpand = caps.canEditVersionGate,
    expanded = expandedCard == VersionCardKey.COPY,
    onToggleExpand = {
      expandedCard = if (expandedCard == VersionCardKey.COPY) null else VersionCardKey.COPY
    },
    toggleTag = "toggle_version_copy_card",
  ) {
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
    OutlinedButton(
      onClick = { expandedCard = null },
      modifier = Modifier.fillMaxWidth().height(48.dp),
    ) {
      Text(lStr(R.string.action_fold_close))
    }
  }

  // Live Android Dialog Preview (Force / Optional + true RTL for Arabic)
  OpsCard(borderColor = if (draft.forceUpdate) OpsTheme.colors.critical.copy(alpha = 0.5f) else OpsTheme.colors.healthy.copy(alpha = 0.45f)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(lStr(R.string.releases_preview_title, selectedLang.nativeLabel), style = MaterialTheme.typography.titleMedium)
      StatusPill(
        text = lStr(if (draft.forceUpdate) R.string.badge_force else R.string.badge_optional),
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
              text = draft.titles[selectedLang.tag].orEmpty().ifBlank { lStr(R.string.releases_preview_default_title) },
              style = MaterialTheme.typography.titleLarge,
            )
          }
          Text(
            text = draft.descriptions[selectedLang.tag].orEmpty().ifBlank { lStr(R.string.releases_preview_default_desc) },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!draft.forceUpdate) {
              TextButton(onClick = {}) {
                Text(draft.dismissButtonTexts[selectedLang.tag].orEmpty().ifBlank { lStr(R.string.releases_preview_default_later) })
              }
            }
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = {},
              colors = if (draft.forceUpdate) ButtonDefaults.buttonColors(containerColor = OpsTheme.colors.critical) else ButtonDefaults.buttonColors(),
            ) {
              Text(draft.updateButtonTexts[selectedLang.tag].orEmpty().ifBlank { lStr(R.string.releases_preview_default_update) })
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
      Text(lStr(R.string.releases_export_json))
    }
    if (caps.canEditVersionGate) {
      OutlinedButton(onClick = { showImport = true }, modifier = Modifier.weight(1f)) {
        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.releases_import_json))
      }
    }
  }
  if (caps.canEditVersionGate && anyModified) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(onClick = { showConfirmRevert = true }, modifier = Modifier.weight(1f).height(48.dp)) {
        Text(lStr(R.string.action_revert_draft))
      }
      Button(
        onClick = onRequestSave,
        modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_version_control_button"),
      ) {
        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.action_review_diff_publish))
      }
    }
  }

  if (showExport) {
    val jsonStr = remember(draft) { draft.toJson().toString(2) }
    JsonModalDialog(
      title = lStr(R.string.releases_export_modal_title),
      jsonContent = jsonStr,
      onCopy = {
        copyToClipboard(context, "Version Control JSON", jsonStr)
        onNotify(copiedVcJsonMsg)
      },
      onShare = { sharePlainText(context, "version_control.json", jsonStr) },
      onDismiss = { showExport = false },
    )
  }

  pendingForceSwitch?.let { req ->
    SwitchConfirmDialog(
      request = req,
      onDismiss = { pendingForceSwitch = null },
    )
  }

  if (showImport) {
    AlertDialog(
      onDismissRequest = { showImport = false },
      title = { Text(lStr(R.string.releases_import_modal_title)) },
      text = {
        OutlinedTextField(
          value = importText,
          onValueChange = { importText = it },
          label = { Text(lStr(R.string.releases_import_label)) },
          minLines = 5,
          maxLines = 10,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = { showConfirmImport = true },
          enabled = importText.isNotBlank(),
        ) { Text(lStr(R.string.releases_load_draft)) }
      },
      dismissButton = { TextButton(onClick = { showImport = false }) { Text(lStr(R.string.action_cancel)) } },
    )
  }

  if (showConfirmRevert) {
    ConfirmActionDialog(
      title = lStr(R.string.releases_revert_title),
      message = lStr(R.string.releases_revert_msg),
      confirmLabel = lStr(R.string.action_revert_draft),
      isDestructive = true,
      onConfirm = onResetDraft,
      onDismiss = { showConfirmRevert = false },
    )
  }

  if (showConfirmImport) {
    ConfirmActionDialog(
      title = lStr(R.string.releases_import_confirm_title),
      message = lStr(R.string.releases_import_confirm_msg),
      confirmLabel = lStr(R.string.releases_replace_draft),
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
  caps: RoleCapabilities,
  onLoadHistory: (Boolean) -> Unit,
  onRestore: (ConfigHistoryEntry) -> Unit,
) {
  var pendingRestore by remember { mutableStateOf<ConfigHistoryEntry?>(null) }

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(lStr(R.string.releases_history_title), style = MaterialTheme.typography.titleMedium)
    OutlinedButton(onClick = { onLoadHistory(true) }) { Text(lStr(R.string.action_refresh)) }
  }
  if (state.configHistory.isEmpty()) {
    EmptyStatePanel(
      icon = Icons.Rounded.History,
      title = lStr(R.string.releases_history_empty_title),
      subtitle = lStr(R.string.releases_history_empty_sub),
      actionLabel = lStr(R.string.action_load_history),
      onAction = { onLoadHistory(true) },
    )
  } else {
    state.configHistory.forEach { entry ->
      OpsCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(lStr(DisplaySanitizer.friendlySectionRes(entry.targetPath)), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
          Text(CsvAndBackupHelper.formatTimestampShort(entry.createdAtEpochMs, LocalPreferredTimezoneId.current), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
        }
        Text(entry.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(lStr(R.string.role_admin_label), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
          if (caps.canRestoreHistoryDraft) {
            OutlinedButton(onClick = { pendingRestore = entry }) {
              Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(lStr(R.string.releases_restore_draft))
            }
          }
        }
      }
    }
    if (state.configHistoryHasMore) {
      OutlinedButton(onClick = { onLoadHistory(false) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Text(lStr(R.string.action_load_more))
      }
    }
  }

  pendingRestore?.let { entry ->
    ConfirmActionDialog(
      title = lStr(R.string.releases_restore_confirm_title),
      message = lStr(R.string.releases_restore_confirm_msg, lStr(DisplaySanitizer.friendlySectionRes(entry.targetPath)), CsvAndBackupHelper.formatTimestampShort(entry.createdAtEpochMs, LocalPreferredTimezoneId.current)),
      confirmLabel = lStr(R.string.releases_restore_draft),
      onConfirm = { onRestore(entry) },
      onDismiss = { pendingRestore = null },
    )
  }
}

@Composable
private fun InAppNoticesPane(
  notices: List<InAppNoticeItem>,
  legacyNoticesWarning: String?,
  caps: RoleCapabilities,
  syncNoticesRev: Long,
  isSaving: Boolean,
  onSaveNotices: (List<InAppNoticeItem>) -> Unit,
  onRepairLegacyNotices: () -> Unit,
  onNotify: (String) -> Unit,
) {
  var localItems by remember(notices) { mutableStateOf(notices) }
  var composerExpanded by remember(notices) { mutableStateOf(false) }
  var previewLang by remember { mutableStateOf(SupportedLanguage.EN) }
  var editingId by remember { mutableStateOf<String?>(null) }
  var newTitle by remember { mutableStateOf("") }
  var newBody by remember { mutableStateOf("") }
  var newSeverity by remember { mutableStateOf("info") }
  var newDisplayMode by remember { mutableStateOf(NoticeDisplayMode.DIALOG) }
  var newDismissible by remember { mutableStateOf(true) }
  var newMinVersion by remember { mutableStateOf(AdminConstants.CURRENT_VERSION_CODE.toString()) }
  var newMaxVersion by remember { mutableStateOf(AdminConstants.DEFAULT_NOTICE_MAX_VERSION.toString()) }
  var newStartUtc by remember { mutableStateOf("") }
  var newEndUtc by remember { mutableStateOf("") }
  var newCtaLabel by remember { mutableStateOf("") }
  var newCtaUrl by remember { mutableStateOf("") }
  var pendingDeleteNotice by remember { mutableStateOf<InAppNoticeItem?>(null) }
  var pendingNoticeSwitch by remember { mutableStateOf<SwitchConfirmRequest?>(null) }
  var showComposerPreview by remember { mutableStateOf(false) }
  var cardPreviewItem by remember { mutableStateOf<InAppNoticeItem?>(null) }
  var pendingFullscreenConfirm by remember { mutableStateOf(false) }

  val noticesModified = localItems != notices
  val newIdEditorMsg = lStr(R.string.notices_new_id_editor_assigned)
  val maxReachedMsg = lStr(R.string.notices_max_reached, AdminConstants.MAX_IN_APP_NOTICES)
  val windowNowText = lStr(R.string.notices_window_now)
  val windowOpenText = lStr(R.string.notices_window_open)
  val dismissibleSwitchLabel = lStr(R.string.switch_label_notice_dismissible)
  val dismissibleImpact = lStr(R.string.switch_impact_notice_dismissible)
  val enabledSwitchLabel = lStr(R.string.switch_label_notice_enabled)
  val enabledImpact = lStr(R.string.switch_impact_notice_enabled)
  val contextRes = LocalContext.current.resources

  LiveBadge(lStr(R.string.notices_live_badge))
  StatusPill(
    text = lStr(R.string.notices_sync_rev_badge, syncNoticesRev),
    containerColor = OpsTheme.colors.infoContainer,
    contentColor = OpsTheme.colors.info,
  )
  if (!legacyNoticesWarning.isNullOrBlank()) {
    WarningBanner(isCritical = true, message = legacyNoticesWarning)
    if (caps.canPublishNotices) {
      Button(
        onClick = onRepairLegacyNotices,
        enabled = !isSaving,
        colors = ButtonDefaults.buttonColors(containerColor = OpsTheme.colors.critical),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("repair_legacy_notices_button"),
      ) {
        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.notices_legacy_repair_btn), fontWeight = FontWeight.Bold)
      }
    }
  }
  LanguageSelectorRow(selected = previewLang, onSelect = { previewLang = it })

  CollapsibleOpsCard(
    title = if (editingId == null) lStr(R.string.card_notice_composer_add) else lStr(R.string.card_notice_composer_edit),
    subtitle = lStr(R.string.summary_notices_count, localItems.size, AdminConstants.MAX_IN_APP_NOTICES),
    icon = if (editingId == null) Icons.Rounded.Add else Icons.Rounded.Edit,
    statusText = if (editingId != null) editingId else lStr(R.string.status_saved),
    statusContainerColor = if (editingId != null) OpsTheme.colors.infoContainer else OpsTheme.colors.well,
    statusContentColor = if (editingId != null) OpsTheme.colors.info else MaterialTheme.colorScheme.onSurfaceVariant,
    isModified = newTitle.isNotBlank() || newBody.isNotBlank(),
    canExpand = caps.canPublishNotices,
    expanded = composerExpanded,
    onToggleExpand = { composerExpanded = !composerExpanded },
    toggleTag = "toggle_notice_composer_card",
  ) {
    if (editingId != null) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = {
          editingId = null
          newDisplayMode = NoticeDisplayMode.DIALOG
          newDismissible = true
          newTitle = ""
          newBody = ""
          newStartUtc = ""
          newEndUtc = ""
          newCtaLabel = ""
          newCtaUrl = ""
          newMinVersion = AdminConstants.CURRENT_VERSION_CODE.toString()
          newMaxVersion = AdminConstants.DEFAULT_NOTICE_MAX_VERSION.toString()
          composerExpanded = false
        }) { Text(lStr(R.string.action_cancel)) }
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
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(lStr(R.string.notices_display_mode_label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
      if (!caps.canUseFullscreenBlockingNotice) {
        SuperAdminLockBadge()
      }
    }
    val displayModes = remember(caps.canUseFullscreenBlockingNotice) {
      if (caps.canUseFullscreenBlockingNotice) NoticeDisplayMode.entries
      else NoticeDisplayMode.entries.filter { it != NoticeDisplayMode.FULLSCREEN_BLOCKING }
    }
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      displayModes.forEachIndexed { idx, mode ->
        val selected = newDisplayMode == mode
        val labelRes = when (mode) {
          NoticeDisplayMode.BANNER -> R.string.notices_mode_banner
          NoticeDisplayMode.DIALOG -> R.string.notices_mode_dialog
          NoticeDisplayMode.FULLSCREEN_BLOCKING -> R.string.notices_mode_fullscreen
        }
        val activeColor = if (mode == NoticeDisplayMode.FULLSCREEN_BLOCKING) OpsTheme.colors.critical else MaterialTheme.colorScheme.primary
        SegmentedButton(
          selected = selected,
          onClick = {
            if (mode == NoticeDisplayMode.FULLSCREEN_BLOCKING && newDisplayMode != NoticeDisplayMode.FULLSCREEN_BLOCKING) {
              pendingFullscreenConfirm = true
            } else {
              newDisplayMode = mode
              if (mode != NoticeDisplayMode.FULLSCREEN_BLOCKING && !newDismissible) {
                newDismissible = true
              }
            }
          },
          shape = SegmentedButtonDefaults.itemShape(idx, displayModes.size),
          colors = SegmentedButtonDefaults.colors(
            activeContainerColor = activeColor,
            activeContentColor = MaterialTheme.colorScheme.onPrimary,
          ),
          modifier = Modifier.height(48.dp).testTag("notice_mode_${mode.tag}"),
        ) {
          Text(lStr(labelRes), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
        }
      }
    }
    if (newDisplayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) {
      WarningBanner(message = lStr(R.string.notices_fullscreen_note), isCritical = true)
    }
    OutlinedTextField(
      value = newTitle,
      onValueChange = { newTitle = it },
      label = { Text(lStr(R.string.notices_title_label, previewLang.tag)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = newBody,
      onValueChange = { newBody = it },
      label = { Text(lStr(R.string.notices_body_label, previewLang.tag)) },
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
    val parsedMaxVer = newMaxVersion.toIntOrNull()
    if (parsedMaxVer != null && parsedMaxVer < AdminConstants.CURRENT_VERSION_CODE) {
      WarningBanner(
        isCritical = false,
        message = lStr(R.string.notices_max_version_warning, parsedMaxVer, AdminConstants.CURRENT_VERSION_NAME, AdminConstants.CURRENT_VERSION_CODE),
      )
    }
    UtcTimeWindowPickerCard(
      startUtc = newStartUtc,
      endUtc = newEndUtc,
      enabled = true,
      onChangeWindow = { s, e ->
        newStartUtc = s
        newEndUtc = e
      },
      title = lStr(R.string.time_window_title),
      testTagPrefix = "notice_window",
    )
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
        isError = newCtaUrl.isNotBlank() && com.example.core.PreFlightValidator.validateHttpsUrl(newCtaUrl, allowEmpty = true) != null,
        singleLine = true,
        modifier = Modifier.weight(1.3f),
      )
    }
    if (newCtaUrl.isNotBlank() && com.example.core.PreFlightValidator.validateHttpsUrl(newCtaUrl, allowEmpty = true) != null) {
      Text(
        lStr(R.string.notices_cta_host_warning),
        style = MaterialTheme.typography.labelSmall,
        color = OpsTheme.colors.critical,
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(lStr(R.string.notices_dismissible_title), style = MaterialTheme.typography.titleSmall)
        Text(
          if (newDisplayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) {
            lStr(R.string.notices_fullscreen_locked_dismiss)
          } else {
            lStr(R.string.notices_dismissible_sub)
          },
          style = MaterialTheme.typography.bodySmall,
          color = if (newDisplayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) OpsTheme.colors.critical else OpsTheme.colors.inkMuted,
        )
      }
      Switch(
        checked = if (newDisplayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) false else newDismissible,
        enabled = newDisplayMode != NoticeDisplayMode.FULLSCREEN_BLOCKING,
        onCheckedChange = { next ->
          pendingNoticeSwitch = SwitchConfirmRequest(
            keyName = "notice.dismissible",
            title = dismissibleSwitchLabel,
            newValue = next,
            impactMessage = dismissibleImpact,
            riskLevel = SwitchRiskLevel.STANDARD,
            onConfirm = { newDismissible = next },
          )
        },
      )
    }
    OutlinedButton(
      onClick = { showComposerPreview = true },
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("preview_notice_composer_button"),
    ) {
      Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(R.string.notices_preview_button), fontWeight = FontWeight.SemiBold)
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      if (editingId != null) {
        OutlinedButton(
          onClick = {
            editingId = InAppNoticeItem.newNoticeId()
            onNotify(newIdEditorMsg)
          },
          modifier = Modifier.weight(1f).height(48.dp).testTag("create_new_notice_id_button"),
        ) {
          Icon(Icons.Rounded.NewLabel, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(lStr(R.string.notices_new_id_short))
        }
      }
      Button(
        onClick = {
          val canAdd = editingId != null || localItems.size < AdminConstants.MAX_IN_APP_NOTICES
          val existing = editingId?.let { id -> localItems.find { it.id == id } }
          val mergedTitles = (existing?.titles.orEmpty()) + (previewLang.tag to newTitle.trim())
          val mergedBodies = (existing?.bodies.orEmpty()) + (previewLang.tag to newBody.trim())
          val hasAnyContent = mergedTitles.values.any { it.isNotBlank() } || mergedBodies.values.any { it.isNotBlank() }
          if (hasAnyContent && canAdd) {
            val minV = newMinVersion.toIntOrNull() ?: 1
            val maxV = newMaxVersion.toIntOrNull() ?: AdminConstants.DEFAULT_NOTICE_MAX_VERSION
            val effectiveDismissible = if (newDisplayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) false else newDismissible
            val updated = InAppNoticeItem(
              id = editingId ?: InAppNoticeItem.newNoticeId(),
              severity = newSeverity,
              displayMode = newDisplayMode.tag,
              enabled = existing?.enabled ?: true,
              dismissible = effectiveDismissible,
              targetMinVersion = minV,
              targetMaxVersion = maxV,
              startUtc = newStartUtc.trim(),
              endUtc = newEndUtc.trim(),
              titles = mergedTitles,
              bodies = mergedBodies,
              ctaLabel = newCtaLabel.trim(),
              ctaUrl = newCtaUrl.trim(),
            )
            localItems = if (existing != null) {
              localItems.map { if (it.id == existing.id) updated else it }
            } else {
              listOf(updated) + localItems
            }
            editingId = null
            newDisplayMode = NoticeDisplayMode.DIALOG
            newDismissible = true
            newTitle = ""
            newBody = ""
            newStartUtc = ""
            newEndUtc = ""
            newCtaLabel = ""
            newCtaUrl = ""
            newMinVersion = AdminConstants.CURRENT_VERSION_CODE.toString()
            newMaxVersion = AdminConstants.DEFAULT_NOTICE_MAX_VERSION.toString()
            composerExpanded = false
          } else if (!hasAnyContent) {
            onNotify(com.example.core.AppLocaleHelper.formatLocalized(contextRes, R.string.notices_empty_content_error))
          } else if (localItems.size >= AdminConstants.MAX_IN_APP_NOTICES && editingId == null) {
            onNotify(maxReachedMsg)
          }
        },
        modifier = Modifier.weight(1.2f).height(48.dp),
      ) {
        Icon(if (editingId == null) Icons.Rounded.Add else Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
          if (editingId == null) lStr(R.string.notices_add_btn, localItems.size, AdminConstants.MAX_IN_APP_NOTICES)
          else lStr(R.string.notices_save_list_btn),
        )
      }
    }
  }

  localItems.forEachIndexed { idx, item ->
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
            val itemMode = item.resolvedDisplayMode
            StatusPill(
              text = lStr(
                when (itemMode) {
                  NoticeDisplayMode.BANNER -> R.string.notices_mode_banner_short
                  NoticeDisplayMode.DIALOG -> R.string.notices_mode_dialog_short
                  NoticeDisplayMode.FULLSCREEN_BLOCKING -> R.string.notices_mode_fullscreen_short
                },
              ),
              containerColor = if (itemMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) OpsTheme.colors.criticalContainer else MaterialTheme.colorScheme.primaryContainer,
              contentColor = if (itemMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) OpsTheme.colors.critical else MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (caps.canPublishNotices && localItems.size > 1) {
              IconButton(
                enabled = idx > 0,
                onClick = {
                  val mutable = localItems.toMutableList()
                  val moved = mutable.removeAt(idx)
                  mutable.add(idx - 1, moved)
                  localItems = mutable
                },
                modifier = Modifier.testTag("move_notice_up_$idx"),
              ) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = lStr(R.string.notices_cd_move_up))
              }
              IconButton(
                enabled = idx < localItems.lastIndex,
                onClick = {
                  val mutable = localItems.toMutableList()
                  val moved = mutable.removeAt(idx)
                  mutable.add(idx + 1, moved)
                  localItems = mutable
                },
                modifier = Modifier.testTag("move_notice_down_$idx"),
              ) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = lStr(R.string.notices_cd_move_down))
              }
            }
            Switch(
              checked = item.enabled,
              enabled = caps.canUseFullscreenBlockingNotice || item.resolvedDisplayMode != NoticeDisplayMode.FULLSCREEN_BLOCKING,
              onCheckedChange = { on ->
                pendingNoticeSwitch = SwitchConfirmRequest(
                  keyName = "${item.id}.enabled",
                  title = enabledSwitchLabel,
                  newValue = on,
                  impactMessage = enabledImpact,
                  riskLevel = SwitchRiskLevel.STANDARD,
                  onConfirm = {
                    localItems = localItems.map { if (it.id == item.id) it.copy(enabled = on) else it }
                  },
                )
              },
            )
            if (caps.canDeleteNotices) {
              IconButton(onClick = { pendingDeleteNotice = item }) {
                Icon(Icons.Rounded.Delete, contentDescription = lStr(R.string.notices_cd_delete), tint = OpsTheme.colors.critical)
              }
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(item.id, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted, modifier = Modifier.weight(1f))
          StatusPill(
            text = "v${item.targetMinVersion}–${item.targetMaxVersion}",
            containerColor = OpsTheme.colors.well,
            contentColor = OpsTheme.colors.inkMuted,
          )
        }
        if (item.targetMaxVersion < AdminConstants.CURRENT_VERSION_CODE) {
          StatusPill(
            text = lStr(R.string.notices_badge_hidden_latest, AdminConstants.CURRENT_VERSION_NAME, AdminConstants.CURRENT_VERSION_CODE),
            containerColor = OpsTheme.colors.warningContainer,
            contentColor = OpsTheme.colors.warning,
          )
        }
        Text(item.titles[previewLang.tag].orEmpty().ifBlank { item.titles.values.firstOrNull { it.isNotBlank() }.orEmpty() }, style = MaterialTheme.typography.titleSmall)
        Text(item.bodies[previewLang.tag].orEmpty().ifBlank { item.bodies.values.firstOrNull { it.isNotBlank() }.orEmpty() }, style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
        if (item.startUtc.isNotBlank() || item.endUtc.isNotBlank()) {
          val tzId = LocalPreferredTimezoneId.current
          val preview = remember(item.startUtc, item.endUtc, tzId, windowNowText, windowOpenText) {
            WorldTimeHelper.buildWindowPreview(item.startUtc, item.endUtc, tzId, windowNowText, windowOpenText)
          }
          if (preview != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                preview.primaryLine,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                preview.utcHint,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = OpsTheme.colors.inkMuted,
              )
            }
          } else {
            Text(
              lStr(R.string.notices_window_prefix, item.startUtc.ifBlank { windowNowText }, item.endUtc.ifBlank { windowOpenText }),
              fontFamily = JetBrainsMonoFontFamily,
              style = MaterialTheme.typography.labelSmall,
              color = OpsTheme.colors.inkMuted,
            )
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            enabled = caps.canUseFullscreenBlockingNotice || item.resolvedDisplayMode != NoticeDisplayMode.FULLSCREEN_BLOCKING,
            onClick = {
              editingId = item.id
              newSeverity = item.severity
              newDisplayMode = item.resolvedDisplayMode
              newDismissible = item.effectiveDismissible
              newMinVersion = item.targetMinVersion.toString()
              newMaxVersion = item.targetMaxVersion.toString()
              newStartUtc = item.startUtc
              newEndUtc = item.endUtc
              newCtaLabel = item.ctaLabel
              newCtaUrl = item.ctaUrl
              newTitle = item.titles[previewLang.tag].orEmpty()
              newBody = item.bodies[previewLang.tag].orEmpty()
              composerExpanded = true
            },
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(lStr(R.string.action_edit), maxLines = 1)
          }
          OutlinedButton(
            onClick = {
              val freshId = InAppNoticeItem.newNoticeId()
              localItems = localItems.map { if (it.id == item.id) it.copy(id = freshId) else it }
              onNotify(com.example.core.AppLocaleHelper.formatLocalized(contextRes, R.string.notices_new_id_assigned, freshId))
            },
            modifier = Modifier.weight(1.2f).height(48.dp),
          ) {
            Icon(Icons.Rounded.NewLabel, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(lStr(R.string.notices_new_id_full), maxLines = 1)
          }
        }
        OutlinedButton(
          onClick = { cardPreviewItem = item },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(lStr(R.string.notices_preview_button), fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
      }
    }
  }

  if (caps.canPublishNotices && noticesModified) {
    HorizontalDivider(color = OpsTheme.colors.border)
    Button(
      onClick = { onSaveNotices(localItems) },
      enabled = !isSaving,
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("publish_in_app_notices_button"),
    ) {
      Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(if (isSaving) R.string.action_publishing else R.string.action_review_diff_publish_notices))
    }
  }

  pendingDeleteNotice?.let { target ->
    ConfirmActionDialog(
      title = lStr(R.string.notices_delete_title),
      message = lStr(R.string.notices_delete_msg),
      confirmLabel = lStr(R.string.action_delete),
      isDestructive = true,
      onConfirm = {
        localItems = localItems.filterNot { it.id == target.id }
        if (editingId == target.id) editingId = null
      },
      onDismiss = { pendingDeleteNotice = null },
    )
  }

  pendingNoticeSwitch?.let { req ->
    SwitchConfirmDialog(
      request = req,
      onDismiss = { pendingNoticeSwitch = null },
    )
  }

  if (pendingFullscreenConfirm) {
    SwitchConfirmDialog(
      request = SwitchConfirmRequest(
        keyName = "display_mode = fullscreen_blocking",
        title = lStr(R.string.notices_mode_fullscreen),
        newValue = true,
        impactMessage = lStr(R.string.notices_fullscreen_confirm_msg),
        riskLevel = SwitchRiskLevel.HIGH_RISK,
        confirmLabel = lStr(R.string.notices_mode_fullscreen),
        onConfirm = {
          newDisplayMode = NoticeDisplayMode.FULLSCREEN_BLOCKING
          newDismissible = false
        },
      ),
      onDismiss = { pendingFullscreenConfirm = false },
    )
  }

  if (showComposerPreview) {
    NoticePreviewDialog(
      mode = newDisplayMode,
      severity = newSeverity,
      language = previewLang,
      title = newTitle,
      body = newBody,
      ctaLabel = newCtaLabel,
      dismissible = if (newDisplayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) false else newDismissible,
      onDismiss = { showComposerPreview = false },
    )
  }

  cardPreviewItem?.let { item ->
    NoticePreviewDialog(
      mode = item.resolvedDisplayMode,
      severity = item.severity,
      language = previewLang,
      title = item.titles[previewLang.tag].orEmpty().ifBlank { item.titles.values.firstOrNull { it.isNotBlank() }.orEmpty() },
      body = item.bodies[previewLang.tag].orEmpty().ifBlank { item.bodies.values.firstOrNull { it.isNotBlank() }.orEmpty() },
      ctaLabel = item.ctaLabel,
      dismissible = item.effectiveDismissible,
      onDismiss = { cardPreviewItem = null },
    )
  }
}
